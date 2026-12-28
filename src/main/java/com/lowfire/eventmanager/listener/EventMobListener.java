package com.lowfire.eventmanager.listener;

import com.lowfire.eventmanager.LFEventManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

public class EventMobListener implements Listener {

    private final LFEventManager plugin;

    public EventMobListener(LFEventManager plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        PersistentDataContainer pdc = event.getEntity().getPersistentDataContainer();
        String eventName = pdc.get(plugin.getMobSpawnService().EVENT_KEY, PersistentDataType.STRING);
        Integer markerId = pdc.get(plugin.getMobSpawnService().MARKER_KEY, PersistentDataType.INTEGER);
        if (eventName != null && markerId != null) {
            plugin.getEventManager().handleMobDeath(eventName, markerId);
        }
    }
}
