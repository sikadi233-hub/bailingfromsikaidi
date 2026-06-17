package com.bailingdi233.plugin.placeholder;

import com.bailingdi233.plugin.BaiLingDi233;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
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
    public String onRequest(OfflinePlayer offlinePlayer, @NotNull String params) {
        if (offlinePlayer == null) return "";
        Player player = offlinePlayer.getPlayer();

        return switch (params.toLowerCase()) {
            // ===== 经济 =====
            case "balance", "money", "bal" ->
                    String.format("%.2f", plugin.getEconomyManager().getBalance(player));
            case "balance_raw", "money_raw", "bal_raw" ->
                    String.valueOf(plugin.getEconomyManager().getBalance(player));
            case "currency" ->
                    plugin.getEconomyManager().getCurrencySymbol();

            // ===== ★ 称号（新增） =====
            case "title" -> {
                if (player == null) yield "";
                String t = plugin.getTitleManager().getActiveTitle(player);
                yield t != null ? t : "";
            }
            case "title_raw" -> {
                if (player == null) yield "";
                String t = plugin.getTitleManager().getActiveTitle(player);
                // 去掉 § 颜色码，只留纯文字
                yield t != null ? t.replaceAll("§[0-9a-fk-orx]", "") : "";
            }

            default -> null;
        };
    }
}
