package com.ultikits.plugins.cleaner.config;

import com.ultikits.plugins.cleaner.utils.LegacyConfigText;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;

import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

public enum BroadcastTemplate {
    ITEM_WARNING("cleaner.item.warn", CleanerConfig::getWarnMessage,
            "&c[清理] &f地面物品将在 &e{TIME} &f秒后清理！",
            "&c[Cleaner] &fGround items will be cleaned in &e{TIME} &fseconds!"),
    ENTITY_WARNING("cleaner.entity.warn", CleanerConfig::getEntityWarnMessage,
            "&c[清理] &f实体将在 &e{TIME} &f秒后清理！",
            "&c[Cleaner] &fEntities will be cleaned in &e{TIME} &fseconds!"),
    ITEM_CLEANED("cleaner.item.cleaned", CleanerConfig::getItemCleanedMessage,
            "&a[清理] &f已清理 &e{COUNT} &f个地面物品！",
            "&a[Cleaner] &fCleaned &e{COUNT} &fground items!"),
    ENTITY_CLEANED("cleaner.entity.cleaned", CleanerConfig::getEntityCleanedMessage,
            "&a[清理] &f已清理 &e{COUNT} &f个实体！",
            "&a[Cleaner] &fCleaned &e{COUNT} &fentities!"),
    SMART_TRIGGERED("cleaner.smart.clean.triggered", CleanerConfig::getSmartCleanTriggeredMessage,
            "&e[清理] &f检测到实体数量过多，正在进行智能清理...",
            "&e[Cleaner] &fDetected too many entities, initiating smart cleanup..."),
    PROGRESS("cleaner.clean.progress", CleanerConfig::getCleanProgressMessage,
            "&7[清理] &f清理进度: &e{CURRENT}&f/&e{TOTAL}",
            "&7[Cleaner] &fCleaning progress: &e{CURRENT}&f/&e{TOTAL}"),
    CANCELLED("cleaner.clean.cancelled", CleanerConfig::getCleanCancelledMessage,
            "&c[清理] &f清理操作被其他插件取消！",
            "&c[Cleaner] &fCleanup operation was cancelled by another plugin!");

    private final String key;
    private final Function<CleanerConfig, String> configuredValue;
    private final String legacyChinese;
    private final String legacyEnglish;

    BroadcastTemplate(String key, Function<CleanerConfig, String> configuredValue,
                      String legacyChinese, String legacyEnglish) {
        this.key = key;
        this.configuredValue = configuredValue;
        this.legacyChinese = legacyChinese;
        this.legacyEnglish = legacyEnglish;
    }

    public Text text(CleanerConfig config, Messages messages, Map<String, Integer> numbers) {
        String value = configuredValue.apply(config);
        if (value == null || value.trim().isEmpty() || value.equals(legacyChinese) || value.equals(legacyEnglish)) {
            var args = new ArrayList<Arg>(numbers.size());
            numbers.forEach((name, number) -> args.add(Arg.string(name, number.toString())));
            return Text.of(messages.key(key), args);
        }
        for (var entry : numbers.entrySet()) {
            value = value.replace("{" + entry.getKey().toUpperCase(Locale.ROOT) + "}", entry.getValue().toString());
        }
        return Text.literal(LegacyConfigText.text(value));
    }
}
