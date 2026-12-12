package com.mandu.callloop;

import android.Manifest;
import android.app.Activity;
import android.app.StatusBarManager;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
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

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity implements CallLoopService.Listener {

    private static int TOP = 0xFF102234;
    private static int MID = 0xFF08111B;
    private static int BOT = 0xFF04080D;
    private static int GLASS = 0xFF13243A;
    private static int GLASS_LINE = 0xFF1E3450;
    private static int ACCENT = 0xFF35D6A0;
    private static int RED = 0xFFFF5C63;
    private static int TEXT = 0xFFEAF3FB;
    private static int MUTED = 0xFF93A9BF;
    private static int DARK = 0xFF05202F;
    private static int HINT = 0xFF4F6579;
    private static int PILL = 0xFF22384F;

    private static final int REQ_CALL = 41;
    private static final int REQ_ROLE = 42;

    private static final int T_DATA = 0;
    private static final int T_CUT = 1;
    private static final int T_MUTE = 2;
    private static final int T_BOOT = 3;
    private static final int T_SPK = 4;
    private static final int T_HOLD = 5;
    private static final int T_TICK = 6;
    private static final int T_CUTCONN = 7;
    private static final int T_VIBE = 8;
    private static final int T_SUM = 9;
    private static final int T_RETRY = 10;
    private static final int T_SETTLE = 11;
    private static final int T_FAILSTOP = 12;
    private static final int T_CRASHSHARE = 13;
    private static final int T_CMD = 14;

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
    private View dotCall;
    private View dotOverlay;
    private View dotBattery;

    private boolean running = false;
    private boolean unitMinutes = true;
    private boolean pendingStart = false;
    private boolean notifOnly = false;
    private Button cardModeBtn;
    private Button notifModeBtn;
    private TextView roleTxt;
    private Button roleBtn;
    private TextView muteChip;
    private TextView spkChip;
    private boolean liveTickStarted = false;
    private final List<String> lines = new ArrayList<String>();
    private final Button[] toggles = new Button[15];
    private final boolean[] flags = new boolean[15];
    private EditText cutSecIn;
    private Button mode1Btn;
    private Button mode2Btn;
    private int timerMode = 2;
    private EditText cmdIn;
    private TextView cmdOut;
    private LinearLayout cmdArea;
    private LinearLayout cmdAct;
    private CommandParser.Result cmdPreview;

    @Override
    protected void onCreate(Bundle saved) {
        try {
            super.onCreate(saved);
            applyTheme(this);
            startLiveTick();
            buildUi();
            loadPrefs();
        } catch (Throwable t) {
            LoopApp.saveCrash(this, t);
            try {
                showFallback(t);
            } catch (Throwable ignored) {
            }
        }
        showLastCrash();
    }

    private void showFallback(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        ScrollView sc = new ScrollView(this);
        TextView tv = new TextView(this);
        tv.setText("App start nahi ho payi. Ye error hai:\n\n" + sw.toString());
        tv.setTextSize(12f);
        tv.setTextColor(0xFFFFFFFF);
        tv.setPadding(30, 60, 30, 30);
        sc.setBackgroundColor(0xFF08111B);
        sc.addView(tv);
        setContentView(sc);
    }

    private void showLastCrash() {
        try {
            final String crash = LoopApp.readCrash(this);
            if (crash == null) {
                return;
            }
            LoopApp.clearCrash(this);
            android.app.AlertDialog.Builder bld = new android.app.AlertDialog.Builder(this)
                    .setTitle("Pichhli baar app band ho gayi thi")
                    .setMessage(crash.length() > 1800 ? crash.substring(0, 1800) + "..." : crash)
                    .setPositiveButton("Theek hai", null);
            if (getSharedPreferences("loop", MODE_PRIVATE).getBoolean("crashShare", true)) {
                bld.setNeutralButton("Share", new android.content.DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(android.content.DialogInterface d, int w) {
                            try {
                                Intent send = new Intent(Intent.ACTION_SEND);
                                send.setType("text/plain");
                                send.putExtra(Intent.EXTRA_SUBJECT, "Call Loop error");
                                send.putExtra(Intent.EXTRA_TEXT, crash);
                                startActivity(Intent.createChooser(send, "Error bhejo"));
                            } catch (Throwable ignored) {
                            }
                        }
                    });
            }
            bld.show();
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        CallLoopService.setListener(this);
        running = CallLoopService.isRunning();
        refreshStart();
        refreshPerms();
        refreshRole();
        refreshFeatures();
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

    private GradientDrawable glass() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(GLASS);
        g.setCornerRadius(dp(26));
        g.setStroke(dp(1), GLASS_LINE);
        return g;
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(glass());
        box.setElevation(dp(6));
        box.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        box.setLayoutParams(lp);
        return box;
    }

    private TextView caption(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(MUTED);
        t.setTextSize(10f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setLetterSpacing(0.12f);
        t.setPadding(0, 0, 0, dp(4));
        return t;
    }

    private EditText field(String hint, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextColor(TEXT);
        e.setHintTextColor(HINT);
        e.setTextSize(24f);
        e.setTypeface(Typeface.DEFAULT_BOLD);
        e.setInputType(type);
        e.setBackground(null);
        e.setPadding(0, dp(4), 0, dp(4));
        return e;
    }

    private Button pill(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(TEXT);
        b.setTextSize(13f);
        b.setAllCaps(false);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setPadding(dp(16), 0, dp(16), 0);
        GradientDrawable g = new GradientDrawable();
        g.setColor(PILL);
        g.setCornerRadius(dp(16));
        b.setBackground(g);
        return b;
    }

    private View dot() {
        View v = new View(this);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(RED);
        v.setBackground(d);
        return v;
    }

    private LinearLayout permRow(String text, View dot, TextView label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(9), dp(9));
        dlp.rightMargin = dp(12);
        row.addView(dot, dlp);
        label.setText(text);
        label.setTextColor(TEXT);
        label.setTextSize(14f);
        row.addView(label);
        return row;
    }


    private void applyTheme(Context ctx) {
        int mode = ctx.getSharedPreferences("loop", MODE_PRIVATE).getInt("theme", 0);
        boolean dark = mode == 1;
        if (mode == 0) {
            int night = ctx.getResources().getConfiguration().uiMode
                    & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            dark = night == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        }
        if (dark) {
            TOP = 0xFF102234;
            MID = 0xFF08111B;
            BOT = 0xFF04080D;
            GLASS = 0xFF13243A;
            GLASS_LINE = 0xFF1E3450;
            ACCENT = 0xFF35D6A0;
            RED = 0xFFFF5C63;
            TEXT = 0xFFEAF3FB;
            MUTED = 0xFF93A9BF;
            DARK = 0xFF05202F;
            HINT = 0xFF4F6579;
            PILL = 0xFF1B2E45;
        } else {
            TOP = 0xFFF7F9FC;
            MID = 0xFFEFF3F8;
            BOT = 0xFFE6EBF2;
            GLASS = 0xFFFFFFFF;
            GLASS_LINE = 0xFFD9E1EB;
            ACCENT = 0xFF0E7C5A;
            RED = 0xFFC5221F;
            TEXT = 0xFF16202B;
            MUTED = 0xFF5C6B7A;
            DARK = 0xFF0B1B2B;
            HINT = 0xFF8A97A6;
            PILL = 0xFFE7EDF5;
        }
    }

    private TextView liveChip(String label) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(13f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        styleChip(t, false);
        return t;
    }

    private void styleChip(TextView t, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? ACCENT : PILL);
        g.setCornerRadius(dp(20));
        t.setBackground(g);
        t.setTextColor(on ? DARK : TEXT);
    }

    private void refreshLive() {
        if (muteChip == null || spkChip == null) {
            return;
        }
        boolean m = CallLoopService.liveMute;
        muteChip.setText(m ? "Unmute" : "Mute");
        styleChip(muteChip, m);
        styleChip(spkChip, CallLoopService.liveSpeaker);
    }

    private void sendLoop(String action) {
        try {
            Intent i = new Intent(this, CallLoopService.class);
            i.setAction(action);
            startService(i);
        } catch (Throwable t) {
            toast("Control nahi chala");
        }
        refreshLive();
    }

    private void startLiveTick() {
        if (liveTickStarted) {
            return;
        }
        liveTickStarted = true;
        final android.os.Handler h = new android.os.Handler();
        h.postDelayed(new Runnable() {
            @Override
            public void run() {
                refreshLive();
                h.postDelayed(this, 800);
            }
        }, 800);
    }

    private void buildUi() {
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{TOP, MID, BOT});
        ScrollView sc = new ScrollView(this);
        sc.setBackground(bg);
        sc.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(4), dp(18), dp(26));
        sc.addView(root);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(bg);
        outer.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(outer);
        LinearLayout topBox = new LinearLayout(this);
        topBox.setOrientation(LinearLayout.VERTICAL);
        topBox.setGravity(Gravity.CENTER_HORIZONTAL);
        topBox.setPadding(0, dp(20), 0, dp(10));

        startBtn = new Button(this);
        startBtn.setText("START");
        startBtn.setTextSize(17f);
        startBtn.setTypeface(Typeface.DEFAULT_BOLD);
        startBtn.setAllCaps(false);
        startBtn.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(152), dp(152));
        blp.gravity = Gravity.CENTER_HORIZONTAL;
        blp.bottomMargin = dp(4);
        startBtn.setLayoutParams(blp);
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
        topBox.addView(startBtn);

        LinearLayout roleRow = new LinearLayout(this);
        roleRow.setOrientation(LinearLayout.HORIZONTAL);
        roleRow.setGravity(Gravity.CENTER_VERTICAL);
        roleRow.setPadding(dp(18), dp(6), dp(18), 0);
        roleTxt = new TextView(this);
        roleTxt.setTextColor(MUTED);
        roleTxt.setTextSize(13f);
        roleTxt.setText("Default dialer: OFF");
        roleRow.addView(roleTxt, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        roleBtn = pill("Default dialer banao");
        roleRow.addView(roleBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));
        roleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askDialerRole();
            }
        });
        topBox.addView(roleRow);

        LinearLayout liveRow = new LinearLayout(this);
        liveRow.setOrientation(LinearLayout.HORIZONTAL);
        liveRow.setPadding(dp(18), dp(8), dp(18), 0);
        muteChip = liveChip("Mute");
        muteChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendLoop(CallLoopService.ACTION_MUTE);
            }
        });
        liveRow.addView(muteChip, new LinearLayout.LayoutParams(0, dp(40), 1f));
        spkChip = liveChip("Speaker");
        spkChip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendLoop(CallLoopService.ACTION_SPEAKER);
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        slp.leftMargin = dp(8);
        liveRow.addView(spkChip, slp);
        topBox.addView(liveRow);
        outer.addView(topBox, 0);


        TextView title = new TextView(this);
        title.setText("Call Loop");
        title.setTextColor(TEXT);
        title.setTextSize(32f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.02f);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Call chhoote to phir se laga de, jab tak tum rok do");
        sub.setTextColor(MUTED);
        sub.setTextSize(13f);
        sub.setPadding(0, dp(6), 0, dp(20));
        root.addView(sub);

        LinearLayout c1 = card();
        c1.addView(caption("NUMBER"));
        numIn = field("1991", InputType.TYPE_CLASS_PHONE);
        c1.addView(numIn);
        root.addView(c1);

        LinearLayout c2 = card();
        c2.addView(caption("CALL CHHUTE KE BAAD KITNI DER BAAD DOBARA"));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        gapIn = field("1", InputType.TYPE_CLASS_NUMBER);
        row.addView(gapIn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        unitBtn = pill("minute");
        unitBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                unitMinutes = !unitMinutes;
                unitBtn.setText(unitMinutes ? "minute" : "second");
            }
        });
        row.addView(unitBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(46)));
        c2.addView(row);

        LinearLayout trow = new LinearLayout(this);
        trow.setOrientation(LinearLayout.HORIZONTAL);
        trow.setPadding(0, dp(10), 0, 0);
        mode1Btn = pill("Call ke baad");
        mode2Btn = pill("Call ke saath");
        LinearLayout.LayoutParams t1 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        t1.rightMargin = dp(8);
        trow.addView(mode1Btn, t1);
        trow.addView(mode2Btn, new LinearLayout.LayoutParams(0, dp(42), 1f));
        mode1Btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                timerMode = 1;
                refreshTimerMode();
                savePrefs();
            }
        });
        mode2Btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                timerMode = 2;
                refreshTimerMode();
                savePrefs();
            }
        });
        c2.addView(trow);

        TextView tHint = new TextView(this);
        tHint.setText("Call ke saath: call lagate hi timer shuru, poora hote hi call cut aur turant nayi call. Call ke baad: call khatam hone ke baad timer shuru, phir nayi call.");
        tHint.setTextColor(MUTED);
        tHint.setTextSize(11f);
        tHint.setPadding(0, dp(10), 0, 0);
        c2.addView(tHint);

        root.addView(c2);

        LinearLayout cCmd = card();
        cCmd.addView(caption("COMMAND BOX (OFFLINE)"));
        toggleRow(cCmd, T_CMD, "Command box",
                "Likh kar setting badlo. Sab kuch phone me hi hota hai - internet, key ya mic nahi lagta.");

        cmdArea = new LinearLayout(this);
        cmdArea.setOrientation(LinearLayout.VERTICAL);
        cmdArea.setPadding(0, dp(10), 0, 0);

        cmdIn = new EditText(this);
        cmdIn.setHint("jaise: 1991 par har 5 minute, 10 call, speaker on");
        cmdIn.setTextColor(TEXT);
        cmdIn.setHintTextColor(HINT);
        cmdIn.setTextSize(15f);
        cmdIn.setBackground(glass());
        cmdIn.setPadding(dp(12), dp(10), dp(12), dp(10));
        cmdIn.setMinLines(2);
        cmdIn.setGravity(Gravity.TOP | Gravity.START);
        cmdArea.addView(cmdIn);

        Button cmdGo = pill("Samajh lo");
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        goLp.topMargin = dp(10);
        cmdArea.addView(cmdGo, goLp);

        cmdOut = new TextView(this);
        cmdOut.setTextSize(13f);
        cmdOut.setTextColor(ACCENT);
        cmdOut.setPadding(0, dp(10), 0, 0);
        cmdOut.setVisibility(View.GONE);
        cmdArea.addView(cmdOut);

        cmdAct = new LinearLayout(this);
        cmdAct.setOrientation(LinearLayout.HORIZONTAL);
        cmdAct.setPadding(0, dp(10), 0, 0);
        cmdAct.setVisibility(View.GONE);
        Button cmdApply = pill("Apply");
        cmdApply.setTextColor(DARK);
        GradientDrawable applyBg = new GradientDrawable();
        applyBg.setColor(ACCENT);
        applyBg.setCornerRadius(dp(16));
        cmdApply.setBackground(applyBg);
        Button cmdCancel = pill("Cancel");
        LinearLayout.LayoutParams half1 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        half1.rightMargin = dp(8);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        cmdAct.addView(cmdApply, half1);
        cmdAct.addView(cmdCancel, half2);
        cmdArea.addView(cmdAct);

        cCmd.addView(cmdArea);
        root.addView(cCmd);

        cmdGo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cmdPreview = CommandParser.parse(cmdIn.getText().toString());
                cmdOut.setVisibility(View.VISIBLE);
                if (cmdPreview.isEmpty()) {
                    cmdOut.setTextColor(RED);
                    cmdOut.setText("samajh nahi aaya. Aise likho: 1991 par har 5 minute, 10 call, speaker on");
                    cmdAct.setVisibility(View.GONE);
                } else {
                    cmdOut.setTextColor(ACCENT);
                    cmdOut.setText("samajh gaya: " + cmdPreview.summary());
                    cmdAct.setVisibility(View.VISIBLE);
                }
            }
        });

        cmdApply.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (cmdPreview == null || cmdPreview.isEmpty()) {
                    return;
                }
                if (running) {
                    toast("Loop chal raha hai - pehle band karo, phir setting lagao");
                    return;
                }
                String done = cmdPreview.summary();
                applyCommand(cmdPreview);
                savePrefs();
                cmdAct.setVisibility(View.GONE);
                cmdOut.setTextColor(ACCENT);
                cmdOut.setText("lag gaya: " + done);
            }
        });

        cmdCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cmdAct.setVisibility(View.GONE);
                cmdOut.setVisibility(View.GONE);
                cmdPreview = null;
            }
        });

        LinearLayout c3 = card();
        c3.addView(caption("KITNI CALL KE BAAD RUKNA HAI  (0 = kabhi nahi)"));
        maxIn = field("0", InputType.TYPE_CLASS_NUMBER);
        c3.addView(maxIn);
        root.addView(c3);

        LinearLayout cMode = card();
        cMode.addView(caption("LOOP KE WAQT APP KI SCREEN"));
        LinearLayout mrow = new LinearLayout(this);
        mrow.setOrientation(LinearLayout.HORIZONTAL);
        cardModeBtn = pill("Full card");
        notifModeBtn = pill("Sirf notification");
        LinearLayout.LayoutParams mlp1 = new LinearLayout.LayoutParams(0, dp(46), 1f);
        mlp1.rightMargin = dp(8);
        mrow.addView(cardModeBtn, mlp1);
        mrow.addView(notifModeBtn, new LinearLayout.LayoutParams(0, dp(46), 1f));
        cardModeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                notifOnly = false;
                refreshMode();
                savePrefs();
            }
        });
        notifModeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                notifOnly = true;
                refreshMode();
                savePrefs();
            }
        });
        cMode.addView(mrow);
        TextView modeHint = new TextView(this);
        modeHint.setText("Ye sirf loop ki call par lagta hai - incoming call par nahi. Full card: loop ki call par app ka card upar aayega. Sirf notification: phone home chala jayega, sirf notification dikhega.");
        modeHint.setTextColor(MUTED);
        modeHint.setTextSize(11f);
        modeHint.setPadding(0, dp(10), 0, 0);
        cMode.addView(modeHint);
        root.addView(cMode);

        LinearLayout cIncoming = card();
        cIncoming.addView(caption("CALL AANE PAR"));
        TextView inHint = new TextView(this);
        inHint.setText("Koi bhi call aaye to kaisa dikhe. Full screen: call screen khud khulti hai. Sirf notification: upar banner, Answer aur Decline ke saath.");
        inHint.setTextColor(MUTED);
        inHint.setTextSize(11f);
        cIncoming.addView(inHint);
        LinearLayout inSeg = new LinearLayout(this);
        inSeg.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        inLp.topMargin = dp(10);
        inSeg.setLayoutParams(inLp);
        final int curIn = getSharedPreferences("loop", MODE_PRIVATE).getInt("incomingUi", 0);
        String[] inNames = {"Full screen", "Notification"};
        for (int i = 0; i < 2; i++) {
            final int mode = i;
            Button ib = pill(inNames[i]);
            if (curIn == i) {
                ib.setTextColor(ACCENT);
            }
            ib.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    getSharedPreferences("loop", MODE_PRIVATE).edit().putInt("incomingUi", mode).apply();
                    recreate();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.rightMargin = dp(6);
            inSeg.addView(ib, lp);
        }
        cIncoming.addView(inSeg);
        root.addView(cIncoming);




        statusTxt = new TextView(this);
        statusTxt.setTextColor(MUTED);
        statusTxt.setTextSize(15f);
        statusTxt.setTypeface(Typeface.DEFAULT_BOLD);
        statusTxt.setGravity(Gravity.CENTER);
        statusTxt.setPadding(0, dp(12), 0, dp(16));
        statusTxt.setText("Band hai");
        root.addView(statusTxt);

        LinearLayout c4 = card();
        c4.addView(caption("PHONE KI PERMISSION"));
        permCall = new TextView(this);
        permOverlay = new TextView(this);
        permBattery = new TextView(this);
        dotCall = dot();
        dotOverlay = dot();
        dotBattery = dot();

        LinearLayout r1 = permRow("Call permission", dotCall, permCall);
        LinearLayout r2 = permRow("Display over other apps", dotOverlay, permOverlay);
        LinearLayout r3 = permRow("Battery no restriction", dotBattery, permBattery);

        r1.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askCallPerms();
            }
        });
        r2.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askOverlay();
            }
        });
        r3.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                askBattery();
            }
        });
        c4.addView(r1);
        c4.addView(r2);
        c4.addView(r3);
        root.addView(c4);

        LinearLayout c5 = card();
        c5.addView(caption("HISAAB"));
        logTxt = new TextView(this);
        logTxt.setTextColor(MUTED);
        logTxt.setTextSize(12f);
        logTxt.setText("Abhi kuch nahi");
        c5.addView(logTxt);
        root.addView(c5);

        LinearLayout cNew = card();
        cNew.addView(caption("NAYE SWITCHES (ON/OFF)"));
        root.addView(cNew);

        LinearLayout cFeat = card();
        cFeat.addView(caption("SMART SETTINGS"));

        toggleRow(cFeat, T_DATA, "Smart data check",
                "Data chal raha ho to call nahi lagayegi. Data band ho to hi call jayegi.");

        toggleRow(cFeat, T_CUT, "Auto-cut",
                "Call lage to itne second baad khud cut ho jayegi, phir interval ke baad dobara.");

        LinearLayout cutBox = new LinearLayout(this);
        cutBox.setOrientation(LinearLayout.HORIZONTAL);
        cutBox.setGravity(Gravity.CENTER_VERTICAL);
        cutBox.setPadding(0, 0, 0, dp(4));
        TextView cutLbl = new TextView(this);
        cutLbl.setText("Call kitne second chale");
        cutLbl.setTextColor(MUTED);
        cutLbl.setTextSize(12f);
        cutBox.addView(cutLbl, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        cutSecIn = field("30", InputType.TYPE_CLASS_NUMBER);
        cutSecIn.setTextSize(18f);
        cutBox.addView(cutSecIn, new LinearLayout.LayoutParams(
                dp(90), ViewGroup.LayoutParams.WRAP_CONTENT));
        cFeat.addView(cutBox);

        toggleRow(cFeat, T_MUTE, "Call mute",
                "Call lage to mic band rahega - IVR ki awaaz sunni nahi padegi.");

        toggleRow(cFeat, T_SPK, "Speaker auto ON",
                "Call lage to awaaz speaker par chali jayegi.");

        toggleRow(cFeat, T_HOLD, "Hold auto (dialer chahiye)",
                "Call lage to hold par chali jayegi. Ye sirf tab kaam karta hai jab app default dialer ho - warna hold nahi lagega aur call chalti rahegi.");

        LinearLayout tileBox = new LinearLayout(this);
        tileBox.setOrientation(LinearLayout.VERTICAL);
        tileBox.setPadding(0, dp(10), 0, dp(10));
        LinearLayout tileTop = new LinearLayout(this);
        tileTop.setOrientation(LinearLayout.HORIZONTAL);
        tileTop.setGravity(Gravity.CENTER_VERTICAL);
        TextView tileLbl = new TextView(this);
        tileLbl.setText("Quick tile (shade se on/off)");
        tileLbl.setTextColor(TEXT);
        tileLbl.setTextSize(14f);
        tileTop.addView(tileLbl, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button tileBtn = pill("Tile add karo");
        tileTop.addView(tileBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));
        tileBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                addTile();
            }
        });
        tileBox.addView(tileTop);
        TextView tileHint = new TextView(this);
        tileHint.setText("Tile ko on/off app se control nahi kar sakte - wo phone ke shade me hota hai. Android 13+ par button seedha add kar dega; warna shade kholo, edit (pencil) dabao, Call Loop tile add karo.");
        tileHint.setTextColor(MUTED);
        tileHint.setTextSize(11f);
        tileHint.setPadding(0, dp(6), 0, 0);
        tileBox.addView(tileHint);
        cFeat.addView(tileBox);

        toggleRow(cFeat, T_BOOT, "Restart ke baad chalu",
                "Phone restart ho aur loop pehle chalu tha to apne aap shuru ho jayega.");

        toggleRow(cNew, T_CRASHSHARE, "Crash report share button",
                "App band hone ke baad jo error dialog aata hai, usme Share button dikhega taaki error bhej sako. OFF karne par sirf Theek hai rahega.");

        toggleRow(cNew, T_FAILSTOP, "5 fail par loop band",
                "Agar lagatar 5 call lag hi na paye (network ya SIM problem) to loop khud band ho jayega aur bata dega. OFF karne par loop chalta rahega.");

        toggleRow(cNew, T_SETTLE, "Call ke baad 2 second ruko",
                "Ek call khatam hone ke baad agli call 2 second baad lagti hai, taaki phone purani call poori tarah band kar le. OFF karne par turant agli call.");

        toggleRow(cNew, T_RETRY, "Fail par 15 second rukо",
                "Call lagane me fail ho jaye (network ya signal issue) to agla try 15 second baad hoga, turant nahi. OFF karne par turant agla try hoga.");

        toggleRow(cNew, T_SUM, "Loop summary",
                "Loop band hone par log me likha aayega kitni call lagi aur kitni judi.");

        toggleRow(cNew, T_VIBE, "Call judne par vibrate",
                "Call connect hote hi phone halka vibrate karega - screen dekhe bina pata chal jayega.");

        toggleRow(cNew, T_CUTCONN, "Auto-cut connect ke baad se",
                "Auto-cut ka time call judne ke baad se ginta hai, lagne ke baad se nahi. OFF karne par purana tarika - number lagne ke baad se.");

        toggleRow(cNew, T_TICK, "Notification har second",
                "Countdown notification me har second update hota hai. OFF karne par har 5 second me - battery thodi bachegi.");

        root.addView(cFeat);

        LinearLayout cTheme = card();
        cTheme.addView(caption("THEME"));
        TextView themeHint = new TextView(this);
        themeHint.setText("App bhar me lagu hota hai - restart ke baad bhi yaad rahega");
        themeHint.setTextColor(MUTED);
        themeHint.setTextSize(11f);
        cTheme.addView(themeHint);
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        segLp.topMargin = dp(10);
        seg.setLayoutParams(segLp);
        int curTheme = getSharedPreferences("loop", MODE_PRIVATE).getInt("theme", 0);
        String[] tnames = {"System", "Dark", "Light"};
        for (int i = 0; i < 3; i++) {
            final int mode = i;
            Button tb = pill(tnames[i]);
            if (curTheme == i) {
                tb.setTextColor(ACCENT);
            }
            tb.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    getSharedPreferences("loop", MODE_PRIVATE).edit().putInt("theme", mode).apply();
                    recreate();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.rightMargin = dp(6);
            seg.addView(tb, lp);
        }
        cTheme.addView(seg);
        root.addView(cTheme);

        refreshStart();
        refreshMode();
        refreshRole();
        refreshFeatures();
        refreshTimerMode();
        refreshCmdBox();
    }

    private void toggleRow(LinearLayout parent, int which, String label, String hint) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(10), 0, dp(10));
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextColor(TEXT);
        t.setTextSize(14f);
        top.addView(t, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button b = pill("OFF");
        toggles[which] = b;
        top.addView(b, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));
        box.addView(top);
        TextView h = new TextView(this);
        h.setText(hint);
        h.setTextColor(MUTED);
        h.setTextSize(11f);
        h.setPadding(0, dp(6), 0, 0);
        box.addView(h);
        final int w = which;
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                flags[w] = !flags[w];
                refreshFeatures();
                onToggle(w);
                savePrefs();
            }
        });
        parent.addView(box);
    }

    private void refreshFeatures() {
        for (int i = 0; i < 15; i++) {
            Button b = toggles[i];
            if (b == null) {
                continue;
            }
            styleMode(b, flags[i]);
            b.setText(flags[i] ? "ON" : "OFF");
        }
    }

    private void refreshCmdBox() {
        if (cmdArea == null) {
            return;
        }
        cmdArea.setVisibility(flags[T_CMD] ? View.VISIBLE : View.GONE);
    }

    private void applyCommand(CommandParser.Result r) {
        if (r.phone != null) {
            numIn.setText(r.phone);
        }
        if (r.gapValue != null) {
            double g = r.gapValue.doubleValue();
            gapIn.setText(g == Math.rint(g) ? String.valueOf((long) g) : String.valueOf(g));
            if (r.gapIsMinutes != null) {
                unitMinutes = r.gapIsMinutes.booleanValue();
                unitBtn.setText(unitMinutes ? "minute" : "second");
            }
        }
        if (r.maxCalls != null) {
            maxIn.setText(String.valueOf(r.maxCalls.intValue()));
        }
        if (r.timerMode != null) {
            timerMode = r.timerMode.intValue();
            refreshTimerMode();
        }
        for (Map.Entry<String, Boolean> e : r.switches.entrySet()) {
            String key = e.getKey();
            int which = -1;
            if ("dataCheck".equals(key)) {
                which = T_DATA;
            } else if ("autoCut".equals(key)) {
                which = T_CUT;
            } else if ("mute".equals(key)) {
                which = T_MUTE;
            } else if ("boot".equals(key)) {
                which = T_BOOT;
            } else if ("speaker".equals(key)) {
                which = T_SPK;
            } else if ("hold".equals(key)) {
                which = T_HOLD;
            } else if ("vibrate".equals(key)) {
                which = T_VIBE;
            } else if ("summary".equals(key)) {
                which = T_SUM;
            }
            if (which >= 0) {
                flags[which] = e.getValue().booleanValue();
            }
        }
        refreshFeatures();
    }

    private void onToggle(int which) {
        if (which == T_CMD) {
            refreshCmdBox();
        }
        if (which == T_CUT && flags[T_CUT] && !canHangUp()) {
            toast("Auto-cut ke liye call cut permission do, ya default dialer banao");
            if (Build.VERSION.SDK_INT >= 28) {
                requestPermissions(new String[]{Manifest.permission.ANSWER_PHONE_CALLS}, REQ_CALL);
            }
        }
        if (which == T_DATA && flags[T_DATA]) {
            toast("Data chal raha ho to call nahi jayegi");
        }
        if (which == T_HOLD && flags[T_HOLD] && !roleHeld()) {
            toast("Hold ke liye default dialer banana padega - abhi sirf speaker lagega");
        }
    }

    private boolean canHangUp() {
        if (roleHeld()) {
            return true;
        }
        if (Build.VERSION.SDK_INT >= 28) {
            return checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS)
                    == PackageManager.PERMISSION_GRANTED;
        }
        return false;
    }

    private void addTile() {
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                StatusBarManager sbm = (StatusBarManager) getSystemService(STATUS_BAR_SERVICE);
                if (sbm != null) {
                    sbm.requestAddTileService(new ComponentName(this, LoopTileService.class),
                            "Call Loop", Icon.createWithResource(this, R.drawable.ic_fg),
                            getMainExecutor(), new java.util.function.Consumer<Integer>() {
                                @Override
                                public void accept(Integer result) {
                                    toast(result != null && result == 0
                                            ? "Tile add ho gaya"
                                            : "Tile add nahi hua - shade ke edit se add karo");
                                }
                            });
                    return;
                }
            }
            toast("Shade kholo, edit (pencil) dabao, Call Loop tile add karo");
        } catch (Throwable t) {
            toast("Shade ke edit se 'Call Loop' tile add karo");
        }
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
                    Manifest.permission.ANSWER_PHONE_CALLS,
                    Manifest.permission.POST_NOTIFICATIONS}, REQ_CALL);
        } else if (Build.VERSION.SDK_INT >= 28) {
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE,
                    Manifest.permission.READ_PHONE_STATE,
                    Manifest.permission.ANSWER_PHONE_CALLS}, REQ_CALL);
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
        i.putExtra("mode", notifOnly ? 1 : 0);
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

    private boolean roleHeld() {
        try {
            if (Build.VERSION.SDK_INT < 29) {
                return false;
            }
            RoleManager rm = (RoleManager) getSystemService(ROLE_SERVICE);
            return rm != null && rm.isRoleHeld(RoleManager.ROLE_DIALER);
        } catch (Throwable t) {
            return false;
        }
    }

    private void refreshRole() {
        if (roleTxt == null || roleBtn == null) {
            return;
        }
        boolean held = roleHeld();
        roleTxt.setText(held ? "Default dialer: ON" : "Default dialer: OFF");
        roleTxt.setTextColor(held ? ACCENT : MUTED);
        roleBtn.setText(held ? "Dialer role hatao" : "Default dialer banao");
    }

    private void askDialerRole() {
        try {
            if (Build.VERSION.SDK_INT < 29) {
                toast("Android 10 ya usse naya chahiye");
                return;
            }
            RoleManager rm = (RoleManager) getSystemService(ROLE_SERVICE);
            if (rm == null || !rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                toast("Is phone pe dialer role available nahi hai");
                return;
            }
            if (rm.isRoleHeld(RoleManager.ROLE_DIALER)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
                return;
            }
            startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER), REQ_ROLE);
        } catch (Throwable t) {
            toast("Role request nahi khula");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        refreshRole();
    }

    private void refreshTimerMode() {
        if (mode1Btn == null || mode2Btn == null) {
            return;
        }
        styleMode(mode1Btn, timerMode == 1);
        styleMode(mode2Btn, timerMode == 2);
    }

    private void refreshMode() {
        styleMode(cardModeBtn, !notifOnly);
        styleMode(notifModeBtn, notifOnly);
    }

    private void styleMode(Button b, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(on ? ACCENT : PILL);
        g.setCornerRadius(dp(16));
        b.setBackground(g);
        b.setTextColor(on ? DARK : TEXT);
    }

    private void refreshStart() {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setCornerRadius(dp(76));
        if (running) {
            g.setColor(RED);
            g.setStroke(dp(4), 0x55FFFFFF);
            startBtn.setText("STOP");
            startBtn.setTextColor(0xFFFFFFFF);
        } else {
            g.setColor(ACCENT);
            g.setStroke(dp(4), 0x55FFFFFF);
            startBtn.setText("START");
            startBtn.setTextColor(DARK);
        }
        startBtn.setBackground(g);
    }

    private void refreshPerms() {
        boolean c = hasCall();
        boolean o = hasOverlay();
        boolean b = batteryFree();
        permCall.setText(c ? "Call permission  -  ON" : "Call permission  -  OFF");
        permOverlay.setText(o ? "Display over other apps  -  ON" : "Display over other apps  -  OFF");
        permBattery.setText(b ? "Battery no restriction  -  ON" : "Battery no restriction  -  OFF");
        tint(dotCall, c);
        tint(dotOverlay, o);
        tint(dotBattery, b);
    }

    private void tint(View dot, boolean on) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(on ? ACCENT : RED);
        dot.setBackground(d);
    }

    @Override
    public void onLoopUpdate(final String status, final String line) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                statusTxt.setText(status);
                if (running) {
                    statusTxt.setTextColor(ACCENT);
                }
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
                statusTxt.setTextColor(MUTED);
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
                .putBoolean("notifOnly", notifOnly)
                .putBoolean("dataCheck", flags[T_DATA])
                .putBoolean("autoCutOn", flags[T_CUT])
                .putBoolean("muteCall", flags[T_MUTE])
                .putBoolean("bootRestart", flags[T_BOOT])
                .putBoolean("speakerCall", flags[T_SPK])
                .putBoolean("holdCall", flags[T_HOLD])
                .putBoolean("tick1s", flags[T_TICK])
                .putBoolean("cutFromConnect", flags[T_CUTCONN])
                .putBoolean("vibrateConnect", flags[T_VIBE])
                .putBoolean("loopSummary", flags[T_SUM])
                .putBoolean("retryDelay", flags[T_RETRY])
                .putBoolean("settleDelay", flags[T_SETTLE])
                .putBoolean("failStop", flags[T_FAILSTOP])
                .putBoolean("crashShare", flags[T_CRASHSHARE])
                .putBoolean("cmdBox", flags[T_CMD])
                .putString("cmdText", cmdIn == null ? "" : cmdIn.getText().toString())
                .putInt("autoCutSec", parseInt(cutSecIn.getText().toString(), 30))
                .putInt("timerMode", timerMode)
                .apply();
    }

    private void loadPrefs() {
        SharedPreferences p = getSharedPreferences("loop", MODE_PRIVATE);
        numIn.setText(p.getString("number", ""));
        gapIn.setText(p.getString("gap", "1"));
        maxIn.setText(p.getString("max", "0"));
        unitMinutes = p.getBoolean("unitMin", true);
        notifOnly = p.getBoolean("notifOnly", false);
        flags[T_DATA] = p.getBoolean("dataCheck", false);
        flags[T_CUT] = p.getBoolean("autoCutOn", false);
        flags[T_MUTE] = p.getBoolean("muteCall", false);
        flags[T_BOOT] = p.getBoolean("bootRestart", true);
        flags[T_SPK] = p.getBoolean("speakerCall", false);
        flags[T_HOLD] = p.getBoolean("holdCall", false);
        flags[T_TICK] = p.getBoolean("tick1s", true);
        flags[T_CUTCONN] = p.getBoolean("cutFromConnect", true);
        flags[T_VIBE] = p.getBoolean("vibrateConnect", true);
        flags[T_SUM] = p.getBoolean("loopSummary", true);
        flags[T_RETRY] = p.getBoolean("retryDelay", true);
        flags[T_SETTLE] = p.getBoolean("settleDelay", true);
        flags[T_FAILSTOP] = p.getBoolean("failStop", true);
        flags[T_CRASHSHARE] = p.getBoolean("crashShare", true);
        flags[T_CMD] = p.getBoolean("cmdBox", false);
        if (cmdIn != null) {
            cmdIn.setText(p.getString("cmdText", ""));
        }
        cutSecIn.setText(String.valueOf(p.getInt("autoCutSec", 30)));
        timerMode = p.getInt("timerMode", 2);
        unitBtn.setText(unitMinutes ? "minute" : "second");
        refreshFeatures();
        refreshTimerMode();
        refreshMode();
        refreshCmdBox();
    }
}
