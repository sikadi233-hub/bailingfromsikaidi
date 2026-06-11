package com.bailingdi233.plugin.dimension;

import com.bailingdi233.plugin.BaiLingDi233;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.*;

public class DimensionCommand {

    private final BaiLingDi233 plugin;

    public DimensionCommand(BaiLingDi233 plugin) {
        this.plugin = plugin;
    }

    @SuppressWarnings({"removal", "deprecation"})
    public boolean createDimension(org.bukkit.entity.Player player, String type, String name) {
        if (!player.hasPermission("bailingdi.dimension.create")) {
            player.sendMessage(Component.text("§c❌ 你没有创建维度的权限!").color(TextColor.color(0xFF5555)));
            return false;
        }
        if (Bukkit.getWorld(name) != null) {
            player.sendMessage(Component.text("§c❌ 世界 '" + name + "' 已经存在!"));
            return false;
        }

        World.Environment env;
        WorldType wtype;
        boolean structs = true;
        org.bukkit.generator.ChunkGenerator gen = null;

        switch (type.toLowerCase()) {
            case "end"    -> { env = World.Environment.THE_END;  wtype = WorldType.NORMAL; }
            case "normal" -> { env = World.Environment.NORMAL;   wtype = WorldType.NORMAL; }
            case "flat"   -> { env = World.Environment.NORMAL;   wtype = WorldType.FLAT; }
            case "void"   -> { env = World.Environment.NORMAL;   wtype = WorldType.NORMAL;
                gen = new VoidGenerator(); structs = false; }
            case "nether" -> { env = World.Environment.NETHER;   wtype = WorldType.NORMAL; }
            default -> {
                player.sendMessage(Component.text("§c❌ 未知类型! 可选: end, normal, flat, void, nether"));
                return false;
            }
        }

        player.sendMessage(Component.text("§e⏳ 正在生成维度 §6" + name + " §e(类型: §6" + type + "§e)..."));

        World world;
        try {
            WorldCreator c = new WorldCreator(name);
            c.environment(env);
            c.type(wtype);
            c.generateStructures(structs);
            if (gen != null) c.generator(gen);
            world = c.createWorld();
        } catch (Exception e) {
            player.sendMessage(Component.text("§c❌ 创建失败: " + e.getMessage()));
            plugin.getLogger().severe("创建维度失败: " + e.getMessage());
            return false;
        }

        if (world == null) {
            player.sendMessage(Component.text("§c❌ 创建失败!"));
            return false;
        }

        if (type.equalsIgnoreCase("void")) {
            Location sp = world.getSpawnLocation();
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    world.getBlockAt(sp.getBlockX() + x, sp.getBlockY(), sp.getBlockZ() + z)
                            .setType(Material.BEDROCK);
        }

        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, true);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, true);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, !type.equalsIgnoreCase("void"));

        String tpCmd = "/bld tpworld " + name;

        player.sendMessage(Component.text(""));
        player.sendMessage(Component.text("§a╔══════════════════════════════════╗"));
        player.sendMessage(Component.text("§a║  ✅ 维度创建成功!               §a║"));
        player.sendMessage(Component.text("§a║  名称: §f" + name + "               §a║"));
        player.sendMessage(Component.text("§a║  类型: §f" + type.toUpperCase() + "               §a║"));
        player.sendMessage(
                Component.text("§a║  传送: §f")
                        .append(Component.text(tpCmd)
                                .clickEvent(ClickEvent.suggestCommand(tpCmd)))
                        .append(Component.text("  §a║"))
        );
        player.sendMessage(Component.text("§a╚══════════════════════════════════╝"));
        player.sendMessage(Component.text(""));

        plugin.getLogger().info("管理员 " + player.getName() + " 创建了维度: " + name + " (" + type + ")");
        return true;
    }

    public boolean teleportToWorld(org.bukkit.entity.Player player, String worldName) {
        if (!player.hasPermission("bailingdi.dimension.create")) {
            player.sendMessage(Component.text("§c❌ 没有权限!"));
            return false;
        }
        World w = Bukkit.getWorld(worldName);
        if (w == null) {
            player.sendMessage(Component.text("§c❌ 世界 '" + worldName + "' 不存在!"));
            return false;
        }
        player.teleport(w.getSpawnLocation());
        player.sendMessage(Component.text("§a✅ 已传送到 §e" + worldName + " §a!"));
        player.sendMessage(
                Component.text("§7返回主世界: ")
                        .append(Component.text("/bld tpworld world")
                                .clickEvent(ClickEvent.suggestCommand("/bld tpworld world")))
        );
        return true;
    }

    public void listDimensions(org.bukkit.entity.Player player) {
        player.sendMessage(Component.text("§e═══════ 所有维度 ═══════"));
        for (World w : Bukkit.getWorlds()) {
            String envStr = switch (w.getEnvironment()) {
                case NORMAL -> "§a主世界";
                case NETHER -> "§c下界";
                case THE_END -> "§5末地";
                case CUSTOM -> "§d自定义";
            };
            String tpCmd = "/bld tpworld " + w.getName();
            player.sendMessage(
                    Component.text("  §7• §f" + w.getName() + " §7[" + envStr + "§7] ")
                            .append(Component.text("[§e传送§7]")
                                    .clickEvent(ClickEvent.runCommand(tpCmd)))
            );
        }
    }
}
