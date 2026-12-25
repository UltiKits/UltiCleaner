package com.ultikits.plugins.cleaner;

import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.plugins.cleaner.config.RemovedConfigKeys;
import com.ultikits.plugins.cleaner.service.CleanerService;
import com.ultikits.plugins.cleaner.utils.ConsoleText;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.ServerMock;

import java.nio.file.Files;
import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(UltiCleaner.class)
class RemovedKeyWarningLanguageTest {
    @Autowired private UltiCleaner module;
    @Autowired private CleanerConfig config;
    @Autowired private CleanerService service;
    @Autowired private Messages messages;

    @ParameterizedTest
    @ValueSource(strings = {"en", "zh"})
    void allMappedWarningsFollowFallbackAtEnableAndReload(String language, ServerMock server) throws Exception {
        var file = module.operatorConfigFile();
        var original = Files.readString(file.toPath());
        CleanerTestFixture.fallbackLanguage(language);
        try (var log = new CleanerTestFixture()) {
            var yaml = original.replaceFirst("(?m)^messages:$", "messages:\n  prefix: '&a[Cleaner]'") + """
                    \nchunk:
                      enabled: false
                      max-distance: 20
                      batch-size: 5
                      timeout: 5
                    """;
            Files.writeString(file.toPath(), yaml);
            var expected = RemovedConfigKeys.removedKeys().entrySet().stream().map(entry ->
                    ConsoleText.render(messages, "cleaner.removed.key.warning",
                            Arg.string("file", file.getPath()), Arg.string("key", entry.getKey()),
                            Arg.text("reason", Text.of(messages.key(entry.getValue()))))).toList();
            assertThat(expected).hasSize(5);
            assertThat(expected.getFirst()).contains("messages.prefix", file.getPath(), "UltiCleaner");
            if (language.equals("zh")) {
                assertThat(expected.getFirst()).containsPattern("[\\p{IsHan}]");
            } else {
                assertThat(expected.getFirst()).contains("Delete the key");
            }
            assertThat(module.registerSelf()).isTrue();
            assertThat(log.moduleLogs(Level.WARNING)).containsExactlyElementsOf(expected);
            log.clear();
            assertThat(server.dispatchCommand(server.getConsoleSender(), "ul reload UltiCleaner")).isTrue();
            assertThat(log.moduleLogs(Level.WARNING)).containsExactlyElementsOf(expected);
            log.clear();
            Files.writeString(file.toPath(), original);
            assertThat(server.dispatchCommand(server.getConsoleSender(), "ul reload UltiCleaner")).isTrue();
            assertThat(log.moduleLogs(Level.WARNING)).isEmpty();
        } finally {
            Files.writeString(file.toPath(), original);
            CleanerTestFixture.fallbackLanguage("en");
            config.reload();
            service.restartCountdowns();
        }
    }
}
