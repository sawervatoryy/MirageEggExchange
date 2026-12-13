package org.github.sawervatoryy.mirageEggExchange.gui.editor;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.item.ItemTemplate;
import org.github.sawervatoryy.mirageEggExchange.reward.Reward;
import org.github.sawervatoryy.mirageEggExchange.reward.RewardType;
import org.github.sawervatoryy.mirageEggExchange.util.Items;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.UUID;

/** Визуальная сетка наград: те же слоты, что и в меню игрока. */
public final class RewardEditorGUI extends EditorMenu {
    private static final int BACK = 45;
    private static final int SAVE = 49;
    private final List<Integer> rewardSlots;

    public RewardEditorGUI(MirageEggExchange plugin, Player player) {
        super(plugin, player, plugin.configs().menus().getInt("exchange.size", 54), "&#00ACFFНаграды обмена");
        this.rewardSlots = plugin.configs().menus().getIntegerList("exchange.reward-slots").stream()
                .filter(slot -> slot >= 0 && slot < inventory.getSize()).toList();
    }

    @Override
    protected void render() {
        fill();
        button(4, Material.BOOK, "&#00ACFF⌈ Как редактировать ⌋", List.of(
                "&fПеретащите предмет в свободный слот",
                "&fили Shift+ЛКМ по предмету в инвентаре",
                "&#00ACFF‹ЛКМ› &fнастройки награды",
                "&#00ACFF‹ПКМ› &fудалить"));
        for (int slot : rewardSlots) {
            Reward reward = draft().rewardAt(slot);
            if (reward == null) {
                inventory.setItem(slot, null);
                button(slot, Material.LIGHT_GRAY_STAINED_GLASS_PANE, "&fСвободный слот", List.of());
            } else {
                inventory.setItem(slot, Items.withLore(reward.displayStack(), List.of(
                        "", "&fТип: &#00ACFF%type%", "&fЦена: &#00ACFF%price%", "&fКоличество: &#00ACFF%amount%"),
                        "%type%", reward.type().title(), "%price%", reward.price(), "%amount%", reward.amount()));
            }
        }
        button(BACK, Material.ARROW, "&#00ACFF‹ Назад", List.of());
        button(SAVE, Material.EMERALD_BLOCK, "&#00ACFF« Сохранить и применить »", List.of());
    }

    @Override
    void onButton(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        if (slot == BACK) {
            openLater(new EditorMainGUI(plugin, player));
        } else if (slot == SAVE) {
            plugin.saveDraft(player);
        } else if (rewardSlots.contains(slot)) {
            Reward reward = draft().rewardAt(slot);
            if (reward == null) {
                create(slot, event.getCursor());
            } else if (event.isRightClick()) {
                draft().rewards.remove(reward.id());
                render();
            } else {
                openLater(new RewardSettingsGUI(plugin, player, reward.id()));
            }
        }
    }

    @Override
    void onOwnItem(InventoryClickEvent event) {
        if (!event.isShiftClick()) {
            super.onOwnItem(event);
            return;
        }
        rewardSlots.stream().filter(slot -> draft().rewardAt(slot) == null).findFirst()
                .ifPresent(slot -> create(slot, event.getCurrentItem()));
    }

    @Override
    public void onDrag(InventoryDragEvent event) {
        event.setCancelled(true);
        if (event.getRawSlots().size() == 1 && player.hasPermission("mirageexchanger.admin")) {
            int slot = event.getRawSlots().iterator().next();
            if (rewardSlots.contains(slot) && draft().rewardAt(slot) == null) {
                create(slot, event.getOldCursor());
            }
        }
    }

    private void create(int slot, ItemStack source) {
        if (Items.isEmpty(source)) {
            return;
        }
        String id = "reward_" + UUID.randomUUID().toString().substring(0, 6);
        draft().rewards.put(id, new Reward(id, slot, RewardType.ITEM, 10, source.getAmount(),
                ItemTemplate.of(source.asOne()), null, List.of()));
        clickSound();
        render();
    }
}
