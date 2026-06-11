package com.bailingdi233.plugin.title;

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
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class TitleShopGUI implements Listener {
    private final BaiLingDi233 plugin;
    private final TitleManager manager;
    private final Set<UUID> waitingCustomInput = new HashSet<>();

    public TitleShopGUI(BaiLingDi233 plugin, TitleManager manager) {
        this.plugin = plugin; this.manager = manager;
    }

    public void open(Player player) {
        var titles = new ArrayList<>(manager.getAllTitles());
        Inventory inv = Bukkit.createInventory(null, 54, Component.text("§d✨ 称号商店 §7(" + titles.size() + "个)"));

        int slot = 0;
        for (Title t : titles) {
            boolean owned = manager.owns(player, t.getId());
            String active = manager.getActiveTitle(player);
            boolean wearing = owned && t.getDisplay().equals(active);

            ItemStack icon = new ItemStack(wearing ? Material.NETHER_STAR : owned ? Material.NAME_TAG : Material.PAPER);
            ItemMeta meta = icon.getItemMeta();
            meta.displayName(Component.text("§f" + t.getDisplay() + (wearing ? " §a✔佩戴中" : owned ? " §7已有" : ""))
                    .decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text(""),
                    owned ? Component.text("§a▶ 左键佩戴 §7| §cShift+左键卸下")
                            : Component.text("§7价格: §e" + String.format("%.0f", t.getPrice()) + " ⛃"),
                    owned ? Component.text("") : Component.text("§a▶ 点击购买")
            ));
            icon.setItemMeta(meta);
            inv.setItem(slot++, icon);
        }

        boolean hasCustom = manager.ownsCustomTitle(player);
        String customTitle = manager.getCustomTitle(player);
        boolean wearingCustom = customTitle != null && customTitle.equals(manager.getActiveTitle(player));

        ItemStack customIcon = new ItemStack(wearingCustom ? Material.NETHER_STAR : hasCustom ? Material.WRITABLE_BOOK : Material.BOOK);
        ItemMeta customMeta = customIcon.getItemMeta();
        customMeta.displayName(Component.text(wearingCustom ? "§d✦ " + customTitle + " §a✔佩戴中"
                        : hasCustom ? "§d✦ " + customTitle : "§d✨ 自定义称号")
                .decoration(TextDecoration.ITALIC, false));
        customMeta.lore(new ArrayList<>(List.of(
                Component.text(""),
                hasCustom ? Component.text("§a▶ 左键佩戴 §7| §cShift+左键卸下")
                        : Component.text("§7自定义颜色和文字"),
                hasCustom ? Component.text("§e▶ 右键重新编辑 §7| 费用: 1000 ⛃")
                        : Component.text("§7价格: §e3000 ⛃"),
                hasCustom ? Component.text("") : Component.text("§a▶ 点击购买"),
                Component.text(""),
                Component.text("§7OP可设置颜色代码(&0-9a-flno)"),
                Component.text("§7普通玩家为纯文本称号")
        )));
        customIcon.setItemMeta(customMeta);
        inv.setItem(slot + 2, customIcon);

        inv.setItem(53, nav(Material.BARRIER, "§c关闭"));
        player.sendMessage("");
        player.sendMessage("§e═══ 颜色代码示例 ═══");
        player.sendMessage("§0&0 §1&1 §2&2 §3&3 §4&4 §5&5 §6&6 §7&7 §8&8 §9&9 §a&a §b&b §c&c §d&d §e&e §f&f");
        player.sendMessage("§l&l粗体 §o&o斜体 §n&n下划线 §m&m删除线 §r&r重置");
        player.sendMessage("§e示例输入: §f&6[大佬] §d&l[VIP] §b&o[玩家]");
        player.sendMessage("");
        player.openInventory(inv);
    }

    private ItemStack nav(Material m, String name) {
        ItemStack i = new ItemStack(m);
        ItemMeta meta = i.getItemMeta();
        meta.displayName(Component.text(name).decoration(TextDecoration.ITALIC, false));
        i.setItemMeta(meta);
        return i;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!e.getView().title().toString().contains("称号商店")) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        int rs = e.getRawSlot();
        if (rs >= e.getView().getTopInventory().getSize()) { e.setCancelled(false); return; }
        e.setCancelled(true);

        var titles = new ArrayList<>(manager.getAllTitles());
        int customSlot = titles.size() + 2;

        if (rs == customSlot) {
            boolean hasCustom = manager.ownsCustomTitle(p);
            if (e.isShiftClick() && e.isLeftClick() && hasCustom) {
                manager.setActive(p, null);
                plugin.getTitleListener().refreshDisplay(p);
                p.sendMessage("§7已卸下称号");
                p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 0.8f);
                p.closeInventory(); return;
            }
            if (e.isRightClick() && hasCustom) {
                p.closeInventory();
                p.sendMessage("§e请在聊天栏输入新称号（OP可用 &颜色代码），费用 1000 ⛃");
                p.sendMessage("§7示例: §f&6[大佬]&f  |  输入 §fcancel §7取消");
                double bal = plugin.getEconomyManager().getBalance(p);
                if (bal < 1000) { p.sendMessage("§c❌ 余额不足! 需要 1000 ⛃"); return; }
                plugin.getEconomyManager().withdraw(p, 1000);
                waitingCustomInput.add(p.getUniqueId()); return;
            }
            if (!hasCustom) {
                p.closeInventory();
                p.sendMessage("§e请在聊天栏输入你想要的称号（OP可用 &颜色代码）");
                p.sendMessage("§7示例: §f&6[大佬]&f  |  &d&l[VIP]");
                p.sendMessage("§7价格: 3000 ⛃  |  输入 §fcancel §7取消");
                waitingCustomInput.add(p.getUniqueId()); return;
            }
            if (e.isLeftClick() && hasCustom) {
                manager.setActive(p, null);
                plugin.getTitleListener().refreshDisplay(p);
                p.sendMessage("§a✅ 已佩戴: " + manager.getCustomTitle(p));
                p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
                p.closeInventory(); return;
            }
            return;
        }

        if (rs < 0 || rs >= titles.size()) return;
        Title t = titles.get(rs);
        boolean owned = manager.owns(p, t.getId());

        if (e.isShiftClick() && e.isLeftClick() && owned) {
            manager.setActive(p, null);
            plugin.getTitleListener().refreshDisplay(p);
            p.sendMessage("§7已卸下称号");
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 0.8f);
            p.closeInventory(); return;
        }
        if (owned) {
            manager.setActive(p, t.getId());
            plugin.getTitleListener().refreshDisplay(p);
            p.sendMessage("§a✅ 已佩戴: " + t.getDisplay());
            p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
            p.closeInventory(); return;
        }
        double bal = plugin.getEconomyManager().getBalance(p);
        if (bal < t.getPrice()) { p.sendMessage("§c❌ 余额不足! 需要 " + String.format("%.0f", t.getPrice()) + " ⛃"); return; }
        plugin.getEconomyManager().withdraw(p, t.getPrice());
        manager.buy(p, t.getId());
        plugin.getTitleListener().refreshDisplay(p);
        p.sendMessage("§a✅ 购买成功: " + t.getDisplay() + " §a(已自动佩戴)");
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 2f);
        p.closeInventory();
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent e) {
        Player p = e.getPlayer();
        if (!waitingCustomInput.remove(p.getUniqueId())) return;
        e.setCancelled(true);

        String msg = e.getMessage().trim();
        if (msg.equalsIgnoreCase("cancel")) { p.sendMessage("§7已取消"); return; }
        if (msg.length() < 2 || msg.length() > 30) { p.sendMessage("§c称号长度2-30字符!"); return; }
        if ((msg.contains("&k") || msg.contains("§k")) && !p.hasPermission("bailingdi.admin")) {
            p.sendMessage("§c你没有权限使用闪烁效果(&k)!"); return;
        }
        // ★ 所有玩家都可以使用颜色代码
        String title = msg.replace('&', '§');
        boolean isNew = !manager.ownsCustomTitle(p);
        if (isNew) {
            double bal = plugin.getEconomyManager().getBalance(p);
            if (bal < 3000) { p.sendMessage("§c❌ 余额不足! 需要 3000 ⛃"); return; }
            plugin.getEconomyManager().withdraw(p, 3000);
        }

        manager.setCustomTitle(p, title);
        manager.setActive(p, "custom");
        plugin.getTitleListener().refreshDisplay(p);
        p.sendMessage("§a✅ 自定义称号已保存: " + title);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 2f);
    }
}
