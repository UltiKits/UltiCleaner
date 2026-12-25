package com.ultikits.plugins.cleaner.commands;

import com.ultikits.plugins.cleaner.UltiCleaner;
import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.plugins.cleaner.service.CleanerService;
import com.ultikits.plugins.cleaner.service.TpsAwareScheduler;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.beans.BeanOverrides;
import com.ultikits.ultitools.testkit.beans.ConfigureTestBeans;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import com.ultikits.ultitools.testkit.text.MessageAssertions;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Locale;
import java.util.Map;

import static com.ultikits.ultitools.text.Arg.string;
import static com.ultikits.ultitools.text.Arg.text;
import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(value = UltiCleaner.class, config = {
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "tps.low-reduction", value = "35"),
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "tps.critical-reduction", value = "62")
})
class CleanCommandTest {
    @Autowired private CleanerService cleaner;
    @Autowired private CleanerConfig config;
    @Autowired private Messages messages;
    private CleanerReplies replies;
    private ServerMock server;
    private PlayerMock player;
    private MessageAssertions chat;

    @ConfigureTestBeans
    static void replaceCleanerService(BeanOverrides beans) {
        beans.replace(UltiCleaner.class, CleanerService.class, new CleanerReplies());
    }

    @BeforeEach
    void setUp(ServerMock server) {
        this.server = server;
        replies = (CleanerReplies) cleaner;
        replies.cleaning = false;
        replies.operation = null;
        replies.sender = null;
        replies.tps = null;
        replies.calls = 0;
        chat = new MessageAssertions(messages);
        player = server.addPlayer();
        player.setOp(true);
        player.setLocale(Locale.US);
        while (player.nextComponentMessage() != null) {
            continue;
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"items", "entities", "all"})
    void dispatchesEachCleanupWithTheRealSenderAndBlocksWhileBusy(String operation) {
        run("clean " + operation);
        assertThat(replies.operation).isEqualTo(operation);
        assertThat(replies.sender).isSameAs(player);
        assertThat(replies.calls).isOne();
        if (operation.equals("all")) {
            chat.assertMessage(player, messages.key("cleaner.clean.started.all"), string("items", "100"),
                    string("entities", "50"));
        } else {
            chat.assertMessage(player, messages.key("cleaner.clean.started." + operation),
                    string("count", operation.equals("items") ? "100" : "50"));
        }
        assertThat(player.nextComponentMessage()).isNull();
        replies.cleaning = true;
        run("cleaner " + operation);
        chat.assertMessage(player, messages.key("cleaner.clean.in.progress"));
        assertThat(replies.calls).isOne();
        assertThat(player.nextComponentMessage()).isNull();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void statisticsIncludeLoadedChunksButNotUnloadableChunks(boolean withTps) {
        if (withTps) {
            replies.tps = tps(false, false);
        }
        run("clean check");
        chat.assertMessage(player, messages.key("cleaner.stats.title"));
        chat.assertMessage(player, messages.key("cleaner.stats.items"), string("count", "100"));
        chat.assertMessage(player, messages.key("cleaner.stats.mobs"), string("count", "50"));
        chat.assertMessage(player, messages.key("cleaner.stats.total"), string("count", "175"));
        chat.assertMessage(player, messages.key("cleaner.stats.chunks.loaded"), string("count", "12"));
        if (withTps) {
            chat.assertMessage(player, messages.key("cleaner.stats.tps"), text("tps", replies.tps.getTpsStatusText()));
        }
        assertThat(player.nextComponentMessage()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"false, false, false", "true, false, false", "false, true, false", "false, true, true"})
    void statusIncludesRealThresholdWarningAndNoExtraLines(boolean busy, boolean low, boolean critical) {
        replies.cleaning = busy;
        if (low || critical) {
            replies.tps = tps(low, critical);
        }
        run("clean status");
        chat.assertMessage(player, messages.key("cleaner.status.title"));
        chat.assertMessage(player, messages.key("cleaner.status.next.item.clean"), string("time", "123"));
        chat.assertMessage(player, messages.key("cleaner.status.next.entity.clean"), string("time", "456"));
        chat.assertMessage(player, messages.key(busy ? "cleaner.status.cleaning" : "cleaner.status.idle"));
        if (replies.tps != null) {
            chat.assertMessage(player, messages.key("cleaner.status.tps"), text("tps", replies.tps.getTpsStatusText()));
            chat.assertMessage(player, messages.key(critical ? "cleaner.status.tps.critical" : "cleaner.status.tps.low"),
                    string("percent", critical ? "62" : "35"));
        }
        assertThat(player.nextComponentMessage()).isNull();
    }

    @ParameterizedTest
    @CsvSource({
            "false, true, en, Scheduled item cleanup: Off, Next entity cleanup: 456 seconds",
            "true, false, en, Next item cleanup: 123 seconds, Scheduled entity cleanup: Off",
            "false, false, zh, 定时物品清理: 已关闭, 定时实体清理: 已关闭"
    })
    void statusShowsOffInsteadOfAFrozenCountdown(boolean items, boolean entities, String locale,
                                                 String itemLine, String entityLine) {
        player.setLocale(Locale.forLanguageTag(locale));
        config.setItemCleanEnabled(items);
        config.setEntityCleanEnabled(entities);
        try {
            run("clean status");
            chat.assertMessage(player, messages.key("cleaner.status.title"));
            var plain = PlainTextComponentSerializer.plainText();
            assertThat(plain.serialize(player.nextComponentMessage())).isEqualTo(itemLine);
            assertThat(plain.serialize(player.nextComponentMessage())).isEqualTo(entityLine);
            chat.assertMessage(player, messages.key("cleaner.status.idle"));
            assertThat(player.nextComponentMessage()).isNull();
        } finally {
            config.setItemCleanEnabled(true);
            config.setEntityCleanEnabled(true);
        }
    }

    @ParameterizedTest
    @CsvSource({"clean,en,=== UltiCleaner Help ===", "cleaner help,zh,=== UltiCleaner 帮助 ==="})
    void localizedHelpHasExactlyFiveSubcommands(String command, String locale, String title) {
        player.setLocale(Locale.forLanguageTag(locale));
        run(command);
        var key = messages.key("cleaner.cmd.help.title");
        assertThat(PlainTextComponentSerializer.plainText().serialize(messages.render(key, player))).isEqualTo(title);
        chat.assertMessage(player, key);
        for (String operation : new String[]{"items", "entities", "all", "check", "status"}) {
            chat.assertMessage(player, messages.key("cleaner.cmd.help." + operation));
        }
        assertThat(player.nextComponentMessage()).isNull();
    }

    @Test
    void registeredTreeSuggestsOnlyTheSupportedCommands() {
        run("clean");
        assertThat(server.getCommandMap().getCommand("clear")).isNotSameAs(server.getCommandMap().getCommand("clean"));
        assertThat(server.getCommandMap().tabComplete(player, "clean "))
                .contains("items", "entities", "all", "check", "status").doesNotContain("chunks");
        assertThat(server.getCommandMap().tabComplete(player, "clean CH")).containsExactly("check");
        assertThat(server.getCommandMap().tabComplete(player, "clean items extra")).isEmpty();
        assertThat(server.getCommandMap().tabComplete(player, "clean chunks")).isEmpty();
    }

    private TpsAwareScheduler tps(boolean low, boolean critical) {
        return new TpsAwareScheduler() {
            @Override public boolean isLowTps() { return low; }
            @Override public boolean isCriticalTps() { return critical; }
            @Override public Text getTpsStatusText() {
                return Text.of(messages.key("cleaner.tps.status.normal"), string("tps", "20.00"));
            }
        };
    }

    private void run(String command) {
        assertThat(server.dispatchCommand(player, command)).isTrue();
    }

    private static final class CleanerReplies extends CleanerService {
        private CommandSender sender;
        private String operation;
        private int calls;
        private boolean cleaning;
        private TpsAwareScheduler tps;

        @Override public void init() { }
        @Override public void shutdown() { }
        @Override public boolean isCleaningInProgress() { return cleaning; }
        @Override public int getItemCountdown() { return 123; }
        @Override public int getEntityCountdown() { return 456; }
        @Override public int getTotalLoadedChunks() { return 12; }
        @Override public Map<String, Integer> getEntityCounts() { return Map.of("items", 100, "mobs", 50, "total", 175); }
        @Override public TpsAwareScheduler getTpsScheduler() { return tps; }
        @Override public int forceCleanItems(CommandSender target) { record("items", target); return 100; }
        @Override public int forceCleanEntities(CommandSender target) { record("entities", target); return 50; }
        @Override public int[] forceCleanAll(CommandSender target) { record("all", target); return new int[]{100, 50}; }

        private void record(String operation, CommandSender sender) {
            this.operation = operation;
            this.sender = sender;
            calls++;
        }
    }
}
