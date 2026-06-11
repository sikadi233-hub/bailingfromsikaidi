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

        if (player.hasPermission("bailingdi.admin")) {
            lore.add(Component.text(""));
            lore.add(Component.text("§d◇ 中键点击 = §c下架"));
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
    /** 购买指定数量 */
    private void buyItem(Player player, ServerShopItem shopItem, int amount) {
        double totalCost = shopItem.getBuyPrice() * amount;
        double bal = economyManager.getBalance(player);

        // 计算实际能买多少
        int maxAffordable = (int) (bal / shopItem.getBuyPrice());
        if (maxAffordable <= 0) {
            player.sendMessage("§c❌ 余额不足! 单价 §6"
                    + economyManager.formatBalance(shopItem.getBuyPrice())
                    + " §c，你有 §6" + economyManager.formatBalance(bal));
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
            return;
        }

        int actualAmount = Math.min(amount, maxAffordable);
        totalCost = shopItem.getBuyPrice() * actualAmount;

        economyManager.withdraw(player, totalCost);

        ItemStack give = shopItem.getDisplayItem();
        give.setAmount(actualAmount);
        player.getInventory().addItem(give).forEach((k, v) ->
                player.getWorld().dropItem(player.getLocation(), v));

        player.sendMessage("§a✅ 购买了 §f" + getItemName(shopItem.getDisplayItem())
                + " §fx" + actualAmount
                + " §a花费 §6" + economyManager.formatBalance(totalCost));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
    }

    /** 回收指定数量 */
    private void sellItem(Player player, ServerShopItem shopItem, int amount) {
        ItemStack target = shopItem.getDisplayItem();

        // 计算背包里有多少
        int owned = countInInventory(player, target);
        if (owned <= 0) {
            player.sendMessage("§c❌ 背包中没有 §f" + getItemName(target) + " §c可回收!");
            player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
            return;
        }

        int actualAmount = Math.min(amount, owned);
        double totalEarn = shopItem.getSellPrice() * actualAmount;

        removeFromInventory(player, target, actualAmount);
        economyManager.addBalance(player, totalEarn);

        player.sendMessage("§a✅ 回收了 §f" + getItemName(target)
                + " §fx" + actualAmount
                + " §a获得 §6" + economyManager.formatBalance(totalEarn));
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
    }

    /** 统计背包中匹配物品数量 */
    private int countInInventory(Player player, ItemStack target) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.isSimilar(target)) {
                count += item.getAmount();
            }
        }
        return count;
    }

    /** 从背包移除指定数量 */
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

        // ★ 玩家背包点击 → 放行，不拦截
        int rawSlot = event.getRawSlot();
        int topSize = event.getView().getTopInventory().getSize();
        if (rawSlot >= topSize) {
            event.setCancelled(false);
            return;
        }
        event.setCancelled(true);
        int slot = rawSlot;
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

            // OP下架：中键点击
            if (event.getClick() == org.bukkit.event.inventory.ClickType.MIDDLE
                    && player.hasPermission("bailingdi.admin")) {
                shopManager.removeItem(shopItem.getId());
                player.sendMessage("§d🛡 已下架 §f" + getItemName(shopItem.getDisplayItem()));
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                openPage(player, page);
                return;
            }

            // 左键 = 购买1个
            if (event.getClick().isLeftClick() && !event.getClick().isShiftClick() && shopItem.canBuy()) {
                buyItem(player, shopItem, 1);
                return;
            }

            // Shift+左键 = 购买1组
            if (event.getClick().isLeftClick() && event.getClick().isShiftClick() && shopItem.canBuy()) {
                buyItem(player, shopItem, shopItem.getDisplayItem().getMaxStackSize());
                return;
            }

            // 右键 = 回收1个
            if (event.getClick().isRightClick() && !event.getClick().isShiftClick() && shopItem.canSell()) {
                sellItem(player, shopItem, 1);
                return;
            }

            // Shift+右键 = 回收1组（所有人通用）
            if (event.getClick().isRightClick() && event.getClick().isShiftClick() && shopItem.canSell()) {
                sellItem(player, shopItem, shopItem.getDisplayItem().getMaxStackSize());
                return;
            }


            if (event.getClick().isRightClick() && event.getClick().isShiftClick() && shopItem.canSell()
                    && !player.hasPermission("bailingdi.admin")) {
                int stackSize = shopItem.getDisplayItem().getMaxStackSize();
                sellItem(player, shopItem, stackSize);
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
