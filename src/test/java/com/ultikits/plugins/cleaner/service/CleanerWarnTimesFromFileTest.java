package com.ultikits.plugins.cleaner.service;

import com.ultikits.plugins.cleaner.CleanerTestFixture;
import com.ultikits.plugins.cleaner.UltiCleaner;
import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Scheduled;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.text.MessageAssertions;
import com.ultikits.ultitools.testkit.time.TestTime;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(UltiCleaner.class)
@DisplayName("Countdown warnings fire for warn-times bound from a real file (#22)")
class CleanerWarnTimesFromFileTest {
    @Autowired private CleanerConfig config;
    @Autowired private CleanerService service;
    @Autowired private Messages messages;
    private PlayerMock player;
    private TestTime time;
    private Path file;
    private byte[] original;
    private CleanerTestFixture log;

    @BeforeEach
    void setUp(ServerMock server) throws IOException {
        file = CleanerTestFixture.moduleDirectory().resolve("config/cleaner.yml");
        original = Files.readAllBytes(file);
        time = new TestTime(server);
        player = server.addPlayer();
        player.setLocale(Locale.US);
        while (player.nextComponentMessage() != null) {
            continue;
        }
        log = new CleanerTestFixture();
    }

    @AfterEach
    void tearDown() throws IOException {
        log.close();
        player.kick();
        Files.write(file, original);
        config.reload();
        service.reload();
    }

    private CleanerConfig load(String yaml) throws IOException {
        // Quoted, empty and invalid values are part of the binding test, not testkit overrides.
        Files.writeString(file, yaml);
        config.reload();
        return config;
    }

    private CleanerService serviceFor(CleanerConfig bound) {
        assertThat(bound).isSameAs(config);
        service.reload();
        return service;
    }

    private void assertCountdownWarnings(String kind, int... marks) throws Exception {
        boolean items = kind.equals("item");
        var schedule = CleanerService.class.getMethod(items ? "tickItemClean" : "tickEntityClean")
                .getAnnotation(Scheduled.class);
        int interval = items ? service.getItemCountdown() : service.getEntityCountdown();
        var assertions = new MessageAssertions(messages);
        time.advanceTicksFor(20L * (interval - 1), schedule);
        for (int mark : marks) {
            assertions.assertMessage(player, messages.key(items ? "cleaner.item.warn" : "cleaner.entity.warn"),
                    Arg.string("time", Integer.toString(mark)));
        }
        assertThat(player.nextComponentMessage()).isNull();
    }

    @Test
    @DisplayName("item.warn-times written as quoted numbers (as 6.2 wrote them) warns at exactly those seconds")
    void itemWarningsFromQuotedNumbers() throws Exception {
        CleanerConfig config = load("item:\n  interval: 15\n  warn-times: ['12', '5', '3']\n");

        assertThat(config.getItemWarnTimes()).as("bound as the declared Integer").containsExactly(12, 5, 3);
        serviceFor(config);

        assertCountdownWarnings("item", 12, 5, 3);
    }

    @Test
    @DisplayName("entity.warn-times written as quoted numbers warns at exactly those seconds")
    void entityWarningsFromQuotedNumbers() throws Exception {
        CleanerConfig config = load("entity:\n  interval: 15\n  warn-times: ['12', '5', '3']\n");

        assertThat(config.getEntityWarnTimes()).containsExactly(12, 5, 3);
        serviceFor(config);

        assertCountdownWarnings("entity", 12, 5, 3);
    }

    @Test
    @DisplayName("item.warn-times written as plain numbers warns at the configured seconds only")
    void itemWarningsFromPlainNumbers() throws Exception {
        CleanerConfig config = load("item:\n  interval: 15\n  warn-times: [5, 1]\n");

        serviceFor(config);

        assertCountdownWarnings("item", 5, 1);
    }

