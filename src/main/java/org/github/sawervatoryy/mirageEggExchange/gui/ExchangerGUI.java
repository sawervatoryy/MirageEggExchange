package org.github.sawervatoryy.mirageEggExchange.gui;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.exchange.ExchangeCalculator;
import org.github.sawervatoryy.mirageEggExchange.reward.Reward;
import org.github.sawervatoryy.mirageEggExchange.storage.PlayerStats;
import org.github.sawervatoryy.mirageEggExchange.util.Items;
import org.github.sawervatoryy.mirageEggExchange.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Единое меню: яйца сверху, награды и топ снизу. Экземпляр = сессия обмена игрока. */
public final class ExchangerGUI extends Menu {
    private final YamlConfiguration menus;
    private final List<Integer> inputSlots;
    private final List<Integer> rewardSlots;
    private final Map<Integer, Reward> rewardsBySlot = new HashMap<>();
    private boolean animating;
    private boolean closed;

    public ExchangerGUI(MirageEggExchange plugin, Player player) {
        super(plugin, player, plugin.configs().menus().getInt("exchange.size", 54),
                plugin.configs().menus().getString("exchange.title", "&#00ACFFОбменник яиц"));
        this.menus = plugin.configs().menus();
        this.inputSlots = slots("exchange.input-slots");
        this.rewardSlots = slots("exchange.reward-slots");
    }

    private List<Integer> slots(String path) {
        return menus.getIntegerList(path).stream().filter(slot -> slot >= 0 && slot < inventory.getSize()).toList();
    }

    @Override
    public void open() {
        var settings = plugin.configs().settings();
        animating = settings.animation();
        if (!animating) {
            render();
        }
        // openInventory сначала закрывает прошлое меню, поэтому сессию регистрируем после него.
        player.openInventory(inventory);
        if (player.getOpenInventory().getTopInventory().getHolder() != this) {
            return;
        }
        plugin.sessions().put(player.getUniqueId(), this);
        if (animating) {
            plugin.animations().play(player, frames(), settings.animationStep(), () -> {
                inputSlots.forEach(slot -> inventory.setItem(slot, null));
                animating = false;
                refresh();
            });
        }
    }

    private List<Runnable> frames() {
        List<Runnable> frames = new ArrayList<>();
        chunks(frameSlots(), 6).forEach(chunk -> frames.add(() -> chunk.forEach(this::renderFrame)));
        ItemStack placeholder = pane(Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        chunks(inputSlots, 7).forEach(chunk ->
                frames.add(() -> chunk.forEach(slot -> inventory.setItem(slot, placeholder))));
        chunks(rewardSlots, 3).forEach(chunk -> frames.add(() -> {
            rebuildRewardMap();
            chunk.forEach(this::renderReward);
        }));
        frames.add(this::renderButtons);
        return frames;
    }

    private static List<List<Integer>> chunks(List<Integer> list, int size) {
        List<List<Integer>> result = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size) {
            result.add(list.subList(i, Math.min(list.size(), i + size)));
        }
        return result;
    }

