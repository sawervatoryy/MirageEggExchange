package org.github.sawervatoryy.mirageEggExchange.exchange;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.hook.PlayerPointsHook;
import org.github.sawervatoryy.mirageEggExchange.hook.VaultHook;
import org.github.sawervatoryy.mirageEggExchange.reward.Reward;
import org.github.sawervatoryy.mirageEggExchange.reward.RewardBook;
import org.github.sawervatoryy.mirageEggExchange.reward.RewardType;
import org.github.sawervatoryy.mirageEggExchange.util.Items;
import org.github.sawervatoryy.mirageEggExchange.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Выполняет обмен в главном потоке: проверка, выдача награды и списание яиц за один тик. */
public final class ExchangeManager {
    private final MirageEggExchange plugin;

    public ExchangeManager(MirageEggExchange plugin) {
        this.plugin = plugin;
    }

    /** Наивысший множитель среди выданных игроку групп, иначе 1.0. */
    public double multiplier(Player player) {
        return plugin.configs().settings().multipliers().entrySet().stream()
                .filter(entry -> player.hasPermission("mirageexchanger.multiplier." + entry.getKey()))
                .mapToDouble(entry -> entry.getValue())
                .max().orElse(1.0);
    }

    /** Расчёт без изменения инвентаря — используется и для лора кнопок. */
    public ExchangeCalculator.Plan preview(Player player, Reward reward, Inventory inventory,
                                           List<Integer> slots, boolean once) {
        double multiplier = multiplier(player);
        List<ExchangeCalculator.Stack> stacks = new ArrayList<>(slots.size());
        for (int slot : slots) {
            ItemStack item = inventory.getItem(slot);
            int value = plugin.eggs().rates().valueOf(item);
            stacks.add(value == 0
                    ? new ExchangeCalculator.Stack(1, 0)
                    : new ExchangeCalculator.Stack(Math.max(1, Math.round(value * 100 * multiplier)), item.getAmount()));
        }
        var settings = plugin.configs().settings();
        return ExchangeCalculator.plan(stacks, reward.price() * 100L,
                plugin.rewards().book().shardPoints() * 100L,
                once ? 1 : settings.maxExchanges(), settings.remainderMode());
    }

    public boolean available(Reward reward) {
        return switch (reward.type()) {
            case ITEM -> true;
            case VAULT -> VaultHook.available();
            case PLAYER_POINTS -> PlayerPointsHook.available();
            case COMMAND -> !reward.commands().isEmpty() && reward.commands().stream().allMatch(command ->
                    Bukkit.getCommandMap().getCommand(command.split(" ", 2)[0].toLowerCase(Locale.ROOT)) != null);
        };
    }

    public boolean exchange(Player player, Reward reward, Inventory inventory, List<Integer> slots, boolean once) {
        var configs = plugin.configs();
        ExchangeCalculator.Plan plan = preview(player, reward, inventory, slots, once);
        if (plan.total() == 0) {
            return fail(player, "no-eggs");
        }
        if (plan.sets() == 0) {
            return fail(player, "not-enough", "%missing%", Text.points(reward.price() * 100L - plan.total()));
        }
        long units = plan.sets() * reward.amount();
        if (!available(reward) || units > Integer.MAX_VALUE) {
            return fail(player, "reward-unavailable");
        }
        // Валюта начисляется до списания: при отказе экономики яйца остаются у игрока.
        if (reward.type() == RewardType.VAULT && !VaultHook.deposit(player, units)
                || reward.type() == RewardType.PLAYER_POINTS && !PlayerPointsHook.give(player, (int) units)) {
            return fail(player, "reward-unavailable");
        }
        for (int i = 0; i < slots.size(); i++) {
            int take = plan.taken()[i];
            if (take == 0) {
                continue;
            }
            ItemStack item = inventory.getItem(slots.get(i));
            if (item.getAmount() <= take) {
                inventory.setItem(slots.get(i), null);
            } else {
                item.setAmount(item.getAmount() - take);
                inventory.setItem(slots.get(i), item);
            }
        }
        RewardBook book = plugin.rewards().book();
        if (reward.type() == RewardType.ITEM) {
            give(player, reward.item().stack(), units * reward.item().stack().getAmount());
        } else if (reward.type() == RewardType.COMMAND) {
            for (String command : reward.commands()) {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(),
                        Text.apply(command, "%player%", player.getName(), "%amount%", units));
            }
        }
        give(player, book.shard().stack(), plan.shards());

        plugin.storage().add(player.getUniqueId(), player.getName(), plan.eggs(), plan.used());
        plugin.scheduleLeaderboardRefresh();
        notifySuccess(player, reward, plan, units);
        return true;
    }

    private void give(Player player, ItemStack template, long amount) {
        long left = amount;
        while (left > 0) {
            ItemStack stack = template.clone();
            stack.setAmount((int) Math.min(left, stack.getMaxStackSize()));
            left -= stack.getAmount();
            Items.giveOrDrop(player, stack);
        }
    }

    private void notifySuccess(Player player, Reward reward, ExchangeCalculator.Plan plan, long units) {
        var configs = plugin.configs();
        Component name = Items.name(reward.displayStack());
        // Название подставляется компонентом, чтобы сохранить переводимые имена предметов.
        Component message = Text.color(configs.raw("prefix") + configs.raw("success"),
                        "%units%", units, "%eggs%", plan.eggs(), "%points%", Text.points(plan.used()))
                .replaceText(TextReplacementConfig.builder().matchLiteral("%reward%").replacement(name).build());
        player.sendMessage(message);
        if (plan.shards() > 0) {
            configs.send(player, "change", "%shards%", plan.shards());
        }
        configs.actionBar(player, "success-actionbar", "%units%", units, "%eggs%", plan.eggs());
        player.playSound(player.getLocation(), "minecraft:block.enchantment_table.use", 1f, 1.1f);
        player.playSound(player.getLocation(), "minecraft:entity.experience_orb.pickup", 1f, 1f);
    }

    private boolean fail(Player player, String key, Object... replacements) {
        plugin.configs().send(player, key, replacements);
        player.playSound(player.getLocation(), "minecraft:entity.villager.no", 0.8f, 1f);
        return false;
    }
}
