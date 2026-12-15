package ru.miskidiki;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class Miskidiki extends JavaPlugin implements Listener {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();
    private CurrencyManager manager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        manager = new CurrencyManager(this);
        try {
            manager.load();
        } catch (Exception e) {
            getLogger().severe("Не удалось открыть базу данных: " + e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getPluginManager().registerEvents(this, this);
        MisCommand cmd = new MisCommand(this, manager);
        PluginCommand pc = getCommand("mis");
        if (pc != null) {
            pc.setExecutor(cmd);
            pc.setTabCompleter(cmd);
        }
        getLogger().info("Miskidiki включён.");
    }

    @Override
    public void onDisable() {
        if (manager != null) manager.close();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        manager.getOrCreate(e.getPlayer().getUniqueId(), e.getPlayer().getName());
    }

    // ---------- сообщения ----------

    public Component format(String key, boolean prefix, String... pairs) {
        String raw = getConfig().getString("messages." + key, "&cНет сообщения: " + key);
        return LEGACY.deserialize((prefix ? getConfig().getString("messages.prefix", "") : "") + fill(raw, pairs));
    }

    public String fill(String raw, String... pairs) {
        raw = raw.replace("{symbol}", getSymbol()).replace("{currency}", getCurrencyName());
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            raw = raw.replace("{" + pairs[i] + "}", pairs[i + 1]);
        }
        return raw;
    }

    public void send(CommandSender to, String key, String... pairs) {
        to.sendMessage(format(key, true, pairs));
    }

    public void sendNoPrefix(CommandSender to, String key, String... pairs) {
        to.sendMessage(format(key, false, pairs));
    }

    public void sendList(CommandSender to, String key) {
        List<String> lines = getConfig().getStringList("messages." + key);
        for (String l : lines) to.sendMessage(LEGACY.deserialize(fill(l)));
    }

    public static String fmt(long v) {
        return String.format(Locale.US, "%,d", v).replace(',', ' ');
    }

    // ---------- публичный API (его читает расширение PlaceholderAPI) ----------

    public String getSymbol() {
        return getConfig().getString("currency.symbol", "❖");
    }

    public String getCurrencyName() {
        return getConfig().getString("currency.name", "Мискидики");
    }

    public long getBalance(UUID uuid) {
        return manager.getBalance(uuid);
    }

    public int getRank(UUID uuid) {
        return manager.rank(uuid);
    }

    public String getTopName(int pos) {
        List<Account> t = manager.top();
        return pos >= 1 && pos <= t.size() ? t.get(pos - 1).name : "-";
    }

    public long getTopValue(int pos) {
        List<Account> t = manager.top();
        return pos >= 1 && pos <= t.size() ? t.get(pos - 1).balance : 0L;
    }
}
