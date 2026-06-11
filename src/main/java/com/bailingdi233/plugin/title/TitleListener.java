package com.bailingdi233.plugin.title;

import com.bailingdi233.plugin.BaiLingDi233;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class TitleListener implements Listener {

    private final BaiLingDi233 plugin;
    private final TitleManager manager;
    private int tick = 0;

    public TitleListener(BaiLingDi233 plugin, TitleManager manager) {
        this.plugin = plugin;
        this.manager = manager;
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::update, 20L, 20L);
    }

    private void update() {
        tick++;
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                String title = manager.getActiveTitle(player);
                if (title == null) {
                    player.playerListName(Component.text(player.getName()));
                    continue;
                }
                Component display = render(player, title);
                player.playerListName(display.append(Component.text(" §f" + player.getName())));
            }
        });
    }

    private Component render(Player player, String title) {
        return switch (manager.getEffect(player)) {
            case "rainbow"  -> rainbow(title, tick);
            case "shimmer"  -> shimmer(title);
            case "fire"     -> fire(title);
            case "wave"     -> wave(title, tick);
            case "sparkle"  -> sparkle(title);
            case "neon"     -> neon(title, tick);
            case "breathe"  -> breathe(title);
            case "zap"      -> zap(title);
            case "matrix"   -> matrix(title);
            case "frost"    -> frost(title);
            default         -> Component.text(title);
        };
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        String title = manager.getActiveTitle(player);
        if (title == null) return;
        Component display = render(player, title);
        event.renderer((s, name, msg, v) ->
                display.append(Component.text(" ")).append(name)
                        .append(Component.text(" §7» §f")).append(msg));
    }

    @EventHandler public void onJoin(PlayerJoinEvent e) { refreshDisplay(e.getPlayer()); }
    @EventHandler public void onQuit(PlayerQuitEvent e) {}

    public void refreshDisplay(Player player) {
        String title = manager.getActiveTitle(player);
        if (title != null) {
            player.playerListName(render(player, title).append(Component.text(" §f" + player.getName())));
        } else {
            player.playerListName(Component.text("§f" + player.getName()));
        }
    }

    // ==================== 特效实现 ====================

    TextColor[] RAINBOW = {
            color(255,0,0), color(255,127,0), color(255,255,0),
            color(0,255,0), color(0,191,255), color(75,0,130), color(139,0,255)
    };

    private Component rainbow(String text, int offset) {
        return colored(text, i -> RAINBOW[(i + offset) % RAINBOW.length]);
    }

    private Component shimmer(String text) {
        int len = text.length();
        int pos = tick % (len + 8) - 4;
        return colored(text, i -> {
            int d = Math.abs(i - pos);
            return switch (d) {
                case 0 -> color(255,255,255);
                case 1 -> color(255,235,150);
                case 2 -> color(255,200,50);
                default -> color(180,150,0);
            };
        });
    }

    private Component fire(String text) {
        TextColor[] FIRE = { color(255,0,0), color(255,100,0), color(255,200,0), color(255,255,0), color(255,150,0) };
        java.util.Random rnd = new java.util.Random(tick * 31L);
        return colored(text, i -> FIRE[rnd.nextInt(FIRE.length)]);
    }

    private Component wave(String text, int offset) {
        return colored(text, i -> {
            int b = 128 + (int)(96 * Math.sin((i + offset * 1.5) * 0.6));
            return TextColor.color(b, b, 255);
        });
    }

    private Component sparkle(String text) {
        java.util.Random rnd = new java.util.Random(tick * 7L);
        int spot = rnd.nextInt(Math.max(1, text.length()));
        return colored(text, i -> i == spot ? color(255,255,255) : color(255,215,0));
    }

    private Component neon(String text, int offset) {
        return colored(text, i -> {
            boolean on = ((i + offset) % 4) < 2;
            return on ? color(255,50,255) : color(120,0,120);
        });
    }

    private Component breathe(String text) {
        double phase = (Math.sin(tick * 0.3) + 1) / 2; // 0~1
        int v = 128 + (int)(127 * phase);
        return colored(text, i -> TextColor.color(v, v, 255));
    }

    private Component zap(String text) {
        boolean flash = (tick % 6) < 2;
        return colored(text, i -> flash ? color(255,255,255) : color(100,100,255));
    }

    private Component matrix(String text) {
        java.util.Random rnd = new java.util.Random(tick * 13L);
        return colored(text, i -> {
            boolean bright = rnd.nextInt(100) < 20;
            return bright ? color(100,255,100) : color(0,160,0);
        });
    }

    private Component frost(String text) {
        java.util.Random rnd = new java.util.Random(tick * 19L);
        return colored(text, i -> {
            boolean glint = rnd.nextInt(100) < 15;
            return glint ? color(230,250,255) : color(150,200,230);
        });
    }

    // ==================== 工具 ====================

    interface ColorFn { TextColor get(int index); }

    private Component colored(String text, ColorFn fn) {
        Component result = Component.empty();
        char[] chars = text.toCharArray();
        int ci = 0;
        int i = 0;
        while (i < chars.length) {
            if (chars[i] == '§' && i + 1 < chars.length) {
                StringBuilder code = new StringBuilder();
                code.append(chars[i]); i++; code.append(chars[i]); i++;
                if ((code.charAt(1) == 'x' || code.charAt(1) == 'X') && i + 5 < chars.length) {
                    for (int j = 0; j < 6; j++) code.append(chars[i++]);
                }
                result = result.append(Component.text(code.toString()));
                continue;
            }
            result = result.append(Component.text(String.valueOf(chars[i])).color(fn.get(ci)));
            ci++; i++;
        }
        return result;
    }

    private static TextColor color(int r, int g, int b) { return TextColor.color(r, g, b); }
}
