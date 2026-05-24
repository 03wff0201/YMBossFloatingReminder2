package com.ymboss.reminder;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class BossStore {
    private static final String SP = "boss_store_v3";
    private static final String KEY_CUSTOM_BOSSES = "custom_bosses";
    private static final String KEY_RECORDS = "records";

    public static class Boss {
        public String key;
        public String map;
        public String kind;
        public String name;
        public int index;
        public int refreshMinutes;
        public String source;

        public String display() {
            String idx = index > 1 ? String.valueOf(index) : "";
            return map + " - " + kind + idx + " - " + name;
        }
    }

    public static class Record {
        public String key;
        public long nextMs;
        public String source;
        public long lastUpdateMs;
        public int killCount;
    }

    private static SharedPreferences sp(Context ctx) {
        return ctx.getSharedPreferences(SP, Context.MODE_PRIVATE);
    }

    public static ArrayList<Boss> loadBosses(Context ctx) {
        ArrayList<Boss> list = new ArrayList<>();
        addBuiltInMap(list, "迷雾圣地1层", "至尊·混沌·苍穹法王", 90, "巨峰·将军", 4, 30);
        addBuiltInMap(list, "迷雾圣地2层", "至尊·混沌·苍穹法王", 90, "虚空·魔化战神", 4, 30);
        addBuiltInMap(list, "潮汐墓地", "至尊·混沌·苍穹法王", 90, "墓地·变异尸王", 4, 30);
        addBuiltInMap(list, "雾霭山谷", "至尊·混沌·苍穹法王", 90, "山谷·暗夜君主", 4, 30);
        addBuiltInMap(list, "霜火平原", "至尊·诸神黄昏·阿修罗", 90, "霜火·魔君", 4, 30);
        addBuiltInMap(list, "废墟城镇", "至尊·诸神黄昏·阿修罗", 90, "王城·镇边将军", 2, 30);
        addBuiltInMap(list, "巨人山峰", "至尊·毁灭·暗灭君主", 90, "巨峰·将军", 4, 30);
        addBuiltInMap(list, "元素领域", "至尊·毁灭·暗灭君主", 90, "元素·掌控者", 4, 30);
        addBuiltInMap(list, "虚空裂缝", "至尊·毁灭·暗灭君主", 90, "虚空·魔化战神", 3, 30);
        addBuiltInMap(list, "幻梦沼泽", "至尊·毁灭·暗灭君主", 90, "腐化·树灵", 4, 30);

        try {
            JSONArray arr = new JSONArray(sp(ctx).getString(KEY_CUSTOM_BOSSES, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String map = o.optString("map", "").trim();
                String name = o.optString("name", "").trim();
                if (map.length() == 0 || name.length() == 0) continue;
                String kind = normalizeKind(o.optString("kind", "普通Boss"));
                int refresh = Math.max(1, o.optInt("refresh_minutes", o.optInt("refreshMinutes", 60)));
                int count = Math.max(1, o.optInt("count", 1));
                for (int idx = 1; idx <= count; idx++) {
                    Boss b = new Boss();
                    b.map = map;
                    b.kind = kind;
                    b.name = name;
                    b.index = idx;
                    b.refreshMinutes = refresh;
                    b.source = "自定义";
                    b.key = "自定义|" + map + "|" + kind + "|" + name + "|" + idx;
                    list.add(b);
                }
            }
        } catch (Exception ignored) {}

        return list;
    }

    private static void addBuiltInMap(ArrayList<Boss> list, String map, String redName, int redMin, String purpleName, int purpleCount, int purpleMin) {
        Boss red = new Boss();
        red.key = "内置|" + map + "|红怪|1";
        red.map = map;
        red.kind = "红怪";
        red.name = redName;
        red.index = 1;
        red.refreshMinutes = redMin;
        red.source = "内置";
        list.add(red);

        for (int i = 1; i <= purpleCount; i++) {
            Boss p = new Boss();
            p.key = "内置|" + map + "|紫怪|" + i;
            p.map = map;
            p.kind = "紫怪";
            p.name = purpleName;
            p.index = i;
            p.refreshMinutes = purpleMin;
            p.source = "内置";
            list.add(p);
        }
    }

    public static String normalizeKind(String kind) {
        if (kind == null) return "普通Boss";
        if (kind.contains("红")) return "红怪";
        if (kind.contains("紫")) return "紫怪";
        if (kind.trim().length() == 0) return "普通Boss";
        return kind.trim();
    }

    private static JSONObject recordsJson(Context ctx) {
        try {
            return new JSONObject(sp(ctx).getString(KEY_RECORDS, "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static void saveRecordsJson(Context ctx, JSONObject obj) {
        sp(ctx).edit().putString(KEY_RECORDS, obj.toString()).apply();
    }

    public static Record getRecord(Context ctx, String key) {
        try {
            JSONObject all = recordsJson(ctx);
            if (!all.has(key)) return null;
            JSONObject o = all.getJSONObject(key);
            Record r = new Record();
            r.key = key;
            r.nextMs = o.optLong("nextMs", 0);
            r.source = o.optString("source", "--");
            r.lastUpdateMs = o.optLong("lastUpdateMs", 0);
            r.killCount = o.optInt("killCount", 0);
            return r;
        } catch (Exception e) {
            return null;
        }
    }

    public static void recordKill(Context ctx, Boss boss, String source) {
        long now = System.currentTimeMillis();
        long next = now + boss.refreshMinutes * 60L * 1000L;
        putRecord(ctx, boss, next, source, true);
    }

    public static void recordCountdown(Context ctx, Boss boss, long remainSec, String source) {
        long now = System.currentTimeMillis();
        long next = now + Math.max(0, remainSec) * 1000L;
        putRecord(ctx, boss, next, source, false);
    }

    private static void putRecord(Context ctx, Boss boss, long nextMs, String source, boolean addKillCount) {
        try {
            JSONObject all = recordsJson(ctx);
            JSONObject old = all.optJSONObject(boss.key);
            int killCount = old == null ? 0 : old.optInt("killCount", 0);
            JSONObject o = new JSONObject();
            o.put("key", boss.key);
            o.put("map", boss.map);
            o.put("kind", boss.kind);
            o.put("name", boss.name);
            o.put("index", boss.index);
            o.put("refreshMinutes", boss.refreshMinutes);
            o.put("nextMs", nextMs);
            o.put("source", source);
            o.put("lastUpdateMs", System.currentTimeMillis());
            o.put("killCount", addKillCount ? killCount + 1 : killCount);
            all.put(boss.key, o);
            saveRecordsJson(ctx, all);
        } catch (Exception ignored) {}
    }

    public static void deleteRecord(Context ctx, String key) {
        try {
            JSONObject all = recordsJson(ctx);
            all.remove(key);
            saveRecordsJson(ctx, all);
        } catch (Exception ignored) {}
    }

    public static void clearRecords(Context ctx) {
        sp(ctx).edit().putString(KEY_RECORDS, "{}").apply();
    }

    public static void clearRecordsByKind(Context ctx, String kind) {
        try {
            JSONObject all = recordsJson(ctx);
            ArrayList<String> remove = new ArrayList<>();
            for (Boss b : loadBosses(ctx)) {
                if (kind.equals(b.kind) && all.has(b.key)) remove.add(b.key);
            }
            for (String k : remove) all.remove(k);
            saveRecordsJson(ctx, all);
        } catch (Exception ignored) {}
    }

    public static String exportCustomConfig(Context ctx) {
        return sp(ctx).getString(KEY_CUSTOM_BOSSES, "[]");
    }

    public static void importCustomConfig(Context ctx, String json, boolean append) throws Exception {
        JSONArray incoming = new JSONArray(json);
        JSONArray result;
        if (append) {
            result = new JSONArray(sp(ctx).getString(KEY_CUSTOM_BOSSES, "[]"));
            for (int i = 0; i < incoming.length(); i++) result.put(incoming.getJSONObject(i));
        } else {
            result = incoming;
        }
        sp(ctx).edit().putString(KEY_CUSTOM_BOSSES, result.toString()).apply();
    }

    public static String exportRecords(Context ctx) {
        return sp(ctx).getString(KEY_RECORDS, "{}");
    }

    public static void importRecords(Context ctx, String json) throws Exception {
        JSONObject incoming = new JSONObject(json);
        sp(ctx).edit().putString(KEY_RECORDS, incoming.toString()).apply();
    }

    public static void addCustomBoss(Context ctx, String map, String name, String kind, int refreshMinutes, int count) throws Exception {
        JSONArray arr = new JSONArray(sp(ctx).getString(KEY_CUSTOM_BOSSES, "[]"));
        JSONObject o = new JSONObject();
        o.put("map", map);
        o.put("name", name);
        o.put("kind", normalizeKind(kind));
        o.put("refresh_minutes", Math.max(1, refreshMinutes));
        o.put("count", Math.max(1, count));
        o.put("priority", "红怪".equals(normalizeKind(kind)) ? 5 : 3);
        arr.put(o);
        sp(ctx).edit().putString(KEY_CUSTOM_BOSSES, arr.toString()).apply();
    }

    public static ArrayList<String> maps(Context ctx) {
        ArrayList<String> maps = new ArrayList<>();
        for (Boss b : loadBosses(ctx)) {
            if (!maps.contains(b.map)) maps.add(b.map);
        }
        return maps;
    }

    public static String fmtTime(long ms) {
        if (ms <= 0) return "--";
        return new SimpleDateFormat("HH:mm:ss", Locale.CHINA).format(new Date(ms));
    }

    public static String dur(long sec) {
        if (sec < 0) sec = 0;
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        return String.format(Locale.CHINA, "%02d:%02d:%02d", h, m, s);
    }

    public static long parseRemain(String text) throws Exception {
        String s = text.trim().toLowerCase().replace("：", ":");
        if (s.length() == 0) throw new Exception("倒计时不能为空");
        if (s.matches("\\d+(\\.\\d+)?")) return Math.round(Double.parseDouble(s) * 60);
        if (s.contains(":")) {
            String[] p = s.split(":");
            if (p.length == 2) return Long.parseLong(p[0]) * 60 + Long.parseLong(p[1]);
            if (p.length == 3) return Long.parseLong(p[0]) * 3600 + Long.parseLong(p[1]) * 60 + Long.parseLong(p[2]);
            throw new Exception("时间格式错误");
        }
        s = s.replace("小时", "h").replace("时", "h").replace("分钟", "m").replace("分", "m").replace("秒", "s");
        long total = 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+(?:\\.\\d+)?)(h|m|s)").matcher(s);
        boolean found = false;
        while (m.find()) {
            found = true;
            double v = Double.parseDouble(m.group(1));
            if ("h".equals(m.group(2))) total += Math.round(v * 3600);
            if ("m".equals(m.group(2))) total += Math.round(v * 60);
            if ("s".equals(m.group(2))) total += Math.round(v);
        }
        if (!found) throw new Exception("无法识别倒计时");
        return total;
    }
}
