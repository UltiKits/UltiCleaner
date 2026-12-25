package com.ultikits.plugins.cleaner.service;

import com.ultikits.plugins.cleaner.config.BroadcastTemplate;
import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.plugins.cleaner.events.CleanCompleteEvent;
import com.ultikits.plugins.cleaner.events.PreEntityCleanEvent;
import com.ultikits.plugins.cleaner.events.PreItemCleanEvent;
import com.ultikits.plugins.cleaner.utils.ConsoleText;
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Scheduled;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.interfaces.ConfigChangeListener;
import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.scheduling.TaskHandle;
import com.ultikits.ultitools.scheduling.Ticks;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;

import java.util.*;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

/**
 * Service for managing entity and item cleanup.
 * Supports batch processing, smart cleanup, TPS-adaptive thresholds,
 * and custom events for extensibility.
 *
 * @author wisdomme
 * @version 2.0.0
 */
@Service
public class CleanerService {

    @Autowired
    private UltiToolsPlugin plugin;

    @Autowired
    private CleanerConfig config;

    @Autowired
    private TpsAwareScheduler tpsScheduler;

    @Autowired
    private Scheduler scheduler;

    @Autowired
    private Messages messages;

    // The resolved lists, always replaced as a whole
    private CleanupLists lists = new CleanupLists(Set.of(), Set.of(), Set.of());

    // A panel edit reloads the configuration object without calling the module's reload hook
    // (UltiKits/UltiCleaner#74); /ul reload reloads it too, before the hook
    private final ConfigChangeListener listRefresher = changed -> loadLists();

    // Track countdown state
    private int itemCountdown;
    private int entityCountdown;

    // Smart clean tracking
    private long lastSmartCleanTime = 0;

    // Batch processing state: one flag per batch kind, so an item batch and an entity batch started
    // in the same tick both run (UltiKits/UltiCleaner#15). Each flag is set by the method that starts
    // its batch and cleared when that batch's timer task finishes.
    private boolean itemCleaningInProgress = false;
    private boolean entityCleaningInProgress = false;

    private final Set<TaskHandle> batchTasks = new HashSet<>();
    private boolean shutDown = false;
    
    /**
     * Initialize the cleaner service.
     * Note: Tasks are now automatically scheduled via @Scheduled annotations.
     */
    public void init() {
        loadLists();
        restartCountdowns();
        config.removeChangeListener(listRefresher);
        config.addChangeListener(listRefresher);
    }

    /**
     * Clear the batch state without submitting work to the retiring scheduler.
     */
    public void shutdown() {
        shutDown = true;
        config.removeChangeListener(listRefresher);
        for (TaskHandle task : batchTasks) {
            task.cancel();
        }
        batchTasks.clear();
        itemCleaningInProgress = false;
        entityCleaningInProgress = false;
    }

    /**
     * Restart both countdowns from the configured intervals. The lists need nothing here: they are rebuilt,
     * and their bad entries named, whenever the configuration object is reloaded.
     */
    public void restartCountdowns() {
        itemCountdown = config.getItemCleanInterval();
        entityCountdown = config.getEntityCleanInterval();
    }

    /**
     * Resolve the configured lists and replace the current ones.
     */
    private void loadLists() {
        // Item whitelist, resolved the way the server resolves a material name, so a lower-case
        // entry protects its material; an entry that names no material protects nothing and is
        // named in a warning rather than accepted silently
        Set<String> itemWhitelist = new HashSet<>();
        if (config.getItemWhitelist() != null) {
            for (Object entry : config.getItemWhitelist()) {
                Material material = entry == null ? null : Material.matchMaterial(String.valueOf(entry).trim());
                if (material != null) {
                    itemWhitelist.add(material.name());
                } else {
                    plugin.getLogger().warn(ConsoleText.render(messages, "cleaner.log.unknown.whitelist.material",
                            Arg.string("value", String.valueOf(entry))));
                }
            }
        }
        
        // Entity types to clean
        Set<EntityType> entityTypes = new HashSet<>();
        if (config.getEntityTypes() != null) {
            for (String type : config.getEntityTypes()) {
                try {
                    entityTypes.add(EntityType.valueOf(type.toUpperCase()));
                } catch (IllegalArgumentException e) {
                    plugin.getLogger().warn(ConsoleText.render(messages, "cleaner.log.unknown.entity.type",
                            Arg.string("type", type)));
                }
            }
            if (!config.getEntityTypes().isEmpty() && entityTypes.isEmpty()) {
                plugin.getLogger().warn(ConsoleText.render(messages, "cleaner.log.no.known.entity.types"));
            }
        }
        
        // World blacklist
        Set<String> worldBlacklist = new HashSet<>();
        if (config.getWorldBlacklist() != null) {
            worldBlacklist.addAll(config.getWorldBlacklist());
        }

        lists = new CleanupLists(itemWhitelist, entityTypes, worldBlacklist);

        // A list with nothing usable in it would silently switch every countdown warning off
        warnIfEmpty("item.warn-times", config.getItemWarnTimes());
        warnIfEmpty("entity.warn-times", config.getEntityWarnTimes());
    }

