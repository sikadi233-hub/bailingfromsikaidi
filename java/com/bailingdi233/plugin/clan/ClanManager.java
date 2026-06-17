package com.bailingdi233.plugin.clan;

import com.bailingdi233.plugin.BaiLingDi233;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;


import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ClanManager {
    private final BaiLingDi233 plugin;
    private final Map<UUID, ClanData> clans = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> playerClan = new ConcurrentHashMap<>();
    private final Map<UUID, Map<UUID, Long>> pendingInvites = new ConcurrentHashMap<>(); // invited -> {clanId -> expireTime}
    private final Set<UUID> waitingForName = new HashSet<>();
    private File file;

    public ClanManager(BaiLingDi233 plugin) {
        this.plugin = plugin;
        load();
    }

    private void load() {
        file = new File(plugin.getDataFolder(), "clans.yml");
        if (!file.exists()) { try { file.createNewFile(); } catch (IOException e) {} return; }
        var cfg = YamlConfiguration.loadConfiguration(file);
        if (cfg.contains("clans"))
            for (String k : cfg.getConfigurationSection("clans").getKeys(false)) {
                ClanData c = ClanData.deserialize(cfg.getConfigurationSection("clans." + k));
                if (c != null) { clans.put(c.getId(), c); for (UUID m : c.getMembers()) playerClan.put(m, c.getId()); }
            }
        plugin.getLogger().info("小队数据已加载: " + clans.size() + " 个小队");
    }

    public void save() {
        var cfg = new YamlConfiguration();
        int i = 0;
        for (ClanData c : clans.values()) cfg.set("clans." + (i++), c.serialize());
        try { cfg.save(file); } catch (IOException e) { plugin.getLogger().severe("保存小队失败: " + e.getMessage()); }
    }

    public ClanData create(Player owner, String name) {
        if (playerClan.containsKey(owner.getUniqueId())) return null;
        ClanData c = new ClanData(UUID.randomUUID(), name, owner.getUniqueId(), owner.getName(), new HashSet<>(), System.currentTimeMillis());
        clans.put(c.getId(), c);
        playerClan.put(owner.getUniqueId(), c.getId());
        save();
        return c;
    }

    public boolean disband(UUID clanId, Player by) {
        ClanData c = clans.get(clanId);
        if (c == null || !c.getOwnerUUID().equals(by.getUniqueId())) return false;
        for (UUID m : c.getMembers()) playerClan.remove(m);
        clans.remove(clanId);
        save();
        return true;
    }

    public ClanData getClan(UUID id) { return clans.get(id); }
    public ClanData getPlayerClan(Player p) {
        UUID clanId = playerClan.get(p.getUniqueId());
        return clanId != null ? getClan(clanId) : null;
    }

    public ClanData getClanByUUID(UUID uuid) { return getClan(playerClan.get(uuid)); }

    public void invite(Player from, Player target) {
        ClanData clan = getPlayerClan(from);
        if (clan == null || !clan.isMember(from.getUniqueId())) return;
        if (playerClan.containsKey(target.getUniqueId())) {
            from.sendMessage("§c该玩家已有小队!");
            return;
        }
        long expire = System.currentTimeMillis() + 60000; // 60秒后过期
        pendingInvites.computeIfAbsent(target.getUniqueId(), k -> new ConcurrentHashMap<>())
                .put(clan.getId(), expire);

        target.sendMessage("");
        target.sendMessage(Component.text("§b═══════ 小队邀请 ═══════"));
        target.sendMessage(Component.text("§e" + from.getName() + " §7邀请你加入小队 §b" + clan.getName()));
        target.sendMessage(
                Component.text("  §a§l[点击同意]")
                        .clickEvent(ClickEvent.runCommand("/bld clan accept " + clan.getId()))
                        .append(Component.text("  §7(60秒后过期)"))
        );
        target.sendMessage(Component.text("§b═══════════════════════"));
        target.sendMessage("");
        from.sendMessage("§a已向 §e" + target.getName() + " §a发送小队邀请");
    }


    public boolean acceptInvite(Player player, UUID clanId) {
        Map<UUID, Long> invites = pendingInvites.get(player.getUniqueId());
        if (invites == null) return false;
        Long expire = invites.get(clanId);
        if (expire == null) return false;
        if (System.currentTimeMillis() > expire) {
            invites.remove(clanId);
            player.sendMessage("§c该邀请已过期!");
            return false;
        }
        if (playerClan.containsKey(player.getUniqueId())) {
            player.sendMessage("§c你已有小队，请先退出!");
            return false;
        }
        ClanData c = clans.get(clanId);
        if (c == null) return false;
        c.getMembers().add(player.getUniqueId());
        playerClan.put(player.getUniqueId(), clanId);
        invites.remove(clanId);
        for (UUID m : c.getMembers()) {
            Player mp = org.bukkit.Bukkit.getPlayer(m);
            if (mp != null) mp.sendMessage("§a✅ " + player.getName() + " §a加入了小队 §b" + c.getName());
        }
        save();
        return true;
    }


    public boolean kick(Player by, UUID targetUUID) {
        ClanData c = getPlayerClan(by);
        if (c == null || !c.getOwnerUUID().equals(by.getUniqueId())) return false;
        if (!c.getMembers().remove(targetUUID)) return false;
        playerClan.remove(targetUUID);
        save();
        return true;
    }

    public boolean leave(Player player) {
        ClanData c = getPlayerClan(player);
        if (c == null) return false;
        if (c.getOwnerUUID().equals(player.getUniqueId())) return false;
        c.getMembers().remove(player.getUniqueId());
        playerClan.remove(player.getUniqueId());
        save();
        return true;
    }

    public Set<UUID> getPendingInvites(Player p) {
        Map<UUID, Long> invites = pendingInvites.get(p.getUniqueId());
        if (invites == null) return Collections.emptySet();
        // 清除过期的
        invites.entrySet().removeIf(e -> System.currentTimeMillis() > e.getValue());
        if (invites.isEmpty()) pendingInvites.remove(p.getUniqueId());
        return new HashSet<>(invites.keySet());
    }


    public Map<UUID, ClanData> getAllClans() { return new HashMap<>(clans); }

    public void expectNameInput(Player p) { waitingForName.add(p.getUniqueId()); }
    public boolean isWaitingForName(Player p) { return waitingForName.remove(p.getUniqueId()); }
}
