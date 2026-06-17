package com.bailingdi233.plugin;

import com.bailingdi233.plugin.title.Title;
import com.bailingdi233.plugin.claim.ClaimData;
import com.bailingdi233.plugin.claim.ClaimGUI;
import com.bailingdi233.plugin.claim.ClaimManager;
import com.bailingdi233.plugin.claim.SelectionManager;
import com.bailingdi233.plugin.dimension.DimensionCommand;
import com.bailingdi233.plugin.economy.*;
import com.bailingdi233.plugin.bridge.HomeBridge;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class BaiLingDiCommand implements CommandExecutor, TabCompleter {

    private final BaiLingDi233 plugin;
    private final EconomyManager economyManager;
    private final MarketGUI marketGUI;
    private final TradeGUI tradeGUI;
    private final ClaimManager claimManager;
    private final SelectionManager selectionManager;
    private final DimensionCommand dimensionCommand;
    private final ServerShopManager serverShopManager;
    private final ServerShopGUI serverShopGUI;
    private final HomeBridge homeBridge;

    // 修改点1：构造函数改为只接收插件实例，内部自动获取组件
    public BaiLingDiCommand(BaiLingDi233 plugin) {
        this.plugin = plugin;
        this.economyManager = plugin.getEconomyManager();
        this.marketGUI = plugin.getMarketGUI();
        this.tradeGUI = plugin.getTradeGUI();
        this.claimManager = plugin.getClaimManager();
        this.selectionManager = plugin.getSelectionManager();
        this.dimensionCommand = plugin.getDimensionCommand();
        this.serverShopManager = plugin.getServerShopManager();
        this.serverShopGUI = plugin.getServerShopGUI();
        this.homeBridge = plugin.getHomeBridge();
    }

    // 修改点2：静态初始化块替代超参数 Map.of
    private static final Map<String, String> CMD_MODULE = new HashMap<>();
    static {
        CMD_MODULE.put("baltop", "economy");
        CMD_MODULE.put("market", "economy");
        CMD_MODULE.put("trade", "economy");
        CMD_MODULE.put("shop", "economy");
        CMD_MODULE.put("setbal", "economy");
        CMD_MODULE.put("claim", "claim");
        CMD_MODULE.put("clan", "clan");
        CMD_MODULE.put("title", "title");
        CMD_MODULE.put("dimension", "dimension");
        CMD_MODULE.put("pvp", "pvp");
        CMD_MODULE.put("social", "social");
        CMD_MODULE.put("teleport", "teleport");
    }

    // ============ 以下代码完全不变（只依赖上面修正的部分） ============
    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length > 0) {
            String sub = args[0].toLowerCase();
            String module = CMD_MODULE.get(sub);
            if (module != null && !plugin.enabled(module)) {
                sender.sendMessage("§c✘ 此功能已被管理员关闭。");
                return true;
            }
        }
        if (args.length == 0) { sendHelp(sender); return true; }
        String sub = args[0].toLowerCase();

        switch (sub) {
            case "help" -> sendHelp(sender);
            case "market"  -> { if (args.length == 1) showEconomyBranch(sender); else playerOnly(sender, marketGUI::open); }
            case "trade", "sell" -> { if (args.length == 1) showEconomyBranch(sender); else playerOnly(sender, tradeGUI::open); }
            case "balance","bal","money" -> { if (args.length == 1) showEconomyBranch(sender); else showBalance(sender); }
            case "pay" -> { if (args.length == 1) showEconomyBranch(sender); else handlePay(sender, args); }
            case "claim" -> { if (args.length == 1) showClaimBranch(sender); else handleClaim(sender, args); }
            case "dimension","dim" -> { if (args.length == 1) showDimensionBranch(sender); else handleDimension(sender, args); }
            case "tpworld" -> handleTpWorld(sender, args);
            case "setbal" -> handleSetBal(sender, args);
            case "reload" -> adminOnly(sender, () -> { plugin.reloadConfig(); sender.sendMessage("§a✅ 已重载!"); });
            case "save" -> adminOnly(sender, () -> { economyManager.saveAll(); claimManager.saveAll(); serverShopManager.saveAll(); sender.sendMessage("§a✅ 已保存!"); });
            case "shop" -> handleShop(sender, args);
            case "title" -> handleTitle(sender, args);
            case "cd" -> {
                if (sender instanceof Player player)
                    new MainMenuGUI(plugin, plugin.getHomeBridge(),
                            plugin.getVelocityManager(), plugin.getModules()).open(player);
                else sender.sendMessage("§c只有玩家可用!");
            }
            case "baltop" -> {
                if (args.length >= 2 && args[1].equalsIgnoreCase("all") && sender.hasPermission("bailingdi.admin")) {
                    handleBalTop(sender, 0);
                } else {
                    handleBalTop(sender);
                }
            }
            case "clan" -> {
                if (!(sender instanceof Player player)) { sender.sendMessage("§c只有玩家可用!"); return true; }
                if (args.length >= 3 && args[1].equalsIgnoreCase("accept")) {
                    try {
                        UUID clanId = UUID.fromString(args[2]);
                        plugin.getClanManager().acceptInvite(player, clanId);
                    } catch (IllegalArgumentException e) {
                        player.sendMessage("§c无效的邀请ID!");
                    }
                } else {
                    player.sendMessage("§7用法: §f/bld clan accept <ID>");
                }
            }
            default -> sender.sendMessage("§c未知子命令! /bld help");
        }
        return true;
    }

    private void showClaimBranch(CommandSender sender) {
        sender.sendMessage(Component.text("§6═══════ §e🏠 领地指令 §6═══════"));
        sender.sendMessage(clickCmd("  §7", "/bld claim gui", "§f打开领地管理面板"));
        sender.sendMessage(clickCmd("  §7", "/bld claim wand", "§f获取选区金锄"));
        sender.sendMessage(clickCmd("  §7", "/bld claim create ", "§f<名称> 创建领地"));
        sender.sendMessage(clickCmd("  §7", "/bld claim info", "§f查看脚下领地"));
        sender.sendMessage(clickCmd("  §7", "/bld claim list", "§f列出我的领地"));
        sender.sendMessage(clickCmd("  §7", "/bld claim tp ", "§f<名称> 传送"));
        sender.sendMessage(clickCmd("  §7", "/bld claim remove ", "§f<名称> 删除"));
        sender.sendMessage(clickCmd("  §7", "/bld claim trust ", "§f<玩家> 信任"));
        sender.sendMessage(clickCmd("  §7", "/bld claim untrust ", "§f<玩家> 取消信任"));
        if (sender.hasPermission("bailingdi.admin")) {
            sender.sendMessage(clickCmd("  §7", "/bld claim op all", "§f全服领地一览"));
            sender.sendMessage(clickCmd("  §7", "/bld claim op list ", "§f<玩家> 查看TA的领地"));
        }
    }

    private void showEconomyBranch(CommandSender sender) {
        sender.sendMessage(Component.text("§6═══════ §e💰 经济指令 §6═══════"));
        sender.sendMessage(clickCmd("  §7", "/bld market", "§f玩家市场"));
        sender.sendMessage(clickCmd("  §7", "/bld trade", "§f上架物品"));
        sender.sendMessage(clickCmd("  §7", "/bld shop", "§f官方商店"));
        sender.sendMessage(clickCmd("  §7", "/bld balance", "§f查看余额"));
        sender.sendMessage(clickCmd("  §7", "/bld pay ", "§f<玩家> <金额> 转账"));
        sender.sendMessage(clickCmd("  §7", "/bld baltop", "§f财富排行"));
    }

    private void showDimensionBranch(CommandSender sender) {
        sender.sendMessage(Component.text("§6═══════ §5🌌 维度指令 §6═══════"));
        sender.sendMessage(clickCmd("  §7", "/bld dimension create ", "§f<类型> <名> 创建"));
        sender.sendMessage(clickCmd("  §7", "/bld dimension list", "§f列出维度"));
        sender.sendMessage(clickCmd("  §7", "/bld tpworld ", "§f<世界名> 传送"));
    }

    private void handleTitle(CommandSender sender, String[] args) {
        if (!sender.hasPermission("bailingdi.admin")) { sender.sendMessage("§c没有权限!"); return; }
        if (args.length < 2) {
            sender.sendMessage("");
            sender.sendMessage(Component.text("§6═══════ §d✨ 称号管理 §6═══════"));
            sender.sendMessage(clickCmd("  §7", "/bld title info ", "§f<玩家> 查看称号"));
            sender.sendMessage(clickCmd("  §7", "/bld title set ", "§f<玩家> <称号> 设置"));
            sender.sendMessage(clickCmd("  §7", "/bld title clear ", "§f<玩家> 清除"));
            sender.sendMessage("");
            sender.sendMessage(Component.text("§e  特效:"));
            sender.sendMessage(clickCmd("  §7", "/bld title rainbow ", "§f<玩家> 🌈彩虹"));
            sender.sendMessage(clickCmd("  §7", "/bld title shimmer ", "§f<玩家> 💫流光"));
            sender.sendMessage(clickCmd("  §7", "/bld title fire ", "§f<玩家> 🔥火焰"));
            sender.sendMessage(clickCmd("  §7", "/bld title wave ", "§f<玩家> 🌊波浪"));
            sender.sendMessage(clickCmd("  §7", "/bld title sparkle ", "§f<玩家> ✨星闪"));
            sender.sendMessage(clickCmd("  §7", "/bld title neon ", "§f<玩家> 💜霓虹"));
            sender.sendMessage(clickCmd("  §7", "/bld title breathe ", "§f<玩家> 💨呼吸"));
            sender.sendMessage(clickCmd("  §7", "/bld title zap ", "§f<玩家> ⚡闪电"));
            sender.sendMessage(clickCmd("  §7", "/bld title matrix ", "§f<玩家> 🟢矩阵"));
            sender.sendMessage(clickCmd("  §7", "/bld title frost ", "§f<玩家> ❄冰霜"));
            sender.sendMessage(clickCmd("  §7", "/bld title noeffect ", "§f<玩家> ❌关闭"));
            sender.sendMessage("");
            return;
        }

        String action = args[1].toLowerCase();
        switch (action) {
            case "info" -> {
                if (args.length < 3) { sender.sendMessage("§c请指定玩家!"); return; }
                Player t = Bukkit.getPlayer(args[2]);
                if (t == null) { sender.sendMessage("§c玩家不在线!"); return; }
                sender.sendMessage(plugin.getTitleManager().getPlayerTitleInfo(t));
            }
            case "clear" -> {
                if (args.length < 3) { sender.sendMessage("§c请指定玩家!"); return; }
                Player t = Bukkit.getPlayer(args[2]);
                if (t == null) { sender.sendMessage("§c玩家不在线!"); return; }
                plugin.getTitleManager().opClearTitle(t);
                plugin.getTitleListener().refreshDisplay(t);
                sender.sendMessage("§a✅ 已清除 §e" + t.getName() + " §a的称号");
            }
            case "set" -> {
                if (args.length < 4) { sender.sendMessage("§c用法: /bld title set <玩家> <称号>"); return; }
                Player t = Bukkit.getPlayer(args[2]);
                if (t == null) { sender.sendMessage("§c玩家不在线!"); return; }
                String title = String.join(" ", Arrays.copyOfRange(args, 3, args.length)).replace('&', '§');
                plugin.getTitleManager().opSetTitle(t, title);
                plugin.getTitleListener().refreshDisplay(t);
                sender.sendMessage("§a✅ 已设置 §e" + t.getName() + " §a的称号为: " + title);
            }
            case "rainbow", "shimmer", "fire", "wave", "sparkle", "neon",
                 "breathe", "zap", "matrix", "frost" -> {
                if (args.length < 3) { sender.sendMessage("§c请指定玩家!"); return; }
                Player t = Bukkit.getPlayer(args[2]);
                if (t == null) { sender.sendMessage("§c玩家不在线!"); return; }
                plugin.getTitleManager().setEffect(t, action);
                plugin.getTitleListener().refreshDisplay(t);
                sender.sendMessage("§a✅ 已为 §e" + t.getName() + " §a开启" + action + "特效");
            }
            case "add" -> {
                if (args.length < 4) {
                    sender.sendMessage("§c用法: /bld title add <ID> <显示名> <价格>");
                    sender.sendMessage("§7示例: /bld title add kingman §6[大王] 10000");
                    return;
                }
                String id = args[2];
                String display = args[3].replace('&', '§');
                double price;
                try { price = Double.parseDouble(args[4]); }
                catch (NumberFormatException e) { sender.sendMessage("§c价格必须是数字!"); return; }
                if (price < 0) { sender.sendMessage("§c价格不能为负!"); return; }

                plugin.getTitleManager().addTitle(id, display, price);
                sender.sendMessage("§a✅ 已添加称号: " + display + " §7(" + id + ") §e" + String.format("%.0f", price) + " ⛃");
            }
            case "remove" -> {
                if (args.length < 3) {
                    sender.sendMessage("§c用法: /bld title remove <ID>");
                    sender.sendMessage("§7可用ID: " + String.join(" ", plugin.getTitleManager().getAllTitles().stream().map(t -> t.getId()).toList()));
                    return;
                }
                if (plugin.getTitleManager().removeTitle(args[2])) {
                    sender.sendMessage("§a✅ 已移除称号: " + args[2]);
                } else {
                    sender.sendMessage("§c未找到称号: " + args[2]);
                }
            }
            case "noeffect" -> {
                if (args.length < 3) { sender.sendMessage("§c请指定玩家!"); return; }
                Player t = Bukkit.getPlayer(args[2]);
                if (t == null) { sender.sendMessage("§c玩家不在线!"); return; }
                plugin.getTitleManager().setEffect(t, "none");
                plugin.getTitleListener().refreshDisplay(t);
                sender.sendMessage("§a✅ 已关闭 §e" + t.getName() + " §a的特效");
            }
            default -> sender.sendMessage("§c未知! info/clear/set/rainbow/norainbow");
        }
    }

    private void playerOnly(CommandSender s, java.util.function.Consumer<Player> action) {
        if (s instanceof Player p) action.accept(p);
        else s.sendMessage("§c只有玩家可用!");
    }

    private void adminOnly(CommandSender s, Runnable action) {
        if (s.hasPermission("bailingdi.admin")) action.run();
        else s.sendMessage("§c没有权限!");
    }

    private void showBalance(CommandSender s) {
        if (s instanceof Player p)
            p.sendMessage("§e💰 余额: §6" + economyManager.formatBalance(economyManager.getBalance(p)));
        else s.sendMessage("§c只有玩家可用!");
    }

    // ==================== setbal ====================
    private void handleSetBal(CommandSender sender, String[] args) {
        if (!sender.hasPermission("bailingdi.admin")) { sender.sendMessage("§c没有权限!"); return; }
        if (args.length < 3) { sender.sendMessage("§c用法: /bld setbal <玩家> <金额>"); return; }
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        double amount;
        try { amount = Double.parseDouble(args[2]); }
        catch (NumberFormatException e) { sender.sendMessage("§c金额必须是数字!"); return; }
        if (amount < 0) { sender.sendMessage("§c金额不能为负!"); return; }

        economyManager.setBalanceByUUID(target.getUniqueId(), amount);

        sender.sendMessage("§a✅ 已将 §e" + target.getName() + " §a的余额设为 §6"
                + economyManager.formatBalance(amount));
        economyManager.saveAll();

        Player online = target.getPlayer();
        if (online != null && online.isOnline())
            online.sendMessage("§d🛡 管理员设置了你的余额: §6" + economyManager.formatBalance(amount));
    }

    // ==================== baltop ====================
    private void handleBalTop(CommandSender sender) {
        handleBalTop(sender, 10);
    }

    private void handleBalTop(CommandSender sender, int limit) {
        Map<UUID, Double> all = economyManager.getAllBalances();
        if (all.isEmpty()) { sender.sendMessage("§7还没有任何余额记录"); return; }

        List<Map.Entry<UUID, Double>> sorted = new ArrayList<>(all.entrySet());
        sorted.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        boolean showAll = (limit <= 0);
        String title = showAll ? "全部玩家余额" : "财富榜 Top" + limit;
        sender.sendMessage(Component.text("§e═══════ 💰 " + title + " §7(" + sorted.size() + "人) ═══════"));

        int max = showAll ? sorted.size() : Math.min(limit, sorted.size());
        int rank = 1;
        for (var entry : sorted) {
            if (rank > max) break;
            String name = Bukkit.getOfflinePlayer(entry.getKey()).getName();
            if (name == null) name = entry.getKey().toString().substring(0, 8);
            String line = switch (rank) {
                case 1  -> "§6① " + name + " §e" + economyManager.formatBalance(entry.getValue());
                case 2  -> "§7② " + name + " §e" + economyManager.formatBalance(entry.getValue());
                case 3  -> "§c③ " + name + " §e" + economyManager.formatBalance(entry.getValue());
                default -> "§7" + rank + ". §f" + name + " §7" + economyManager.formatBalance(entry.getValue());
            };
            sender.sendMessage(Component.text(line));
            rank++;
        }

        if (sender instanceof Player player) {
            UUID myId = player.getUniqueId();
            int myRank = -1;
            for (int i = 0; i < sorted.size(); i++) {
                if (sorted.get(i).getKey().equals(myId)) { myRank = i + 1; break; }
            }
            if (myRank > 0) {
                sender.sendMessage(Component.text("§7你的排名: §f第" + myRank + "名 §7| §f"
                        + economyManager.formatBalance(economyManager.getBalance(player))));
            }
        }
    }

    // ==================== 帮助 ====================
    private void sendHelp(CommandSender sender) {
        boolean isOp = sender.hasPermission("bailingdi.admin");
        sender.sendMessage(Component.text(""));
        sender.sendMessage(Component.text("§6╔══════════════════════════════════════╗"));
        sender.sendMessage(Component.text("§6║   §e§lBaiLingDi233 §6- 综合管理插件  §6║"));
        sender.sendMessage(Component.text("§6╠══════════════════════════════════════╣"));
        sender.sendMessage(Component.text("§6║ §a💰 经济:                          §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld market", "§f打开玩家市场       §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld trade", "§f上架物品(扣10%押金) §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld shop", "§f打开官方无限商店   §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld balance", "§f查看余额           §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld pay ", "§f<玩家> <金额> 转账  §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld baltop", "§f全服财富排行榜     §6║"));
        sender.sendMessage(Component.text("§6╠══════════════════════════════════════╣"));
        sender.sendMessage(Component.text("§6║ §a🏠 领地:                          §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld claim gui", "§f打开领地管理面板   §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld claim wand", "§f获取金锄选区工具   §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld claim create ", "§f<名称> 创建领地    §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld claim info", "§f查看脚下领地信息   §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld claim list", "§f列出我的领地       §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld claim tp ", "§f<名称> 传送到领地  §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld claim remove ", "§f<名称> 删除领地    §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld claim trust ", "§f<玩家> 添加信任    §6║"));
        sender.sendMessage(clickCmd("§6║   §7", "/bld claim untrust ", "§f<玩家> 移除信任    §6║"));
        sender.sendMessage(Component.text("§6║ §7前2领地<3万方块免费,超出10方块1币§6║"));
        if (isOp) {
            sender.sendMessage(Component.text("§6╠══════════════════════════════════════╣"));
            sender.sendMessage(Component.text("§6║ §d🛡 OP领地:                          §6║"));
            sender.sendMessage(clickCmd("§6║   §7", "/bld claim op all", "§f查看全服所有领地   §6║"));
            sender.sendMessage(clickCmd("§6║   §7", "/bld claim op list ", "§f<玩家> 查看领地    §6║"));
            sender.sendMessage(clickCmd("§6║   §7", "/bld claim op info ", "§f<玩家> <名> 查看   §6║"));
            sender.sendMessage(clickCmd("§6║   §7", "/bld claim op tp ", "§f<玩家> <名> 传送   §6║"));
            sender.sendMessage(clickCmd("§6║   §7", "/bld claim op remove ", "§f<玩家> <名> 删除  §6║"));
            sender.sendMessage(Component.text("§6╠══════════════════════════════════════╣"));
            sender.sendMessage(Component.text("§6║ §d🛡 OP经济:                          §6║"));
            sender.sendMessage(clickCmd("§6║   §7", "/bld setbal ", "§f<玩家> <金额>      §6║"));
            sender.sendMessage(clickCmd("§6║   §7", "/bld shop add ", "§f<购价> <收价> 上架 §6║"));
            sender.sendMessage(Component.text("§6╠══════════════════════════════════════╣"));
            sender.sendMessage(Component.text("§6║ §5🌌 维度:                           §6║"));
            sender.sendMessage(clickCmd("§6║   §7", "/bld dimension create ", "§f<类型> <名> 创建  §6║"));
            sender.sendMessage(clickCmd("§6║   §7", "/bld dimension list", "§f列出所有维度      §6║"));
            sender.sendMessage(clickCmd("§6║   §7", "/bld tpworld ", "§f<世界名> 传送维度  §6║"));
            sender.sendMessage(Component.text("§6║ §7类型: end|normal|flat|void|nether §6║"));
        }
        sender.sendMessage(Component.text("§6╚══════════════════════════════════════╝"));
        sender.sendMessage(Component.text("§7💡 点击蓝色命令可预填到聊天栏"));
        sender.sendMessage(Component.text(""));
    }

    private Component clickCmd(String prefix, String cmd, String desc) {
        return Component.text(prefix)
                .append(Component.text(cmd).clickEvent(ClickEvent.suggestCommand(cmd)))
                .append(Component.text(desc));
    }

    // ==================== 转账 ====================
    private void handlePay(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) { sender.sendMessage("§c只有玩家可用!"); return; }
        if (args.length < 3) { player.sendMessage("§c用法: /bld pay <玩家名> <金额>"); return; }
        Player target = Bukkit.getPlayer(args[1]);
        if (target == null) { player.sendMessage("§c玩家不在线!"); return; }
        double amount;
        try { amount = Double.parseDouble(args[2]); }
        catch (NumberFormatException e) { player.sendMessage("§c金额必须是数字!"); return; }
        if (amount <= 0) { player.sendMessage("§c金额必须>0!"); return; }
        if (!economyManager.withdraw(player, amount)) {
            player.sendMessage("§c❌ 余额不足! 当前: " + economyManager.formatBalance(economyManager.getBalance(player)));
            return;
        }
        economyManager.addBalance(target, amount);
        player.sendMessage("§a✅ 已向 §e" + target.getName() + " §a转账 " + economyManager.formatBalance(amount));
        target.sendMessage("§a💰 收到 §e" + player.getName() + " §a的转账: §6" + economyManager.formatBalance(amount));
    }

    // ==================== 领地 ====================
    private void handleClaim(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) { sender.sendMessage("§c只有玩家可用!"); return; }
        if (args.length < 2) {
            player.sendMessage("§c用法: /bld claim <gui|wand|create|info|list|tp|remove|trust|untrust|op>");
            return;
        }
        String action = args[1].toLowerCase();
        switch (action) {
            case "gui"     -> new ClaimGUI(plugin, claimManager).openMain(player);
            case "wand"    -> selectionManager.giveWand(player);
            case "create"  -> claimCreate(player, args);
            case "info"    -> claimInfo(player);
            case "list"    -> claimList(player);
            case "tp"      -> claimTp(player, args);
            case "remove"  -> claimRemove(player, args);
            case "trust"   -> claimTrust(player, args);
            case "untrust" -> claimUntrust(player, args);
            case "op"      -> claimOp(player, args);
            default -> player.sendMessage("§c可用: gui, wand, create, info, list, tp, remove, trust, untrust, op");
        }
    }

    private void claimCreate(Player player, String[] args) {
        if (args.length < 3) { player.sendMessage("§c用法: /bld claim create <领地名称>"); return; }
        if (!selectionManager.hasCompleteSelection(player)) {
            player.sendMessage("§c❌ 请先用金锄选择两个点! (左键=A点, 右键=B点)"); return;
        }
        int[] bounds = selectionManager.getSelectionBounds(player);
        if (bounds == null) { player.sendMessage("§c❌ 选区无效!"); return; }

        long volume = (long)(bounds[3]-bounds[0]+1) * (bounds[4]-bounds[1]+1) * (bounds[5]-bounds[2]+1);
        double cost = claimManager.calculateClaimCost(player, volume);
        if (cost > 0) {
            double bal = economyManager.getBalance(player);
            if (bal < cost) {
                player.sendMessage("§c❌ 余额不足! 需要 §6" + economyManager.formatBalance(cost)
                        + " §c，你有 §6" + economyManager.formatBalance(bal));
                return;
            }
            economyManager.withdraw(player, cost);
            player.sendMessage("§7💰 已扣除领地费用: §6" + economyManager.formatBalance(cost));
        }
        claimManager.createClaim(player, args[2], player.getLocation(),
                bounds[0], bounds[1], bounds[2], bounds[3], bounds[4], bounds[5]);
        removeWandFromInventory(player);
        selectionManager.clearSelection(player);
        if (cost == 0) {
            player.sendMessage("§a💚 免费领地 (前"
                    + plugin.getConfig().getInt("claim.free-claim-count", 2)
                    + "个领地 " + String.format("%,d", plugin.getConfig().getLong("claim.free-volume", 30000))
                    + " 方块内免费)");
        }
    }

    private void claimInfo(Player player) {
        ClaimData c = claimManager.getClaimAt(player.getLocation());
        if (c == null) { player.sendMessage("§7你当前不在任何领地内"); return; }
        showClaimInfo(player, c);
    }

    private void claimList(Player player) {
        var my = claimManager.getPlayerClaims(player);
        if (my.isEmpty()) { player.sendMessage("§7你还没有任何领地"); return; }
        player.sendMessage(Component.text("§e═══════ 你的领地 ═══════"));
        for (var c : my) {
            String cmd = "/bld claim tp " + c.getName();
            player.sendMessage(
                    Component.text("  §7• §f" + c.getName() + " §7[" + c.getWorldName() + "] §a"
                                    + String.format("%,d", c.getVolume()) + "方 §7")
                            .append(Component.text("[§e传送§7]").clickEvent(ClickEvent.runCommand(cmd)))
            );
        }
        player.sendMessage(Component.text("§7或使用 ")
                .append(Component.text("/bld claim gui").clickEvent(ClickEvent.suggestCommand("/bld claim gui")))
                .append(Component.text(" §7打开管理面板")));
    }

    private void claimTp(Player player, String[] args) {
        if (args.length < 3) { player.sendMessage("§c用法: /bld claim tp <领地名称>"); return; }
        ClaimData c = claimManager.getPlayerClaimByName(player, args[2]);
        if (c == null) { player.sendMessage("§c❌ 未找到领地 '" + args[2] + "'!"); return; }
        Location center = c.getCenter();
        if (center == null) { player.sendMessage("§c❌ 领地所在世界不存在!"); return; }
        center.setY(center.getWorld().getHighestBlockYAt(center.getBlockX(), center.getBlockZ()) + 1);
        player.teleport(center);
        player.sendMessage("§a✅ 已传送到领地 §e'" + c.getName() + "'");
    }

    private void claimRemove(Player player, String[] args) {
        if (args.length < 3) { player.sendMessage("§c用法: /bld claim remove <领地名称>"); return; }
        ClaimData r = claimManager.getPlayerClaimByName(player, args[2]);
        if (r == null) { player.sendMessage("§c❌ 未找到领地 '" + args[2] + "'!"); return; }
        claimManager.removeClaim(r.getId(), player);
    }

    private void claimTrust(Player player, String[] args) {
        if (args.length < 3) { player.sendMessage("§c用法: /bld claim trust <玩家名>"); return; }
        ClaimData cur = claimManager.getClaimAt(player.getLocation());
        if (cur == null) {
            Location loc = player.getLocation();
            player.sendMessage("§c❌ 当前位置不在任何领地内!");
            player.sendMessage("§7  坐标: §f" + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ()
                    + " §7世界: §f" + loc.getWorld().getName());
            return;
        }
        if (!cur.getOwnerUUID().equals(player.getUniqueId())) {
            player.sendMessage("§c❌ 你不是领地 §e'" + cur.getName() + "' §c的所有者!"); return;
        }
        Player t = Bukkit.getPlayer(args[2]);
        if (t == null) { player.sendMessage("§c玩家不在线!"); return; }
        if (claimManager.trustPlayer(cur, t.getUniqueId()))
            player.sendMessage("§a✅ 已信任 §e" + t.getName());
        else player.sendMessage("§e该玩家已在信任列表中");
    }

    private void claimUntrust(Player player, String[] args) {
        if (args.length < 3) { player.sendMessage("§c用法: /bld claim untrust <玩家名>"); return; }
        ClaimData cur = claimManager.getClaimAt(player.getLocation());
        if (cur == null) { player.sendMessage("§c❌ 当前位置不在任何领地内!"); return; }
        if (!cur.getOwnerUUID().equals(player.getUniqueId())) {
            player.sendMessage("§c❌ 你不是领地 §e'" + cur.getName() + "' §c的所有者!"); return;
        }
        Player tu = Bukkit.getPlayer(args[2]);
        UUID u = tu != null ? tu.getUniqueId() : Bukkit.getOfflinePlayer(args[2]).getUniqueId();
        if (claimManager.untrustPlayer(cur, u))
            player.sendMessage("§a✅ 已取消 §e" + args[2] + " §a的信任!");
        else player.sendMessage("§e该玩家不在信任列表中");
    }

    private void claimOp(Player player, String[] args) {
        if (!player.hasPermission("bailingdi.admin")) { player.sendMessage("§c没有权限!"); return; }
        if (args.length < 3) {
            player.sendMessage("§c用法: /bld claim op <all|list|info|tp|remove> [玩家] [领地名]");
            return;
        }
        String opAction = args[2].toLowerCase();
        if (opAction.equals("all")) { claimOpAll(player); return; }
        if (args.length < 4) { player.sendMessage("§c请指定玩家名!"); return; }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[3]);
        UUID targetUUID = target.getUniqueId();

        switch (opAction) {
            case "list" -> {
                var list = claimManager.getPlayerClaimsByUUID(targetUUID);
                if (list.isEmpty()) { player.sendMessage("§7该玩家没有领地"); return; }
                player.sendMessage("§d═══════ " + target.getName() + " 的领地 ═══════");
                for (var c : list)
                    player.sendMessage("  §7• §f" + c.getName() + " §7[" + c.getWorldName() + "] §a"
                            + String.format("%,d", c.getVolume()) + "方");
            }
            case "info" -> {
                if (args.length < 5) { player.sendMessage("§c用法: /bld claim op info <玩家> <领地名>"); return; }
                ClaimData c = claimManager.getClaimByNameAndOwner(args[4], targetUUID);
                if (c == null) { player.sendMessage("§c未找到该领地!"); return; }
                showClaimInfo(player, c);
            }
            case "tp" -> {
                if (args.length < 5) { player.sendMessage("§c用法: /bld claim op tp <玩家> <领地名>"); return; }
                ClaimData c = claimManager.getClaimByNameAndOwner(args[4], targetUUID);
                if (c == null) { player.sendMessage("§c未找到该领地!"); return; }
                Location center = c.getCenter();
                if (center == null) { player.sendMessage("§c领地世界不存在!"); return; }
                center.setY(center.getWorld().getHighestBlockYAt(center.getBlockX(), center.getBlockZ()) + 1);
                player.teleport(center);
                player.sendMessage("§d🛡 已传送到 §e" + target.getName() + " §d的领地 §e'" + c.getName() + "'");
            }
            case "remove" -> {
                if (args.length < 5) { player.sendMessage("§c用法: /bld claim op remove <玩家> <领地名>"); return; }
                ClaimData c = claimManager.getClaimByNameAndOwner(args[4], targetUUID);
                if (c == null) { player.sendMessage("§c未找到该领地!"); return; }
                claimManager.removeClaimOp(c.getId(), player);
            }
            default -> player.sendMessage("§cOP用法: /bld claim op <all|list|info|tp|remove> [玩家] [领地名]");
        }
    }

    private void claimOpAll(Player player) {
        var allClaims = claimManager.getAllClaims();
        if (allClaims.isEmpty()) { player.sendMessage("§7服务器还没有任何领地"); return; }
        player.sendMessage(Component.text("§e═══════ 全服领地 §7(" + allClaims.size() + "个) ═══════"));

        Map<String, List<ClaimData>> grouped = new LinkedHashMap<>();
        for (ClaimData c : allClaims.values())
            grouped.computeIfAbsent(c.getOwnerName(), k -> new ArrayList<>()).add(c);

        for (var entry : grouped.entrySet()) {
            player.sendMessage(Component.text(""));
            player.sendMessage(Component.text("§d" + entry.getKey() + " §7(" + entry.getValue().size() + "个)"));
            for (ClaimData c : entry.getValue()) {
                String tpCmd = "/bld claim op tp " + entry.getKey() + " " + c.getName();
                player.sendMessage(
                        Component.text("  §7• §f" + c.getName() + " §7[" + c.getWorldName() + "] §a"
                                        + String.format("%,d", c.getVolume()) + "方 §7")
                                .append(Component.text("[§eTP§7]").clickEvent(ClickEvent.runCommand(tpCmd)))
                );
            }
        }
    }

    private void showClaimInfo(Player player, ClaimData c) {
        player.sendMessage("§e═══════ 领地信息 ═══════");
        player.sendMessage("§7名称: §f" + c.getName());
        player.sendMessage("§7所有者: §f" + c.getOwnerName());
        player.sendMessage("§7世界: §f" + c.getWorldName());
        player.sendMessage("§7范围: §f" + (c.getMaxX()-c.getMinX()+1) + "x"
                + (c.getMaxY()-c.getMinY()+1) + "x" + (c.getMaxZ()-c.getMinZ()+1));
        player.sendMessage("§7体积: §f" + String.format("%,d", c.getVolume()) + " 方块");
        player.sendMessage("§7信任: §f" + c.getTrustedPlayers().size() + " 人");
    }

    private void removeWandFromInventory(Player player) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (item == null || item.getType() != Material.GOLDEN_HOE) continue;
            if (!item.hasItemMeta()) continue;
            ItemMeta meta = item.getItemMeta();
            if (meta.displayName() == null) continue;
            if (meta.displayName().toString().contains("选区工具")) {
                item.setAmount(0);
                player.sendMessage("§7🧹 选区工具已清除");
                return;
            }
        }
    }

    // ==================== 维度 ====================
    private void handleDimension(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) { sender.sendMessage("§c只有玩家可用!"); return; }
        if (args.length < 2) { player.sendMessage("§c用法: /bld dimension <create|list>"); return; }
        switch (args[1].toLowerCase()) {
            case "create" -> {
                if (args.length < 4) { player.sendMessage("§c用法: /bld dimension create <类型> <世界名>"); return; }
                dimensionCommand.createDimension(player, args[2], args[3]);
            }
            case "list" -> dimensionCommand.listDimensions(player);
            default -> player.sendMessage("§c用法: /bld dimension <create|list>");
        }
    }

    private void handleTpWorld(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) { sender.sendMessage("§c只有玩家可用!"); return; }
        if (args.length < 2) { player.sendMessage("§c用法: /bld tpworld <世界名>"); return; }
        dimensionCommand.teleportToWorld(player, args[1]);
    }

    // ==================== 官方商店 ====================
    private void handleShop(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) { sender.sendMessage("§c只有玩家可用!"); return; }
        if (args.length < 2) { serverShopGUI.open(player); return; }
        String action = args[1].toLowerCase();

        switch (action) {
            case "add" -> {
                if (!player.hasPermission("bailingdi.admin")) { player.sendMessage("§c没有权限!"); return; }
                if (args.length < 4) {
                    player.sendMessage("§c用法: /bld shop add <购买价> <回收价>");
                    player.sendMessage("§7手持要上架的物品，购买价/回收价设为0表示禁用该方向");
                    return;
                }
                ItemStack hand = player.getInventory().getItemInMainHand();
                if (hand.getType().isAir()) { player.sendMessage("§c❌ 请手持要上架的物品!"); return; }
                if (selectionManager.isWand(hand)) { player.sendMessage("§c❌ 选区工具不可上架!"); return; }
                double buyPrice, sellPrice;
                try { buyPrice = Double.parseDouble(args[2]); sellPrice = Double.parseDouble(args[3]); }
                catch (NumberFormatException e) { player.sendMessage("§c价格必须是数字!"); return; }
                if (buyPrice < 0 || sellPrice < 0) { player.sendMessage("§c价格不能为负!"); return; }
                if (buyPrice == 0 && sellPrice == 0) { player.sendMessage("§c购买价和回收价不能都为0!"); return; }

                ServerShopItem item = serverShopManager.addItem(hand, buyPrice, sellPrice);
                player.sendMessage("§a✅ 已上架 §f" + getItemDisplay(hand) + " §a到官方商店!");
                player.sendMessage("§7  购买价: §e" + (buyPrice > 0 ? String.format("%.2f ⛃", buyPrice) : "禁用"));
                player.sendMessage("§7  回收价: §e" + (sellPrice > 0 ? String.format("%.2f ⛃", sellPrice) : "禁用"));
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
            }
            default -> {
                player.sendMessage("§c用法:");
                player.sendMessage("§7  /bld shop §f- 打开官方商店");
                if (player.hasPermission("bailingdi.admin"))
                    player.sendMessage("§7  /bld shop add <购买价> <回收价> §f- 手持物品上架");
            }
        }
    }

    private String getItemDisplay(ItemStack item) {
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName())
            return item.getItemMeta().displayName().toString();
        return item.getType().name().toLowerCase().replace("_", " ");
    }

    // ==================== Tab 补全 ====================
    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        List<String> out = new ArrayList<>();
        boolean isOp = sender.hasPermission("bailingdi.admin");

        if (args.length == 1) {
            for (String s : List.of(
                    "help", "market", "shop", "trade", "sell",
                    "balance", "bal", "money", "pay", "setbal", "baltop",
                    "claim", "dimension", "dim", "tpworld", "reload", "save",
                    "cd", "clan", "title"))
                if (s.startsWith(args[0].toLowerCase())) out.add(s);
        }

        else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "claim" -> out.addAll(filter(List.of(
                        "gui","wand","create","info","list","tp","remove","trust","untrust","op"), args[1]));
                case "dimension","dim" -> out.addAll(filter(List.of("create","list"), args[1]));
                case "tpworld" -> Bukkit.getWorlds().forEach(w -> {
                    if (w.getName().toLowerCase().startsWith(args[1].toLowerCase())) out.add(w.getName()); });
                case "pay","setbal" -> Bukkit.getOnlinePlayers().forEach(p -> {
                    if (p.getName().toLowerCase().startsWith(args[1].toLowerCase())) out.add(p.getName()); });
                case "shop" -> { if (isOp) out.addAll(filter(List.of("add"), args[1])); }
                case "baltop" -> { if (isOp) out.addAll(filter(List.of("all"), args[1])); }
                case "clan" -> out.addAll(filter(List.of("accept"), args[1]));
                case "title" -> {
                    if (isOp) out.addAll(filter(List.of(
                            "info","clear","set","add","remove",
                            "rainbow","shimmer","fire","wave","sparkle","neon",
                            "breathe","zap","matrix","frost","noeffect"
                    ), args[1]));
                }
            }
        }

        else if (args.length == 3) {
            String sub = args[0].toLowerCase();
            if ((sub.equals("dimension") || sub.equals("dim")) && args[1].equalsIgnoreCase("create"))
                out.addAll(filter(List.of("end","normal","flat","void","nether"), args[2]));
            if (sub.equals("claim") && args[1].equalsIgnoreCase("op"))
                out.addAll(filter(List.of("all","list","info","tp","remove"), args[2]));

            if (sub.equals("claim") && (args[1].equalsIgnoreCase("tp") || args[1].equalsIgnoreCase("remove"))
                    && sender instanceof Player player) {
                for (ClaimData c : claimManager.getPlayerClaims(player))
                    if (c.getName().toLowerCase().startsWith(args[2].toLowerCase())) out.add(c.getName());
            }
            if (sub.equals("claim") && (args[1].equalsIgnoreCase("trust") || args[1].equalsIgnoreCase("untrust"))) {
                for (Player p : Bukkit.getOnlinePlayers())
                    if (p.getName().toLowerCase().startsWith(args[2].toLowerCase())) out.add(p.getName());
            }
            if (sub.equals("title") && isOp) {
                String act = args[1].toLowerCase();
                if (act.equals("remove")) {
                    for (Title t : plugin.getTitleManager().getAllTitles())
                        if (t.getId().toLowerCase().startsWith(args[2].toLowerCase()))
                            out.add(t.getId());
                }
                else if (List.of("info","clear","set",
                        "rainbow","shimmer","fire","wave","sparkle","neon",
                        "breathe","zap","matrix","frost","noeffect").contains(act)) {
                    for (Player p : Bukkit.getOnlinePlayers())
                        if (p.getName().toLowerCase().startsWith(args[2].toLowerCase()))
                            out.add(p.getName());
                }
            }

            if (sub.equals("setbal") && isOp) {
                for (Player p : Bukkit.getOnlinePlayers())
                    if (p.getName().toLowerCase().startsWith(args[2].toLowerCase())) out.add(p.getName());
            }
        }

        else if (args.length == 4) {
            if (args[0].equalsIgnoreCase("claim") && args[1].equalsIgnoreCase("op")
                    && !args[2].equalsIgnoreCase("all")) {
                for (Player p : Bukkit.getOnlinePlayers())
                    if (p.getName().toLowerCase().startsWith(args[3].toLowerCase())) out.add(p.getName());
            }
        }

        else if (args.length == 5) {
            if (args[0].equalsIgnoreCase("claim") && args[1].equalsIgnoreCase("op")) {
                String opAction = args[2].toLowerCase();
                if (opAction.equals("info") || opAction.equals("tp") || opAction.equals("remove")) {
                    OfflinePlayer target = Bukkit.getOfflinePlayer(args[3]);
                    for (ClaimData c : claimManager.getPlayerClaimsByUUID(target.getUniqueId()))
                        if (c.getName().toLowerCase().startsWith(args[4].toLowerCase())) out.add(c.getName());
                }
            }
        }

        return out;
    }

    private List<String> filter(List<String> opts, String prefix) {
        List<String> r = new ArrayList<>();
        String low = prefix.toLowerCase();
        for (String o : opts) if (o.toLowerCase().startsWith(low)) r.add(o);
        return r;
    }
}