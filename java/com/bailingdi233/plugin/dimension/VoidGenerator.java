package com.bailingdi233.plugin.dimension;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.generator.WorldInfo;
import org.jetbrains.annotations.NotNull;

import java.util.Random;

/**
 * 虚空世界生成器
 * 不生成任何方块，完全是虚空
 */
public class VoidGenerator extends ChunkGenerator {

    @Override
    public void generateNoise(
            @NotNull WorldInfo worldInfo,
            @NotNull Random random,
            int chunkX,
            int chunkZ,
            @NotNull ChunkData chunkData
    ) {
        // 完全不生成任何方块 = 虚空世界
        // 如果需要初始落脚平台，可以在 generateSurface 中处理
    }

    /**
     * 设置出生点为一个固定的平台(可选)
     */
    @Override
    public Location getFixedSpawnLocation(@NotNull World world, @NotNull Random random) {
        // 在虚空世界y=64处生成一个小平台作为出生点
        if (world.getEnvironment() == World.Environment.NORMAL) {
            return new Location(world, 0.5, 65, 0.5);
        }
        return null;
    }
}
