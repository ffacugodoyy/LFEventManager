package com.lowfire.eventmanager.manager;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.lowfire.eventmanager.LFEventManager;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class MobSpawnService {

    private final LFEventManager plugin;
    public final NamespacedKey EVENT_KEY;
    public final NamespacedKey MARKER_KEY;

    public MobSpawnService(LFEventManager plugin) {
        this.plugin = plugin;
        this.EVENT_KEY = new NamespacedKey(plugin, "event_name");
        this.MARKER_KEY = new NamespacedKey(plugin, "marker_id");
    }

    public void spawnMobs(String eventName, int markerId, World world, EntityType type,
                          int requestedAmount, double x, double y, double z,
                          double radius, String nbtJson) {
        int maxPerMarker = plugin.getConfig().getInt("max-spawn-per-marker", 50);
        int amount = Math.min(Math.max(1, requestedAmount), maxPerMarker);
        int batchSize = plugin.getConfig().getInt("spawn-batch-size", 10);
        boolean safeSpawn = plugin.getConfig().getBoolean("safe-spawn", true);

        if (amount <= 10) {
            for (int i = 0; i < amount; i++) {
                spawnSingle(eventName, markerId, world, type, x, y, z, radius, nbtJson, safeSpawn);
            }
            return;
        }

        new BukkitRunnable() {
            int remaining = amount;

            @Override
            public void run() {
                int toSpawn = Math.min(batchSize, remaining);
                for (int i = 0; i < toSpawn; i++) {
                    spawnSingle(eventName, markerId, world, type, x, y, z, radius, nbtJson, safeSpawn);
                }
                remaining -= toSpawn;
                if (remaining <= 0) {
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }

    private void spawnSingle(String eventName, int markerId, World world, EntityType type,
                             double baseX, double baseY, double baseZ,
                             double radius, String nbtJson, boolean safeSpawn) {
        double spawnX = baseX;
        double spawnY = baseY;
        double spawnZ = baseZ;

        if (radius > 0) {
            ThreadLocalRandom rnd = ThreadLocalRandom.current();
            double angle = rnd.nextDouble(0, Math.PI * 2);
            double dist = Math.sqrt(rnd.nextDouble()) * radius;
            spawnX += Math.cos(angle) * dist;
            spawnZ += Math.sin(angle) * dist;
        }

        Location loc = new Location(world, spawnX, spawnY, spawnZ);
        if (!world.isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) {
            if (plugin.getConfig().getBoolean("load-unloaded-chunks", true)) {
                world.loadChunk(loc.getBlockX() >> 4, loc.getBlockZ() >> 4);
            } else {
                plugin.getLogger().warning("Chunk descargado en " + loc.getBlockX() + ", " + loc.getBlockZ() + " para evento " + eventName);
                return;
            }
        }

        if (safeSpawn) {
            loc = findSafeLocation(loc);
        }

        Entity entity = world.spawnEntity(loc, type);
        tagEntity(entity, eventName, markerId);

        if (nbtJson != null && !nbtJson.isBlank()) {
            applyNbtOrAttributes(entity, loc, eventName, markerId, nbtJson);
        }
    }

    private Location findSafeLocation(Location base) {
        World world = base.getWorld();
        int x = base.getBlockX();
        int z = base.getBlockZ();
        int y = Math.max(world.getMinHeight() + 1, Math.min(world.getMaxHeight() - 2, base.getBlockY()));

        for (int dy = 0; dy <= 5; dy++) {
            Block feet = world.getBlockAt(x, y + dy, z);
            Block head = world.getBlockAt(x, y + dy + 1, z);
            Block ground = world.getBlockAt(x, y + dy - 1, z);
            if (!feet.getType().isSolid() && !head.getType().isSolid() && ground.getType().isSolid()) {
                return new Location(world, base.getX(), y + dy, base.getZ(), base.getYaw(), base.getPitch());
            }
        }
        return base;
    }

    public void tagEntity(Entity entity, String eventName, int markerId) {
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        pdc.set(EVENT_KEY, PersistentDataType.STRING, eventName.toLowerCase());
        pdc.set(MARKER_KEY, PersistentDataType.INTEGER, markerId);
    }

    private void applyNbtOrAttributes(Entity entity, Location loc, String eventName, int markerId, String nbtJson) {
        boolean needsSummonFallback = false;
        try {
            JsonElement parsed = JsonParser.parseString(nbtJson);
            if (!parsed.isJsonObject()) return;
            JsonObject obj = parsed.getAsJsonObject();

            if (obj.has("CustomName")) {
                String name = obj.get("CustomName").getAsString();
                entity.customName(LegacyComponentSerializer.legacyAmpersand().deserialize(name));
                entity.setCustomNameVisible(true);
            }
            if (obj.has("Glowing")) {
                entity.setGlowing(obj.get("Glowing").getAsBoolean());
            }
            if (obj.has("Silent")) {
                entity.setSilent(obj.get("Silent").getAsBoolean());
            }
            if (obj.has("Invulnerable")) {
                entity.setInvulnerable(obj.get("Invulnerable").getAsBoolean());
            }
            if (entity instanceof LivingEntity living) {
                if (obj.has("PersistenceRequired")) {
                    living.setRemoveWhenFarAway(!obj.get("PersistenceRequired").getAsBoolean());
                }
                if (obj.has("Health")) {
                    double hp = obj.get("Health").getAsDouble();
                    AttributeInstance maxHp = living.getAttribute(Attribute.MAX_HEALTH);
                    if (maxHp != null && hp > maxHp.getBaseValue()) {
                        maxHp.setBaseValue(hp);
                    }
                    living.setHealth(Math.max(1.0, hp));
                }
                EntityEquipment eq = living.getEquipment();
                if (eq != null) {
                    applyEquip(obj, "MainHand", eq::setItemInMainHand);
                    applyEquip(obj, "Helmet", eq::setHelmet);
                    applyEquip(obj, "Chestplate", eq::setChestplate);
                    applyEquip(obj, "Leggings", eq::setLeggings);
                    applyEquip(obj, "Boots", eq::setBoots);
                }
            }

            List<String> handled = List.of("CustomName", "Glowing", "Silent", "Invulnerable",
                    "PersistenceRequired", "Health", "MainHand", "Helmet", "Chestplate", "Leggings", "Boots");
            for (String key : obj.keySet()) {
                if (!handled.contains(key)) {
                    needsSummonFallback = true;
                    break;
                }
            }
        } catch (Exception e) {
            needsSummonFallback = true;
        }

        if (needsSummonFallback) {
            String summonKey = entity.getType().getKey().toString();
            String tempTag = "lfem_" + UUID.randomUUID().toString().substring(0, 8);
            entity.remove();
            String cmd = String.format("execute in %s run summon %s %.2f %.2f %.2f %s",
                    loc.getWorld().getKey(), summonKey, loc.getX(), loc.getY(), loc.getZ(), nbtJson);
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);

            for (Entity nearby : loc.getWorld().getNearbyEntities(loc, 1.5, 1.5, 1.5)) {
                if (!nearby.getPersistentDataContainer().has(EVENT_KEY, PersistentDataType.STRING)
                        && nearby.getType() == entity.getType()) {
                    tagEntity(nearby, eventName, markerId);
                    break;
                }
            }
        }
    }

    private void applyEquip(JsonObject obj, String key, java.util.function.Consumer<ItemStack> setter) {
        if (!obj.has(key)) return;
        Material mat = Material.matchMaterial(obj.get(key).getAsString());
        if (mat != null) {
            setter.accept(new ItemStack(mat));
        }
    }

    public int killEventMobs(String eventName) {
        int killed = 0;
        String lower = eventName.toLowerCase();
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : new ArrayList<>(world.getEntities())) {
                String tag = entity.getPersistentDataContainer().get(EVENT_KEY, PersistentDataType.STRING);
                if (lower.equals(tag)) {
                    entity.remove();
                    killed++;
                }
            }
        }
        return killed;
    }

    public int countAliveMobsForMarker(String eventName, int markerId) {
        int count = 0;
        String lower = eventName.toLowerCase();
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (!(entity instanceof LivingEntity) || entity.isDead()) continue;
                PersistentDataContainer pdc = entity.getPersistentDataContainer();
                String tag = pdc.get(EVENT_KEY, PersistentDataType.STRING);
                Integer mid = pdc.get(MARKER_KEY, PersistentDataType.INTEGER);
                if (lower.equals(tag) && mid != null && mid == markerId) {
                    count++;
                }
            }
        }
        return count;
    }
}
