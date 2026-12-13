package org.github.sawervatoryy.mirageEggExchange.exchange;

import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/** Чистая математика обмена без зависимостей от сервера. Все очки — в сотых долях. */
public final class ExchangeCalculator {

    /** Одна стопка яиц: цена одного яйца и количество. */
    public record Stack(long unitValue, int count) {
    }

    /**
     * @param sets   сколько обменов выполняется (0 — не хватает очков)
     * @param taken  сколько яиц забрать из каждой стопки
     * @param used   стоимость забранных яиц
     * @param shards сколько осколков выдать сдачей
     */
    public record Plan(long sets, int[] taken, long used, long shards, long total) {
        public long eggs() {
            return IntStream.of(taken).asLongStream().sum();
        }
    }

    private ExchangeCalculator() {
    }

    public static Plan plan(List<Stack> stacks, long price, long shardValue, long maxSets, RemainderMode mode) {
        long total = stacks.stream().mapToLong(s -> s.unitValue() * s.count()).sum();
        long affordable = total / price;
        long sets = Math.min(affordable, maxSets);
        int[] taken = new int[stacks.size()];
        if (sets <= 0) {
            return new Plan(0, taken, 0, 0, total);
        }
        long cost = sets * price;
        // Всё подчистую забираем, только если лимит не урезал обмен и сдача не возвращается яйцами.
        if (sets == affordable && mode != RemainderMode.RETURN_EGGS) {
            for (int i = 0; i < taken.length; i++) {
                taken[i] = stacks.get(i).count();
            }
        } else {
            select(stacks, cost, taken);
        }
        long used = 0;
        for (int i = 0; i < taken.length; i++) {
            used += taken[i] * stacks.get(i).unitValue();
        }
        long shards = mode == RemainderMode.BURN ? 0 : (used - cost) / shardValue;
        return new Plan(sets, taken, used, shards, total);
    }

    /** Подбирает яйца на сумму не меньше cost с минимальной переплатой (жадно). */
    private static void select(List<Stack> stacks, long cost, int[] taken) {
        List<Integer> ascending = IntStream.range(0, stacks.size()).boxed()
                .sorted(Comparator.comparingLong(i -> stacks.get(i).unitValue()))
                .toList();
        long need = cost;
        for (int k = ascending.size() - 1; k >= 0; k--) {
            int i = ascending.get(k);
            taken[i] = (int) Math.min(stacks.get(i).count(), need / stacks.get(i).unitValue());
            need -= taken[i] * stacks.get(i).unitValue();
        }
        if (need > 0) {
            for (int i : ascending) {
                if (taken[i] < stacks.get(i).count()) {
                    taken[i]++;
                    need -= stacks.get(i).unitValue();
                    break;
                }
            }
        }
        long over = -need;
        for (int i : ascending) {
            int drop = (int) Math.min(taken[i], over / stacks.get(i).unitValue());
            taken[i] -= drop;
            over -= drop * stacks.get(i).unitValue();
        }
    }
}
