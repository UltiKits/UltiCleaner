package com.ultikits.plugins.cleaner.commands;

import com.ultikits.plugins.cleaner.CleanerTestFixture;
import com.ultikits.plugins.cleaner.UltiCleaner;
import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.plugins.cleaner.events.PreEntityCleanEvent;
import com.ultikits.plugins.cleaner.events.PreItemCleanEvent;
import com.ultikits.plugins.cleaner.service.CleanerService;
import com.ultikits.plugins.cleaner.utils.ConsoleText;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import com.ultikits.ultitools.testkit.text.MessageAssertions;
import com.ultikits.ultitools.testkit.time.TestTime;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(value = UltiCleaner.class, config = {
        // MockBukkit does not implement getRemoveWhenFarAway.
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "entity.whitelist-persistent", value = "false"),
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "item.ignore-recent", value = "0"),
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "batch.size", value = "10")
})
class CleanCommandCompletionTest {
    @Autowired private CleanerService service;
    @Autowired private CleanerConfig config;
    @Autowired private Messages messages;
    private ServerMock server;
    private WorldMock world;
    private TestTime time;
    private MessageAssertions chat;
    private final List<Item> items = new ArrayList<>();
    private final List<Zombie> mobs = new ArrayList<>();
    private Listener cancellation;

    @BeforeEach
    void setUp(ServerMock server) {
        this.server = server;
        world = server.addSimpleWorld("completion");
        time = new TestTime(server);
        chat = new MessageAssertions(messages);
        service.restartCountdowns();
        drainConsole();
    }

    @AfterEach
    void finish() {
        if (cancellation != null) {
            HandlerList.unregisterAll(cancellation);
        }
        new TestTime(server).advanceTicks(2);
        items.forEach(Entity::remove);
        mobs.forEach(Entity::remove);
        for (var player : List.copyOf(server.getOnlinePlayers())) {
            player.kick();
        }
        server.unloadWorld(world, false);
        config.setSmartCleanEnabled(false);
        config.setItemMaxThreshold(2000);
        config.setMobMaxThreshold(1000);
        service.restartCountdowns();
    }

    @ParameterizedTest
    @ValueSource(strings = {"entities", "items", "all"})
    void consoleReceivesCompletionOnlyAfterLastBatchWithoutOnlinePlayers(String operation) {
        seed();
        assertThat(server.getOnlinePlayers()).isEmpty();
        assertThat(server.dispatchCommand(server.getConsoleSender(), "clean " + operation)).isTrue();
        assertThat(server.getConsoleSender().nextMessage()).contains("11");
        assertThat(drainConsole()).isEmpty();
        assertThat(service.isCleaningInProgress()).isTrue();
        time.advanceTicks(1);
        assertThat(service.isCleaningInProgress()).isTrue();
        assertThat(drainConsole()).isEmpty();
        time.advanceTicks(1);
        assertThat(drainConsole()).containsExactlyInAnyOrderElementsOf(expectedCompletion(operation));
        assertThat(service.isCleaningInProgress()).isFalse();
        assertRemoved(operation);
    }

    @Test
    void consoleReceivesChineseCompletionWithChineseFallback() {
        CleanerTestFixture.fallbackLanguage("zh");
        try {
            seed();
            assertThat(server.getOnlinePlayers()).isEmpty();
            assertThat(server.dispatchCommand(server.getConsoleSender(), "clean items")).isTrue();
            drainConsole();
            time.advanceTicks(2);
            assertThat(drainConsole()).containsExactly("[清理] 已清理 11 个地面物品！");
        } finally {
            CleanerTestFixture.fallbackLanguage("en");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"entities", "items", "all"})
    void playerReceivesOneCompletionAndObserverReceivesOwnLocale(String operation) {
        seed();
        var sender = addPlayer(Locale.US);
        var observer = addPlayer(Locale.SIMPLIFIED_CHINESE);
        drain(sender);
        assertThat(server.dispatchCommand(sender, "clean " + operation)).isTrue();
        assertStarted(sender, operation);
        time.advanceTicks(1);
        assertThat(sender.nextComponentMessage()).isNull();
        assertThat(observer.nextComponentMessage()).isNull();
        time.advanceTicks(1);
        assertCompletion(sender, operation);
        assertCompletion(observer, operation);
        assertThat(drainConsole()).isEmpty();
        assertRemoved(operation);
    }

    @ParameterizedTest
    @ValueSource(strings = {"entities", "items", "all"})
    void consoleReplyDoesNotReplaceThePlayerBroadcast(String operation) {
        seed();
        var observer = addPlayer(Locale.SIMPLIFIED_CHINESE);
        assertThat(server.dispatchCommand(server.getConsoleSender(), "clean " + operation)).isTrue();
        assertThat(server.getConsoleSender().nextMessage()).contains("11");
        time.advanceTicks(2);
        assertThat(drainConsole()).containsExactlyInAnyOrderElementsOf(expectedCompletion(operation));
        assertCompletion(observer, operation);
    }

