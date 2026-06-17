package com.bailingdi233.plugin.bridge;

import com.bailingdi233.plugin.BaiLingDi233;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import java.util.*;

public class HomeBridge {

    private final BaiLingDi233 plugin;
    private Plugin homePlugin;
    private boolean enabled = false;

    public HomeBridge(BaiLingDi233 plugin) {
        this.plugin = plugin;
        homePlugin = org.bukkit.Bukkit.getPluginManager().getPlugin("HomeFromSikadi233");
        enabled = homePlugin != null && homePlugin.isEnabled();
        plugin.getLogger().info(enabled ? "联动 HomeFromSikadi233 ✅" : "联动 HomeFromSikadi233 ❌ 未安装");
    }

    public boolean isEnabled() { return enabled; }

    public int getHomeCount(Player player) {
        if (!enabled) return 0;
        try { return (int) homePlugin.getClass().getMethod("countOwnHomes", UUID.class).invoke(homePlugin, player.getUniqueId()); }
        catch (Exception e) { return 0; }
    }

    public int getMaxHomes() {
        if (!enabled) return 0;
        try { return (int) homePlugin.getClass().getMethod("getMaxOwnHomes").invoke(homePlugin); }
        catch (Exception e) { return 0; }
    }

    @SuppressWarnings("unchecked")
    public Set<String> getHomeNames(Player player) {
        if (!enabled) return Collections.emptySet();
        try { return (Set<String>) homePlugin.getClass().getMethod("getHomeNames", UUID.class).invoke(homePlugin, player.getUniqueId()); }
        catch (Exception e) { return Collections.emptySet(); }
    }

    public int getRtpCooldown() {
        if (!enabled) return 0;
        try { return (int) homePlugin.getClass().getMethod("getRtpCooldown").invoke(homePlugin); }
        catch (Exception e) { return 0; }
    }

    public int getRtpRemainingCooldown(Player player) {
        if (!enabled) return 0;
        try { return (int) homePlugin.getClass().getMethod("getRtpRemainingCooldown", UUID.class).invoke(homePlugin, player.getUniqueId()); }
        catch (Exception e) { return 0; }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Location> getWarps() {
        if (!enabled) return Collections.emptyMap();
        try { return (Map<String, Location>) homePlugin.getClass().getMethod("getWarps").invoke(homePlugin); }
        catch (Exception e) { return Collections.emptyMap(); }
    }
}
