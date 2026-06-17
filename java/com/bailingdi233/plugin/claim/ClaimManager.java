package com.bailingdi233.plugin.claim;

import com.bailingdi233.plugin.BaiLingDi233;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ClaimManager {

    private final BaiLingDi233 plugin;
    private final Map<UUID, ClaimData> claimsById;
    private final Map<UUID, List<ClaimData>> claimsByOwner;
    private final Map<String, List<ClaimData>> claimsByWorld;
    private File dataFile;

    public ClaimManager(BaiLingDi233 plugin) {
        this.plugin = plugin;
        this.claimsById = new ConcurrentHashMap<>();
        this.claimsByOwner = new ConcurrentHashMap<>();
        this.claimsByWorld = new ConcurrentHashMap<>();
        loadData();
    }

    // ==================== 数据持久化 ====================

    private void loadData() {
        dataFile = new File(plugin.getDataFolder(), "claims.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.getParentFile().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("无法创建领地数据文件: " + e.getMessage());
            }
            return;
        }

        FileConfiguration dataConfig = YamlConfiguration.loadConfiguration(dataFile);
        int loaded = 0;
        int skipped = 0;

        if (dataConfig.contains("claims")) {
            for (String key : dataConfig.getConfigurationSection("claims").getKeys(false)) {
                try {
                    ClaimData claim = ClaimData.deserialize(
                            dataConfig.getConfigurationSection("claims." + key));
                    if (claim != null) {
                        claimsById.put(claim.getId(), claim);
                        claimsByOwner.computeIfAbsent(claim.getOwnerUUID(), k -> new ArrayList<>()).add(claim);
                        claimsByWorld.computeIfAbsent(claim.getWorldName(), k -> new ArrayList<>()).add(claim);
                        loaded++;
                    } else {
                        skipped++;
                        plugin.getLogger().warning("跳过无效领地数据: claims." + key);
                    }
                } catch (Exception e) {
                    skipped++;
                    plugin.getLogger().warning("解析领地数据失败 claims." + key + ": " + e.getMessage());
                }
            }
        }
        plugin.getLogger().info("领地数据已加载: " + loaded + " 个领地"
                + (skipped > 0 ? " (跳过 " + skipped + " 条)" : ""));
    }

    public void saveAll() {
        if (dataFile.exists() && dataFile.length() > 0) {
            File backup = new File(plugin.getDataFolder(), "claims_backup.yml");
            try {
                java.nio.file.Files.copy(dataFile.toPath(), backup.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                plugin.getLogger().warning("备份领地数据失败: " + e.getMessage());
            }
        }

        FileConfiguration dataConfig = new YamlConfiguration();
        int index = 0;
        for (ClaimData claim : claimsById.values()) {
            dataConfig.set("claims." + index, claim.serialize());
            index++;
        }
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("无法保存领地数据: " + e.getMessage());
        }
    }

    // ==================== 领地创建/删除 ====================

    public ClaimData createClaim(Player owner, String name, Location worldLoc,
                                 int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {

        int maxClaimsPerPlayer = plugin.getConfig().getInt("claim.max-claims-per-player", 5);
        long maxClaimVolume = plugin.getConfig().getLong("claim.max-volume", 100000L);

        List<ClaimData> playerClaims = claimsByOwner.getOrDefault(owner.getUniqueId(), new ArrayList<>());
        if (playerClaims.size() >= maxClaimsPerPlayer && !owner.hasPermission("bailingdi.admin")) {
            owner.sendMessage("§c❌ 你已经达到最大领地数量限制 (" + maxClaimsPerPlayer + "个)!");
            return null;
        }

        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        // ★ 禁止在 SikadiBattle 战斗场地内创建领地
        if (plugin.isInSikadiBattleArena(worldLoc)) {
            owner.sendMessage("§c❌ 战斗场地内不可创建领地！");
            return null;
        }
        if (volume > maxClaimVolume && !owner.hasPermission("bailingdi.admin")) {
            owner.sendMessage("§c❌ 领地体积过大! 最大允许: " + String.format("%,d", maxClaimVolume)
                    + " 方块, 当前: " + String.format("%,d", volume) + " 方块");
            return null;
        }
        String worldName = worldLoc.getWorld().getName();
        List<ClaimData> worldClaims = claimsByWorld.getOrDefault(worldName, new ArrayList<>());
        for (ClaimData existing : worldClaims) {
            if (overlaps(minX, minY, minZ, maxX, maxY, maxZ,
                    existing.getMinX(), existing.getMinY(), existing.getMinZ(),
                    existing.getMaxX(), existing.getMaxY(), existing.getMaxZ())) {
                owner.sendMessage("§c❌ 选区与已有领地 §e'" + existing.getName() + "' §c重叠!");
                return null;
            }
        }

        ClaimData claim = new ClaimData(
                UUID.randomUUID(),
                owner.getUniqueId(),
                owner.getName(),
                name,
                worldName,
                minX, minY, minZ,
                maxX, maxY, maxZ,
                new HashSet<>(),
                System.currentTimeMillis()
        );

        claimsById.put(claim.getId(), claim);
        claimsByOwner.computeIfAbsent(owner.getUniqueId(), k -> new ArrayList<>()).add(claim);
        claimsByWorld.computeIfAbsent(worldName, k -> new ArrayList<>()).add(claim);

        saveAll();

        owner.sendMessage("§a✅ 领地 §e'" + name + "' §a创建成功!");
        owner.sendMessage("§7  范围: " + (maxX - minX + 1) + "x" + (maxY - minY + 1) + "x" + (maxZ - minZ + 1));
        owner.sendMessage("§7  体积: " + String.format("%,d", volume) + " 方块");
        return claim;
    }

    public boolean removeClaim(UUID claimId, Player remover) {
        ClaimData claim = claimsById.get(claimId);
        if (claim == null) return false;

        if (!claim.getOwnerUUID().equals(remover.getUniqueId())
                && !remover.hasPermission("bailingdi.admin")) {
            remover.sendMessage("§c❌ 你不是该领地的所有者!");
            return false;
        }

        claimsById.remove(claimId);
        List<ClaimData> ownerClaims = claimsByOwner.get(claim.getOwnerUUID());
        if (ownerClaims != null) ownerClaims.remove(claim);
        List<ClaimData> worldClaims = claimsByWorld.get(claim.getWorldName());
        if (worldClaims != null) worldClaims.remove(claim);

        saveAll();

        remover.sendMessage("§a✅ 领地 §e'" + claim.getName() + "' §a已删除!");
        return true;
    }

    public boolean removeClaimOp(UUID claimId, Player op) {
        ClaimData claim = claimsById.get(claimId);
        if (claim == null) return false;

        claimsById.remove(claimId);
        List<ClaimData> ownerClaims = claimsByOwner.get(claim.getOwnerUUID());
        if (ownerClaims != null) ownerClaims.remove(claim);
        List<ClaimData> worldClaims = claimsByWorld.get(claim.getWorldName());
        if (worldClaims != null) worldClaims.remove(claim);

        saveAll();

        op.sendMessage("§d🛡 已删除领地 §e'" + claim.getName() + "' §d(所有者: " + claim.getOwnerName() + ")");

        Player owner = Bukkit.getPlayer(claim.getOwnerUUID());
        if (owner != null && owner.isOnline()) {
            owner.sendMessage("§c⚠ 管理员删除了你的领地 §e'" + claim.getName() + "'");
        }
        return true;
    }

    // ==================== 查询 ====================

    public ClaimData getClaimById(UUID id) {
        return claimsById.get(id);
    }

    public Map<UUID, ClaimData> getAllClaims() {
        return new HashMap<>(claimsById);
    }

    public ClaimData getClaimAt(Location loc) {
        List<ClaimData> worldClaims = claimsByWorld.get(loc.getWorld().getName());
        if (worldClaims == null) return null;
        for (ClaimData claim : worldClaims) {
            if (claim.contains(loc)) return claim;
        }
        return null;
    }

    public List<ClaimData> getPlayerClaims(Player player) {
        return new ArrayList<>(claimsByOwner.getOrDefault(player.getUniqueId(), new ArrayList<>()));
    }

    public ClaimData getPlayerClaimByName(Player player, String name) {
        List<ClaimData> playerClaims = claimsByOwner.get(player.getUniqueId());
        if (playerClaims == null) return null;
        for (ClaimData claim : playerClaims) {
            if (claim.getName().equalsIgnoreCase(name)) return claim;
        }
        return null;
    }

    public List<ClaimData> getPlayerClaimsByUUID(UUID uuid) {
        return new ArrayList<>(claimsByOwner.getOrDefault(uuid, new ArrayList<>()));
    }

    public ClaimData getClaimByNameAndOwner(String claimName, UUID ownerUUID) {
        List<ClaimData> list = claimsByOwner.get(ownerUUID);
        if (list == null) return null;
        for (ClaimData c : list) {
            if (c.getName().equalsIgnoreCase(claimName)) return c;
        }
        return null;
    }

    // ==================== 信任管理 ====================

    public boolean trustPlayer(ClaimData claim, UUID targetUUID) {
        if (claim.getTrustedPlayers().contains(targetUUID)) return false;
        claim.getTrustedPlayers().add(targetUUID);
        saveAll();
        return true;
    }

    public boolean untrustPlayer(ClaimData claim, UUID targetUUID) {
        boolean removed = claim.getTrustedPlayers().remove(targetUUID);
        if (removed) saveAll();
        return removed;
    }

    // ==================== 费用计算 ====================

    public double calculateClaimCost(Player player, long volume) {
        int freeCount = plugin.getConfig().getInt("claim.free-claim-count", 2);
        long freeVolume = plugin.getConfig().getLong("claim.free-volume", 30000);
        double costPer10 = plugin.getConfig().getDouble("claim.cost-per-10-blocks", 1.0);

        List<ClaimData> playerClaims = claimsByOwner.getOrDefault(player.getUniqueId(), new ArrayList<>());
        int currentCount = playerClaims.size();

        if (currentCount < freeCount && volume <= freeVolume) return 0;

        long chargeableVolume;
        if (currentCount < freeCount) {
            chargeableVolume = volume - freeVolume;
        } else {
            chargeableVolume = volume;
        }

        if (chargeableVolume <= 0) return 0;
        return Math.ceil((double) chargeableVolume / 10.0) * costPer10;
    }

    // ==================== 工具方法 ====================

    private boolean overlaps(int x1, int y1, int z1, int x2, int y2, int z2,
                             int x3, int y3, int z3, int x4, int y4, int z4) {
        return x1 <= x4 && x2 >= x3
                && y1 <= y4 && y2 >= y3
                && z1 <= z4 && z2 >= z3;
    }
}
