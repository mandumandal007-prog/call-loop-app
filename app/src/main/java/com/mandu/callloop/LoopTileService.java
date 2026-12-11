package com.mandu.callloop;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class LoopTileService extends TileService {

    @Override
    public void onStartListening() {
        try {
        super.onStartListening();
        sync();
    
        } catch (Throwable t) {
            android.util.Log.e("CallLoop", "tile listen", t);
        }
    }

    @Override
    public void onTileAdded() {
        super.onTileAdded();
        sync();
    }

    private void sync() {
        try {
            Tile t = getQsTile();
            if (t == null) {
                return;
            }
            boolean on = CallLoopService.isRunning();
            t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            t.setLabel(on ? "Loop ON" : "Call Loop");
            if (Build.VERSION.SDK_INT >= 29) {
                t.setSubtitle(on ? "Chalu hai" : "Band hai");
            }
            t.updateTile();
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onClick() {
        super.onClick();
        try {
            Intent i = new Intent(this, CallLoopService.class);
            if (CallLoopService.isRunning()) {
                i.setAction(CallLoopService.ACTION_STOP);
            } else {
                SharedPreferences p = getSharedPreferences("loop", MODE_PRIVATE);
                String num = p.getString("s_number", "");
                if (num.length() < 2) {
                    Intent open = new Intent(this, MainActivity.class);
                    open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivityAndCollapse(open);
                    return;
                }
                i.setAction(CallLoopService.ACTION_START);
                i.putExtra("number", num);
                i.putExtra("interval", p.getInt("s_interval", 60));
                i.putExtra("max", p.getInt("s_max", 0));
                i.putExtra("mode", p.getBoolean("notifOnly", false) ? 1 : 0);
            }
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(i);
            } else {
                startService(i);
            }
        } catch (Throwable ignored) {
        }
        sync();
    }
}
