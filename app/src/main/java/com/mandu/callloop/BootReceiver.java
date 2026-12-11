package com.mandu.callloop;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        try {
        try {
            String a = intent == null ? null : intent.getAction();
            if (a == null) {
                return;
            }
            if (!Intent.ACTION_BOOT_COMPLETED.equals(a)
                    && !"android.intent.action.QUICKBOOT_POWERON".equals(a)) {
                return;
            }
            SharedPreferences p = c.getSharedPreferences("loop", Context.MODE_PRIVATE);
            if (!p.getBoolean("bootRestart", true)) {
                return;
            }
            if (!p.getBoolean("s_running", false)) {
                return;
            }
            String num = p.getString("s_number", "");
            if (num.length() < 2) {
                return;
            }
            Intent i = new Intent(c, CallLoopService.class);
            i.setAction(CallLoopService.ACTION_START);
            i.putExtra("number", num);
            i.putExtra("interval", p.getInt("s_interval", 60));
            i.putExtra("max", p.getInt("s_max", 0));
            i.putExtra("mode", p.getBoolean("notifOnly", false) ? 1 : 0);
            if (Build.VERSION.SDK_INT >= 26) {
                c.startForegroundService(i);
            } else {
                c.startService(i);
            }
        } catch (Throwable ignored) {
        }
    
        } catch (Throwable t) {
            android.util.Log.e("CallLoop", "boot", t);
        }
    }
}
