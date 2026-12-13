package org.github.sawervatoryy.mirageEggExchange.storage;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** SQLite. Все запросы идут в одном выделенном потоке, поэтому порядок записей гарантирован. */
public final class StorageManager {
    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            runnable -> new Thread(runnable, "MirageEggExchange-DB"));
    private final Map<UUID, PlayerStats> cache = new ConcurrentHashMap<>();
    private final Logger logger;
    private Connection connection;

    public StorageManager(File databaseFile, Logger logger) {
        this.logger = logger;
        run(() -> {
            try {
                Class.forName("org.sqlite.JDBC");
                connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.getAbsolutePath());
                try (Statement statement = connection.createStatement()) {
                    statement.execute("CREATE TABLE IF NOT EXISTS stats (uuid TEXT PRIMARY KEY, "
                            + "name TEXT NOT NULL, eggs INTEGER NOT NULL, points INTEGER NOT NULL)");
                }
            } catch (ClassNotFoundException | SQLException exception) {
                logger.log(Level.SEVERE, "Не удалось открыть базу данных", exception);
            }
            return null;
        });
    }

    public PlayerStats cached(UUID uuid) {
        return cache.getOrDefault(uuid, new PlayerStats(uuid, "", 0, 0));
    }

    public void load(UUID uuid) {
        run(() -> {
            refresh(uuid);
            return null;
        });
    }

    public void unload(UUID uuid) {
        run(() -> cache.remove(uuid));
    }

    /** Прибавляет результат обмена к статистике. */
    public void add(UUID uuid, String name, long eggs, long points) {
        run(() -> {
            String sql = "INSERT INTO stats (uuid, name, eggs, points) VALUES (?, ?, ?, ?) "
                    + "ON CONFLICT(uuid) DO UPDATE SET name = excluded.name, "
                    + "eggs = eggs + excluded.eggs, points = points + excluded.points";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, uuid.toString());
                statement.setString(2, name);
                statement.setLong(3, eggs);
                statement.setLong(4, points);
                statement.executeUpdate();
            } catch (SQLException exception) {
                logger.log(Level.SEVERE, "Не удалось сохранить статистику " + name, exception);
            }
            refresh(uuid);
            return null;
        });
    }

    public CompletableFuture<List<PlayerStats>> loadAll() {
        return run(() -> {
            List<PlayerStats> result = new ArrayList<>();
            try (Statement statement = connection.createStatement();
                 ResultSet rows = statement.executeQuery("SELECT uuid, name, eggs, points FROM stats")) {
                while (rows.next()) {
                    result.add(new PlayerStats(UUID.fromString(rows.getString(1)),
                            rows.getString(2), rows.getLong(3), rows.getLong(4)));
                }
            } catch (SQLException exception) {
                logger.log(Level.SEVERE, "Не удалось прочитать топ", exception);
            }
            return result;
        });
    }

    private void refresh(UUID uuid) {
        try (PreparedStatement statement =
                     connection.prepareStatement("SELECT name, eggs, points FROM stats WHERE uuid = ?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet rows = statement.executeQuery()) {
                if (rows.next()) {
                    cache.put(uuid, new PlayerStats(uuid, rows.getString(1), rows.getLong(2), rows.getLong(3)));
                }
            }
        } catch (SQLException exception) {
            logger.log(Level.SEVERE, "Не удалось загрузить статистику", exception);
        }
    }

    private <T> CompletableFuture<T> run(Supplier<T> task) {
        return CompletableFuture.supplyAsync(task, executor).whenComplete((value, error) -> {
            if (error != null) {
                logger.log(Level.SEVERE, "Ошибка работы с базой данных", error);
            }
        });
    }

    /** Дожидается записи очереди и закрывает соединение. */
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                logger.warning("База данных не успела записать всю очередь");
            }
            if (connection != null) {
                connection.close();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } catch (SQLException exception) {
            logger.log(Level.WARNING, "Ошибка закрытия базы данных", exception);
        }
    }
}
