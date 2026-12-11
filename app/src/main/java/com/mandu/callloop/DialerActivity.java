package com.mandu.callloop;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class DialerActivity extends Activity {

    private EditText numIn;

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B1622);
        root.setPadding(dp(20), dp(40), dp(20), dp(24));
        setContentView(root);

        TextView cap = new TextView(this);
        cap.setText("DIALER");
        cap.setTextColor(0xFF93A9BF);
        cap.setTextSize(11f);
        cap.setTypeface(Typeface.DEFAULT_BOLD);
        cap.setLetterSpacing(0.2f);
        root.addView(cap);

        numIn = new EditText(this);
        numIn.setTextColor(0xFFEAF3FB);
        numIn.setHintTextColor(0xFF4F6579);
        numIn.setHint("Number daalo");
        numIn.setTextSize(28f);
        numIn.setTypeface(Typeface.DEFAULT_BOLD);
        numIn.setInputType(InputType.TYPE_CLASS_PHONE);
        numIn.setBackground(null);
        numIn.setPadding(0, dp(16), 0, dp(16));
        root.addView(numIn);

        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Button call = new Button(this);
        call.setText("Call karo");
        call.setTextColor(0xFF05202F);
        call.setTextSize(17f);
        call.setTypeface(Typeface.DEFAULT_BOLD);
        call.setAllCaps(false);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xFF35D6A0);
        g.setStroke(dp(4), 0x44FFFFFF);
        call.setBackground(g);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(150), dp(150));
        clp.gravity = Gravity.CENTER_HORIZONTAL;
        call.setLayoutParams(clp);
        call.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                place();
            }
        });
        root.addView(call);

        Button open = new Button(this);
        open.setText("Call Loop kholo");
        open.setTextColor(0xFFEAF3FB);
        open.setTextSize(14f);
        open.setAllCaps(false);
        GradientDrawable og = new GradientDrawable();
        og.setColor(0xFF1B2E45);
        og.setCornerRadius(dp(16));
        og.setStroke(dp(1), 0xFF1E3450);
        open.setBackground(og);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(46));
        olp.gravity = Gravity.CENTER_HORIZONTAL;
        olp.topMargin = dp(20);
        root.addView(open, olp);
        open.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(DialerActivity.this, MainActivity.class));
                finish();
            }
        });

        Intent in = getIntent();
        if (in != null && in.getData() != null) {
            String s = in.getData().getSchemeSpecificPart();
            if (s != null) {
                numIn.setText(s);
            }
        }
    }

    private void place() {
        String num = numIn.getText().toString().trim().replaceAll("[^0-9+]", "");
        if (num.length() < 2) {
            return;
        }
        try {
            Intent call = new Intent(Intent.ACTION_CALL);
            call.setData(Uri.parse("tel:" + num));
            startActivity(call);
            finish();
        } catch (Throwable ignored) {
        }
    }
}
