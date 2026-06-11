package com.bailingdi233.plugin.economy;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import java.util.*;

public class MarketItem {

    private final UUID id;
    private final UUID sellerUUID;
    private final String sellerName;
    private final ItemStack item;
    private final double price;
    private final double deposit;
    private final long listedTime;

    public MarketItem(UUID id, UUID sellerUUID, String sellerName, ItemStack item,
                      double price, double deposit, long listedTime) {
        this.id = id;
        this.sellerUUID = sellerUUID;
        this.sellerName = sellerName;
        this.item = item;
        this.price = price;
        this.deposit = deposit;
        this.listedTime = listedTime;
    }

    public UUID getId() { return id; }
    public UUID getSellerUUID() { return sellerUUID; }
    public String getSellerName() { return sellerName; }
    public ItemStack getItem() { return item.clone(); }
    public double getPrice() { return price; }
    public double getDeposit() { return deposit; }
    public long getListedTime() { return listedTime; }

    public Map<String, Object> serialize() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id.toString());
        map.put("seller-uuid", sellerUUID.toString());
        map.put("seller-name", sellerName);
        map.put("item", item.serialize());
        map.put("price", price);
        map.put("deposit", deposit);
        map.put("listed-time", listedTime);
        return map;
    }

    public static MarketItem deserialize(ConfigurationSection section) {
        if (section == null) return null;
        try {
            UUID id = UUID.fromString(section.getString("id"));
            UUID sellerUUID = UUID.fromString(section.getString("seller-uuid"));
            String sellerName = section.getString("seller-name");
            ItemStack item = ItemStack.deserialize(
                    section.getConfigurationSection("item").getValues(false));
            double price = section.getDouble("price");
            double deposit = section.getDouble("deposit", 0); // 兼容旧数据
            long listedTime = section.getLong("listed-time");
            return new MarketItem(id, sellerUUID, sellerName, item, price, deposit, listedTime);
        } catch (Exception e) {
            return null;
        }
    }
}
