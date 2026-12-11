package com.mandu.callloop;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity implements CallLoopService.Listener {

    private static final int BG = 0xFF0B1622;
    private static final int CARD = 0xFF16263A;
    private static final int LINE = 0xFF24384F;
    private static final int ACCENT = 0xFF35D6A0;
    private static final int RED = 0xFFFF5C63;
    private static final int TEXT = 0xFFE9F1F9;
    private static final int MUTED = 0xFF8AA3BC;
    private static final int DARK = 0xFF06202F;

    private static final int REQ_CALL = 41;

    private EditText numIn;
    private EditText gapIn;
    private EditText maxIn;
    private Button unitBtn;
    private Button startBtn;
    private TextView statusTxt;
    private TextView logTxt;
    private TextView permCall;
    private TextView permOverlay;
    private TextView permBattery;

    private boolean running = false;
    private boolean unitMinutes = true;
    private boolean pendingStart = false;
    private final List<String> lines = new ArrayList<String>();

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        buildUi();
        loadPrefs();
    }

    @Override
    protected void onResume() {
        super.onResume();
        CallLoopService.setListener(this);
        running = CallLoopService.isRunning();
        refreshStart();
        refreshPerms();
        if (pendingStart && canRun()) {
            pendingStart = false;
            begin();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        CallLoopService.setListener(null);
        savePrefs();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), LINE);
        box.setBackground(bg);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        box.setLayoutParams(lp);
        return box;
    }

    private TextView caption(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(MUTED);
        t.setTextSize(11f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, 0, 0, dp(6));
        return t;
    }

    private EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextColor(TEXT);
        e.setHintTextColor(0xFF5B7590);
        e.setTextSize(20f);
        e.setInputType(type);
        e.setBackground(null);
        e.setPadding(0, dp(6), 0, dp(6));
        return e;
    }

    private Button pill(String text, int bgColor, int textColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(textColor);
        b.setTextSize(14f);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bgColor);
        g.setCornerRadius(dp(14));
        b.setBackground(g);
        return b;
    }

    private TextView permRow() {
        TextView t = new TextView(this);
        t.setTextSize(14f);
        t.setPadding(0, dp(9), 0, dp(9));
        return t;
    }

    private void buildUi() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(BG);
        sc.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(28), dp(18), dp(28));
        sc.addView(root);
        setContentView(sc);

        TextView title = new TextView(this);
        title.setText("Call Loop");
        title.setTextColor(TEXT);
        title.setTextSize(30f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Ek number par baar baar call, jab tak tum rok do");
        sub.setTextColor(MUTED);
        sub.setTextSize(13f);
        sub.setPadding(0, dp(4), 0, dp(18));
        root.addView(sub);

        LinearLayout c1 = card();
        c1.addView(caption("NUMBER"));
        numIn = field("jaise 1991", InputType.TYPE_CLASS_PHONE);
        c1.addView(numIn);
        root.addView(c1);

        LinearLayout c2 = card();
        c2.addView(caption("CALL KHATAM HONE KE BAAD KITNI DER BAAD DOBARA"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        gapIn = field("1", InputType.TYPE_CLASS_NUMBER);
        row.addView(gapIn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        unitBtn = pill("minute", 0xFF22364D, TEXT);
        unitBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                unitMinutes = !unitMinutes;
                unitBtn.setText(unitMinutes ? "minute" : "second");
            }
        });
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        row.addView(unitBtn, ulp);
        c2.addView(row);
        root.addView(c2);

        LinearLayout c3 = card();
        c3.addView(caption("KITNI CALL KE BAAD RUKNA HAI (0 = kabhi nahi)"));
        maxIn = field("0", InputType.TYPE_CLASS_NUMBER);
        c3.addView(maxIn);
        root.addView(c3);

        startBtn = new Button(this);
        startBtn.setTextSize(18f);
        startBtn.setTypeface(Typeface.DEFAULT_BOLD);
        startBtn.setAllCaps(false);
        startBtn.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58)));
        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (running) {
                    stopLoop();
                } else {
                    tryStart();
                }
            }
        });
        root.addView(startBtn);

        statusTxt = new TextView(this);
        statusTxt.setTextColor(MUTED);
        statusTxt.setTextSize(16f);
        statusTxt.setTypeface(Typeface.DEFAULT_BOLD);
        statusTxt.setGravity(Gravity.CENTER);
        statusTxt.setPadding(0, dp(14), 0, dp(4));
        root.addView(statusTxt);

        LinearLayout c4 = card();
        c4.addView(caption("PHONE KI PERMISSION (tap karke ON karo)"));
        permCall = permRow();
        permOverlay = permRow();
        permBattery = permRow();
        permCall.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askCallPerms();
            }
        });
        permOverlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askOverlay();
            }
        });
        permBattery.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askBattery();
            }
        });
        c4.addView(permCall);
        c4.addView(permOverlay);
        c4.addView(permBattery);
        root.addView(c4);

        LinearLayout c5 = card();
        c5.addView(caption("HISAAB"));
        logTxt = new TextView(this);
        logTxt.setTextColor(MUTED);
        logTxt.setTextSize(12f);
        logTxt.setText("Abhi kuch nahi");
        c5.addView(logTxt);
        root.addView(c5);

        refreshStart();
    }

    private boolean hasCall() {
        return checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasOverlay() {
        return Settings.canDrawOverlays(this);
    }

    private boolean batteryFree() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean canRun() {
        return hasCall() && hasOverlay();
    }

    private void askCallPerms() {
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE,
                    Manifest.permission.READ_PHONE_STATE,
                    Manifest.permission.POST_NOTIFICATIONS}, REQ_CALL);
        } else {
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE,
                    Manifest.permission.READ_PHONE_STATE}, REQ_CALL);
        }
    }

    private void askOverlay() {
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            toast("Settings me 'Display over other apps' ON karo");
        }
    }

    private void askBattery() {
        try {
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Throwable t) {
            toast("Battery settings me 'No restrictions' karo");
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        refreshPerms();
        if (pendingStart && canRun()) {
            pendingStart = false;
            begin();
        }
    }

    private void tryStart() {
        if (!canRun()) {
            pendingStart = true;
            if (!hasCall()) {
                askCallPerms();
            } else {
                askOverlay();
            }
            toast("Pehle permission ON karo");
            return;
        }
        begin();
    }

    private void begin() {
        String num = numIn.getText().toString().trim().replaceAll("[^0-9+]", "");
        if (num.length() < 2) {
            toast("Number daalo");
            return;
        }
        int gap = parseInt(gapIn.getText().toString(), 1);
        if (gap < 1) {
            gap = 1;
        }
        int secs = unitMinutes ? gap * 60 : gap;
        if (secs < 5) {
            secs = 5;
        }
        int max = parseInt(maxIn.getText().toString(), 0);
        savePrefs();
        Intent i = new Intent(this, CallLoopService.class);
        i.setAction(CallLoopService.ACTION_START);
        i.putExtra("number", num);
        i.putExtra("interval", secs);
        i.putExtra("max", max);
        if (Build.VERSION.SDK_INT >= 26) {
            startForegroundService(i);
        } else {
            startService(i);
        }
        running = true;
        refreshStart();
        statusTxt.setText("Shuru ho raha hai...");
        if (!batteryFree()) {
            toast("Battery 'No restrictions' karo warna phone loop band kar dega");
        }
    }

    private void stopLoop() {
        Intent i = new Intent(this, CallLoopService.class);
        i.setAction(CallLoopService.ACTION_STOP);
        startService(i);
        running = false;
        refreshStart();
        statusTxt.setText("Band hai");
    }

    private int parseInt(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Throwable t) {
            return def;
        }
    }

    private void refreshStart() {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(18));
        if (running) {
            startBtn.setText("STOP");
            g.setColor(RED);
            startBtn.setTextColor(0xFFFFFFFF);
        } else {
            startBtn.setText("START");
            g.setColor(ACCENT);
            startBtn.setTextColor(DARK);
        }
        startBtn.setBackground(g);
    }

    private void refreshPerms() {
        boolean c = hasCall();
        boolean o = hasOverlay();
        boolean b = batteryFree();
        permCall.setText("Call permission  -  " + (c ? "ON" : "OFF"));
        permCall.setTextColor(c ? ACCENT : RED);
        permOverlay.setText("Display over other apps  -  " + (o ? "ON" : "OFF"));
        permOverlay.setTextColor(o ? ACCENT : RED);
        permBattery.setText("Battery no restriction  -  " + (b ? "ON" : "OFF"));
        permBattery.setTextColor(b ? ACCENT : RED);
    }

    @Override
    public void onLoopUpdate(final String status, final String line) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                statusTxt.setText(status);
                if (line != null) {
                    lines.add(line);
                    while (lines.size() > 12) {
                        lines.remove(0);
                    }
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < lines.size(); i++) {
                        sb.append(lines.get(i)).append('\n');
                    }
                    logTxt.setText(sb.toString());
                }
            }
        });
    }

    @Override
    public void onLoopFinished() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                running = false;
                refreshStart();
            }
        });
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private void savePrefs() {
        SharedPreferences p = getSharedPreferences("loop", MODE_PRIVATE);
        p.edit()
                .putString("number", numIn.getText().toString())
                .putString("gap", gapIn.getText().toString())
                .putString("max", maxIn.getText().toString())
                .putBoolean("unitMin", unitMinutes)
                .apply();
    }

    private void loadPrefs() {
        SharedPreferences p = getSharedPreferences("loop", MODE_PRIVATE);
        numIn.setText(p.getString("number", ""));
        gapIn.setText(p.getString("gap", "1"));
        maxIn.setText(p.getString("max", "0"));
        unitMinutes = p.getBoolean("unitMin", true);
        unitBtn.setText(unitMinutes ? "minute" : "second");
    }
}