    /** The configured lists as resolved for cleanup; never changed after construction. */
    record CleanupLists(Set<String> itemWhitelist, Set<EntityType> entityTypes, Set<String> worldBlacklist) {
    }

    /**
     * What one cleanup removes and spares. A cleanup takes these once, when it starts, and uses them until its
     * last batch, so a configuration change in between applies to the next cleanup as a whole.
     */
    private record CleanupRules(CleanupLists lists, boolean ignoreNamedItems, int ignoreRecentSeconds,
                                boolean spareNamed, boolean spareLeashed, boolean spareTamed,
                                boolean sparePersistent) {
        private boolean coversWorld(World world) {
            return !lists.worldBlacklist().contains(world.getName());
        }
    }

    private CleanupRules currentRules() {
        return new CleanupRules(lists, config.isItemIgnoreNamed(), config.getItemIgnoreRecentSeconds(),
                config.isEntityWhitelistNamed(), config.isEntityWhitelistLeashed(), config.isEntityWhitelistTamed(),
                config.isEntityWhitelistPersistent());
    }

    /**
     * Whether {@code seconds} is one of the countdown marks of a {@code warn-times} list.
     * <p>
     * The framework binds each element of the list as the declared {@code Integer}, including numbers a 6.2
     * file stored as text, and skips an element it cannot bind with a located warning, so the list holds
     * only whole seconds. A list that bound to nothing (empty in the file, or every element skipped) is
     * not used: the declared default list applies instead and {@link #loadLists()} names it at enable and
     * reload (UltiKits/UltiCleaner#34). The list is read from the config on every tick, so a change applies
     * without waiting for a reload.
     *
     * @param configured the list as bound from the file; {@code null} means no warnings
     * @param seconds    the seconds left on the countdown
     * @return whether to warn at this second
     */
    private static boolean isWarnMark(List<Integer> configured, int seconds) {
        if (configured == null) {
            return false;
        }
        return (configured.isEmpty() ? CleanerConfig.DEFAULT_WARN_TIMES : configured).contains(seconds);
    }

    private void warnIfEmpty(String key, List<Integer> configured) {
        if (configured != null && configured.isEmpty()) {
            plugin.getLogger().warn(ConsoleText.render(messages, "cleaner.log.empty.warn.times",
                    Arg.string("key", key), Arg.string("default", String.valueOf(CleanerConfig.DEFAULT_WARN_TIMES))));
        }
    }

