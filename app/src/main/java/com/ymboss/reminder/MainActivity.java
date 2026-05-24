package com.ymboss.reminder;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;
import android.view.View;
import android.graphics.Typeface;
import android.text.InputType;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class MainActivity extends Activity {

    private static final int REQ_OVERLAY = 1001;
    private static final int REQ_IMPORT_CONFIG = 2001;
    private static final int REQ_EXPORT_CONFIG = 2002;
    private static final int REQ_IMPORT_RECORDS = 2003;
    private static final int REQ_EXPORT_RECORDS = 2004;

    private TextView recommendText;
    private TextView statusText;
    private Spinner mapSpinner;
    private EditText countdownInput;
    private LinearLayout listBox;
    private Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            render();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        handler.post(ticker);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(18), dp(14), dp(18));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("圆梦三职业 Boss 刷新提醒");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView note = new TextView(this);
        note.setText("手机版原生版：支持悬浮窗、地图快捷记录、添加Boss、导入导出配置。不自动控制游戏。");
        note.setTextSize(13);
        note.setPadding(0, dp(6), 0, dp(8));
        root.addView(note);

        LinearLayout topBtns = row();
        Button perm = btn("悬浮窗权限");
        Button start = btn("启动悬浮窗");
        Button stop = btn("停止悬浮窗");
        topBtns.addView(perm);
        topBtns.addView(start);
        topBtns.addView(stop);
        root.addView(topBtns);

        perm.setOnClickListener(v -> requestOverlayPermission());
        start.setOnClickListener(v -> startFloating());
        stop.setOnClickListener(v -> {
            stopService(new Intent(this, FloatingBossService.class));
            toast("已停止悬浮窗");
        });

        recommendText = new TextView(this);
        recommendText.setTextSize(16);
        recommendText.setTypeface(Typeface.DEFAULT_BOLD);
        recommendText.setPadding(dp(10), dp(10), dp(10), dp(10));
        root.addView(recommendText);

        statusText = new TextView(this);
        statusText.setTextSize(13);
        statusText.setPadding(0, 0, 0, dp(8));
        root.addView(statusText);

        TextView mapLabel = label("地图快捷记录");
        root.addView(mapLabel);

        mapSpinner = new Spinner(this);
        root.addView(mapSpinner);

        countdownInput = new EditText(this);
        countdownInput.setHint("别人击杀倒计时，例如 18:30");
        countdownInput.setText("18:30");
        countdownInput.setInputType(InputType.TYPE_CLASS_TEXT);
        root.addView(countdownInput);

        LinearLayout mapBtns1 = row();
        Button redKill = btn("红怪已击杀");
        Button redCd = btn("红怪倒计时");
        mapBtns1.addView(redKill);
        mapBtns1.addView(redCd);
        root.addView(mapBtns1);

        LinearLayout mapBtns2 = row();
        Button purpleKill = btn("紫怪全清-我击杀");
        Button purpleCd = btn("紫怪全清-倒计时");
        mapBtns2.addView(purpleKill);
        mapBtns2.addView(purpleCd);
        root.addView(mapBtns2);

        LinearLayout mapBtns3 = row();
        Button allKill = btn("全图清空-我击杀");
        Button allCd = btn("全图清空-倒计时");
        mapBtns3.addView(allKill);
        mapBtns3.addView(allCd);
        root.addView(mapBtns3);

        redKill.setOnClickListener(v -> applyMap("红怪", true));
        redCd.setOnClickListener(v -> applyMap("红怪", false));
        purpleKill.setOnClickListener(v -> applyMap("紫怪", true));
        purpleCd.setOnClickListener(v -> applyMap("紫怪", false));
        allKill.setOnClickListener(v -> applyMap(null, true));
        allCd.setOnClickListener(v -> applyMap(null, false));

        LinearLayout manageBtns = row();
        Button addBoss = btn("添加Boss");
        Button importConfig = btn("导入配置");
        Button exportConfig = btn("导出配置");
        manageBtns.addView(addBoss);
        manageBtns.addView(importConfig);
        manageBtns.addView(exportConfig);
        root.addView(manageBtns);

        addBoss.setOnClickListener(v -> openAddBossDialog());
        importConfig.setOnClickListener(v -> openFile(REQ_IMPORT_CONFIG, "application/json"));
        exportConfig.setOnClickListener(v -> createFile(REQ_EXPORT_CONFIG, "custom_bosses.json"));

        LinearLayout recordBtns = row();
        Button importRecords = btn("导入记录");
        Button exportRecords = btn("导出记录");
        Button clear = btn("清空记录");
        recordBtns.addView(importRecords);
        recordBtns.addView(exportRecords);
        recordBtns.addView(clear);
        root.addView(recordBtns);

        importRecords.setOnClickListener(v -> openFile(REQ_IMPORT_RECORDS, "application/json"));
        exportRecords.setOnClickListener(v -> createFile(REQ_EXPORT_RECORDS, "monster_records_mobile.json"));
        clear.setOnClickListener(v -> confirmClear());

        TextView listTitle = label("当前 Boss 列表");
        root.addView(listTitle);

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(listBox);

        setContentView(scroll);
        render();
    }

    private void render() {
        renderMaps();
        renderRecommendation();
        renderList();
    }

    private void renderMaps() {
        ArrayList<String> maps = BossStore.maps(this);
        String old = mapSpinner.getSelectedItem() == null ? "" : mapSpinner.getSelectedItem().toString();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, maps);
        mapSpinner.setAdapter(adapter);
        int idx = maps.indexOf(old);
        if (idx >= 0) mapSpinner.setSelection(idx);
    }

    private BossStore.Boss bestBoss() {
        ArrayList<BossStore.Boss> bosses = BossStore.loadBosses(this);
        Collections.sort(bosses, new Comparator<BossStore.Boss>() {
            @Override
            public int compare(BossStore.Boss a, BossStore.Boss b) {
                return rank(a).compareTo(rank(b));
            }
        });
        return bosses.isEmpty() ? null : bosses.get(0);
    }

    private String rank(BossStore.Boss b) {
        BossStore.Record r = BossStore.getRecord(this, b.key);
        long sec = r == null ? 999999999 : (r.nextMs - System.currentTimeMillis()) / 1000;
        int g;
        if (r == null && "红怪".equals(b.kind)) g = 6;
        else if (r == null) g = 7;
        else if (sec <= 0 && "红怪".equals(b.kind)) g = 0;
        else if (sec <= 300 && "红怪".equals(b.kind)) g = 1;
        else if (sec <= 0) g = 2;
        else if (sec <= 300) g = 3;
        else if ("红怪".equals(b.kind)) g = 4;
        else g = 5;
        return g + "|" + String.format("%010d", Math.max(0, sec)) + "|" + b.map + "|" + b.kind + "|" + b.name + "|" + b.index;
    }

    private void renderRecommendation() {
        BossStore.Boss b = bestBoss();
        if (b == null) {
            recommendText.setText("当前建议：暂无Boss配置");
            statusText.setText("");
            return;
        }
        BossStore.Record r = BossStore.getRecord(this, b.key);
        if (r == null) {
            recommendText.setText("当前建议：先记录 " + b.map + " - " + b.kind);
            statusText.setText(b.name + "｜未记录｜打完点已击杀并记录");
            return;
        }
        long sec = (r.nextMs - System.currentTimeMillis()) / 1000;
        String st = sec <= 0 ? "已刷新" : (sec <= 300 ? "即将刷新" : "等待中");
        recommendText.setText("当前建议：" + b.map + " - " + b.kind + " - " + b.name);
        statusText.setText("状态：" + st + "｜剩余：" + BossStore.dur(sec) + "｜下次：" + BossStore.fmtTime(r.nextMs));
    }

    private void renderList() {
        listBox.removeAllViews();
        ArrayList<BossStore.Boss> bosses = BossStore.loadBosses(this);
        Collections.sort(bosses, (a, b) -> rank(a).compareTo(rank(b)));

        int limit = Math.min(30, bosses.size());
        for (int i = 0; i < limit; i++) {
            BossStore.Boss b = bosses.get(i);
            listBox.addView(bossView(b));
        }
    }

    private View bossView(BossStore.Boss b) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(10), dp(10), dp(10), dp(10));

        TextView t = new TextView(this);
        t.setText(b.display());
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(14);
        box.addView(t);

        TextView s = new TextView(this);
        BossStore.Record r = BossStore.getRecord(this, b.key);
        if (r == null) {
            s.setText("未记录｜刷新间隔 " + b.refreshMinutes + " 分钟");
        } else {
            long sec = (r.nextMs - System.currentTimeMillis()) / 1000;
            String st = sec <= 0 ? "已刷新" : (sec <= 300 ? "即将刷新" : "等待中");
            s.setText(st + "｜剩余 " + BossStore.dur(sec) + "｜下次 " + BossStore.fmtTime(r.nextMs));
        }
        box.addView(s);

        LinearLayout buttons = row();
        Button kill = btn("已击杀");
        Button cd = btn("倒计时");
        Button del = btn("删记录");
        buttons.addView(kill);
        buttons.addView(cd);
        buttons.addView(del);
        box.addView(buttons);

        kill.setOnClickListener(v -> {
            BossStore.recordKill(this, b, "手机App-单只击杀");
            render();
            toast("已记录击杀");
        });
        cd.setOnClickListener(v -> {
            try {
                long sec = BossStore.parseRemain(countdownInput.getText().toString());
                BossStore.recordCountdown(this, b, sec, "手机App-单只倒计时");
                render();
                toast("已记录倒计时");
            } catch (Exception e) {
                toast(e.getMessage());
            }
        });
        del.setOnClickListener(v -> {
            BossStore.deleteRecord(this, b.key);
            render();
            toast("已删除记录");
        });

        return box;
    }

    private void applyMap(String kind, boolean kill) {
        if (mapSpinner.getSelectedItem() == null) return;
        String map = mapSpinner.getSelectedItem().toString();
        ArrayList<BossStore.Boss> bosses = BossStore.loadBosses(this);
        long remain = 0;
        if (!kill) {
            try {
                remain = BossStore.parseRemain(countdownInput.getText().toString());
            } catch (Exception e) {
                toast(e.getMessage());
                return;
            }
        }

        int n = 0;
        for (BossStore.Boss b : bosses) {
            if (!map.equals(b.map)) continue;
            if (kind != null && !kind.equals(b.kind)) continue;
            if (kill) BossStore.recordKill(this, b, "手机App-地图击杀");
            else BossStore.recordCountdown(this, b, remain, "手机App-地图倒计时");
            n++;
        }
        render();
        toast("已处理 " + n + " 只");
    }

    private void openAddBossDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));

        EditText map = input("地图名");
        EditText name = input("Boss名称");
        EditText kind = input("类型：红怪 / 紫怪 / 普通Boss");
        kind.setText("红怪");
        EditText refresh = input("刷新分钟");
        refresh.setInputType(InputType.TYPE_CLASS_NUMBER);
        refresh.setText("90");
        EditText count = input("数量");
        count.setInputType(InputType.TYPE_CLASS_NUMBER);
        count.setText("1");

        box.addView(map);
        box.addView(name);
        box.addView(kind);
        box.addView(refresh);
        box.addView(count);

        new AlertDialog.Builder(this)
                .setTitle("添加 Boss")
                .setView(box)
                .setPositiveButton("保存", (d, w) -> {
                    try {
                        BossStore.addCustomBoss(
                                this,
                                map.getText().toString().trim(),
                                name.getText().toString().trim(),
                                kind.getText().toString().trim(),
                                Integer.parseInt(refresh.getText().toString().trim()),
                                Integer.parseInt(count.getText().toString().trim())
                        );
                        render();
                        toast("已添加Boss");
                    } catch (Exception e) {
                        toast("添加失败：" + e.getMessage());
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("清空记录")
                .setMessage("确认清空全部刷新记录？")
                .setPositiveButton("清空", (d, w) -> {
                    BossStore.clearRecords(this);
                    render();
                    toast("已清空");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void requestOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, REQ_OVERLAY);
        } else {
            toast("已经有悬浮窗权限");
        }
    }

    private void startFloating() {
        if (!Settings.canDrawOverlays(this)) {
            toast("请先授权悬浮窗权限");
            requestOverlayPermission();
            return;
        }
        startService(new Intent(this, FloatingBossService.class));
        toast("悬浮窗已启动，可以切回游戏");
    }

    private void openFile(int code, String type) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(type);
        startActivityForResult(i, code);
    }

    private void createFile(int code, String name) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, name);
        startActivityForResult(i, code);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;

        try {
            Uri uri = data.getData();
            if (requestCode == REQ_IMPORT_CONFIG) {
                String json = readUri(uri);
                BossStore.importCustomConfig(this, json, false);
                render();
                toast("配置已导入");
            } else if (requestCode == REQ_IMPORT_RECORDS) {
                String json = readUri(uri);
                BossStore.importRecords(this, json);
                render();
                toast("记录已导入");
            } else if (requestCode == REQ_EXPORT_CONFIG) {
                writeUri(uri, BossStore.exportCustomConfig(this));
                toast("配置已导出");
            } else if (requestCode == REQ_EXPORT_RECORDS) {
                writeUri(uri, BossStore.exportRecords(this));
                toast("记录已导出");
            }
        } catch (Exception e) {
            toast("操作失败：" + e.getMessage());
        }
    }

    private String readUri(Uri uri) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        byte[] buf = new byte[in.available()];
        int n = in.read(buf);
        in.close();
        return new String(buf, 0, n, StandardCharsets.UTF_8);
    }

    private void writeUri(Uri uri, String text) throws Exception {
        OutputStream out = getContentResolver().openOutputStream(uri);
        out.write(text.getBytes(StandardCharsets.UTF_8));
        out.close();
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        return row;
    }

    private Button btn(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(13);
        b.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        return b;
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(16);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(12), 0, dp(6));
        return t;
    }

    private EditText input(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        return e;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
