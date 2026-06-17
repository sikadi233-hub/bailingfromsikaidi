package com.bailingdi233.plugin;

import com.bailingdi233.plugin.bridge.HomeBridge;
import com.bailingdi233.plugin.claim.ClaimGUI;
import com.bailingdi233.plugin.clan.ClanData;
import com.bailingdi233.plugin.velocity.VelocityManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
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
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;

public class MainMenuGUI implements Listener {

    private final BaiLingDi233 plugin;
    private final HomeBridge home;
    private final VelocityManager velocityManager;
    private final Map<String, Boolean> modules;

    public MainMenuGUI(BaiLingDi233 plugin, HomeBridge home,
                       VelocityManager velocityManager, Map<String, Boolean> modules) {
        this.plugin = plugin;
        this.home = home;
        this.velocityManager = velocityManager;
        this.modules = modules;
    }

    private boolean enabled(String m) {
        return modules == null || modules.getOrDefault(m, true);
    }

    public void open(Player player) { openMain(player); }

    // ==================== 主菜单 ====================
    private void openMain(Player player) {
        boolean isOp = player.hasPermission("bailingdi.admin");
        boolean hasHome = home != null && home.isEnabled();
        boolean hasSB = hasSB();
        Inventory inv = Bukkit.createInventory(null, 54, Component.text("§6§l✦ BaiLingDi233 主菜单"));

        // 余额
        if (enabled("economy")) {
            inv.setItem(10, item(Material.GOLD_INGOT, "§e⛃ 余额",
                    "§7" + plugin.getEconomyManager().formatBalance(
                            plugin.getEconomyManager().getBalance(player))));
        }
        // 玩家市场
        if (enabled("economy")) {
            inv.setItem(11, item(Material.CHEST, "§6📦 玩家市场", "§7浏览&购买商品 · 中键下架"));
        }
        // 官方商店
        if (enabled("economy")) {
            inv.setItem(12, item(Material.EMERALD, "§a🏪 官方商店", "§7左键买 | 右键回收 | Shift批量"));
        }
        // 上架物品
        if (enabled("economy")) {
            inv.setItem(13, item(Material.HOPPER, "§c📤 上架物品", "§7扣10%押金·售出退还"));
        }
        // 财富排行
        if (enabled("economy")) {
            inv.setItem(14, item(Material.BOOK, "§e📊 财富排行", "§7全服金币排行榜"));
        }
        // PvP
        if (enabled("pvp")) {
            inv.setItem(15, item(
                    hasSB ? Material.DIAMOND_SWORD : Material.GRAY_CONCRETE,
                    hasSB ? "§c⚔ PvP对战" : "§8⚔ PvP对战",
                    hasSB ? "§7加入排队 · 排行榜" : "§7SikadiBattle 未安装"));
        }
        // 领地管理
        if (enabled("claim")) {
            inv.setItem(16, item(Material.GRASS_BLOCK, "§a🏠 领地管理", "§7传送·信任·删除"));
        }
        // 小队
        if (enabled("clan")) {
            inv.setItem(28, item(Material.BEACON, "§b⚔ 小队", "§7创建/管理小队"));
        }
        // 称号
        if (enabled("title")) {
            inv.setItem(30, item(Material.NAME_TAG, "§d✨ 称号", "§7购买/佩戴称号"));
        }
        // 传送
        if (enabled("teleport")) {
            inv.setItem(32, item(
                    hasHome ? Material.ENDER_PEARL : Material.GRAY_CONCRETE,
                    hasHome ? "§d🔮 传送" : "§8🔮 传送",
                    hasHome ? "§7传送点·随机·主城·返回" : "§7HomeFromSikadi233 未安装"));
        }
        // 社交
        if (enabled("social")) {
            inv.setItem(34, item(Material.PLAYER_HEAD, "§d💬 社交", "§7TPA·请求·邀请"));
        }

        // OP按钮
        if (isOp) {
            if (enabled("claim")) inv.setItem(46, item(Material.NETHERITE_INGOT, "§d🌍 全服领地", "§7管理所有玩家领地"));
            if (enabled("dimension")) inv.setItem(48, item(Material.COMMAND_BLOCK, "§d🌌 维度管理", "§7创建/传送维度"));
            if (enabled("economy")) inv.setItem(50, item(Material.EMERALD_BLOCK, "§d💰 设置余额", "§7/bld setbal"));
            inv.setItem(52, item(Material.BARRIER, "§c✘ 关闭"));
        } else {
            inv.setItem(49, item(Material.BARRIER, "§c✘ 关闭"));
        }

        // Velocity 跨服按钮
        if (enabled("velocity") && velocityManager != null) {
            for (VelocityManager.VelocityServer vs : velocityManager.getServers()) {
                if (vs.slot() < 0 || vs.slot() >= 54) continue;
                Material mat = Material.matchMaterial(vs.materialName());
                if (mat == null) mat = Material.PAPER;

                ItemStack btn = new ItemStack(mat);
                ItemMeta meta = btn.getItemMeta();
                meta.displayName(Component.text("§b🚀 " + vs.displayName())
                        .decoration(TextDecoration.ITALIC, false));
                List<Component> lore = new ArrayList<>();
                for (String line : vs.lore()) lore.add(Component.text(line));
                lore.add(Component.text(""));
                lore.add(Component.text("§a▶ 点击传送").decoration(TextDecoration.ITALIC, false));
                meta.lore(lore);
                btn.setItemMeta(meta);
                inv.setItem(vs.slot(), btn);
            }
        }

        player.openInventory(inv);
    }