    /**
     * Check if smart cleanup should be triggered.
     * Runs every 5 seconds (100 ticks).
     */
    @Scheduled(period = 100, async = false)
    public void checkSmartClean() {
        if (!config.isSmartCleanEnabled() || isCleaningInProgress()) {
            return;
        }
        
        // Check cooldown
        long now = System.currentTimeMillis();
        if (now - lastSmartCleanTime < config.getSmartCleanCooldown() * 1000L) {
            return;
        }
        
        // Get thresholds (adjusted by TPS if enabled)
        int itemThreshold = tpsScheduler != null ? 
            tpsScheduler.applyThresholdReduction(config.getItemMaxThreshold()) : 
            config.getItemMaxThreshold();
        int mobThreshold = tpsScheduler != null ? 
            tpsScheduler.applyThresholdReduction(config.getMobMaxThreshold()) : 
            config.getMobMaxThreshold();
        
        // Count current entities
        int itemCount = 0;
        int mobCount = 0;
        
        for (World world : Bukkit.getWorlds()) {
            if (lists.worldBlacklist().contains(world.getName())) {
                continue;
            }
            for (Entity entity : world.getEntities()) {
                if (entity instanceof Item) {
                    itemCount++;
                } else if (lists.entityTypes().contains(entity.getType())) {
                    mobCount++;
                }
            }
        }
        
        // Trigger smart clean if thresholds exceeded
        boolean shouldCleanItems = itemCount > itemThreshold;
        boolean shouldCleanMobs = mobCount > mobThreshold;
        
        if (shouldCleanItems || shouldCleanMobs) {
            lastSmartCleanTime = now;
            broadcastMessage(BroadcastTemplate.SMART_TRIGGERED.text(config, messages, Map.of()));
            
            if (shouldCleanItems) {
                cleanItemsWithBatch(PreItemCleanEvent.CleanTrigger.SMART);
            }
            if (shouldCleanMobs) {
                cleanEntitiesWithBatch(PreEntityCleanEvent.CleanTrigger.SMART);
            }
        }
    }
    
    /**
     * Item cleanup tick.
     * Runs every second (20 ticks) to countdown and trigger cleanup.
     */
    @Scheduled(period = 20, async = false)
    public void tickItemClean() {
        if (!config.isItemCleanEnabled()) {
            return;
        }
        itemCountdown--;
        
        // Check if we need to warn
        if (isWarnMark(config.getItemWarnTimes(), itemCountdown)) {
            broadcastWarn(itemCountdown);
        }
        
        // Clean if countdown reached
        if (itemCountdown <= 0) {
            cleanItemsWithBatch(PreItemCleanEvent.CleanTrigger.SCHEDULED);
            itemCountdown = config.getItemCleanInterval();
        }
    }
    
    /**
     * Entity cleanup tick.
     * Runs every second (20 ticks) to countdown and trigger cleanup.
     */
    @Scheduled(period = 20, async = false)
    public void tickEntityClean() {
        if (!config.isEntityCleanEnabled()) {
            return;
        }
        entityCountdown--;
        
        // Check if we need to warn for entities
        if (isWarnMark(config.getEntityWarnTimes(), entityCountdown)) {
            broadcastEntityWarn(entityCountdown);
        }
        
        if (entityCountdown <= 0) {
            cleanEntitiesWithBatch(PreEntityCleanEvent.CleanTrigger.SCHEDULED);
            entityCountdown = config.getEntityCleanInterval();
        }
    }
    
    /**
     * Clean items with batch processing and event support.
     */
    private void cleanItemsWithBatch(PreItemCleanEvent.CleanTrigger trigger) {
        cleanItemsWithBatch(trigger, count -> { });
    }

    /**
     * Clean items with batch processing and event support, reporting the outcome to {@code done}.
     *
     * @param trigger what started this cleanup
     * @param done    receives the number of items removed exactly once, on every path: 0 when an item
     *                batch is already running, when a listener cancelled the cleanup, or when there was
     *                nothing to clean; otherwise the count, after the batch's last tick
     */
    private void cleanItemsWithBatch(PreItemCleanEvent.CleanTrigger trigger, IntConsumer done) {
        cleanItemsWithBatch(trigger, done, null);
    }

    private void cleanItemsWithBatch(PreItemCleanEvent.CleanTrigger trigger, IntConsumer done,
                                     CommandSender sender) {
        if (itemCleaningInProgress) {
            done.accept(0);
            return;
        }
        
        long startTime = System.currentTimeMillis();
        CleanupRules rules = currentRules();
        List<UUID> itemsToClean = collectItemsToClean(rules);
        
        // Fire pre-clean event
        PreItemCleanEvent preEvent = new PreItemCleanEvent(itemsToClean, null, trigger);
        Bukkit.getPluginManager().callEvent(preEvent);
        
        if (preEvent.isCancelled()) {
            broadcastCompletion(BroadcastTemplate.CANCELLED.text(config, messages, Map.of()), sender);
            done.accept(0);
            return;
        }
        
        // Use modified list from event
        List<UUID> finalItems = preEvent.getItemUuids();
        
        if (finalItems.isEmpty()) {
            broadcastItemCleaned(0, sender);
            done.accept(0);
            return;
        }
        
        // Batch remove
        itemCleaningInProgress = true;
        removeEntitiesInBatches(finalItems, config.getCleanBatchSize(),
                item -> rules.coversWorld(item.getWorld()), count -> {
            itemCleaningInProgress = false;
            long duration = System.currentTimeMillis() - startTime;
            broadcastItemCleaned(count, sender);
            // done runs after the ITEMS event has been dispatched, so an ALL event it completes follows it
            fireCompleteEvent(CleanCompleteEvent.CleanType.ITEMS, count, duration, convertTrigger(trigger),
                    () -> done.accept(count));
        });
    }
    
