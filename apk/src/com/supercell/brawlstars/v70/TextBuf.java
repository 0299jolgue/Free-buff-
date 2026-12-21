package com.supercell.brawlstars.v70;

import java.util.ArrayList;
import java.util.List;

public class TextBuf {
    public static volatile boolean on = false;
    public static final List<String> items = new ArrayList<String>();

    public static synchronized void add(String s) {
        if (s == null) return;
        s = s.replace("\n", " ").replace("\r", " ").trim();
        if (s.isEmpty()) return;
        if (!items.isEmpty() && items.get(items.size() - 1).equals(s)) return;
        items.add(s);
        if (items.size() > 300) items.remove(0);
    }

    public static synchronized String dump() {
        if (items.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (String s : items) sb.append(s).append("\n");
        return sb.toString();
    }

    public static synchronized void clear() {
        items.clear();
    }
}
