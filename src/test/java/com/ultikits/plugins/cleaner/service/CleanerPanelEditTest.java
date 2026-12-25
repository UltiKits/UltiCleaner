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
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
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

    @Test
    void aRunningCleanupFinishesWithTheRulesItStartedWith() throws Exception {
        var open = world("open");
        panelEdit("""
                batch:
                  size: 10
                entity:
                  types: [COW]
                  whitelist-named: false
                  whitelist-persistent: false
                """);
        var cows = new ArrayList<Cow>();
        for (int i = 0; i < 13; i++) {
            var cow = open.spawn(in(open), Cow.class);
            cow.customName(Component.text("cow"));
            cows.add(cow);
        }
        var time = new TestTime(server);
        assertThat(service.forceCleanEntities()).isEqualTo(13);
        time.advanceTicks(1);
        assertThat(cows.stream().filter(Entity::isValid)).hasSize(3);

        panelEdit("""
                entity:
                  types: [ZOMBIE]
                  whitelist-named: true
                  whitelist-persistent: false
                worlds:
                  blacklist: [open]
                """);
        time.advanceTicks(2);

        assertThat(cows).noneMatch(Entity::isValid);
        assertThat(service.isCleaningInProgress()).isFalse();
        open.spawn(in(open), Zombie.class);
        assertThat(service.forceCleanEntities()).as("the next cleanup uses the edited rules").isZero();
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
