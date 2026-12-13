package org.github.sawervatoryy.mirageEggExchange.gui.editor;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.egg.EggRates;
import org.github.sawervatoryy.mirageEggExchange.item.ItemTemplate;
import org.github.sawervatoryy.mirageEggExchange.util.Items;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Список курсов яиц с пагинацией. */
public final class EggEditorGUI extends EditorMenu {
    private static final int PAGE_SIZE = 45;
    private final List<EggTarget> shown = new ArrayList<>();
    private int page;

    public EggEditorGUI(MirageEggExchange plugin, Player player, int page) {
        super(plugin, player, 54, "&#00ACFFКурсы яиц");
        this.page = page;
    }

    @Override
    protected void render() {
        fill();
        List<EggTarget> all = new ArrayList<>();
        draft().vanilla.keySet().forEach(material -> all.add(new EggTarget.Vanilla(material)));
        draft().custom.keySet().forEach(id -> all.add(new EggTarget.Custom(id)));
        page = Math.clamp(page, 0, Math.max(0, (all.size() - 1) / PAGE_SIZE));
        shown.clear();
        shown.addAll(all.subList(page * PAGE_SIZE, Math.min(all.size(), (page + 1) * PAGE_SIZE)));

        for (int slot = 0; slot < PAGE_SIZE; slot++) {
            inventory.setItem(slot, null);
        }
        for (int slot = 0; slot < shown.size(); slot++) {
            ItemStack icon;
            int value;
            if (shown.get(slot) instanceof EggTarget.Vanilla(Material material)) {
                icon = new ItemStack(material);
                value = draft().vanilla.get(material);
            } else {
                EggRates.CustomEgg egg = draft().custom.get(((EggTarget.Custom) shown.get(slot)).id());
                icon = egg.template().stack();
                value = egg.value();
            }
            inventory.setItem(slot, Items.withLore(icon,
                    List.of("", "&fСтоимость: &#00ACFF%value%", "&fНажмите для настройки"), "%value%", value));
        }
        button(45, Material.ARROW, "&#00ACFF‹ Предыдущая", List.of());
        button(46, Material.OAK_DOOR, "&#00ACFFВ меню редактора", List.of());
        button(48, Material.EGG, "&fПрочие яйца: &#00ACFF%value%", List.of("&fБазовый курс default-egg-value"),
                "%value%", draft().defaultValue);
        button(49, Material.HOPPER, "&#00ACFF« Добавить яйцо из руки »",
                List.of("&fТакже можно нажать на яйцо в инвентаре"));
        button(50, Material.EMERALD_BLOCK, "&#00ACFF« Сохранить и применить »", List.of());
        button(53, Material.ARROW, "&#00ACFFСледующая ›", List.of());
    }

    @Override
    void onButton(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        if (slot < shown.size()) {
            openLater(new EggSettingsGUI(plugin, player, shown.get(slot), page));
            return;
        }
        clickSound();
        switch (slot) {
            case 45 -> {
                page--;
                render();
            }
            case 53 -> {
                page++;
                render();
            }
            case 46 -> openLater(new EditorMainGUI(plugin, player));
            case 48 -> openLater(new EggSettingsGUI(plugin, player, new EggTarget.Default(), page));
            case 49 -> add(player.getInventory().getItemInMainHand());
            case 50 -> plugin.saveDraft(player);
            default -> {
            }
        }
    }

    @Override
    void onOwnItem(InventoryClickEvent event) {
        add(event.getCurrentItem());
    }

    private void add(ItemStack source) {
        if (!Items.isSpawnEgg(source)) {
            plugin.configs().send(player, "not-spawn-egg");
            return;
        }
        ItemStack egg = source.asOne();
        EggTarget target;
        if (egg.isSimilar(new ItemStack(egg.getType()))) {
            draft().vanilla.putIfAbsent(egg.getType(), draft().defaultValue);
            target = new EggTarget.Vanilla(egg.getType());
        } else {
            String id = draft().custom.values().stream()
                    .filter(known -> known.template().stack().isSimilar(egg))
                    .map(EggRates.CustomEgg::id).findFirst()
                    .orElseGet(() -> "egg_" + UUID.randomUUID().toString().substring(0, 6));
            draft().custom.putIfAbsent(id,
                    new EggRates.CustomEgg(id, ItemTemplate.of(egg), draft().defaultValue));
            target = new EggTarget.Custom(id);
        }
        openLater(new EggSettingsGUI(plugin, player, target, page));
    }
}
