package org.github.sawervatoryy.mirageEggExchange.item;

import org.github.sawervatoryy.mirageEggExchange.util.Text;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/** Сериализация предметов со всеми Data Components / NBT / PDC. */
public final class ItemSerializer {

    public String toBase64(ItemStack item) {
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    public ItemStack fromBase64(String data) {
        return ItemStack.deserializeBytes(Base64.getDecoder().decode(data));
    }

    /** Читает секцию вида {data: base64} или {material, name, lore, custom-model-data}. */
    public ItemTemplate read(ConfigurationSection section) {
        if (section == null) {
            throw new IllegalArgumentException("отсутствует секция предмета");
        }
        String data = section.getString("data");
        if (data != null) {
            return ItemTemplate.of(fromBase64(data));
        }
        Material material = Material.matchMaterial(section.getString("material", ""));
        if (material == null || !material.isItem() || material.isAir()) {
            throw new IllegalArgumentException("неизвестный material в " + section.getCurrentPath());
        }
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            if (section.contains("name")) {
                meta.displayName(Text.color(section.getString("name", "")));
            }
            if (section.contains("lore")) {
                meta.lore(section.getStringList("lore").stream().map(line -> Text.color(line)).toList());
            }
            if (section.contains("custom-model-data")) {
                meta.setCustomModelData(section.getInt("custom-model-data"));
            }
            if (section.getBoolean("glow")) {
                meta.setEnchantmentGlintOverride(true);
            }
        });
        return new ItemTemplate(item, new LinkedHashMap<>(section.getValues(false)));
    }

    public void write(ConfigurationSection parent, String key, ItemTemplate template) {
        Map<String, Object> values = template.readable() != null
                ? template.readable()
                : Map.of("data", toBase64(template.stack()));
        parent.createSection(key, values);
    }
}
