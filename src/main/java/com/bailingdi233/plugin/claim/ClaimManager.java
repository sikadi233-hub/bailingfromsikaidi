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

/**
 * 领地管理器 - 管理所有领地
 */
public class ClaimManager {

    private final BaiLingDi233 plugin;
    private final Map<UUID, ClaimData> claimsById;              // 按ID索引
    private final Map<UUID, List<ClaimData>> claimsByOwner;     // 按玩家索引
    private final Map<String, List<ClaimData>> claimsByWorld;   // 按世界索引

    private File dataFile;
    private FileConfiguration dataConfig;



    public ClaimManager(BaiLingDi233 plugin) {
        this.plugin = plugin;
        this.claimsById = new ConcurrentHashMap<>();
        this.claimsByOwner = new ConcurrentHashMap<>();
        this.claimsByWorld = new ConcurrentHashMap<>();
        loadData();
    }

    /**
     * 加载领地数据
     */
    private void loadData() {
        dataFile = new File(plugin.getDataFolder(), "claims.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.getParentFile().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("无法创建领地数据文件: " + e.getMessage());
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);

        if (dataConfig.contains("claims")) {
            for (String key : dataConfig.getConfigurationSection("claims").getKeys(false)) {
                ClaimData claim = ClaimData.deserialize(
                        dataConfig.getConfigurationSection("claims." + key)
                );
                if (claim != null) {
                    claimsById.put(claim.getId(), claim);
                    claimsByOwner.computeIfAbsent(claim.getOwnerUUID(), k -> new ArrayList<>()).add(claim);
                    claimsByWorld.computeIfAbsent(claim.getWorldName(), k -> new ArrayList<>()).add(claim);
                }
            }
        }
    }
    /**
     * 计算创建领地费用
     */
    public double calculateClaimCost(Player player, long volume) {
        int freeCount = plugin.getConfig().getInt("claim.free-claim-count", 2);
        long freeVolume = plugin.getConfig().getLong("claim.free-volume", 30000);
        double costPer10 = plugin.getConfig().getDouble("claim.cost-per-10-blocks", 1.0);

        List<ClaimData> playerClaims = claimsByOwner.getOrDefault(player.getUniqueId(), new ArrayList<>());
        int currentCount = playerClaims.size();

        // 前N个领地且体积在免费范围内 → 免费
        if (currentCount < freeCount && volume <= freeVolume) {
            return 0;
        }

        // 超出部分收费: 每10方块 costPer10 金币
        long chargeableVolume;
        if (currentCount < freeCount) {
            // 还在免费名额内但体积超标 → 只收超出部分
            chargeableVolume = volume - freeVolume;
        } else {
            // 免费名额用完 → 全部收费
            chargeableVolume = volume;
        }

        if (chargeableVolume <= 0) return 0;
        return Math.ceil((double) chargeableVolume / 10.0) * costPer10;
    }

    /**
     * OP获取任意玩家的领地列表
     */
    public List<ClaimData> getPlayerClaimsByUUID(UUID uuid) {
        return new ArrayList<>(claimsByOwner.getOrDefault(uuid, new ArrayList<>()));
    }

    /**
     * OP按名称查找玩家领地
     */
    public ClaimData getClaimByNameAndOwner(String claimName, UUID ownerUUID) {
        List<ClaimData> list = claimsByOwner.get(ownerUUID);
        if (list == null) return null;
        for (ClaimData c : list) {
            if (c.getName().equalsIgnoreCase(claimName)) return c;
        }
        return null;
    }

    /**
     * OP删除任意领地（不检查所有权）
     */
    public boolean removeClaimOp(UUID claimId, Player op) {
        ClaimData claim = claimsById.get(claimId);
        if (claim == null) return false;

        claimsById.remove(claimId);
        List<ClaimData> ownerClaims = claimsByOwner.get(claim.getOwnerUUID());
        if (ownerClaims != null) ownerClaims.remove(claim);
        List<ClaimData> worldClaims = claimsByWorld.get(claim.getWorldName());
        if (worldClaims != null) worldClaims.remove(claim);

        op.sendMessage("§d🛡 已删除领地 §e'" + claim.getName() + "' §d(所有者: " + claim.getOwnerName() + ")");

        // 通知领地主人
        Player owner = Bukkit.getPlayer(claim.getOwnerUUID());
        if (owner != null && owner.isOnline()) {
            owner.sendMessage("§c⚠ 管理员删除了你的领地 §e'" + claim.getName() + "'");
        }
        return true;
    }



