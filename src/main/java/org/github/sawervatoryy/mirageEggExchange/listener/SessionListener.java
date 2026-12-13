package org.github.sawervatoryy.mirageEggExchange.listener;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.gui.ExchangerGUI;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Возврат яиц при выходе и смерти, загрузка статистики. */
public final class SessionListener implements Listener {
    private final MirageEggExchange plugin;

    public SessionListener(MirageEggExchange plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.storage().load(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        ExchangerGUI session = plugin.sessions().get(event.getPlayer().getUniqueId());
        if (session != null) {
            session.onClose();
        }
        plugin.storage().unload(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        ExchangerGUI session = plugin.sessions().get(event.getPlayer().getUniqueId());
        if (session == null) {
            return;
        }
        if (event.getKeepInventory()) {
            session.takeEggs().forEach(item -> event.getPlayer().getInventory().addItem(item).values()
                    .forEach(left -> event.getDrops().add(left)));
        } else {
            event.getDrops().addAll(session.takeEggs());
        }
    }
}
