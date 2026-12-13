package org.github.sawervatoryy.mirageEggExchange.reward;

import org.github.sawervatoryy.mirageEggExchange.item.ItemTemplate;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Награда нижнего ряда.
 *
 * @param price  цена одного обмена в очках
 * @param amount сколько единиц выдаётся за один обмен
 * @param icon   отдельная иконка; {@code null} — используется сам предмет
 */
public record Reward(String id, int slot, RewardType type, int price, int amount,
                     ItemTemplate item, ItemTemplate icon, List<String> commands) {

    public Reward {
        price = Math.max(1, price);
        amount = Math.max(1, amount);
        commands = List.copyOf(commands);
    }

    public ItemStack displayStack() {
        return (icon != null ? icon : item).stack();
    }

    public Reward withType(RewardType value) {
        return new Reward(id, slot, value, price, amount, item, icon, commands);
    }

    public Reward withPrice(int value) {
        return new Reward(id, slot, type, value, amount, item, icon, commands);
    }

    public Reward withAmount(int value) {
        return new Reward(id, slot, type, price, value, item, icon, commands);
    }

    public Reward withItem(ItemTemplate value) {
        return new Reward(id, slot, type, price, amount, value, icon, commands);
    }

    public Reward withIcon(ItemTemplate value) {
        return new Reward(id, slot, type, price, amount, item, value, commands);
    }

    public Reward withCommands(List<String> value) {
        return new Reward(id, slot, type, price, amount, item, icon, value);
    }
}
