package com.bailingdi233.plugin.claim;

import com.bailingdi233.plugin.BaiLingDi233;
import com.bailingdi233.plugin.clan.ClanData;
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
import org.bukkit.inventory.Inventory;

import java.util.*;

public class ClaimListener implements Listener {

    private final BaiLingDi233 plugin;
    private final ClaimManager claimManager;
    private final SelectionManager selectionManager;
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

        // ★ 持有选区工具时允许使用交互方块（箱子、门等）
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && isInteractableBlock(clickedBlock.getType())) {
            return;
        }

        event.setCancelled(true);

        switch (event.getAction()) {
            case LEFT_CLICK_BLOCK -> selectionManager.setPointA(player, clickedBlock.getLocation());
            case RIGHT_CLICK_BLOCK -> selectionManager.setPointB(player, clickedBlock.getLocation());
        }
    }

    private boolean isInteractableBlock(Material material) {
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

        if (currentIsWand || cursorIsWand) {
            if (event.getClickedInventory() != null
                    && event.getClickedInventory().getType() != InventoryType.PLAYER
                    && event.getClickedInventory().getType() != InventoryType.CRAFTING) {
                event.setCancelled(true);
                player.sendMessage("§c⚠ 选区工具不可放入容器!");
                return;
            }
        }

        if (event.getClick() == ClickType.NUMBER_KEY && event.getHotbarButton() >= 0) {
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
        if (selectionManager.isWand(event.getOldCursor())) {
            for (int slot : event.getRawSlots()) {
                Inventory inv = event.getView().getInventory(slot);
                if (inv != null
                        && inv.getType() != InventoryType.PLAYER
                        && inv.getType() != InventoryType.CRAFTING) {
                    event.setCancelled(true);
                    player.sendMessage("§c⚠ 选区工具不可放入容器!");
                    return;
                }
            }
        }
    }

    // ============ 领地粒子特效 ============

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) return;
        if (from.getBlockX() == to.getBlockX()
                && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()) return;

        Player player = event.getPlayer();
        ClaimData claim = claimManager.getClaimAt(to);
        if (claim == null) return;
        if (claim.getOwnerUUID().equals(player.getUniqueId())) return;
        if (claim.getTrustedPlayers().contains(player.getUniqueId())) return;

        UUID claimId = claim.getId();
        Map<UUID, Long> playerCooldowns = particleCooldowns.computeIfAbsent(
                player.getUniqueId(), k -> new HashMap<>());
        long now = System.currentTimeMillis();
        if (playerCooldowns.containsKey(claimId)
                && now - playerCooldowns.get(claimId) < 10000) return;
        playerCooldowns.put(claimId, now);

        showClaimParticles(player, claim);
    }

    private void showClaimParticles(Player player, ClaimData claim) {
        World world = Bukkit.getWorld(claim.getWorldName());
        if (world == null) return;

        int minX = claim.getMinX(), maxX = claim.getMaxX();
        int minZ = claim.getMinZ(), maxZ = claim.getMaxZ();
        int minY = Math.max(claim.getMinY(), world.getMinHeight());
        int maxY = Math.min(claim.getMaxY(), world.getMaxHeight());
        int stepY = Math.max(1, (maxY - minY) / 4);

        int[][] corners = {{minX, minZ}, {minX, maxZ}, {maxX, minZ}, {maxX, maxZ}};
        for (int[] corner : corners) {
            int x = corner[0], z = corner[1];
            for (int y = minY; y <= maxY; y += stepY) {
                Location loc = new Location(world, x + 0.5, y, z + 0.5);
                if (player.getLocation().distance(loc) <= 16) {
                    player.spawnParticle(Particle.END_ROD, loc, 1, 0, 0, 0, 0);
                }
            }
        }
    }

    // ============ 领地保护监听 ============

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        checkProtection(event.getPlayer(), event.getBlock().getLocation(), event);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        checkProtection(event.getPlayer(), event.getBlock().getLocation(), event);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        checkProtection(event.getPlayer(), event.getBlock().getLocation(), event);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        checkProtection(event.getPlayer(), event.getBlock().getLocation(), event);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        Player attacker = null;
        if (event.getDamager() instanceof Player p) attacker = p;
        else if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p)
            attacker = p;
        if (attacker != null && event.getEntity() instanceof Player) {
            checkProtection(attacker, event.getEntity().getLocation(), event);
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlayerInteractEntity(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) return;
        Material type = event.getClickedBlock().getType();
        if (isInteractable(type)) {
            checkProtection(event.getPlayer(), event.getClickedBlock().getLocation(), event);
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

    private void checkProtection(Player player, Location location, Object event) {
        if (player.hasPermission("bailingdi.admin")) return;
        ClaimData claim = claimManager.getClaimAt(location);
        if (claim == null) return;

        // ★ 小队共享
        ClanData playerClan = plugin.getClanManager() != null
                ? plugin.getClanManager().getPlayerClan(player) : null;
        if (playerClan != null) {
            ClanData claimClan = plugin.getClanManager().getClanByUUID(claim.getOwnerUUID());
            if (claimClan != null && claimClan.getId().equals(playerClan.getId())) return;
        }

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
