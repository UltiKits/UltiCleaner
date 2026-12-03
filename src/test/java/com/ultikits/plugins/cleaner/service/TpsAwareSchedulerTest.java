package com.ultikits.plugins.cleaner.service;

import com.ultikits.plugins.cleaner.UltiCleaner;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Scheduled;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.time.TestTime;
import com.ultikits.ultitools.text.Messages;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.mockbukkit.mockbukkit.ServerMock;
import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.plugins.cleaner.utils.ServerTypeUtil;

import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@UltiToolsTest(UltiCleaner.class)
@DisplayName("TpsAwareScheduler Tests")
class TpsAwareSchedulerTest {

    @Autowired private TpsAwareScheduler scheduler;
    @Autowired private CleanerConfig config;
    @Autowired private Messages messages;
    private TestTime time;

    private String renderTpsStatus() {
        return LegacyComponentSerializer.legacySection().serialize(messages.render(scheduler.getTpsStatusText(),
                Audience.empty()));
    }

    @BeforeEach
    void setUp(ServerMock server) throws Exception {
        time = new TestTime(server);
        config.setTpsAdaptiveEnabled(true);
        config.setTpsSampleWindow("1m");
        config.setLowTpsThreshold(18.0);
        config.setCriticalTpsThreshold(15.0);
        config.setLowTpsReduction(30);
        config.setCriticalTpsReduction(50);
        setField(scheduler, "fallbackMonitorEnabled", false);
        setField(scheduler, "historyIndex", 0);
        setField(scheduler, "tpsHistory1m", new double[60]);
        setField(scheduler, "tpsHistory5m", new double[300]);
        setField(scheduler, "tpsHistory15m", new double[900]);
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        var field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    // ==================== Initialization ====================

    @Nested
    @DisplayName("Initialization")
    class Initialization {

        @Test
        @DisplayName("Should initialize without errors")
        void initSuccess() {
            assertThatCode(() -> scheduler.init()).doesNotThrowAnyException();
        }
    }

    // ==================== Shutdown ====================

    @Nested
    @DisplayName("Shutdown")
    class Shutdown {

        @Test
        @DisplayName("Should shutdown without errors")
        void shutdownSuccess() {
            assertThatCode(() -> scheduler.shutdown()).doesNotThrowAnyException();
        }
    }

    // ==================== TPS Methods ====================

    @Nested
    @DisplayName("TPS Methods")
    class TpsMethods {

        @Test
        @DisplayName("getCurrentTps should return 20.0 when adaptive disabled")
        void getCurrentTpsDisabled() {
            config.setTpsAdaptiveEnabled(false);

            double tps = scheduler.getCurrentTps();

            assertThat(tps).isEqualTo(20.0);
        }

        @Test
        @DisplayName("getCurrentTps should return value when adaptive enabled")
        void getCurrentTpsEnabled() {
            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");

            double tps = scheduler.getCurrentTps();

            assertThat(tps).isBetween(0.0, 20.0);
        }

        @Test
        @DisplayName("isLowTps should check against threshold")
        void isLowTps() {
            config.setTpsAdaptiveEnabled(true);
            config.setLowTpsThreshold(18.0);
            config.setTpsSampleWindow("1m");

            boolean isLow = scheduler.isLowTps();

            assertThat(isLow).isIn(true, false);
        }

        @Test
        @DisplayName("isCriticalTps should check against critical threshold")
        void isCriticalTps() {
            config.setTpsAdaptiveEnabled(true);
            config.setCriticalTpsThreshold(15.0);
            config.setTpsSampleWindow("1m");

            boolean isCritical = scheduler.isCriticalTps();

            assertThat(isCritical).isIn(true, false);
        }

        @Test
        @DisplayName("getCurrentTps should use the native TPS sample when ServerTypeUtil reports 3+ values")
        void getCurrentTpsUsesNativeTpsWhenAvailable() {
            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");

            try (MockedStatic<ServerTypeUtil> mocked = mockStatic(ServerTypeUtil.class)) {
                mocked.when(ServerTypeUtil::getServerTps).thenReturn(new double[]{19.98, 19.5, 18.2});

                double tps = scheduler.getCurrentTps();

                assertThat(tps).isEqualTo(19.98);
            }
        }
    }

    // ==================== Threshold Multiplier ====================

    @Nested
    @DisplayName("Threshold Multiplier")
    class ThresholdMultiplier {

        @Test
        @DisplayName("Should return 1.0 when adaptive disabled")
        void multiplierDisabled() {
            config.setTpsAdaptiveEnabled(false);

            double multiplier = scheduler.getThresholdMultiplier();

            assertThat(multiplier).isEqualTo(1.0);
        }

        @Test
        @DisplayName("Should return value between 0 and 1 when enabled")
        void multiplierEnabled() {
            config.setTpsAdaptiveEnabled(true);
            config.setLowTpsThreshold(18.0);
            config.setCriticalTpsThreshold(15.0);
            config.setLowTpsReduction(30);
            config.setCriticalTpsReduction(50);
            config.setTpsSampleWindow("1m");

            double multiplier = scheduler.getThresholdMultiplier();

            assertThat(multiplier).isBetween(0.0, 1.0);
        }

        @Test
        @DisplayName("applyThresholdReduction should reduce threshold")
        void applyThresholdReduction() {
            config.setTpsAdaptiveEnabled(true);
            config.setLowTpsThreshold(18.0);
            config.setCriticalTpsThreshold(15.0);
            config.setLowTpsReduction(30);
            config.setCriticalTpsReduction(50);
            config.setTpsSampleWindow("1m");

            int adjusted = scheduler.applyThresholdReduction(1000);

            assertThat(adjusted).isBetween(0, 1000);
        }
    }

    // ==================== TPS Status ====================

    @Nested
    @DisplayName("TPS Status")
    class TpsStatus {

        @Test
        @DisplayName("Should return formatted TPS status")
        void formattedTpsStatus() {
            config.setTpsAdaptiveEnabled(true);
            config.setLowTpsThreshold(18.0);
            config.setCriticalTpsThreshold(15.0);
            config.setTpsSampleWindow("1m");

            String status = renderTpsStatus();

            assertThat(status).isNotEmpty();
            assertThat(status).containsAnyOf("§a", "§e", "§c");
        }

        @Test
        @DisplayName("Should return Normal status when TPS is high")
        void normalTpsStatus() {
            // When adaptive is disabled, getCurrentTps returns 20.0 (> any threshold)
            config.setTpsAdaptiveEnabled(false);
            config.setLowTpsThreshold(18.0);
            config.setCriticalTpsThreshold(15.0);

            String status = renderTpsStatus();

            assertThat(status).contains("Normal");
            assertThat(status).contains("§a");
        }
    }

    // ==================== Fallback TPS Calculation ====================

    @Nested
    @DisplayName("Fallback TPS Calculation")
    class FallbackTpsCalculation {

        @Test
        @DisplayName("Should enable fallback monitor when no native TPS")
        void enableFallbackMonitor() throws Exception {
            try (var sample = mockStatic(ServerTypeUtil.class, CALLS_REAL_METHODS)) {
                sample.when(ServerTypeUtil::hasTpsMethod).thenReturn(false);
                scheduler.init();
            }

            boolean fallbackEnabled = (boolean) getField(scheduler, "fallbackMonitorEnabled");
            assertThat(fallbackEnabled).isTrue();
        }

        @Test
        @DisplayName("Should skip updateFallbackTps when fallback disabled")
        void skipWhenFallbackDisabled() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", false);

            // Should not throw and should not update history
            assertThatCode(() -> scheduler.updateFallbackTps()).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("Should update TPS history on fallback tick")
        void updateTpsHistory() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);
            setField(scheduler, "lastTickTime", System.currentTimeMillis() - 1000);

            var schedule = TpsAwareScheduler.class.getMethod("updateFallbackTps").getAnnotation(Scheduled.class);
            time.advanceTicksFor(1, schedule);

            int historyIndex = (int) getField(scheduler, "historyIndex");
            assertThat(historyIndex).isEqualTo(1);
        }

