package com.bailingdi233.plugin.clan;

import org.bukkit.configuration.ConfigurationSection;
import java.util.*;

public class ClanData {
    private final UUID id;
    private final String name;
    private final UUID ownerUUID;
    private final String ownerName;
    private final Set<UUID> members;
    private final long createdTime;

    public ClanData(UUID id, String name, UUID ownerUUID, String ownerName,
                    Set<UUID> members, long createdTime) {
        this.id = id;
        this.name = name;
        this.ownerUUID = ownerUUID;
        this.ownerName = ownerName;
        this.members = members != null ? members : new HashSet<>();
        this.members.add(ownerUUID);
        this.createdTime = createdTime;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public UUID getOwnerUUID() { return ownerUUID; }
    public String getOwnerName() { return ownerName; }
    public Set<UUID> getMembers() { return members; }
    public long getCreatedTime() { return createdTime; }
    public boolean isMember(UUID uuid) { return members.contains(uuid); }

    public Map<String, Object> serialize() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id.toString());
        map.put("name", name);
        map.put("owner-uuid", ownerUUID.toString());
        map.put("owner-name", ownerName);
        List<String> memList = new ArrayList<>();
        for (UUID u : members) memList.add(u.toString());
        map.put("members", memList);
        map.put("created-time", createdTime);
        return map;
    }

    public static ClanData deserialize(ConfigurationSection s) {
        if (s == null) return null;
        try {
            return new ClanData(
                    UUID.fromString(s.getString("id")),
                    s.getString("name"),
                    UUID.fromString(s.getString("owner-uuid")),
                    s.getString("owner-name"),
                    new HashSet<>(s.getStringList("members").stream().map(UUID::fromString).toList()),
                    s.getLong("created-time")
            );
        } catch (Exception e) { return null; }
    }
}
