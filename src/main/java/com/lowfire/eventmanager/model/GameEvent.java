package com.lowfire.eventmanager.model;

import org.bukkit.boss.BossBar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class GameEvent {

    private final String name;
    private String worldName;
    private boolean loop;
    private String description;
    private final List<EventMarker> markers = new ArrayList<>();

    // Estado en vivo (no persistido en YAML)
    private EventStatus status = EventStatus.STOPPED;
    private int currentMarkerIndex = 0;
    private EventMarker.Phase currentPhase = EventMarker.Phase.BEFORE;
    private int currentActionIndex = 0;
    private String waitingNote = "";
    private int waitingMarkerId = -1;
    private BossBar activeBossBar;

    public GameEvent(String name, String worldName, boolean loop, String description) {
        this.name = name;
        this.worldName = worldName;
        this.loop = loop;
        this.description = description == null ? "" : description;
    }

    public String getName() {
        return name;
    }

    public String getWorldName() {
        return worldName;
    }

    public void setWorldName(String worldName) {
        this.worldName = worldName;
    }

    public boolean isLoop() {
        return loop;
    }

    public void setLoop(boolean loop) {
        this.loop = loop;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description;
    }

    public List<EventMarker> getMarkers() {
        return markers;
    }

    public void addMarker(EventMarker marker) {
        markers.add(marker);
    }

    public EventMarker getMarkerById(int id) {
        for (EventMarker marker : markers) {
            if (marker.getId() == id) {
                return marker;
            }
        }
        return null;
    }

    public int getMarkerIndexById(int id) {
        for (int i = 0; i < markers.size(); i++) {
            if (markers.get(i).getId() == id) {
                return i;
            }
        }
        return -1;
    }

    public boolean removeMarkerById(int id) {
        return markers.removeIf(m -> m.getId() == id);
    }

    public boolean swapMarkers(int id1, int id2) {
        int i1 = getMarkerIndexById(id1);
        int i2 = getMarkerIndexById(id2);
        if (i1 == -1 || i2 == -1) return false;
        Collections.swap(markers, i1, i2);
        return true;
    }

    public long estimateDurationTicks() {
        long total = 0L;
        for (EventMarker marker : markers) {
            total += marker.estimateDurationTicks();
        }
        return total;
    }

    public EventStatus getStatus() {
        return status;
    }

    public void setStatus(EventStatus status) {
        this.status = status;
    }

    public int getCurrentMarkerIndex() {
        return currentMarkerIndex;
    }

    public void setCurrentMarkerIndex(int currentMarkerIndex) {
        this.currentMarkerIndex = currentMarkerIndex;
    }

    public EventMarker.Phase getCurrentPhase() {
        return currentPhase;
    }

    public void setCurrentPhase(EventMarker.Phase currentPhase) {
        this.currentPhase = currentPhase;
    }

    public int getCurrentActionIndex() {
        return currentActionIndex;
    }

    public void setCurrentActionIndex(int currentActionIndex) {
        this.currentActionIndex = currentActionIndex;
    }

    public String getWaitingNote() {
        return waitingNote;
    }

    public void setWaitingNote(String waitingNote) {
        this.waitingNote = waitingNote == null ? "" : waitingNote;
    }

    public int getWaitingMarkerId() {
        return waitingMarkerId;
    }

    public void setWaitingMarkerId(int waitingMarkerId) {
        this.waitingMarkerId = waitingMarkerId;
    }

    public BossBar getActiveBossBar() {
        return activeBossBar;
    }

    public void setActiveBossBar(BossBar activeBossBar) {
        this.activeBossBar = activeBossBar;
    }

    public void resetRuntimeState() {
        this.status = EventStatus.STOPPED;
        this.currentMarkerIndex = 0;
        this.currentPhase = EventMarker.Phase.BEFORE;
        this.currentActionIndex = 0;
        this.waitingNote = "";
        this.waitingMarkerId = -1;
        if (this.activeBossBar != null) {
            this.activeBossBar.removeAll();
            this.activeBossBar = null;
        }
    }
}