    @Test
    @DisplayName("an element that is not a whole number is skipped by the framework with a warning naming it, and the rest still warn")
    void aBadElementIsSkippedAndTheRestStillWarn() throws Exception {
        CleanerConfig config = load("item:\n  interval: 15\n  warn-times: [10, abc, 2.5, 1]\n");

        assertThat(config.getItemWarnTimes()).as("the elements the framework could bind").containsExactly(10, 1);
        assertThat(log.frameworkWarnings()).as("the framework names each skipped element")
                .anySatisfy(w -> assertThat(w).contains("[ULTI-5024]", "File 'config/cleaner.yml', key 'item.warn-times[1]', "
                        + "declared as Integer: found text abc (reason: Number is not exactly representable as java.lang.Integer); skipped or using the declared default"))
                .anySatisfy(w -> assertThat(w).contains("[ULTI-5024]", "File 'config/cleaner.yml', key 'item.warn-times[2]', "
                        + "declared as Integer: found Double 2.5 (reason: Number is not exactly representable as java.lang.Integer); skipped or using the declared default"));
        serviceFor(config);

        assertCountdownWarnings("item", 10, 1);
    }

    @Test
    @DisplayName("a clean list produces no framework warning about warn-times")
    void aCleanFileProducesNoFrameworkWarning() throws Exception {
        load("item:\n  interval: 15\n  warn-times: [10, 1]\n");

        assertThat(log.frameworkWarnings()).noneMatch(w -> w.contains("warn-times"));
    }

    private List<String> moduleWarnings() {
        return log.moduleLogs(Level.WARNING);
    }

    private static final String DEFAULT_LIST = "[60, 30, 10, 5, 3, 2, 1]";

    @Test
    @DisplayName("an empty item.warn-times is named in one warning and the default list warns instead (#34)")
    void anEmptyItemListUsesTheDefault() throws Exception {
        CleanerConfig config = load("item:\n  interval: 70\n  warn-times: []\n");
        assertThat(config.getItemWarnTimes()).as("the framework binds the empty list").isEmpty();

        serviceFor(config);

        assertThat(moduleWarnings()).singleElement().satisfies(w ->
                assertThat(w).contains("item.warn-times").contains(DEFAULT_LIST));
        assertCountdownWarnings("item", 60, 30, 10, 5, 3, 2, 1);
    }

    @Test
    @DisplayName("an entity.warn-times in which every entry is unbindable falls back the same way (#34)")
    void aFullyUnbindableEntityListUsesTheDefault() throws Exception {
        CleanerConfig config = load("entity:\n  interval: 70\n  warn-times: [abc, 2.5]\n");
        assertThat(config.getEntityWarnTimes()).isEmpty();
        assertThat(log.frameworkWarnings()).as("the framework still names each skipped entry").hasSize(2);

        serviceFor(config);

        assertThat(moduleWarnings()).singleElement().satisfies(w ->
                assertThat(w).contains("entity.warn-times").contains(DEFAULT_LIST));
        assertCountdownWarnings("entity", 60, 30, 10, 5, 3, 2, 1);
    }

    @Test
    @DisplayName("every reload names an empty list again; a usable list produces no module warning (#34)")
    void reloadWarnsAgainAndAUsableListIsQuiet() throws Exception {
        CleanerService empty = serviceFor(load("item:\n  warn-times: []\n"));
        empty.reload();

        assertThat(moduleWarnings()).hasSize(2).allSatisfy(w -> assertThat(w).contains("item.warn-times"));

        log.clear();
        serviceFor(load("item:\n  warn-times: [10, 1]\n")).reload();

        assertThat(moduleWarnings()).noneMatch(w -> w.contains("warn-times"));
    }

    @Test
    @DisplayName("warn-times no longer claims @NotEmpty, which the framework applies to text only (#34)")
    void warnTimesCarryNoNotEmpty() throws Exception {
        for (String field : new String[] {"itemWarnTimes", "entityWarnTimes"}) {
            assertThat(CleanerConfig.class.getDeclaredField(field)
                    .isAnnotationPresent(com.ultikits.ultitools.annotations.config.NotEmpty.class)).as(field).isFalse();
        }
    }
}
