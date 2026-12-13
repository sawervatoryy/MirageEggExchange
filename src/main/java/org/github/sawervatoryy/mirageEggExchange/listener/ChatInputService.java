package org.github.sawervatoryy.mirageEggExchange.listener;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Ввод значений для редактора через чат. */
public final class ChatInputService implements Listener {

    private record Pending(Consumer<String> handler, Runnable reopen) {
    }

    private final MirageEggExchange plugin;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public ChatInputService(MirageEggExchange plugin) {
        this.plugin = plugin;
    }

    public void await(Player player, String promptKey, Consumer<String> handler, Runnable reopen) {
        Pending request = new Pending(handler, reopen);
        pending.put(player.getUniqueId(), request);
        Bukkit.getScheduler().runTask(plugin, () -> player.closeInventory());
        plugin.configs().send(player, promptKey);
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (pending.remove(player.getUniqueId(), request) && player.isOnline()) {
                plugin.configs().send(player, "input-timeout");
            }
        }, 20L * 60);
    }

    public void clear() {
        pending.clear();
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Pending request = pending.remove(player.getUniqueId());
        if (request == null) {
            return;
        }
        event.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || !player.hasPermission("mirageexchanger.admin")) {
                return;
            }
            if (!text.equalsIgnoreCase("отмена")) {
                try {
                    request.handler().accept(text);
                } catch (IllegalArgumentException exception) {
                    plugin.configs().send(player, "input-invalid");
                }
            }
            request.reopen().run();
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pending.remove(event.getPlayer().getUniqueId());
    }
}
