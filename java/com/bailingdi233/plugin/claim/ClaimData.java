package com.bailingdi233.plugin.claim;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * 领地数据类 - 表示一个领地
 */
public class ClaimData {

    private final UUID id;
    private final UUID ownerUUID;
    private final String ownerName;
    private final String name;
    private final String worldName;
    private final int minX, minY, minZ;
    private final int maxX, maxY, maxZ;
    private final Set<UUID> trustedPlayers; // 信任玩家列表
    private final long createdTime;

    public ClaimData(UUID id, UUID ownerUUID, String ownerName, String name,
                     String worldName, int minX, int minY, int minZ,
                     int maxX, int maxY, int maxZ, Set<UUID> trustedPlayers, long createdTime) {
        this.id = id;
        this.ownerUUID = ownerUUID;
        this.ownerName = ownerName;
        this.name = name;
        this.worldName = worldName;
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.maxX = maxX;
        this.maxY = maxY;
        this.maxZ = maxZ;
        this.trustedPlayers = trustedPlayers != null ? trustedPlayers : new HashSet<>();
        this.createdTime = createdTime;
    }

    // ===== Getters =====
    public UUID getId() { return id; }
    public UUID getOwnerUUID() { return ownerUUID; }
    public String getOwnerName() { return ownerName; }
    public String getName() { return name; }
    public String getWorldName() { return worldName; }
    public int getMinX() { return minX; }
    public int getMinY() { return minY; }
    public int getMinZ() { return minZ; }
    public int getMaxX() { return maxX; }
    public int getMaxY() { return maxY; }
    public int getMaxZ() { return maxZ; }
    public Set<UUID> getTrustedPlayers() { return trustedPlayers; }
    public long getCreatedTime() { return createdTime; }

    /**
     * 检查某个位置是否在领地内
     */
    public boolean contains(Location loc) {
        // 宽松匹配世界名（去掉命名空间前缀）
        if (!loc.getWorld().getName().equals(worldName)
                && !loc.getWorld().getName().equals("minecraft:" + worldName)
                && !("minecraft:" + loc.getWorld().getName()).equals(worldName))
            return false;
        return loc.getBlockX() >= minX && loc.getBlockX() <= maxX
                && loc.getBlockZ() >= minZ && loc.getBlockZ() <= maxZ;
    }


    /**
     * 检查玩家是否有权限在此领地操作
     */
    public boolean canInteract(Player player) {
        if (player.getUniqueId().equals(ownerUUID)) return true;
        if (player.hasPermission("bailingdi.admin")) return true;
        return trustedPlayers.contains(player.getUniqueId());
    }

    /**
     * 获取领地体积(方块数)
     */
    public long getVolume() {
        return (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
    }

    /**
     * 序列化
     */
    public Map<String, Object> serialize() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id.toString());
        map.put("owner-uuid", ownerUUID.toString());
        map.put("owner-name", ownerName);
        map.put("name", name);
        map.put("world", worldName);
        map.put("min-x", minX);
        map.put("min-y", minY);
        map.put("min-z", minZ);
        map.put("max-x", maxX);
        map.put("max-y", maxY);
        map.put("max-z", maxZ);
        map.put("created-time", createdTime);

        List<String> trustedList = new ArrayList<>();
        for (UUID uuid : trustedPlayers) {
            trustedList.add(uuid.toString());
        }
        map.put("trusted", trustedList);
        return map;
    }

    /**
     * 反序列化
     */
    public static ClaimData deserialize(ConfigurationSection section) {
        if (section == null) return null;
        try {
            UUID id = UUID.fromString(section.getString("id"));
            UUID ownerUUID = UUID.fromString(section.getString("owner-uuid"));
            String ownerName = section.getString("owner-name");
            String name = section.getString("name");
            String worldName = section.getString("world");
            int minX = section.getInt("min-x");
            int minY = section.getInt("min-y");
            int minZ = section.getInt("min-z");
            int maxX = section.getInt("max-x");
            int maxY = section.getInt("max-y");
            int maxZ = section.getInt("max-z");
            long createdTime = section.getLong("created-time");

            Set<UUID> trusted = new HashSet<>();
            List<String> trustedList = section.getStringList("trusted");
            if (trustedList != null) {
                for (String s : trustedList) {
                    trusted.add(UUID.fromString(s));
                }
            }
            return new ClaimData(id, ownerUUID, ownerName, name, worldName,
                    minX, minY, minZ, maxX, maxY, maxZ, trusted, createdTime);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 获取领地中心位置
     */
    public Location getCenter() {
        World world = Bukkit.getWorld(worldName);
        if (world == null) return null;
        return new Location(world,
                (minX + maxX) / 2.0,
                (minY + maxY) / 2.0,
                (minZ + maxZ) / 2.0
        );
    }
}
