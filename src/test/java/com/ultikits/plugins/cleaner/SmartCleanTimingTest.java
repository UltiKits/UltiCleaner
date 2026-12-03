package com.ultikits.plugins.cleaner;

import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.plugins.cleaner.events.PreItemCleanEvent;
import com.ultikits.plugins.cleaner.service.CleanerService;
import com.ultikits.ultitools.annotations.Scheduled;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import com.ultikits.ultitools.testkit.time.TestTime;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.ArrayList;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(value = UltiCleaner.class, config = {
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "smart.enabled", value = "true"),
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "smart.item-threshold", value = "100"),
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "item.ignore-recent", value = "0")
})
class SmartCleanTimingTest {
    @Test
    void exceedingThresholdTriggersSmartCleanOnTheNextHundredTickCheck(ServerMock server) throws Exception {
        var time = new TestTime(server);
        var scheduled = CleanerService.class.getMethod("checkSmartClean").getAnnotation(Scheduled.class);
        var world = server.addSimpleWorld("smart-clean-timing");
        var triggers = new ArrayList<PreItemCleanEvent.CleanTrigger>();
        var listener = new Listener() {
            @EventHandler
            public void onPreItemClean(PreItemCleanEvent event) {
                triggers.add(event.getTrigger());
                event.setCancelled(true);
            }
        };
        server.getPluginManager().registerEvents(listener, CleanerTestFixture.frameworkPlugin());
        try {
            time.advanceTicksFor(1, scheduled);
            assertThat(triggers).isEmpty();
            var location = new Location(world, 0, 64, 0);
            for (int index = 0; index <= 100; index++) {
                world.dropItem(location, new ItemStack(Material.COBBLESTONE));
            }

            time.advanceTicksFor(99, scheduled);
            assertThat(triggers).isEmpty();
            time.advanceTicksFor(1, scheduled);
            assertThat(triggers).containsExactly(PreItemCleanEvent.CleanTrigger.SMART);
        } finally {
            HandlerList.unregisterAll(listener);
        }
    }
}