    /**
     * 保存所有领地
     */
    public void saveAll() {
        dataConfig = new YamlConfiguration();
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

    /**
     * 创建领地
     */
    public ClaimData createClaim(Player owner, String name, Location worldLoc,
                                 int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        int maxClaimsPerPlayer = plugin.getConfig().getInt("claim.max-claims-per-player", 5);
        long maxClaimVolume = plugin.getConfig().getLong("claim.max-volume", 100000L);

        // 检查数量限制
        List<ClaimData> playerClaims = claimsByOwner.getOrDefault(owner.getUniqueId(), new ArrayList<>());
        if (playerClaims.size() >= maxClaimsPerPlayer && !owner.hasPermission("bailingdi.admin")) {
            owner.sendMessage("§c❌ 你已经达到最大领地数量限制 (" + maxClaimsPerPlayer + "个)!");
            return null;
        }

        // 检查体积限制
        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > maxClaimVolume && !owner.hasPermission("bailingdi.admin")) {
            owner.sendMessage("§c❌ 领地体积过大! 最大允许: " + String.format("%,d", maxClaimVolume)
                    + " 方块, 当前: " + String.format("%,d", volume) + " 方块");
            return null;
        }

        // 检查是否与已有领地重叠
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

        owner.sendMessage("§a✅ 领地 §e'" + name + "' §a创建成功!");
        owner.sendMessage("§7  范围: " + (maxX - minX + 1) + "x" + (maxY - minY + 1) + "x" + (maxZ - minZ + 1));
        owner.sendMessage("§7  体积: " + String.format("%,d", volume) + " 方块");
        return claim;
    }

    /**
     * 删除领地
     */
    public boolean removeClaim(UUID claimId, Player remover) {
        ClaimData claim = claimsById.get(claimId);
        if (claim == null) return false;

        // 只有领地主或管理员可以删除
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

        remover.sendMessage("§a✅ 领地 §e'" + claim.getName() + "' §a已删除!");
        return true;
    }

    /**
     * 获取位置所在的领地
     */
    public ClaimData getClaimAt(Location loc) {
        List<ClaimData> worldClaims = claimsByWorld.get(loc.getWorld().getName());
        if (worldClaims == null) return null;

        for (ClaimData claim : worldClaims) {
            if (claim.contains(loc)) return claim;
        }
        return null;
    }

    /**
     * 获取玩家的所有领地
     */
    public List<ClaimData> getPlayerClaims(Player player) {
        return new ArrayList<>(claimsByOwner.getOrDefault(player.getUniqueId(), new ArrayList<>()));
    }

    /**
     * 按名称查找玩家的领地
     */
    public ClaimData getPlayerClaimByName(Player player, String name) {
        List<ClaimData> playerClaims = claimsByOwner.get(player.getUniqueId());
        if (playerClaims == null) return null;
        for (ClaimData claim : playerClaims) {
            if (claim.getName().equalsIgnoreCase(name)) return claim;
        }
        return null;
    }

    /**
     * 信任玩家
     */
    public boolean trustPlayer(ClaimData claim, UUID targetUUID) {
        if (claim.getTrustedPlayers().contains(targetUUID)) {
            return false; // 已经信任
        }
        claim.getTrustedPlayers().add(targetUUID);
        return true;
    }

    /**
     * 取消信任
     */
    public boolean untrustPlayer(ClaimData claim, UUID targetUUID) {
        return claim.getTrustedPlayers().remove(targetUUID);
    }

    /**
     * 检查两个区域是否重叠
     */
    private boolean overlaps(int x1, int y1, int z1, int x2, int y2, int z2,
                             int x3, int y3, int z3, int x4, int y4, int z4) {
        return x1 <= x4 && x2 >= x3
                && y1 <= y4 && y2 >= y3
                && z1 <= z4 && z2 >= z3;
    }
}