    private List<Integer> frameSlots() {
        List<Integer> result = new ArrayList<>();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (!inputSlots.contains(slot) && !rewardSlots.contains(slot)) {
                result.add(slot);
            }
        }
        return result;
    }

    @Override
    protected void render() {
        frameSlots().forEach(this::renderFrame);
        refresh();
    }

    private void renderFrame(int slot) {
        Material material = Material.matchMaterial(menus.getString("exchange.frame-material", ""));
        inventory.setItem(slot, pane(material == null ? Material.GRAY_STAINED_GLASS_PANE : material));
    }

    /** Обновляет всё, что зависит от содержимого верхних слотов. */
    public void refresh() {
        if (closed || animating) {
            return;
        }
        rebuildRewardMap();
        rewardSlots.forEach(this::renderReward);
        renderButtons();
    }

    private void rebuildRewardMap() {
        rewardsBySlot.clear();
        plugin.rewards().book().rewards().stream()
                .filter(reward -> rewardSlots.contains(reward.slot()))
                .forEach(reward -> rewardsBySlot.put(reward.slot(), reward));
    }

    private void renderReward(int slot) {
        Reward reward = rewardsBySlot.get(slot);
        if (reward == null) {
            renderFrame(slot);
            return;
        }
        ExchangeCalculator.Plan plan = plugin.exchange().preview(player, reward, inventory, inputSlots, false);
        String state = !plugin.exchange().available(reward) ? "unavailable"
                : plan.sets() > 0 ? "ready" : "missing";
        inventory.setItem(slot, Items.withLore(reward.displayStack(),
                menus.getStringList("exchange.reward-lore." + state),
                "%price%", reward.price(),
                "%amount%", reward.amount(),
                "%units%", plan.sets() * reward.amount(),
                "%eggs%", plan.eggs(),
                "%shards%", plan.shards(),
                "%missing%", Text.points(Math.max(0, reward.price() * 100L - plan.total()))));
    }

    private void renderButtons() {
        long total = 0;
        var rates = plugin.eggs().rates();
        double multiplier = plugin.exchange().multiplier(player);
        for (int slot : inputSlots) {
            ItemStack item = inventory.getItem(slot);
            int value = rates.valueOf(item);
            if (value > 0) {
                total += Math.round(value * 100 * multiplier) * item.getAmount();
            }
        }
        configButton("info", "%points%", Text.points(total), "%multiplier%", multiplier);
        configButton("deposit-all");
        configButton("return");
        renderTopButton();
    }

    private void configButton(String key, Object... replacements) {
        String path = "exchange.buttons." + key;
        Material material = Material.matchMaterial(menus.getString(path + ".material", ""));
        button(menus.getInt(path + ".slot"), material == null ? Material.PAPER : material,
                menus.getString(path + ".name", key), menus.getStringList(path + ".lore"), replacements);
    }

    private void renderTopButton() {
        List<String> lore = new ArrayList<>();
        List<PlayerStats> top = plugin.leaderboard().top(10);
        String line = menus.getString("top.line", "%place%. %name%");
        for (int i = 0; i < 10; i++) {
            PlayerStats entry = i < top.size() ? top.get(i) : null;
            lore.add(entry == null
                    ? Text.apply(menus.getString("top.empty-line", "%place%. —"), "%place%", i + 1)
                    : Text.apply(line, "%place%", i + 1, "%name%", entry.name(),
                            "%eggs%", entry.eggs(), "%points%", Text.points(entry.points())));
        }
        lore.addAll(menus.getStringList("exchange.buttons.top.lore"));
        PlayerStats own = plugin.storage().cached(player.getUniqueId());
        int place = plugin.leaderboard().place(player.getUniqueId());
        String path = "exchange.buttons.top";
        Material material = Material.matchMaterial(menus.getString(path + ".material", ""));
        button(menus.getInt(path + ".slot", 49), material == null ? Material.GOLD_BLOCK : material,
                menus.getString(path + ".name", "Топ по обмену"), lore,
                "%own_place%", place == 0 ? "—" : place,
                "%own_eggs%", own.eggs(),
                "%own_points%", Text.points(own.points()));
    }

    private boolean isButton(int slot, String key) {
        return slot == menus.getInt("exchange.buttons." + key + ".slot", -1);
    }

    @Override
    public void onClick(InventoryClickEvent event) {
        if (animating || closed) {
            event.setCancelled(true);
            return;
        }
        int raw = event.getRawSlot();
        if (raw >= inventory.getSize()) {
            if (event.isShiftClick()) {
                event.setCancelled(true);
                ItemStack item = event.getCurrentItem();
                if (Items.isSpawnEgg(item)) {
                    event.setCurrentItem(deposit(item));
                    refreshLater();
                }
            }
            return;
        }
        if (raw < 0) {
            return;
        }
        if (inputSlots.contains(raw)) {
            if (!allowedInInput(event)) {
                event.setCancelled(true);
            } else {
                refreshLater();
            }
            return;
        }
        event.setCancelled(true);
        handleButton(raw, event.getClick());
    }

    private boolean allowedInInput(InventoryClickEvent event) {
        PlayerInventory own = player.getInventory();
        return switch (event.getClick()) {
            case LEFT, RIGHT -> eggOrEmpty(event.getCursor());
            case SHIFT_LEFT, SHIFT_RIGHT, DROP, CONTROL_DROP -> true;
            case NUMBER_KEY -> eggOrEmpty(own.getItem(event.getHotbarButton()));
            case SWAP_OFFHAND -> eggOrEmpty(own.getItemInOffHand());
            default -> false;
        };
    }

    private static boolean eggOrEmpty(ItemStack item) {
        return Items.isEmpty(item) || Items.isSpawnEgg(item);
    }

    private void handleButton(int slot, ClickType click) {
        Reward reward = rewardsBySlot.get(slot);
        if (reward != null && (click == ClickType.LEFT || click == ClickType.RIGHT)) {
            boolean success = plugin.exchange()
                    .exchange(player, reward, inventory, inputSlots, click == ClickType.RIGHT);
            refresh();
            if (success) {
                flash();
            }
        } else if (isButton(slot, "deposit-all")) {
            clickSound();
            depositAll();
            refresh();
        } else if (isButton(slot, "return")) {
            clickSound();
            returnEggs();
            refresh();
        } else if (isButton(slot, "top")) {
            clickSound();
            openLater(new TopGUI(plugin, player));
        }
    }

    @Override
    public void onDrag(InventoryDragEvent event) {
        boolean touchesTop = event.getRawSlots().stream().anyMatch(slot -> slot < inventory.getSize());
        boolean onlyInput = event.getRawSlots().stream()
                .allMatch(slot -> slot >= inventory.getSize() || inputSlots.contains(slot));
        if (animating || closed || touchesTop && (!onlyInput || !Items.isSpawnEgg(event.getOldCursor()))) {
            event.setCancelled(true);
        } else {
            refreshLater();
        }
    }

    /** Переносит яйцо в верхние слоты и возвращает не поместившийся остаток. */
    private ItemStack deposit(ItemStack source) {
        ItemStack rest = source.clone();
        for (int slot : inputSlots) {
            ItemStack target = inventory.getItem(slot);
            if (rest.getAmount() > 0 && !Items.isEmpty(target) && target.isSimilar(rest)) {
                int moved = Math.max(0, Math.min(rest.getAmount(), target.getMaxStackSize() - target.getAmount()));
                target.setAmount(target.getAmount() + moved);
                inventory.setItem(slot, target);
                rest.setAmount(rest.getAmount() - moved);
            }
        }
        for (int slot : inputSlots) {
            if (rest.getAmount() > 0 && Items.isEmpty(inventory.getItem(slot))) {
                inventory.setItem(slot, rest.clone());
                rest.setAmount(0);
            }
        }
        return rest.getAmount() > 0 ? rest : null;
    }

    private void depositAll() {
        PlayerInventory own = player.getInventory();
        for (int slot : plugin.eggSlots(player)) {
            ItemStack item = own.getItem(slot);
            if (Items.isSpawnEgg(item)) {
                own.setItem(slot, deposit(item));
            }
        }
    }

    private void refreshLater() {
        Bukkit.getScheduler().runTask(plugin, this::refresh);
    }

    private void flash() {
        ItemStack lime = pane(Material.LIME_STAINED_GLASS_PANE);
        List<Integer> decor = frameSlots().stream()
                .filter(slot -> !isButton(slot, "info") && !isButton(slot, "deposit-all")
                        && !isButton(slot, "return") && !isButton(slot, "top"))
                .toList();
        decor.forEach(slot -> inventory.setItem(slot, lime));
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!closed) {
                decor.forEach(this::renderFrame);
            }
        }, 6L);
    }

    /** Возвращает яйца из верхних слотов. Во время анимации там только декорации. */
    public void returnEggs() {
        if (animating) {
            return;
        }
        for (int slot : inputSlots) {
            ItemStack item = inventory.getItem(slot);
            if (!Items.isEmpty(item)) {
                inventory.setItem(slot, null);
                Items.giveOrDrop(player, item);
            }
        }
    }

    /** Забирает яйца из меню без выдачи — для добавления в дроп при смерти. */
    public List<ItemStack> takeEggs() {
        List<ItemStack> result = new ArrayList<>();
        if (!animating) {
            for (int slot : inputSlots) {
                ItemStack item = inventory.getItem(slot);
                if (!Items.isEmpty(item)) {
                    result.add(item);
                    inventory.setItem(slot, null);
                }
            }
        }
        return result;
    }

    @Override
    public void onClose() {
        if (closed) {
            return;
        }
        plugin.animations().cancel(player.getUniqueId());
        returnEggs();
        closed = true;
        plugin.sessions().remove(player.getUniqueId(), this);
    }
}
