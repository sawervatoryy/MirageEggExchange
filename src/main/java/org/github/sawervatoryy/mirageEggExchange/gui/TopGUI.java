package org.github.sawervatoryy.mirageEggExchange.gui;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.storage.PlayerStats;
import org.github.sawervatoryy.mirageEggExchange.util.Items;
import org.github.sawervatoryy.mirageEggExchange.util.Text;
import com.destroystokyo.paper.profile.PlayerProfile;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.List;

/** Расширенный топ с головами игроков. */
public final class TopGUI extends Menu {
    private static final int[] PLACES = {4, 12, 14, 20, 22, 24, 28, 30, 32, 34};
    private static final int BACK = 36;
    private static final int SELF = 40;

    public TopGUI(MirageEggExchange plugin, Player player) {
        super(plugin, player, 45, plugin.configs().menus().getString("top.title", "&#00ACFFТоп по обмену"));
    }

    @Override
    protected void render() {
        ItemStack frame = pane(Material.GRAY_STAINED_GLASS_PANE);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, frame);
        }
        List<PlayerStats> top = plugin.leaderboard().top(PLACES.length);
        for (int i = 0; i < top.size(); i++) {
            head(PLACES[i], top.get(i), i + 1);
        }
        head(SELF, new PlayerStats(player.getUniqueId(), player.getName(),
                        plugin.storage().cached(player.getUniqueId()).eggs(),
                        plugin.storage().cached(player.getUniqueId()).points()),
                plugin.leaderboard().place(player.getUniqueId()));
        button(BACK, Material.ARROW, "&#00ACFF‹ Назад", List.of());
    }

    private void head(int slot, PlayerStats stats, int place) {
        var menus = plugin.configs().menus();
        ItemStack head = Items.named(Material.PLAYER_HEAD, menus.getString("top.head-name", "%name%"),
                menus.getStringList("top.head-lore"),
                "%place%", place == 0 ? "—" : place, "%name%", stats.name(),
                "%eggs%", stats.eggs(), "%points%", Text.points(stats.points()));
        inventory.setItem(slot, head);
        PlayerProfile profile = Bukkit.createProfile(stats.uuid(), stats.name());
        // Скин может запрашиваться у Mojang, поэтому только асинхронно.
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            if (profile.complete(true) && plugin.isEnabled()) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    head.editMeta(SkullMeta.class, meta -> meta.setPlayerProfile(profile));
                    inventory.setItem(slot, head);
                });
            }
        });
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (event.getRawSlot() == BACK && plugin.configs().settings().useGui()) {
            clickSound();
            openLater(new ExchangerGUI(plugin, player));
        }
    }
}
