package com.ultikits.plugins.cleaner.service;

import com.ultikits.plugins.cleaner.CleanerTestFixture;
import com.ultikits.plugins.cleaner.UltiCleaner;
import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.time.TestTime;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.WolfMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;

/** A panel edit writes the file and reloads the configuration object; the module's reload hook does not run. */
@UltiToolsTest(UltiCleaner.class)
@DisplayName("Lists edited in the panel apply without a module reload (#74)")
class CleanerPanelEditTest {
    @Autowired private CleanerConfig config;
    @Autowired private CleanerService service;
    private final List<WorldMock> worlds = new ArrayList<>();
    private ServerMock server;
    private Path file;
    private byte[] original;
    private CleanerTestFixture log;

    @BeforeEach
    void setUp(ServerMock server) throws IOException {
        this.server = server;
        file = CleanerTestFixture.moduleDirectory().resolve("config/cleaner.yml");
        original = Files.readAllBytes(file);
        log = new CleanerTestFixture();
    }

    @AfterEach
    void tearDown() throws IOException {
        log.close();
        for (var world : worlds) {
            world.getEntities().forEach(Entity::remove);
            server.unloadWorld(world, false);
        }
        Files.write(file, original);
        config.reload();
    }

    private void panelEdit(String yaml) throws IOException {
        Files.writeString(file, yaml);
        config.reload();
    }

    private WorldMock world(String name) {
        var world = server.addSimpleWorld(name);
        worlds.add(world);
        return world;
    }

    private static Location in(WorldMock world) {
        return new Location(world, 0, 64, 0);
    }

    @Test
    void theNextCleanupUsesTheEditedListsAndTheCountdownsKeepRunning() throws Exception {
        var open = world("open");
        var guarded = world("guarded");
        service.tickItemClean();
        service.tickEntityClean();
        int itemCountdown = service.getItemCountdown();
        int entityCountdown = service.getEntityCountdown();

        panelEdit("""
                item:
                  whitelist: [COBBLESTONE]
                  ignore-recent: 0
                entity:
                  types: [COW]
                  whitelist-persistent: false
                worlds:
                  blacklist: [guarded]
                """);

        assertThat(service.getItemCountdown()).isEqualTo(itemCountdown);
        assertThat(service.getEntityCountdown()).isEqualTo(entityCountdown);
        var cobblestone = open.dropItem(in(open), new ItemStack(Material.COBBLESTONE));
        var diamond = open.dropItem(in(open), new ItemStack(Material.DIAMOND));
        var guardedItem = guarded.dropItem(in(guarded), new ItemStack(Material.DIRT));
        var cow = open.spawn(in(open), Cow.class);
        var zombie = open.spawn(in(open), Zombie.class);
        var guardedCow = guarded.spawn(in(guarded), Cow.class);

        assertThat(service.forceCleanAll()).containsExactly(1, 1);
        new TestTime(server).advanceTicks(2);

        assertThat(List.of(diamond, cow)).noneMatch(Entity::isValid);
        assertThat(List.of(cobblestone, guardedItem, zombie, guardedCow)).allMatch(Entity::isValid);
    }

    private static String entityRules(String type, String on, String blacklist) {
        var yaml = new StringBuilder("batch:\n  size: 10\nentity:\n  types: [" + type + "]\n");
        for (String protection : List.of("named", "leashed", "tamed", "persistent")) {
            yaml.append("  whitelist-").append(protection).append(": ").append(protection.equals(on)).append('\n');
        }
        return yaml + "worlds:\n  blacklist: [" + blacklist + "]\n";
    }

    private static String itemRules(String whitelist, boolean ignoreNamed, int ignoreRecent, String blacklist) {
        return "batch:\n  size: 10\nitem:\n  whitelist: [" + whitelist + "]\n  ignore-named: " + ignoreNamed
                + "\n  ignore-recent: " + ignoreRecent + "\nworlds:\n  blacklist: [" + blacklist + "]\n";
    }

    /** Named, leashed, tamed and persistent, so that each protection alone spares it. */
    private Wolf protectableWolf(WorldMock world, Entity holder) {
        // MockBukkit does not implement getRemoveWhenFarAway.
        var wolf = new WolfMock(server, UUID.randomUUID()) {
            @Override public boolean getRemoveWhenFarAway() { return false; }
        };
        wolf.setLocation(in(world));
        server.registerEntity(wolf);
        wolf.customName(Component.text("wolf"));
        wolf.setTamed(true);
        assertThat(wolf.setLeashHolder(holder)).isTrue();
        return wolf;
    }

