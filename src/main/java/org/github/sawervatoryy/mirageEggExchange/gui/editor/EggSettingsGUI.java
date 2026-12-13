package org.github.sawervatoryy.mirageEggExchange.gui.editor;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.egg.EggRates;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Изменение стоимости одного яйца. */
final class EggSettingsGUI extends EditorMenu {
    private static final int ROW = 10;
    private final EggTarget target;
    private final int page;

    EggSettingsGUI(MirageEggExchange plugin, Player player, EggTarget target, int page) {
        super(plugin, player, 27, "&#00ACFFСтоимость яйца");
        this.target = target;
        this.page = page;
    }

    /** @return 0, если запись уже удалена */
    private int value() {
        return switch (target) {
            case EggTarget.Default ignored -> draft().defaultValue;
            case EggTarget.Vanilla(Material material) -> draft().vanilla.getOrDefault(material, 0);
            case EggTarget.Custom(String id) ->
                    draft().custom.containsKey(id) ? draft().custom.get(id).value() : 0;
        };
    }

    private void set(int value) {
        switch (target) {
            case EggTarget.Default ignored -> draft().defaultValue = value;
            case EggTarget.Vanilla(Material material) -> draft().vanilla.replace(material, value);
            case EggTarget.Custom(String id) -> draft().custom.computeIfPresent(id,
                    (key, egg) -> new EggRates.CustomEgg(key, egg.template(), value));
        }
    }

    @Override
    protected void render() {
        fill();
        button(22, Material.ARROW, "&#00ACFF‹ Назад", List.of());
        if (value() == 0) {
            return;
        }
        inventory.setItem(4, switch (target) {
            case EggTarget.Default ignored -> new ItemStack(Material.EGG);
            case EggTarget.Vanilla(Material material) -> new ItemStack(material);
            case EggTarget.Custom(String id) -> draft().custom.get(id).template().stack();
        });
        numberRow(ROW, "Очки за яйцо", value());
        if (!(target instanceof EggTarget.Default)) {
            button(26, Material.TNT, "&#00ACFFУдалить из списка", List.of("&fБудет действовать базовый курс"));
        }
    }

    @Override
    void onButton(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        if (slot == 22 || value() == 0) {
            openLater(new EggEditorGUI(plugin, player, page));
        } else if (slot == 26 && !(target instanceof EggTarget.Default)) {
            if (target instanceof EggTarget.Vanilla(Material material)) {
                draft().vanilla.remove(material);
            } else if (target instanceof EggTarget.Custom(String id)) {
                draft().custom.remove(id);
            }
            openLater(new EggEditorGUI(plugin, player, page));
        } else {
            numberClick(slot, ROW, value(), this::set);
        }
    }
}
