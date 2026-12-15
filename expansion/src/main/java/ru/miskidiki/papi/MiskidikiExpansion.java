package ru.miskidiki.papi;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Расширение PlaceholderAPI для плагина Miskidiki.
 * Кладётся в plugins/PlaceholderAPI/expansions/ , затем /papi reload.
 * С плагином общается через рефлексию, поэтому от его классов не зависит.
 */
public class MiskidikiExpansion extends PlaceholderExpansion {
    private static final Pattern TOP = Pattern.compile("top_(\\d+)_(name|value|value_formatted|value_short)");

    @Override public String getIdentifier() { return "miskidiki"; }
    @Override public String getAuthor() { return "lowskill_ww"; }
    @Override public String getVersion() { return "1.0.0"; }
    @Override public boolean persist() { return true; }
    @Override public String getRequiredPlugin() { return "Miskidiki"; }

    private Object call(Plugin pl, String method, Class<?>[] types, Object... args) throws Exception {
        Method m = pl.getClass().getMethod(method, types);
        return m.invoke(pl, args);
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        Plugin pl = Bukkit.getPluginManager().getPlugin("Miskidiki");
        if (pl == null || !pl.isEnabled()) return "";
        String p = params.toLowerCase(Locale.ROOT);
        try {
            switch (p) {
                case "symbol": return (String) call(pl, "getSymbol", new Class<?>[0]);
                case "name": return (String) call(pl, "getCurrencyName", new Class<?>[0]);
                default: break;
            }
            Matcher m = TOP.matcher(p);
            if (m.matches()) {
                int pos = Integer.parseInt(m.group(1));
                if (m.group(2).equals("name")) {
                    return (String) call(pl, "getTopName", new Class<?>[]{int.class}, pos);
                }
                long v = (Long) call(pl, "getTopValue", new Class<?>[]{int.class}, pos);
                return switch (m.group(2)) {
                    case "value" -> String.valueOf(v);
                    case "value_formatted" -> formatted(v);
                    default -> shortFmt(v);
                };
            }
            if (player == null) return "";
            UUID id = player.getUniqueId();
            switch (p) {
                case "balance": return String.valueOf(bal(pl, id));
                case "balance_formatted": return formatted(bal(pl, id));
                case "balance_short": return shortFmt(bal(pl, id));
                case "rank": return String.valueOf((Integer) call(pl, "getRank", new Class<?>[]{UUID.class}, id));
                default: return null;
            }
        } catch (Exception e) {
            return "";
        }
    }

    private long bal(Plugin pl, UUID id) throws Exception {
        return (Long) call(pl, "getBalance", new Class<?>[]{UUID.class}, id);
    }

    private static String formatted(long v) {
        return String.format(Locale.US, "%,d", v).replace(',', ' ');
    }

    private static String shortFmt(long v) {
        if (v < 1_000) return String.valueOf(v);
        String[] suf = {"K", "M", "B", "T", "Q"};
        double d = v;
        int i = -1;
        while (d >= 1000 && i < suf.length - 1) { d /= 1000; i++; }
        String s = String.format(Locale.US, "%.2f", d);
        s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s + suf[i];
    }
                  }
                           
