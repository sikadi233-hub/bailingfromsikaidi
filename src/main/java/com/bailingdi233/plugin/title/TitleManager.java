package com.bailingdi233.plugin.title;

import com.bailingdi233.plugin.BaiLingDi233;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import java.io.*;
import java.util.*;

public class TitleManager {
    private final BaiLingDi233 plugin;
    private final Map<String, Title> availableTitles = new LinkedHashMap<>();
    private final Map<UUID, Set<String>> playerTitles = new HashMap<>();
    private final Map<UUID, String> activeTitles = new HashMap<>();
    private final Map<UUID, String> customTitles = new HashMap<>();
    private final Map<UUID, Boolean> hasCustom = new HashMap<>();
    private final Set<UUID> rainbowPlayers = new HashSet<>();
    private File titlesFile, dataFile;
    private final Set<UUID> shimmerPlayers = new HashSet<>();

    private final Map<UUID, String> effects = new HashMap<>(); // player -> effectName


    public boolean isShimmer(Player p) { return "shimmer".equals(effects.get(p.getUniqueId())); }
    public String getEffect(Player p) { return effects.getOrDefault(p.getUniqueId(), "none"); }
    public void setEffect(Player target, String effect) {
        if ("none".equals(effect)) effects.remove(target.getUniqueId());
        else effects.put(target.getUniqueId(), effect);
        saveData();
    }


    public TitleManager(BaiLingDi233 plugin) {
        this.plugin = plugin;
        availableTitles.put("bailing", new Title("bailing", "§6[白澪鸟]", 50000));
        availableTitles.put("sikadi", new Title("sikadi", "§e[斯卡蒂]", 30000));
        availableTitles.put("huge", new Title("huge", "§b[胡哥]", 10000));
        availableTitles.put("ccb", new Title("ccb", "§d[草草霸]", 5000));
        load();
    }

    /** OP 添加商店称号 */
    public void addTitle(String id, String display, double price) {
        availableTitles.put(id, new Title(id, display, price));
        saveTitles();
    }

    /** OP 移除商店称号 */
    public boolean removeTitle(String id) {
        if (availableTitles.remove(id) != null) {
            saveTitles();
            return true;
        }
        return false;
    }

    private void load() {
        titlesFile = new File(plugin.getDataFolder(), "titles.yml");
        if (titlesFile.exists()) {
            var cfg = YamlConfiguration.loadConfiguration(titlesFile);
            if (cfg.contains("titles"))
                for (String k : cfg.getConfigurationSection("titles").getKeys(false)) {
                    Title t = Title.deserialize(cfg.getConfigurationSection("titles." + k));
                    if (t != null) availableTitles.put(t.getId(), t);
                }
        } else {
            saveTitles();
        }

        dataFile = new File(plugin.getDataFolder(), "title_data.yml");
        if (!dataFile.exists()) return;

        org.bukkit.configuration.file.FileConfiguration d = YamlConfiguration.loadConfiguration(dataFile);

        if (d.contains("owned"))
            for (String k : d.getConfigurationSection("owned").getKeys(false))
                playerTitles.put(UUID.fromString(k), new HashSet<>(d.getStringList("owned." + k)));

        if (d.contains("active"))
            for (String k : d.getConfigurationSection("active").getKeys(false))
                activeTitles.put(UUID.fromString(k), d.getString("active." + k));

        if (d.contains("custom"))
            for (String k : d.getConfigurationSection("custom").getKeys(false))
                customTitles.put(UUID.fromString(k), d.getString("custom." + k));

        if (d.contains("effects"))
            for (String k : d.getConfigurationSection("effects").getKeys(false))
                effects.put(UUID.fromString(k), d.getString("effects." + k));

        if (d.contains("rainbow"))
            for (String s : d.getStringList("rainbow"))
                effects.putIfAbsent(UUID.fromString(s), "rainbow");
        if (d.contains("shimmer"))
            for (String s : d.getStringList("shimmer"))
                effects.putIfAbsent(UUID.fromString(s), "shimmer");
    }


    public void saveTitles() {
        var cfg = new YamlConfiguration();
        int i = 0;
        for (Title t : availableTitles.values()) cfg.set("titles." + (i++), t.serialize());
        try { cfg.save(titlesFile); } catch (IOException e) {}
    }

