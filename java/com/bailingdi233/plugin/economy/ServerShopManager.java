package com.bailingdi233.plugin.economy;

import com.bailingdi233.plugin.BaiLingDi233;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ServerShopManager {

    private final BaiLingDi233 plugin;
    private final Map<UUID, ServerShopItem> items = new ConcurrentHashMap<>();
    private final List<ServerShopItem> itemList = new ArrayList<>();
    private File dataFile;

    public ServerShopManager(BaiLingDi233 plugin) {
        this.plugin = plugin;
        loadData();
    }

    private void loadData() {
        dataFile = new File(plugin.getDataFolder(), "servershop.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.getParentFile().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("无法创建商店数据文件: " + e.getMessage());
            }
            return;
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(dataFile);
        if (config.contains("items")) {
            for (String key : config.getConfigurationSection("items").getKeys(false)) {
                ServerShopItem item = ServerShopItem.deserialize(
                        config.getConfigurationSection("items." + key));
                if (item != null) {
                    items.put(item.getId(), item);
                    itemList.add(item);
                }
            }
        }
        plugin.getLogger().info("长期商店已加载: " + items.size() + " 件商品");
    }

    public void saveAll() {
        FileConfiguration config = new YamlConfiguration();
        int idx = 0;
        for (ServerShopItem item : items.values()) {
            config.set("items." + idx, item.serialize());
            idx++;
        }
        try {
            config.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("无法保存商店数据: " + e.getMessage());
        }
    }

    /**
     * 添加商品
     */
    public ServerShopItem addItem(ItemStack item, double buyPrice, double sellPrice) {
        ServerShopItem shopItem = new ServerShopItem(
                UUID.randomUUID(), item, buyPrice, sellPrice, System.currentTimeMillis());
        items.put(shopItem.getId(), shopItem);
        itemList.add(shopItem);
        return shopItem;
    }

    /**
     * 移除商品
     */
    public boolean removeItem(UUID id) {
        ServerShopItem removed = items.remove(id);
        if (removed != null) {
            itemList.remove(removed);
            return true;
        }
        return false;
    }

    /**
     * 获取商品
     */
    public ServerShopItem getItem(UUID id) {
        return items.get(id);
    }

    /**
     * 获取所有商品
     */
    public List<ServerShopItem> getAllItems() {
        return new ArrayList<>(itemList);
    }

    /**
     * 可购买的物品（按上架时间降序）
     */
    public List<ServerShopItem> getBuyableItems() {
        List<ServerShopItem> result = new ArrayList<>();
        for (ServerShopItem item : itemList) {
            if (item.canBuy()) result.add(item);
        }
        result.sort((a, b) -> Long.compare(b.getCreatedTime(), a.getCreatedTime()));
        return result;
    }

    /**
     * 可回收的物品（按上架时间降序）
     */
    public List<ServerShopItem> getSellableItems() {
        List<ServerShopItem> result = new ArrayList<>();
        for (ServerShopItem item : itemList) {
            if (item.canSell()) result.add(item);
        }
        result.sort((a, b) -> Long.compare(b.getCreatedTime(), a.getCreatedTime()));
        return result;
    }
}