    /**
     * Clean entities with batch processing and event support.
     */
    private void cleanEntitiesWithBatch(PreEntityCleanEvent.CleanTrigger trigger) {
        cleanEntitiesWithBatch(trigger, count -> { });
    }

    /**
     * Clean entities with batch processing and event support, reporting the outcome to {@code done}.
     *
     * @param trigger what started this cleanup
     * @param done    receives the number of entities removed exactly once, on every path: 0 when an
     *                entity batch is already running, when a listener cancelled the cleanup, or when
     *                there was nothing to clean; otherwise the count, after the batch's last tick
     */
    private void cleanEntitiesWithBatch(PreEntityCleanEvent.CleanTrigger trigger, IntConsumer done) {
        cleanEntitiesWithBatch(trigger, done, null);
    }

    private void cleanEntitiesWithBatch(PreEntityCleanEvent.CleanTrigger trigger, IntConsumer done,
                                        CommandSender sender) {
        if (entityCleaningInProgress) {
            done.accept(0);
            return;
        }
        
        long startTime = System.currentTimeMillis();
        Map<EntityType, Integer> typeCounts = new HashMap<>();
        CleanupRules rules = currentRules();
        List<UUID> entitiesToClean = collectEntitiesToClean(rules, typeCounts);
        
        // Fire pre-clean event
        PreEntityCleanEvent preEvent = new PreEntityCleanEvent(entitiesToClean, null, trigger, typeCounts);
        Bukkit.getPluginManager().callEvent(preEvent);
        
        if (preEvent.isCancelled()) {
            broadcastCompletion(BroadcastTemplate.CANCELLED.text(config, messages, Map.of()), sender);
            done.accept(0);
            return;
        }
        
        // Use modified list from event
        List<UUID> finalEntities = preEvent.getEntityUuids();
        
        if (finalEntities.isEmpty()) {
            done.accept(0);
            return;
        }
        
        // Batch remove
        entityCleaningInProgress = true;
        removeEntitiesInBatches(finalEntities, config.getCleanBatchSize(),
                entity -> isEntityEligible(rules, entity), count -> {
            entityCleaningInProgress = false;
            long duration = System.currentTimeMillis() - startTime;
            broadcastEntityCleaned(count, sender);
            // done runs after the ENTITIES event has been dispatched, so an ALL event it completes follows it
            fireCompleteEvent(CleanCompleteEvent.CleanType.ENTITIES, count, duration, convertTrigger(trigger),
                    () -> done.accept(count));
        });
    }

    /**
     * Fire a {@link CleanCompleteEvent} asynchronously, as every completed cleanup does, then run
     * {@code afterDispatch} on the same asynchronous task once every listener has returned.
     */
    private void fireCompleteEvent(CleanCompleteEvent.CleanType type, int count, long durationMs,
                                   CleanCompleteEvent.CleanTrigger trigger, Runnable afterDispatch) {
        scheduler.async().run(() -> {
            Bukkit.getPluginManager().callEvent(new CleanCompleteEvent(type, count, durationMs, trigger));
            afterDispatch.run();
        });
    }

    /**
     * Fire the {@code ALL} event of {@code /clean all}. Called by whichever half finishes last: from the
     * asynchronous task that has just dispatched that half's own event, where it is dispatched
     * directly, so it follows any component events (separately submitted asynchronous tasks may run in
     * any order); or, for a half that fired no event (nothing to clean, or cancelled), from the main
     * thread, where the asynchronous event has to be handed to the scheduler.
     */
    private void fireAllEvent(int count, long durationMs) {
        Runnable dispatch = () -> Bukkit.getPluginManager().callEvent(new CleanCompleteEvent(
                CleanCompleteEvent.CleanType.ALL, count, durationMs, CleanCompleteEvent.CleanTrigger.MANUAL));
        if (scheduler.global().isCurrentThread()) {
            scheduler.async().run(dispatch);
        } else {
            dispatch.run();
        }
    }
    
