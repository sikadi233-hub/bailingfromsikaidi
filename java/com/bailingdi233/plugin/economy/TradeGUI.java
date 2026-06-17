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
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class TradeGUI implements Listener {

    private final BaiLingDi233 plugin;
    private final EconomyManager economyManager;
    private final Map<UUID, Double> pendingPrices = new HashMap<>();
    private final Set<UUID> waitingForPriceInput = new HashSet<>();
    private final Set<UUID> closedNormally = new HashSet<>(); // 防止重复返还

    public TradeGUI(BaiLingDi233 plugin, EconomyManager economyManager) {
        this.plugin = plugin;
        this.economyManager = economyManager;
    }

    public void open(Player player) {
        closedNormally.remove(player.getUniqueId());

        Inventory inv = Bukkit.createInventory(null, 54,
                Component.text("§8⬆ 上架物品 - 拖入物品 | 右键金币输入价格"));

        ItemStack glass = glassPane();
        for (int i = 0; i < 9; i++) inv.setItem(i, glass);
        for (int i = 45; i < 54; i++) inv.setItem(i, glass);
        inv.setItem(9, glass); inv.setItem(17, glass);
        inv.setItem(18, glass); inv.setItem(26, glass);
        inv.setItem(27, glass); inv.setItem(35, glass);
        inv.setItem(36, glass); inv.setItem(44, glass);

        double price = pendingPrices.getOrDefault(player.getUniqueId(), 1.0);
        inv.setItem(47, priceBtn(-10, "§c-10"));
        inv.setItem(48, priceBtn(-1, "§e-1"));
        inv.setItem(49, priceDisplay(price));
        inv.setItem(50, priceBtn(1, "§a+1"));
        inv.setItem(51, priceBtn(10, "§a+10"));
        inv.setItem(52, confirmBtn());
        inv.setItem(53, cancelBtn());

        player.openInventory(inv);
    }

    // ============ GUI 物品 ============

    private ItemStack glassPane() {
        ItemStack g = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta m = g.getItemMeta();
        m.displayName(Component.text(" "));
        g.setItemMeta(m);
        return g;
    }

    private ItemStack priceBtn(double change, String label) {
        ItemStack btn = new ItemStack(change < 0 ? Material.RED_WOOL : Material.GREEN_WOOL);
        ItemMeta m = btn.getItemMeta();
        m.displayName(Component.text(label).decoration(TextDecoration.ITALIC, false));
        btn.setItemMeta(m);
        return btn;
    }

    private ItemStack priceDisplay(double price) {
        ItemStack d = new ItemStack(Material.GOLD_INGOT);
        ItemMeta m = d.getItemMeta();
        m.displayName(Component.text("§6§l当前单价: §e" + String.format("%.2f", price) + " ⛃")
                .decoration(TextDecoration.ITALIC, false));
        m.lore(List.of(
                Component.text("§7◄ 左右羊毛按钮调价 ►"),
                Component.text("§d右键此金币 §7→ 聊天栏精确输入价格")
        ));
        d.setItemMeta(m);
        return d;
    }

    private ItemStack confirmBtn() {
        ItemStack btn = new ItemStack(Material.LIME_WOOL);
        ItemMeta m = btn.getItemMeta();
        m.displayName(Component.text("§a§l✔ 确认上架").decoration(TextDecoration.ITALIC, false));
        m.lore(List.of(Component.text("§7点击后物品进入市场")));
        btn.setItemMeta(m);
        return btn;
    }

    private ItemStack cancelBtn() {
        ItemStack btn = new ItemStack(Material.RED_WOOL);
        ItemMeta m = btn.getItemMeta();
        m.displayName(Component.text("§c§l✘ 取消并返还物品").decoration(TextDecoration.ITALIC, false));
        btn.setItemMeta(m);
        return btn;
    }

    // ============ 点击事件 ============
    @EventHandler
    public void onClick(InventoryClickEvent event) {
        String title = event.getView().title().toString();
        if (!title.contains("上架物品")) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        // ★ 完全禁止所有快捷操作
        switch (event.getAction()) {
            case MOVE_TO_OTHER_INVENTORY:
            case COLLECT_TO_CURSOR:
            case HOTBAR_SWAP:
            case HOTBAR_MOVE_AND_READD:
            case UNKNOWN:
                event.setCancelled(true);
                return;
        }

        int rawSlot = event.getRawSlot();
        int topSize = event.getView().getTopInventory().getSize();

        // 玩家背包：允许拖拽
        if (rawSlot >= topSize) {
            event.setCancelled(false);
            return;
        }

        // 顶栏 GUI
        int slot = rawSlot;
        double price = pendingPrices.getOrDefault(player.getUniqueId(), 1.0);

        // 物品区：只允许放物品、不允许取走
        if (isItemSlot(slot)) {
            // 如果光标有物品（正在放入）→ 放行
            // 如果点击顶栏物品且光标为空（正在取出）→ 也放行（允许拖回背包）
            event.setCancelled(false);
            return;
        }
        // 非物品区（按钮、边框等）：完全禁止
        event.setCancelled(true);
        // —— 金币 (49)：左键取消 | 右键输入 ——
        if (slot == 49) {
            event.setCancelled(true);
            if (event.getClick().isRightClick()) {
                player.closeInventory();
                waitingForPriceInput.add(player.getUniqueId());
                player.sendMessage("§e💰 请在聊天栏输入价格（如 §f99.5§e），输入 §fcancel §e取消");
                player.sendMessage("§7当前价格: §f" + String.format("%.2f", price));
            } else {
                player.sendMessage("§e当前单价: §6" + String.format("%.2f", price)
                        + " §e⛃  |  §d右键金币输入价格");
            }
            return;
        }

        // —— 物品区：放行拖拽 ——
        if (isItemSlot(slot)) {
            event.setCancelled(false);
            return;
        }

        // —— 确认 (52) ——
        if (slot == 52) {
            event.setCancelled(true);
            confirmListing(player, event.getInventory());
            return;
        }

        // —— 取消 (53) ——
        if (slot == 53) {
            event.setCancelled(true);
            closedNormally.add(player.getUniqueId()); // 标记正常关闭，onClose 不再返还
            returnItems(player, event.getInventory());
            player.closeInventory();
            return;
        }

        // —— 其他（边框等）——
        event.setCancelled(true);
    }

    private void adjustPrice(Player player, InventoryClickEvent event, double current, double delta) {
        event.setCancelled(true);
        double newP = Math.max(0.01, Math.min(999999.99, current + delta));
        pendingPrices.put(player.getUniqueId(), newP);
        event.getInventory().setItem(49, priceDisplay(newP));
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1.5f);
    }

    private boolean isItemSlot(int slot) {
        int col = slot % 9;
        int row = slot / 9;
        return (row >= 1 && row <= 4) && (col >= 1 && col <= 7);
    }

    // ============ 聊天栏输入价格 ============

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!waitingForPriceInput.contains(player.getUniqueId())) return;

        event.setCancelled(true);
        String msg = event.getMessage().trim();
        waitingForPriceInput.remove(player.getUniqueId());

        if (msg.equalsIgnoreCase("cancel")) {
            player.sendMessage("§7已取消价格输入");
            return;
        }

        try {
            double p = Double.parseDouble(msg);
            if (p < 0.01) { player.sendMessage("§c价格不能低于 0.01!"); return; }
            if (p > 999999.99) { player.sendMessage("§c价格不能超过 999999.99!"); return; }
            pendingPrices.put(player.getUniqueId(), p);
            player.sendMessage(Component.text("§a✅ 价格已设为: §e" + String.format("%.2f", p) + " ⛃"));
            player.sendMessage(
                    Component.text("§7重新打开 ")
                            .append(Component.text("/bld trade")
                                    .clickEvent(net.kyori.adventure.text.event.ClickEvent.suggestCommand("/bld trade")))
                            .append(Component.text(" §7继续上架"))
            );

        } catch (NumberFormatException e) {
            player.sendMessage("§c请输入有效数字! (如 10.5)");
        }
    }

    // ============ 确认上架 ============

    private void confirmListing(Player player, Inventory inv) {
        double price = pendingPrices.getOrDefault(player.getUniqueId(), 1.0);
        int count = 0;
        double totalDeposit = 0;

        // 先统计
        for (int row = 1; row <= 4; row++) {
            for (int col = 1; col <= 7; col++) {
                int slot = row * 9 + col;
                ItemStack item = inv.getItem(slot);
                if (item == null || item.getType().isAir()) continue;
                if (isGuiElement(item)) continue;
                if (isBannedItem(item)) {
                    player.sendMessage("§c❌ 禁止上架: " + getItemDisplay(item) + " (该物品不可交易)");
                    return;
                }
                count++;
            }
        }

        if (count == 0) {
            player.sendMessage("§c❌ 请先放入要出售的物品!");
            return;
        }

        double depositPer = economyManager.calculateDeposit(price);
        totalDeposit = depositPer * count;

        double bal = economyManager.getBalance(player);
        if (bal < totalDeposit) {
            player.sendMessage("§c❌ 余额不足! 需要押金: " + economyManager.formatBalance(totalDeposit)
                    + " (售价" + plugin.getConfig().getDouble("economy.listing-deposit-percent", 10) + "%)");
            player.sendMessage("§7  你的余额: " + economyManager.formatBalance(bal));
            return;
        }

        economyManager.withdraw(player, totalDeposit);

        int listed = 0;
        for (int row = 1; row <= 4; row++) {
            for (int col = 1; col <= 7; col++) {
                int slot = row * 9 + col;
                ItemStack item = inv.getItem(slot);
                if (item == null || item.getType().isAir()) continue;
                if (isGuiElement(item)) continue;

                economyManager.listItem(player, item, price, depositPer);
                inv.setItem(slot, null);
                listed++;
            }
        }

        closedNormally.add(player.getUniqueId());
        player.sendMessage("§a✅ 成功上架 §e" + listed + " §a件商品!  单价: §6"
                + economyManager.formatBalance(price));
        player.sendMessage("§7  押金: §f" + economyManager.formatBalance(totalDeposit) + " §7(售出后返还)");
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);

        pendingPrices.remove(player.getUniqueId());
        player.closeInventory();
    }

    private boolean isGuiElement(ItemStack item) {
        Material t = item.getType();
        return t == Material.GRAY_STAINED_GLASS_PANE
                || t == Material.RED_WOOL
                || t == Material.GREEN_WOOL
                || t == Material.LIME_WOOL
                || t == Material.GOLD_INGOT;
    }

    /** 禁止上架选区工具等 */
    private boolean isBannedItem(ItemStack item) {
        if (item.getType() != Material.GOLDEN_HOE) return false;
        if (!item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta.displayName() == null) return false;
        return meta.displayName().toString().contains("选区工具");
    }

    private String getItemDisplay(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            return item.getItemMeta().displayName().toString();
        }
        return item.getType().name().toLowerCase().replace("_", " ");
    }

    // ============ 关闭 ============

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getView().title().toString().contains("上架物品"))) return;
        Player player = (Player) event.getPlayer();

        // 已通过确认/取消正常关闭 → 不重复返还
        if (closedNormally.remove(player.getUniqueId())) return;

        // 异常关闭（ESC等）→ 返还物品
        returnItems(player, event.getInventory());
    }

    private void returnItems(Player player, Inventory inv) {
        for (int row = 1; row <= 4; row++) {
            for (int col = 1; col <= 7; col++) {
                int slot = row * 9 + col;
                ItemStack item = inv.getItem(slot);
                if (item == null || item.getType().isAir()) continue;
                if (isGuiElement(item)) continue;

                inv.setItem(slot, null); // ★ 清空格子防止重复返还

                HashMap<Integer, ItemStack> leftover = player.getInventory().addItem(item);
                for (ItemStack overflow : leftover.values()) {
                    player.getWorld().dropItem(player.getLocation(), overflow);
                }
            }
        }
    }
}
