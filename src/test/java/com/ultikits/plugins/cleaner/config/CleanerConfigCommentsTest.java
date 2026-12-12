package com.ultikits.plugins.cleaner.config;

import com.ultikits.plugins.cleaner.UltiCleaner;
import com.ultikits.plugins.cleaner.CleanerTestFixture;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import com.ultikits.plugins.cleaner.i18n.CatalogueText;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(UltiCleaner.class)
@DisplayName("cleaner.yml writes its comments in the server's language (#33)")
class CleanerConfigCommentsTest {

    /** The 34 settings' paths, in declaration order; the comment's catalogue key is derived from the path. */
    private static final List<String> PATHS = Arrays.asList(
            "item.enabled",
            "item.interval",
            "item.warn-times",
            "item.whitelist",
            "item.ignore-named",
            "item.ignore-recent",
            "entity.enabled",
            "entity.interval",
            "entity.warn-times",
            "entity.types",
            "entity.whitelist-named",
            "entity.whitelist-leashed",
            "entity.whitelist-tamed",
            "entity.whitelist-persistent",
            "worlds.blacklist",
            "smart.enabled",
            "smart.item-threshold",
            "smart.mob-threshold",
            "smart.cooldown",
            "batch.size",
            "batch.show-progress",
            "tps.adaptive-enabled",
            "tps.sample-window",
            "tps.low-threshold",
            "tps.critical-threshold",
            "tps.low-reduction",
            "tps.critical-reduction",
            "messages.warn",
            "messages.entity-warn",
            "messages.item-cleaned",
            "messages.entity-cleaned",
            "messages.smart-triggered",
            "messages.clean-progress",
            "messages.clean-cancelled");

    @Autowired private UltiCleaner module;
    private byte[] original;

    @BeforeEach
    void startWithNoConfigFile() throws IOException {
        original = Files.readAllBytes(file().toPath());
        Files.delete(file().toPath());
    }

    @AfterEach
    void restoreConfig() throws IOException {
        Files.write(file().toPath(), original);
        CleanerTestFixture.fallbackLanguage("en");
    }

    private static String commentKey(String path) {
        return "cleaner.cleaner.config.comment." + path.replace('-', '.');
    }

    private File file() {
        return CleanerTestFixture.moduleDirectory().resolve("config/cleaner.yml").toFile();
    }