    public void saveData() {
        var d = new YamlConfiguration();
        List<String> shimmerList = new ArrayList<>();
        for (UUID u : shimmerPlayers) shimmerList.add(u.toString());
        d.set("shimmer", shimmerList);
        for (var e : playerTitles.entrySet())
            d.set("owned." + e.getKey().toString(), new ArrayList<>(e.getValue()));
        for (var e : activeTitles.entrySet())
            d.set("active." + e.getKey().toString(), e.getValue());
        for (var e : customTitles.entrySet())
            d.set("custom." + e.getKey().toString(), e.getValue());
        List<String> rainbowList = new ArrayList<>();
        for (UUID u : rainbowPlayers) rainbowList.add(u.toString());
        d.set("rainbow", rainbowList);
        try { d.save(dataFile); } catch (IOException e) {}
    }

    public Collection<Title> getAllTitles() { return availableTitles.values(); }
    public Title getTitle(String id) { return availableTitles.get(id); }

    public boolean owns(Player p, String titleId) {
        return playerTitles.getOrDefault(p.getUniqueId(), Set.of()).contains(titleId);
    }

    public boolean buy(Player p, String titleId) {
        Title t = availableTitles.get(titleId);
        if (t == null || owns(p, titleId)) return false;
        playerTitles.computeIfAbsent(p.getUniqueId(), k -> new HashSet<>()).add(titleId);
        if (!activeTitles.containsKey(p.getUniqueId())) activeTitles.put(p.getUniqueId(), titleId);
        saveData();
        return true;
    }

    public void setActive(Player p, String titleId) {
        if (titleId == null) {
            activeTitles.remove(p.getUniqueId());
        } else if ("custom".equals(titleId)) {
            // 佩戴自定义：不做任何事，因为 customTitles 已存在
        } else if (owns(p, titleId)) {
            // ★ 切换到预置称号时，清除自定义称号
            customTitles.remove(p.getUniqueId());
            activeTitles.put(p.getUniqueId(), titleId);
        }
        saveData();
    }


    public String getActiveTitle(Player player) {
        String custom = customTitles.get(player.getUniqueId());
        String active = activeTitles.get(player.getUniqueId());
        if (custom != null && active == null) return custom;
        if (active != null) {
            Title t = availableTitles.get(active);
            return t != null ? t.getDisplay() : null;
        }
        return null;
    }


    public Set<String> getOwnedTitles(Player p) {
        return playerTitles.getOrDefault(p.getUniqueId(), Set.of());
    }

    public boolean ownsCustomTitle(Player p) { return customTitles.containsKey(p.getUniqueId()); }

    public void setCustomTitle(Player p, String title) {
        customTitles.put(p.getUniqueId(), title);
        activeTitles.remove(p.getUniqueId()); // ★ 清掉预置
        saveData();
    }


    public String getCustomTitle(Player p) { return customTitles.get(p.getUniqueId()); }

    public void opSetTitle(Player target, String title) {
        hasCustom.put(target.getUniqueId(), true);
        customTitles.put(target.getUniqueId(), title);
        activeTitles.put(target.getUniqueId(), "custom");
        saveData();
    }

    public void opClearTitle(Player target) {
        hasCustom.remove(target.getUniqueId());
        customTitles.remove(target.getUniqueId());
        activeTitles.remove(target.getUniqueId());
        playerTitles.remove(target.getUniqueId());
        rainbowPlayers.remove(target.getUniqueId());
        saveData();
    }

    public String getPlayerTitleInfo(Player target) {
        StringBuilder sb = new StringBuilder();
        sb.append("§e═══════ §d").append(target.getName()).append(" §e称号信息 ═══════\n");
        String active = getActiveTitle(target);
        sb.append("§7当前: ").append(active != null ? active : "§7无").append("\n");
        String custom = getCustomTitle(target);
        sb.append("§7自定义: ").append(custom != null ? custom : "§7无").append("\n");
        sb.append("§7彩虹: ").append(isRainbow(target) ? "§a开启" : "§7关闭").append("\n");
        Set<String> owned = getOwnedTitles(target);
        if (owned.isEmpty()) sb.append("§7预置: 无");
        else { sb.append("§7预置: "); for (String id : owned) { Title t = availableTitles.get(id); if (t != null) sb.append(t.getDisplay()).append(" "); } }
        return sb.toString();
    }

    public void enableRainbow(Player target) { rainbowPlayers.add(target.getUniqueId()); saveData(); }
    public void disableRainbow(Player target) { rainbowPlayers.remove(target.getUniqueId()); saveData(); }
    public boolean isRainbow(Player p) { return rainbowPlayers.contains(p.getUniqueId()); }
}
