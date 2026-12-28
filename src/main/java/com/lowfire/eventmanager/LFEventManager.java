package com.lowfire.eventmanager;

import com.lowfire.eventmanager.command.EmCommand;
import com.lowfire.eventmanager.command.OrderCommand;
import com.lowfire.eventmanager.listener.EventMobListener;
import com.lowfire.eventmanager.manager.ActionExecutor;
import com.lowfire.eventmanager.manager.EventManager;
import com.lowfire.eventmanager.manager.MobSpawnService;
import com.lowfire.eventmanager.manager.StorageManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class LFEventManager extends JavaPlugin {

    private StorageManager storageManager;
    private MobSpawnService mobSpawnService;
    private ActionExecutor actionExecutor;
    private EventManager eventManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.storageManager = new StorageManager(this);
        this.mobSpawnService = new MobSpawnService(this);
        this.actionExecutor = new ActionExecutor(this);
        this.eventManager = new EventManager(this);

        // Asegura que todos los eventos arranquen en STOPPED
        this.eventManager.loadAll();

        EmCommand emCommand = new EmCommand(this);
        PluginCommand em = getCommand("em");
        if (em != null) {
            em.setExecutor(emCommand);
            em.setTabCompleter(emCommand);
        }

        OrderCommand orderCommand = new OrderCommand(this);
        PluginCommand order = getCommand("order");
        if (order != null) {
            order.setExecutor(orderCommand);
            order.setTabCompleter(orderCommand);
        }

        getServer().getPluginManager().registerEvents(new EventMobListener(this), this);

        getLogger().info("LowFireEventManager (LFEventManager) iniciado correctamente en Paper 26.1.2.");
    }

    @Override
    public void onDisable() {
        if (eventManager != null) {
            eventManager.stopAll();
            eventManager.saveAll();
        }
    }

    public StorageManager getStorageManager() {
        return storageManager;
    }

    public MobSpawnService getMobSpawnService() {
        return mobSpawnService;
    }

    public ActionExecutor getActionExecutor() {
        return actionExecutor;
    }

    public EventManager getEventManager() {
        return eventManager;
    }
}
