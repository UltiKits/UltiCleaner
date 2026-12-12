package com.ultikits.plugins.cleaner.service;

import com.ultikits.plugins.cleaner.CleanerTestFixture;
import com.ultikits.plugins.cleaner.UltiCleaner;
import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.plugins.cleaner.events.CleanCompleteEvent;
import com.ultikits.plugins.cleaner.events.PreEntityCleanEvent;
import com.ultikits.plugins.cleaner.events.PreItemCleanEvent;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import com.ultikits.ultitools.testkit.text.MessageAssertions;
import com.ultikits.ultitools.testkit.time.TestTime;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Wolf;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.ItemMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.entity.ZombieMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

import static com.ultikits.plugins.cleaner.events.CleanCompleteEvent.CleanTrigger.MANUAL;
import static com.ultikits.plugins.cleaner.events.CleanCompleteEvent.CleanTrigger.SCHEDULED;
import static com.ultikits.plugins.cleaner.events.CleanCompleteEvent.CleanTrigger.SMART;
import static com.ultikits.plugins.cleaner.events.CleanCompleteEvent.CleanType.ALL;
import static com.ultikits.plugins.cleaner.events.CleanCompleteEvent.CleanType.ENTITIES;
import static com.ultikits.plugins.cleaner.events.CleanCompleteEvent.CleanType.ITEMS;
import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(value = UltiCleaner.class, config = {
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "batch.size", value = "10"),
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "item.ignore-recent", value = "0")
})
class CleanerServiceTest {
    @Autowired private CleanerService service;
    @Autowired private CleanerConfig config;
    @Autowired private Messages messages;
    @Autowired private TpsAwareScheduler tps;
    private final List<WorldMock> worlds = new ArrayList<>();
    private ServerMock server;
    private WorldMock world;
    private TestTime time;
    private MessageAssertions chat;
    private Events events;
    private CleanerConfig defaults;

    @BeforeEach
    void setUp(ServerMock server) throws Exception {
        this.server = server;
        time = new TestTime(server);
        chat = new MessageAssertions(messages);
        defaults = new CleanerConfig();
        config.setCleanBatchSize(10);
        config.setEntityWhitelistPersistent(false); // MockBukkit does not implement getRemoveWhenFarAway.
        config.setItemIgnoreRecentSeconds(0);
        setField("lastSmartCleanTime", 0L);
        setField("shutDown", false);
        service.init();
        world = addWorld("cleanup");
        events = new Events();
        server.getPluginManager().registerEvents(events, server.getPluginManager().getPlugin("UltiTools"));
    }

    @AfterEach
    void cleanUp() throws Exception {
        service.shutdown();
        HandlerList.unregisterAll(events);
        for (var player : List.copyOf(server.getOnlinePlayers())) {
            player.kick();
        }
        for (var world : worlds) {
            world.getEntities().stream().filter(entity -> !(entity instanceof Player)).forEach(Entity::remove);
            server.unloadWorld(world, false);
        }
        config.setItemCleanInterval(defaults.getItemCleanInterval());
        config.setEntityCleanInterval(defaults.getEntityCleanInterval());
        config.setItemCleanEnabled(defaults.isItemCleanEnabled());
        config.setEntityCleanEnabled(defaults.isEntityCleanEnabled());
        config.setItemWhitelist(defaults.getItemWhitelist());
        config.setEntityTypes(defaults.getEntityTypes());
        config.setWorldBlacklist(defaults.getWorldBlacklist());
        config.setEntityWhitelistNamed(defaults.isEntityWhitelistNamed());
        config.setEntityWhitelistLeashed(defaults.isEntityWhitelistLeashed());
        config.setEntityWhitelistTamed(defaults.isEntityWhitelistTamed());
        config.setEntityWhitelistPersistent(defaults.isEntityWhitelistPersistent());
        config.setShowCleanProgress(defaults.isShowCleanProgress());
        config.setSmartCleanEnabled(defaults.isSmartCleanEnabled());
        config.setItemMaxThreshold(defaults.getItemMaxThreshold());
        config.setMobMaxThreshold(defaults.getMobMaxThreshold());
        service.reload();
    }

