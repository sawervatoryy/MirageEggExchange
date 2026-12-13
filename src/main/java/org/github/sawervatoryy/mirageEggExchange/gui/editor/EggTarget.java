package org.github.sawervatoryy.mirageEggExchange.gui.editor;

import org.bukkit.Material;

/** Что именно редактируется: базовый курс, ванильное или кастомное яйцо. */
sealed interface EggTarget {
    record Default() implements EggTarget {
    }

    record Vanilla(Material material) implements EggTarget {
    }

    record Custom(String id) implements EggTarget {
    }
}
