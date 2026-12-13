package org.github.sawervatoryy.mirageEggExchange.hook;

import org.black_ixx.playerpoints.PlayerPoints;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Донат-валюта «Мифики» через PlayerPoints. */
public final class PlayerPointsHook {
    private PlayerPointsHook() {
    }

    public static boolean available() {
        return Bukkit.getPluginManager().isPluginEnabled("PlayerPoints");
    }

    public static boolean give(Player player, int amount) {
        return available() && PlayerPoints.getInstance().getAPI().give(player.getUniqueId(), amount);
    }
}
