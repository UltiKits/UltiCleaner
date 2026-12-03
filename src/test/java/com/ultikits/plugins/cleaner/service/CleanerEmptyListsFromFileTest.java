package com.ultikits.plugins.cleaner.service;

import com.ultikits.plugins.cleaner.CleanerTestFixture;
import com.ultikits.plugins.cleaner.UltiCleaner;
import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(UltiCleaner.class)
@DisplayName("An empty list in cleaner.yml no longer disables cleaning silently (#34)")
class CleanerEmptyListsFromFileTest {

    private static final List<String> DEFAULT_TYPES = Arrays.asList(
            "ZOMBIE", "SKELETON", "CREEPER", "SPIDER", "CAVE_SPIDER", "ENDERMAN", "WITCH", "SLIME", "PHANTOM");

    private static final String DEFAULT_WARN_LIST = "[60, 30, 10, 5, 3, 2, 1]";

    @Autowired private CleanerConfig config;
    @Autowired private CleanerService service;
    private byte[] original;
    private CleanerTestFixture log;

    @BeforeEach
    void setUp() throws IOException {
        original = Files.readAllBytes(file().toPath());
        log = new CleanerTestFixture();
    }

    @AfterEach
    void tearDown() throws IOException {
        log.close();
        CleanerTestFixture.fallbackLanguage("en");
        Files.write(file().toPath(), original);
        config.reload();
        service.reload();
    }

    private File file() {
        return CleanerTestFixture.moduleDirectory().resolve("config/cleaner.yml").toFile();
    }

    private CleanerConfig load(String yaml) throws IOException {
        // Lists that cannot bind must be read raw so the actual binder reports the bad entry.
        Files.writeString(file().toPath(), yaml);
        config.reload();
        return config;
    }

    private CleanerService start(CleanerConfig bound) {
        assertThat(bound).isSameAs(config);
        service.init();
        return service;
    }

    /** The entity types the service's next entity cleanup removes, as it resolved them from the loaded list. */
    @SuppressWarnings({"unchecked", "PMD.AvoidAccessibilityAlteration"}) // reads the resolved set the cleanup consults
    private static Set<EntityType> eligibleTypes(CleanerService service) throws Exception {
        Field field = CleanerService.class.getDeclaredField("entityTypesCache");
        field.setAccessible(true);
        return new HashSet<>((Set<EntityType>) field.get(service));
    }

    private static Set<EntityType> types(List<String> names) {
        Set<EntityType> result = new HashSet<>();
        for (String name : names) {
            result.add(EntityType.valueOf(name));
        }
        return result;
    }

    private List<String> moduleWarnings() {
        return log.moduleLogs(Level.WARNING);
    }

    @Test
    @DisplayName("entity.types: [] runs on the declared default types, the framework warns once naming key, value and default, and the file is unchanged")
    void anEmptyEntityTypesListUsesTheDefaultTypes() throws Exception {
        String yaml = "entity:\n  types: []\n";
        CleanerConfig config = load(yaml);

        assertThat(config.getEntityTypes()).as("the declared default list, not the empty one").isEqualTo(DEFAULT_TYPES);
        assertThat(log.frameworkWarnings()).as("one framework warning names the key, the value and the default")
                .filteredOn(w -> w.contains("entity.types")).singleElement().asString()
                .contains("[ULTI-5004]", "File 'config/cleaner.yml', key 'entity.types': the list is empty (found []) but the setting is "
                        + "declared @NotEmpty; using the declared default [ZOMBIE, SKELETON, CREEPER, SPIDER, CAVE_SPIDER, "
                        + "ENDERMAN, WITCH, SLIME, PHANTOM] in memory (the file is not changed)");
        assertThat(new String(Files.readAllBytes(file().toPath()), StandardCharsets.UTF_8))
                .as("the operator's file is not rewritten").contains("types: []");

        CleanerService service = start(config);

        assertThat(eligibleTypes(service)).as("the next entity cleanup removes the default types")
                .isEqualTo(types(DEFAULT_TYPES));
        assertThat(moduleWarnings()).as("the module has nothing to add for entity.types")
                .noneMatch(w -> w.contains("entity.types"));
    }

