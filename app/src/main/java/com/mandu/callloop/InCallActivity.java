package com.mandu.callloop;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class InCallActivity extends Activity {

    private static volatile InCallActivity live = null;

    private TextView numTxt;
    private TextView stateTxt;
    private Button answerBtn;
    private Button declineBtn;
    private Button endBtn;
    private Button muteBtn;
    private Button spkBtn;
    private Button loopBtn;
    private final Handler tick = new Handler(Looper.getMainLooper());
    private final Runnable beat = new Runnable() {
        @Override
        public void run() {
            refresh();
            tick.postDelayed(this, 500);
        }
    };

    public static void poke() {
        final InCallActivity a = live;
        if (a != null) {
            a.runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    a.refresh();
                }
            });
        }
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        build();
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handle(intent);
    }

    private void handle(Intent intent) {
        String act = intent == null ? null : intent.getStringExtra("act");
        if ("answer".equals(act)) {
            DialerInCallService.answerCall();
        } else if ("decline".equals(act)) {
            DialerInCallService.declineCall();
            finish();
        } else if ("end".equals(act)) {
            DialerInCallService.endCall();
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        live = this;
        tick.post(beat);
    }

    @Override
    protected void onPause() {
        super.onPause();
        live = null;
        tick.removeCallbacks(beat);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private Button big(String text, int color) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(0xFFFFFFFF);
        b.setTextSize(15f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        g.setStroke(dp(3), 0x44FFFFFF);
        b.setBackground(g);
        return b;
    }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B1622);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(22), dp(56), dp(22), dp(28));
        setContentView(root);

        TextView cap = new TextView(this);
        cap.setText("CALL LOOP DIALER");
        cap.setTextColor(0xFF93A9BF);
        cap.setTextSize(11f);
        cap.setTypeface(Typeface.DEFAULT_BOLD);
        cap.setLetterSpacing(0.22f);
        root.addView(cap);

        numTxt = new TextView(this);
        numTxt.setTextColor(0xFFEAF3FB);
        numTxt.setTextSize(36f);
        numTxt.setTypeface(Typeface.DEFAULT_BOLD);
        numTxt.setGravity(Gravity.CENTER);
        numTxt.setPadding(0, dp(18), 0, dp(8));
        root.addView(numTxt);

        stateTxt = new TextView(this);
        stateTxt.setTextColor(0xFF35D6A0);
        stateTxt.setTextSize(15f);
        stateTxt.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(stateTxt);

        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER);
        answerBtn = big("Answer", 0xFF35D6A0);
        declineBtn = big("Decline", 0xFFFF5C63);
        endBtn = big("Cut", 0xFFFF5C63);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(130), dp(130));
        blp.leftMargin = dp(8);
        blp.rightMargin = dp(8);
        row1.addView(answerBtn, blp);
        row1.addView(declineBtn, new LinearLayout.LayoutParams(dp(130), dp(130)));
        row1.addView(endBtn, new LinearLayout.LayoutParams(dp(130), dp(130)));
        root.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER);
        row2.setPadding(0, dp(18), 0, 0);
        muteBtn = small();
        spkBtn = small();
        row2.addView(muteBtn);
        row2.addView(spkBtn);
        root.addView(row2);

        loopBtn = small();
        loopBtn.setText("Loop band karo");
        loopBtn.setTextColor(0xFFFF5C63);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        llp.topMargin = dp(14);
        llp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(loopBtn, llp);

        answerBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DialerInCallService.answerCall();
                refresh();
            }
        });
        declineBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DialerInCallService.declineCall();
                finish();
            }
        });
        endBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DialerInCallService.endCall();
                finish();
            }
        });
        muteBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DialerInCallService.toggleMute();
                refresh();
            }
        });
        spkBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DialerInCallService.toggleSpeaker();
                refresh();
            }
        });
        loopBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(InCallActivity.this, CallLoopService.class);
                i.setAction(CallLoopService.ACTION_STOP);
                startService(i);
                refresh();
            }
        });
    }

    private Button small() {
        Button b = new Button(this);
        b.setTextSize(13f);
        b.setAllCaps(false);
        b.setTextColor(0xFFEAF3FB);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setPadding(dp(16), 0, dp(16), 0);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF1B2E45);
        g.setCornerRadius(dp(16));
        g.setStroke(dp(1), 0xFF1E3450);
        b.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        lp.leftMargin = dp(6);
        lp.rightMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    private void refresh() {
        Call c = DialerInCallService.current();
        if (c == null) {
            finish();
            return;
        }
        int state = Call.STATE_DISCONNECTED;
        String num = "Unknown";
        try {
            state = c.getDetails().getState();
            if (c.getDetails().getHandle() != null
                    && c.getDetails().getHandle().getSchemeSpecificPart() != null) {
                num = c.getDetails().getHandle().getSchemeSpecificPart();
            }
        } catch (Throwable ignored) {
        }
        numTxt.setText(num);
        boolean ringing = state == Call.STATE_RINGING;
        if (ringing) {
            stateTxt.setText("Call aa rahi hai");
        } else if (state == Call.STATE_ACTIVE) {
            stateTxt.setText("Call chalu hai");
        } else if (state == Call.STATE_DIALING || state == Call.STATE_CONNECTING) {
            stateTxt.setText("Call lag rahi hai");
        } else {
            stateTxt.setText("Call khatam ho rahi hai");
        }
        answerBtn.setVisibility(ringing ? View.VISIBLE : View.GONE);
        declineBtn.setVisibility(ringing ? View.VISIBLE : View.GONE);
        endBtn.setVisibility(ringing ? View.GONE : View.VISIBLE);
        muteBtn.setVisibility(ringing ? View.GONE : View.VISIBLE);
        spkBtn.setVisibility(ringing ? View.GONE : View.VISIBLE);
        muteBtn.setText(DialerInCallService.isMuted() ? "Unmute" : "Mute");
        spkBtn.setText(DialerInCallService.isSpeaker() ? "Earpiece" : "Speaker");
        loopBtn.setVisibility(CallLoopService.isRunning() ? View.VISIBLE : View.GONE);
    }
}
