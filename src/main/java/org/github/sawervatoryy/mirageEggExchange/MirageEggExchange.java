package org.github.sawervatoryy.mirageEggExchange;

import org.github.sawervatoryy.mirageEggExchange.command.ExchangeCommand;
import org.github.sawervatoryy.mirageEggExchange.config.ConfigManager;
import org.github.sawervatoryy.mirageEggExchange.config.Settings;
import org.github.sawervatoryy.mirageEggExchange.egg.EggRates;
import org.github.sawervatoryy.mirageEggExchange.egg.EggValueRegistry;
import org.github.sawervatoryy.mirageEggExchange.exchange.ExchangeManager;
import org.github.sawervatoryy.mirageEggExchange.gui.ExchangerGUI;
import org.github.sawervatoryy.mirageEggExchange.gui.GuiAnimationService;
import org.github.sawervatoryy.mirageEggExchange.gui.Menu;
import org.github.sawervatoryy.mirageEggExchange.gui.editor.EditorDraft;
import org.github.sawervatoryy.mirageEggExchange.hook.MirageExpansion;
import org.github.sawervatoryy.mirageEggExchange.item.ItemSerializer;
import org.github.sawervatoryy.mirageEggExchange.leaderboard.LeaderboardService;
import org.github.sawervatoryy.mirageEggExchange.listener.ChatInputService;
import org.github.sawervatoryy.mirageEggExchange.listener.MenuListener;
import org.github.sawervatoryy.mirageEggExchange.listener.SessionListener;
import org.github.sawervatoryy.mirageEggExchange.reward.Reward;
import org.github.sawervatoryy.mirageEggExchange.reward.RewardBook;
import org.github.sawervatoryy.mirageEggExchange.reward.RewardRegistry;
import org.github.sawervatoryy.mirageEggExchange.reward.RewardType;
import org.github.sawervatoryy.mirageEggExchange.storage.StorageManager;
import org.github.sawervatoryy.mirageEggExchange.util.Items;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.stream.IntStream;

public final class MirageEggExchange extends JavaPlugin {
    private final Map<UUID, ExchangerGUI> sessions = new ConcurrentHashMap<>();
    private final AtomicBoolean refreshQueued = new AtomicBoolean();
    private ConfigManager configs;
    private EggValueRegistry eggs;
    private RewardRegistry rewards;
    private StorageManager storage;
    private LeaderboardService leaderboard;
    private ExchangeManager exchange;
    private GuiAnimationService animations;
    private ChatInputService chatInput;
    private BukkitTask leaderboardTask;
    private EditorDraft draft;

