package org.github.sawervatoryy.mirageEggExchange.gui;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Покадровое проявление меню. */
public final class GuiAnimationService {
    private final MirageEggExchange plugin;
    private final Map<UUID, BukkitTask> running = new ConcurrentHashMap<>();

    public GuiAnimationService(MirageEggExchange plugin) {
        this.plugin = plugin;
    }

    public void play(Player player, List<Runnable> frames, int step, Runnable finish) {
        UUID uuid = player.getUniqueId();
        cancel(uuid);
        int[] index = {0};
        running.put(uuid, Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (index[0] >= frames.size()) {
                cancel(uuid);
                finish.run();
                return;
            }
            frames.get(index[0]++).run();
            String sound = index[0] % 2 == 0 ? "minecraft:block.amethyst_block.chime" : "minecraft:ui.button.click";
            player.playSound(player.getLocation(), sound, 0.35f, 0.8f + index[0] * 0.08f);
        }, 1L, step));
    }

    public void cancel(UUID uuid) {
        BukkitTask task = running.remove(uuid);
        if (task != null) {
            task.cancel();
        }
    }
}
