package com.ultikits.plugins.cleaner.service;

import com.ultikits.plugins.cleaner.events.PreItemCleanEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public class ProtectedWorldListener implements Listener {
    @EventHandler
    public void onPreItemClean(PreItemCleanEvent event) {
        event.getItemUuids().removeIf(uuid -> {
            Entity entity = Bukkit.getEntity(uuid);
            return entity != null && "protected_world".equals(entity.getWorld().getName());
        });
    }
}