    /**
     * Collect items that should be cleaned.
     */
    private List<UUID> collectItemsToClean(CleanupRules rules) {
        List<UUID> items = new ArrayList<>();
        
        for (World world : Bukkit.getWorlds()) {
            if (!rules.coversWorld(world)) {
                continue;
            }
            
            for (Entity entity : world.getEntities()) {
                if (entity instanceof Item) {
                    Item item = (Item) entity;
                    
                    // Check if in whitelist
                    if (item.getItemStack() != null) {
                        String typeName = item.getItemStack().getType().name();
                        if (rules.lists().itemWhitelist().contains(typeName)) {
                            continue;
                        }
                        
                        // Check if named
                        if (rules.ignoreNamedItems() && 
                            item.getItemStack().hasItemMeta() && 
                            item.getItemStack().getItemMeta().hasDisplayName()) {
                            continue;
                        }
                    }
                    
                    // Check if recently dropped
                    if (rules.ignoreRecentSeconds() > 0) {
                        int ticksAlive = item.getTicksLived();
                        if (ticksAlive < rules.ignoreRecentSeconds() * 20) {
                            continue;
                        }
                    }
                    
                    items.add(entity.getUniqueId());
                }
            }
        }
        
        return items;
    }
    
    /**
     * Collect entities that should be cleaned.
     */
    private List<UUID> collectEntitiesToClean(CleanupRules rules, Map<EntityType, Integer> typeCounts) {
        List<UUID> entities = new ArrayList<>();
        
        for (World world : Bukkit.getWorlds()) {
            if (!rules.coversWorld(world)) {
                continue;
            }
            
            for (Entity entity : world.getEntities()) {
                if (!isEntityEligible(rules, entity)) {
                    continue;
                }
                entities.add(entity.getUniqueId());
                typeCounts.merge(entity.getType(), 1, Integer::sum);
            }
        }
        
        return entities;
    }
    
