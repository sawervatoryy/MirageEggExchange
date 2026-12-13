package org.github.sawervatoryy.mirageEggExchange.gui.editor;

import org.github.sawervatoryy.mirageEggExchange.MirageEggExchange;
import org.github.sawervatoryy.mirageEggExchange.item.ItemTemplate;
import org.github.sawervatoryy.mirageEggExchange.reward.Reward;
import org.github.sawervatoryy.mirageEggExchange.reward.RewardType;
import org.github.sawervatoryy.mirageEggExchange.util.Items;
import org.github.sawervatoryy.mirageEggExchange.util.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;

/** Параметры одной награды. */
public final class RewardSettingsGUI extends EditorMenu {
    private static final int PRICE_ROW = 10;
    private static final int AMOUNT_ROW = 19;
    private final String rewardId;

    public RewardSettingsGUI(MirageEggExchange plugin, Player player, String rewardId) {
        super(plugin, player, 36, "&#00ACFFНастройка награды");
        this.rewardId = rewardId;
    }

    private Reward reward() {
        return draft().rewards.get(rewardId);
    }

    private void update(UnaryOperator<Reward> change) {
        draft().rewards.computeIfPresent(rewardId, (id, current) -> change.apply(current));
    }

    @Override
    protected void render() {
        fill();
        Reward reward = reward();
        if (reward == null) {
            button(31, Material.ARROW, "&#00ACFF‹ Назад", List.of());
            return;
        }
        inventory.setItem(4, reward.displayStack());
        numberRow(PRICE_ROW, "Цена в очках", reward.price());
        numberRow(AMOUNT_ROW, "Единиц за обмен", reward.amount());
        button(28, Material.COMPARATOR, "&fТип: &#00ACFF%type%", List.of("&fНажмите для переключения"),
                "%type%", reward.type().title());
        button(29, Material.ITEM_FRAME, "&#00ACFFИконка", List.of(
                "&fКлик с предметом — установить", "&fПКМ без предмета — сбросить"));
        button(30, Material.HOPPER, "&#00ACFFВыдаваемый предмет",
                List.of("&fКлик с предметом на курсоре — заменить"));
        button(32, Material.COMMAND_BLOCK, "&#00ACFFКоманды", List.of(
                "&f%commands%", "&fНажмите, чтобы ввести в чат", "&fНесколько команд — через «;»"),
                "%commands%", reward.commands().isEmpty() ? "не заданы" : String.join("; ", reward.commands()));
        button(31, Material.ARROW, "&#00ACFF‹ Назад", List.of());
        button(34, Material.TNT, "&#00ACFFУдалить награду", List.of());
    }

    @Override
    void onButton(InventoryClickEvent event) {
        int slot = event.getRawSlot();
        Reward reward = reward();
        if (slot == 31 || reward == null) {
            openLater(new RewardEditorGUI(plugin, player));
            return;
        }
        if (numberClick(slot, PRICE_ROW, reward.price(), value -> update(r -> r.withPrice(value)))
                || numberClick(slot, AMOUNT_ROW, reward.amount(), value -> update(r -> r.withAmount(value)))) {
            return;
        }
        ItemStack cursor = event.getCursor();
        switch (slot) {
            case 28 -> update(r -> r.withType(r.type().next()));
            case 29 -> {
                if (!Items.isEmpty(cursor)) {
                    update(r -> r.withIcon(ItemTemplate.of(cursor.asOne())));
                } else if (event.isRightClick()) {
                    update(r -> r.withIcon(null));
                }
            }
            case 30 -> {
                if (!Items.isEmpty(cursor)) {
                    update(r -> r.withType(RewardType.ITEM).withItem(ItemTemplate.of(cursor.asOne())));
                }
            }
            case 32 -> {
                plugin.chatInput().await(player, "input-command", text -> {
                    List<String> commands = Arrays.stream(text.split(";"))
                            .map(command -> command.strip().replaceFirst("^/", ""))
                            .filter(command -> !command.isEmpty()).toList();
                    update(r -> r.withType(RewardType.COMMAND).withCommands(commands));
                }, this::reopen);
                return;
            }
            case 34 -> {
                draft().rewards.remove(rewardId);
                openLater(new RewardEditorGUI(plugin, player));
                return;
            }
            default -> {
                return;
            }
        }
        clickSound();
        render();
    }
}
