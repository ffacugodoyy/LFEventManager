package com.lowfire.eventmanager.model;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record EventAction(String rawLine, String type, List<String> args) {

    private static final Pattern TOKEN_PATTERN = Pattern.compile("\"([^\"]*)\"|(\\S+)");

    public static EventAction parse(String line) {
        String trimmed = line == null ? "" : line.trim();
        if (trimmed.isEmpty()) {
            return new EventAction("", "", List.of());
        }

        List<String> tokens = new ArrayList<>();
        Matcher matcher = TOKEN_PATTERN.matcher(trimmed);
        while (matcher.find()) {
            if (matcher.group(1) != null) {
                tokens.add(matcher.group(1));
            } else {
                tokens.add(matcher.group(2));
            }
        }

        if (tokens.isEmpty()) {
            return new EventAction(trimmed, "", List.of());
        }

        String type = tokens.get(0).toLowerCase();
        List<String> args = tokens.size() > 1 ? tokens.subList(1, tokens.size()) : List.of();
        return new EventAction(trimmed, type, List.copyOf(args));
    }

    public String getRaw() {
        return rawLine;
    }

    public long estimateWaitTicks() {
        if (!type.equals("wait") || args.isEmpty()) {
            return 0L;
        }
        return parseDurationTicks(args.get(0));
    }

    public static long parseDurationTicks(String input) {
        if (input == null || input.isBlank()) {
            return 0L;
        }
        String lower = input.trim().toLowerCase();
        try {
            if (lower.endsWith("t")) {
                return Long.parseLong(lower.substring(0, lower.length() - 1));
            } else if (lower.endsWith("s")) {
                return (long) (Double.parseDouble(lower.substring(0, lower.length() - 1)) * 20L);
            } else if (lower.endsWith("m")) {
                return (long) (Double.parseDouble(lower.substring(0, lower.length() - 1)) * 1200L);
            } else {
                return (long) (Double.parseDouble(lower) * 20L);
            }
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
