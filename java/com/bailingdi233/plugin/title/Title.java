package com.bailingdi233.plugin.title;

import org.bukkit.configuration.ConfigurationSection;
import java.util.*;

public class Title {
    private final String id;
    private final String display;
    private final double price;

    public Title(String id, String display, double price) {
        this.id = id; this.display = display; this.price = price;
    }
    public String getId() { return id; }
    public String getDisplay() { return display; }
    public double getPrice() { return price; }

    public Map<String, Object> serialize() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id); m.put("display", display); m.put("price", price);
        return m;
    }
    public static Title deserialize(ConfigurationSection s) {
        if (s == null) return null;
        return new Title(s.getString("id"), s.getString("display"), s.getDouble("price"));
    }
}
