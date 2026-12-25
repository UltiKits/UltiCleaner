package com.ultikits.plugins.cleaner;

import com.ultikits.plugins.cleaner.config.RemovedConfigKeys;
import com.ultikits.plugins.cleaner.service.CleanerService;
import com.ultikits.plugins.cleaner.service.TpsAwareScheduler;
import com.ultikits.plugins.cleaner.utils.ConsoleText;
import com.ultikits.plugins.cleaner.utils.ServerTypeUtil;
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.UltiToolsModule;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;

import java.io.File;

/**
 * UltiCleaner - Advanced automatic entity and item cleanup for Minecraft servers.
 * <p>
 * Features:
 * - Automatic cleanup of dropped items and entities
 * - Smart cleanup based on entity count thresholds
 * - TPS-adaptive threshold adjustment
 * - Batch processing to minimize lag spikes
 * - Custom events for extensibility
 * </p>
 *
 * @author wisdomme
 * @version 2.0.0
 */
@UltiToolsModule(scanBasePackages = {"com.ultikits.plugins.cleaner"})
public class UltiCleaner extends UltiToolsPlugin {

    /** The one configuration file this module owns, relative to its own config folder. */
    private static final String CONFIG_FILE = "config/cleaner.yml";

    @Autowired
    private Messages messages;

    @Override
    public boolean registerSelf() {
        // Log server type
        getLogger().info(ConsoleText.render(messages, "cleaner.log.server.detected",
                Arg.string("server", ServerTypeUtil.getServerSoftware())));

        // Tell the operator about keys this version no longer reads but which are still in
        // their own file -- deleting a key from CleanerConfig does nothing to files on disk.
        warnAboutRemovedConfigKeys();

        // Load configuration caches
        CleanerService cleanerService = getBeanRegistry().getBean(CleanerService.class);
        if (cleanerService != null) {
            cleanerService.init();
        }

        // Initialize TPS scheduler
        TpsAwareScheduler tpsScheduler = getBeanRegistry().getBean(TpsAwareScheduler.class);
        if (tpsScheduler != null) {
            tpsScheduler.init();
        }

        getLogger().info(ConsoleText.render(messages, "cleaner.cleaner.enabled"));
        return true;
    }

    @Override
    protected void onReload() {
        warnAboutRemovedConfigKeys();
        CleanerService cleanerService = getBeanRegistry().getBean(CleanerService.class);
        if (cleanerService != null) {
            cleanerService.restartCountdowns();
        }
        getLogger().info(ConsoleText.render(messages, "cleaner.cleaner.reloaded"));
    }

    /**
     * Clears cleanup state after the framework has retired this module's scheduler and cancelled pending batch tasks.
     */
    @Override
    protected void onUnregister() {
        CleanerService cleanerService = getBeanRegistry().getBean(CleanerService.class);
        if (cleanerService != null) {
            cleanerService.shutdown();
        }
    }

    private void warnAboutRemovedConfigKeys() {
        RemovedConfigKeys.warnAboutLeftovers(operatorConfigFile(), getLogger()::warn, messages);
    }

    /**
     * The operator's own copy of this module's configuration file.
     *
     * @return the file {@code config/cleaner.yml} resolves to for this installation
     */
    File operatorConfigFile() {
        return getConfigFile(CONFIG_FILE);
    }
}
