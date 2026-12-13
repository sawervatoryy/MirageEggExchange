package org.github.sawervatoryy.mirageEggExchange.config;

import org.github.sawervatoryy.mirageEggExchange.exchange.RemainderMode;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Настройки из config.yml. */
public record Settings(boolean useGui, boolean animation, int animationStep, RemainderMode remainderMode,
                       int maxExchanges, boolean sortByPoints, int refreshSeconds,
                       Map<String, Double> multipliers) {

    public static Settings from(YamlConfiguration yaml) {
        Map<String, Double> multipliers = new LinkedHashMap<>();
        ConfigurationSection section = yaml.getConfigurationSection("multipliers");
        if (section != null) {
            section.getKeys(false).forEach(group ->
                    multipliers.put(group.toLowerCase(Locale.ROOT), Math.max(0.01, section.getDouble(group, 1.0))));
        }
        return new Settings(
                yaml.getBoolean("use-gui", true),
                yaml.getBoolean("menu-animation", true),
                Math.clamp(yaml.getInt("animation-step-ticks", 1), 1, 2),
                RemainderMode.valueOf(yaml.getString("remainder-mode", "SHARDS").toUpperCase(Locale.ROOT)),
                Math.max(1, yaml.getInt("max-exchanges-per-click", 512)),
                "POINTS".equalsIgnoreCase(yaml.getString("leaderboard.sort-by", "EGGS")),
                Math.max(5, yaml.getInt("leaderboard.refresh-seconds", 60)),
                Map.copyOf(multipliers));
    }
}