    @ParameterizedTest
    @ValueSource(strings = {"entities", "items", "all"})
    void serviceMethodsWithoutSenderAreSilentAtConsole(String operation) {
        seed();
        var observer = addPlayer(Locale.US);
        switch (operation) {
            case "items" -> assertThat(service.forceCleanItems()).isEqualTo(11);
            case "entities" -> assertThat(service.forceCleanEntities()).isEqualTo(11);
            default -> assertThat(service.forceCleanAll()).containsExactly(11, 11);
        }
        time.advanceTicks(2);
        assertCompletion(observer, operation);
        assertThat(drainConsole()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"scheduled", "smart"})
    void automaticCleanupDoesNotAddConsoleOutput(String trigger) {
        seed();
        var observer = addPlayer(Locale.US);
        if (trigger.equals("smart")) {
            config.setSmartCleanEnabled(true);
            config.setItemMaxThreshold(10);
            config.setMobMaxThreshold(10);
            service.checkSmartClean();
            chat.assertMessage(observer, messages.key("cleaner.smart.clean.triggered"));
        } else {
            config.setItemCleanInterval(1);
            config.setEntityCleanInterval(1);
            service.restartCountdowns();
            service.tickItemClean();
            service.tickEntityClean();
            config.setItemCleanInterval(300);
            config.setEntityCleanInterval(600);
            service.restartCountdowns();
        }
        time.advanceTicks(2);
        assertCompletion(observer, "all");
        assertThat(drainConsole()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"entities", "items"})
    void consoleAndPlayerSenderGetCancellationWithoutAnyRemoval(String operation) {
        seed();
        var observer = addPlayer(Locale.US);
        cancellation = new Listener() {
            @EventHandler public void cancelItems(PreItemCleanEvent event) { event.setCancelled(true); }
            @EventHandler public void cancelEntities(PreEntityCleanEvent event) { event.setCancelled(true); }
        };
        server.getPluginManager().registerEvents(cancellation, server.getPluginManager().getPlugin("UltiTools"));
        assertThat(server.dispatchCommand(server.getConsoleSender(), "clean " + operation)).isTrue();
        assertThat(drainConsole()).hasSize(2).first().isEqualTo(consoleText("cleaner.clean.cancelled"));
        chat.assertMessage(observer, messages.key("cleaner.clean.cancelled"));
        assertThat(server.dispatchCommand(observer, "cleaner " + operation)).isTrue();
        chat.assertMessage(observer, messages.key("cleaner.clean.cancelled"));
        chat.assertMessage(observer, messages.key("cleaner.clean.started." + operation), Arg.string("count", "11"));
        time.advanceTicks(2);
        assertThat(observer.nextComponentMessage()).isNull();
        assertThat(drainConsole()).isEmpty();
        assertRemoved("none");
        assertThat(service.isCleaningInProgress()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"entities", "items", "all"})
    void emptyItemCleanupRepliesWithZeroWhileEmptyEntityCleanupIsSilent(String operation) {
        assertThat(server.dispatchCommand(server.getConsoleSender(), "clean " + operation)).isTrue();
        var console = drainConsole();
        if (!operation.equals("entities")) {
            assertThat(console).hasSize(2).first().isEqualTo(consoleText("cleaner.item.cleaned", Arg.string("count", "0")));
        } else {
            assertThat(console).hasSize(1);
        }
        assertThat(console.getLast()).contains("0");
        assertThat(service.isCleaningInProgress()).isFalse();
    }

    private void seed() {
        for (int index = 0; index < 11; index++) {
            var location = new Location(world, index, 64, 0);
            items.add(world.dropItem(location, new ItemStack(Material.COBBLESTONE)));
            mobs.add(world.spawn(location, Zombie.class));
        }
    }

    private PlayerMock addPlayer(Locale locale) {
        var player = server.addPlayer();
        player.setLocale(locale);
        player.setOp(true);
        drain(player);
        return player;
    }

    private void drain(PlayerMock player) {
        while (player.nextComponentMessage() != null) {
            continue;
        }
    }

    private List<String> drainConsole() {
        var lines = new ArrayList<String>();
        String message;
        while ((message = server.getConsoleSender().nextMessage()) != null) {
            lines.add(org.bukkit.ChatColor.stripColor(message));
        }
        return lines;
    }

    private void assertStarted(PlayerMock player, String operation) {
        if (operation.equals("all")) {
            chat.assertMessage(player, messages.key("cleaner.clean.started.all"),
                    Arg.string("items", "11"), Arg.string("entities", "11"));
        } else {
            chat.assertMessage(player, messages.key("cleaner.clean.started." + operation), Arg.string("count", "11"));
        }
    }

    private List<String> expectedCompletion(String operation) {
        return completionKeys(operation).stream().map(key -> consoleText(key, Arg.string("count", "11"))).toList();
    }

    private List<String> completionKeys(String operation) {
        return switch (operation) {
            case "items" -> List.of("cleaner.item.cleaned");
            case "entities" -> List.of("cleaner.entity.cleaned");
            default -> List.of("cleaner.item.cleaned", "cleaner.entity.cleaned");
        };
    }

    private String consoleText(String key, Arg... args) {
        return ConsoleText.render(messages, key, args);
    }

    private void assertCompletion(PlayerMock player, String operation) {
        completionKeys(operation).forEach(key -> chat.assertMessage(player, messages.key(key), Arg.string("count", "11")));
        assertThat(player.nextComponentMessage()).isNull();
    }

    private void assertRemoved(String operation) {
        var itemRemoved = operation.equals("items") || operation.equals("all");
        var mobRemoved = operation.equals("entities") || operation.equals("all");
        assertThat(items).allSatisfy(item -> assertThat(item.isValid()).isEqualTo(!itemRemoved));
        assertThat(mobs).allSatisfy(mob -> assertThat(mob.isValid()).isEqualTo(!mobRemoved));
    }
}