    @Test
    void defaultCountdownsAndTpsAreLoadedAndReloadResetsBothCountdowns() {
        assertThat(service.getTpsScheduler()).isSameAs(tps);
        assertThat(service.isCleaningInProgress()).isFalse();
        assertThat(service.getItemCountdown()).isEqualTo(300);
        assertThat(service.getEntityCountdown()).isEqualTo(600);
        service.tickItemClean();
        service.tickEntityClean();
        assertThat(service.getItemCountdown()).isEqualTo(299);
        assertThat(service.getEntityCountdown()).isEqualTo(599);
        config.setItemCleanInterval(320);
        config.setEntityCleanInterval(620);
        service.reload();
        assertThat(service.getItemCountdown()).isEqualTo(320);
        assertThat(service.getEntityCountdown()).isEqualTo(620);
    }

    @Test
    void itemsHonorMaterialCaseNamesAgeAndWorldBlacklist() {
        config.setItemWhitelist(List.of("diamond", "EMERALD"));
        config.setItemIgnoreRecentSeconds(2);
        config.setWorldBlacklist(List.of("blocked", "also-blocked"));
        service.reload();
        var old = drop(world, Material.COBBLESTONE);
        old.setTicksLived(40);
        var recent = drop(world, Material.COBBLESTONE);
        recent.setTicksLived(39);
        var diamond = drop(world, Material.DIAMOND);
        diamond.setTicksLived(80);
        var emerald = drop(world, Material.EMERALD);
        emerald.setTicksLived(80);
        var named = drop(world, Material.COBBLESTONE);
        var stack = named.getItemStack();
        stack.editMeta(meta -> meta.displayName(Component.text("keep")));
        named.setItemStack(stack);
        named.setTicksLived(80);
        var blocked = drop(addWorld("blocked"), Material.COBBLESTONE);
        var alsoBlocked = drop(addWorld("also-blocked"), Material.COBBLESTONE);
        blocked.setTicksLived(80);
        alsoBlocked.setTicksLived(80);
        var survivor = world.spawn(location(world), Cow.class);
        assertThat(service.forceCleanItems()).isOne();
        assertThat(events.preItems).singleElement().satisfies(event -> {
            assertThat(event.getTrigger()).isEqualTo(PreItemCleanEvent.CleanTrigger.MANUAL);
            assertThat(event.getItemUuids()).containsExactly(old.getUniqueId());
        });
        assertThat(old.isValid()).isTrue();
        events.expect(1);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(old.isValid()).isFalse();
        assertThat(List.of(recent, diamond, emerald, named, blocked, alsoBlocked, survivor)).allMatch(Entity::isValid);
    }

