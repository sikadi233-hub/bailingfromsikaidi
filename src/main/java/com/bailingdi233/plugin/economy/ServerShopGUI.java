package com.bailingdi233.plugin.economy;

import com.bailingdi233.plugin.BaiLingDi233;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class ServerShopGUI implements Listener {

    private final BaiLingDi233 plugin;
    private final EconomyManager economyManager;
    private final ServerShopManager shopManager;
    private final Map<UUID, Integer> pages = new HashMap<>();
    private static final int ITEMS_PER_PAGE = 36;
    private static final String TITLE = "§5§l🏪 BaiLingDi233 官方商店";

    public ServerShopGUI(BaiLingDi233 plugin, EconomyManager economyManager, ServerShopManager shopManager) {
        this.plugin = plugin;
        this.economyManager = economyManager;
        this.shopManager = shopManager;
    }

    public void open(Player player) {
        openPage(player, 0);
    }

    public void openPage(Player player, int page) {
        List<ServerShopItem> all = shopManager.getAllItems();
        int total = Math.max(1, (int) Math.ceil((double) all.size() / ITEMS_PER_PAGE));
        if (page < 0) page = 0;
        if (page >= total) page = total - 1;
        pages.put(player.getUniqueId(), page);

        Inventory inv = Bukkit.createInventory(null, 54,
                Component.text(TITLE + " - 第" + (page + 1) + "/" + total + " 页"));

        int start = page * ITEMS_PER_PAGE;
        for (int i = 0; i < ITEMS_PER_PAGE; i++) {
            int idx = start + i;
            if (idx >= all.size()) break;
            inv.setItem(i, createDisplayItem(player, all.get(idx)));
        }

        // 导航
        if (page > 0) inv.setItem(45, navBtn(Material.ARROW, "§a◀ 上一页"));
        if (page < total - 1) inv.setItem(53, navBtn(Material.ARROW, "§a下一页 ▶"));
        inv.setItem(49, infoBtn(player));
        inv.setItem(46, navBtn(Material.BARRIER, "§c关闭"));

        player.openInventory(inv);
    }

    private ItemStack createDisplayItem(Player player, ServerShopItem shopItem) {
        ItemStack display = shopItem.getDisplayItem();
        ItemMeta meta = display.getItemMeta();
        List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();

        lore.add(Component.text(""));
        if (shopItem.canBuy()) {
            lore.add(Component.text("§a▶ 左键购买 §7| §e"
                    + String.format("%.2f", shopItem.getBuyPrice()) + " ⛃"));
        } else {
            lore.add(Component.text("§8▶ 不可购买"));
        }
        if (shopItem.canSell()) {
            lore.add(Component.text("§c▶ 右键回收 §7| §e"
                    + String.format("%.2f", shopItem.getSellPrice()) + " ⛃"));
        } else {
            lore.add(Component.text("§8▶ 不可回收"));
        }

        if (player.hasPermission("bailingdi.admin")) {
            lore.add(Component.text(""));
            lore.add(Component.text("§d◇ Shift+右键 = §c下架商品"));
        }

        meta.lore(lore);
        display.setItemMeta(meta);
        return display;
    }

    private ItemStack navBtn(Material mat, String name) {
        ItemStack btn = new ItemStack(mat);
        ItemMeta meta = btn.getItemMeta();
        meta.displayName(Component.text(name).decoration(TextDecoration.ITALIC, false));
        btn.setItemMeta(meta);
        return btn;
    }

    private ItemStack infoBtn(Player player) {
        ItemStack btn = new ItemStack(Material.PAPER);
        ItemMeta meta = btn.getItemMeta();
        meta.displayName(Component.text("§e📋 商店信息").decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("§7官方无限供应商店"),
                Component.text("§7你的余额: §f" + economyManager.formatBalance(economyManager.getBalance(player))),
                Component.text(""),
                Component.text("§a左键 = 购买 §7| §c右键 = 回收")
        ));
        btn.setItemMeta(meta);
        return btn;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        String title = event.getView().title().toString();
        if (!title.contains("BaiLingDi233 官方商店")) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        event.setCancelled(true);
        int slot = event.getSlot();
        int page = pages.getOrDefault(player.getUniqueId(), 0);
        List<ServerShopItem> all = shopManager.getAllItems();

        if (slot == 45) { openPage(player, page - 1); return; }
        if (slot == 53) { openPage(player, page + 1); return; }
        if (slot == 46) { player.closeInventory(); return; }
        if (slot == 49) {
            player.sendMessage("§e💰 余额: " + economyManager.formatBalance(economyManager.getBalance(player)));
            return;
        }

        if (slot >= 0 && slot < ITEMS_PER_PAGE) {
            int idx = page * ITEMS_PER_PAGE + slot;
            if (idx >= all.size()) return;
            ServerShopItem shopItem = all.get(idx);

            // Shift+右键 = OP下架
            if (event.getClick().isShiftClick() && event.getClick().isRightClick()
                    && player.hasPermission("bailingdi.admin")) {
                shopManager.removeItem(shopItem.getId());
                player.sendMessage("§d🛡 已下架 §f" + getItemName(shopItem.getDisplayItem()));
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                openPage(player, page);
                return;
            }

            // 左键 = 购买
            if (event.getClick().isLeftClick() && shopItem.canBuy()) {
                double bal = economyManager.getBalance(player);
                if (bal < shopItem.getBuyPrice()) {
                    player.sendMessage("§c❌ 余额不足! 需要 §6"
                            + economyManager.formatBalance(shopItem.getBuyPrice())
                            + " §c，你有 §6" + economyManager.formatBalance(bal));
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
                    return;
                }
                economyManager.withdraw(player, shopItem.getBuyPrice());
                ItemStack give = shopItem.getDisplayItem();
                give.setAmount(1);
                player.getInventory().addItem(give).forEach((k, v) ->
                        player.getWorld().dropItem(player.getLocation(), v));
                player.sendMessage("§a✅ 购买了 §f" + getItemName(shopItem.getDisplayItem())
                        + " §a花费 §6" + economyManager.formatBalance(shopItem.getBuyPrice()));
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
                return;
            }

            // 右键 = 回收
            if (event.getClick().isRightClick() && shopItem.canSell() && !event.getClick().isShiftClick()) {
                ItemStack target = shopItem.getDisplayItem();
                if (!removeOneFromInventory(player, target)) {
                    player.sendMessage("§c❌ 背包中没有 §f" + getItemName(target) + " §c可回收!");
                    player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
                    return;
                }
                economyManager.addBalance(player, shopItem.getSellPrice());
                player.sendMessage("§a✅ 回收了 §f" + getItemName(target)
                        + " §a获得 §6" + economyManager.formatBalance(shopItem.getSellPrice()));
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
                return;
            }
        }
    }

    /** 从玩家背包移除一个匹配物品 */
    private boolean removeOneFromInventory(Player player, ItemStack target) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.isSimilar(target) && item.getAmount() >= 1) {
                item.setAmount(item.getAmount() - 1);
                return true;
            }
        }
        return false;
    }

    private String getItemName(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return item.getItemMeta().displayName().toString();
        }
        return item.getType().name().toLowerCase().replace("_", " ");
    }
}