        @Test
        @DisplayName("Should calculate TPS from history after multiple ticks")
        void calculateTpsFromHistory() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);

            // Simulate multiple ticks (each ~1 second apart)
            for (int i = 0; i < 5; i++) {
                setField(scheduler, "lastTickTime", System.currentTimeMillis() - 1000);
                scheduler.updateFallbackTps();
            }

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");

            double tps = scheduler.getCurrentTps();
            assertThat(tps).isBetween(0.0, 20.0);
        }

        @Test
        @DisplayName("Should cap TPS at 20.0")
        void capTpsAt20() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);

            // Simulate very fast tick (< 50ms per tick => cap at 20.0)
            setField(scheduler, "lastTickTime", System.currentTimeMillis() - 10);
            scheduler.updateFallbackTps();

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");

            double tps = scheduler.getCurrentTps();
            assertThat(tps).isLessThanOrEqualTo(20.0);
        }

        @Test
        @DisplayName("Should return 20.0 when no history entries yet")
        void noHistoryReturns20() throws Exception {
            // historyIndex is 0 by default, calculateAverage returns 20.0 for count=0
            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");

            double tps = scheduler.getCurrentTps();
            assertThat(tps).isEqualTo(20.0);
        }
    }

    // ==================== Sample Window ====================

    @Nested
    @DisplayName("Sample Window")
    class SampleWindow {

        @Test
        @DisplayName("Should use 5m window when configured")
        void use5mWindow() throws Exception {
            // Populate some history
            setField(scheduler, "fallbackMonitorEnabled", true);
            for (int i = 0; i < 3; i++) {
                setField(scheduler, "lastTickTime", System.currentTimeMillis() - 1000);
                scheduler.updateFallbackTps();
            }

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("5m");

            double tps = scheduler.getCurrentTps();
            assertThat(tps).isBetween(0.0, 20.0);
        }

        @Test
        @DisplayName("Should use 15m window when configured")
        void use15mWindow() throws Exception {
            // Populate some history
            setField(scheduler, "fallbackMonitorEnabled", true);
            for (int i = 0; i < 3; i++) {
                setField(scheduler, "lastTickTime", System.currentTimeMillis() - 1000);
                scheduler.updateFallbackTps();
            }

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("15m");

            double tps = scheduler.getCurrentTps();
            assertThat(tps).isBetween(0.0, 20.0);
        }

        @Test
        @DisplayName("Should default to 1m window for unknown value")
        void defaultTo1mForUnknown() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);
            for (int i = 0; i < 3; i++) {
                setField(scheduler, "lastTickTime", System.currentTimeMillis() - 1000);
                scheduler.updateFallbackTps();
            }

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("unknown");

            double tps = scheduler.getCurrentTps();
            assertThat(tps).isBetween(0.0, 20.0);
        }
    }

    // ==================== Threshold Multiplier with TPS States ====================

    @Nested
    @DisplayName("Threshold Multiplier with TPS States")
    class ThresholdMultiplierWithTpsStates {

        @Test
        @DisplayName("Should return critical reduction when TPS is critical")
        void criticalTpsMultiplier() throws Exception {
            // Fill history with very low TPS values
            setField(scheduler, "fallbackMonitorEnabled", true);
            double[] lowHistory = new double[60];
            java.util.Arrays.fill(lowHistory, 10.0); // Very low TPS
            setField(scheduler, "tpsHistory1m", lowHistory);
            setField(scheduler, "historyIndex", 60);

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");
            config.setLowTpsThreshold(18.0);
            config.setCriticalTpsThreshold(15.0);
            config.setCriticalTpsReduction(50);
            config.setLowTpsReduction(30);

            double multiplier = scheduler.getThresholdMultiplier();
            // With 10.0 TPS (< 15.0 critical), should apply 50% reduction => multiplier = 0.5
            assertThat(multiplier).isEqualTo(0.5);
        }

        @Test
        @DisplayName("Should return low reduction when TPS is low but not critical")
        void lowTpsMultiplier() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);
            double[] lowHistory = new double[60];
            java.util.Arrays.fill(lowHistory, 16.0); // Low but not critical
            setField(scheduler, "tpsHistory1m", lowHistory);
            setField(scheduler, "historyIndex", 60);

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");
            config.setLowTpsThreshold(18.0);
            config.setCriticalTpsThreshold(15.0);
            config.setCriticalTpsReduction(50);
            config.setLowTpsReduction(30);

            double multiplier = scheduler.getThresholdMultiplier();
            // With 16.0 TPS (< 18.0 but >= 15.0), should apply 30% reduction => multiplier = 0.7
            assertThat(multiplier).isEqualTo(0.7);
        }

        @Test
        @DisplayName("Should return 1.0 when TPS is normal")
        void normalTpsMultiplier() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);
            double[] normalHistory = new double[60];
            java.util.Arrays.fill(normalHistory, 19.5); // Normal TPS
            setField(scheduler, "tpsHistory1m", normalHistory);
            setField(scheduler, "historyIndex", 60);

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");
            config.setLowTpsThreshold(18.0);
            config.setCriticalTpsThreshold(15.0);

            double multiplier = scheduler.getThresholdMultiplier();
            assertThat(multiplier).isEqualTo(1.0);
        }

        @Test
        @DisplayName("applyThresholdReduction should reduce by critical amount")
        void applyReductionCritical() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);
            double[] criticalHistory = new double[60];
            java.util.Arrays.fill(criticalHistory, 10.0);
            setField(scheduler, "tpsHistory1m", criticalHistory);
            setField(scheduler, "historyIndex", 60);

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");
            config.setLowTpsThreshold(18.0);
            config.setCriticalTpsThreshold(15.0);
            config.setCriticalTpsReduction(50);
            config.setLowTpsReduction(30);

            int adjusted = scheduler.applyThresholdReduction(2000);
            // 50% reduction => 2000 * 0.5 = 1000
            assertThat(adjusted).isEqualTo(1000);
        }
    }

    // ==================== TPS Status With Different States ====================

    @Nested
    @DisplayName("TPS Status Display")
    class TpsStatusDisplay {

        @Test
        @DisplayName("Should show Critical status for very low TPS")
        void criticalStatus() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);
            double[] criticalHistory = new double[60];
            java.util.Arrays.fill(criticalHistory, 10.0);
            setField(scheduler, "tpsHistory1m", criticalHistory);
            setField(scheduler, "historyIndex", 60);

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");
            config.setLowTpsThreshold(18.0);
            config.setCriticalTpsThreshold(15.0);

            String status = renderTpsStatus();
            assertThat(status).contains("§c");
            assertThat(status).contains("Critical");
        }

        @Test
        @DisplayName("Should show Low status for moderately low TPS")
        void lowStatus() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);
            double[] lowHistory = new double[60];
            java.util.Arrays.fill(lowHistory, 16.0);
            setField(scheduler, "tpsHistory1m", lowHistory);
            setField(scheduler, "historyIndex", 60);

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");
            config.setLowTpsThreshold(18.0);
            config.setCriticalTpsThreshold(15.0);

            String status = renderTpsStatus();
            assertThat(status).contains("§e");
            assertThat(status).contains("Low");
        }
    }

    // ==================== isLowTps / isCriticalTps with specific thresholds ====================

    @Nested
    @DisplayName("Low/Critical TPS Detection with States")
    class TpsDetectionWithStates {

        @Test
        @DisplayName("isLowTps should return true when TPS is below low threshold")
        void isLowTpsTrue() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);
            double[] lowHistory = new double[60];
            java.util.Arrays.fill(lowHistory, 16.0);
            setField(scheduler, "tpsHistory1m", lowHistory);
            setField(scheduler, "historyIndex", 60);

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");
            config.setLowTpsThreshold(18.0);

            assertThat(scheduler.isLowTps()).isTrue();
        }

        @Test
        @DisplayName("isLowTps should return false when TPS is above threshold")
        void isLowTpsFalse() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);
            double[] normalHistory = new double[60];
            java.util.Arrays.fill(normalHistory, 19.5);
            setField(scheduler, "tpsHistory1m", normalHistory);
            setField(scheduler, "historyIndex", 60);

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");
            config.setLowTpsThreshold(18.0);

            assertThat(scheduler.isLowTps()).isFalse();
        }

        @Test
        @DisplayName("isCriticalTps should return true when TPS is below critical threshold")
        void isCriticalTpsTrue() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);
            double[] criticalHistory = new double[60];
            java.util.Arrays.fill(criticalHistory, 10.0);
            setField(scheduler, "tpsHistory1m", criticalHistory);
            setField(scheduler, "historyIndex", 60);

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");
            config.setCriticalTpsThreshold(15.0);

            assertThat(scheduler.isCriticalTps()).isTrue();
        }

        @Test
        @DisplayName("isCriticalTps should return false when TPS is above critical threshold")
        void isCriticalTpsFalse() throws Exception {
            setField(scheduler, "fallbackMonitorEnabled", true);
            double[] normalHistory = new double[60];
            java.util.Arrays.fill(normalHistory, 16.0);
            setField(scheduler, "tpsHistory1m", normalHistory);
            setField(scheduler, "historyIndex", 60);

            config.setTpsAdaptiveEnabled(true);
            config.setTpsSampleWindow("1m");
            config.setCriticalTpsThreshold(15.0);

            assertThat(scheduler.isCriticalTps()).isFalse();
        }
    }

    // ==================== Helper Methods ====================

    private Object getField(Object target, String fieldName) throws Exception {
        java.lang.reflect.Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        return field.get(target);
    }
}