    @Test
    void absentWhitelistAndAnItemWithoutAStackDoNotPreventCleanup() {
        config.setItemWhitelist(null);
        service.reload();
        var item = new ItemMock(server, UUID.randomUUID(), new ItemStack(Material.COBBLESTONE)) {
            @Override public ItemStack getItemStack() { return null; }
        };
        item.setLocation(location(world));
        server.registerEntity(item);
        assertThat(service.forceCleanItems()).isOne();
        assertThat(events.preItems).singleElement().satisfies(event ->
                assertThat(event.getItemUuids()).containsExactly(item.getUniqueId()));
        events.expect(1);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(item.isValid()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void entityExemptionsAndTypeCountsUseTheConfiguredLists(boolean exempt) {
        config.setEntityTypes(List.of("ZOMBIE", "SKELETON", "WOLF"));
        config.setEntityWhitelistNamed(exempt);
        config.setEntityWhitelistLeashed(exempt);
        config.setEntityWhitelistTamed(exempt);
        config.setWorldBlacklist(List.of("protected"));
        service.reload();
        var zombie = world.spawn(location(world), Zombie.class);
        var skeleton = world.spawn(location(world), Skeleton.class);
        var named = world.spawn(location(world), Zombie.class);
        named.customName(Component.text("keeper"));
        var leashHolder = world.spawn(location(world), Cow.class);
        var leashed = world.spawn(location(world), Zombie.class);
        assertThat(leashed.setLeashHolder(leashHolder)).isTrue();
        assertThat(leashed.isLeashed()).isTrue();
        var tamed = world.spawn(location(world), Wolf.class);
        tamed.setTamed(true);
        var untamed = world.spawn(location(world), Wolf.class);
        var protectedWorld = addWorld("protected");
        var blocked = protectedWorld.spawn(location(protectedWorld), Zombie.class);
        assertThat(service.forceCleanEntities()).isEqualTo(exempt ? 3 : 6);
        assertThat(events.preEntities).singleElement().satisfies(event -> {
            assertThat(event.getTrigger()).isEqualTo(PreEntityCleanEvent.CleanTrigger.MANUAL);
            assertThat(event.getEntityTypeCounts()).containsExactlyInAnyOrderEntriesOf(
                    Map.of(EntityType.ZOMBIE, exempt ? 1 : 3, EntityType.SKELETON, 1, EntityType.WOLF, exempt ? 1 : 2));
        });
        events.expect(1);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(List.of(zombie, skeleton, untamed)).noneMatch(Entity::isValid);
        assertThat(List.of(named, leashed, tamed)).allSatisfy(entity -> assertThat(entity.isValid()).isEqualTo(exempt));
        assertThat(List.of(blocked, leashHolder)).allMatch(Entity::isValid);
    }

    @Test
    void preservesPersistentZombiesAtCollectionAndRemoval() {
        assertThat(defaults.isEntityWhitelistPersistent()).isTrue();
        config.setEntityWhitelistPersistent(true);
        var persistent = zombie(false);
        var queued = zombie(true);
        var ordinary = zombie(true);
        assertThat(service.forceCleanEntities()).isEqualTo(2);
        assertThat(events.preEntities.getFirst().getEntityUuids())
                .containsExactlyInAnyOrder(queued.getUniqueId(), ordinary.getUniqueId());
        queued.setRemoveWhenFarAway(false);
        events.expect(1);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(persistent.isValid()).isTrue();
        assertThat(queued.isValid()).isTrue();
        assertThat(ordinary.isValid()).isFalse();
        assertEvent(events.completed.getFirst(), 1, MANUAL);

        config.setEntityWhitelistPersistent(false);
        assertThat(service.forceCleanEntities()).isEqualTo(2);
        time.advanceTicks(2);
        assertThat(persistent.isValid()).isFalse();
        assertThat(queued.isValid()).isFalse();
    }

    // MockBukkit leaves both despawn methods unimplemented.
    private Zombie zombie(boolean despawns) {
        var zombie = new ZombieMock(server, UUID.randomUUID()) {
            private boolean removeWhenFarAway;

            @Override public boolean getRemoveWhenFarAway() { return removeWhenFarAway; }
            @Override public void setRemoveWhenFarAway(boolean value) { removeWhenFarAway = value; }
        };
        zombie.setLocation(location(world));
        zombie.setRemoveWhenFarAway(despawns);
        server.registerEntity(zombie);
        return zombie;
    }

    @Test
    void protectsWolvesNamedLeashedOrTamedBetweenBatches() {
        config.setEntityTypes(List.of("WOLF"));
        service.reload();
        var holder = world.spawn(location(world), Cow.class);
        var wolves = new ArrayList<Wolf>();
        for (int i = 0; i < 13; i++) {
            wolves.add(world.spawn(location(world), Wolf.class));
        }
        assertThat(service.forceCleanEntities()).isEqualTo(13);
        time.advanceTicks(1);
        var waiting = wolves.stream().filter(Entity::isValid).toList();
        assertThat(waiting).hasSize(3);
        waiting.get(0).customName(Component.text("keeper"));
        assertThat(waiting.get(1).setLeashHolder(holder)).isTrue();
        waiting.get(2).setTamed(true);

        events.expect(1);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(waiting).allMatch(Entity::isValid);
        assertEvent(events.completed.getFirst(), 10, MANUAL);
    }

    @Test
    void readmeShowsTheTestedItemListener() throws IOException {
        Path root = Path.of(System.getProperty("basedir", "."));
        String example = Files.readString(root.resolve(
                "src/test/java/com/ultikits/plugins/cleaner/service/ProtectedWorldListener.java"));
        String listener = example.substring(example.indexOf("public class")).strip();
        assertThat(Files.readString(root.resolve("README.md"))).contains(listener);
    }

    @Test
    void sparesQueuedItemMovedToBlacklistedWorldBetweenTicks() {
        var protectedWorld = addWorld("protected");
        config.setWorldBlacklist(List.of("protected"));
        service.reload();
        for (int i = 0; i < 11; i++) {
            drop(world, Material.COBBLESTONE);
        }

        assertThat(service.forceCleanItems()).isEqualTo(11);
        var lastId = events.preItems.getFirst().getItemUuids().getLast();
        time.advanceTicks(1);
        var item = server.getEntity(lastId);
        assertThat(item.teleport(location(protectedWorld))).isTrue();
        assertThat(server.getEntity(lastId).getWorld()).isEqualTo(protectedWorld);

        events.expect(1);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(item.isValid()).isTrue();
        assertEvent(events.completed.getFirst(), 10, MANUAL);
    }

    @Test
    void readmeListenerProtectsOnlyTheSelectedWorld() {
        var protectedItem = drop(addWorld("protected_world"), Material.COBBLESTONE);
        var ordinary = drop(world, Material.COBBLESTONE);
        events.filterItems = new ProtectedWorldListener()::onPreItemClean;

        service.forceCleanItems();
        assertThat(events.preItems).singleElement().satisfies(event -> {
            assertThat(event.getWorld()).isNull();
            assertThat(event.isCancelled()).isFalse();
            assertThat(event.getItemUuids()).containsExactly(ordinary.getUniqueId());
        });
        events.expect(1);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(protectedItem.isValid()).isTrue();
        assertThat(ordinary.isValid()).isFalse();
        assertEvent(events.completed.getFirst(), 1, MANUAL);
    }

    @Test
    void invalidMaterialsWarnAndAreNotAddedToWhitelist() {
        try (var log = new CleanerTestFixture()) {
            config.setItemWhitelist(List.of("alien_gold", "diamond"));
            service.reload();
            assertThat(log.moduleLogs(Level.WARNING)).singleElement().asString().contains("alien_gold");
            var diamond = drop(world, Material.DIAMOND);
            var cobble = drop(world, Material.COBBLESTONE);
            assertThat(service.forceCleanItems()).isOne();
            events.expect(1);
            time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
            assertThat(diamond.isValid()).isTrue();
            assertThat(cobble.isValid()).isFalse();
        }
    }

    @Test
    void countsAllWorldsAndCountsTypesBeforeExemptingNamedMobs() {
        assertThat(service.getEntityCounts()).containsExactlyInAnyOrderEntriesOf(Map.of("items", 0, "mobs", 0, "total", 0));
        var other = addWorld("other");
        drop(world, Material.DIAMOND);
        drop(other, Material.COBBLESTONE);
        var zombie = other.spawn(location(other), Zombie.class);
        zombie.customName(Component.text("not cleanable"));
        world.spawn(location(world), Cow.class);
        world.loadChunk(1, 1);
        other.loadChunk(2, 2);
        assertThat(service.getEntityCounts()).containsExactlyInAnyOrderEntriesOf(Map.of("items", 2, "mobs", 1, "total", 4));
        assertThat(service.getTotalLoadedChunks()).isPositive().isEqualTo(
                world.getLoadedChunks().length + other.getLoadedChunks().length);
    }

    @Test
    void scheduledCleanupDoesNotAdvanceWhenDisabledAndBothKindsCanFinishInOneSecond() {
        var item = drop(world, Material.COBBLESTONE);
        var mob = world.spawn(location(world), Zombie.class);
        config.setItemCleanInterval(1);
        config.setEntityCleanInterval(1);
        config.setItemCleanEnabled(false);
        config.setEntityCleanEnabled(false);
        service.reload();
        service.tickItemClean();
        service.tickEntityClean();
        assertThat(service.getItemCountdown()).isOne();
        assertThat(service.getEntityCountdown()).isOne();
        assertThat(events.preItems).isEmpty();
        assertThat(events.preEntities).isEmpty();
        config.setItemCleanEnabled(true);
        config.setEntityCleanEnabled(true);
        service.tickItemClean();
        service.tickEntityClean();
        assertThat(service.getItemCountdown()).isOne();
        assertThat(service.getEntityCountdown()).isOne();
        config.setItemCleanEnabled(false);
        config.setEntityCleanEnabled(false);
        events.expect(2);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(item.isValid()).isFalse();
        assertThat(mob.isValid()).isFalse();
        assertThat(events.completed).extracting(CleanCompleteEvent::getCleanType).containsExactlyInAnyOrder(ITEMS, ENTITIES);
        assertThat(events.completed).allSatisfy(event -> assertEvent(event, 1, SCHEDULED));
        assertThat(events.preItems).singleElement().extracting(PreItemCleanEvent::getTrigger)
                .isEqualTo(PreItemCleanEvent.CleanTrigger.SCHEDULED);
        assertThat(events.preEntities).singleElement().extracting(PreEntityCleanEvent::getTrigger)
                .isEqualTo(PreEntityCleanEvent.CleanTrigger.SCHEDULED);
    }

    @ParameterizedTest
    @CsvSource({"true, false, false", "true, true, false", "true, false, true", "true, true, true", "false, true, true"})
    void smartCleanupRequiresEnabledAndExceededEligibleWorldThresholds(boolean enabled, boolean items, boolean mobs) {
        config.setSmartCleanEnabled(enabled);
        config.setItemMaxThreshold(1);
        config.setMobMaxThreshold(1);
        config.setWorldBlacklist(List.of("protected"));
        service.reload();
        var blocked = addWorld("protected");
        drop(blocked, Material.COBBLESTONE);
        blocked.spawn(location(blocked), Zombie.class);
        drop(world, Material.COBBLESTONE);
        world.spawn(location(world), Zombie.class);
        if (items) {
            drop(world, Material.COBBLESTONE);
        }
        if (mobs) {
            world.spawn(location(world), Zombie.class);
        }
        var observer = player(false, Locale.SIMPLIFIED_CHINESE);
        service.checkSmartClean();
        if (!enabled || !(items || mobs)) {
            assertThat(events.preItems).isEmpty();
            assertThat(events.preEntities).isEmpty();
            assertThat(observer.nextComponentMessage()).isNull();
            return;
        }
        chat.assertMessage(observer, messages.key("cleaner.smart.clean.triggered"));
        assertThat(events.preItems).hasSize(items ? 1 : 0).allMatch(event ->
                event.getTrigger() == PreItemCleanEvent.CleanTrigger.SMART);
        assertThat(events.preEntities).hasSize(mobs ? 1 : 0).allMatch(event ->
                event.getTrigger() == PreEntityCleanEvent.CleanTrigger.SMART);
        var expected = (items ? 1 : 0) + (mobs ? 1 : 0);
        service.checkSmartClean();
        assertThat(events.preItems.size() + events.preEntities.size()).isEqualTo(expected);
        events.expect(expected);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        if (items) {
            chat.assertMessage(observer, messages.key("cleaner.item.cleaned"), Arg.string("count", "2"));
        }
        if (mobs) {
            chat.assertMessage(observer, messages.key("cleaner.entity.cleaned"), Arg.string("count", "2"));
        }
        drop(world, Material.COBBLESTONE);
        drop(world, Material.COBBLESTONE);
        world.spawn(location(world), Zombie.class);
        world.spawn(location(world), Zombie.class);
        service.checkSmartClean();
        assertThat(events.preItems.size() + events.preEntities.size()).isEqualTo(expected);
        assertThat(observer.nextComponentMessage()).isNull();
        assertThat(events.completed).hasSize(expected).allSatisfy(event -> assertEvent(event, 2, SMART));
    }

    @Test
    void smartCleanupWaitsForAnUnrelatedManualBatchEvenWithoutCooldown() {
        config.setSmartCleanEnabled(true);
        config.setMobMaxThreshold(1);
        var first = world.spawn(location(world), Zombie.class);
        var second = world.spawn(location(world), Zombie.class);
        drop(world, Material.COBBLESTONE);
        var observer = player(false, Locale.US);

        assertThat(service.forceCleanItems()).isOne();
        service.checkSmartClean();
        assertThat(events.preEntities).isEmpty();
        assertThat(observer.nextComponentMessage()).isNull();
        assertThat(List.of(first, second)).allMatch(Entity::isValid);

        time.advanceTicks(1);
        chat.assertMessage(observer, messages.key("cleaner.item.cleaned"), Arg.string("count", "1"));
        service.checkSmartClean();
        chat.assertMessage(observer, messages.key("cleaner.smart.clean.triggered"));
        assertThat(events.preEntities).singleElement().extracting(PreEntityCleanEvent::getTrigger)
                .isEqualTo(PreEntityCleanEvent.CleanTrigger.SMART);
        events.expect(2);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(List.of(first, second)).noneMatch(Entity::isValid);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void manualBatchesAreIndependentAndDoNotRestartTheSameKind(boolean itemsFirst) {
        var item = drop(world, Material.COBBLESTONE);
        var mob = world.spawn(location(world), Zombie.class);
        if (itemsFirst) {
            assertThat(service.forceCleanItems()).isOne();
            assertThat(service.isCleaningInProgress()).isTrue();
            service.forceCleanItems();
            assertThat(service.forceCleanEntities()).isOne();
        } else {
            assertThat(service.forceCleanEntities()).isOne();
            assertThat(service.isCleaningInProgress()).isTrue();
            service.forceCleanEntities();
            assertThat(service.forceCleanItems()).isOne();
        }
        assertThat(events.preItems).hasSize(1);
        assertThat(events.preEntities).hasSize(1);
        events.expect(2);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(service.isCleaningInProgress()).isFalse();
        assertThat(List.of(item, mob)).noneMatch(Entity::isValid);
        assertThat(events.completed).extracting(CleanCompleteEvent::getCleanType).containsExactlyInAnyOrder(ITEMS, ENTITIES);
        assertThat(events.completed).allSatisfy(event -> assertEvent(event, 1, MANUAL));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void allEventIsLastRegardlessOfWhichBatchFinishesFirst(boolean itemsFinishFirst) {
        for (int index = 0; index < (itemsFinishFirst ? 1 : 21); index++) {
            drop(world, Material.COBBLESTONE);
        }
        for (int index = 0; index < (itemsFinishFirst ? 21 : 1); index++) {
            world.spawn(location(world), Zombie.class);
        }
        assertThat(service.forceCleanAll()).containsExactly(itemsFinishFirst ? 1 : 21, itemsFinishFirst ? 21 : 1);
        assertThat(events.completed).isEmpty();
        events.expect(1);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(events.completed).extracting(CleanCompleteEvent::getCleanType)
                .containsExactly(itemsFinishFirst ? ITEMS : ENTITIES);
        assertThat(service.isCleaningInProgress()).isTrue();
        events.expect(3);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(events.completed).extracting(CleanCompleteEvent::getCleanType)
                .containsExactly(itemsFinishFirst ? ITEMS : ENTITIES, itemsFinishFirst ? ENTITIES : ITEMS, ALL);
        assertEvent(events.completed.get(0), 1, MANUAL);
        assertEvent(events.completed.get(1), 21, MANUAL);
        assertEvent(events.completed.get(2), 22, MANUAL);
        assertThat(events.workerThreads).doesNotContain(Thread.currentThread());
    }

    @Test
    void cancellationDoesNotSuppressAllEventAfterOtherHalfCompletes() {
        events.cancelItems = true;
        var item = drop(world, Material.COBBLESTONE);
        var mob = world.spawn(location(world), Zombie.class);
        assertThat(service.forceCleanAll()).containsExactly(1, 1);
        events.expect(2);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(item.isValid()).isTrue();
        assertThat(mob.isValid()).isFalse();
        assertThat(events.completed).extracting(CleanCompleteEvent::getCleanType).containsExactly(ENTITIES, ALL);
        assertThat(events.completed).allSatisfy(event -> assertEvent(event, 1, MANUAL));
    }

    @Test
    void whenBothBatchesFinishOnTheSameTickAllIsDeliveredLast() throws Exception {
        var item = drop(world, Material.COBBLESTONE);
        var mob = world.spawn(location(world), Zombie.class);
        events.expect(3);
        assertThat(service.forceCleanAll()).containsExactly(1, 1);
        time.advanceTicks(1);
        assertThat(List.of(item, mob)).noneMatch(Entity::isValid);
        time.advanceTicks(1);
        events.done.get(3, TimeUnit.SECONDS);
        assertThat(events.completed).hasSize(3);
        assertThat(events.completed.subList(0, 2)).extracting(CleanCompleteEvent::getCleanType)
                .containsExactlyInAnyOrder(ITEMS, ENTITIES);
        assertThat(events.completed).last().satisfies(event -> {
            assertThat(event.getCleanType()).isEqualTo(ALL);
            assertEvent(event, 2, MANUAL);
        });
    }

    @Test
    void cancellingEntityCleanupDoesNotRemoveTargetsOrSuppressItemAndAllEvents() {
        events.cancelEntities = true;
        var observer = player(false, Locale.US);
        var item = drop(world, Material.COBBLESTONE);
        var mob = world.spawn(location(world), Zombie.class);
        assertThat(service.forceCleanAll()).containsExactly(1, 1);
        chat.assertMessage(observer, messages.key("cleaner.clean.cancelled"));
        events.expect(2);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        assertThat(item.isValid()).isFalse();
        assertThat(mob.isValid()).isTrue();
        assertThat(events.completed).extracting(CleanCompleteEvent::getCleanType).containsExactly(ITEMS, ALL);
        chat.assertMessage(observer, messages.key("cleaner.item.cleaned"), Arg.string("count", "1"));
        assertThat(observer.nextComponentMessage()).isNull();
    }

    @Test
    void emptyManualCleanupStillBroadcastsZeroItemsAndDispatchesAnAsyncAllEvent() {
        var observer = player(false, Locale.US);
        events.expect(1);
        assertThat(service.forceCleanAll()).containsExactly(0, 0);
        chat.assertMessage(observer, messages.key("cleaner.item.cleaned"), Arg.string("count", "0"));
        assertThat(observer.nextComponentMessage()).isNull();
        time.advanceTicksAndAwait(1, events.done, Duration.ofSeconds(3));
        assertThat(events.completed).singleElement().satisfies(event -> {
            assertThat(event.getCleanType()).isEqualTo(ALL);
            assertEvent(event, 0, MANUAL);
        });
        assertThat(events.workerThreads).doesNotContain(Thread.currentThread());
    }

    @Test
    void eventsCanRemoveAllTargetsAndSkipScheduling() {
        events.clearEntities = true;
        var mob = world.spawn(location(world), Zombie.class);
        var observer = player(false, Locale.US);
        assertThat(service.forceCleanEntities()).isOne();
        assertThat(service.isCleaningInProgress()).isFalse();
        time.advanceTicks(2);
        assertThat(mob.isValid()).isTrue();
        assertThat(observer.nextComponentMessage()).isNull();
        assertThat(events.completed).isEmpty();
    }

    @Test
    void progressIsVisibleToOperatorsOnlyAndCountsTheOriginalBatchSize() {
        config.setShowCleanProgress(true);
        for (int index = 0; index < 11; index++) {
            drop(world, Material.COBBLESTONE);
        }
        var op = player(true, Locale.SIMPLIFIED_CHINESE);
        var observer = player(false, Locale.US);
        drain(op);
        assertThat(service.forceCleanItems()).isEqualTo(11);
        time.advanceTicks(1);
        chat.assertMessage(op, messages.key("cleaner.clean.progress"), Arg.string("current", "10"), Arg.string("total", "11"));
        assertThat(observer.nextComponentMessage()).isNull();
        assertThat(service.isCleaningInProgress()).isTrue();
        events.expect(1);
        time.advanceTicksAndAwait(2, events.done, Duration.ofSeconds(3));
        chat.assertMessage(op, messages.key("cleaner.item.cleaned"), Arg.string("count", "11"));
        chat.assertMessage(observer, messages.key("cleaner.item.cleaned"), Arg.string("count", "11"));
        assertThat(service.isCleaningInProgress()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void shutdownBeforeOrDuringBatchCancelsRemainingWork(int ticksBeforeShutdown) {
        var items = new ArrayList<Item>();
        for (int index = 0; index < 11; index++) {
            items.add(drop(world, Material.COBBLESTONE));
        }
        var observer = player(false, Locale.US);
        assertThat(service.forceCleanItems()).isEqualTo(11);
        if (ticksBeforeShutdown > 0) {
            time.advanceTicks(ticksBeforeShutdown);
        }
        service.shutdown();
        time.advanceTicks(3);
        assertThat(items).filteredOn(Entity::isValid).hasSize(11 - 10 * ticksBeforeShutdown);
        assertThat(service.isCleaningInProgress()).isFalse();
        assertThat(observer.nextComponentMessage()).isNull();
        assertThat(events.completed).isEmpty();
    }

    private WorldMock addWorld(String name) {
        var result = server.addSimpleWorld(name);
        worlds.add(result);
        return result;
    }

    private Location location(WorldMock target) {
        return new Location(target, 0, 64, 0);
    }

    private Item drop(WorldMock world, Material material) {
        return world.dropItem(location(world), new ItemStack(material));
    }

    private PlayerMock player(boolean op, Locale locale) {
        var player = server.addPlayer();
        player.setLocale(locale);
        player.setOp(op);
        drain(player);
        return player;
    }

    private void drain(PlayerMock player) {
        while (player.nextComponentMessage() != null) {
            continue;
        }
    }

    private void setField(String field, Object value) throws Exception {
        var target = CleanerService.class.getDeclaredField(field);
        target.setAccessible(true);
        target.set(service, value);
    }

    private void assertEvent(CleanCompleteEvent event, int count, CleanCompleteEvent.CleanTrigger trigger) {
        assertThat(event.getCleanedCount()).isEqualTo(count);
        assertThat(event.getTrigger()).isEqualTo(trigger);
        assertThat(event.getDurationMs()).isNotNegative();
        assertThat(event.isAsynchronous()).isTrue();
    }

    private static final class Events implements Listener {
        private final List<PreItemCleanEvent> preItems = new ArrayList<>();
        private final List<PreEntityCleanEvent> preEntities = new ArrayList<>();
        private final List<CleanCompleteEvent> completed = new CopyOnWriteArrayList<>();
        private final List<Thread> workerThreads = new CopyOnWriteArrayList<>();
        private java.util.function.Consumer<PreItemCleanEvent> filterItems = event -> { };
        private boolean cancelItems;
        private boolean cancelEntities;
        private boolean clearEntities;
        private volatile int expected;
        private volatile CompletableFuture<Void> done;

        private void expect(int count) {
            expected = count;
            done = new CompletableFuture<>();
        }

        @EventHandler public void onItems(PreItemCleanEvent event) {
            preItems.add(event);
            filterItems.accept(event);
            if (cancelItems) {
                event.setCancelled(true);
            }
        }

        @EventHandler public void onEntities(PreEntityCleanEvent event) {
            preEntities.add(event);
            if (cancelEntities) {
                event.setCancelled(true);
            }
            if (clearEntities) {
                event.getEntityUuids().clear();
            }
        }

        @EventHandler public void onComplete(CleanCompleteEvent event) {
            workerThreads.add(Thread.currentThread());
            completed.add(event);
            var waiting = done;
            if (waiting != null && completed.size() >= expected) {
                waiting.complete(null);
            }
        }
    }
}
