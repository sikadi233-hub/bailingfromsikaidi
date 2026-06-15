package com.bailingdi233.plugin.economy;

import com.bailingdi233.plugin.BaiLingDi233;
import com.bailingdi233.plugin.MainMenuGUI;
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

import java.text.SimpleDateFormat;
import java.util.*;

public class ServerShopGUI implements Listener {

    private final BaiLingDi233 plugin;
    private final EconomyManager economyManager;
    private final ServerShopManager shopManager;
    private final Map<UUID, Integer> pages = new HashMap<>();
    private final Map<UUID, String> viewMode = new HashMap<>();
    private static final int ITEMS_PER_PAGE = 36;

    public ServerShopGUI(BaiLingDi233 plugin, EconomyManager economyManager, ServerShopManager shopManager) {
        this.plugin = plugin;
        this.economyManager = economyManager;
        this.shopManager = shopManager;
    }

    // ==================== 商店子菜单 ====================
    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27,
                Component.text("§5§l✦ 官方商店"));

        inv.setItem(11, item(Material.EMERALD, "§a💰 购买",
                "§7从官方商店购买物品",
                "§a▶ 点击浏览"));
        inv.setItem(13, item(Material.GOLD_INGOT, "§e🛒 回收",
                "§7将物品回收给官方商店",
                "§a▶ 点击浏览"));
        inv.setItem(26, item(Material.BARRIER, "§c↩ 返回主菜单"));

        player.openInventory(inv);
    }

    // ==================== 购买视图 ====================
    private void openBuy(Player player, int page) {
        openPaginatedView(player, page, shopManager.getBuyableItems(),
                "💰购买", "buy");
    }

    // ==================== 回收视图 ====================
    private void openSell(Player player, int page) {
        openPaginatedView(player, page, shopManager.getSellableItems(),
                "🛒回收", "sell");
    }

    // ==================== 通用分页视图 ====================
    private void openPaginatedView(Player player, int page, List<ServerShopItem> items,
                                   String label, String mode) {
        int total = Math.max(1, (int) Math.ceil((double) items.size() / ITEMS_PER_PAGE));
        if (page < 0) page = 0;
        if (page >= total) page = total - 1;
        pages.put(player.getUniqueId(), page);
        viewMode.put(player.getUniqueId(), mode);

        Inventory inv = Bukkit.createInventory(null, 54,
                Component.text("§5§l✦ 官方商店-" + label + "-第" + (page + 1) + "/" + total + "页"));

        int start = page * ITEMS_PER_PAGE;
        for (int i = 0; i < ITEMS_PER_PAGE; i++) {
            int idx = start + i;
            if (idx >= items.size()) break;
            inv.setItem(i, createDisplayItem(player, items.get(idx)));
        }

        if (page > 0) inv.setItem(45, navBtn(Material.ARROW, "§a◀ 上一页"));
        if (page < total - 1) inv.setItem(53, navBtn(Material.ARROW, "§a下一页 ▶"));
        inv.setItem(49, infoBtn(player, items.size(), mode));
        inv.setItem(46, navBtn(Material.BARRIER, "§c↩ 返回商店"));

        player.openInventory(inv);
    }

    // ==================== 展示物品 ====================
    private ItemStack createDisplayItem(Player player, ServerShopItem shopItem) {
        ItemStack display = shopItem.getDisplayItem();
        ItemMeta meta = display.getItemMeta();
        List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();

        lore.add(Component.text(""));

        if (shopItem.canBuy()) {
            lore.add(Component.text("§a◀ 左键买x1   §aShift+左键买x64"));
            lore.add(Component.text("§7  单价: §e" + String.format("%.2f", shopItem.getBuyPrice()) + " ⛃"));
        } else {
            lore.add(Component.text("§8▶ 不可购买"));
        }
        if (shopItem.canSell()) {
            lore.add(Component.text("§c▶ 右键卖x1   §cShift+右键卖x64"));
            lore.add(Component.text("§7  单价: §e" + String.format("%.2f", shopItem.getSellPrice()) + " ⛃"));
        } else {
            lore.add(Component.text("§8▶ 不可回收"));
        }

        String time = new SimpleDateFormat("MM-dd HH:mm").format(new Date(shopItem.getCreatedTime()));
        lore.add(Component.text("§7上架: §f" + time));

        if (player.hasPermission("bailingdi.admin")) {
            lore.add(Component.text(""));
            lore.add(Component.text("§d◇ 中键点击 = §c下架"));
        }

        meta.lore(lore);
        display.setItemMeta(meta);
        return display;
    }

    // ==================== 工具物品 ====================
    private ItemStack item(Material mat, String name, String... loreLines) {
        ItemStack i = new ItemStack(mat);
        ItemMeta m = i.getItemMeta();
        m.displayName(Component.text(name).decoration(TextDecoration.ITALIC, false));
        List<Component> l = new ArrayList<>();
        for (String s : loreLines) l.add(Component.text(s));
        m.lore(l);
        i.setItemMeta(m);
        return i;
    }

    private ItemStack navBtn(Material mat, String name) {
        ItemStack btn = new ItemStack(mat);
        ItemMeta meta = btn.getItemMeta();
        meta.displayName(Component.text(name).decoration(TextDecoration.ITALIC, false));
        btn.setItemMeta(meta);
        return btn;
    }

    private ItemStack infoBtn(Player player, int total, String mode) {
        ItemStack btn = new ItemStack(Material.PAPER);
        ItemMeta meta = btn.getItemMeta();
        String ml = mode.equals("buy") ? "购买" : "回收";
        meta.displayName(Component.text("§e📋 商店信息").decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("§7当前模式: §f" + ml),
                Component.text("§7商品: §f" + total + " 件"),
                Component.text("§7余额: §f" + economyManager.formatBalance(economyManager.getBalance(player))),
                Component.text(""),
                Component.text("§7按上架时间排序 (最新优先)")
        ));
        btn.setItemMeta(meta);
        return btn;
    }

    // ==================== 购买/回收逻辑 ====================
    private void buyItem(Player player, ServerShopItem shopItem, int amount) {
        double bal = economyManager.getBalance(player);
        int maxAffordable = (int) (bal / shopItem.getBuyPrice());
        if (maxAffordable <= 0) {
            player.sendMessage("§c❌ 余额不足! 单价 §6"
                    + economyManager.formatBalance(shopItem.getBuyPrice())
                    + " §c，你有 §6" + economyManager.formatBalance(bal));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
            return;
        }
        int actual = Math.min(amount, maxAffordable);
        economyManager.withdraw(player, shopItem.getBuyPrice() * actual);

        ItemStack give = shopItem.getDisplayItem();
        give.setAmount(actual);
        player.getInventory().addItem(give).forEach((k, v) ->
                player.getWorld().dropItem(player.getLocation(), v));

        player.sendMessage("§a✅ 购买了 §f" + getItemName(shopItem.getDisplayItem())
                + " §fx" + actual + " §a花费 §6"
                + economyManager.formatBalance(shopItem.getBuyPrice() * actual));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
    }

    private void sellItem(Player player, ServerShopItem shopItem, int amount) {
        ItemStack target = shopItem.getDisplayItem();
        int owned = countInInventory(player, target);
        if (owned <= 0) {
            player.sendMessage("§c❌ 背包中没有 §f" + getItemName(target) + " §c可回收!");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
            return;
        }
        int actual = Math.min(amount, owned);
        removeFromInventory(player, target, actual);
        economyManager.addBalance(player, shopItem.getSellPrice() * actual);

        player.sendMessage("§a✅ 回收了 §f" + getItemName(target)
                + " §fx" + actual + " §a获得 §6"
                + economyManager.formatBalance(shopItem.getSellPrice() * actual));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
    }

    private int countInInventory(Player player, ItemStack target) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents())
            if (item != null && item.isSimilar(target)) count += item.getAmount();
        return count;
    }

    private void removeFromInventory(Player player, ItemStack target, int amount) {
        int remaining = amount;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || !item.isSimilar(target)) continue;
            int take = Math.min(remaining, item.getAmount());
            item.setAmount(item.getAmount() - take);
            remaining -= take;
            if (remaining <= 0) break;
        }
    }

    private String getItemName(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName())
            return item.getItemMeta().displayName().toString();
        return item.getType().name().toLowerCase().replace("_", " ");
    }

    // ==================== 点击事件 ====================
    @EventHandler
    public void onClick(InventoryClickEvent event) {
        // ★ toString() 去掉了颜色码，只用纯文本匹配
        String title = event.getView().title().toString();
        if (!title.contains("官方商店")) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        int rawSlot = event.getRawSlot();
        int topSize = event.getView().getTopInventory().getSize();
        if (rawSlot >= topSize) { event.setCancelled(false); return; }
        event.setCancelled(true);
        int slot = rawSlot;
        int page = pages.getOrDefault(player.getUniqueId(), 0);

        // ★ 区分：子菜单不包含"购买"/"回收"，分页视图会包含
        boolean isSubMenu = !title.contains("购买") && !title.contains("回收");
        boolean isBuyView = title.contains("购买");

        // ===== 子菜单点击 =====
        if (isSubMenu) {
            switch (slot) {
                case 11 -> openBuy(player, 0);
                case 13 -> openSell(player, 0);
                case 26 -> {
                    player.closeInventory();
                    new MainMenuGUI(plugin, plugin.getHomeBridge()).open(player);
                }
            }
            return;
        }

        // ===== 分页视图 =====
        if (slot == 45) {
            if (isBuyView) openBuy(player, page - 1); else openSell(player, page - 1);
            return;
        }
        if (slot == 53) {
            if (isBuyView) openBuy(player, page + 1); else openSell(player, page + 1);
            return;
        }
        if (slot == 46) { open(player); return; } // ← 返回商店子菜单
        if (slot == 49) {
            player.sendMessage("§e💲 余额: " + economyManager.formatBalance(economyManager.getBalance(player)));
            return;
        }

        // ===== 商品区 =====
        if (slot >= 0 && slot < ITEMS_PER_PAGE) {
            List<ServerShopItem> items = isBuyView
                    ? shopManager.getBuyableItems() : shopManager.getSellableItems();
            int idx = page * ITEMS_PER_PAGE + slot;
            if (idx >= items.size()) return;
            ServerShopItem si = items.get(idx);

            // OP中键下架
            if (event.getClick() == org.bukkit.event.inventory.ClickType.MIDDLE
                    && player.hasPermission("bailingdi.admin")) {
                shopManager.removeItem(si.getId());
                player.sendMessage("§d👑 已下架 §f" + getItemName(si.getDisplayItem()));
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                if (isBuyView) openBuy(player, page); else openSell(player, page);
                return;
            }

            boolean left = event.getClick().isLeftClick();
            boolean right = event.getClick().isRightClick();
            boolean shift = event.getClick().isShiftClick();
            int stack = si.getDisplayItem().getMaxStackSize();

            // 购买
            if (left && !shift && si.canBuy()) { buyItem(player, si, 1); return; }
            if (left && shift && si.canBuy()) { buyItem(player, si, stack); return; }

            // 回收
            if (right && !shift && si.canSell()) { sellItem(player, si, 1); return; }
            if (right && shift && si.canSell()) { sellItem(player, si, stack); return; }
        }
    }
}
