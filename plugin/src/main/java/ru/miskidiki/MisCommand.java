package ru.miskidiki;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;

public final class MisCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBS = List.of(
            "help", "look", "pay", "top", "give", "add", "take", "set", "reset", "giveall", "reload");

    private final Miskidiki plugin;
    private final CurrencyManager mgr;

    public MisCommand(Miskidiki plugin, CurrencyManager mgr) {
        this.plugin = plugin;
        this.mgr = mgr;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            if (s instanceof Player && s.hasPermission("miskidiki.look")) look(s, args);
            else help(s);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help", "?" -> help(s);
            case "look", "balance", "bal", "me" -> look(s, args);
            case "give", "add" -> give(s, args, label);
            case "take", "remove" -> take(s, args, label);
            case "set" -> set(s, args, label);
            case "reset" -> reset(s, args, label);
            case "pay" -> pay(s, args, label);
            case "giveall" -> giveAll(s, args, label);
            case "top", "lead", "leaderboard" -> top(s, args);
            case "reload" -> reload(s);
            default -> plugin.send(s, "unknown-command");
        }
        return true;
    }

    // ---------- helpers ----------

    private boolean perm(CommandSender s, String node) {
        if (s.hasPermission(node)) return true;
        plugin.send(s, "no-permission");
        return false;
    }

    private void usage(CommandSender s, String label, String u) {
        plugin.send(s, "usage", "usage", "/" + label + " " + u);
    }

    private Account resolve(CommandSender s, String name) {
        Player p = Bukkit.getPlayerExact(name);
        if (p != null) return mgr.getOrCreate(p.getUniqueId(), p.getName());
        Account a = mgr.findByName(name);
        if (a == null) plugin.send(s, "player-not-found", "player", name);
        return a;
    }

    /** Возвращает -1, если число неверное (сообщение уже отправлено). */
    private long amount(CommandSender s, String raw, boolean allowZero) {
        try {
            long v = Long.parseLong(raw);
            if (v < 0 || (v == 0 && !allowZero) || v > CurrencyManager.MAX) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException e) {
            plugin.send(s, "invalid-amount", "amount", raw);
            return -1;
        }
    }

    private void notifyTarget(Account a, String key, String... pairs) {
        if (!plugin.getConfig().getBoolean("currency.notify-target", true)) return;
        Player p = Bukkit.getPlayer(a.uuid);
        if (p != null) plugin.send(p, key, pairs);
    }

    // ---------- subcommands ----------

    private void help(CommandSender s) {
        plugin.sendNoPrefix(s, "help-header");
        plugin.sendList(s, "help");
    }

    private void look(CommandSender s, String[] args) {
        if (args.length >= 2) {
            if (!perm(s, "miskidiki.look.others")) return;
            Account a = resolve(s, args[1]);
            if (a == null) return;
            plugin.send(s, "look-other", "player", a.name, "balance", Miskidiki.fmt(a.balance));
            return;
        }
        if (!(s instanceof Player p)) {
            plugin.send(s, "player-only");
            return;
        }
        if (!perm(s, "miskidiki.look")) return;
        Account a = mgr.getOrCreate(p.getUniqueId(), p.getName());
        plugin.send(s, "look-self", "balance", Miskidiki.fmt(a.balance));
    }

    private void give(CommandSender s, String[] args, String label) {
        if (!perm(s, "miskidiki.give")) return;
        if (args.length < 3) { usage(s, label, "give <ник> <сумма>"); return; }
        Account a = resolve(s, args[1]);
        if (a == null) return;
        long amt = amount(s, args[2], false);
        if (amt < 0) return;
        long bal = mgr.add(a, amt);
        plugin.send(s, "give-sender", "player", a.name, "amount", Miskidiki.fmt(amt), "balance", Miskidiki.fmt(bal));
        notifyTarget(a, "give-target", "amount", Miskidiki.fmt(amt), "balance", Miskidiki.fmt(bal));
    }

    private void take(CommandSender s, String[] args, String label) {
        if (!perm(s, "miskidiki.take")) return;
        if (args.length < 3) { usage(s, label, "take <ник> <сумма>"); return; }
        Account a = resolve(s, args[1]);
        if (a == null) return;
        long amt = amount(s, args[2], false);
        if (amt < 0) return;
        if (!mgr.take(a, amt)) {
            plugin.send(s, "take-insufficient", "player", a.name, "balance", Miskidiki.fmt(a.balance));
            return;
        }
        plugin.send(s, "take-sender", "player", a.name, "amount", Miskidiki.fmt(amt), "balance", Miskidiki.fmt(a.balance));
        notifyTarget(a, "take-target", "amount", Miskidiki.fmt(amt), "balance", Miskidiki.fmt(a.balance));
    }

    private void set(CommandSender s, String[] args, String label) {
        if (!perm(s, "miskidiki.set")) return;
        if (args.length < 3) { usage(s, label, "set <ник> <сумма>"); return; }
        Account a = resolve(s, args[1]);
        if (a == null) return;
        long amt = amount(s, args[2], true);
        if (amt < 0) return;
        mgr.set(a, amt);
        plugin.send(s, "set-sender", "player", a.name, "balance", Miskidiki.fmt(a.balance));
        notifyTarget(a, "set-target", "balance", Miskidiki.fmt(a.balance));
    }

    private void reset(CommandSender s, String[] args, String label) {
        if (!perm(s, "miskidiki.reset")) return;
        if (args.length < 2) { usage(s, label, "reset <ник>"); return; }
        Account a = resolve(s, args[1]);
        if (a == null) return;
        mgr.set(a, 0);
        plugin.send(s, "reset-sender", "player", a.name);
        notifyTarget(a, "reset-target");
    }

    private void giveAll(CommandSender s, String[] args, String label) {
        if (!perm(s, "miskidiki.giveall")) return;
        if (args.length < 2) { usage(s, label, "giveall <сумма>"); return; }
        long amt = amount(s, args[1], false);
        if (amt < 0) return;
        int count = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            Account a = mgr.getOrCreate(p.getUniqueId(), p.getName());
            long bal = mgr.add(a, amt);
            plugin.send(p, "giveall-target", "amount", Miskidiki.fmt(amt), "balance", Miskidiki.fmt(bal));
            count++;
        }
        plugin.send(s, "giveall-sender", "count", String.valueOf(count), "amount", Miskidiki.fmt(amt));
    }

    private void pay(CommandSender s, String[] args, String label) {
        if (!(s instanceof Player p)) { plugin.send(s, "player-only"); return; }
        if (!perm(s, "miskidiki.pay")) return;
        if (args.length < 3) { usage(s, label, "pay <ник> <сумма>"); return; }
        Account to = resolve(s, args[1]);
        if (to == null) return;
        if (to.uuid.equals(p.getUniqueId())) { plugin.send(s, "pay-self"); return; }
        long amt = amount(s, args[2], false);
        if (amt < 0) return;
        Account from = mgr.getOrCreate(p.getUniqueId(), p.getName());
        if (!mgr.transfer(from, to, amt)) {
            plugin.send(s, "pay-insufficient", "balance", Miskidiki.fmt(from.balance));
            return;
        }
        plugin.send(s, "pay-sender", "player", to.name, "amount", Miskidiki.fmt(amt), "balance", Miskidiki.fmt(from.balance));
        Player tp = Bukkit.getPlayer(to.uuid);
        if (tp != null) {
            plugin.send(tp, "pay-target", "player", p.getName(), "amount", Miskidiki.fmt(amt), "balance", Miskidiki.fmt(to.balance));
        }
    }

    private void top(CommandSender s, String[] args) {
        if (!perm(s, "miskidiki.top")) return;
        List<Account> list = mgr.top();
        if (list.isEmpty()) { plugin.send(s, "top-empty"); return; }
        int per = Math.max(1, plugin.getConfig().getInt("top.per-page", 10));
        int pages = (list.size() + per - 1) / per;
        int page = 1;
        if (args.length >= 2) {
            try { page = Integer.parseInt(args[1]); } catch (NumberFormatException ignored) { }
        }
        page = Math.max(1, Math.min(page, pages));
        plugin.sendNoPrefix(s, "top-header", "page", String.valueOf(page), "pages", String.valueOf(pages));
        int from = (page - 1) * per;
        for (int i = from; i < Math.min(list.size(), from + per); i++) {
            Account a = list.get(i);
            plugin.sendNoPrefix(s, "top-line", "pos", String.valueOf(i + 1), "player", a.name, "balance", Miskidiki.fmt(a.balance));
        }
    }

    private void reload(CommandSender s) {
        if (!perm(s, "miskidiki.reload")) return;
        plugin.reloadConfig();
        plugin.send(s, "reloaded");
    }

    // ---------- tab ----------

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] args) {
        if (args.length == 1) {
            List<String> out = new ArrayList<>();
            for (String sub : SUBS) {
                if (sub.equals("help") || s.hasPermission("miskidiki." + (sub.equals("add") ? "give" : sub))) out.add(sub);
            }
            return filter(out, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2) {
            switch (sub) {
                case "look", "give", "add", "take", "set", "reset", "pay" -> {
                    List<String> names = new ArrayList<>();
                    for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
                    return filter(names, args[1]);
                }
                case "giveall" -> { return List.of("100", "1000"); }
                default -> { return List.of(); }
            }
        }
        if (args.length == 3 && List.of("give", "add", "take", "set", "pay").contains(sub)) {
            return filter(List.of("1", "10", "100", "1000"), args[2]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> in, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String x : in) if (x.toLowerCase(Locale.ROOT).startsWith(p)) out.add(x);
        return out;
    }
}
