package org.github.sawervatoryy.mirageEggExchange.gui.editor;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.gui.Menu;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.IntUnaryOperator;

/** Общая часть меню редактора: проверка прав и блокировка кражи иконок. */
abstract class EditorMenu extends Menu {

    EditorMenu(MirageEggExchange plugin, Player player, int size, String title) {
        super(plugin, player, size, title);
    }

    final EditorDraft draft() {
        return plugin.draft();
    }

    @Override
    public final void onClick(InventoryClickEvent event) {
        event.setCancelled(true);
        if (!player.hasPermission("mirageexchanger.admin")) {
            return;
        }
        if (event.getRawSlot() >= inventory.getSize()) {
            onOwnItem(event);
        } else if (event.getRawSlot() >= 0) {
            onButton(event);
        }
    }

    abstract void onButton(InventoryClickEvent event);

    /** Клик по предмету в собственном инвентаре администратора. */
    void onOwnItem(InventoryClickEvent event) {
        // Разрешаем только взять/положить предмет, чтобы его можно было перетащить в сетку.
        if (!event.isShiftClick()) {
            event.setCancelled(false);
        }
    }

    final void fill() {
        ItemStack frame = pane(Material.BLACK_STAINED_GLASS_PANE);
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, frame);
        }
    }

    /** Ряд «-10, -1, значение, +1, +10», начиная с указанного слота. */
    final void numberRow(int start, String title, int value) {
        button(start, Material.RED_CONCRETE, "&#00ACFF-10", List.of());
        button(start + 1, Material.RED_STAINED_GLASS, "&#00ACFF-1", List.of());
        button(start + 3, Material.OAK_SIGN, "&f%title%: &#00ACFF%value%",
                List.of("&fНажмите, чтобы ввести число в чат"), "%title%", title, "%value%", value);
        button(start + 5, Material.LIME_STAINED_GLASS, "&#00ACFF+1", List.of());
        button(start + 6, Material.LIME_CONCRETE, "&#00ACFF+10", List.of());
    }

    /** @return true, если клик пришёлся на числовой ряд */
    final boolean numberClick(int slot, int start, int value, java.util.function.IntConsumer setter) {
        IntUnaryOperator change = switch (slot - start) {
            case 0 -> v -> v - 10;
            case 1 -> v -> v - 1;
            case 5 -> v -> v + 1;
            case 6 -> v -> v + 10;
            default -> null;
        };
        if (change != null) {
            setter.accept(Math.clamp(change.applyAsInt(value), 1, 1_000_000));
            clickSound();
            render();
            return true;
        }
        if (slot - start != 3) {
            return false;
        }
        plugin.chatInput().await(player, "input-number",
                text -> setter.accept(Math.clamp(Integer.parseInt(text), 1, 1_000_000)), this::reopen);
        return true;
    }

    /** Черновик мог смениться после reload, поэтому меню, ссылающиеся на запись, это учитывают. */
    void reopen() {
        open();
    }
}
