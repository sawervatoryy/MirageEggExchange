package org.github.sawervatoryy.mirageEggExchange.hook;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.storage.PlayerStats;
import org.github.sawervatoryy.mirageEggExchange.util.Text;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Плейсхолдеры %mirageexchanger_...% — только из кэша. */
public final class MirageExpansion extends PlaceholderExpansion {
    private static final Pattern TOP = Pattern.compile("top_(10|[1-9])_(name|eggs)");
    private final MirageEggExchange plugin;

    public MirageExpansion(MirageEggExchange plugin) {
        this.plugin = plugin;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "mirageexchanger";
    }

    @Override
    public @NotNull String getAuthor() {
        return "sawervatoryy";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        Matcher matcher = TOP.matcher(params);
        if (matcher.matches()) {
            int place = Integer.parseInt(matcher.group(1));
            List<PlayerStats> top = plugin.leaderboard().top(place);
            if (top.size() < place) {
                return matcher.group(2).equals("name") ? "—" : "0";
            }
            PlayerStats entry = top.get(place - 1);
            return matcher.group(2).equals("name") ? entry.name() : Long.toString(entry.eggs());
        }
        if (player == null) {
            return "";
        }
        PlayerStats stats = plugin.storage().cached(player.getUniqueId());
        return switch (params) {
            case "eggs_exchanged" -> Long.toString(stats.eggs());
            case "total_points" -> Text.points(stats.points());
            case "multiplier" -> Double.toString(
                    player.getPlayer() == null ? 1.0 : plugin.exchange().multiplier(player.getPlayer()));
            case "top_place" -> Integer.toString(plugin.leaderboard().place(player.getUniqueId()));
            default -> null;
        };
    }
}
