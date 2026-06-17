package com.bailingdi233.plugin.velocity;

import com.bailingdi233.plugin.BaiLingDi233;
import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.*;

public class VelocityManager {

    private final BaiLingDi233 plugin;
    private final List<VelocityServer> servers = new ArrayList<>();
    private final Map<String, String> worldToServer = new HashMap<>();
    private String thisServerName = "";

    public VelocityManager(BaiLingDi233 plugin) {
        this.plugin = plugin;
        loadConfig();
    }

    public void loadConfig() {
        var cfg = plugin.getConfig();

        thisServerName = cfg.getString("velocity.this-server", "");

        worldToServer.clear();
        var mapping = cfg.getConfigurationSection("velocity.world-mapping");
        if (mapping != null) {
            for (String worldName : mapping.getKeys(false)) {
                worldToServer.put(worldName.toLowerCase(), mapping.getString(worldName, ""));
            }
        }

        servers.clear();
        List<Map<?, ?>> rawList = cfg.getMapList("velocity.servers");
        for (Map<?, ?> rawMap : rawList) {
            // 使用原始类型 Map 绕过泛型通配符问题
            @SuppressWarnings("rawtypes")
            Map raw = (Map) rawMap;
            String name = String.valueOf(raw.getOrDefault("name", "?"));
            String server = String.valueOf(raw.getOrDefault("server", "?"));
            String material = String.valueOf(raw.getOrDefault("material", "PAPER"));
            int slot = ((Number) raw.getOrDefault("slot", -1)).intValue();
            @SuppressWarnings("unchecked")
            List<String> lore = (List<String>) raw.getOrDefault("lore", List.of());
            servers.add(new VelocityServer(name, server, material, slot, lore));
        }

        plugin.getLogger().info("Velocity: " + servers.size() + " 按钮, "
                + worldToServer.size() + " 世界映射");
    }

    /** 智能传送：查世界映射，跨服或本地 */
    public boolean teleportToWorld(Player player, String worldName) {
        String targetServer = getServerForWorld(worldName);
        if (targetServer != null && !targetServer.isEmpty()
                && !targetServer.equalsIgnoreCase(thisServerName)) {
            player.sendMessage("§b🚀 正在传送到 §f" + targetServer + "§b...");
            connectToServer(player, targetServer);
            return true;
        }
        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            player.teleport(world.getSpawnLocation());
            return true;
        }
        return false;
    }

    public String getServerForWorld(String worldName) {
        return worldToServer.get(worldName.toLowerCase());
    }

    public void connectToServer(Player player, String serverName) {
        ByteArrayDataOutput out = ByteStreams.newDataOutput();
        out.writeUTF("Connect");
        out.writeUTF(serverName);
        player.sendPluginMessage(plugin, "BungeeCord", out.toByteArray());
        plugin.getLogger().info("→ 跨服: " + player.getName() + " → " + serverName);
    }

    public List<VelocityServer> getServers() { return Collections.unmodifiableList(servers); }
    public boolean isEnabled() { return true; }
    public String getThisServerName() { return thisServerName; }

    public record VelocityServer(
            String displayName,
            String serverName,
            String materialName,
            int slot,
            List<String> lore
    ) {}
}
