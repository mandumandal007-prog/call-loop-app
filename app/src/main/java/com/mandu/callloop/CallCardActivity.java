package com.mandu.callloop;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class CallCardActivity extends Activity {

    private TextView numTxt;
    private TextView countTxt;
    private TextView statusTxt;
    private final Handler tick = new Handler(Looper.getMainLooper());
    private final Runnable beat = new Runnable() {
        @Override
        public void run() {
            refresh();
            tick.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        try {
        super.onCreate(saved);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        build();
    
        } catch (Throwable t) {
            android.util.Log.e("CallLoop", "call card create", t);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        tick.post(beat);
    }

    @Override
    protected void onPause() {
        super.onPause();
        tick.removeCallbacks(beat);
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B1622);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(24), dp(64), dp(24), dp(32));
        setContentView(root);

        TextView cap = new TextView(this);
        cap.setText("CALL LOOP");
        cap.setTextColor(0xFF93A9BF);
        cap.setTextSize(11f);
        cap.setTypeface(Typeface.DEFAULT_BOLD);
        cap.setLetterSpacing(0.22f);
        root.addView(cap);

        numTxt = new TextView(this);
        numTxt.setTextColor(0xFFEAF3FB);
        numTxt.setTextSize(40f);
        numTxt.setTypeface(Typeface.DEFAULT_BOLD);
        numTxt.setGravity(Gravity.CENTER);
        numTxt.setPadding(0, dp(20), 0, dp(8));
        root.addView(numTxt);

        countTxt = new TextView(this);
        countTxt.setTextColor(0xFF35D6A0);
        countTxt.setTextSize(14f);
        countTxt.setTypeface(Typeface.DEFAULT_BOLD);
        countTxt.setLetterSpacing(0.08f);
        root.addView(countTxt);

        statusTxt = new TextView(this);
        statusTxt.setTextColor(0xFF93A9BF);
        statusTxt.setTextSize(17f);
        statusTxt.setGravity(Gravity.CENTER);
        statusTxt.setPadding(0, dp(16), 0, 0);
        root.addView(statusTxt);

        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button stop = new Button(this);
        stop.setText("STOP");
        stop.setTextSize(18f);
        stop.setTypeface(Typeface.DEFAULT_BOLD);
        stop.setAllCaps(false);
        stop.setLetterSpacing(0.08f);
        stop.setTextColor(0xFFFFFFFF);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xFFFF5C63);
        g.setStroke(dp(4), 0x55FFFFFF);
        stop.setBackground(g);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(150), dp(150));
        slp.gravity = Gravity.CENTER_HORIZONTAL;
        stop.setLayoutParams(slp);
        stop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent i = new Intent(CallCardActivity.this, CallLoopService.class);
                i.setAction(CallLoopService.ACTION_STOP);
                startService(i);
                finish();
            }
        });
        root.addView(stop);

        TextView hide = new TextView(this);
        hide.setText("Chhupao (call chalti rahegi)");
        hide.setTextColor(0xFF93A9BF);
        hide.setTextSize(13f);
        hide.setGravity(Gravity.CENTER);
        hide.setPadding(0, dp(20), 0, 0);
        hide.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        root.addView(hide);
    }

    private void refresh() {
        numTxt.setText(CallLoopService.cardNumber());
        countTxt.setText("CALL #" + CallLoopService.cardAttempt());
        statusTxt.setText(CallLoopService.cardStatus());
        if (!CallLoopService.isRunning()) {
            finish();
        }
    }
}
