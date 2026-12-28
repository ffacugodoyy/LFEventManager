package com.lowfire.eventmanager.manager;

import com.lowfire.eventmanager.LFEventManager;
import com.lowfire.eventmanager.model.EventMarker;
import com.lowfire.eventmanager.model.GameEvent;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

public class StorageManager {

    private final LFEventManager plugin;
    private final File eventsFile;
    private final File eventsBackupFile;

    public StorageManager(LFEventManager plugin) {
        this.plugin = plugin;
        this.eventsFile = new File(plugin.getDataFolder(), "events.yml");
        this.eventsBackupFile = new File(plugin.getDataFolder(), "events.yml.bak");
    }

    public int getNextMarkerId() {
        int id = plugin.getConfig().getInt("next-marker-id", 1);
        plugin.getConfig().set("next-marker-id", id + 1);
        plugin.saveConfig();
        return id;
    }

    public Map<String, GameEvent> loadEvents() {
        Map<String, GameEvent> loaded = new LinkedHashMap<>();
        if (!eventsFile.exists()) {
            return loaded;
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(eventsFile);
        ConfigurationSection eventsSection = yaml.getConfigurationSection("events");
        if (eventsSection == null) {
            return loaded;
        }

        int maxSeenId = plugin.getConfig().getInt("next-marker-id", 1) - 1;

        for (String eventKey : eventsSection.getKeys(false)) {
            ConfigurationSection sec = eventsSection.getConfigurationSection(eventKey);
            if (sec == null) continue;

            String worldName = sec.getString("world", "world");
            boolean loop = sec.getBoolean("loop", false);
            String description = sec.getString("description", "");

            GameEvent event = new GameEvent(eventKey, worldName, loop, description);

            List> markerList = sec.getMapList("markers");
            for (Map<?, ?> map : markerList) {
                Object idObj = map.get("id");
                if (!(idObj instanceof Number num)) continue;
                int id = num.intValue();
                if (id > maxSeenId) {
                    maxSeenId = id;
                }

                EventMarker marker = new EventMarker(id);
                for (EventMarker.Phase phase : EventMarker.Phase.values()) {
                    Object listObj = map.get(phase.key());
                    if (listObj instanceof List<?> rawList) {
                        for (Object item : rawList) {
                            if (item != null) {
                                marker.addAction(phase, item.toString());
                            }
                        }
                    }
                }
                event.addMarker(marker);
            }

            event.resetRuntimeState();
            loaded.put(eventKey.toLowerCase(), event);
        }

        if (maxSeenId >= plugin.getConfig().getInt("next-marker-id", 1)) {
            plugin.getConfig().set("next-marker-id", maxSeenId + 1);
            plugin.saveConfig();
        }

        return loaded;
    }

    public void saveEvents(Collection<GameEvent> events) {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }

        if (eventsFile.exists()) {
            try {
                Files.copy(eventsFile.toPath(), eventsBackupFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING, "No se pudo crear la copia de seguridad events.yml.bak", e);
            }
        }

        YamlConfiguration yaml = new YamlConfiguration();
        for (GameEvent event : events) {
            String base = "events." + event.getName();
            yaml.set(base + ".world", event.getWorldName());
            yaml.set(base + ".loop", event.isLoop());
            yaml.set(base + ".description", event.getDescription());

            List> serializedMarkers = event.getMarkers().stream().map(marker -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", marker.getId());
                for (EventMarker.Phase phase : EventMarker.Phase.values()) {
                    m.put(phase.key(), marker.getRawActions(phase));
                }
                return m;
            }).toList();

            yaml.set(base + ".markers", serializedMarkers);
        }

        try {
            yaml.save(eventsFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Error al guardar events.yml", e);
        }
    }
}
