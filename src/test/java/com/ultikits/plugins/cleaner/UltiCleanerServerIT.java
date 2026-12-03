package com.ultikits.plugins.cleaner;

import com.ultikits.ultitools.testkit.server.RealServer;
import com.ultikits.ultitools.testkit.server.UltiToolsServerTest;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsServerTest
class UltiCleanerServerIT {
    @Test
    void packagedModuleLoadsAndDispatchesBothCommandNames(RealServer server) throws Exception {
        server.assertModuleLoaded("UltiCleaner");
        server.assertCommandRegistered("clean");
        server.assertCommandRegistered("cleaner");
        server.assertCommandRegistered("minecraft:clear");
        assertThat(server.console("clean")).containsAnyOf("=== UltiCleaner Help ===", "=== UltiCleaner 帮助 ===");
        assertThat(server.console("cleaner check")).containsAnyOf("Ground items:", "地面物品:")
                .containsAnyOf("Loaded chunks:", "已加载区块:");
        assertThat(server.console("clean status")).containsAnyOf("Next item cleanup:", "下次物品清理:");
        var config = server.directory().resolve("plugins/UltiTools/pluginConfig/UltiCleaner/config/cleaner.yml");
        var contents = Files.readString(config);
        assertThat(contents).contains("ignore-recent: 30");
        Files.writeString(config, contents.replace("ignore-recent: 30", "ignore-recent: 0"));
        server.console("ul reload UltiCleaner");
        server.console("minecraft:forceload add 0 0");
        assertThat(server.console("minecraft:summon minecraft:item 0 120 0 "
                + "{Item:{id:\"minecraft:cobblestone\",count:1},Tags:[\"cleaner_test_item\"],NoGravity:1b}"))
                .contains("Summoned");
        assertThat(server.console("minecraft:summon minecraft:zombie 0 120 0 "
                + "{Tags:[\"cleaner_test_mob\"],NoGravity:1b,NoAI:1b,Invulnerable:1b}"))
                .contains("Summoned");
        assertThat(tagQuery(server, "cleaner_test_item")).contains("Test passed");
        assertThat(tagQuery(server, "cleaner_test_mob")).contains("Test passed");
        assertThat(server.console("clean items")).containsAnyOf("Started cleaning", "已开始清理");
        awaitRemoval(server, "cleaner_test_item");
        assertThat(tagQuery(server, "cleaner_test_mob")).contains("Test passed");
        assertThat(server.console("cleaner entities")).containsAnyOf("Started cleaning", "已开始清理");
        awaitRemoval(server, "cleaner_test_mob");
        assertThat(server.console("clean all")).containsAnyOf("Started cleaning", "已开始清理");
        server.assertNoErrors();
    }

    private String tagQuery(RealServer server, String tag) {
        return server.console("minecraft:execute if entity @e[tag=" + tag + "]");
    }

    private void awaitRemoval(RealServer server, String tag) {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        String result;
        do {
            result = tagQuery(server, tag);
            if (result.contains("Test failed")) {
                return;
            }
            assertThat(result).contains("Test passed");
        } while (System.nanoTime() < deadline);
        assertThat(result).as("cleanup of " + tag).contains("Test failed");
    }
}