    // ==================== PvP 子菜单 ====================
    private void openPvP(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, Component.text("§c§l⚔ PvP 对战"));
        inv.setItem(11, item(Material.IRON_SWORD, "§a⚔ 加入排队",
                "§7寻找对手，开始1v1决斗", "§7指令: /sdb pd"));
        inv.setItem(13, item(Material.GOLD_BLOCK, "§6🏆 排行榜",
                "§7查看PvP战绩排名", "§7指令: /sdb pvp top"));
        inv.setItem(15, item(Material.BARRIER, "§c✘ 返回", "§7返回主菜单"));
        player.openInventory(inv);
    }

    // ==================== 传送子菜单 ====================
    private void openHFSMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, Component.text("§d🔮 传送菜单"));
        inv.setItem(10, item(Material.RED_BED, "§c🏠 传送点", "§7点击查看传送点"));
        inv.setItem(12, item(Material.ENDER_PEARL, "§d🎲 随机传送", "§7传送到野外"));
        inv.setItem(14, item(Material.COMPASS, "§a⭐ 主城", "§7返回出生点"));
        inv.setItem(16, item(Material.ARROW, "§e↩ 返回", "§7返回上次位置"));
        inv.setItem(22, item(Material.MAP, "§b📍 地标列表", "§7查看所有地标"));
        inv.setItem(26, item(Material.BARRIER, "§c↩ 返回主菜单"));
        player.openInventory(inv);
    }

    // ==================== 社交子菜单 ====================
    private void openSocialMenu(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, Component.text("§d💬 社交"));
        inv.setItem(11, item(Material.PLAYER_HEAD, "§d📥 请求传送", "§7/tpa <玩家>"));
        inv.setItem(13, item(Material.ENDER_EYE, "§d📤 邀请传送", "§7/tpahere <玩家>"));
        inv.setItem(15, item(Material.LIME_CONCRETE, "§a✔ 同意", "§7/tpaccept"));
        inv.setItem(26, item(Material.BARRIER, "§c↩ 返回主菜单"));
        player.openInventory(inv);
    }

    // ==================== 小队子菜单 ====================
    private void openClanMenu(Player player) {
        var cm = plugin.getClanManager();
        ClanData clan = cm != null ? cm.getPlayerClan(player) : null;
        Inventory inv = Bukkit.createInventory(null, 27, Component.text("§b⚔ 小队"));

        if (clan == null) {
            inv.setItem(11, item(Material.BEACON, "§a创建小队", "§7消耗 500 ⛃", "§a▶ 点击创建"));
            inv.setItem(13, item(Material.WRITABLE_BOOK, "§e接受邀请", "§7查看待处理的邀请"));
        } else {
            inv.setItem(11, item(Material.BEACON, "§b" + clan.getName(),
                    "§7队长: §f" + clan.getOwnerName(),
                    "§7成员: §f" + clan.getMembers().size() + "人"));
            inv.setItem(13, item(Material.PLAYER_HEAD, "§a邀请玩家", "§7点击邀请在线玩家"));
            inv.setItem(15, item(Material.RED_CONCRETE, "§c退出/解散",
                    clan.getOwnerUUID().equals(player.getUniqueId()) ? "§7解散小队" : "§7退出小队"));
        }
        inv.setItem(26, item(Material.BARRIER, "§c↩ 返回主菜单"));
        player.openInventory(inv);
    }

    private void openInviteList(Player player) {
        ClanData clan = plugin.getClanManager().getPlayerClan(player);
        if (clan == null) { player.sendMessage("§c你没有小队!"); return; }
        Inventory inv = Bukkit.createInventory(null, 54, Component.text("§a邀请玩家加入 " + clan.getName()));
        int slot = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (clan.isMember(online.getUniqueId())) continue;
            if (slot >= 45) break;
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta sm = (SkullMeta) head.getItemMeta();
            sm.setOwningPlayer(online);
            sm.displayName(Component.text("§a" + online.getName()).decoration(TextDecoration.ITALIC, false));
            sm.lore(List.of(Component.text("§a▶ 点击邀请")));
            head.setItemMeta(sm);
            inv.setItem(slot++, head);
        }
        inv.setItem(53, item(Material.BARRIER, "§c↩ 返回"));
        player.openInventory(inv);
    }

    private void openAcceptInvite(Player player) {
        var cm = plugin.getClanManager();
        if (cm == null) return;
        var invites = cm.getPendingInvites(player);
        Inventory inv = Bukkit.createInventory(null, 27, Component.text("§e📩 小队邀请"));
        int slot = 10;
        for (UUID clanId : invites) {
            ClanData c = cm.getClan(clanId);
            if (c == null) continue;
            inv.setItem(slot++, item(Material.BEACON, "§b" + c.getName(),
                    "§7队长: §f" + c.getOwnerName(),
                    "§7成员: §f" + c.getMembers().size() + "人",
                    "§a▶ 点击加入"));
        }
        inv.setItem(26, item(Material.BARRIER, "§c↩ 返回"));
        player.openInventory(inv);
    }

    private void promptCreateClan(Player player) {
        player.closeInventory();
        player.sendMessage("§e请在聊天栏输入小队名称（输入 §fcancel §e取消）:");
        plugin.getClanManager().expectNameInput(player);
    }

    // ==================== 工具 ====================
    private ItemStack item(Material mat, String name, String... lore) {
        ItemStack i = new ItemStack(mat);
        ItemMeta m = i.getItemMeta();
        m.displayName(Component.text(name).decoration(TextDecoration.ITALIC, false));
        List<Component> l = new ArrayList<>();
        for (String s : lore) l.add(Component.text(s));
        m.lore(l);
        i.setItemMeta(m);
        return i;
    }

    private boolean hasSB() {
        return Bukkit.getPluginManager().getPlugin("SikadiBattle") != null;
    }

    private VelocityManager.VelocityServer getVelocityBySlot(int slot) {
        if (velocityManager == null) return null;
        for (var vs : velocityManager.getServers()) {
            if (vs.slot() == slot) return vs;
        }
        return null;
    }

    // ==================== 点击事件 ====================
    @EventHandler
    public void onClick(InventoryClickEvent event) {
        String t = event.getView().title().toString();

        if (!t.contains("BaiLingDi233")
                && !t.contains("传送菜单")
                && !t.contains("社交")
                && !t.contains("小队")
                && !t.contains("邀请玩家加入")
                && !t.contains("官方商店")
                && !t.contains("PvP")) {
            return;
        }

        if (!(event.getWhoClicked() instanceof Player player)) return;

        int rs = event.getRawSlot();
        int ts = event.getView().getTopInventory().getSize();
        if (rs >= ts) { event.setCancelled(false); return; }
        event.setCancelled(true);

        boolean isOp = player.hasPermission("bailingdi.admin");

        // ===== PvP 子菜单 =====
        if (t.contains("PvP")) {
            switch (rs) {
                case 11 -> { player.closeInventory(); player.performCommand("sdb pd"); }
                case 13 -> { player.closeInventory(); player.performCommand("sdb pvp top"); }
                case 15 -> openMain(player);
            }
            return;
        }

        // ===== 主菜单 =====
        if (t.contains("BaiLingDi233 主菜单")) {

            // Velocity 按钮优先
            VelocityManager.VelocityServer vs = getVelocityBySlot(rs);
            if (vs != null) {
                player.closeInventory();
                player.sendMessage("§b🚀 正在传送到 §f" + vs.displayName() + "§b...");
                velocityManager.connectToServer(player, vs.serverName());
                player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.5f);
                return;
            }

            switch (rs) {
                case 10 -> {
                    if (!enabled("economy")) break;
                    player.closeInventory();
                    player.sendMessage("§e⛃ 余额: §6"
                            + plugin.getEconomyManager().formatBalance(
                            plugin.getEconomyManager().getBalance(player)));
                }
                case 11 -> {
                    if (!enabled("economy")) break;
                    player.closeInventory();
                    plugin.getMarketGUI().open(player);
                }
                case 12 -> {
                    if (!enabled("economy")) break;
                    player.closeInventory();
                    plugin.getServerShopGUI().open(player);
                }
                case 13 -> {
                    if (!enabled("economy")) break;
                    player.closeInventory();
                    plugin.getTradeGUI().open(player);
                }
                case 14 -> {
                    if (!enabled("economy")) break;
                    player.closeInventory();
                    player.performCommand("bld baltop");
                }
                case 15 -> {
                    if (enabled("pvp") && hasSB()) openPvP(player);
                }
                case 16 -> {
                    if (!enabled("claim")) break;
                    player.closeInventory();
                    new ClaimGUI(plugin, plugin.getClaimManager()).openMain(player);
                }
                case 28 -> {
                    if (!enabled("clan")) break;
                    openClanMenu(player);
                }
                case 30 -> {
                    if (!enabled("title")) break;
                    player.closeInventory();
                    plugin.getTitleShopGUI().open(player);
                }
                case 32 -> {
                    if (!enabled("teleport")) break;
                    openHFSMenu(player);
                }
                case 34 -> {
                    if (!enabled("social")) break;
                    openSocialMenu(player);
                }
                case 46 -> { if (isOp && enabled("claim")) { player.closeInventory(); player.performCommand("bld claim op all"); } }
                case 48 -> { if (isOp && enabled("dimension")) { player.closeInventory(); player.performCommand("bld dimension list"); } }
                case 50 -> { if (isOp && enabled("economy")) { player.closeInventory(); player.sendMessage("§d👑 /bld setbal <玩家> <金额>"); } }
                case 49, 52 -> player.closeInventory();
            }

        } else if (t.contains("传送菜单")) {
            switch (rs) {
                case 10 -> {
                    player.closeInventory();
                    var homes = home.getHomeNames(player);
                    if (homes.isEmpty()) player.sendMessage("§7你还没有传送点! 使用 §f/szcs <名称> §7设置");
                    else {
                        player.sendMessage("§e你的传送点:");
                        for (String h : homes) player.sendMessage(Component.text("  §7• §f" + h)
                                .append(Component.text(" [§a传送§7]")
                                        .clickEvent(ClickEvent.runCommand("/cs " + h))));
                    }
                }
                case 12 -> {
                    player.closeInventory();
                    if (velocityManager != null && velocityManager.isEnabled()) {
                        String rtpWorld = plugin.getConfig().getString("velocity.rtp-world", "");
                        if (!rtpWorld.isEmpty() && velocityManager.getServerForWorld(rtpWorld) != null) {
                            velocityManager.teleportToWorld(player, rtpWorld);
                            return;
                        }
                    }
                    player.performCommand("rtp");
                }
                case 14 -> {
                    player.closeInventory();
                    if (velocityManager != null && velocityManager.isEnabled()) {
                        String spawnWorld = plugin.getConfig().getString("velocity.spawn-world", "");
                        if (!spawnWorld.isEmpty() && velocityManager.getServerForWorld(spawnWorld) != null) {
                            velocityManager.teleportToWorld(player, spawnWorld);
                            return;
                        }
                    }
                    player.performCommand("spawn");
                }
                case 16 -> { player.closeInventory(); player.performCommand("back"); }
                case 22 -> { player.closeInventory(); player.performCommand("warplist"); }
                case 26 -> openMain(player);
            }

        } else if (t.contains("社交")) {
            switch (rs) {
                case 11 -> {
                    player.closeInventory();
                    player.sendMessage(Component.text("§d📥 /tpa <玩家名>")
                            .clickEvent(ClickEvent.suggestCommand("/tpa ")));
                }
                case 13 -> {
                    player.closeInventory();
                    player.sendMessage(Component.text("§d📤 /tpahere <玩家名>")
                            .clickEvent(ClickEvent.suggestCommand("/tpahere ")));
                }
                case 15 -> { player.closeInventory(); player.performCommand("tpaccept"); }
                case 26 -> openMain(player);
            }

        } else if (t.contains("小队")) {
            var cm = plugin.getClanManager();
            ClanData clan = cm != null ? cm.getPlayerClan(player) : null;
            switch (rs) {
                case 11 -> {
                    if (clan == null) promptCreateClan(player);
                    else { player.closeInventory(); player.sendMessage("§b你已在 " + clan.getName() + " 小队中"); }
                }
                case 13 -> {
                    if (clan == null) openAcceptInvite(player);
                    else openInviteList(player);
                }
                case 15 -> {
                    if (clan != null) {
                        if (clan.getOwnerUUID().equals(player.getUniqueId())) {
                            cm.disband(clan.getId(), player);
                            player.sendMessage("§c已解散小队 " + clan.getName());
                        } else {
                            cm.leave(player);
                            player.sendMessage("§7已退出小队");
                        }
                        player.closeInventory();
                    }
                }
                case 26 -> openMain(player);
            }

        } else if (t.contains("邀请玩家加入")) {
            ItemStack clicked = event.getCurrentItem();
            if (clicked != null && clicked.getType() == Material.PLAYER_HEAD && clicked.hasItemMeta()) {
                SkullMeta sm = (SkullMeta) clicked.getItemMeta();
                var target = sm.getOwningPlayer();
                if (target != null) {
                    Player tp = Bukkit.getPlayer(target.getUniqueId());
                    if (tp != null) {
                        plugin.getClanManager().invite(player, tp);
                        player.sendMessage("§a已邀请 §e" + tp.getName() + " §a加入小队!");
                        tp.sendMessage("§b" + player.getName() + " §e邀请你加入小队! /cd 查看");
                    }
                }
            }
            if (rs == 53) openClanMenu(player);

        } else if (t.contains("小队邀请")) {
            ItemStack clicked = event.getCurrentItem();
            if (clicked != null && clicked.getType() == Material.BEACON) {
                var invites = plugin.getClanManager().getPendingInvites(player);
                int idx = rs - 10;
                int i = 0;
                for (UUID cid : invites) {
                    if (i++ == idx) {
                        if (plugin.getClanManager().acceptInvite(player, cid)) {
                            var c = plugin.getClanManager().getClan(cid);
                            player.sendMessage("§a✅ 已加入小队 §b" + (c != null ? c.getName() : ""));
                            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 2f);
                        }
                        player.closeInventory();
                        return;
                    }
                }
            }
            if (rs == 26) openClanMenu(player);
        }
    }
}
