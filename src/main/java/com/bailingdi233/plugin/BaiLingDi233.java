package com.bailingdi233.plugin;

import com.bailingdi233.plugin.bridge.HomeBridge;
import com.bailingdi233.plugin.claim.*;
import com.bailingdi233.plugin.clan.ClanManager;
import com.bailingdi233.plugin.dimension.DimensionCommand;
import com.bailingdi233.plugin.economy.*;
import com.bailingdi233.plugin.placeholder.BldPlaceholderExpansion;
import com.bailingdi233.plugin.title.*;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.UUID;

public class BaiLingDi233 extends JavaPlugin {

    private static BaiLingDi233 instance;
    private EconomyManager economyManager;
    private ClaimManager claimManager;
    private SelectionManager selectionManager;
    private MarketGUI marketGUI;
    private TradeGUI tradeGUI;
    private DimensionCommand dimensionCommand;
    private ServerShopManager serverShopManager;
    private ServerShopGUI serverShopGUI;
    private HomeBridge homeBridge;
    private ClanManager clanManager;
    private TitleManager titleManager;
    private TitleShopGUI titleShopGUI;
    private TitleListener titleListener;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        mergeNewConfigOptions();

        // 经济
        economyManager = new EconomyManager(this);
        marketGUI = new MarketGUI(this, economyManager);
        tradeGUI = new TradeGUI(this, economyManager);
        serverShopManager = new ServerShopManager(this);
        serverShopGUI = new ServerShopGUI(this, economyManager, serverShopManager);

        // 领地
        claimManager = new ClaimManager(this);
        selectionManager = new SelectionManager(this);

        // 维度
        dimensionCommand = new DimensionCommand(this);

        // 联动
        homeBridge = new HomeBridge(this);

        // 小队
        clanManager = new ClanManager(this);

        // 称号
        titleManager = new TitleManager(this);
        titleShopGUI = new TitleShopGUI(this, titleManager);
        titleListener = new TitleListener(this, titleManager);

        // 事件
        Bukkit.getPluginManager().registerEvents(new EconomyListener(this, economyManager, marketGUI), this);
        Bukkit.getPluginManager().registerEvents(new ClaimListener(this, claimManager, selectionManager), this);
        Bukkit.getPluginManager().registerEvents(marketGUI, this);
        Bukkit.getPluginManager().registerEvents(tradeGUI, this);
        Bukkit.getPluginManager().registerEvents(serverShopGUI, this);
        Bukkit.getPluginManager().registerEvents(new ClaimGUI(this, claimManager), this);
        Bukkit.getPluginManager().registerEvents(new MainMenuGUI(this, homeBridge), this);
        Bukkit.getPluginManager().registerEvents(titleShopGUI, this);
        Bukkit.getPluginManager().registerEvents(titleListener, this);

