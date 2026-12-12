package com.ultikits.plugins.cleaner.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;
import com.ultikits.ultitools.annotations.config.NotEmpty;
import com.ultikits.ultitools.annotations.config.Pattern;
import com.ultikits.ultitools.annotations.config.Range;

import lombok.Getter;
import lombok.Setter;

/**
 * Configuration for UltiCleaner.
 * Supports item cleanup, entity cleanup, smart cleanup,
 * and TPS-adaptive thresholds.
 *
 * @author wisdomme
 * @version 2.0.0
 */
@Getter
@Setter
@ConfigEntity("config/cleaner.yml")
public class CleanerConfig extends AbstractConfigEntity {

    /**
     * Default of both {@code item.warn-times} and {@code entity.warn-times}. The framework binds each
     * list element as an {@code Integer} and skips one that is not a whole number with a located
     * warning, so a file's list is used as far as it binds (UltiKits/UltiCleaner#22); a list that binds
     * to nothing is replaced by this default, with a warning from the service (UltiKits/UltiCleaner#34).
     * These two fields carry no {@code @NotEmpty}, although the framework's {@code @NotEmpty} now covers lists
     * (UltiKits/UltiTools-Reborn#632): the module's own warning, which names the key and the default at every
     * enable and reload, predates it and is kept as worded. {@code entity.types} carries it, so
     * {@code entity.types: []} runs on the declared default types with the framework's warning and the file
     * unchanged.
     */
    public static final List<Integer> DEFAULT_WARN_TIMES =
            Collections.unmodifiableList(Arrays.asList(60, 30, 10, 5, 3, 2, 1));
    
    // ============ Item Cleanup ============
    @ConfigEntry(path = "item.enabled", comment = "{cleaner.cleaner.config.comment.item.enabled}")
    private boolean itemCleanEnabled = true;

    @Range(min = 10, max = 3600)
    @ConfigEntry(path = "item.interval", comment = "{cleaner.cleaner.config.comment.item.interval}")
    private int itemCleanInterval = 300;

    @ConfigEntry(path = "item.warn-times", comment = "{cleaner.cleaner.config.comment.item.warn.times}")
    private List<Integer> itemWarnTimes = new ArrayList<>(DEFAULT_WARN_TIMES);

    @ConfigEntry(path = "item.whitelist", comment = "{cleaner.cleaner.config.comment.item.whitelist}")
    private List<String> itemWhitelist = Arrays.asList(
        "DIAMOND",
        "EMERALD",
        "NETHER_STAR",
        "BEACON",
        "ELYTRA"
    );

    @ConfigEntry(path = "item.ignore-named", comment = "{cleaner.cleaner.config.comment.item.ignore.named}")
    private boolean itemIgnoreNamed = true;

    @Range(min = 0, max = 300)
    @ConfigEntry(path = "item.ignore-recent", comment = "{cleaner.cleaner.config.comment.item.ignore.recent}")
    private int itemIgnoreRecentSeconds = 30;
    
    // ============ Entity Cleanup ============
    @ConfigEntry(path = "entity.enabled", comment = "{cleaner.cleaner.config.comment.entity.enabled}")
    private boolean entityCleanEnabled = true;

    @Range(min = 10, max = 7200)
    @ConfigEntry(path = "entity.interval", comment = "{cleaner.cleaner.config.comment.entity.interval}")
    private int entityCleanInterval = 600;

    @ConfigEntry(path = "entity.warn-times", comment = "{cleaner.cleaner.config.comment.entity.warn.times}")
    private List<Integer> entityWarnTimes = new ArrayList<>(DEFAULT_WARN_TIMES);

    @NotEmpty
    @ConfigEntry(path = "entity.types", comment = "{cleaner.cleaner.config.comment.entity.types}")
    private List<String> entityTypes = Arrays.asList(
        "ZOMBIE",
        "SKELETON",
        "CREEPER",
        "SPIDER",
        "CAVE_SPIDER",
        "ENDERMAN",
        "WITCH",
        "SLIME",
        "PHANTOM"
    );

    @ConfigEntry(path = "entity.whitelist-named", comment = "{cleaner.cleaner.config.comment.entity.whitelist.named}")
    private boolean entityWhitelistNamed = true;

    @ConfigEntry(path = "entity.whitelist-leashed", comment = "{cleaner.cleaner.config.comment.entity.whitelist.leashed}")
    private boolean entityWhitelistLeashed = true;

    @ConfigEntry(path = "entity.whitelist-tamed", comment = "{cleaner.cleaner.config.comment.entity.whitelist.tamed}")
    private boolean entityWhitelistTamed = true;

    @ConfigEntry(path = "entity.whitelist-persistent", comment = "{cleaner.cleaner.config.comment.entity.whitelist.persistent}")
    private boolean entityWhitelistPersistent = true;
    
    // ============ World Settings ============
    @ConfigEntry(path = "worlds.blacklist", comment = "{cleaner.cleaner.config.comment.worlds.blacklist}")
    private List<String> worldBlacklist = Arrays.asList(
        "world_creative"
    );
    
