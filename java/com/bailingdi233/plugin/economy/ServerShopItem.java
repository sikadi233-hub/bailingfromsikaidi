package com.bailingdi233.plugin.economy;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import java.util.*;

public class ServerShopItem {

    private final UUID id;
    private final ItemStack displayItem;  // 展示物品(决定外观和实际物品)
    private final double buyPrice;         // 玩家购买价格 (0=禁购)
    private final double sellPrice;        // 玩家回收价格 (0=禁收)
    private final long createdTime;

    public ServerShopItem(UUID id, ItemStack displayItem, double buyPrice, double sellPrice, long createdTime) {
        this.id = id;
        this.displayItem = displayItem.clone();
        this.displayItem.setAmount(1); // 显示数量固定为1
        this.buyPrice = buyPrice;
        this.sellPrice = sellPrice;
        this.createdTime = createdTime;
    }

    public UUID getId() { return id; }
    public ItemStack getDisplayItem() { return displayItem.clone(); }
    public double getBuyPrice() { return buyPrice; }
    public double getSellPrice() { return sellPrice; }
    public long getCreatedTime() { return createdTime; }
    public boolean canBuy() { return buyPrice > 0; }
    public boolean canSell() { return sellPrice > 0; }

    public Map<String, Object> serialize() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id.toString());
        map.put("item", displayItem.serialize());
        map.put("buy-price", buyPrice);
        map.put("sell-price", sellPrice);
        map.put("created-time", createdTime);
        return map;
    }

    @SuppressWarnings("unchecked")
    public static ServerShopItem deserialize(ConfigurationSection section) {
        if (section == null) return null;
        try {
            UUID id = UUID.fromString(section.getString("id"));
            ConfigurationSection itemSec = section.getConfigurationSection("item");
            if (itemSec == null) return null;
            ItemStack item = ItemStack.deserialize(itemSec.getValues(false));
            double buyPrice = section.getDouble("buy-price", 0);
            double sellPrice = section.getDouble("sell-price", 0);
            long createdTime = section.getLong("created-time", System.currentTimeMillis());
            return new ServerShopItem(id, item, buyPrice, sellPrice, createdTime);
        } catch (Exception e) {
            return null;
        }
    }
}
