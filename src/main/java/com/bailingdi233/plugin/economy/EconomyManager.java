package com.bailingdi233.plugin.economy;

import com.bailingdi233.plugin.BaiLingDi233;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 经济管理器 - 独立经济系统核心
 * 管理玩家余额 + 市场商品列表
 */
public class EconomyManager {

    private final BaiLingDi233 plugin;
    private final Map<UUID, Double> balances;           // 玩家余额
    private final Map<UUID, List<MarketItem>> marketItems; // 玩家上架商品
    private final List<MarketItem> allMarketItems;        // 所有市场商品

    private File dataFile;
    private FileConfiguration dataConfig;

    // 货币符号
    private final String currencySymbol = "\u26c3";  // ⛃

    public EconomyManager(BaiLingDi233 plugin) {
        this.plugin = plugin;
        this.balances = new ConcurrentHashMap<>();
        this.marketItems = new ConcurrentHashMap<>();
        this.allMarketItems = new ArrayList<>();
        loadData();
    }

    /**
     * 加载经济数据
     */
    private void loadData() {
        dataFile = new File(plugin.getDataFolder(), "economy.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.getParentFile().mkdirs();
                dataFile.createNewFile();
            } catch (IOException e) {
                plugin.getLogger().severe("无法创建经济数据文件: " + e.getMessage());
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);

        // 加载余额
        if (dataConfig.contains("balances")) {
            for (String key : dataConfig.getConfigurationSection("balances").getKeys(false)) {
                UUID uuid = UUID.fromString(key);
                double balance = dataConfig.getDouble("balances." + key);
                balances.put(uuid, balance);
            }
        }

        // 加载市场物品
        if (dataConfig.contains("market")) {
            for (String key : dataConfig.getConfigurationSection("market").getKeys(false)) {
                MarketItem item = MarketItem.deserialize(
                        dataConfig.getConfigurationSection("market." + key));
                if (item != null) {
                    allMarketItems.add(item);
                    marketItems.computeIfAbsent(item.getSellerUUID(), k -> new ArrayList<>()).add(item);
                }
            }
        }

        plugin.getLogger().info("经济数据已加载: " + balances.size()
                + " 个账户, " + allMarketItems.size() + " 件商品");
    }

    /**
     * 计算上架押金
     */
    public double calculateDeposit(double price) {
        double percent = plugin.getConfig().getDouble("economy.listing-deposit-percent", 10.0);
        return Math.max(0.01, price * percent / 100.0);
    }

    // ==================== ★ 新增：支持离线玩家的 UUID 方法 ★ ====================

    /**
     * 通过UUID获取余额（支持离线玩家）
     */
    public double getBalanceByUUID(UUID uuid) {
        return balances.getOrDefault(uuid,
                plugin.getConfig().getDouble("economy.starting-balance", 100.0));
    }

    /**
     * 通过UUID增加余额（支持离线玩家）
     */
    public void addBalanceByUUID(UUID uuid, double amount) {
        setBalanceByUUID(uuid, getBalanceByUUID(uuid) + amount);
    }

    // ==================== ★ 以上为新增代码 ★ ====================

    /**
     * OP直接通过UUID设置余额（支持离线玩家）
     */
    public boolean setBalanceByUUID(UUID uuid, double amount) {
        if (amount < 0) amount = 0;
        balances.put(uuid, amount);
        return true;
    }

    /**
     * OP直接设置玩家余额
     */
    public boolean setBalanceOp(Player player, double amount) {
        if (amount < 0) amount = 0;
        balances.put(player.getUniqueId(), amount);
        return true;
    }

    /**
     * 保存所有经济数据
     */
    public void saveAll() {
        // 备份
        if (dataFile.exists() && dataFile.length() > 0) {
            File backup = new File(plugin.getDataFolder(), "economy_backup.yml");
            try {
                java.nio.file.Files.copy(dataFile.toPath(), backup.toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                plugin.getLogger().warning("备份经济数据失败: " + e.getMessage());
            }
        }

        dataConfig = new YamlConfiguration();
        for (Map.Entry<UUID, Double> entry : balances.entrySet()) {
            dataConfig.set("balances." + entry.getKey().toString(), entry.getValue());
        }
        dataConfig.set("market", null);
        int index = 0;
        for (MarketItem item : allMarketItems) {
            dataConfig.set("market." + index, item.serialize());
            index++;
        }
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().severe("无法保存经济数据: " + e.getMessage());
        }
    }

    public Map<UUID, Double> getAllBalances() {
        return new HashMap<>(balances);
    }

    // ============ 余额相关 ============

    public double getBalance(Player player) {
        return balances.getOrDefault(player.getUniqueId(),
                plugin.getConfig().getDouble("economy.starting-balance", 100.0));
    }

    public void setBalance(Player player, double amount) {
        balances.put(player.getUniqueId(), Math.max(0, amount));
    }

    public void addBalance(Player player, double amount) {
        setBalance(player, getBalance(player) + amount);
    }

    public boolean withdraw(Player player, double amount) {
        double current = getBalance(player);
        if (current < amount) return false;
        setBalance(player, current - amount);
        return true;
    }

    public String formatBalance(double amount) {
        return String.format("%s%.2f", currencySymbol, amount);
    }

    public String getCurrencySymbol() {
        return currencySymbol;
    }

    // ============ 市场相关 ============

    /**
     * 上架商品
     */
    public MarketItem listItem(Player seller, org.bukkit.inventory.ItemStack itemStack,
                               double price, double deposit) {
        MarketItem marketItem = new MarketItem(
                UUID.randomUUID(),
                seller.getUniqueId(),
                seller.getName(),
                itemStack.clone(),
                price,
                deposit,
                System.currentTimeMillis()
        );
        allMarketItems.add(marketItem);
        marketItems.computeIfAbsent(seller.getUniqueId(), k -> new ArrayList<>()).add(marketItem);
        return marketItem;
    }

    /**
     * 下架/购买商品
     */
    public boolean removeItem(UUID itemId) {
        MarketItem toRemove = null;
        for (MarketItem item : allMarketItems) {
            if (item.getId().equals(itemId)) {
                toRemove = item;
                break;
            }
        }
        if (toRemove != null) {
            allMarketItems.remove(toRemove);
            List<MarketItem> sellerItems = marketItems.get(toRemove.getSellerUUID());
            if (sellerItems != null) {
                sellerItems.remove(toRemove);
            }
            return true;
        }
        return false;
    }

    public MarketItem getMarketItem(UUID itemId) {
        for (MarketItem item : allMarketItems) {
            if (item.getId().equals(itemId)) {
                return item;
            }
        }
        return null;
    }

    public List<MarketItem> getAllMarketItems() {
        return new ArrayList<>(allMarketItems);
    }

    public List<MarketItem> getPlayerMarketItems(Player player) {
        return marketItems.getOrDefault(player.getUniqueId(), new ArrayList<>());
    }
}
