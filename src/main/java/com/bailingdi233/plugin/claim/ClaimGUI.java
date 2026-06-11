package com.bailingdi233.plugin.claim;

import com.bailingdi233.plugin.BaiLingDi233;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;

public class ClaimGUI implements Listener {

    private final BaiLingDi233 plugin;
    private final ClaimManager claimManager;
    // 玩家正在查看详情的领地ID
    private final Map<UUID, UUID> viewingDetail = new HashMap<>();
    // 玩家正在管理信任的领地ID
    private final Map<UUID, UUID> viewingTrust = new HashMap<>();
    // 分页
    private final Map<UUID, Integer> mainPages = new HashMap<>();

    public ClaimGUI(BaiLingDi233 plugin, ClaimManager claimManager) {
        this.plugin = plugin;
        this.claimManager = claimManager;
    }

    // ==================== 主面板 ====================

    public void openMain(Player player) {
        openMainPage(player, 0);
    }

    private void openMainPage(Player player, int page) {
        List<ClaimData> claims = claimManager.getPlayerClaims(player);
        int total = Math.max(1, (int) Math.ceil(claims.size() / 28.0)); // 4行x7格
        if (page < 0) page = 0;
        if (page >= total) page = total - 1;
        mainPages.put(player.getUniqueId(), page);

        Inventory inv = Bukkit.createInventory(null, 54,
                Component.text("§a🏠 我的领地 §7(" + claims.size() + "个) - 第" + (page+1) + "/" + total + "页"));

        int start = page * 28;
        for (int i = 0; i < 28; i++) {
            int idx = start + i;
            if (idx >= claims.size()) break;
            ClaimData c = claims.get(idx);
            inv.setItem(i, createClaimIcon(player, c));
        }

        // 导航
        if (page > 0) inv.setItem(45, navBtn(Material.ARROW, "§a◀ 上一页"));
        if (page < total - 1) inv.setItem(53, navBtn(Material.ARROW, "§a下一页 ▶"));
        inv.setItem(49, navBtn(Material.PAPER, "§e📋 " + claims.size() + " 个领地 | 点击领地管理"));
        inv.setItem(46, navBtn(Material.BARRIER, "§c关闭"));

        player.openInventory(inv);
    }

