package org.github.sawervatoryy.mirageEggExchange.reward;

import org.github.sawervatoryy.mirageEggExchange.item.ItemTemplate;

import java.util.List;
import java.util.Optional;

/** Неизменяемый снимок rewards.yml: награды и осколок для сдачи. */
public record RewardBook(ItemTemplate shard, int shardPoints, List<Reward> rewards) {

    public RewardBook {
        shardPoints = Math.max(1, shardPoints);
        rewards = List.copyOf(rewards);
    }

    public Optional<Reward> byId(String id) {
        return rewards.stream().filter(reward -> reward.id().equalsIgnoreCase(id)).findFirst();
    }
}
