package org.github.sawervatoryy.mirageEggExchange.reward;

public enum RewardType {
    ITEM("Предмет"),
    VAULT("Игровая валюта"),
    PLAYER_POINTS("Мифики"),
    COMMAND("Консольная команда");

    private final String title;

    RewardType(String title) {
        this.title = title;
    }

    public String title() {
        return title;
    }

    public RewardType next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
