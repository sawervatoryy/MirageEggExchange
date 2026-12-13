package org.github.sawervatoryy.mirageEggExchange.egg;

import org.github.sawervatoryy.mirageEggExchange.item.ItemSerializer;
import org.github.sawervatoryy.mirageEggExchange.util.Items;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/** Хранит актуальные курсы из eggs.yml. */
public final class EggValueRegistry {
    private final ItemSerializer serializer;
    private final Logger logger;
    private volatile EggRates rates = new EggRates(1, Map.of(), List.of());

    public EggValueRegistry(ItemSerializer serializer, Logger logger) {
        this.serializer = serializer;
        this.logger = logger;
    }

    public EggRates rates() {
        return rates;
    }

    public void apply(EggRates updated) {
        this.rates = updated;
    }

    public EggRates parse(YamlConfiguration yaml) {
        Map<Material, Integer> vanilla = new LinkedHashMap<>();
        ConfigurationSection eggs = yaml.getConfigurationSection("eggs");
        if (eggs != null) {
            for (String key : eggs.getKeys(false)) {
                Material material = Material.matchMaterial(key);
                if (material == null || !material.name().endsWith("_SPAWN_EGG")) {
                    logger.warning("eggs.yml: «" + key + "» не является яйцом призыва, пропущено");
                    continue;
                }
                vanilla.put(material, Math.max(1, eggs.getInt(key)));
            }
        }
        List<EggRates.CustomEgg> custom = new ArrayList<>();
        ConfigurationSection section = yaml.getConfigurationSection("custom-eggs");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                try {
                    var template = serializer.read(section.getConfigurationSection(id + ".item"));
                    ItemStack stack = template.stack();
                    if (!Items.isSpawnEgg(stack)) {
                        throw new IllegalArgumentException("предмет не является яйцом призыва");
                    }
                    custom.add(new EggRates.CustomEgg(id, template, Math.max(1, section.getInt(id + ".value", 1))));
                } catch (RuntimeException exception) {
                    logger.warning("eggs.yml: кастомное яйцо «" + id + "» пропущено: " + exception.getMessage());
                }
            }
        }
        return new EggRates(Math.max(1, yaml.getInt("default-egg-value", 1)), vanilla, custom);
    }

    public String toYaml(EggRates source) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().setHeader(List.of("Курсы яиц призыва (очки обмена за 1 яйцо)."));
        yaml.set("default-egg-value", source.defaultValue());
        ConfigurationSection eggs = yaml.createSection("eggs");
        source.vanilla().forEach((material, value) -> eggs.set(material.name(), value));
        ConfigurationSection custom = yaml.createSection("custom-eggs");
        for (EggRates.CustomEgg egg : source.custom()) {
            ConfigurationSection entry = custom.createSection(egg.id());
            entry.set("value", egg.value());
            serializer.write(entry, "item", egg.template());
        }
        return yaml.saveToString();
    }
}
