package com.ultikits.plugins.cleaner;

import com.ultikits.plugins.cleaner.config.BroadcastTemplate;
import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.plugins.cleaner.service.CleanerService;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import com.ultikits.ultitools.testkit.text.MessageAssertions;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.configuration.ConfigurationSection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockbukkit.mockbukkit.ServerMock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(value = UltiCleaner.class, config = {
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "item.interval", value = "10"),
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "item.warn-times", value = "[9]")
})
class CleanerConfigTextTest {
    @Autowired private UltiCleaner module;
    @Autowired private CleanerConfig config;
    @Autowired private CleanerService cleaner;
    @Autowired private Messages messages;

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {
            "&c[清理] &f地面物品将在 &e{TIME} &f秒后清理！",
            "&c[Cleaner] &fGround items will be cleaned in &e{TIME} &fseconds!"
    })
    void builtInBroadcastValuesAreNotWrittenBack(String saved, ServerMock server) throws Exception {
        var file = module.operatorConfigFile();
        var original = Files.readAllBytes(file.toPath());
        try {
            var values = setWarning(saved);
            registerAndReload(server, values);
            var english = server.addPlayer();
            english.setLocale(Locale.US);
            var chinese = server.addPlayer();
            chinese.setLocale(Locale.SIMPLIFIED_CHINESE);
            cleaner.tickItemClean();
            var assertions = new MessageAssertions(messages);
            var key = messages.key("cleaner.item.warn");
            assertions.assertMessage(english, key, Arg.string("time", "9"));
            assertions.assertMessage(chinese, key, Arg.string("time", "9"));
            english.kick();
            chinese.kick();
            assertRetainedValues(values);
        } finally {
            Files.write(file.toPath(), original);
            config.reload();
        }
    }

    @Test
    void customWarningRespectsLegacyColourAndRetainsConfiguredValues(ServerMock server) throws Exception {
        var file = module.operatorConfigFile();
        var original = Files.readAllBytes(file.toPath());
        try {
            var values = setWarning("&A<TIME> {TIME}!");
            registerAndReload(server, values);
            var english = server.addPlayer();
            english.setLocale(Locale.US);
            var chinese = server.addPlayer();
            chinese.setLocale(Locale.SIMPLIFIED_CHINESE);
            cleaner.tickItemClean();
            var expected = Component.text("<TIME> 9!", NamedTextColor.GREEN);
            assertThat(english.nextComponentMessage()).isEqualTo(expected);
            assertThat(chinese.nextComponentMessage()).isEqualTo(expected);
            english.kick();
            chinese.kick();
            assertThat(config.getWarnMessage()).isEqualTo("&A<TIME> {TIME}!");
            assertRetainedValues(values);
        } finally {
            Files.write(file.toPath(), original);
            config.reload();
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            ITEM_WARNING | warn | cleaner.item.warn | item_warn
            ENTITY_WARNING | entity-warn | cleaner.entity.warn | entity_warn
            ITEM_CLEANED | item-cleaned | cleaner.item.cleaned | item_cleaned
            ENTITY_CLEANED | entity-cleaned | cleaner.entity.cleaned | entity_cleaned
            SMART_TRIGGERED | smart-triggered | cleaner.smart.clean.triggered | smart_clean_triggered
            PROGRESS | clean-progress | cleaner.clean.progress | clean_progress
            CANCELLED | clean-cancelled | cleaner.clean.cancelled | clean_cancelled
            """)
    void eachTemplateTreatsHistoricalAndBlankValuesAsBuiltInAndPreservesAnEdit(
            BroadcastTemplate template, String leaf, String key, String historicalKey, ServerMock server)
            throws Exception {
        var file = module.operatorConfigFile();
        var original = Files.readString(file.toPath());
        var english = server.addPlayer();
        english.setLocale(Locale.US);
        var chinese = server.addPlayer();
        chinese.setLocale(Locale.SIMPLIFIED_CHINESE);
        while (english.nextComponentMessage() != null) {
            continue;
        }
        while (chinese.nextComponentMessage() != null) {
            continue;
        }
        Map<String, Integer> numbers = switch (template) {
            case ITEM_WARNING, ENTITY_WARNING -> Map.of("time", 9);
            case ITEM_CLEANED, ENTITY_CLEANED -> Map.of("count", 3);
            case PROGRESS -> Map.of("current", 3, "total", 5);
            default -> Map.of();
        };
        var args = numbers.entrySet().stream().map(entry -> Arg.string(entry.getKey(), entry.getValue().toString()))
                .toArray(Arg[]::new);
        var assertions = new MessageAssertions(messages);
        try {
            for (String locale : new String[]{"en", "zh"}) {
                try (var stream = getClass().getResourceAsStream("/legacy-broadcasts/" + locale + ".yml");
                     var reader = new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)) {
                    var legacy = YamlConfiguration.loadConfiguration(reader).getString(historicalKey);
                    assertThat(legacy).isNotEmpty();
                    registerAndReload(server, setMessage(leaf, legacy));
                }
                messages.send(english, template.text(config, messages, numbers));
                messages.send(chinese, template.text(config, messages, numbers));
                assertions.assertMessage(english, messages.key(key), args);
                assertions.assertMessage(chinese, messages.key(key), args);
            }
            for (String blank : new String[]{"", "   "}) {
                registerAndReload(server, setMessage(leaf, blank));
                messages.send(english, template.text(config, messages, numbers));
                messages.send(chinese, template.text(config, messages, numbers));
                assertions.assertMessage(english, messages.key(key), args);
                assertions.assertMessage(chinese, messages.key(key), args);
            }
            var tokens = numbers.keySet().stream().sorted().toList();
            var custom = "&A<custom>" + tokens.stream().map(name -> " {" + name.toUpperCase(Locale.ROOT) + "}")
                    .collect(java.util.stream.Collectors.joining());
            var expected = Component.text("<custom>" + tokens.stream().map(name -> " " + numbers.get(name))
                    .collect(java.util.stream.Collectors.joining()), NamedTextColor.GREEN);
            registerAndReload(server, setMessage(leaf, custom));
            messages.send(english, template.text(config, messages, numbers));
            messages.send(chinese, template.text(config, messages, numbers));
            assertThat(english.nextComponentMessage()).isEqualTo(expected);
            assertThat(chinese.nextComponentMessage()).isEqualTo(expected);
        } finally {
            english.kick();
            chinese.kick();
            Files.writeString(file.toPath(), original);
            config.reload();
        }
    }

    @Test
    void moduleDoesNotCallConfigSave() throws Exception {
        try (var sources = Files.walk(Path.of("src/main/java"))) {
            var javaFiles = sources.filter(path -> path.toString().endsWith(".java")).toList();
            assertThat(javaFiles).anySatisfy(path -> assertThat(path.getFileName().toString())
                    .isEqualTo("UltiCleaner.java"));
            for (var path : javaFiles) {
                assertThat(Files.readString(path)).as(path.toString()).doesNotContainPattern("\\.save\\s*\\(");
            }
        }
    }

    private Map<String, Object> setWarning(String value) throws IOException {
        return setMessage("warn", value);
    }

    private Map<String, Object> setMessage(String leaf, String value) throws IOException {
        var file = module.operatorConfigFile();
        var content = Files.readString(file.toPath());
        var messageSection = Pattern.compile("(?ms)^messages:\\R(.*?)(?=^\\S|\\z)").matcher(content);
        assertThat(messageSection.find()).as("messages section exists").isTrue();
        var messageLine = Pattern.compile("(?m)^  " + Pattern.quote(leaf) + ":.*(?:\\R|\\z)")
                .matcher(messageSection.group(1));
        assertThat(messageLine.find()).as("messages." + leaf + " exists").isTrue();
        var replacement = value == null ? "" : "  " + leaf + ": '" + value.replace("'", "''") + "'\n";
        var updated = messageLine.replaceFirst(Matcher.quoteReplacement(replacement));
        Files.writeString(file.toPath(), content.substring(0, messageSection.start(1)) + updated
                + content.substring(messageSection.end(1)));
        var yaml = YamlConfiguration.loadConfiguration(file);
        var values = new LinkedHashMap<>(yaml.getValues(true));
        values.values().removeIf(ConfigurationSection.class::isInstance);
        return values;
    }

    private void registerAndReload(ServerMock server, Map<String, Object> values) throws IOException {
        config.reload();
        assertThat(module.registerSelf()).isTrue();
        assertRetainedValues(values);
        assertThat(server.dispatchCommand(server.getConsoleSender(), "ul reload UltiCleaner")).isTrue();
        assertRetainedValues(values);
    }

    private void assertRetainedValues(Map<String, Object> values) {
        var yaml = YamlConfiguration.loadConfiguration(module.operatorConfigFile());
        values.forEach((path, value) -> assertThat(yaml.get(path)).as(path).isEqualTo(value));
    }
}
