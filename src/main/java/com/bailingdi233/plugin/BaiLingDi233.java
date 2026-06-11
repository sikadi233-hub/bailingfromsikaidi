package com.bailingdi233.plugin;

import org.bukkit.configuration.file.FileConfiguration;
import com.bailingdi233.plugin.placeholder.BldPlaceholderExpansion;
import com.bailingdi233.plugin.claim.ClaimListener;
import com.bailingdi233.plugin.claim.ClaimManager;
import com.bailingdi233.plugin.claim.SelectionManager;
import com.bailingdi233.plugin.dimension.DimensionCommand;
import com.bailingdi233.plugin.economy.*;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import com.bailingdi233.plugin.claim.ClaimGUI;
import com.bailingdi233.plugin.claim.ClaimGUI;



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

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        mergeNewConfigOptions();  // ★ 补充新增的配置项

        economyManager = new EconomyManager(this);
        marketGUI = new MarketGUI(this, economyManager);
        tradeGUI = new TradeGUI(this, economyManager);

        serverShopManager = new ServerShopManager(this);
        serverShopGUI = new ServerShopGUI(this, economyManager, serverShopManager);

        claimManager = new ClaimManager(this);
        selectionManager = new SelectionManager(this);
        dimensionCommand = new DimensionCommand(this);
        Bukkit.getPluginManager().registerEvents(new MainMenuGUI(this), this);
        Bukkit.getPluginManager().registerEvents(new EconomyListener(this, economyManager, marketGUI), this);
        Bukkit.getPluginManager().registerEvents(new ClaimListener(this, claimManager, selectionManager), this);
        Bukkit.getPluginManager().registerEvents(marketGUI, this);
        Bukkit.getPluginManager().registerEvents(tradeGUI, this);
        Bukkit.getPluginManager().registerEvents(serverShopGUI, this);
        Bukkit.getPluginManager().registerEvents(new ClaimGUI(this, claimManager), this);
        Bukkit.getScheduler().runTaskTimerAsynchronously(this, () -> {
            economyManager.saveAll();
            claimManager.saveAll();
            if (serverShopManager != null) serverShopManager.saveAll();
        }, 3600L, 3600L); // 3分钟 = 3600 ticks

        BaiLingDiCommand mainCommand = new BaiLingDiCommand(
                this, economyManager, marketGUI, tradeGUI,
                claimManager, selectionManager, dimensionCommand,
                serverShopManager, serverShopGUI);
        getCommand("bailingdi").setExecutor(mainCommand);
        getCommand("bailingdi").setTabCompleter(mainCommand);

        getLogger().info("§a╔══════════════════════════════════╗");
        getLogger().info("§a║     BaiLingDi233 已启动!        ║");
        getLogger().info("§a║  经济✅|市场✅|长期商店✅     ║");
        getLogger().info("§a║  领地✅|维度✅                ║");
        getLogger().info("§a╚══════════════════════════════════╝");
    }

    /**
     * 将 jar 内默认 config.yml 中存在但当前 config.yml 中缺失的键自动补上
     * 已有键的值不会被覆盖
     */
    private void mergeNewConfigOptions() {
        java.io.InputStream defaultStream = getResource("config.yml");
        if (defaultStream == null) return;

        org.bukkit.configuration.file.YamlConfiguration defaultConfig =
                org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                        new java.io.InputStreamReader(defaultStream));

        FileConfiguration current = getConfig();
        boolean changed = false;

        for (String key : defaultConfig.getKeys(true)) {
            // 跳过配置段节点本身（只处理叶子键）
            if (defaultConfig.isConfigurationSection(key)) continue;
            // 已存在的键不覆盖
            if (current.contains(key)) continue;
            // 补上缺失的键
            current.set(key, defaultConfig.get(key));
            changed = true;
        }
        // 注册 PlaceholderAPI 扩展
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new BldPlaceholderExpansion(this).register();
            getLogger().info("PlaceholderAPI 扩展已注册!");
        }


        if (changed) {
            saveConfig();
            getLogger().info("检测到新配置项，已自动补充到 config.yml");
        }
    }


    @Override
    public void onDisable() {
        if (economyManager != null) economyManager.saveAll();
        if (claimManager != null) claimManager.saveAll();
        if (serverShopManager != null) serverShopManager.saveAll();
        getLogger().info("BaiLingDi233 已关闭，所有数据已保存!");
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
}
