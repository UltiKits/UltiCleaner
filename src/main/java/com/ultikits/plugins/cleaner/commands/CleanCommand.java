package com.ultikits.plugins.cleaner.commands;

import com.ultikits.plugins.cleaner.config.CleanerConfig;
import com.ultikits.plugins.cleaner.service.CleanerService;
import com.ultikits.plugins.cleaner.service.TpsAwareScheduler;
import com.ultikits.ultitools.abstracts.command.BaseCommandExecutor;
import com.ultikits.ultitools.annotations.command.*;

import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import org.bukkit.command.CommandSender;

import java.util.Map;

/**
 * Command for manual cleanup operations.
 * Supports item cleanup, entity cleanup, status checking,
 * and server statistics.
 *
 * @author wisdomme
 * @version 2.0.0
 */
@CmdExecutor(
    // No "clear": that is vanilla's inventory-clear command, which the alias took over (UltiKits/UltiCleaner#30)
    alias = {"clean", "cleaner"},
    permission = "ulticleaner.clean",
    description = "cleaner.command.description"
)
public class CleanCommand extends BaseCommandExecutor {
    
    private final CleanerService cleanerService;
    private final CleanerConfig config;
    private final Messages messages;
    
    public CleanCommand(CleanerService cleanerService, CleanerConfig config, Messages messages) {
        this.cleanerService = cleanerService;
        this.config = config;
        this.messages = messages;
    }

    
    @CmdMapping(format = "items")
    public void cleanItems(@CmdSender CommandSender sender) {
        if (cleanerService.isCleaningInProgress()) {
            messages.send(sender, messages.key("cleaner.clean.in.progress"));
            return;
        }
        int count = cleanerService.forceCleanItems(sender);
        messages.send(sender, messages.key("cleaner.clean.started.items"),
                Arg.string("count", String.valueOf(count)));
    }
    
    @CmdMapping(format = "entities")
    public void cleanEntities(@CmdSender CommandSender sender) {
        if (cleanerService.isCleaningInProgress()) {
            messages.send(sender, messages.key("cleaner.clean.in.progress"));
            return;
        }
        int count = cleanerService.forceCleanEntities(sender);
        messages.send(sender, messages.key("cleaner.clean.started.entities"),
                Arg.string("count", String.valueOf(count)));
    }
    
    @CmdMapping(format = "all")
    public void cleanAll(@CmdSender CommandSender sender) {
        if (cleanerService.isCleaningInProgress()) {
            messages.send(sender, messages.key("cleaner.clean.in.progress"));
            return;
        }
        int[] counts = cleanerService.forceCleanAll(sender);
        messages.send(sender, messages.key("cleaner.clean.started.all"),
                Arg.string("items", String.valueOf(counts[0])),
                Arg.string("entities", String.valueOf(counts[1])));
    }
    
    @CmdMapping(format = "check")
    public void check(@CmdSender CommandSender sender) {
        Map<String, Integer> counts = cleanerService.getEntityCounts();
        
        messages.send(sender, messages.key("cleaner.stats.title"));
        messages.send(sender, messages.key("cleaner.stats.items"),
                Arg.string("count", String.valueOf(counts.get("items"))));
        messages.send(sender, messages.key("cleaner.stats.mobs"),
                Arg.string("count", String.valueOf(counts.get("mobs"))));
        messages.send(sender, messages.key("cleaner.stats.total"),
                Arg.string("count", String.valueOf(counts.get("total"))));
        
        messages.send(sender, messages.key("cleaner.stats.chunks.loaded"),
                Arg.string("count", String.valueOf(cleanerService.getTotalLoadedChunks())));
        
        TpsAwareScheduler tpsScheduler = cleanerService.getTpsScheduler();
        if (tpsScheduler != null) {
            messages.send(sender, messages.key("cleaner.stats.tps"),
                Arg.text("tps", tpsScheduler.getTpsStatusText()));
        }
    }
    
    @CmdMapping(format = "status")
    public void status(@CmdSender CommandSender sender) {
        messages.send(sender, messages.key("cleaner.status.title"));
        // A countdown stands still while its cleanup is off
        if (config.isItemCleanEnabled()) {
            messages.send(sender, messages.key("cleaner.status.next.item.clean"),
                    Arg.string("time", String.valueOf(cleanerService.getItemCountdown())));
        } else {
            messages.send(sender, messages.key("cleaner.status.item.clean.off"));
        }
        if (config.isEntityCleanEnabled()) {
            messages.send(sender, messages.key("cleaner.status.next.entity.clean"),
                    Arg.string("time", String.valueOf(cleanerService.getEntityCountdown())));
        } else {
            messages.send(sender, messages.key("cleaner.status.entity.clean.off"));
        }
        
        if (cleanerService.isCleaningInProgress()) {
            messages.send(sender, messages.key("cleaner.status.cleaning"));
        } else {
            messages.send(sender, messages.key("cleaner.status.idle"));
        }
        
        TpsAwareScheduler tpsScheduler = cleanerService.getTpsScheduler();
        if (tpsScheduler != null) {
            messages.send(sender, messages.key("cleaner.status.tps"),
                Arg.text("tps", tpsScheduler.getTpsStatusText()));
            if (tpsScheduler.isCriticalTps()) {
                messages.send(sender, messages.key("cleaner.status.tps.critical"),
                Arg.string("percent", String.valueOf(config.getCriticalTpsReduction())));
            } else if (tpsScheduler.isLowTps()) {
                messages.send(sender, messages.key("cleaner.status.tps.low"),
                Arg.string("percent", String.valueOf(config.getLowTpsReduction())));
            }
        }
    }
    
    @CmdMapping(format = "")
    public void help(@CmdSender CommandSender sender) {
        messages.send(sender, messages.key("cleaner.cmd.help.title"));
        messages.send(sender, messages.key("cleaner.cmd.help.items"));
        messages.send(sender, messages.key("cleaner.cmd.help.entities"));
        messages.send(sender, messages.key("cleaner.cmd.help.all"));
        messages.send(sender, messages.key("cleaner.cmd.help.check"));
        messages.send(sender, messages.key("cleaner.cmd.help.status"));
    }
    
    @Override
    protected void handleHelp(CommandSender sender) {
        help(sender);
    }
}