    @ParameterizedTest
    @CsvSource({
            "WOLF, named, elsewhere", "WOLF, leashed, elsewhere", "WOLF, tamed, elsewhere",
            "WOLF, persistent, elsewhere", "ZOMBIE, none, elsewhere", "WOLF, none, open"
    })
    void protectionAddedDuringAnEntityCleanupSparesTheRemainingEntities(String type, String on, String blacklist)
            throws Exception {
        var open = world("open");
        panelEdit(entityRules("WOLF", "none", "elsewhere"));
        var holder = open.spawn(in(open), Cow.class);
        var wolves = new ArrayList<Wolf>();
        for (int i = 0; i < 13; i++) {
            wolves.add(protectableWolf(open, holder));
        }
        var time = new TestTime(server);
        assertThat(service.forceCleanEntities()).isEqualTo(13);
        time.advanceTicks(1);
        assertThat(wolves.stream().filter(Entity::isValid)).hasSize(3);

        panelEdit(entityRules(type, on, blacklist));
        time.advanceTicks(2);

        assertThat(wolves.stream().filter(Entity::isValid)).hasSize(3);
        assertThat(service.isCleaningInProgress()).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
            "COBBLESTONE, false, 0, elsewhere", "DIAMOND, true, 0, elsewhere",
            "DIAMOND, false, 300, elsewhere", "DIAMOND, false, 0, open"
    })
    void protectionAddedDuringAnItemCleanupSparesTheRemainingItems(String whitelist, boolean ignoreNamed,
                                                                    int ignoreRecent, String blacklist) throws Exception {
        var open = world("open");
        panelEdit(itemRules("DIAMOND", false, 0, "elsewhere"));
        var stack = new ItemStack(Material.COBBLESTONE);
        stack.editMeta(meta -> meta.displayName(Component.text("named")));
        var items = new ArrayList<Item>();
        for (int i = 0; i < 13; i++) {
            items.add(open.dropItem(in(open), stack));
        }
        var time = new TestTime(server);
        assertThat(service.forceCleanItems()).isEqualTo(13);
        time.advanceTicks(1);
        assertThat(items.stream().filter(Entity::isValid)).hasSize(3);

        panelEdit(itemRules(whitelist, ignoreNamed, ignoreRecent, blacklist));
        time.advanceTicks(2);

        assertThat(items.stream().filter(Entity::isValid)).hasSize(3);
        assertThat(service.isCleaningInProgress()).isFalse();
    }

    @Test
    void protectionRemovedDuringACleanupAppliesToTheNextOne() throws Exception {
        var open = world("open");
        panelEdit(entityRules("COW", "named", "elsewhere"));
        var cows = new ArrayList<Cow>();
        for (int i = 0; i < 13; i++) {
            cows.add(open.spawn(in(open), Cow.class));
        }
        var time = new TestTime(server);
        assertThat(service.forceCleanEntities()).isEqualTo(13);
        time.advanceTicks(1);
        var waiting = cows.stream().filter(Entity::isValid).toList();
        assertThat(waiting).hasSize(3);
        waiting.getFirst().customName(Component.text("keeper"));

        panelEdit(entityRules("COW", "none", "elsewhere"));
        time.advanceTicks(2);

        assertThat(cows.stream().filter(Entity::isValid)).containsExactly(waiting.getFirst());
        assertThat(service.isCleaningInProgress()).isFalse();
        assertThat(service.forceCleanEntities()).as("the next cleanup uses the edited rules").isOne();
        time.advanceTicks(2);
        assertThat(waiting.getFirst().isValid()).isFalse();
    }

    @Test
    void aBadEntryIsNamedOnceByAPanelEditAndOnceByAModuleReload() throws Exception {
        String yaml = "item:\n  whitelist: [NOT_A_MATERIAL]\n";
        panelEdit(yaml);
        assertThat(log.moduleLogs(Level.WARNING)).singleElement().asString().contains("NOT_A_MATERIAL");

        log.clear();
        assertThat(server.dispatchCommand(server.getConsoleSender(), "ul reload UltiCleaner")).isTrue();
        assertThat(log.moduleLogs(Level.WARNING)).singleElement().asString().contains("NOT_A_MATERIAL");
    }
}
