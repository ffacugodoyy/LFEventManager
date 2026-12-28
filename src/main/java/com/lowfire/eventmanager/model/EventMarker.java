package com.lowfire.eventmanager.model;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class EventMarker {

    public enum Phase {
        BEFORE, DO, AFTER;

        public static Phase fromString(String value) {
            if (value == null) return null;
            return switch (value.toLowerCase()) {
                case "before" -> BEFORE;
                case "do" -> DO;
                case "after" -> AFTER;
                default -> null;
            };
        }

        public String key() {
            return name().toLowerCase();
        }
    }

    private final int id;
    private final Map<Phase, List<EventAction>> phases = new EnumMap<>(Phase.class);

    public EventMarker(int id) {
        this.id = id;
        for (Phase phase : Phase.values()) {
            phases.put(phase, new ArrayList<>());
        }
    }

    public int getId() {
        return id;
    }

    public List<EventAction> getActions(Phase phase) {
        return phases.get(phase);
    }

    public void addAction(Phase phase, String rawAction) {
        if (rawAction == null || rawAction.isBlank()) return;
        phases.get(phase).add(EventAction.parse(rawAction));
    }

    public void setActions(Phase phase, List<String> rawActions) {
        List<EventAction> list = phases.get(phase);
        list.clear();
        if (rawActions != null) {
            for (String raw : rawActions) {
                if (raw != null && !raw.isBlank()) {
                    list.add(EventAction.parse(raw));
                }
            }
        }
    }

    public List<String> getRawActions(Phase phase) {
        List<String> out = new ArrayList<>();
        for (EventAction action : phases.get(phase)) {
            out.add(action.getRaw());
        }
        return out;
    }

    public long estimateDurationTicks() {
        long ticks = 0L;
        for (Phase phase : Phase.values()) {
            for (EventAction action : phases.get(phase)) {
                ticks += action.estimateWaitTicks();
            }
        }
        return ticks;
    }

    public EventMarker copyWithNewId(int newId) {
        EventMarker copy = new EventMarker(newId);
        for (Phase phase : Phase.values()) {
            copy.setActions(phase, this.getRawActions(phase));
        }
        return copy;
    }
}
