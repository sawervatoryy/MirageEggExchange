package org.github.sawervatoryy.mirageEggExchange.reward;

import org.github.sawervatoryy.mirageEggExchange.item.ItemSerializer;
import org.github.sawervatoryy.mirageEggExchange.item.ItemTemplate;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

/** Хранит актуальные награды из rewards.yml. */
public final class RewardRegistry {
    private final ItemSerializer serializer;
    private final Logger logger;
    private volatile RewardBook book =
            new RewardBook(ItemTemplate.of(new ItemStack(Material.ECHO_SHARD)), 1, List.of());

    public RewardRegistry(ItemSerializer serializer, Logger logger) {
        this.serializer = serializer;
        this.logger = logger;
    }

    public RewardBook book() {
        return book;
    }

    public void apply(RewardBook updated) {
        this.book = updated;
    }

    public RewardBook parse(YamlConfiguration yaml) {
        ItemTemplate shard = serializer.read(yaml.getConfigurationSection("remainder-shard.item"));
        List<Reward> rewards = new ArrayList<>();
        ConfigurationSection section = yaml.getConfigurationSection("rewards");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                ConfigurationSection entry = section.getConfigurationSection(id);
                if (entry == null) {
                    continue;
                }
                try {
                    rewards.add(new Reward(id, entry.getInt("slot"),
                            RewardType.valueOf(entry.getString("type", "ITEM").toUpperCase(Locale.ROOT)),
                            entry.getInt("price", 1), entry.getInt("amount", 1),
                            serializer.read(entry.getConfigurationSection("item")),
                            entry.isConfigurationSection("icon")
                                    ? serializer.read(entry.getConfigurationSection("icon")) : null,
                            entry.getStringList("commands")));
                } catch (RuntimeException exception) {
                    logger.warning("rewards.yml: награда «" + id + "» пропущена: " + exception.getMessage());
                }
            }
        }
        return new RewardBook(shard, yaml.getInt("remainder-shard.points", 1), rewards);
    }

    public String toYaml(RewardBook source) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().setHeader(List.of("Награды обменника. type: ITEM, VAULT, PLAYER_POINTS, COMMAND."));
        ConfigurationSection shard = yaml.createSection("remainder-shard");
        shard.set("points", source.shardPoints());
        serializer.write(shard, "item", source.shard());
        ConfigurationSection rewards = yaml.createSection("rewards");
        for (Reward reward : source.rewards()) {
            ConfigurationSection entry = rewards.createSection(reward.id());
            entry.set("slot", reward.slot());
            entry.set("type", reward.type().name());
            entry.set("price", reward.price());
            entry.set("amount", reward.amount());
            serializer.write(entry, "item", reward.item());
            if (reward.icon() != null) {
                serializer.write(entry, "icon", reward.icon());
            }
            if (!reward.commands().isEmpty()) {
                entry.set("commands", reward.commands());
            }
        }
        return yaml.saveToString();
    }
}