        // 小队聊天监听
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onChat(AsyncPlayerChatEvent e) {
                if (clanManager.isWaitingForName(e.getPlayer())) {
                    e.setCancelled(true);
                    String name = e.getMessage().trim();
                    if (name.equalsIgnoreCase("cancel")) { e.getPlayer().sendMessage("§7已取消"); return; }
                    if (name.length() < 2 || name.length() > 12) { e.getPlayer().sendMessage("§c名称2-12字符!"); return; }
                    var c = clanManager.create(e.getPlayer(), name);
                    if (c == null) e.getPlayer().sendMessage("§c创建失败! 你已在其他小队中");
                    else e.getPlayer().sendMessage("§a✅ 小队 §b" + name + " §a创建成功!");
                }
            }
        }, this);

        // 命令
        BaiLingDiCommand mainCommand = new BaiLingDiCommand(
                this, economyManager, marketGUI, tradeGUI,
                claimManager, selectionManager, dimensionCommand,
                serverShopManager, serverShopGUI, homeBridge);
        getCommand("bailingdi").setExecutor(mainCommand);
        getCommand("bailingdi").setTabCompleter(mainCommand);

        getCommand("cd").setExecutor((sender, cmd, label, args) -> {
            if (sender instanceof Player player) new MainMenuGUI(this, homeBridge).open(player);
            else sender.sendMessage("§c只有玩家可用!");
            return true;
        });

        // PlaceholderAPI
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new BldPlaceholderExpansion(this).register();
            getLogger().info("PlaceholderAPI 扩展已注册!");
        }

        // 每3分钟自动保存
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, () -> {
            economyManager.saveAll();
            claimManager.saveAll();
            if (serverShopManager != null) serverShopManager.saveAll();
            if (clanManager != null) clanManager.save();
            if (titleManager != null) titleManager.saveData();
        }, 3600L, 3600L);

        getLogger().info("§a╔══════════════════════════════════╗");
        getLogger().info("§a║     BaiLingDi233 已启动!        ║");
        getLogger().info("§a║ 经济✅|商店✅|领地✅|维度✅  ║");
        getLogger().info("§a║ 小队✅|称号✅|菜单✅|联动✅  ║");
        getLogger().info("§a╚══════════════════════════════════╝");
    }

    @Override
    public void onDisable() {
        getLogger().info("正在保存数据...");
        try {
            if (economyManager != null) economyManager.saveAll();
            if (claimManager != null) claimManager.saveAll();
            if (serverShopManager != null) serverShopManager.saveAll();
            if (clanManager != null) clanManager.save();
            if (titleManager != null) titleManager.saveData();
            getLogger().info("所有数据已保存!");
        } catch (Exception e) { getLogger().severe("保存数据失败: " + e.getMessage()); }
        getLogger().info("BaiLingDi233 已关闭!");
    }

    private void mergeNewConfigOptions() {
        java.io.InputStream defaultStream = getResource("config.yml");
        if (defaultStream == null) return;
        org.bukkit.configuration.file.YamlConfiguration defaultConfig =
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                        new java.io.InputStreamReader(defaultStream));
        FileConfiguration current = getConfig();
        boolean changed = false;
        for (String key : defaultConfig.getKeys(true)) {
            if (defaultConfig.isConfigurationSection(key)) continue;
            if (current.contains(key)) continue;
            current.set(key, defaultConfig.get(key));
            changed = true;
        }
        if (changed) { saveConfig(); getLogger().info("检测到新配置项，已自动补充到 config.yml"); }
    }
    // ==================== ★ SikadiBattle 联动 ====================

    public boolean isInSikadiBattle(UUID uuid) {
        org.bukkit.plugin.Plugin sb = getServer().getPluginManager().getPlugin("SikadiBattle");
        if (sb == null || !sb.isEnabled()) return false;
        try {
            java.lang.reflect.Method getInstance = sb.getClass().getMethod("getInstance");
            Object inst = getInstance.invoke(null);
            java.lang.reflect.Method getBM = inst.getClass().getMethod("getBattleManager");
            Object bm = getBM.invoke(inst);
            java.lang.reflect.Method isInBattle = bm.getClass().getMethod("isInBattle", UUID.class);
            return (boolean) isInBattle.invoke(bm, uuid);
        } catch (Exception e) { return false; }
    }

    public boolean isInSikadiBattleArena(org.bukkit.Location loc) {
        org.bukkit.plugin.Plugin sb = getServer().getPluginManager().getPlugin("SikadiBattle");
        if (sb == null || !sb.isEnabled()) return false;
        try {
            java.lang.reflect.Method getInstance = sb.getClass().getMethod("getInstance");
            Object inst = getInstance.invoke(null);
            java.lang.reflect.Method getAM = inst.getClass().getMethod("getArenaManager");
            Object am = getAM.invoke(inst);
            java.lang.reflect.Method getAll = am.getClass().getMethod("getAllArenas");
            @SuppressWarnings("unchecked")
            java.util.Collection<?> arenas = (java.util.Collection<?>) getAll.invoke(am);
            for (Object arena : arenas) {
                java.lang.reflect.Method isInside = arena.getClass().getMethod("isInside",
                        org.bukkit.Location.class);
                if ((boolean) isInside.invoke(arena, loc)) return true;
            }
        } catch (Exception e) { return false; }
        return false;
    }


    public static BaiLingDi233 getInstance() { return instance; }
    public EconomyManager getEconomyManager() { return economyManager; }
    public ClaimManager getClaimManager() { return claimManager; }
    public SelectionManager getSelectionManager() { return selectionManager; }
    public MarketGUI getMarketGUI() { return marketGUI; }
    public TradeGUI getTradeGUI() { return tradeGUI; }
    public DimensionCommand getDimensionCommand() { return dimensionCommand; }
    public ServerShopManager getServerShopManager() { return serverShopManager; }
    public ServerShopGUI getServerShopGUI() { return serverShopGUI; }
    public HomeBridge getHomeBridge() { return homeBridge; }
    public ClanManager getClanManager() { return clanManager; }
    public TitleManager getTitleManager() { return titleManager; }
    public TitleShopGUI getTitleShopGUI() { return titleShopGUI; }
    public TitleListener getTitleListener() { return titleListener; }
}
