package com.lowfire.eventmanager.manager;

import com.lowfire.eventmanager.LFEventManager;
import com.lowfire.eventmanager.model.EventAction;
import com.lowfire.eventmanager.model.EventMarker;
import com.lowfire.eventmanager.model.EventStatus;
import com.lowfire.eventmanager.model.GameEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class EventManager {

    private final LFEventManager plugin;
    private final Map<String, GameEvent> events = new LinkedHashMap<>();
    private final Map<String, BukkitTask> activeTasks = new LinkedHashMap<>();
    private final Map<String, Integer> waitKillTargets = new LinkedHashMap<>();

    public EventManager(LFEventManager plugin) {
        this.plugin = plugin;
    }

    public void loadAll() {
        stopAll();
        events.clear();
        events.putAll(plugin.getStorageManager().loadEvents());
    }

    public void saveAll() {
        plugin.getStorageManager().saveEvents(events.values());
    }

    public Collection<GameEvent> getEvents() {
        return events.values();
    }

    public GameEvent getEvent(String name) {
        if (name == null) return null;
        return events.get(name.toLowerCase());
    }

    public boolean createEvent(String name, String defaultWorld) {
        String key = name.toLowerCase();
        if (events.containsKey(key)) return false;
        events.put(key, new GameEvent(name, defaultWorld, false, ""));
        saveAll();
        return true;
    }

    public boolean deleteEvent(String name) {
        GameEvent event = getEvent(name);
        if (event == null) return false;
        stopEvent(event, false);
        events.remove(name.toLowerCase());
        saveAll();
        return true;
    }

    public boolean cloneEvent(String sourceName, String targetName) {
        GameEvent source = getEvent(sourceName);
        if (source == null || getEvent(targetName) != null) return false;
        GameEvent clone = new GameEvent(targetName, source.getWorldName(), source.isLoop(), source.getDescription());
        for (EventMarker marker : source.getMarkers()) {
            clone.addMarker(marker.copyWithNewId(plugin.getStorageManager().getNextMarkerId()));
        }
        events.put(targetName.toLowerCase(), clone);
        saveAll();
        return true;
    }

    public void startEvent(GameEvent event, int startMarkerId) {
        cancelTask(event.getName());
        event.resetRuntimeState();

        if (event.getMarkers().isEmpty()) {
            return;
        }

        int startIndex = 0;
        if (startMarkerId != -1) {
            int found = event.getMarkerIndexById(startMarkerId);
            if (found != -1) startIndex = found;
        }

        event.setCurrentMarkerIndex(startIndex);
        event.setCurrentPhase(EventMarker.Phase.BEFORE);
        event.setCurrentActionIndex(0);
        event.setStatus(EventStatus.RUNNING);
        step(event);
    }

    public void pauseEvent(GameEvent event) {
        if (event.getStatus() == EventStatus.RUNNING) {
            cancelTask(event.getName());
            event.setStatus(EventStatus.PAUSED);
        }
    }

    public void resumeEvent(GameEvent event) {
        if (event.getStatus() == EventStatus.PAUSED) {
            event.setStatus(EventStatus.RUNNING);
            step(event);
        }
    }

    public void stopEvent(GameEvent event, boolean killMobs) {
        cancelTask(event.getName());
        waitKillTargets.remove(event.getName().toLowerCase());
        event.resetRuntimeState();
        if (killMobs) {
            plugin.getMobSpawnService().killEventMobs(event.getName());
        }
    }

    public void stopAll() {
        for (BukkitTask task : activeTasks.values()) {
            task.cancel();
        }
        activeTasks.clear();
        waitKillTargets.clear();
        for (GameEvent event : events.values()) {
            event.resetRuntimeState();
        }
    }

    public void skipCurrent(GameEvent event) {
        if (event.getStatus() != EventStatus.RUNNING && event.getStatus() != EventStatus.WAITING_ORDER) {
            return;
        }
        cancelTask(event.getName());
        waitKillTargets.remove(event.getName().toLowerCase());
        event.setWaitingMarkerId(-1);
        event.setWaitingNote("");
        event.setStatus(EventStatus.RUNNING);
        advancePointer(event);
        step(event);
    }

    public void runSingleMarker(GameEvent event, EventMarker marker) {
        for (EventMarker.Phase phase : EventMarker.Phase.values()) {
            for (EventAction action : marker.getActions(phase)) {
                plugin.getActionExecutor().execute(event, marker, action);
            }
        }
    }

    public void releaseOrder(GameEvent event) {
        if (event.getStatus() != EventStatus.WAITING_ORDER) return;
        event.setWaitingMarkerId(-1);
        event.setWaitingNote("");
        event.setStatus(EventStatus.RUNNING);
        advancePointer(event);
        step(event);
    }

    public List<GameEvent> getWaitingOrderEvents() {
        return events.values().stream()
                .filter(e -> e.getStatus() == EventStatus.WAITING_ORDER)
                .toList();
    }

    public void scheduleWait(GameEvent event, long ticks) {
        cancelTask(event.getName());
        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            activeTasks.remove(event.getName().toLowerCase());
            if (event.getStatus() == EventStatus.RUNNING) {
                advancePointer(event);
                step(event);
            }
        }, ticks);
        activeTasks.put(event.getName().toLowerCase(), task);
    }

    public void enterWaitingOrder(GameEvent event, int markerId, String note) {
        cancelTask(event.getName());
        event.setStatus(EventStatus.WAITING_ORDER);
        event.setWaitingMarkerId(markerId);
        event.setWaitingNote(note);

        Component msg = Component.text("[LFEventManager] ", NamedTextColor.GOLD)
                .append(Component.text("El evento '" + event.getName() + "' está esperando orden en #" + markerId + ": ", NamedTextColor.YELLOW))
                .append(Component.text(note + " ", NamedTextColor.WHITE))
                .append(Component.text("[CONFIRMAR /order " + event.getName() + " " + markerId + "]", NamedTextColor.GREEN)
                        .clickEvent(ClickEvent.runCommand("/order " + event.getName() + " " + markerId)));

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.hasPermission("lfem.director") || p.hasPermission("lfem.admin")) {
                p.sendMessage(msg);
            }
        }
    }

    public void waitForPlayers(GameEvent event, Location center, double radius, int minPlayers) {
        cancelTask(event.getName());
        double rSq = radius * radius;
        BukkitTask task = new BukkitRunnable() {
            @Override
            public void run() {
                if (event.getStatus() != EventStatus.RUNNING) {
                    cancel();
                    return;
                }
                long inside = center.getWorld().getPlayers().stream()
                        .filter(p -> p.getLocation().distanceSquared(center) <= rSq)
                        .count();
                if (inside >= minPlayers) {
                    cancel();
                    activeTasks.remove(event.getName().toLowerCase());
                    advancePointer(event);
                    step(event);
                }
            }
        }.runTaskTimer(plugin, 10L, 10L);
        activeTasks.put(event.getName().toLowerCase(), task);
    }

    public void waitForKill(GameEvent event, int targetMarkerId) {
        waitKillTargets.put(event.getName().toLowerCase(), targetMarkerId);
    }

    public void handleMobDeath(String eventName, int markerId) {
        String key = eventName.toLowerCase();
        Integer waitingMarker = waitKillTargets.get(key);
        if (waitingMarker == null || waitingMarker != markerId) return;

        GameEvent event = events.get(key);
        if (event == null || event.getStatus() != EventStatus.RUNNING) return;

        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (plugin.getMobSpawnService().countAliveMobsForMarker(eventName, markerId) == 0) {
                waitKillTargets.remove(key);
                advancePointer(event);
                step(event);
            }
        }, 1L);
    }

    private void step(GameEvent event) {
        while (event.getStatus() == EventStatus.RUNNING) {
            if (event.getCurrentMarkerIndex() >= event.getMarkers().size()) {
                if (event.isLoop() && !event.getMarkers().isEmpty()) {
                    event.setCurrentMarkerIndex(0);
                    event.setCurrentPhase(EventMarker.Phase.BEFORE);
                    event.setCurrentActionIndex(0);
                } else {
                    stopEvent(event, false);
                    return;
                }
            }

            EventMarker marker = event.getMarkers().get(event.getCurrentMarkerIndex());
            List<EventAction> actions = marker.getActions(event.getCurrentPhase());

            if (event.getCurrentActionIndex() >= actions.size()) {
                advancePhaseOrMarker(event);
                continue;
            }

            EventAction action = actions.get(event.getCurrentActionIndex());
            boolean proceed = plugin.getActionExecutor().execute(event, marker, action);
            if (!proceed) {
                return;
            }
            event.setCurrentActionIndex(event.getCurrentActionIndex() + 1);
        }
    }

    private void advancePointer(GameEvent event) {
        event.setCurrentActionIndex(event.getCurrentActionIndex() + 1);
    }

    private void advancePhaseOrMarker(GameEvent event) {
        event.setCurrentActionIndex(0);
        switch (event.getCurrentPhase()) {
            case BEFORE -> event.setCurrentPhase(EventMarker.Phase.DO);
            case DO -> event.setCurrentPhase(EventMarker.Phase.AFTER);
            case AFTER -> {
                event.setCurrentPhase(EventMarker.Phase.BEFORE);
                event.setCurrentMarkerIndex(event.getCurrentMarkerIndex() + 1);
            }
        }
    }

    private void cancelTask(String eventName) {
        BukkitTask task = activeTasks.remove(eventName.toLowerCase());
        if (task != null) task.cancel();
    }

    public GameEvent findEventByMarkerId(int markerId) {
        for (GameEvent event : events.values()) {
            if (event.getMarkerById(markerId) != null) {
                return event;
            }
        }
        return null;
    }
}
