package org.github.sawervatoryy.mirageEggExchange.item;

import org.bukkit.inventory.ItemStack;

import java.util.Map;

/**
 * Предмет из конфига. Если он был описан вручную (material/name/lore), это описание сохраняется
 * при перезаписи файла редактором; предметы из редактора пишутся в Base64.
 */
public record ItemTemplate(ItemStack stack, Map<String, Object> readable) {

    public ItemTemplate {
        stack = stack.clone();
    }

    public static ItemTemplate of(ItemStack stack) {
        return new ItemTemplate(stack, null);
    }

    @Override
    public ItemStack stack() {
        return stack.clone();
    }
}