    private static boolean isEntityEligible(CleanupRules rules, Entity entity) {
        if (!rules.lists().entityTypes().contains(entity.getType())
                || !rules.coversWorld(entity.getWorld())
                || (rules.spareNamed() && entity.getCustomName() != null)) {
            return false;
        }
        if (entity instanceof LivingEntity living) {
            if (rules.sparePersistent() && !living.getRemoveWhenFarAway()) {
                return false;
            }
            if (rules.spareLeashed() && living.isLeashed()) {
                return false;
            }
            if (rules.spareTamed() && living instanceof Tameable tameable && tameable.isTamed()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Remove entities in batches to avoid lag spikes.
     * <p>
     * Holds no in-progress state of its own: the caller owns its batch kind's flag and clears it in
     * {@code onComplete}, which runs once the last batch tick has finished.
     */
    private void removeEntitiesInBatches(List<UUID> uuids, int batchSize, Predicate<Entity> eligible,
                                         java.util.function.Consumer<Integer> onComplete) {
        if (uuids.isEmpty()) {
            onComplete.accept(0);
            return;
        }
        
        AtomicInteger removedCount = new AtomicInteger(0);
        AtomicInteger currentIndex = new AtomicInteger(0);
        int totalCount = uuids.size();
        
        TaskHandle batch = scheduler.global().runRepeating(Duration.ZERO, Ticks.TICK, task -> {
            if (shutDown) {
                task.cancel();
                batchTasks.remove(task);
                return;
            }
            int processed = 0;
            
            while (processed < batchSize && currentIndex.get() < uuids.size()) {
                UUID uuid = uuids.get(currentIndex.getAndIncrement());
                Entity entity = Bukkit.getEntity(uuid);
                
                if (entity != null && !(entity instanceof Player)) {
                    if (!scheduler.entity(entity).isCurrentThread()) {
                        plugin.getLogger().warn(ConsoleText.render(messages, "cleaner.log.entity.cleanup.wrong.thread",
                                Arg.string("uuid", uuid.toString())));
                    } else if (entity.isValid() && eligible.test(entity)) {
                        entity.remove();
                        removedCount.incrementAndGet();
                    }
                }
                processed++;
            }
            
            // Show progress if enabled
            if (config.isShowCleanProgress() && currentIndex.get() < uuids.size()) {
                Text progressMsg = BroadcastTemplate.PROGRESS.text(config, messages,
                        Map.of("current", currentIndex.get(), "total", totalCount));
                
                Bukkit.getOnlinePlayers().stream()
                    .filter(Player::isOp)
                    .forEach(op -> messages.send(op, progressMsg));
            }
            
            // Check if done
            if (currentIndex.get() >= uuids.size()) {
                task.cancel();
                batchTasks.remove(task);
                onComplete.accept(removedCount.get());
            }
        });
        batchTasks.add(batch);
    }
    
    /**
     * Convert PreItemCleanEvent trigger to CleanCompleteEvent trigger.
     */
    private CleanCompleteEvent.CleanTrigger convertTrigger(PreItemCleanEvent.CleanTrigger trigger) {
        switch (trigger) {
            case SMART: return CleanCompleteEvent.CleanTrigger.SMART;
            case MANUAL: return CleanCompleteEvent.CleanTrigger.MANUAL;
            default: return CleanCompleteEvent.CleanTrigger.SCHEDULED;
        }
    }
    
    /**
     * Convert PreEntityCleanEvent trigger to CleanCompleteEvent trigger.
     */
    private CleanCompleteEvent.CleanTrigger convertTrigger(PreEntityCleanEvent.CleanTrigger trigger) {
        switch (trigger) {
            case SMART: return CleanCompleteEvent.CleanTrigger.SMART;
            case MANUAL: return CleanCompleteEvent.CleanTrigger.MANUAL;
            default: return CleanCompleteEvent.CleanTrigger.SCHEDULED;
        }
    }
    
    private void broadcastMessage(Text message) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            messages.send(player, message);
        }
    }

    private void broadcastWarn(int seconds) {
        broadcastMessage(BroadcastTemplate.ITEM_WARNING.text(config, messages, Map.of("time", seconds)));
    }

    private void broadcastEntityWarn(int seconds) {
        broadcastMessage(BroadcastTemplate.ENTITY_WARNING.text(config, messages, Map.of("time", seconds)));
    }

    private void broadcastItemCleaned(int count, CommandSender sender) {
        broadcastCompletion(BroadcastTemplate.ITEM_CLEANED.text(config, messages, Map.of("count", count)), sender);
    }

    private void broadcastEntityCleaned(int count, CommandSender sender) {
        if (count > 0) {
            broadcastCompletion(BroadcastTemplate.ENTITY_CLEANED.text(config, messages, Map.of("count", count)), sender);
        }
    }

    /** Keep the player broadcast, and reply to a command sender it does not reach (such as console). */
    private void broadcastCompletion(Text message, CommandSender sender) {
        broadcastMessage(message);
        if (sender != null && !(sender instanceof Player)) {
            messages.send(sender, message);
        }
    }

    /**
     * Get remaining seconds until next item cleanup.
     */
    public int getItemCountdown() {
        return itemCountdown;
    }
    
    /**
     * Get remaining seconds until next entity cleanup.
     */
    public int getEntityCountdown() {
        return entityCountdown;
    }
    
    /**
     * Force immediate item cleanup.
     * 
     * @return number of items collected for cleaning (actual removal is async)
     */
    public int forceCleanItems() {
        return forceCleanItems(null);
    }

    /** As {@link #forceCleanItems()}, also replying to a sender outside the player broadcast. */
    public int forceCleanItems(CommandSender sender) {
        List<UUID> items = collectItemsToClean(currentRules());
        cleanItemsWithBatch(PreItemCleanEvent.CleanTrigger.MANUAL, count -> { }, sender);
        itemCountdown = config.getItemCleanInterval();
        return items.size();
    }
    
    /**
     * Force immediate entity cleanup.
     * 
     * @return number of entities collected for cleaning (actual removal is async)
     */
    public int forceCleanEntities() {
        return forceCleanEntities(null);
    }

    /** As {@link #forceCleanEntities()}, also replying to a sender outside the player broadcast. */
    public int forceCleanEntities(CommandSender sender) {
        Map<EntityType, Integer> typeCounts = new HashMap<>();
        List<UUID> entities = collectEntitiesToClean(currentRules(), typeCounts);
        cleanEntitiesWithBatch(PreEntityCleanEvent.CleanTrigger.MANUAL, count -> { }, sender);
        entityCountdown = config.getEntityCleanInterval();
        return entities.size();
    }
    
    /**
     * Force an immediate item cleanup and entity cleanup together ({@code /clean all}).
     * <p>
     * Each half that runs a cleanup batch fires its own {@code ITEMS} or {@code ENTITIES}
     * {@link CleanCompleteEvent} when the batch finishes. A half that is cancelled or has an empty
     * target list after listeners run contributes zero and skips its own event. After both halves
     * finish and any component events have fired, one {@link CleanCompleteEvent.CleanType#ALL} event
     * fires with the total number removed, the time since this call, and trigger {@code MANUAL}
     * (UltiKits/UltiCleaner#16).
     *
     * @return the numbers of items and of entities collected for cleaning, in that order
     *         (actual removal is batched over the following ticks)
     */
    public int[] forceCleanAll() {
        return forceCleanAll(null);
    }

    /** As {@link #forceCleanAll()}, replying to the sender as each component cleanup completes. */
    public int[] forceCleanAll(CommandSender sender) {
        long startTime = System.currentTimeMillis();
        int itemCount = collectItemsToClean(currentRules()).size();
        int entityCount = collectEntitiesToClean(currentRules(), new HashMap<>()).size();

        AtomicInteger halvesPending = new AtomicInteger(2);
        AtomicInteger removed = new AtomicInteger(0);
        IntConsumer halfDone = count -> {
            removed.addAndGet(count);
            if (halvesPending.decrementAndGet() == 0) {
                fireAllEvent(removed.get(), System.currentTimeMillis() - startTime);
            }
        };
        cleanItemsWithBatch(PreItemCleanEvent.CleanTrigger.MANUAL, halfDone, sender);
        cleanEntitiesWithBatch(PreEntityCleanEvent.CleanTrigger.MANUAL, halfDone, sender);

        itemCountdown = config.getItemCleanInterval();
        entityCountdown = config.getEntityCleanInterval();
        return new int[] {itemCount, entityCount};
    }

    /**
     * Get current entity counts for status display.
     */
    public Map<String, Integer> getEntityCounts() {
        Map<String, Integer> counts = new HashMap<>();
        int itemCount = 0;
        int mobCount = 0;
        int totalEntities = 0;
        
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                totalEntities++;
                if (entity instanceof Item) {
                    itemCount++;
                } else if (lists.entityTypes().contains(entity.getType())) {
                    mobCount++;
                }
            }
        }
        
