package org.github.sawervatoryy.mirageEggExchange.command;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.gui.ExchangerGUI;
import org.github.sawervatoryy.mirageEggExchange.gui.editor.EditorMainGUI;
import org.github.sawervatoryy.mirageEggExchange.reward.Reward;
import org.github.sawervatoryy.mirageEggExchange.storage.PlayerStats;
import org.github.sawervatoryy.mirageEggExchange.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /eggexchange и алиасы. Игровые подкоманды доступны всем без проверки прав. */
public final class ExchangeCommand implements TabExecutor {
    private static final String ADMIN = "mirageexchanger.admin";
    private final MirageEggExchange plugin;

    public ExchangeCommand(MirageEggExchange plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, String @NotNull [] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "" -> asPlayer(sender, this::openMenu);
            case "hand", "all" -> asPlayer(sender, player -> exchange(player, sub, args));
            case "top" -> top(sender);
            case "open" -> admin(sender, () -> {
                Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : null;
                if (target == null) {
                    plugin.configs().send(sender, "player-not-found");
                } else {
                    openMenu(target);
                }
            });
            case "edit" -> admin(sender, () -> asPlayer(sender,
                    player -> new EditorMainGUI(plugin, player).open()));
            case "reload" -> admin(sender, () -> plugin.reload(sender));
            default -> help(sender);
        }
        return true;
    }

    private void openMenu(Player player) {
        if (plugin.configs().settings().useGui()) {
            new ExchangerGUI(plugin, player).open();
        } else {
            help(player);
        }
    }

    private void exchange(Player player, String sub, String[] args) {
        var book = plugin.rewards().book();
        Reward reward = args.length > 1 ? book.byId(args[1]).orElse(null) : null;
        if (reward == null) {
            plugin.configs().send(player, "unknown-reward", "%rewards%",
                    String.join(", ", book.rewards().stream().map(Reward::id).toList()));
            return;
        }
        // Открытое меню закрываем, чтобы яйца из него вернулись в инвентарь до расчёта.
        if (plugin.sessions().containsKey(player.getUniqueId())) {
            player.closeInventory();
        }
        List<Integer> slots = sub.equals("hand")
                ? List.of(player.getInventory().getHeldItemSlot())
                : plugin.eggSlots(player);
        plugin.exchange().exchange(player, reward, player.getInventory(), slots, false);
    }

    private void top(CommandSender sender) {
        if (sender instanceof Player player && plugin.configs().settings().useGui()) {
            new org.github.sawervatoryy.mirageEggExchange.gui.TopGUI(plugin, player).open();
            return;
        }
        plugin.configs().send(sender, "top-header");
        List<PlayerStats> top = plugin.leaderboard().top(10);
        for (int i = 0; i < top.size(); i++) {
            sender.sendMessage(plugin.configs().message("top-line", "%place%", i + 1,
                    "%name%", top.get(i).name(), "%eggs%", top.get(i).eggs(),
                    "%points%", Text.points(top.get(i).points())));
        }
    }

    private void help(CommandSender sender) {
        sender.sendMessage(plugin.configs().message("help"));
        if (sender.hasPermission(ADMIN)) {
            sender.sendMessage(plugin.configs().message("help-admin"));
        }
    }

    private void asPlayer(CommandSender sender, java.util.function.Consumer<Player> action) {
        if (sender instanceof Player player) {
            action.accept(player);
        } else {
            plugin.configs().send(sender, "players-only");
        }
    }

    private void admin(CommandSender sender, Runnable action) {
        if (sender.hasPermission(ADMIN)) {
            action.run();
        } else {
            plugin.configs().send(sender, "no-permission");
        }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String alias, String @NotNull [] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(List.of("hand", "all", "top", "help"));
            if (sender.hasPermission(ADMIN)) {
                options.addAll(List.of("open", "edit", "reload"));
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("hand") || args[0].equalsIgnoreCase("all"))) {
            plugin.rewards().book().rewards().forEach(reward -> options.add(reward.id()));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("open") && sender.hasPermission(ADMIN)) {
            Bukkit.getOnlinePlayers().forEach(player -> options.add(player.getName()));
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
