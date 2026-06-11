package com.bailingdi233.plugin.placeholder;

import com.bailingdi233.plugin.BaiLingDi233;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

public class BldPlaceholderExpansion extends PlaceholderExpansion {

    private final BaiLingDi233 plugin;

    public BldPlaceholderExpansion(BaiLingDi233 plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "bailingdi";
    }

    @Override
    public @NotNull String getAuthor() {
        return "BaiLingDi233";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) return "0";

        return switch (params.toLowerCase()) {
            case "balance", "money", "bal" ->
                    String.format("%.2f", plugin.getEconomyManager().getBalance(player.getPlayer()));
            case "balance_raw", "money_raw", "bal_raw" ->
                    String.valueOf(plugin.getEconomyManager().getBalance(player.getPlayer()));
            case "currency" -> plugin.getEconomyManager().getCurrencySymbol();
            default -> null;
        };
    }
}
