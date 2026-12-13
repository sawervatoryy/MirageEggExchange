package org.github.sawervatoryy.mirageEggExchange.config;

import org.github.sawervatoryy.mirageEggExchange.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/** Чтение и асинхронная запись всех YAML-файлов, доступ к настройкам, сообщениям и меню. */
public final class ConfigManager {
    private static final List<String> FILES =
            List.of("config.yml", "lang.yml", "menus.yml", "eggs.yml", "rewards.yml");

    private final JavaPlugin plugin;
    private final ExecutorService files = Executors.newSingleThreadExecutor(
            runnable -> new Thread(runnable, "MirageEggExchange-Files"));
    private Settings settings;
    private YamlConfiguration lang;
    private YamlConfiguration menus;

    public ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void saveDefaults() {
        FILES.stream()
                .filter(name -> !new File(plugin.getDataFolder(), name).exists())
                .forEach(name -> plugin.saveResource(name, false));
    }

    public Map<String, String> readAll() {
        Map<String, String> result = new HashMap<>();
        for (String name : FILES) {
            try {
                result.put(name, Files.readString(plugin.getDataFolder().toPath().resolve(name)));
            } catch (IOException exception) {
                throw new UncheckedIOException("Не удалось прочитать " + name, exception);
            }
        }
        return result;
    }

    public CompletableFuture<Map<String, String>> readAllAsync() {
        return CompletableFuture.supplyAsync(this::readAll, files);
    }

    /** Разбирает файл; отсутствующие ключи берутся из файла внутри jar. */
    public YamlConfiguration parse(String name, String content) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(content);
        } catch (InvalidConfigurationException exception) {
            throw new IllegalArgumentException("Ошибка YAML в " + name + ": " + exception.getMessage(), exception);
        }
        if (name.equals("lang.yml") || name.equals("menus.yml")) {
            try (InputStream stream = plugin.getResource(name)) {
                if (stream != null) {
                    yaml.setDefaults(YamlConfiguration.loadConfiguration(
                            new InputStreamReader(stream, StandardCharsets.UTF_8)));
                }
            } catch (IOException exception) {
                plugin.getLogger().log(Level.WARNING, "Не удалось прочитать " + name + " из jar", exception);
            }
        }
        return yaml;
    }

    public void apply(Settings newSettings, YamlConfiguration newLang, YamlConfiguration newMenus) {
        this.settings = newSettings;
        this.lang = newLang;
        this.menus = newMenus;
    }

    /** Атомарная запись через временный файл в отдельном потоке. */
    public CompletableFuture<Void> saveAsync(String name, String content) {
        return CompletableFuture.runAsync(() -> {
            Path target = plugin.getDataFolder().toPath().resolve(name);
            Path temp = target.resolveSibling(name + ".tmp");
            try {
                Files.writeString(temp, content);
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException exception) {
                throw new UncheckedIOException("Не удалось сохранить " + name, exception);
            }
        }, files);
    }

    public Settings settings() {
        return settings;
    }

    public YamlConfiguration menus() {
        return menus;
    }

    public String raw(String key) {
        return lang.getString(key, key);
    }

    public Component message(String key, Object... replacements) {
        return Text.color(raw(key), replacements);
    }

    public void send(CommandSender target, String key, Object... replacements) {
        target.sendMessage(Text.color(raw("prefix") + raw(key), replacements));
    }

    public void actionBar(Player player, String key, Object... replacements) {
        player.sendActionBar(message(key, replacements));
    }

    public void shutdown() {
        files.shutdown();
        try {
            if (!files.awaitTermination(10, TimeUnit.SECONDS)) {
                plugin.getLogger().warning("Не все файлы успели сохраниться");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