    // ============ Smart Cleanup ============
    @ConfigEntry(path = "smart.enabled", comment = "{cleaner.cleaner.config.comment.smart.enabled}")
    private boolean smartCleanEnabled = false;

    @Range(min = 100, max = 10000)
    @ConfigEntry(path = "smart.item-threshold", comment = "{cleaner.cleaner.config.comment.smart.item.threshold}")
    private int itemMaxThreshold = 2000;

    @Range(min = 100, max = 5000)
    @ConfigEntry(path = "smart.mob-threshold", comment = "{cleaner.cleaner.config.comment.smart.mob.threshold}")
    private int mobMaxThreshold = 1000;

    @Range(min = 30, max = 600)
    @ConfigEntry(path = "smart.cooldown", comment = "{cleaner.cleaner.config.comment.smart.cooldown}")
    private int smartCleanCooldown = 60;

    // ============ Batch Processing ============
    @Range(min = 10, max = 500)
    @ConfigEntry(path = "batch.size", comment = "{cleaner.cleaner.config.comment.batch.size}")
    private int cleanBatchSize = 50;

    @ConfigEntry(path = "batch.show-progress", comment = "{cleaner.cleaner.config.comment.batch.show.progress}")
    private boolean showCleanProgress = false;
    
    // ============ TPS Adaptive ============
    @ConfigEntry(path = "tps.adaptive-enabled", comment = "{cleaner.cleaner.config.comment.tps.adaptive.enabled}")
    private boolean tpsAdaptiveEnabled = true;

    @NotEmpty
    @ConfigEntry(path = "tps.sample-window", comment = "{cleaner.cleaner.config.comment.tps.sample.window}")
    private String tpsSampleWindow = "1m";

    @Range(min = 10, max = 20)
    @ConfigEntry(path = "tps.low-threshold", comment = "{cleaner.cleaner.config.comment.tps.low.threshold}")
    private double lowTpsThreshold = 18.0;

    @Range(min = 5, max = 18)
    @ConfigEntry(path = "tps.critical-threshold", comment = "{cleaner.cleaner.config.comment.tps.critical.threshold}")
    private double criticalTpsThreshold = 15.0;

    @Range(min = 0, max = 80)
    @ConfigEntry(path = "tps.low-reduction", comment = "{cleaner.cleaner.config.comment.tps.low.reduction}")
    private int lowTpsReduction = 30;

    @Range(min = 0, max = 90)
    @ConfigEntry(path = "tps.critical-reduction", comment = "{cleaner.cleaner.config.comment.tps.critical.reduction}")
    private int criticalTpsReduction = 50;
    
    // ============ Messages ============
    @Pattern(regex = "(?s).*[^\\x00-\\x20].*")
    @ConfigEntry(path = "messages.warn", comment = "{cleaner.cleaner.config.comment.messages.warn}",
            previousComments = {"Cleanup warning message ({TIME} is the remaining seconds)", "清理警告消息 ({TIME}为剩余秒数)"})
    private String warnMessage;

    @Pattern(regex = "(?s).*[^\\x00-\\x20].*")
    @ConfigEntry(path = "messages.entity-warn", comment = "{cleaner.cleaner.config.comment.messages.entity.warn}",
            previousComments = {"Entity cleanup warning message", "实体清理警告消息"})
    private String entityWarnMessage;

    @Pattern(regex = "(?s).*[^\\x00-\\x20].*")
    @ConfigEntry(path = "messages.item-cleaned", comment = "{cleaner.cleaner.config.comment.messages.item.cleaned}",
            previousComments = {"Item cleanup finished message ({COUNT} is the number cleaned)", "物品清理完成消息 ({COUNT}为清理数量)"})
    private String itemCleanedMessage;

    @Pattern(regex = "(?s).*[^\\x00-\\x20].*")
    @ConfigEntry(path = "messages.entity-cleaned", comment = "{cleaner.cleaner.config.comment.messages.entity.cleaned}",
            previousComments = {"Entity cleanup finished message ({COUNT} is the number cleaned)", "实体清理完成消息 ({COUNT}为清理数量)"})
    private String entityCleanedMessage;

    @Pattern(regex = "(?s).*[^\\x00-\\x20].*")
    @ConfigEntry(path = "messages.smart-triggered", comment = "{cleaner.cleaner.config.comment.messages.smart.triggered}",
            previousComments = {"Smart cleanup triggered message", "智能清理触发消息"})
    private String smartCleanTriggeredMessage;

    @Pattern(regex = "(?s).*[^\\x00-\\x20].*")
    @ConfigEntry(path = "messages.clean-progress", comment = "{cleaner.cleaner.config.comment.messages.clean.progress}",
            previousComments = {"Cleanup progress message", "清理进度消息"})
    private String cleanProgressMessage;

    @Pattern(regex = "(?s).*[^\\x00-\\x20].*")
    @ConfigEntry(path = "messages.clean-cancelled", comment = "{cleaner.cleaner.config.comment.messages.clean.cancelled}",
            previousComments = {"Cleanup cancelled message", "清理被取消消息"})
    private String cleanCancelledMessage;
    
    public CleanerConfig() {
        super("config/cleaner.yml");
    }
}
