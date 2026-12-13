package org.github.sawervatoryy.mirageEggExchange.egg;

import org.github.sawervatoryy.mirageEggExchange.item.ItemTemplate;
import org.github.sawervatoryy.mirageEggExchange.util.Items;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Неизменяемый снимок курсов яиц. */
public record EggRates(int defaultValue, Map<Material, Integer> vanilla, List<CustomEgg> custom) {

    public record CustomEgg(String id, ItemTemplate template, int value) {
    }

    public EggRates {
        vanilla = Collections.unmodifiableMap(new LinkedHashMap<>(vanilla));
        custom = List.copyOf(custom);
    }

    /** Стоимость одного яйца в очках; 0 — предмет не является яйцом призыва. */
    public int valueOf(ItemStack item) {
        if (!Items.isSpawnEgg(item)) {
            return 0;
        }
        for (CustomEgg egg : custom) {
            if (egg.template().stack().isSimilar(item)) {
                return egg.value();
            }
        }
        return vanilla.getOrDefault(item.getType(), defaultValue);
    }
}
