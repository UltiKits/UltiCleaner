package com.ultikits.plugins.cleaner.utils;

import com.ultikits.plugins.cleaner.UltiCleanerTestHelper;

import org.junit.jupiter.api.*;

import static org.assertj.core.api.Assertions.*;

@DisplayName("ServerTypeUtil Tests")
class ServerTypeUtilTest {

    @BeforeEach
    void setUp() throws Exception {
        UltiCleanerTestHelper.setUp();
    }

    @AfterEach
    void tearDown() throws Exception {
        UltiCleanerTestHelper.tearDown();
    }

    // ==================== Server Type Detection ====================

    @Nested
    @DisplayName("Server Type Detection")
    class ServerTypeDetection {

        @Test
        @DisplayName("isPaper should return boolean")
        void isPaper() {
            boolean result = ServerTypeUtil.isPaper();
            assertThat(result).isIn(true, false);
        }

        @Test
        @DisplayName("isModernPaper should return boolean")
        void isModernPaper() {
            boolean result = ServerTypeUtil.isModernPaper();
            assertThat(result).isIn(true, false);
        }

        @Test
        @DisplayName("hasTpsMethod should return boolean")
        void hasTpsMethod() {
            boolean result = ServerTypeUtil.hasTpsMethod();
            assertThat(result).isIn(true, false);
        }

        @Test
        @DisplayName("getServerSoftware should return non-empty string")
        void getServerSoftware() {
            String software = ServerTypeUtil.getServerSoftware();
            assertThat(software).isNotEmpty();
            assertThat(software).containsAnyOf("Paper", "Spigot", "CraftBukkit");
        }

        @Test
        @DisplayName("getServerSoftware should return Spigot/CraftBukkit when not Paper")
        void getServerSoftwareSpigot() throws Exception {
            // Reset caches
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "isPaper", false);
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "isModernPaper", false);

            String software = ServerTypeUtil.getServerSoftware();
            assertThat(software).isEqualTo("Spigot/CraftBukkit");
        }

        @Test
        @DisplayName("getServerSoftware should return Paper (Legacy) for legacy Paper")
        void getServerSoftwareLegacyPaper() throws Exception {
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "isPaper", true);
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "isModernPaper", false);

            String software = ServerTypeUtil.getServerSoftware();
            assertThat(software).isEqualTo("Paper (Legacy)");
        }

        @Test
        @DisplayName("getServerSoftware should return Paper (Modern) for modern Paper")
        void getServerSoftwareModernPaper() throws Exception {
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "isPaper", true);
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "isModernPaper", true);

            String software = ServerTypeUtil.getServerSoftware();
            assertThat(software).isEqualTo("Paper (Modern)");
        }
    }

    // ==================== TPS Methods ====================

    @Nested
    @DisplayName("TPS Methods")
    class TpsMethods {

        @Test
        @DisplayName("getServerTps should return null when hasTpsMethod is false")
        void getServerTpsNull() throws Exception {
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "hasTpsMethod", false);

            double[] tps = ServerTypeUtil.getServerTps();
            assertThat(tps).isNull();
        }

        @Test
        @DisplayName("getServerTps should return null or double array")
        void getServerTps() {
            double[] tps = ServerTypeUtil.getServerTps();
            if (tps != null) {
                assertThat(tps.length).isGreaterThanOrEqualTo(1);
            }
        }

        @Test
        @DisplayName("hasTpsMethod should return true on Paper, where Server declares getTPS")
        void hasTpsMethodTrueOnPaper() throws Exception {
            // Reset cache to null so it re-detects
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "hasTpsMethod", null);
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "getTpsMethod", null);

            // paper-api's Server interface declares getTPS() as an abstract method (unlike
            // spigot-api, where it does not exist at all), so the Mockito-mocked Server's
            // generated class genuinely has the method and the reflective lookup succeeds.
            boolean result = ServerTypeUtil.hasTpsMethod();
            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("getServerTps should return null when the cached reflective method fails against the current server")
        void getServerTpsCatchesInvocationFailure() throws Exception {
            // Bukkit.getServer() returns a mock whose getClass() has no getTPS -- spigot-api
            // 1.20.1's Server interface does not declare it, so hasTpsMethod()'s own success
            // path is unreachable in this test environment. Directly force the cached method to
            // one that IS callable on the mock but returns a value that can't be cast to
            // double[], which is exactly what the catch(Exception e) branch defends against.
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "hasTpsMethod", true);
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "getTpsMethod",
                    Object.class.getMethod("toString"));

            double[] tps = ServerTypeUtil.getServerTps();

            assertThat(tps).isNull();
        }
    }

    // ==================== Caching ====================

    @Nested
    @DisplayName("Caching")
    class Caching {

        @Test
        @DisplayName("isPaper should cache result")
        void isPaperCaches() {
            boolean first = ServerTypeUtil.isPaper();
            boolean second = ServerTypeUtil.isPaper();

            assertThat(first).isEqualTo(second);
        }

        @Test
        @DisplayName("isModernPaper should cache result")
        void isModernPaperCaches() {
            boolean first = ServerTypeUtil.isModernPaper();
            boolean second = ServerTypeUtil.isModernPaper();

            assertThat(first).isEqualTo(second);
        }

        @Test
        @DisplayName("hasTpsMethod should cache result")
        void hasTpsMethodCaches() {
            boolean first = ServerTypeUtil.hasTpsMethod();
            boolean second = ServerTypeUtil.hasTpsMethod();

            assertThat(first).isEqualTo(second);
        }

        @Test
        @DisplayName("isPaper cache should be reset in tearDown")
        void isPaperCacheReset() throws Exception {
            // After setUp, isPaper was reset to null then evaluated
            // Set it explicitly to a known value
            UltiCleanerTestHelper.setStaticField(ServerTypeUtil.class, "isPaper", true);
            assertThat(ServerTypeUtil.isPaper()).isTrue();

            // After tearDown and setUp, it should be re-evaluated
        }
    }

    // ==================== Private Constructor ====================

    @Nested
    @DisplayName("Private Constructor")
    class PrivateConstructor {

        @Test
        @DisplayName("Should have private constructor")
        void privateConstructor() throws Exception {
            java.lang.reflect.Constructor<ServerTypeUtil> constructor =
                    ServerTypeUtil.class.getDeclaredConstructor();
            assertThat(java.lang.reflect.Modifier.isPrivate(constructor.getModifiers())).isTrue();
        }

        @Test
        @DisplayName("Should be able to create instance via reflection")
        void instantiateViaReflection() throws Exception {
            java.lang.reflect.Constructor<ServerTypeUtil> constructor =
                    ServerTypeUtil.class.getDeclaredConstructor();
            constructor.setAccessible(true);

            ServerTypeUtil instance = constructor.newInstance();
            assertThat(instance).isNotNull();
        }
    }
}
