package com.ultikits.plugins.cleaner.i18n;

import com.ultikits.plugins.cleaner.CleanerTestFixture;
import com.ultikits.plugins.cleaner.UltiCleaner;
import com.ultikits.plugins.cleaner.commands.CleanCommand;
import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.plugins.cleaner.service.CleanerService;
import com.ultikits.plugins.cleaner.service.TpsAwareScheduler;
import com.ultikits.plugins.cleaner.utils.ConsoleText;
import com.ultikits.plugins.cleaner.utils.ServerTypeUtil;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.command.CmdExecutor;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import com.ultikits.ultitools.testkit.text.MessageAssertions;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(value = UltiCleaner.class, config = {
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "tps.adaptive-enabled", value = "false")
})
class CleanerTextLanguageTest {
    @Autowired private UltiCleaner module;
    @Autowired private CleanerConfig config;
    @Autowired private CleanerService service;
    @Autowired private TpsAwareScheduler scheduler;
    @Autowired private Messages messages;

    @AfterEach
    void restore() throws Exception {
        CleanerTestFixture.fallbackLanguage("en");
        config.reload();
        service.restartCountdowns();
    }

    @Test
    void commandDescriptionRendersForTheReader(ServerMock server) {
        var description = CleanCommand.class.getAnnotation(CmdExecutor.class).description();
        var key = messages.key(description);
        var player = server.addPlayer();
        try {
            player.setLocale(Locale.US);
            var plain = PlainTextComponentSerializer.plainText();
            assertThat(plain.serialize(messages.render(key, player))).isEqualTo("Clean up ground items and entities");
            player.setLocale(Locale.SIMPLIFIED_CHINESE);
            assertThat(plain.serialize(messages.render(key, player))).isEqualTo("清理地面物品和实体");
        } finally {
            player.kick();
        }
    }

    @Test
    void startupLogsAndTpsStatusUseFallbackIndependentlyOfPlayerLocale(ServerMock server) {
        CleanerTestFixture.fallbackLanguage("zh");
        try (var log = new CleanerTestFixture()) {
            module.registerSelf();
            var software = Arg.string("server", ServerTypeUtil.getServerSoftware());
            assertThat(log.moduleLogs(Level.INFO)).containsExactly(
                    ConsoleText.render(messages, "cleaner.log.server.detected", software),
                    ConsoleText.render(messages, "cleaner.log.tps.monitor.initialized", software),
                    "UltiCleaner 已启用！");
        }
        assertThat(LegacyComponentSerializer.legacySection()
                .serialize(messages.render(scheduler.getTpsStatusText(), Audience.empty()))).contains("§a", "正常");
        var player = server.addPlayer();
        try {
            player.setOp(true);
            player.setLocale(Locale.US);
            while (player.nextComponentMessage() != null) {
                continue;
            }
            assertThat(server.dispatchCommand(player, "clean status")).isTrue();
            var chat = new MessageAssertions(messages);
            chat.assertMessage(player, messages.key("cleaner.status.title"));
            chat.assertMessage(player, messages.key("cleaner.status.next.item.clean"), Arg.string("time", "300"));
            chat.assertMessage(player, messages.key("cleaner.status.next.entity.clean"), Arg.string("time", "600"));
            chat.assertMessage(player, messages.key("cleaner.status.idle"));
            chat.assertMessage(player, messages.key("cleaner.status.tps"), Arg.text("tps", scheduler.getTpsStatusText()));
            assertThat(player.nextComponentMessage()).isNull();
        } finally {
            player.kick();
        }
    }

    @Test
    void unknownEntityTypeAndNoCleanupSummaryUseFallbackLanguage() {
        CleanerTestFixture.fallbackLanguage("zh");
        config.setEntityTypes(List.of("NOT_A_TYPE"));
        try (var log = new CleanerTestFixture()) {
            service.init();
            assertThat(log.moduleLogs(Level.WARNING)).containsExactly(
                    ConsoleText.render(messages, "cleaner.log.unknown.entity.type", Arg.string("type", "NOT_A_TYPE")),
                    "config/cleaner.yml 中的 entity.types 未指定任何已知实体类型；定时和手动实体清理均不会移除任何实体。");
        }
    }
}