    private ItemStack createClaimIcon(Player player, ClaimData c) {
        ItemStack icon = new ItemStack(Material.GRASS_BLOCK);
        ItemMeta meta = icon.getItemMeta();
        meta.displayName(Component.text("§f" + c.getName()).decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text(""),
                Component.text("§7世界: §f" + c.getWorldName()),
                Component.text("§7体积: §f" + String.format("%,d", c.getVolume()) + " 方块"),
                Component.text("§7信任: §f" + c.getTrustedPlayers().size() + " 人"),
                Component.text(""),
                Component.text("§a▶ 点击管理此领地")
        ));
        icon.setItemMeta(meta);
        return icon;
    }

    // ==================== 领地详情面板 ====================

    private void openDetail(Player player, ClaimData claim) {
        viewingDetail.put(player.getUniqueId(), claim.getId());

        Inventory inv = Bukkit.createInventory(null, 27,
                Component.text("§a🏠 管理: " + claim.getName()));

        // 0-2 行：信息展示
        ItemStack info = new ItemStack(Material.OAK_SIGN);
        ItemMeta infoMeta = info.getItemMeta();
        infoMeta.displayName(Component.text("§e📋 " + claim.getName()).decoration(TextDecoration.ITALIC, false));
        infoMeta.lore(List.of(
                Component.text(""),
                Component.text("§7世界: §f" + claim.getWorldName()),
                Component.text("§7坐标: §f" + claim.getMinX() + "~" + claim.getMaxX()
                        + ", " + claim.getMinZ() + "~" + claim.getMaxZ()),
                Component.text("§7体积: §f" + String.format("%,d", claim.getVolume()) + " 方块"),
                Component.text("§7信任玩家: §f" + claim.getTrustedPlayers().size() + " 人"),
                Component.text("§7创建时间: §f" + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm")
                        .format(new Date(claim.getCreatedTime())))
        ));
        info.setItemMeta(infoMeta);
        inv.setItem(4, info);

        // 操作按钮（第2行）
        inv.setItem(11, actionBtn(Material.ENDER_PEARL, "§a§l✦ 传送", List.of(
                Component.text("§7传送到领地中心")
        )));
        inv.setItem(13, actionBtn(Material.PLAYER_HEAD, "§e§l✦ 信任管理", List.of(
                Component.text("§7添加/移除信任玩家"),
                Component.text("§7当前信任: §f" + claim.getTrustedPlayers().size() + "人")
        )));
        inv.setItem(15, actionBtn(Material.TNT, "§c§l✦ 删除领地", List.of(
                Component.text("§c⚠ 此操作不可撤销!"),
                Component.text("§7领地内的方块不会被破坏")
        )));

        // 返回
        inv.setItem(22, navBtn(Material.ARROW, "§7◀ 返回领地列表"));

        player.openInventory(inv);
    }

    // ==================== 信任管理面板 ====================

    private void openTrust(Player player, ClaimData claim) {
        viewingTrust.put(player.getUniqueId(), claim.getId());

        Inventory inv = Bukkit.createInventory(null, 54,
                Component.text("§e👥 信任管理: " + claim.getName()));

        // 已信任玩家（上半部分 0-17）
        Set<UUID> trusted = claim.getTrustedPlayers();
        int slot = 0;
        for (UUID uuid : trusted) {
            if (slot >= 18) break;
            OfflinePlayer off = Bukkit.getOfflinePlayer(uuid);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();
            skullMeta.setOwningPlayer(off);
            skullMeta.displayName(Component.text("§f" + off.getName()).decoration(TextDecoration.ITALIC, false));
            skullMeta.lore(List.of(
                    Component.text(""),
                    Component.text("§c▶ 点击移除信任")
            ));
            head.setItemMeta(skullMeta);
            inv.setItem(slot, head);
            slot++;
        }
        if (trusted.isEmpty()) {
            inv.setItem(4, navBtn(Material.GRAY_STAINED_GLASS_PANE, "§7暂无信任玩家"));
        }

        // 在线可添加玩家（下半部分 27-44）
        // 分隔线
        for (int i = 18; i < 27; i++) inv.setItem(i, glassPane());

        slot = 27;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getUniqueId().equals(claim.getOwnerUUID())) continue; // 跳过自己
            if (trusted.contains(online.getUniqueId())) continue; // 已信任的跳过
            if (slot >= 45) break;

            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta skullMeta = (SkullMeta) head.getItemMeta();
            skullMeta.setOwningPlayer(online);
            skullMeta.displayName(Component.text("§a" + online.getName()).decoration(TextDecoration.ITALIC, false));
            skullMeta.lore(List.of(
                    Component.text(""),
                    Component.text("§a▶ 点击添加信任")
            ));
            head.setItemMeta(skullMeta);
            inv.setItem(slot, head);
            slot++;
        }

        // 返回
        inv.setItem(49, navBtn(Material.ARROW, "§7◀ 返回领地详情"));

        player.openInventory(inv);
    }

    // ==================== 辅助方法 ====================

    private ItemStack navBtn(Material mat, String name) {
        ItemStack btn = new ItemStack(mat);
        ItemMeta meta = btn.getItemMeta();
        meta.displayName(Component.text(name).decoration(TextDecoration.ITALIC, false));
        btn.setItemMeta(meta);
        return btn;
    }

    private ItemStack actionBtn(Material mat, String name, List<Component> lore) {
        ItemStack btn = new ItemStack(mat);
        ItemMeta meta = btn.getItemMeta();
        meta.displayName(Component.text(name).decoration(TextDecoration.ITALIC, false));
        meta.lore(lore);
        btn.setItemMeta(meta);
        return btn;
    }

    private ItemStack glassPane() {
        ItemStack g = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta m = g.getItemMeta();
        m.displayName(Component.text(" "));
        g.setItemMeta(m);
        return g;
    }

    // ==================== 点击事件 ====================

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = event.getView().title().toString();

        // ===== 主面板 =====
        if (title.contains("🏠 我的领地")) {
            event.setCancelled(true);
            int slot = event.getSlot();
            int page = mainPages.getOrDefault(player.getUniqueId(), 0);
            List<ClaimData> claims = claimManager.getPlayerClaims(player);

            if (slot == 45) { openMainPage(player, page - 1); return; }
            if (slot == 53) { openMainPage(player, page + 1); return; }
            if (slot == 46) { player.closeInventory(); return; }

            int idx = page * 28 + slot;
            if (idx >= 0 && idx < claims.size()) {
                openDetail(player, claims.get(idx));
            }
            return;
        }

        // ===== 详情面板 =====
        if (title.contains("🏠 管理:")) {
            event.setCancelled(true);
            int slot = event.getSlot();
            UUID claimId = viewingDetail.get(player.getUniqueId());
            if (claimId == null) { player.closeInventory(); return; }
            ClaimData claim = claimManager.getClaimById(claimId);
            if (claim == null) { player.closeInventory(); return; }

            switch (slot) {
                case 11 -> { // 传送
                    player.closeInventory();
                    var center = claim.getCenter();
                    if (center != null) {
                        center.setY(center.getWorld().getHighestBlockYAt(center.getBlockX(), center.getBlockZ()) + 1);
                        player.teleport(center);
                        player.sendMessage("§a✅ 已传送到领地 §e'" + claim.getName() + "'");
                        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1f);
                    }
                }
                case 13 -> { // 信任管理
                    openTrust(player, claim);
                }
                case 15 -> { // 删除
                    player.closeInventory();
                    viewingDetail.remove(player.getUniqueId());
                    // 确认：点击后弹出聊天栏确认
                    player.sendMessage(Component.text("§c⚠ 确认删除领地 §e'" + claim.getName() + "'§c? ")
                            .append(Component.text("§c§l[确认删除]")
                                    .clickEvent(ClickEvent.runCommand("/bld claim remove " + claim.getName()))));
                    player.sendMessage("§7点击上方文字确认，或输入 /bld claim remove " + claim.getName());
                }
                case 22 -> { // 返回
                    openMain(player);
                }
            }
            return;
        }

        // ===== 信任面板 =====
        if (title.contains("👥 信任管理:")) {
            event.setCancelled(true);
            int slot = event.getSlot();
            UUID claimId = viewingTrust.get(player.getUniqueId());
            if (claimId == null) { player.closeInventory(); return; }
            ClaimData claim = claimManager.getClaimById(claimId);
            if (claim == null) { player.closeInventory(); return; }

            // 上半部分：移除信任 (slot 0-17)
            if (slot < 18) {
                ItemStack clicked = event.getInventory().getItem(slot);
                if (clicked != null && clicked.getType() == Material.PLAYER_HEAD && clicked.hasItemMeta()) {
                    SkullMeta sm = (SkullMeta) clicked.getItemMeta();
                    OfflinePlayer target = sm.getOwningPlayer();
                    if (target != null) {
                        claimManager.untrustPlayer(claim, target.getUniqueId());
                        player.sendMessage("§a✅ 已取消 §e" + target.getName() + " §a的信任!");
                        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 0.8f);
                        openTrust(player, claim); // 刷新
                    }
                }
                return;
            }

            // 下半部分：添加信任 (slot 27-44)
            if (slot >= 27 && slot < 45) {
                ItemStack clicked = event.getInventory().getItem(slot);
                if (clicked != null && clicked.getType() == Material.PLAYER_HEAD && clicked.hasItemMeta()) {
                    SkullMeta sm = (SkullMeta) clicked.getItemMeta();
                    OfflinePlayer target = sm.getOwningPlayer();
                    if (target != null && target.isOnline()) {
                        Player tp = target.getPlayer();
                        if (tp != null) {
                            if (claimManager.trustPlayer(claim, tp.getUniqueId())) {
                                player.sendMessage("§a✅ 已信任 §e" + tp.getName());
                                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1.2f);
                            } else {
                                player.sendMessage("§e该玩家已在信任列表中");
                            }
                            openTrust(player, claim); // 刷新
                        }
                    }
                }
                return;
            }

            // 返回按钮
            if (slot == 49) {
                openDetail(player, claim);
                return;
            }
            return;
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        Player player = (Player) event.getPlayer();
        String title = event.getView().title().toString();
        if (title.contains("🏠 管理:") || title.contains("👥 信任管理:")) {
            // 不清除 viewingDetail/viewingTrust，允许玩家下次打开继续
        }
    }
}
