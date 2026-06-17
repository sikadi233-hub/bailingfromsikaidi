package com.bailingdi233.plugin.economy;

import com.bailingdi233.plugin.BaiLingDi233;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * 经济事件监听 - 新玩家初始化余额等
 */
public class EconomyListener implements Listener {

    private final BaiLingDi233 plugin;
    private final EconomyManager economyManager;
    private final MarketGUI marketGUI;

    public EconomyListener(BaiLingDi233 plugin, EconomyManager economyManager, MarketGUI marketGUI) {
        this.plugin = plugin;
        this.economyManager = economyManager;
        this.marketGUI = marketGUI;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        // 如果是新玩家，给初始余额
        if (!player.hasPlayedBefore()) {
            double startingBalance = plugin.getConfig().getDouble("economy.starting-balance", 100.0);
            economyManager.setBalance(player, startingBalance);
            player.sendMessage("§a欢迎! 你获得了初始余额: " + economyManager.formatBalance(startingBalance));
        }
    }
}