        counts.put("items", itemCount);
        counts.put("mobs", mobCount);
        counts.put("total", totalEntities);
        return counts;
    }
    
    /**
     * Get the total number of loaded chunks across every world.
     * <p>
     * A plain server statistic printed by {@code /clean check}, unrelated to any cleanup this
     * module performs. It lived on the chunk-unload service until that feature was removed
     * (UltiKits/UltiCleaner#27).
     *
     * @return the number of loaded chunks, summed over every world
     */
    public int getTotalLoadedChunks() {
        int total = 0;
        for (World world : Bukkit.getWorlds()) {
            total += world.getLoadedChunks().length;
        }
        return total;
    }
    
    /**
     * Check if any cleanup is currently in progress.
     *
     * @return true while an item batch or an entity batch is running
     */
    public boolean isCleaningInProgress() {
        return itemCleaningInProgress || entityCleaningInProgress;
    }

    /**
     * Check if an item cleanup batch is currently running.
     *
     * @return true from the start of an item batch until its last tick finishes
     */
    public boolean isItemCleaningInProgress() {
        return itemCleaningInProgress;
    }

    /**
     * Check if an entity cleanup batch is currently running.
     *
     * @return true from the start of an entity batch until its last tick finishes
     */
    public boolean isEntityCleaningInProgress() {
        return entityCleaningInProgress;
    }
    
    /**
     * Get TPS scheduler for status display.
     */
    public TpsAwareScheduler getTpsScheduler() {
        return tpsScheduler;
    }
}
