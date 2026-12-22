package com.supercell.brawlstars.v70;

import android.content.Context;
import org.json.JSONArray;
import java.util.ArrayList;
import java.util.List;

/** Emails das contas Brawl Stars (Supercell ID) vistos no celular. */
public class BsAcc {
    private static final List<String> ALL = new ArrayList<String>();
    private static String current = "";
    private static boolean loaded = false;

    public static synchronized void load(Context ctx) {
        if (loaded || ctx == null) return;
        loaded = true;
        try {
            android.content.SharedPreferences sp = ctx.getSharedPreferences("bsacc", Context.MODE_PRIVATE);
            current = sp.getString("cur", "");
            String a = sp.getString("all", "");
            if (a != null && !a.isEmpty()) {
                String[] p = a.split("\n");
                for (int i = 0; i < p.length; i++) {
                    if (!p[i].trim().isEmpty() && !ALL.contains(p[i].trim())) ALL.add(p[i].trim());
                }
            }
        } catch (Throwable t) {
        }
    }

    public static synchronized void save(Context ctx) {
        if (ctx == null) return;
        try {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < ALL.size(); i++) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(ALL.get(i));
            }
            ctx.getSharedPreferences("bsacc", Context.MODE_PRIVATE).edit()
                    .putString("cur", current).putString("all", sb.toString()).apply();
        } catch (Throwable t) {
        }
    }

    public static boolean fake(String email) {
        if (email == null) return true;
        String e = email.trim().toLowerCase();
        if (e.startsWith("pekka@")) return true;
        return e.endsWith("@example.com") || e.endsWith("@example.org") || e.endsWith(".example.com")
                || e.endsWith("@test.com") || e.endsWith("@email.com") || e.endsWith("@domain.com")
                || e.endsWith("@exemplo.com") || e.endsWith("@example.net");
    }

    public static synchronized void add(String email, boolean cur, Context ctx) {
        if (email == null) return;
        email = email.trim();
        if (email.length() < 5 || email.indexOf('@') < 1) return;
        if (fake(email)) return;
        boolean ch = false;
        if (!ALL.contains(email)) { ALL.add(email); ch = true; }
        if (cur && !email.equals(current)) { current = email; ch = true; }
        if (ch) save(ctx);
    }

    public static synchronized String current() { return current; }

    public static synchronized JSONArray all() {
        JSONArray a = new JSONArray();
        for (int i = 0; i < ALL.size(); i++) a.put(ALL.get(i));
        return a;
    }
}
