package org.github.sawervatoryy.mirageEggExchange.util;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public final class Items {
    private Items() {
    }

    public static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir();
    }

    public static boolean isSpawnEgg(ItemStack item) {
        return !isEmpty(item) && item.getType().name().endsWith("_SPAWN_EGG");
    }

    /** Новый предмет-кнопка с названием и лором. */
    public static ItemStack named(Material material, String name, List<String> lore, Object... replacements) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(Text.color(name, replacements));
            meta.lore(lore.stream().map(line -> Text.color(line, replacements)).toList());
        });
        return item;
    }

    /** Копия предмета с дописанными строками лора (оригинал не меняется). */
    public static ItemStack withLore(ItemStack source, List<String> extra, Object... replacements) {
        ItemStack copy = source.clone();
        ItemMeta meta = copy.getItemMeta();
        if (meta == null) {
            return copy;
        }
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        extra.forEach(line -> lore.add(Text.color(line, replacements)));
        meta.lore(lore);
        copy.setItemMeta(meta);
        return copy;
    }

    public static Component name(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        return meta != null && meta.hasDisplayName()
                ? meta.displayName()
                : Component.translatable(item.getType().translationKey());
    }

    /** Выдаёт предмет; не поместившееся падает под ноги и принадлежит только игроку. */
    public static void giveOrDrop(Player player, ItemStack item) {
        if (isEmpty(item)) {
            return;
        }
        if (player.isDead()) {
            drop(player, item);
            return;
        }
        player.getInventory().addItem(item.clone()).values().forEach(left -> drop(player, left));
    }

    private static void drop(Player player, ItemStack item) {
        Location location = player.getLocation();
        player.getWorld().dropItem(location, item, dropped -> dropped.setOwner(player.getUniqueId()));
    }
}
