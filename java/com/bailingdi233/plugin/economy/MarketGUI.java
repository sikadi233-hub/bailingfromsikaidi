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

public class MarketGUI implements Listener {

    private final BaiLingDi233 plugin;
    private final EconomyManager economyManager;
    private final Map<UUID, Integer> playerPages = new HashMap<>();
    private static final int ITEMS_PER_PAGE = 36;

    public MarketGUI(BaiLingDi233 plugin, EconomyManager economyManager) {
        this.plugin = plugin;
        this.economyManager = economyManager;
    }

    public void open(Player player) {
        openPage(player, 0);
    }

    public void openPage(Player player, int page) {
        List<MarketItem> allItems = economyManager.getAllMarketItems();
        int totalPages = Math.max(1, (int) Math.ceil((double) allItems.size() / ITEMS_PER_PAGE));
        if (page < 0) page = 0;
        if (page >= totalPages) page = totalPages - 1;
        playerPages.put(player.getUniqueId(), page);

        Inventory inv = Bukkit.createInventory(null, 54,
                Component.text("§6🏪  BaiLingDi233 市场 - 第" + (page + 1) + "/" + totalPages + " 页"));

        int startIndex = page * ITEMS_PER_PAGE;
        for (int i = 0; i < ITEMS_PER_PAGE; i++) {
            int itemIndex = startIndex + i;
            if (itemIndex >= allItems.size()) break;
            inv.setItem(i, createMarketDisplayItem(player, allItems.get(itemIndex)));
        }

        if (page > 0) inv.setItem(45, navBtn(Material.ARROW, "§a◀ 上一页"));
        if (page < totalPages - 1) inv.setItem(53, navBtn(Material.ARROW, "§a下一页 ▶"));
        inv.setItem(49, infoBtn(player, allItems.size()));
        inv.setItem(46, navBtn(Material.BARRIER, "§c关闭"));

        player.openInventory(inv);
    }