    @Test
    @DisplayName("control: a non-empty entity.types is used as written, with no framework warning about it")
    void aListedTypeIsUsedAsWritten() throws Exception {
        CleanerConfig config = load("entity:\n  types: [ZOMBIE]\n");

        assertThat(config.getEntityTypes()).containsExactly("ZOMBIE");
        assertThat(log.frameworkWarnings()).noneMatch(w -> w.contains("entity.types"));

        CleanerService service = start(config);

        assertThat(eligibleTypes(service)).containsExactly(EntityType.ZOMBIE);
        assertThat(moduleWarnings()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "zh"})
    @DisplayName("only unknown types: preserve per-name warnings and add one localized summary at enable and reload (#37)")
    void aListOfOnlyUnknownTypesCleansNothingAndNamesEachEntry(String language) throws Exception {
        CleanerTestFixture.fallbackLanguage(language);
        CleanerConfig config = load("entity:\n  types: [FOO, BAR]\n");
        byte[] before = Files.readAllBytes(file().toPath());
        String summary = "en".equals(language)
                ? "entity.types in config/cleaner.yml names no known entity type; scheduled and manual entity cleanup remove nothing."
                : "config/cleaner.yml 中的 entity.types 未指定任何已知实体类型；定时和手动实体清理均不会移除任何实体。";

        assertThat(config.getEntityTypes()).as("the framework cannot tell a type name from any other text").containsExactly("FOO", "BAR");
        assertThat(log.frameworkWarnings()).noneMatch(w -> w.contains("entity.types"));

        CleanerService service = start(config);

        assertThat(eligibleTypes(service)).isEmpty();
        List<String> firstLoadWarnings = moduleWarnings();
        assertThat(firstLoadWarnings).filteredOn(w -> w.contains("FOO") || w.contains("BAR")).hasSize(2);
        assertThat(firstLoadWarnings).filteredOn(w -> w.contains("entity.types")).containsExactly(summary);
        assertThat(firstLoadWarnings).hasSize(3);

        service.reload();

        assertThat(eligibleTypes(service)).isEmpty();
        List<String> bothLoadsWarnings = moduleWarnings();
        assertThat(bothLoadsWarnings).filteredOn(w -> w.contains("entity.types")).containsExactly(summary, summary);
        assertThat(bothLoadsWarnings).hasSize(6);
        assertThat(Files.readAllBytes(file().toPath())).as("cache loading never rewrites the operator's config").isEqualTo(before);

        config.setEntityTypes(Collections.singletonList("ZOMBIE"));
        service.reload();
        assertThat(eligibleTypes(service)).containsExactly(EntityType.ZOMBIE);
        assertThat(moduleWarnings()).hasSize(6);
    }

    @Test
    @DisplayName("a mixed list retains its known types and only warns about its unknown entry")
    void aMixedEntityTypesListDoesNotWarnThatCleanupRemovesNothing() throws Exception {
        CleanerConfig config = load("entity:\n  types: [ZOMBIE, FOO]\n");
        byte[] before = Files.readAllBytes(file().toPath());

        CleanerService service = start(config);
        service.reload();

        assertThat(eligibleTypes(service)).containsExactly(EntityType.ZOMBIE);
        assertThat(moduleWarnings()).hasSize(2).allMatch(w -> w.contains("FOO"));
        assertThat(Files.readAllBytes(file().toPath())).isEqualTo(before);
    }

    @Test
    @DisplayName("raw empty and null lists do not receive the non-empty unknown-list summary")
    void rawEmptyAndNullListsDoNotReceiveTheSummary() throws Exception {
        CleanerConfig config = load("entity:\n  types: [ZOMBIE]\n");
        config.setEntityTypes(Collections.<String>emptyList());

        CleanerService service = start(config);
        assertThat(eligibleTypes(service)).isEmpty();
        assertThat(moduleWarnings()).isEmpty();

        config.setEntityTypes(null);
        service.reload();
        assertThat(eligibleTypes(service)).isEmpty();
        assertThat(moduleWarnings()).isEmpty();
    }

    @Test
    @DisplayName("item.warn-times: [] and entity.warn-times: [abc] each give exactly one module warning, no @NotEmpty warning from the framework, and the default countdown list")
    void emptyWarnTimesKeepTheModulesOwnDefaultWithWarning() throws Exception {
        CleanerConfig config = load("item:\n  warn-times: []\nentity:\n  warn-times: [abc]\n");

        assertThat(config.getItemWarnTimes()).as("the framework binds the empty list as it is").isEmpty();
        assertThat(config.getEntityWarnTimes()).as("an unbindable element is skipped, leaving nothing").isEmpty();
        assertThat(log.frameworkWarnings()).as("nothing about item.warn-times: the field carries no @NotEmpty")
                .noneMatch(w -> w.contains("item.warn-times"));
        assertThat(log.frameworkWarnings()).as("the framework names the skipped element and nothing else for entity.warn-times")
                .filteredOn(w -> w.contains("entity.warn-times"))
                .singleElement().satisfies(w -> assertThat(w).contains("entity.warn-times[0]").contains("abc"));

        start(config);

        assertThat(moduleWarnings()).filteredOn(w -> w.contains("item.warn-times")).singleElement()
                .satisfies(w -> assertThat(w).contains(DEFAULT_WARN_LIST));
        assertThat(moduleWarnings()).filteredOn(w -> w.contains("entity.warn-times")).singleElement()
                .satisfies(w -> assertThat(w).contains(DEFAULT_WARN_LIST));
    }

    @Test
    @DisplayName("neither warn-times field declares @NotEmpty, and entity.types still does")
    void theDeclarationsAreWhatTheTextsSay() throws Exception {
        assertThat(CleanerConfig.class.getDeclaredField("entityTypes")
                .isAnnotationPresent(com.ultikits.ultitools.annotations.config.NotEmpty.class)).isTrue();
        for (String field : new String[] {"itemWarnTimes", "entityWarnTimes"}) {
            assertThat(CleanerConfig.class.getDeclaredField(field)
                    .isAnnotationPresent(com.ultikits.ultitools.annotations.config.NotEmpty.class)).as(field).isFalse();
        }
    }
}
