package com.mandu.callloop;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.telecom.Call;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** In-call screen: layered background, pulse ring, round icon controls. */
public class InCallActivity extends Activity {

    private static volatile InCallActivity live = null;

    private TextView numTxt;
    private TextView stateTxt;
    private TextView loopTxt;
    private View stateDot;
    private View answerBtn;
    private View declineBtn;
    private View endBtn;
    private View muteBtn;
    private View holdBtn;
    private View keypadBtn;
    private View recBtn;
    private View vidBtn;
    private View addBtn;
    private View moreBtn;
    private LinearLayout gridRow;
    private View spkBtn;
    private View loopBtn;
    private ImageView muteIco;
    private ImageView spkIco;
    private PulseRing ring;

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
        handle(getIntent());
    
        } catch (Throwable t) {
            android.util.Log.e("CallLoop", "incall activity create", t);
        }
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
        } else if ("mute".equals(act)) {
            DialerInCallService.toggleMute();
        } else if ("speaker".equals(act)) {
            DialerInCallService.toggleSpeaker();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        live = this;
        tick.post(beat);
        if (ring != null) {
            ring.start();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        live = null;
        tick.removeCallbacks(beat);
        if (ring != null) {
            ring.stop();
        }
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    // ---------------- background ----------------

    /** Vertical gradient plus a soft radial glow, drawn once and cached by the canvas. */
    private static final class GlowRoot extends FrameLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int w = 0, h = 0;

        GlowRoot(android.content.Context c) {
            super(c);
            setWillNotDraw(false);
        }

        @Override
        protected void onSizeChanged(int nw, int nh, int ow, int oh) {
            super.onSizeChanged(nw, nh, ow, oh);
            w = nw;
            h = nh;
            paint.setShader(new android.graphics.LinearGradient(0, 0, 0, h,
                    0xFF10263A, 0xFF050C14, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(Canvas cv) {
            cv.drawRect(0, 0, w, h, paint);
            Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
            glow.setShader(new RadialGradient(w / 2f, h * 0.32f, Math.max(w, h) * 0.55f,
                    new int[]{0x2A35D6A0, 0x00000000}, null, Shader.TileMode.CLAMP));
            cv.drawCircle(w / 2f, h * 0.32f, Math.max(w, h) * 0.55f, glow);
        }
    }

    /** Slow expanding ring behind the number while a loop is running. */
    private static final class PulseRing extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator anim;
        private float t = 0f;

        PulseRing(android.content.Context c) {
            super(c);
            p.setStyle(Paint.Style.STROKE);
        }

        void start() {
            if (anim != null && anim.isRunning()) {
                return;
            }
            anim = ValueAnimator.ofFloat(0f, 1f);
            anim.setDuration(2400);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override
                public void onAnimationUpdate(ValueAnimator a) {
                    t = (Float) a.getAnimatedValue();
                    invalidate();
                }
            });
            anim.start();
        }

        void stop() {
            if (anim != null) {
                anim.cancel();
                anim = null;
            }
            t = 0f;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight();
            float base = Math.min(w, h) * 0.34f;
            float r = base + t * base * 0.55f;
            p.setStrokeWidth(dp(1.6f));
            p.setColor(0xFF35D6A0);
            p.setAlpha((int) (110 * (1f - t)));
            cv.drawCircle(w / 2f, h / 2f, r, p);
            p.setAlpha((int) (60 * (1f - t)));
            cv.drawCircle(w / 2f, h / 2f, r * 0.86f, p);
        }

        private float dp(float v) {
            return v * getResources().getDisplayMetrics().density;
        }
    }

    // ---------------- ui ----------------

    private void build() {
        GlowRoot root = new GlowRoot(this);
        setContentView(root);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(22), dp(46), dp(22), dp(26));
        root.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView cap = new TextView(this);
        cap.setText("CALL LOOP DIALER");
        cap.setTextColor(0xFF8FA6BE);
        cap.setTextSize(11f);
        cap.setTypeface(Typeface.DEFAULT_BOLD);
        cap.setLetterSpacing(0.22f);
        col.addView(cap);

        if (DialerInCallService.ringingNow() && DialerInCallService.liveCallCount() > 1) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable cbg = new GradientDrawable();
            cbg.setColor(0x1FFFFFFF);
            cbg.setCornerRadius(dp(18));
            cbg.setStroke(dp(1), 0x33FFFFFF);
            card.setBackground(cbg);
            card.setPadding(dp(16), dp(12), dp(16), dp(12));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = dp(12);
            col.addView(card, 1);

            TextView t1 = new TextView(this);
            t1.setText("CALL AA RAHI HAI");
            t1.setTextColor(0xFF8FA6BE);
            t1.setTextSize(10.5f);
            t1.setTypeface(Typeface.DEFAULT_BOLD);
            t1.setLetterSpacing(0.18f);
            card.addView(t1);

            TextView t2 = new TextView(this);
            t2.setText(secondNumber());
            t2.setTextColor(0xFFF2F7FC);
            t2.setTextSize(20f);
            t2.setTypeface(Typeface.DEFAULT_BOLD);
            t2.setPadding(0, dp(4), 0, dp(2));
            card.addView(t2);

            TextView t3 = new TextView(this);
            t3.setText("Answer karne par ye call hold par chali jayegi");
            t3.setTextColor(0xFF8FA6BE);
            t3.setTextSize(12f);
            card.addView(t3);

            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            btns.setPadding(0, dp(10), 0, 0);
            View ans = roundButton(R.drawable.ic_end, 0xFF35D6A0, 0xFFFFFFFF, 56);
            ans.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    DialerInCallService.answerRinging();
                    refresh();
                }
            });
            View dec = roundButton(R.drawable.ic_end, 0xFFFF5C63, 0xFFFFFFFF, 56);
            dec.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    DialerInCallService.rejectRinging();
                    refresh();
                }
            });
            LinearLayout.LayoutParams a1 = new LinearLayout.LayoutParams(dp(56), dp(56));
            a1.rightMargin = dp(12);
            btns.addView(ans, a1);
            btns.addView(dec, new LinearLayout.LayoutParams(dp(56), dp(56)));
            card.addView(btns);
        }

        FrameLayout hero = new FrameLayout(this);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(190));
        hlp.topMargin = dp(10);
        col.addView(hero, hlp);
        ring = new PulseRing(this);
        hero.addView(ring, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        numTxt = new TextView(this);
        numTxt.setTextColor(0xFFF2F7FC);
        numTxt.setTextSize(42f);
        numTxt.setTypeface(Typeface.DEFAULT_BOLD);
        numTxt.setLetterSpacing(0.02f);
        numTxt.setGravity(Gravity.CENTER);
        hero.addView(numTxt, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout stateRow = new LinearLayout(this);
        stateRow.setOrientation(LinearLayout.HORIZONTAL);
        stateRow.setGravity(Gravity.CENTER_VERTICAL);
        stateDot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(0xFF35D6A0);
        stateDot.setBackground(dotBg);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dlp.rightMargin = dp(8);
        stateRow.addView(stateDot, dlp);
        stateTxt = new TextView(this);
        stateTxt.setTextColor(0xFF35D6A0);
        stateTxt.setTextSize(15f);
        stateTxt.setTypeface(Typeface.DEFAULT_BOLD);
        stateRow.addView(stateTxt);
        col.addView(stateRow);

        loopTxt = new TextView(this);
        loopTxt.setTextColor(0xFF8FA6BE);
        loopTxt.setTextSize(13f);
        loopTxt.setGravity(Gravity.CENTER);
        loopTxt.setPadding(0, dp(10), 0, 0);
        col.addView(loopTxt);

        View spacer = new View(this);
        col.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        endBtn = cutButton();
        answerBtn = roundButton(R.drawable.ic_end, 0xFF35D6A0, 0xFFFFFFFF, 78);
        declineBtn = roundButton(R.drawable.ic_end, 0xFFFF5C63, 0xFFFFFFFF, 78);
        LinearLayout ringRow = new LinearLayout(this);
        ringRow.setOrientation(LinearLayout.HORIZONTAL);
        ringRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams r1 = new LinearLayout.LayoutParams(dp(78), dp(78));
        r1.rightMargin = dp(26);
        ringRow.addView(declineBtn, r1);
        LinearLayout.LayoutParams r2 = new LinearLayout.LayoutParams(dp(78), dp(78));
        r2.leftMargin = dp(26);
        ringRow.addView(answerBtn, r2);
        col.addView(ringRow);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(dp(104), dp(104));
        elp.topMargin = dp(6);
        col.addView(endBtn, elp);

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, dp(12), 0, 0);
        gridRow = grid;

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setGravity(Gravity.CENTER);
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER);
        row2.setPadding(0, dp(12), 0, 0);

        muteBtn = roundButton(R.drawable.ic_mic, 0xFF16283C, 0xFFEAF3FB, 60);
        muteIco = (ImageView) ((FrameLayout) muteBtn).getChildAt(0);
        spkBtn = roundButton(R.drawable.ic_spk, 0xFF16283C, 0xFFEAF3FB, 60);
        keypadBtn = roundButton(R.drawable.ic_keypad, 0xFF16283C, 0xFFEAF3FB, 60);
        holdBtn = roundButton(R.drawable.ic_hold, 0xFF16283C, 0xFFEAF3FB, 60);
        recBtn = roundButton(R.drawable.ic_rec, 0xFF16283C, 0xFF5C6B7A, 60);
        vidBtn = roundButton(R.drawable.ic_video, 0xFF16283C, 0xFF5C6B7A, 60);
        addBtn = roundButton(R.drawable.ic_addcall, 0xFF16283C, 0xFFEAF3FB, 60);
        moreBtn = roundButton(R.drawable.ic_more, 0xFF16283C, 0xFFEAF3FB, 60);

        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(dp(60), dp(60));
        c1.leftMargin = dp(6); c1.rightMargin = dp(6);
        row1.addView(muteBtn, c1);
        LinearLayout.LayoutParams c2 = new LinearLayout.LayoutParams(dp(60), dp(60));
        c2.leftMargin = dp(6); c2.rightMargin = dp(6);
        row1.addView(spkBtn, c2);
        LinearLayout.LayoutParams c3 = new LinearLayout.LayoutParams(dp(60), dp(60));
        c3.leftMargin = dp(6); c3.rightMargin = dp(6);
        row1.addView(keypadBtn, c3);
        LinearLayout.LayoutParams c4 = new LinearLayout.LayoutParams(dp(60), dp(60));
        c4.leftMargin = dp(6); c4.rightMargin = dp(6);
        row1.addView(holdBtn, c4);

        LinearLayout.LayoutParams c5 = new LinearLayout.LayoutParams(dp(60), dp(60));
        c5.leftMargin = dp(6); c5.rightMargin = dp(6);
        row2.addView(recBtn, c5);
        LinearLayout.LayoutParams c6 = new LinearLayout.LayoutParams(dp(60), dp(60));
        c6.leftMargin = dp(6); c6.rightMargin = dp(6);
        row2.addView(vidBtn, c6);
        LinearLayout.LayoutParams c7 = new LinearLayout.LayoutParams(dp(60), dp(60));
        c7.leftMargin = dp(6); c7.rightMargin = dp(6);
        row2.addView(addBtn, c7);
        LinearLayout.LayoutParams c8 = new LinearLayout.LayoutParams(dp(60), dp(60));
        c8.leftMargin = dp(6); c8.rightMargin = dp(6);
        row2.addView(moreBtn, c8);

        grid.addView(row1);
        grid.addView(row2);
        col.addView(grid);

        loopBtn = quietButton("Loop band karo");
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        llp.topMargin = dp(22);
        col.addView(loopBtn, llp);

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
        holdBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                DialerInCallService.setHold(!DialerInCallService.isHeld());
                refresh();
            }
        });
        keypadBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openDtmf();
            }
        });
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                systemNote("Add call",
                        "Keypad khulta hai - wahan se doosra number dial karo, pehli call apne aap hold par chali jayegi.");
                try {
                    Intent i = new Intent(InCallActivity.this, DialerActivity.class);
                    i.setAction(Intent.ACTION_DIAL);
                    startActivity(i);
                } catch (Throwable ignored) {
                }
            }
        });
        moreBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                systemNote("Call info",
                        "Sab controls screen par hi hain. Conference me Manage ke liye call par doosri call jodo, phir title par Manage dikhega.");
            }
        });
        recBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                systemNote("Recording",
                        "Android 10 se third-party app call ki awaaz record nahi kar sakti. Ye button system dialer ke paas hota hai, isliye yahan band hai.");
            }
        });
        vidBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                systemNote("Video call",
                        "VoLTE voice call me video add nahi ho sakta - video ke liye alag app chahiye. Ye control system dialer ke paas bhi nahi hota.");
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

    private String secondNumber() {
        try {
            Call c = DialerInCallService.ringingCall();
            if (c != null && c.getDetails().getHandle() != null) {
                String n = c.getDetails().getHandle().getSchemeSpecificPart();
                if (n != null && !n.isEmpty()) {
                    return n;
                }
            }
        } catch (Throwable ignored) {
        }
        return "Unknown";
    }

    private void systemNote(String title, String msg) {
        new android.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("Theek hai", null)
                .show();
    }

    private void openDtmf() {
        final android.app.AlertDialog[] holder = new android.app.AlertDialog[1];
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));
        String[][] keys = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"*", "0", "#"}};
        for (String[] rowKeys : keys) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (final String k : rowKeys) {
                TextView b = new TextView(this);
                b.setText(k);
                b.setTextSize(22f);
                b.setTypeface(Typeface.DEFAULT_BOLD);
                b.setTextColor(0xFFEAF3FB);
                b.setGravity(Gravity.CENTER);
                GradientDrawable g = new GradientDrawable();
                g.setColor(0xFF16283C);
                g.setCornerRadius(dp(14));
                b.setBackground(g);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1f);
                lp.setMargins(dp(4), dp(4), dp(4), dp(4));
                row.addView(b, lp);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        DialerInCallService.playDtmf(k.charAt(0));
                    }
                });
            }
            box.addView(row);
        }
        holder[0] = new android.app.AlertDialog.Builder(this)
                .setTitle("Keypad")
                .setView(box)
                .setNegativeButton("Band karo", null)
                .create();
        holder[0].setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(android.content.DialogInterface d) {
                DialerInCallService.stopDtmf();
            }
        });
        holder[0].show();
    }

    private View cutButton() {
        FrameLayout wrap = new FrameLayout(this);
        View halo = new View(this);
        GradientDrawable hg = new GradientDrawable();
        hg.setShape(GradientDrawable.OVAL);
        hg.setColor(0x33FF5C63);
        halo.setBackground(hg);
        wrap.addView(halo, new FrameLayout.LayoutParams(dp(120), dp(120), Gravity.CENTER));
        final View core = new View(this);
        GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFFFF7A80, 0xFFE03131});
        cg.setShape(GradientDrawable.OVAL);
        cg.setStroke(dp(1), 0x55FFFFFF);
        core.setBackground(cg);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER);
        wrap.addView(core, clp);
        ImageView ico = new ImageView(this);
        ico.setImageResource(R.drawable.ic_end);
        ico.setColorFilter(0xFFFFFFFF);
        wrap.addView(ico, new FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER));
        pressFeedback(core);
        return wrap;
    }

    private View roundButton(int iconRes, int fill, int tint, int size) {
        FrameLayout f = new FrameLayout(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        g.setStroke(dp(1), 0x33FFFFFF);
        f.setBackground(g);
        ImageView ico = new ImageView(this);
        ico.setImageResource(iconRes);
        ico.setColorFilter(tint);
        f.addView(ico, new FrameLayout.LayoutParams(dp(size * 0.42f), dp(size * 0.42f), Gravity.CENTER));
        pressFeedback(f);
        return f;
    }

    private View quietButton(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(0xFFFF8A8A);
        t.setTextSize(13f);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(20), 0, dp(20), 0);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x14FFFFFF);
        g.setCornerRadius(dp(22));
        g.setStroke(dp(1), 0x22FFFFFF);
        t.setBackground(g);
        pressFeedback(t);
        return t;
    }

    private void pressFeedback(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(90).start();
                } else if (e.getAction() == MotionEvent.ACTION_UP
                        || e.getAction() == MotionEvent.ACTION_CANCEL) {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                }
                return false;
            }
        });
    }

    private void styleRound(View v, boolean on) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(on ? 0xFF35D6A0 : 0xFF16283C);
        g.setStroke(dp(1), on ? 0x00000000 : 0x33FFFFFF);
        v.setBackground(g);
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
            stateDot.setVisibility(View.VISIBLE);
        } else if (state == Call.STATE_ACTIVE) {
            stateTxt.setText("Call chalu hai");
            stateDot.setVisibility(View.VISIBLE);
        } else if (state == Call.STATE_DIALING || state == Call.STATE_CONNECTING) {
            stateTxt.setText("Call lag rahi hai");
            stateDot.setVisibility(View.VISIBLE);
        } else {
            stateTxt.setText("Call khatam ho rahi hai");
            stateDot.setVisibility(View.INVISIBLE);
        }

        boolean running = CallLoopService.isRunning();
        String line = CallLoopService.cardStatus();
        if (running) {
            loopTxt.setText(line == null || line.isEmpty() ? "Loop chalu hai" : line);
            ring.start();
        } else {
            loopTxt.setText("Loop band hai");
            ring.stop();
        }

        boolean held = DialerInCallService.isHeld();
        styleRound(holdBtn, held);

        boolean muted = DialerInCallService.isMuted();
        boolean speaker = DialerInCallService.isSpeaker();
        styleRound(muteBtn, muted);
        muteIco.setColorFilter(muted ? 0xFF05202F : 0xFFEAF3FB);
        muteIco.setImageResource(muted ? R.drawable.ic_mic_off : R.drawable.ic_mic);
        styleRound(spkBtn, speaker);
        spkIco.setColorFilter(speaker ? 0xFF05202F : 0xFFEAF3FB);

        boolean showRing = ringing;
        answerBtn.setVisibility(showRing ? View.VISIBLE : View.GONE);
        declineBtn.setVisibility(showRing ? View.VISIBLE : View.GONE);
        endBtn.setVisibility(showRing ? View.GONE : View.VISIBLE);
        if (gridRow != null) {
            gridRow.setVisibility(showRing ? View.GONE : View.VISIBLE);
        }
        loopBtn.setVisibility(running && !showRing ? View.VISIBLE : View.GONE);
    }
}
