package org.github.sawervatoryy.mirageEggExchange.gui.editor;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.item.ItemTemplate;
import org.github.sawervatoryy.mirageEggExchange.util.Items;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** Главная страница редактора. */
public final class EditorMainGUI extends EditorMenu {

    public EditorMainGUI(MirageEggExchange plugin, Player player) {
        super(plugin, player, 27, "&#00ACFFРедактор обменника");
    }

    @Override
    protected void render() {
        fill();
        inventory.setItem(4, Items.withLore(draft().shard.stack(), List.of(
                "", "&#00ACFF⌈ Осколок сдачи ⌋", "&fСтоимость: &#00ACFF%points% &fочк.",
                "&fКлик с предметом на курсоре — заменить",
                "&fЛКМ/ПКМ без предмета — стоимость +1/-1"), "%points%", draft().shardPoints));
        button(11, Material.CHEST, "&#00ACFF« Награды »", List.of("&fНижний ряд меню обмена"));
        button(13, Material.EMERALD_BLOCK, "&#00ACFF« Сохранить и применить »",
                List.of("&fЗапись в eggs.yml и rewards.yml"));
        button(15, Material.ZOMBIE_SPAWN_EGG, "&#00ACFF« Курсы яиц »", List.of("&fСтоимость яиц в очках"));
        button(22, Material.BARRIER, "&#00ACFF« Отменить изменения »",
                List.of("&fВернуть то, что сейчас применено"));
    }

    @Override
    void onButton(InventoryClickEvent event) {
        clickSound();
        switch (event.getRawSlot()) {
            case 4 -> editShard(event);
            case 11 -> openLater(new RewardEditorGUI(plugin, player));
            case 13 -> plugin.saveDraft(player);
            case 15 -> openLater(new EggEditorGUI(plugin, player, 0));
            case 22 -> {
                plugin.discardDraft();
                render();
            }
            default -> {
            }
        }
    }

    private void editShard(InventoryClickEvent event) {
        ItemStack cursor = event.getCursor();
        if (!Items.isEmpty(cursor)) {
            draft().shard = ItemTemplate.of(cursor.asOne());
        } else {
            draft().shardPoints = Math.max(1, draft().shardPoints + (event.isRightClick() ? -1 : 1));
        }
        render();
    }
}
