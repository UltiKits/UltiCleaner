package com.ultikits.plugins.cleaner;

import com.ultikits.plugins.cleaner.service.CleanerService;
import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Scheduled;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import com.ultikits.ultitools.testkit.text.MessageAssertions;
import com.ultikits.ultitools.testkit.time.TestTime;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

@UltiToolsTest(value = UltiCleaner.class, config = {
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "item.interval", value = "10"),
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "item.warn-times", value = "[2]"),
        @ConfigOverride(module = UltiCleaner.class, entity = CleanerConfig.class, key = "item.ignore-recent", value = "0")
})
class CleanerTimingTest {
    @Autowired private CleanerService cleaner;
    @Autowired private Messages messages;

    @Test
    void countdownWarnsInBothLocalesThenRemovesItemsAndRestarts(ServerMock server) throws Exception {
        var world = server.addSimpleWorld("cleanup");
        var item = world.dropItem(new Location(world, 10, 64, 10), new ItemStack(Material.COBBLESTONE));
        var english = server.addPlayer("English");
        english.setLocale(Locale.US);
        var chinese = server.addPlayer("Chinese");
        chinese.setLocale(Locale.SIMPLIFIED_CHINESE);
        while (english.nextComponentMessage() != null) {
            continue;
        }
        while (chinese.nextComponentMessage() != null) {
            continue;
        }

        var time = new TestTime(server);
        var ticks = CleanerService.class.getMethod("tickItemClean").getAnnotation(Scheduled.class);
        assertThat(cleaner.getItemCountdown()).isEqualTo(10);
        time.advanceTicksFor(7 * 20, ticks);
        assertThat(cleaner.getItemCountdown()).isEqualTo(3);
        assertThat(english.nextComponentMessage()).isNull();
        assertThat(chinese.nextComponentMessage()).isNull();
        assertThat(item.isValid()).isTrue();

        time.advanceTicksFor(20, ticks);
        assertThat(cleaner.getItemCountdown()).isEqualTo(2);
        var key = messages.key("cleaner.item.warn");
        var seconds = Arg.string("time", "2");
        var plain = PlainTextComponentSerializer.plainText();
        assertThat(plain.serialize(messages.render(key, english, seconds)))
                .isEqualTo("[Cleaner] Ground items will be cleaned in 2 seconds!");
        assertThat(plain.serialize(messages.render(key, chinese, seconds)))
                .isEqualTo("[清理] 地面物品将在 2 秒后清理！");
        var assertions = new MessageAssertions(messages);
        assertions.assertMessage(english, key, seconds);
        assertions.assertMessage(chinese, key, seconds);

        time.advanceTicksFor(20, ticks);
        assertThat(item.isValid()).isTrue();
        time.advanceTicksFor(19, ticks);
        assertThat(item.isValid()).isFalse();
        assertThat(cleaner.getItemCountdown()).isEqualTo(10);
        assertions.assertMessage(english, messages.key("cleaner.item.cleaned"), Arg.string("count", "1"));
        assertions.assertMessage(chinese, messages.key("cleaner.item.cleaned"), Arg.string("count", "1"));
        time.advanceTicksFor(20, ticks);
        assertThat(cleaner.getItemCountdown()).isEqualTo(9);
    }
}
