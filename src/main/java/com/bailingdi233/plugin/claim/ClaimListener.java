package com.bailingdi233.plugin.claim;

import com.bailingdi233.plugin.BaiLingDi233;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

public class ClaimListener implements Listener {

    private final BaiLingDi233 plugin;
    private final ClaimManager claimManager;
    private final SelectionManager selectionManager;

    // 粒子冷却：防止刷屏
    private final Map<UUID, Map<UUID, Long>> particleCooldowns = new HashMap<>();

    public ClaimListener(BaiLingDi233 plugin, ClaimManager claimManager, SelectionManager selectionManager) {
        this.plugin = plugin;
        this.claimManager = claimManager;
        this.selectionManager = selectionManager;
    }

    // ============ 选区工具监听 ============

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        Block clickedBlock = event.getClickedBlock();
        ItemStack hand = player.getInventory().getItemInMainHand();

        if (!selectionManager.isWand(hand)) return;
        if (clickedBlock == null) return;

        event.setCancelled(true);

        switch (event.getAction()) {
            case LEFT_CLICK_BLOCK -> selectionManager.setPointA(player, clickedBlock.getLocation());
            case RIGHT_CLICK_BLOCK -> selectionManager.setPointB(player, clickedBlock.getLocation());
        }
    }

    // ============ 选区工具防丢弃/移动 ============

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (selectionManager.isWand(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§c⚠ 选区工具不可丢弃!");
        }
    }

    @EventHandler
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (selectionManager.isWand(event.getOffHandItem())) {
            event.setCancelled(true);
        }
    }

    // 防止把选区工具放入箱子等容器
    @EventHandler
    public void onInvClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        ItemStack current = event.getCurrentItem();
        ItemStack cursor = event.getCursor();
        boolean currentIsWand = selectionManager.isWand(current);
        boolean cursorIsWand = selectionManager.isWand(cursor);

        // 点击的是选区工具
        if (currentIsWand || cursorIsWand) {
            // 如果目标是外部容器（非玩家背包）→ 禁止
            if (event.getClickedInventory() != null
                    && event.getClickedInventory().getType() != InventoryType.PLAYER
                    && event.getClickedInventory().getType() != InventoryType.CRAFTING) {
                event.setCancelled(true);
                player.sendMessage("§c⚠ 选区工具不可放入容器!");
                return;
            }
            // 防止 shift+点击移动到容器
            if (event.isShiftClick() && currentIsWand) {
                if (event.getInventory().getType() != InventoryType.PLAYER
                        && event.getInventory().getType() != InventoryType.CRAFTING) {
                    // 从玩家背包shift到容器 → 查看目标容器
                }
                // 允许在背包内移动
            }
        }

        // 如果点击的是热键（数字键）移动选区工具到容器
        if (event.getClick() == org.bukkit.event.inventory.ClickType.NUMBER_KEY && event.getHotbarButton() >= 0) {
            ItemStack hotbarItem = player.getInventory().getItem(event.getHotbarButton());
            if (selectionManager.isWand(hotbarItem)
                    && event.getClickedInventory() != null
                    && event.getClickedInventory().getType() != InventoryType.PLAYER
                    && event.getClickedInventory().getType() != InventoryType.CRAFTING) {
                event.setCancelled(true);
                player.sendMessage("§c⚠ 选区工具不可放入容器!");
            }
        }
    }

    @EventHandler
    public void onInvDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        // 检查拖拽的旧光标物品是否是选区工具
        if (selectionManager.isWand(event.getOldCursor())) {
            // 涉及非背包容器的格子 → 禁止
            for (int slot : event.getRawSlots()) {
                if (event.getView().getInventory(slot) != null
                        && event.getView().getInventory(slot).getType() != InventoryType.PLAYER
                        && event.getView().getInventory(slot).getType() != InventoryType.CRAFTING) {
                    event.setCancelled(true);
                    player.sendMessage("§c⚠ 选区工具不可放入容器!");
                    return;
                }
            }
        }
    }

    // 死亡不掉落选区工具
    @EventHandler
    public void onDeath(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        // 死亡时不特殊处理，选区工具随死亡掉落规则
        // 如果开启了死亡不掉落，在PlayerDeathEvent里处理
    }

    // ============ 领地粒子特效 ============

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        // 只在玩家移动到新方块时检查
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;
        if (from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()) return;

        Player player = event.getPlayer();
        ClaimData claim = claimManager.getClaimAt(to);

        if (claim == null) return;
        // 自己的领地不显示粒子
        if (claim.getOwnerUUID().equals(player.getUniqueId())) return;
        // 信任玩家不显示
        if (claim.getTrustedPlayers().contains(player.getUniqueId())) return;

        // 冷却检查（同一领地10秒内不重复显示）
        UUID claimId = claim.getId();
        Map<UUID, Long> playerCooldowns = particleCooldowns.computeIfAbsent(
                player.getUniqueId(), k -> new HashMap<>());
        long now = System.currentTimeMillis();
        if (playerCooldowns.containsKey(claimId)
                && now - playerCooldowns.get(claimId) < 10000) return;
        playerCooldowns.put(claimId, now);

        // 显示粒子边界
        showClaimParticles(player, claim);
    }

    private void showClaimParticles(Player player, ClaimData claim) {
        World world = Bukkit.getWorld(claim.getWorldName());
        if (world == null) return;

        int minX = claim.getMinX();
        int maxX = claim.getMaxX();
        int minZ = claim.getMinZ();
        int maxZ = claim.getMaxZ();
        int minY = Math.max(claim.getMinY(), world.getMinHeight());
        int maxY = Math.min(claim.getMaxY(), world.getMaxHeight());
        int stepY = Math.max(1, (maxY - minY) / 4);

        Particle particle = Particle.END_ROD; // 白色光点
        int count = 1;
        double offsetX = 0, offsetY = 0, offsetZ = 0;
        double extra = 0;

        // 只在四根柱子的棱上显示粒子（不刷满整个面，避免卡顿）
        int[][] corners = {
                {minX, minZ}, {minX, maxZ}, {maxX, minZ}, {maxX, maxZ}
        };

        for (int[] corner : corners) {
            int x = corner[0];
            int z = corner[1];
            for (int y = minY; y <= maxY; y += stepY) {
                Location loc = new Location(world, x + 0.5, y, z + 0.5);
                // 只在玩家16格范围内生成粒子
                if (player.getLocation().distance(loc) <= 16) {
                    player.spawnParticle(particle, loc, count, offsetX, offsetY, offsetZ, extra);
                }
            }
        }
    }

    // ============ 领地保护监听 ============

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        checkProtection(event.getPlayer(), event.getBlock().getLocation(), event, "破坏方块");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        checkProtection(event.getPlayer(), event.getBlock().getLocation(), event, "放置方块");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        checkProtection(event.getPlayer(), event.getBlock().getLocation(), event, "使用桶");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        checkProtection(event.getPlayer(), event.getBlock().getLocation(), event, "使用桶");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        Player attacker = null;
        if (event.getDamager() instanceof Player p) attacker = p;
        else if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p)
            attacker = p;

        if (attacker != null && event.getEntity() instanceof Player) {
            checkProtection(attacker, event.getEntity().getLocation(), event, "攻击玩家");
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlayerInteractEntity(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) return;
        Material type = event.getClickedBlock().getType();
        if (isInteractable(type)) {
            checkProtection(event.getPlayer(), event.getClickedBlock().getLocation(), event, "使用 " + type.name());
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        Location loc = event.getLocation();
        ClaimData claim = claimManager.getClaimAt(loc);
        if (claim != null && !plugin.getConfig().getBoolean("claim.allow-explosions", false)) {
            event.blockList().removeIf(block -> {
                ClaimData bc = claimManager.getClaimAt(block.getLocation());
                return bc != null && bc.getId().equals(claim.getId());
            });
        }
    }

    private void checkProtection(Player player, Location location, Object event, String action) {
        if (player.hasPermission("bailingdi.admin")) return;
        ClaimData claim = claimManager.getClaimAt(location);
        if (claim == null) return;

        if (!claim.canInteract(player)) {
            if (event instanceof BlockBreakEvent e) e.setCancelled(true);
            else if (event instanceof BlockPlaceEvent e) e.setCancelled(true);
            else if (event instanceof PlayerBucketEmptyEvent e) e.setCancelled(true);
            else if (event instanceof PlayerBucketFillEvent e) e.setCancelled(true);
            else if (event instanceof EntityDamageByEntityEvent e) e.setCancelled(true);
            else if (event instanceof PlayerInteractEvent e) e.setCancelled(true);

            player.sendActionBar(Component.text("§c⚠ 该区域属于 §e" + claim.getOwnerName()
                    + " §c的领地 §e'" + claim.getName() + "'"));
        }
    }

    private boolean isInteractable(Material material) {
        String name = material.name();
        return name.contains("CHEST") || name.contains("DOOR") || name.contains("GATE")
                || name.contains("BUTTON") || name.contains("LEVER")
                || name.contains("FURNACE") || name.contains("HOPPER")
                || name.contains("DISPENSER") || name.contains("DROPPER")
                || name.contains("BARREL") || name.contains("SHULKER_BOX")
                || name.contains("CRAFTING_TABLE") || name.contains("ANVIL")
                || name.contains("ENCHANTING_TABLE") || name.contains("BEACON")
                || name.contains("BREWING_STAND") || name.contains("NOTE_BLOCK")
                || name.contains("JUKEBOX") || name.contains("LECTERN")
                || name.contains("BED") || name.contains("RESPAWN_ANCHOR")
                || name.contains("LOOM") || name.contains("STONECUTTER")
                || name.contains("GRINDSTONE") || name.contains("SMITHING_TABLE")
                || name.contains("CARTOGRAPHY_TABLE") || name.contains("FLETCHING_TABLE")
                || name.contains("BELL") || name.contains("CAMPFIRE")
                || name.contains("COMPOSTER") || name.contains("CAULDRON")
                || material == Material.TNT || material == Material.CREEPER_SPAWN_EGG;
    }
}
