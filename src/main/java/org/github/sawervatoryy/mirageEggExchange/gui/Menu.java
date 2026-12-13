package org.github.sawervatoryy.mirageEggExchange.gui;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.util.Items;
import org.github.sawervatoryy.mirageEggExchange.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** Основа всех меню плагина. По умолчанию любые клики и перетаскивания запрещены. */
public abstract class Menu implements InventoryHolder {
    protected final MirageEggExchange plugin;
    protected final Player player;
    protected final Inventory inventory;

    protected Menu(MirageEggExchange plugin, Player player, int size, String title) {
        this.plugin = plugin;
        this.player = player;
        this.inventory = Bukkit.createInventory(this, size, Text.color(title));
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    public void open() {
        render();
        player.openInventory(inventory);
    }

    protected abstract void render();

    public void onClick(InventoryClickEvent event) {
        event.setCancelled(true);
    }

    public void onDrag(InventoryDragEvent event) {
        event.setCancelled(true);
    }

    public void onClose() {
    }

    /** Открывать другое меню прямо из обработчика клика нельзя — переносим на следующий тик. */
    protected void openLater(Menu menu) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && !player.isDead()) {
                menu.open();
            }
        });
    }

    protected void button(int slot, Material material, String name, List<String> lore, Object... replacements) {
        inventory.setItem(slot, Items.named(material, name, lore, replacements));
    }

    protected ItemStack pane(Material material) {
        return Items.named(material, " ", List.of());
    }

    protected void clickSound() {
        player.playSound(player.getLocation(), "minecraft:ui.button.click", 0.5f, 1.2f);
    }
}
