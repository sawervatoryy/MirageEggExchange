package org.github.sawervatoryy.mirageEggExchange.gui.editor;

import org.github.sawervatoryy.mirageEggExchange.egg.EggRates;
import org.github.sawervatoryy.mirageEggExchange.item.ItemTemplate;
import org.github.sawervatoryy.mirageEggExchange.reward.Reward;
import org.github.sawervatoryy.mirageEggExchange.reward.RewardBook;
import org.bukkit.Material;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/** Общий черновик администраторов. Используется только в главном потоке. */
public final class EditorDraft {
    int defaultValue;
    final Map<Material, Integer> vanilla = new LinkedHashMap<>();
    final Map<String, EggRates.CustomEgg> custom = new LinkedHashMap<>();
    final Map<String, Reward> rewards = new LinkedHashMap<>();
    ItemTemplate shard;
    int shardPoints;

    public EditorDraft(EggRates rates, RewardBook book) {
        defaultValue = rates.defaultValue();
        vanilla.putAll(rates.vanilla());
        rates.custom().forEach(egg -> custom.put(egg.id(), egg));
        book.rewards().forEach(reward -> rewards.put(reward.id(), reward));
        shard = book.shard();
        shardPoints = book.shardPoints();
    }

    public EggRates rates() {
        return new EggRates(defaultValue, vanilla, new ArrayList<>(custom.values()));
    }

    public RewardBook book() {
        return new RewardBook(shard, shardPoints, new ArrayList<>(rewards.values()));
    }

    Reward rewardAt(int slot) {
        return rewards.values().stream().filter(reward -> reward.slot() == slot).findFirst().orElse(null);
    }
}
