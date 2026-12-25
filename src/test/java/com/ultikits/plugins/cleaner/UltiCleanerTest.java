package com.ultikits.plugins.cleaner;

import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.plugins.cleaner.service.CleanerService;
import com.ultikits.plugins.cleaner.service.TpsAwareScheduler;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.time.TestTime;
import org.bukkit.Location;
import org.bukkit.entity.Zombie;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.yaml.snakeyaml.Yaml;

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@UltiToolsTest(UltiCleaner.class)
class UltiCleanerTest {
    @Autowired private UltiCleaner module;
    @Autowired private CleanerService service;
    @Autowired private CleanerConfig config;
    @Autowired private TpsAwareScheduler tps;

    @Test
    void freshConfigContainsNoWrittenBroadcastText() throws Exception {
        var yaml = Files.readString(module.operatorConfigFile().toPath());
        Map<String, Object> root = new Yaml().load(yaml);
        assertThat(root.get("messages")).isInstanceOf(Map.class);
        var defaults = (Map<?, ?>) root.get("messages");
        assertThat(defaults.keySet()).isEqualTo(Set.of("warn", "entity-warn", "item-cleaned",
                "entity-cleaned", "smart-triggered", "clean-progress", "clean-cancelled"));
        assertThat(defaults.values()).containsOnlyNulls();
    }

    @Test
    void registrationInitializesRealServicesAndAnnouncesEnable() {
        int listeners = config.getChangeListenerCount();
        try (var log = new CleanerTestFixture()) {
            assertThat(module.registerSelf()).isTrue();
            assertThat(config.getChangeListenerCount()).as("registering again adds no second listener")
                    .isEqualTo(listeners);
            assertThat(service.getItemCountdown()).isEqualTo(config.getItemCleanInterval());
            assertThat(service.getEntityCountdown()).isEqualTo(config.getEntityCleanInterval());
            assertThat(service.getTpsScheduler()).isSameAs(tps);
            assertThat(log.moduleLogs(Level.INFO)).hasSize(3).last().isEqualTo("UltiCleaner has been enabled!");
            assertThat(log.moduleLogs(Level.WARNING)).isEmpty();
        }
    }

    @Test
    void unregisterCancelsAQueuedBatchBeforeItRemovesEntities(ServerMock server) {
        var world = server.addSimpleWorld("unregister");
        var zombie = world.spawn(new Location(world, 0, 64, 0), Zombie.class);
        config.setEntityWhitelistPersistent(false); // MockBukkit does not implement getRemoveWhenFarAway.
        int listeners = config.getChangeListenerCount();
        try {
            assertThat(service.forceCleanEntities()).isOne();
            assertThat(service.isEntityCleaningInProgress()).isTrue();
            module.onUnregister();
            assertThat(config.getChangeListenerCount()).isEqualTo(listeners - 1);
            new TestTime(server).advanceTicks(2);
            assertThat(zombie.isValid()).isTrue();
            assertThat(service.isCleaningInProgress()).isFalse();
        } finally {
            zombie.remove();
            config.setEntityWhitelistPersistent(true);
            server.unloadWorld(world, false);
            service.init();
        }
    }

    @Test
    void targetedReloadReadsDiskBeforeItResetsBothCountdowns(ServerMock server) throws Exception {
        var file = module.operatorConfigFile().toPath();
        var original = Files.readString(file);
        try (var log = new CleanerTestFixture()) {
            assertThat(Modifier.isProtected(UltiCleaner.class.getDeclaredMethod("onReload").getModifiers())).isTrue();
            Files.writeString(file, original.replace("interval: 300", "interval: 333")
                    .replace("interval: 600", "interval: 666"));
            assertThat(server.dispatchCommand(server.getConsoleSender(), "ul reload UltiCleaner")).isTrue();
            assertThat(service.getItemCountdown()).isEqualTo(333);
            assertThat(service.getEntityCountdown()).isEqualTo(666);
            assertThat(log.moduleLogs(Level.INFO)).containsExactly("UltiCleaner configuration has been reloaded!");
            assertThat(log.moduleLogs(Level.WARNING)).isEmpty();
        } finally {
            Files.writeString(file, original);
            config.reload();
            service.restartCountdowns();
        }
    }

    @Test
    void chunkUnloadFeatureIsRemoved() {
        assertThatCode(() -> Class.forName("com.ultikits.plugins.cleaner.service.CleanerService"))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> Class.forName("com.ultikits.plugins.cleaner.service.ChunkUnloadService"))
                .isInstanceOf(ClassNotFoundException.class);
        assertThatThrownBy(() -> Class.forName("com.ultikits.plugins.cleaner.events.PreChunkUnloadEvent"))
                .isInstanceOf(ClassNotFoundException.class);
    }
}