    private ItemStack createMarketDisplayItem(Player viewer, MarketItem marketItem) {
        ItemStack display = marketItem.getItem();
        ItemMeta meta = display.getItemMeta();
        List<Component> lore = meta.hasLore() ? new ArrayList<>(meta.lore()) : new ArrayList<>();

        lore.add(Component.text(""));
        lore.add(Component.text("§6💰 价格: §e" + String.format("%.2f", marketItem.getPrice()) + " ⛃"));
        lore.add(Component.text("§7卖家: " + marketItem.getSellerName()));

        // 自己的物品提示可以下架
        if (viewer.getUniqueId().equals(marketItem.getSellerUUID())
                || viewer.hasPermission("bailingdi.admin")) {
            lore.add(Component.text(""));
            if (viewer.getUniqueId().equals(marketItem.getSellerUUID())) {
                lore.add(Component.text("§c◇ 中键 §7= 下架 §c(押金不退还)"));
            }
            if (viewer.hasPermission("bailingdi.admin")
                    && !viewer.getUniqueId().equals(marketItem.getSellerUUID())) {
                lore.add(Component.text("§d◇ 中键 §7= OP下架 §d(退还押金)"));
            }
        } else {
            lore.add(Component.text(""));
            lore.add(Component.text("§a▶ 点击购买!").decoration(TextDecoration.ITALIC, false));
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

    private ItemStack infoBtn(Player player, int total) {
        ItemStack btn = new ItemStack(Material.PAPER);
        ItemMeta meta = btn.getItemMeta();
        meta.displayName(Component.text("§e📋 市场信息").decoration(TextDecoration.ITALIC, false));

        meta.lore(List.of(
                Component.text("§7商品总数: §f" + total + " 件"),
                Component.text("§7你的余额: §f"
                        + economyManager.formatBalance(economyManager.getBalance(player))),
                Component.text(""),
                Component.text("§7Shift+右键自己物品 → 下架"),
                Component.text("§7右键金币 → 聊天栏输价格")
        ));
        btn.setItemMeta(meta);
        return btn;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().title().toString().contains("BaiLingDi233 市场"))) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        // 完全禁止所有快捷操作
        switch (event.getAction()) {
            case MOVE_TO_OTHER_INVENTORY:
            case COLLECT_TO_CURSOR:
            case HOTBAR_SWAP:
            case UNKNOWN:
                event.setCancelled(true);
                return;
        }

        // 玩家背包 → 放行普通操作
        int rawSlot = event.getRawSlot();
        int topSize = event.getView().getTopInventory().getSize();
        if (rawSlot >= topSize) {
            event.setCancelled(false);
            return;
        }

        // 顶栏：完全禁止拖走任何物品
        event.setCancelled(true);
        int slot = rawSlot;
        int page = playerPages.getOrDefault(player.getUniqueId(), 0);
        List<MarketItem> allItems = economyManager.getAllMarketItems();

        // 导航
        if (slot == 45) { openPage(player, page - 1); return; }
        if (slot == 53) { openPage(player, page + 1); return; }
        if (slot == 46) { player.closeInventory(); return; }

        // 信息按钮
        if (slot == 49) {
            player.sendMessage("§e💰 余额: "
                    + economyManager.formatBalance(economyManager.getBalance(player)));
            player.sendMessage(
                    Component.text("§7上架物品: ")
                            .append(Component.text("/bld trade")
                                    .clickEvent(net.kyori.adventure.text.event.ClickEvent
                                            .suggestCommand("/bld trade")))
            );
            return;
        }

        // 商品区
        if (slot >= 0 && slot < ITEMS_PER_PAGE) {
            int idx = page * ITEMS_PER_PAGE + slot;
            if (idx >= allItems.size()) return;
            MarketItem item = allItems.get(idx);

            // ===== 中键 = 下架 =====
            if (event.getClick() == org.bukkit.event.inventory.ClickType.MIDDLE) {
                boolean isOwner = player.getUniqueId().equals(item.getSellerUUID());
                boolean isOp = player.hasPermission("bailingdi.admin");

                if (isOwner) {
                    // 自己下架：不退还押金
                    economyManager.removeItem(item.getId());
                    player.getInventory().addItem(item.getItem()).forEach((k, v) ->
                            player.getWorld().dropItem(player.getLocation(), v));
                    player.sendMessage("§e📦 已下架 §f" + getItemName(item.getItem())
                            + " §e(押金 §c不退还§e)");
                    player.playSound(player.getLocation(),
                            Sound.BLOCK_NOTE_BLOCK_PLING, 1f, 0.8f);
                    openPage(player, page);
                    return;
                }

                if (isOp && !isOwner) {
                    // OP下架：退还押金给卖家
                    economyManager.removeItem(item.getId());
                    // 退还物品给卖家(在线)或掉落
                    Player seller = Bukkit.getPlayer(item.getSellerUUID());
                    if (seller != null && seller.isOnline()) {
                        seller.getInventory().addItem(item.getItem()).forEach((k, v) ->
                                seller.getWorld().dropItem(seller.getLocation(), v));
                        economyManager.addBalance(seller, item.getDeposit());
                        seller.sendMessage("§d🛡 管理员下架了你的 §f"
                                + getItemName(item.getItem())
                                + " §d，押金 §a"
                                + economyManager.formatBalance(item.getDeposit())
                                + " §d已退还");
                    } else {
                        // ★ 修复：离线卖家，用 UUID 退还押金 ★
                        economyManager.addBalanceByUUID(
                                item.getSellerUUID(),
                                item.getDeposit());
                    }
                    player.sendMessage("§d🛡 已下架 §f" + getItemName(item.getItem())
                            + " §d(卖家: " + item.getSellerName() + "，押金已退还)");
                    player.playSound(player.getLocation(),
                            Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
                    openPage(player, page);
                    return;
                }
            }

            // ===== 自己不能买自己的 =====
            if (item.getSellerUUID().equals(player.getUniqueId())) {
                player.sendMessage("§e提示: Shift+右键可下架 (押金不退还)");
                player.playSound(player.getLocation(),
                        Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
                return;
            }

            // ===== 普通购买 =====
            double balance = economyManager.getBalance(player);
            if (balance < item.getPrice()) {
                player.sendMessage("§c❌ 余额不足! 需要 "
                        + economyManager.formatBalance(item.getPrice())
                        + "，你有 " + economyManager.formatBalance(balance));
                player.playSound(player.getLocation(),
                        Sound.BLOCK_NOTE_BLOCK_BASS, 1f, 0.5f);
                return;
            }

            economyManager.withdraw(player, item.getPrice());

            // 给卖家钱 + 退还押金
            Player seller = Bukkit.getPlayer(item.getSellerUUID());
            if (seller != null && seller.isOnline()) {
                economyManager.addBalance(seller, item.getPrice() + item.getDeposit());
                seller.sendMessage("§a💰 " + player.getName() + " 购买了你的 §f"
                        + getItemName(item.getItem()) + "§a! 获得 §6"
                        + economyManager.formatBalance(item.getPrice())
                        + " §a(押金 §e"
                        + economyManager.formatBalance(item.getDeposit())
                        + " §a已退还)");
            } else {
                // ★ 修复：离线卖家，用 UUID 发放货款+退还押金 ★
                economyManager.addBalanceByUUID(
                        item.getSellerUUID(),
                        item.getPrice() + item.getDeposit());
            }

            player.getInventory().addItem(item.getItem()).forEach((k, v) ->
                    player.getWorld().dropItem(player.getLocation(), v));
            economyManager.removeItem(item.getId());

            player.sendMessage("§a✅ 成功购买! 花费 "
                    + economyManager.formatBalance(item.getPrice()));
            player.playSound(player.getLocation(),
                    Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
            openPage(player, page);
        }
    }

    private String getItemName(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            try {
                return meta.displayName().toString();
            } catch (Exception ignored) {}
        }
        return item.getType().name().toLowerCase().replace("_", " ");
    }
}
