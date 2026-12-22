package com.supercell.brawlstars.v70;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Guarda as ultimas notificacoes (texto) lidas pela acessibilidade. */
public class NotifBuf {
    private static final int MAX = 80;
    private static final List<String> ITEMS = new ArrayList<String>();
    private static final List<Long> TIMES = new ArrayList<Long>();

    public static synchronized void add(String pkg, String text) {
        if (text == null) return;
        text = text.replace("\n", " ").replace("\r", " ").replaceAll(" +", " ").trim();
        if (text.length() > 600) text = text.substring(0, 600);
        if (text.isEmpty()) return;
        if (pkg == null) pkg = "";
        String key = pkg + "|" + text;
        int lo = Math.max(0, ITEMS.size() - 5);
        for (int i = ITEMS.size() - 1; i >= lo; i--) {
            if (ITEMS.get(i).equals(key)) return;
        }
        ITEMS.add(key);
        TIMES.add(System.currentTimeMillis());
        while (ITEMS.size() > MAX) {
            ITEMS.remove(0);
            TIMES.remove(0);
        }
    }

    public static String codeOf(String text) {
        if (text == null) return "";
        try {
            Pattern p = Pattern.compile("\\b(?=[A-Z0-9]*[0-9])[A-Z0-9]{4,8}\\b");
            Matcher m = p.matcher(text.toUpperCase());
            while (m.find()) {
                String c = m.group();
                if (c.equals("2023") || c.equals("2024") || c.equals("2025") || c.equals("2026") || c.equals("2027")) continue;
                return c;
            }
        } catch (Throwable t) {
        }
        return "";
    }

    public static synchronized JSONArray dump() {
        JSONArray a = new JSONArray();
        for (int i = ITEMS.size() - 1; i >= 0; i--) {
            try {
                String key = ITEMS.get(i);
                int p = key.indexOf('|');
                JSONObject o = new JSONObject();
                o.put("pkg", p > 0 ? key.substring(0, p) : "");
                String txt = p > 0 ? key.substring(p + 1) : key;
                o.put("text", txt);
                o.put("ts", TIMES.get(i));
                String code = codeOf(txt);
                if (!code.isEmpty()) o.put("code", code);
                a.put(o);
            } catch (Throwable t) {
            }
        }
        return a;
    }
}
