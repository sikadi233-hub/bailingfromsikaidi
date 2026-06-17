package com.bailingdi233.plugin;

import com.bailingdi233.plugin.bridge.HomeBridge;
import com.bailingdi233.plugin.claim.ClaimManager;
import com.bailingdi233.plugin.claim.SelectionManager;
import com.bailingdi233.plugin.clan.ClanManager;
import com.bailingdi233.plugin.dimension.DimensionCommand;
import com.bailingdi233.plugin.economy.*;
import com.bailingdi233.plugin.title.*;
import com.bailingdi233.plugin.velocity.VelocityManager;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;


import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public class BaiLingDi233 extends JavaPlugin {

    public final Map<String, Boolean> modules = new HashMap<>();

    private EconomyManager economyManager;
    private MarketGUI marketGUI;
    private TradeGUI tradeGUI;
    private ServerShopGUI serverShopGUI;
    private ServerShopManager serverShopManager;
    private TitleShopGUI titleShopGUI;
    private ClaimManager claimManager;
    private ClanManager clanManager;
    private HomeBridge homeBridge;
    private VelocityManager velocityManager;

    // 新增字段 - 称号模块相关
    private TitleManager titleManager;
    private TitleListener titleListener;

    // 其他模块（如果需要可继续添加）
    private SelectionManager selectionManager;
    private DimensionCommand dimensionCommand;

    // ========== 模块开关 ==========
    public boolean enabled(String module) {
        return modules.getOrDefault(module, true);
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        var cfg = getConfig();

        // ★ 读取模块开关
        var modSection = cfg.getConfigurationSection("modules");
        if (modSection != null) {
            for (String key : modSection.getKeys(false)) {
                modules.put(key, modSection.getBoolean(key));
            }
        }
        getLogger().info("模块: " + modules.entrySet().stream()
                .map(e -> e.getKey() + "=" + (e.getValue() ? "✓" : "✗"))
                .reduce((a, b) -> a + ", " + b).orElse("无"));

        // ===== 经济模块 =====
        if (enabled("economy")) {
            this.economyManager = new EconomyManager(this);
            this.serverShopManager = new ServerShopManager(this);
            this.marketGUI = new MarketGUI(this, economyManager);
            this.tradeGUI = new TradeGUI(this, economyManager);
            this.serverShopGUI = new ServerShopGUI(this, economyManager, serverShopManager);

            Bukkit.getPluginManager().registerEvents(marketGUI, this);
            Bukkit.getPluginManager().registerEvents(tradeGUI, this);
            Bukkit.getPluginManager().registerEvents(serverShopGUI, this);
            getLogger().info("✓ 经济模块已加载");
        }

        // ===== 领地模块 =====
        if (enabled("claim")) {
            this.claimManager = new ClaimManager(this);
            getLogger().info("✓ 领地模块已加载");
        }

        // ===== 小队模块 =====
        if (enabled("clan")) {
            this.clanManager = new ClanManager(this);
            getLogger().info("✓ 小队模块已加载");
        }

        // ===== 称号模块 =====
        if (enabled("title")) {
            this.titleManager = new TitleManager(this);
            // 假设 TitleListener 只用于称号特效显示
            this.titleListener = new TitleListener(this, titleManager);
            this.titleShopGUI = new TitleShopGUI(this, titleManager);
            Bukkit.getPluginManager().registerEvents(titleShopGUI, this);
            Bukkit.getPluginManager().registerEvents(titleListener, this);
            getLogger().info("✓ 称号模块已加载");
        }

        // ===== HFS 传送联动 =====
        if (enabled("teleport")) {
            Plugin hfsPlugin = Bukkit.getPluginManager().getPlugin("HomeFromSikadi233");
            if (hfsPlugin != null && hfsPlugin.isEnabled()) {
                this.homeBridge = new HomeBridge(this);
                getLogger().info("✓ HomeFromSikadi233 联动已激活");
            } else {
                getLogger().warning("✗ HomeFromSikadi233 未安装");
            }
        }

        // ===== Velocity 跨服 =====
        if (enabled("velocity")) {
            this.getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");
            this.velocityManager = new VelocityManager(this);
            getLogger().info("✓ Velocity 跨服模块已加载");
        }

        // ===== 主菜单 GUI =====
        Bukkit.getPluginManager().registerEvents(
                new MainMenuGUI(this, homeBridge, velocityManager, modules), this
        );

        // ===== 命令 =====
        Objects.requireNonNull(getCommand("bld")).setExecutor(new BaiLingDiCommand(this));
        Objects.requireNonNull(getCommand("cd")).setExecutor(new MainMenuCommand(this));

        getLogger().info("BaiLingDi233 启动完成!");
    }

    @Override
    public void onDisable() {
        if (economyManager != null) {
            economyManager.saveAll();   // 现在 EconomyManager 中应存在 save() 方法
        }
        getLogger().info("BaiLingDi233 已关闭");
    }

    // ========== Getters ==========
    public EconomyManager getEconomyManager() { return economyManager; }
    public MarketGUI getMarketGUI() { return marketGUI; }
    public TradeGUI getTradeGUI() { return tradeGUI; }
    public ServerShopGUI getServerShopGUI() { return serverShopGUI; }
    public ServerShopManager getServerShopManager() { return serverShopManager; }
    public ClaimManager getClaimManager() { return claimManager; }
    public ClanManager getClanManager() { return clanManager; }
    public TitleShopGUI getTitleShopGUI() { return titleShopGUI; }
    public HomeBridge getHomeBridge() { return homeBridge; }
    public VelocityManager getVelocityManager() { return velocityManager; }
    public TitleManager getTitleManager() { return titleManager; }
    public TitleListener getTitleListener() { return titleListener; }
    public SelectionManager getSelectionManager() { return selectionManager; }
    public DimensionCommand getDimensionCommand() { return dimensionCommand; }
    public Map<String, Boolean> getModules() { return modules; }

    /** 主世界竞技场判断（领地模块用） */
    public boolean isInSikadiBattleArena(Location location) {
        // TODO: 根据实际情况实现，现在返回 false 保证编译
        return false;
    }

    /** /cd 命令内部类 */
    private static class MainMenuCommand implements org.bukkit.command.CommandExecutor {
        private final BaiLingDi233 plugin;
        MainMenuCommand(BaiLingDi233 plugin) { this.plugin = plugin; }
        @Override
        public boolean onCommand(org.bukkit.command.CommandSender sender,
                                 org.bukkit.command.Command cmd, String label, String[] args) {
            if (sender instanceof org.bukkit.entity.Player player) {
                new MainMenuGUI(plugin, plugin.homeBridge, plugin.velocityManager, plugin.modules).open(player);
            }
            return true;
        }
    }
}