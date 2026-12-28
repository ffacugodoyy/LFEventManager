package com.lowfire.eventmanager.manager;

import com.lowfire.eventmanager.LFEventManager;
import com.lowfire.eventmanager.model.EventAction;
import com.lowfire.eventmanager.model.EventMarker;
import com.lowfire.eventmanager.model.GameEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class ActionExecutor {

    private final LFEventManager plugin;

    public ActionExecutor(LFEventManager plugin) {
        this.plugin = plugin;
    }

    /**
     * Ejecuta una acción. Devuelve true si la ejecución debe continuar inmediatamente,
     * o false si la acción pausó/bloqueó la timeline (wait, waitorder, waitplayers, waitkill).
     */
    public boolean execute(GameEvent event, EventMarker marker, EventAction action) {
        List<String> args = action.args();
        World world = Bukkit.getWorld(event.getWorldName());

        switch (action.type()) {
            case "run" -> {
                if (args.isEmpty()) return true;
                String cmd = String.join(" ", args)
                        .replace("%event%", event.getName())
                        .replace("%world%", event.getWorldName());
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                return true;
            }
            case "wait" -> {
                long ticks = action.estimateWaitTicks();
                if (ticks > 0) {
                    plugin.getEventManager().scheduleWait(event, ticks);
                    return false;
                }
                return true;
            }
            case "waitorder" -> {
                String note = args.isEmpty() ? "Esperando confirmación del director." : String.join(" ", args);
                plugin.getEventManager().enterWaitingOrder(event, marker.getId(), note);
                return false;
            }
            case "waitplayers" -> {
                if (args.size() < 5 || world == null) return true;
                int minPlayers = parseInt(args.get(0), 1);
                double x = parseDouble(args.get(1), 0);
                double y = parseDouble(args.get(2), 64);
                double z = parseDouble(args.get(3), 0);
                double radius = parseDouble(args.get(4), 5);
                Location center = new Location(world, x, y, z);
                plugin.getEventManager().waitForPlayers(event, center, radius, minPlayers);
                return false;
            }
            case "waitkill" -> {
                if (args.isEmpty()) return true;
                int targetMarkerId = parseInt(args.get(0), marker.getId());
                if (plugin.getMobSpawnService().countAliveMobsForMarker(event.getName(), targetMarkerId) == 0) {
                    return true;
                }
                plugin.getEventManager().waitForKill(event, targetMarkerId);
                return false;
            }
            case "trigger" -> {
                if (!args.isEmpty()) {
                    GameEvent target = plugin.getEventManager().getEvent(args.get(0));
                    if (target != null) {
                        plugin.getEventManager().startEvent(target, -1);
                    }
                }
                return true;
            }
            case "spawn", "spawnradius" -> {
                if (world == null || args.size() < 5) return true;
                EntityType type = parseEntityType(args.get(0));
                if (type == null || !type.isSpawnable() || !type.isAlive()) return true;
                int amount = parseInt(args.get(1), 1);
                double x = parseDouble(args.get(2), 0);
                double y = parseDouble(args.get(3), 64);
                double z = parseDouble(args.get(4), 0);
                double radius = 0;
                String nbt = null;
                int startOpt = 5;
                if (action.type().equals("spawnradius")) {
                    if (args.size() < 6) return true;
                    radius = parseDouble(args.get(5), 0);
                    startOpt = 6;
                }
                for (int i = startOpt; i < args.size(); i++) {
                    String opt = args.get(i);
                    if (opt.toLowerCase().startsWith("radius:")) {
                        radius = parseDouble(opt.substring(7), 0);
                    } else if (opt.toLowerCase().startsWith("nbt:")) {
                        nbt = opt.substring(4);
                    }
                }
                plugin.getMobSpawnService().spawnMobs(event.getName(), marker.getId(), world, type, amount, x, y, z, radius, nbt);
                return true;
            }
            case "sound" -> {
                if (args.size() < 3) return true;
                Sound sound = parseSound(args.get(0));
                if (sound == null) return true;
                float vol = (float) parseDouble(args.get(1), 1.0);
                float pitch = (float) parseDouble(args.get(2), 1.0);
                if (args.size() >= 6 && world != null) {
                    Location loc = new Location(world, parseDouble(args.get(3), 0), parseDouble(args.get(4), 64), parseDouble(args.get(5), 0));
                    world.playSound(loc, sound, vol, pitch);
                } else {
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        p.playSound(p.getLocation(), sound, vol, pitch);
                    }
                }
                return true;
            }
            case "soundstop" -> {
                if (args.isEmpty()) return true;
                String target = args.get(0).toLowerCase();
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (target.equals("all")) {
                        p.stopAllSounds();
                    } else {
                        Sound s = parseSound(target);
                        if (s != null) p.stopSound(s);
                    }
                }
                return true;
            }
            case "particle" -> {
                if (world == null || args.size() < 5) return true;
                Particle particle = parseParticle(args.get(0));
                if (particle == null) return true;
                int count = parseInt(args.get(1), 10);
                double x = parseDouble(args.get(2), 0);
                double y = parseDouble(args.get(3), 64);
                double z = parseDouble(args.get(4), 0);
                double radius = 0;
                for (int i = 5; i < args.size(); i++) {
                    if (args.get(i).toLowerCase().startsWith("radius:")) {
                        radius = parseDouble(args.get(i).substring(7), 0);
                    }
                }
                world.spawnParticle(particle, x, y, z, count, radius, radius, radius, 0.05);
                return true;
            }
            case "weather" -> {
                if (world == null || args.isEmpty()) return true;
                int duration = args.size() >= 2 ? (int) EventAction.parseDurationTicks(args.get(1)) : 6000;
                switch (args.get(0).toLowerCase()) {
                    case "clear" -> {
                        world.setStorm(false);
                        world.setThundering(false);
                        world.setWeatherDuration(duration);
                    }
                    case "rain" -> {
                        world.setStorm(true);
                        world.setThundering(false);
                        world.setWeatherDuration(duration);
                    }
                    case "thunder" -> {
                        world.setStorm(true);
                        world.setThundering(true);
                        world.setWeatherDuration(duration);
                    }
                }
                return true;
            }
            case "time" -> {
                if (world == null || args.size() < 2) return true;
                long val = Long.parseLong(args.get(1));
                if (args.get(0).equalsIgnoreCase("set")) {
                    world.setTime(val);
                } else if (args.get(0).equalsIgnoreCase("add")) {
                    world.setTime(world.getTime() + val);
                }
                return true;
            }
            case "lightning" -> {
                if (world == null || args.size() < 3) return true;
                Location loc = new Location(world, parseDouble(args.get(0), 0), parseDouble(args.get(1), 64), parseDouble(args.get(2), 0));
                boolean damage = false;
                if (args.size() >= 4 && args.get(3).toLowerCase().startsWith("damage:")) {
                    damage = Boolean.parseBoolean(args.get(3).substring(7));
                }
                if (damage) {
                    world.strikeLightning(loc);
                } else {
                    world.strikeLightningEffect(loc);
                }
                return true;
            }
            case "block" -> {
                if (world == null || args.size() < 5) return true;
                String op = args.get(0).toLowerCase();
                Material mat = Material.matchMaterial(args.get(1));
                int x = parseInt(args.get(2), 0);
                int y = parseInt(args.get(3), 64);
                int z = parseInt(args.get(4), 0);
                if (!world.isChunkLoaded(x >> 4, z >> 4) && plugin.getConfig().getBoolean("load-unloaded-chunks", true)) {
                    world.loadChunk(x >> 4, z >> 4);
                }
                if (op.equals("set") && mat != null) {
                    world.getBlockAt(x, y, z).setType(mat);
                } else if (op.equals("break")) {
                    world.getBlockAt(x, y, z).setType(Material.AIR);
                }
                return true;
            }
            case "title" -> {
                if (args.isEmpty()) return true;
                Component main = color(args.get(0));
                Component sub = args.size() >= 2 ? color(args.get(1)) : Component.empty();
                long fadeIn = args.size() >= 3 ? parseInt(args.get(2), 10) * 50L : 500L;
                long stay = args.size() >= 4 ? parseInt(args.get(3), 60) * 50L : 3000L;
                long fadeOut = args.size() >= 5 ? parseInt(args.get(4), 10) * 50L : 500L;
                Title title = Title.title(main, sub, Title.Times.times(
                        Duration.ofMillis(fadeIn), Duration.ofMillis(stay), Duration.ofMillis(fadeOut)));
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.showTitle(title);
                }
                return true;
            }
            case "actionbar" -> {
                if (args.isEmpty()) return true;
                Component msg = color(String.join(" ", args));
                for (Player p : Bukkit.getOnlinePlayers()) {
                    p.sendActionBar(msg);
                }
                return true;
            }
            case "broadcast" -> {
                if (args.isEmpty()) return true;
                Bukkit.broadcast(color(String.join(" ", args)));
                return true;
            }
            case "bossbar" -> {
                if (args.isEmpty()) return true;
                String op = args.get(0).toLowerCase();
                if (op.equals("remove")) {
                    if (event.getActiveBossBar() != null) {
                        event.getActiveBossBar().removeAll();
                        event.setActiveBossBar(null);
                    }
                    return true;
                }
                String text = args.size() >= 2 ? args.get(1).replace('&', '§') : event.getName();
                BarColor barColor = args.size() >= 3 ? parseBarColor(args.get(2)) : BarColor.PURPLE;
                double progress = args.size() >= 4 ? Math.max(0.0, Math.min(1.0, parseDouble(args.get(3), 1.0))) : 1.0;
                BossBar bar = event.getActiveBossBar();
                if (bar == null || op.equals("create")) {
                    if (bar != null) bar.removeAll();
                    bar = Bukkit.createBossBar(text, barColor, BarStyle.SOLID);
                    event.setActiveBossBar(bar);
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        bar.addPlayer(p);
                    }
                }
                bar.setTitle(text);
                bar.setColor(barColor);
                bar.setProgress(progress);
                return true;
            }
            case "tp" -> {
                if (world == null || args.size() < 4) return true;
                String target = args.get(0);
                Location loc = new Location(world, parseDouble(args.get(1), 0), parseDouble(args.get(2), 64), parseDouble(args.get(3), 0));
                if (target.equalsIgnoreCase("all")) {
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        p.teleport(loc);
                    }
                } else if (target.equalsIgnoreCase("random")) {
                    List<? extends Player> players = List.copyOf(Bukkit.getOnlinePlayers());
                    if (!players.isEmpty()) {
                        players.get(ThreadLocalRandom.current().nextInt(players.size())).teleport(loc);
                    }
                } else {
                    Player p = Bukkit.getPlayerExact(target);
                    if (p != null) p.teleport(loc);
                }
                return true;
            }
            default -> {
                return true;
            }
        }
    }

    private Component color(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s);
    }

    private int parseInt(String s, int def) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return def; }
    }

    private double parseDouble(String s, double def) {
        try { return Double.parseDouble(s); } catch (NumberFormatException e) { return def; }
    }

    private EntityType parseEntityType(String s) {
        try { return EntityType.valueOf(s.toUpperCase()); } catch (IllegalArgumentException e) { return null; }
    }

    private Sound parseSound(String s) {
        try { return Sound.valueOf(s.toUpperCase()); } catch (IllegalArgumentException e) { return null; }
    }

    private Particle parseParticle(String s) {
        try { return Particle.valueOf(s.toUpperCase()); } catch (IllegalArgumentException e) { return null; }
    }

    private BarColor parseBarColor(String s) {
        try { return BarColor.valueOf(s.toUpperCase()); } catch (IllegalArgumentException e) { return BarColor.PURPLE; }
    }
}
