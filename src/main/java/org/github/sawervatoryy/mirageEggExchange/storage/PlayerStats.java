package org.github.sawervatoryy.mirageEggExchange.storage;

import java.util.UUID;

/** @param points набранные очки в сотых долях */
public record PlayerStats(UUID uuid, String name, long eggs, long points) {
}
