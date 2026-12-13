package org.github.sawervatoryy.mirageEggExchange.hook;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

/** Загружается только при установленном Vault. */
public final class VaultHook {
    private VaultHook() {
    }

    public static boolean available() {
        return Bukkit.getPluginManager().isPluginEnabled("Vault") && Access.economy() != null;
    }

    public static boolean deposit(Player player, double amount) {
        return available() && Access.economy().depositPlayer(player, amount).transactionSuccess();
    }

    private static final class Access {
        static Economy economy() {
            RegisteredServiceProvider<Economy> provider =
                    Bukkit.getServicesManager().getRegistration(Economy.class);
            return provider == null ? null : provider.getProvider();
        }
    }
}
