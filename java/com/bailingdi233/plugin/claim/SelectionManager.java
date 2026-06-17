package com.bailingdi233.plugin.claim;

import com.bailingdi233.plugin.BaiLingDi233;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

public class SelectionManager {

    private final BaiLingDi233 plugin;
    private final Map<UUID, Location> pointA = new HashMap<>();
    private final Map<UUID, Location> pointB = new HashMap<>();
    private static final Material WAND_MATERIAL = Material.GOLDEN_HOE;
    private final NamespacedKey wandKey;

    public SelectionManager(BaiLingDi233 plugin) {
        this.plugin = plugin;
        this.wandKey = new NamespacedKey(plugin, "claim_wand");
    }

    /** 检查物品是否是选区工具 */
    public boolean isWand(ItemStack item) {
        if (item == null || item.getType() != WAND_MATERIAL) return false;
        if (!item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(wandKey, PersistentDataType.BOOLEAN);
    }

    /** 检查玩家背包是否已有选区工具 */
    public boolean hasWand(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (isWand(item)) return true;
        }
        return false;
    }

    /** 给玩家选区工具 */
    public void giveWand(Player player) {
        if (hasWand(player)) {
            player.sendMessage("§e⚠ 你已有一把选区工具!");
            return;
        }

        ItemStack wand = new ItemStack(WAND_MATERIAL);
        ItemMeta meta = wand.getItemMeta();
        meta.displayName(Component.text("§6§l⛏ 领地选区工具")
                .decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("§7左键方块 → 选择 §eA点"));
        lore.add(Component.text("§7右键方块 → 选择 §eB点"));
        lore.add(Component.text("§7选好后使用创建命令"));
        lore.add(Component.text("§7§o不可丢弃、不可移动"));
        meta.lore(lore);
        meta.getPersistentDataContainer().set(wandKey, PersistentDataType.BOOLEAN, true);
        wand.setItemMeta(meta);

        player.getInventory().addItem(wand);
        player.sendMessage("§a✅ 已获得领地选区工具! (左键A点 / 右键B点)");
    }

    public void setPointA(Player player, Location loc) {
        pointA.put(player.getUniqueId(), loc.clone());
        player.sendMessage("§a📍 A点已设置: §f" + formatLocation(loc));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f);
        showSelectionInfo(player);
    }

    public void setPointB(Player player, Location loc) {
        pointB.put(player.getUniqueId(), loc.clone());
        player.sendMessage("§a📍 B点已设置: §f" + formatLocation(loc));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 1f);
        showSelectionInfo(player);
    }

    public Location getPointA(Player player) { return pointA.get(player.getUniqueId()); }
    public Location getPointB(Player player) { return pointB.get(player.getUniqueId()); }

    public boolean hasCompleteSelection(Player player) {
        return pointA.containsKey(player.getUniqueId()) && pointB.containsKey(player.getUniqueId());
    }

    /** 获取选区边界 */
    public int[] getSelectionBounds(Player player) {
        Location a = getPointA(player);
        Location b = getPointB(player);
        if (a == null || b == null) return null;
        if (!a.getWorld().equals(b.getWorld())) return null;
        return new int[]{
                Math.min(a.getBlockX(), b.getBlockX()),
                Math.min(a.getBlockY(), b.getBlockY()),
                Math.min(a.getBlockZ(), b.getBlockZ()),
                Math.max(a.getBlockX(), b.getBlockX()),
                Math.max(a.getBlockY(), b.getBlockY()),
                Math.max(a.getBlockZ(), b.getBlockZ())
        };
    }

    /** 显示选区信息 + 可点击创建命令 */
    public void showSelectionInfo(Player player) {
        Location a = getPointA(player);
        Location b = getPointB(player);

        if (a == null || b == null) {
            player.sendMessage("§7请使用金锄左右键选择两个点");
            return;
        }
        if (!a.getWorld().equals(b.getWorld())) {
            player.sendMessage("§c⚠ 两个点必须在同一个世界中!");
            return;
        }

        int[] bounds = getSelectionBounds(player);
        if (bounds == null) return;

        long volume = (long)(bounds[3]-bounds[0]+1) * (bounds[4]-bounds[1]+1) * (bounds[5]-bounds[2]+1);

        player.sendMessage("");
        player.sendMessage("§e╔════════════════════════════════╗");
        player.sendMessage("§e║  §6📐 选区信息                §e║");
        player.sendMessage("§e║  §7尺寸: §f"
                + (bounds[3]-bounds[0]+1) + "x"
                + (bounds[4]-bounds[1]+1) + "x"
                + (bounds[5]-bounds[2]+1) + "      §e║");
        player.sendMessage("§e║  §7体积: §f" + String.format("%,d", volume) + " 方块      §e║");
        player.sendMessage("§e╠════════════════════════════════╣");
        player.sendMessage(
                Component.text("§e║  ")
                        .append(Component.text("§a§l[点击创建领地]")
                                .clickEvent(ClickEvent.suggestCommand("/bld claim create ")))
                        .append(Component.text("        §e║"))
        );
        player.sendMessage("§e╚════════════════════════════════╝");
        player.sendMessage("");
    }

    public void clearSelection(Player player) {
        pointA.remove(player.getUniqueId());
        pointB.remove(player.getUniqueId());
    }

    private String formatLocation(Location loc) {
        return loc.getWorld().getName() + " | " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ();
    }

    public NamespacedKey getWandKey() { return wandKey; }
}
