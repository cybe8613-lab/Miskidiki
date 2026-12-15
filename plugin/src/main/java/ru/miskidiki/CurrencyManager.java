package ru.miskidiki;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Level;

public final class CurrencyManager {
    public static final long MAX = 1_000_000_000_000_000L;

    private final Miskidiki plugin;
    private final Map<UUID, Account> accounts = new ConcurrentHashMap<>();
    private Connection conn;
    private ExecutorService io;
    private volatile List<Account> topCache = List.of();
    private volatile long topTime = 0;

    public CurrencyManager(Miskidiki plugin) {
        this.plugin = plugin;
    }

    public void load() throws Exception {
        plugin.getDataFolder().mkdirs();
        Class.forName("org.sqlite.JDBC");
        conn = DriverManager.getConnection("jdbc:sqlite:" + new File(plugin.getDataFolder(), "data.db").getAbsolutePath());
        try (Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS miskidiki (uuid TEXT PRIMARY KEY, name TEXT NOT NULL, balance INTEGER NOT NULL)");
            try (ResultSet rs = st.executeQuery("SELECT uuid, name, balance FROM miskidiki")) {
                while (rs.next()) {
                    UUID id = UUID.fromString(rs.getString(1));
                    accounts.put(id, new Account(id, rs.getString(2), rs.getLong(3)));
                }
            }
        }
        io = Executors.newSingleThreadExecutor(r -> new Thread(r, "Miskidiki-IO"));
    }

    public void close() {
        if (io != null) {
            io.shutdown();
            try {
                io.awaitTermination(10, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        try {
            if (conn != null) conn.close();
        } catch (SQLException ignored) {
        }
    }

    private void save(Account a) {
        final String id = a.uuid.toString();
        final String name = a.name;
        final long bal = a.balance;
        io.execute(() -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO miskidiki(uuid, name, balance) VALUES(?,?,?) " +
                            "ON CONFLICT(uuid) DO UPDATE SET name=excluded.name, balance=excluded.balance")) {
                ps.setString(1, id);
                ps.setString(2, name);
                ps.setLong(3, bal);
                ps.executeUpdate();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Не удалось сохранить баланс " + name, e);
            }
        });
    }

    public Account getOrCreate(UUID uuid, String name) {
        Account existing = accounts.get(uuid);
        if (existing != null) {
            if (name != null && !name.equals(existing.name)) {
                existing.name = name;
                save(existing);
            }
            return existing;
        }
        long start = Math.max(0, plugin.getConfig().getLong("currency.starting-balance", 0));
        Account created = new Account(uuid, name == null ? uuid.toString() : name, Math.min(start, MAX));
        Account prev = accounts.putIfAbsent(uuid, created);
        if (prev != null) return prev;
        save(created);
        return created;
    }

    public long getBalance(UUID uuid) {
        Account a = accounts.get(uuid);
        return a == null ? 0 : a.balance;
    }

    public synchronized long add(Account a, long amount) {
        a.balance = Math.min(MAX, a.balance + amount);
        save(a);
        return a.balance;
    }

    public synchronized boolean take(Account a, long amount) {
        if (a.balance < amount) return false;
        a.balance -= amount;
        save(a);
        return true;
    }

    public synchronized void set(Account a, long amount) {
        a.balance = Math.max(0, Math.min(MAX, amount));
        save(a);
    }

    /** Атомарный перевод. false — если у отправителя не хватает средств. */
    public synchronized boolean transfer(Account from, Account to, long amount) {
        if (from.balance < amount) return false;
        from.balance -= amount;
        to.balance = Math.min(MAX, to.balance + amount);
        save(from);
        save(to);
        return true;
    }

    public Account findByName(String name) {
        for (Account a : accounts.values()) {
            if (a.name.equalsIgnoreCase(name)) return a;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        if (cached != null) {
            return getOrCreate(cached.getUniqueId(), cached.getName() != null ? cached.getName() : name);
        }
        return null;
    }

    public List<Account> top() {
        long now = System.currentTimeMillis();
        if (now - topTime > 2000) {
            List<Account> list = new ArrayList<>(accounts.values());
            list.removeIf(a -> a.balance <= 0);
            list.sort((x, y) -> Long.compare(y.balance, x.balance));
            topCache = list;
            topTime = now;
        }
        return topCache;
    }

    public int rank(UUID uuid) {
        List<Account> t = top();
        for (int i = 0; i < t.size(); i++) {
            if (t.get(i).uuid.equals(uuid)) return i + 1;
        }
        return 0;
    }
}