    private String read() throws IOException {
        return new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8);
    }

    private CleanerConfig load(String language) throws IOException {
        CleanerTestFixture.fallbackLanguage(language);
        CleanerConfig config = new CleanerConfig();
        config.init(module);
        return config;
    }

    /**
     * The comment line directly above the line of {@code path} (a dotted path: its section line, then the
     * leaf line below it), without its indentation and leading {@code # }.
     */
    private static String commentAbove(String text, String path) {
        return commentAbove(text, path, 1);
    }

    private static String commentAbove(String text, String path, int linesAbove) {
        String[] lines = text.split("\\R");
        String[] parts = path.split("\\.");
        int from = 0;
        for (int p = 0; p < parts.length; p++) {
            boolean found = false;
            for (int i = from; i < lines.length; i++) {
                String trimmed = lines[i].trim();
                boolean topLevel = lines[i].length() == trimmed.length();
                if (trimmed.startsWith(parts[p] + ":") && (p == 0) == topLevel) {
                    from = i + 1;
                    found = true;
                    if (p == parts.length - 1) {
                        String above = lines[i - linesAbove].trim();
                        return above.startsWith("# ") ? above.substring(2) : above;
                    }
                    break;
                }
            }
            if (!found) {
                throw new AssertionError("no line for " + path + " in:\n" + text);
            }
        }
        throw new AssertionError("unreachable");
    }

    @Test
    @DisplayName("a fresh install under fallback-language: en writes the English comment above every one of the 34 keys")
    void freshInstallWritesEnglishComments() throws IOException {
        load("en");

        String text = read();
        for (String path : PATHS) {
            assertThat(commentAbove(text, path)).as("comment above " + path)
                    .isEqualTo(CatalogueText.text("en", commentKey(path)));
        }
        assertThat(text).as("no Chinese comment is written").doesNotContainPattern("#.*[\\u4e00-\\u9fff]");
    }

    @Test
    @DisplayName("a fresh install under fallback-language: zh writes the Chinese comment above every one of the 34 keys")
    void freshInstallWritesChineseComments() throws IOException {
        load("zh");

        String text = read();
        for (String path : PATHS) {
            assertThat(commentAbove(text, path)).as("comment above " + path)
                    .isEqualTo(CatalogueText.text("zh", commentKey(path)));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "zh"})
    void freshInstallExplainsEveryBroadcastOverride(String language) throws IOException {
        load(language);

        String text = read();
        String guidance = language.equals("en")
                ? "Leave the value blank or null to use built-in text (each player's language with language: auto). "
                        + "Set custom text here to override it for all recipients; supports & color codes and applicable "
                        + "{…} parameters. Defaults: messages/reference/."
                : "留空或设为 null 时使用内置文案（language: auto 时按每位玩家的语言显示）。"
                        + "在此填写自定义文案可覆盖全服，支持 & 色码与适用的 {…} 参数。默认文案见 messages/reference/。";
        for (String path : PATHS.stream().filter(path -> path.startsWith("messages.")).toList()) {
            assertThat(commentAbove(text, path)).as("%s comment above %s", language, path).endsWith(guidance);
        }
    }

    @ParameterizedTest(name = "operator note below generated comment: {0}")
    @ValueSource(booleans = {false, true})
    @DisplayName("an upgrade switches recognized comments and keeps the operator's note and values")
    void upgradeSwitchesOnlyRecognizedCommentsAndKeepsTheValues(boolean noteBelowGeneratedComment) throws IOException {
        load("zh");
        String zhFile = read();
        String oldIntervalComment = "清理间隔（秒）";
        String operatorNote = "Operator note: keep this";
        String intervalComments = noteBelowGeneratedComment
                ? "\n  # " + oldIntervalComment + "\n  # " + operatorNote
                : "\n  # " + operatorNote + "\n  # " + oldIntervalComment;
        int noteLinesAbove = noteBelowGeneratedComment ? 1 : 2;
        String edited = zhFile.replace("\n  # " + oldIntervalComment + "\n  interval: 300",
                        intervalComments + "\n  interval: 450")
                .replaceFirst("(?m)^(\\s*)size: 50$", "$1size: 25")
                .replace("\n  # " + commentAbove(zhFile, "messages.warn") + "\n  warn: null",
                        "\n  # 清理警告消息 ({TIME}为剩余秒数)\n  warn: '&aWarning: {TIME}'");
        assertThat(commentAbove(edited, "item.interval", noteLinesAbove)).isEqualTo(operatorNote);
        Files.write(file().toPath(), edited.getBytes(StandardCharsets.UTF_8));

        CleanerConfig first = load("en");

        String afterFirst = read();
        assertThat(commentAbove(afterFirst, "item.interval", noteLinesAbove))
                .as("the operator's note").isEqualTo(operatorNote);
        for (String path : PATHS) {
            boolean coveredByOperatorNote = noteBelowGeneratedComment && path.equals("item.interval");
            String expected = coveredByOperatorNote ? oldIntervalComment : CatalogueText.text("en", commentKey(path));
            assertThat(commentAbove(afterFirst, path, coveredByOperatorNote ? 2 : 1))
                    .as("generated comment above " + path).isEqualTo(expected);
        }
        assertThat(afterFirst).contains("\n  interval: 450\n");
        assertThat(first.getItemCleanInterval()).as("the operator's interval").isEqualTo(450);
        assertThat(first.getCleanBatchSize()).as("the operator's batch size").isEqualTo(25);
        assertThat(first.getWarnMessage()).as("the operator's broadcast override").isEqualTo("&aWarning: {TIME}");

        load("en");

        assertThat(read()).as("the second start").isEqualTo(afterFirst);
    }
}
