package com.lowfire.eventmanager.command;

import com.lowfire.eventmanager.LFEventManager;
import com.lowfire.eventmanager.model.EventMarker;
import com.lowfire.eventmanager.model.EventStatus;
import com.lowfire.eventmanager.model.GameEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.EntityType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class EmCommand implements CommandExecutor, TabCompleter {

    private final LFEventManager plugin;

    private static final List<String> SUBCOMMANDS = List.of(
            "createevent", "deleteevent", "modifyevent", "infoevent", "list", "status",
            "clone", "reload", "start", "pause", "resume", "stop", "skip", "runmarker",
            "createmarker", "modifymarker", "deletemarker", "infomarker", "swap", "timeline"
    );

    private static final List<String> ACTIONS = List.of(
            "run", "wait", "waitorder", "waitplayers", "waitkill", "trigger",
            "spawn", "spawnradius", "sound", "soundstop", "particle", "weather",
            "time", "lightning", "block", "title", "actionbar", "broadcast", "bossbar", "tp"
    );

    public EmCommand(LFEventManager plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Component.text("Uso correcto: /em <subcomando> [argumentos...]. Usa /em list para ver eventos.", NamedTextColor.YELLOW));
            return true;
        }

        // Soporte para /em <nombre> status
        if (args.length == 2 && args[1].equalsIgnoreCase("status")) {
            GameEvent ev = plugin.getEventManager().getEvent(args[0]);
            if (ev != null) {
                sendEventStatus(sender, ev);
                return true;
            }
        }

        String sub = args[0].toLowerCase();
        switch (sub) {
            case "list", "status" -> {
                if (!checkDirector(sender)) return true;
                sender.sendMessage(Component.text("=== Eventos registrados ===", NamedTextColor.GOLD));
                if (plugin.getEventManager().getEvents().isEmpty()) {
                    sender.sendMessage(Component.text("No hay eventos creados. Usa /em createevent <nombre>", NamedTextColor.GRAY));
                    return true;
                }
                for (GameEvent ev : plugin.getEventManager().getEvents()) {
                    sender.sendMessage(Component.text(" - " + ev.getName() + " ", NamedTextColor.YELLOW)
                            .append(Component.text("[" + ev.getStatus() + "]", NamedTextColor.AQUA))
                            .append(Component.text(" (" + ev.getMarkers().size() + " markers)", NamedTextColor.GRAY)));
                }
            }
            case "createevent" -> {
                if (!checkAdmin(sender)) return true;
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Uso correcto: /em createevent <nombre>", NamedTextColor.RED));
                    return true;
                }
                String worldName = Bukkit.getWorlds().get(0).getName();
                if (plugin.getEventManager().createEvent(args[1], worldName)) {
                    sender.sendMessage(Component.text("Evento '" + args[1] + "' creado correctamente.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Ya existe un evento llamado '" + args[1] + "'.", NamedTextColor.RED));
                }
            }
            case "deleteevent" -> {
                if (!checkAdmin(sender)) return true;
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Uso correcto: /em deleteevent <nombre> [--confirm]", NamedTextColor.RED));
                    return true;
                }
                if (args.length < 3 || !args[2].equalsIgnoreCase("--confirm")) {
                    sender.sendMessage(Component.text("Confirma la eliminación ejecutando: /em deleteevent " + args[1] + " --confirm", NamedTextColor.YELLOW));
                    return true;
                }
                if (plugin.getEventManager().deleteEvent(args[1])) {
                    sender.sendMessage(Component.text("Evento '" + args[1] + "' eliminado.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("No existe el evento '" + args[1] + "'.", NamedTextColor.RED));
                }
            }
            case "modifyevent" -> {
                if (!checkAdmin(sender)) return true;
                if (args.length < 4) {
                    sender.sendMessage(Component.text("Uso correcto: /em modifyevent <nombre> <world|loop|description> <valor>", NamedTextColor.RED));
                    return true;
                }
                GameEvent ev = plugin.getEventManager().getEvent(args[1]);
                if (ev == null) {
                    sender.sendMessage(Component.text("Evento no encontrado: " + args[1], NamedTextColor.RED));
                    return true;
                }
                String opt = args[2].toLowerCase();
                String val = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
                switch (opt) {
                    case "world" -> ev.setWorldName(val);
                    case "loop" -> ev.setLoop(Boolean.parseBoolean(val));
                    case "description" -> ev.setDescription(val);
                    default -> {
                        sender.sendMessage(Component.text("Uso correcto: /em modifyevent <nombre> <world|loop|description> <valor>", NamedTextColor.RED));
                        return true;
                    }
                }
                plugin.getEventManager().saveAll();
                sender.sendMessage(Component.text("Propiedad '" + opt + "' actualizada en '" + ev.getName() + "'.", NamedTextColor.GREEN));
            }
            case "infoevent" -> {
                if (!checkDirector(sender)) return true;
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Uso correcto: /em infoevent <nombre>", NamedTextColor.RED));
                    return true;
                }
                GameEvent ev = plugin.getEventManager().getEvent(args[1]);
                if (ev == null) {
                    sender.sendMessage(Component.text("Evento no encontrado: " + args[1], NamedTextColor.RED));
                    return true;
                }
                long secs = ev.estimateDurationTicks() / 20L;
                sender.sendMessage(Component.text("=== Info: " + ev.getName() + " ===", NamedTextColor.GOLD));
                sender.sendMessage(Component.text("Estado: " + ev.getStatus() + " | Mundo: " + ev.getWorldName() + " | Loop: " + ev.isLoop(), NamedTextColor.YELLOW));
                sender.sendMessage(Component.text("Markers: " + ev.getMarkers().size() + " | Duración estimada: " + secs + "s", NamedTextColor.AQUA));
                if (!ev.getDescription().isEmpty()) {
                    sender.sendMessage(Component.text("Descripción: " + ev.getDescription(), NamedTextColor.GRAY));
                }
            }
            case "clone" -> {
                if (!checkAdmin(sender)) return true;
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Uso correcto: /em clone <origen> <destino>", NamedTextColor.RED));
                    return true;
                }
                if (plugin.getEventManager().cloneEvent(args[1], args[2])) {
                    sender.sendMessage(Component.text("Evento '" + args[1] + "' clonado a '" + args[2] + "'.", NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Verifica que '" + args[1] + "' exista y '" + args[2] + "' no exista.", NamedTextColor.RED));
                }
            }
            case "reload" -> {
                if (!checkAdmin(sender)) return true;
                plugin.reloadConfig();
                plugin.getEventManager().loadAll();
                sender.sendMessage(Component.text("Configuración y eventos recargados correctamente.", NamedTextColor.GREEN));
            }
            case "start" -> {
                if (!checkDirector(sender)) return true;
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Uso correcto: /em start <evento> [marker_id]", NamedTextColor.RED));
                    return true;
                }
                GameEvent ev = plugin.getEventManager().getEvent(args[1]);
                if (ev == null) {
                    sender.sendMessage(Component.text("Evento no encontrado: " + args[1], NamedTextColor.RED));
                    return true;
                }
                int startId = args.length >= 3 ? parseInt(args[2], -1) : -1;
                plugin.getEventManager().startEvent(ev, startId);
                sender.sendMessage(Component.text("Evento '" + ev.getName() + "' iniciado.", NamedTextColor.GREEN));
            }
            case "pause" -> {
                if (!checkDirector(sender)) return true;
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Uso correcto: /em pause <evento>", NamedTextColor.RED));
                    return true;
                }
                GameEvent ev = plugin.getEventManager().getEvent(args[1]);
                if (ev == null) {
                    sender.sendMessage(Component.text("Evento no encontrado: " + args[1], NamedTextColor.RED));
                    return true;
                }
                plugin.getEventManager().pauseEvent(ev);
                sender.sendMessage(Component.text("Evento '" + ev.getName() + "' pausado.", NamedTextColor.YELLOW));
            }
            case "resume" -> {
                if (!checkDirector(sender)) return true;
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Uso correcto: /em resume <evento>", NamedTextColor.RED));
                    return true;
                }
                GameEvent ev = plugin.getEventManager().getEvent(args[1]);
                if (ev == null) {
                    sender.sendMessage(Component.text("Evento no encontrado: " + args[1], NamedTextColor.RED));
                    return true;
                }
                plugin.getEventManager().resumeEvent(ev);
                sender.sendMessage(Component.text("Evento '" + ev.getName() + "' reanudado.", NamedTextColor.GREEN));
            }
            case "stop" -> {
                if (!checkDirector(sender)) return true;
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Uso correcto: /em stop <evento> [--kill-mobs]", NamedTextColor.RED));
                    return true;
                }
                GameEvent ev = plugin.getEventManager().getEvent(args[1]);
                if (ev == null) {
                    sender.sendMessage(Component.text("Evento no encontrado: " + args[1], NamedTextColor.RED));
                    return true;
                }
                boolean killMobs = args.length >= 3 && args[2].equalsIgnoreCase("--kill-mobs");
                plugin.getEventManager().stopEvent(ev, killMobs);
                sender.sendMessage(Component.text("Evento '" + ev.getName() + "' detenido" + (killMobs ? " y mobs eliminados." : "."), NamedTextColor.GREEN));
            }
            case "skip" -> {
                if (!checkDirector(sender)) return true;
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Uso correcto: /em skip <evento>", NamedTextColor.RED));
                    return true;
                }
                GameEvent ev = plugin.getEventManager().getEvent(args[1]);
                if (ev == null) {
                    sender.sendMessage(Component.text("Evento no encontrado: " + args[1], NamedTextColor.RED));
                    return true;
                }
                plugin.getEventManager().skipCurrent(ev);
                sender.sendMessage(Component.text("Salto aplicado en '" + ev.getName() + "'.", NamedTextColor.GREEN));
            }
            case "runmarker" -> {
                if (!checkDirector(sender)) return true;
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Uso correcto: /em runmarker <evento> <id>", NamedTextColor.RED));
                    return true;
                }
                GameEvent ev = plugin.getEventManager().getEvent(args[1]);
                int id = parseInt(args[2], -1);
                if (ev == null || id == -1 || ev.getMarkerById(id) == null) {
                    sender.sendMessage(Component.text("Evento o marker ID inválido. Uso correcto: /em runmarker <evento> <id>", NamedTextColor.RED));
                    return true;
                }
                plugin.getEventManager().runSingleMarker(ev, ev.getMarkerById(id));
                sender.sendMessage(Component.text("Marker #" + id + " ejecutado en modo prueba.", NamedTextColor.GREEN));
            }
            case "createmarker" -> {
                if (!checkAdmin(sender)) return true;
                if (args.length < 4) {
                    sender.sendMessage(Component.text("Uso correcto: /em createmarker <evento> <before|do|after> <accion> [parametros...]", NamedTextColor.RED));
                    return true;
                }
                GameEvent ev = plugin.getEventManager().getEvent(args[1]);
                EventMarker.Phase phase = EventMarker.Phase.fromString(args[2]);
                if (ev == null || phase == null) {
                    sender.sendMessage(Component.text("Uso correcto: /em createmarker <evento> <before|do|after> <accion> [parametros...]", NamedTextColor.RED));
                    return true;
                }
                int id = plugin.getStorageManager().getNextMarkerId();
                EventMarker marker = new EventMarker(id);
                marker.addAction(phase, String.join(" ", Arrays.copyOfRange(args, 3, args.length)));
                ev.addMarker(marker);
                plugin.getEventManager().saveAll();
                sender.sendMessage(Component.text("Marker creado con ID #" + id + " en " + ev.getName() + " [" + phase.key() + "].", NamedTextColor.GREEN));
            }
            case "modifymarker" -> {
                if (!checkAdmin(sender)) return true;
                if (args.length < 4) {
                    sender.sendMessage(Component.text("Uso correcto: /em modifymarker <id> <before|do|after> <accion> [parametros...]", NamedTextColor.RED));
                    return true;
                }
                int id = parseInt(args[1], -1);
                EventMarker.Phase phase = EventMarker.Phase.fromString(args[2]);
                GameEvent ev = plugin.getEventManager().findEventByMarkerId(id);
                if (id == -1 || phase == null || ev == null) {
                    sender.sendMessage(Component.text("Uso correcto: /em modifymarker <id> <before|do|after> <accion> [parametros...]", NamedTextColor.RED));
                    return true;
                }
                ev.getMarkerById(id).addAction(phase, String.join(" ", Arrays.copyOfRange(args, 3, args.length)));
                plugin.getEventManager().saveAll();
                sender.sendMessage(Component.text("Acción agregada al marker #" + id + " [" + phase.key() + "].", NamedTextColor.GREEN));
            }
            case "deletemarker" -> {
                if (!checkAdmin(sender)) return true;
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Uso correcto: /em deletemarker <id>", NamedTextColor.RED));
                    return true;
                }
                int id = parseInt(args[1], -1);
                GameEvent ev = plugin.getEventManager().findEventByMarkerId(id);
                if (ev == null || !ev.removeMarkerById(id)) {
                    sender.sendMessage(Component.text("No se encontró el marker #" + id + ".", NamedTextColor.RED));
                    return true;
                }
                plugin.getEventManager().saveAll();
                sender.sendMessage(Component.text("Marker #" + id + " eliminado y timeline reordenada.", NamedTextColor.GREEN));
            }
            case "infomarker" -> {
                if (!checkDirector(sender)) return true;
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Uso correcto: /em infomarker <id>", NamedTextColor.RED));
                    return true;
                }
                int id = parseInt(args[1], -1);
                GameEvent ev = plugin.getEventManager().findEventByMarkerId(id);
                if (ev == null) {
                    sender.sendMessage(Component.text("No se encontró el marker #" + id + ".", NamedTextColor.RED));
                    return true;
                }
                EventMarker m = ev.getMarkerById(id);
                sender.sendMessage(Component.text("=== Marker #" + id + " (" + ev.getName() + ") ===", NamedTextColor.GOLD));
                for (EventMarker.Phase p : EventMarker.Phase.values()) {
                    sender.sendMessage(Component.text(" [" + p.key() + "]: " + m.getRawActions(p), NamedTextColor.YELLOW));
                }
            }
            case "swap" -> {
                if (!checkAdmin(sender)) return true;
                if (args.length < 4) {
                    sender.sendMessage(Component.text("Uso correcto: /em swap <evento> <id1> <id2>", NamedTextColor.RED));
                    return true;
                }
                GameEvent ev = plugin.getEventManager().getEvent(args[1]);
                int id1 = parseInt(args[2], -1);
                int id2 = parseInt(args[3], -1);
                if (ev == null || !ev.swapMarkers(id1, id2)) {
                    sender.sendMessage(Component.text("No se pudo intercambiar. Uso correcto: /em swap <evento> <id1> <id2>", NamedTextColor.RED));
                    return true;
                }
                plugin.getEventManager().saveAll();
                sender.sendMessage(Component.text("Markers #" + id1 + " y #" + id2 + " intercambiados.", NamedTextColor.GREEN));
            }
            case "timeline" -> {
                if (!checkDirector(sender)) return true;
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Uso correcto: /em timeline <evento> [pagina]", NamedTextColor.RED));
                    return true;
                }
                GameEvent ev = plugin.getEventManager().getEvent(args[1]);
                if (ev == null) {
                    sender.sendMessage(Component.text("Evento no encontrado: " + args[1], NamedTextColor.RED));
                    return true;
                }
                int page = args.length >= 3 ? Math.max(1, parseInt(args[2], 1)) : 1;
                int perPage = plugin.getConfig().getInt("timeline-page-size", 8);
                int start = (page - 1) * perPage;
                int end = Math.min(ev.getMarkers().size(), start + perPage);
                sender.sendMessage(Component.text("=== Timeline: " + ev.getName() + " (Pág " + page + ") ===", NamedTextColor.GOLD));
                for (int i = start; i < end; i++) {
                    EventMarker m = ev.getMarkers().get(i);
                    sender.sendMessage(Component.text((i + 1) + ". ", NamedTextColor.GRAY)
                            .append(Component.text("[#" + m.getId() + "]", NamedTextColor.AQUA)
                                    .clickEvent(ClickEvent.runCommand("/em infomarker " + m.getId())))
                            .append(Component.text(" [RUN]", NamedTextColor.GREEN)
                                    .clickEvent(ClickEvent.runCommand("/em runmarker " + ev.getName() + " " + m.getId()))));
                }
            }
            default -> sender.sendMessage(Component.text("Subcomando desconocido. Uso correcto: /em <" + String.join("|", SUBCOMMANDS) + ">", NamedTextColor.RED));
        }
        return true;
    }

    private void sendEventStatus(CommandSender sender, GameEvent ev) {
        Component line = Component.text("Evento '" + ev.getName() + "' -> Estado: " + ev.getStatus(), NamedTextColor.GOLD);
        if (!ev.getMarkers().isEmpty() && ev.getCurrentMarkerIndex() < ev.getMarkers().size()) {
            int mid = ev.getMarkers().get(ev.getCurrentMarkerIndex()).getId();
            line = line.append(Component.text(" | Marker #" + mid + " [" + ev.getCurrentPhase().key() + "]", NamedTextColor.YELLOW));
        }
        sender.sendMessage(line);
        if (ev.getStatus() == EventStatus.WAITING_ORDER) {
            sender.sendMessage(Component.text("Nota: " + ev.getWaitingNote() + " ", NamedTextColor.WHITE)
                    .append(Component.text("[LIBERAR /ORDER]", NamedTextColor.GREEN)
                            .clickEvent(ClickEvent.runCommand("/order " + ev.getName() + " " + ev.getWaitingMarkerId()))));
        }
    }

    private boolean checkAdmin(CommandSender sender) {
        if (!sender.hasPermission("lfem.admin")) {
            sender.sendMessage(Component.text("No tienes permiso (lfem.admin) para ejecutar este comando.", NamedTextColor.RED));
            return false;
        }
        return true;
    }

    private boolean checkDirector(CommandSender sender) {
        if (!sender.hasPermission("lfem.director") && !sender.hasPermission("lfem.admin")) {
            sender.sendMessage(Component.text("No tienes permiso (lfem.director) para ejecutar este comando.", NamedTextColor.RED));
            return false;
        }
        return true;
    }

    private int parseInt(String s, int def) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return def; }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            return SUBCOMMANDS.stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
        }
        String sub = args[0].toLowerCase();
        if (args.length == 2 && List.of("deleteevent", "modifyevent", "infoevent", "clone", "start", "pause", "resume", "stop", "skip", "runmarker", "createmarker", "swap", "timeline").contains(sub)) {
            return plugin.getEventManager().getEvents().stream().map(GameEvent::getName)
                    .filter(n -> n.toLowerCase().startsWith(args[1].toLowerCase())).toList();
        }
        if (args.length == 3 && (sub.equals("createmarker") || sub.equals("modifymarker"))) {
            return List.of("before", "do", "after");
        }
        if (args.length == 4 && (sub.equals("createmarker") || sub.equals("modifymarker"))) {
            return ACTIONS.stream().filter(a -> a.startsWith(args[3].toLowerCase())).toList();
        }
        if (args.length == 5 && (sub.equals("createmarker") || sub.equals("modifymarker"))) {
            String action = args[3].toLowerCase();
            if (action.equals("spawn") || action.equals("spawnradius")) {
                List<String> mobs = new ArrayList<>();
                for (EntityType type : EntityType.values()) {
                    if (type.isAlive() && type.isSpawnable()) {
                        String name = type.name().toLowerCase();
                        if (name.startsWith(args[4].toLowerCase())) mobs.add(name);
                    }
                }
                return mobs;
            }
            if (action.equals("sound")) {
                return Arrays.stream(Sound.values()).map(s -> s.name().toLowerCase())
                        .filter(s -> s.startsWith(args[4].toLowerCase())).limit(40).toList();
            }
            if (action.equals("particle")) {
                return Arrays.stream(Particle.values()).map(p -> p.name().toLowerCase())
                        .filter(p -> p.startsWith(args[4].toLowerCase())).limit(40).toList();
            }
            if (action.equals("weather")) {
                return List.of("clear", "rain", "thunder");
            }
        }
        if (args.length == 6 && (sub.equals("createmarker") || sub.equals("modifymarker")) && args[3].equalsIgnoreCase("block")) {
            return Arrays.stream(Material.values()).filter(Material::isBlock).map(m -> m.name().toLowerCase())
                    .filter(m -> m.startsWith(args[5].toLowerCase())).limit(40).toList();
        }
        return List.of();
    }
}