    @Override
    public void onEnable() {
        ItemSerializer serializer = new ItemSerializer();
        configs = new ConfigManager(this);
        eggs = new EggValueRegistry(serializer, getLogger());
        rewards = new RewardRegistry(serializer, getLogger());
        try {
            configs.saveDefaults();
            // Единственное синхронное чтение: при запуске, пока на сервере нет игроков.
            load(configs.readAll());
        } catch (RuntimeException exception) {
            getLogger().log(Level.SEVERE, "Ошибка в конфигурации, плагин выключен", exception);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        storage = new StorageManager(new File(getDataFolder(), "stats.db"), getLogger());
        leaderboard = new LeaderboardService(storage);
        exchange = new ExchangeManager(this);
        animations = new GuiAnimationService(this);
        chatInput = new ChatInputService(this);

        var manager = getServer().getPluginManager();
        manager.registerEvents(new MenuListener(), this);
        manager.registerEvents(new SessionListener(this), this);
        manager.registerEvents(chatInput, this);

        PluginCommand command = Objects.requireNonNull(getCommand("eggexchange"));
        ExchangeCommand executor = new ExchangeCommand(this);
        command.setExecutor(executor);
        command.setTabCompleter(executor);

        if (manager.isPluginEnabled("PlaceholderAPI")) {
            new MirageExpansion(this).register();
        }
        getServer().getOnlinePlayers().forEach(player -> storage.load(player.getUniqueId()));
        startLeaderboard();
    }

    @Override
    public void onDisable() {
        if (storage == null) {
            return;
        }
        closeMenus();
        storage.shutdown();
        configs.shutdown();
    }

    /** Закрывает все меню и возвращает яйца (в onDisable события уже не доставляются). */
    private void closeMenus() {
        List.copyOf(sessions.values()).forEach(ExchangerGUI::onClose);
        for (Player player : getServer().getOnlinePlayers()) {
            if (player.getOpenInventory().getTopInventory().getHolder() instanceof Menu) {
                player.closeInventory();
            }
        }
    }

    private void load(Map<String, String> raw) {
        var config = configs.parse("config.yml", raw.get("config.yml"));
        var lang = configs.parse("lang.yml", raw.get("lang.yml"));
        var menus = configs.parse("menus.yml", raw.get("menus.yml"));
        Settings settings = Settings.from(config);
        EggRates rates = eggs.parse(configs.parse("eggs.yml", raw.get("eggs.yml")));
        RewardBook book = rewards.parse(configs.parse("rewards.yml", raw.get("rewards.yml")));

        // Всё разобрано без ошибок — применяем разом.
        configs.apply(settings, lang, menus);
        eggs.apply(rates);
        rewards.apply(book);
        registerMultiplierPermissions(settings);
        warnAboutLoops(Bukkit.getConsoleSender());
    }

    /** Без регистрации незаданные права считались бы выданными всем операторам. */
    private void registerMultiplierPermissions(Settings settings) {
        var manager = getServer().getPluginManager();
        for (String group : settings.multipliers().keySet()) {
            String node = "mirageexchanger.multiplier." + group;
            if (manager.getPermission(node) == null) {
                manager.addPermission(new Permission(node, PermissionDefault.FALSE));
            }
        }
    }

    /** Предупреждает о наградах-яйцах, которые дороже своей цены: это бесконечный обмен. */
    private void warnAboutLoops(CommandSender sender) {
        double maxMultiplier = Math.max(1.0, configs.settings().multipliers().values().stream()
                .mapToDouble(Double::doubleValue).max().orElse(1.0));
        for (Reward reward : rewards.book().rewards()) {
            if (reward.type() == RewardType.ITEM && Items.isSpawnEgg(reward.item().stack())
                    && eggs.rates().valueOf(reward.item().stack()) * maxMultiplier * reward.amount() > reward.price()) {
                configs.send(sender, "loop-warning", "%reward%", reward.id());
            }
        }
    }

    public void reload(CommandSender sender) {
        configs.readAllAsync().whenComplete((raw, error) -> Bukkit.getScheduler().runTask(this, () -> {
            try {
                if (error != null) {
                    throw new IllegalStateException(error);
                }
                closeMenus();
                chatInput.clear();
                load(raw);
                draft = null;
                startLeaderboard();
                configs.send(sender, "reloaded");
            } catch (RuntimeException exception) {
                getLogger().log(Level.SEVERE, "Перезагрузка не выполнена", exception);
                configs.send(sender, "reload-failed");
            }
        }));
    }

    private void startLeaderboard() {
        if (leaderboardTask != null) {
            leaderboardTask.cancel();
        }
        leaderboard.sortByPoints(configs.settings().sortByPoints());
        leaderboardTask = getServer().getScheduler().runTaskTimerAsynchronously(
                this, leaderboard::refresh, 0L, configs.settings().refreshSeconds() * 20L);
    }

    /** Объединяет частые обмены в одно обновление топа. */
    public void scheduleLeaderboardRefresh() {
        if (refreshQueued.compareAndSet(false, true)) {
            getServer().getScheduler().runTaskLaterAsynchronously(this, () -> {
                refreshQueued.set(false);
                leaderboard.refresh();
            }, 40L);
        }
    }

    public EditorDraft draft() {
        if (draft == null) {
            draft = new EditorDraft(eggs.rates(), rewards.book());
        }
        return draft;
    }

    public void discardDraft() {
        draft = null;
    }

    /** Мгновенно применяет черновик и асинхронно записывает файлы. */
    public void saveDraft(Player player) {
        EggRates rates = draft().rates();
        RewardBook book = draft().book();
        String eggsYaml = eggs.toYaml(rates);
        String rewardsYaml = rewards.toYaml(book);
        eggs.apply(rates);
        rewards.apply(book);
        sessions.values().forEach(ExchangerGUI::refresh);
        warnAboutLoops(player);
        CompletableFuture.allOf(configs.saveAsync("eggs.yml", eggsYaml),
                        configs.saveAsync("rewards.yml", rewardsYaml))
                .whenComplete((ignored, error) -> {
                    if (error != null) {
                        getLogger().log(Level.SEVERE, "Ошибка сохранения", error);
                    }
                    if (isEnabled()) {
                        Bukkit.getScheduler().runTask(this,
                                () -> configs.send(player, error == null ? "saved" : "save-failed"));
                    }
                });
    }

    /** Слоты основного инвентаря и левой руки. */
    public List<Integer> eggSlots(Player player) {
        List<Integer> slots = new ArrayList<>(IntStream.range(0, 36).boxed().toList());
        slots.add(40);
        return slots;
    }

    public Map<UUID, ExchangerGUI> sessions() {
        return sessions;
    }

    public ConfigManager configs() {
        return configs;
    }

    public EggValueRegistry eggs() {
        return eggs;
    }

    public RewardRegistry rewards() {
        return rewards;
    }

    public StorageManager storage() {
        return storage;
    }

    public LeaderboardService leaderboard() {
        return leaderboard;
    }

    public ExchangeManager exchange() {
        return exchange;
    }

    public GuiAnimationService animations() {
        return animations;
    }

    public ChatInputService chatInput() {
        return chatInput;
    }
}
