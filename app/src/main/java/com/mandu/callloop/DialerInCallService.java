package com.mandu.callloop;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.widget.RemoteViews;
import android.telecom.Call;
import android.telecom.CallAudioState;
import android.telecom.InCallService;

import java.util.ArrayList;
import java.util.List;

public class DialerInCallService extends InCallService {

    public static final String CH_INCALL = "incall";
    public static final int NOTIF_INCALL = 5501;

    private static volatile DialerInCallService instance = null;
    private static final List<Call> calls = new ArrayList<Call>();

    public static DialerInCallService get() {
        return instance;
    }

    public static Call current() {
        synchronized (calls) {
            return calls.isEmpty() ? null : calls.get(0);
        }
    }

    public static Call ringingCall() {
        synchronized (calls) {
            for (Call c : calls) {
                try {
                    if (c.getDetails().getState() == Call.STATE_RINGING) {
                        return c;
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    public static boolean ringingNow() {
        return ringingCall() != null;
    }

    public static int liveCallCount() {
        synchronized (calls) {
            return calls.size();
        }
    }

    public static void answerRinging() {
        try {
            Call c = ringingCall();
            if (c != null) {
                c.answer(0);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void rejectRinging() {
        try {
            Call c = ringingCall();
            if (c != null) {
                c.reject(false, null);
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean hasCall() {
        synchronized (calls) {
            return !calls.isEmpty();
        }
    }

    private final Call.Callback callback = new Call.Callback() {
        @Override
        public void onStateChanged(Call call, int state) {
            try {
                refresh();
            } catch (Throwable ignored) {
            }
        }

        @Override
        public void onDetailsChanged(Call call, Call.Details details) {
            try {
                refresh();
            } catch (Throwable ignored) {
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        makeChannel();
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }

    @Override
    public void onCallAdded(Call call) {
        super.onCallAdded(call);
        try {
            synchronized (calls) {
                if (!calls.contains(call)) {
                    calls.add(call);
                }
            }
            call.registerCallback(callback);
            boolean ringing = call.getDetails().getState() == Call.STATE_RINGING;
            boolean quiet = !ringing && CallLoopService.isRunning() && notifOnly();
            boolean banner = ringing && bannerMode();
            if (!quiet) {
                if (!banner) {
                    openUi(ringing ? "ring" : "show");
                }
            }
            refresh();
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onCallRemoved(Call call) {
        super.onCallRemoved(call);
        try {
            synchronized (calls) {
                calls.remove(call);
            }
            call.unregisterCallback(callback);
            if (!hasCall()) {
                NotificationManager nm =
                        (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (nm != null) {
                    nm.cancel(NOTIF_INCALL);
                }
            }
            refresh();
        } catch (Throwable ignored) {
        }
    }

    /** true when the user asked for a heads-up banner instead of the full-screen call UI. */
    private boolean bannerMode() {
        try {
            if (getSharedPreferences("loop", MODE_PRIVATE).getInt("incomingUi", 0) == 1) {
                return true;
            }
            if (Build.VERSION.SDK_INT >= 34) {
                NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (nm != null && !nm.canUseFullScreenIntent()) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private boolean notifOnly() {
        try {
            return getSharedPreferences("loop", MODE_PRIVATE).getBoolean("notifOnly", false);
        } catch (Throwable t) {
            return false;
        }
    }

    private void openUi(String action) {
        try {
            Intent i = new Intent(this, InCallActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            i.putExtra("act", action);
            startActivity(i);
        } catch (Throwable ignored) {
        }
    }

    private void refresh() {
        try {
            Call c = current();
            if (c == null) {
                NotificationManager nm =
                        (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (nm != null) {
                    nm.cancel(NOTIF_INCALL);
                }
                InCallActivity.poke();
                return;
            }
            int state = c.getDetails().getState();
            boolean ringing = state == Call.STATE_RINGING;
            String who = number(c);

            Intent open = new Intent(this, InCallActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            open.putExtra("act", ringing ? "ring" : "show");
            PendingIntent openPi = PendingIntent.getActivity(this, 10, open, flags());

            Notification.Builder b = new Notification.Builder(this, CH_INCALL);
            b.setSmallIcon(R.drawable.ic_fg)
                    .setContentTitle(ringing ? "Call aa rahi hai" : "Call chalu hai")
                    .setContentText(who)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setContentIntent(openPi)
                    .setCategory(Notification.CATEGORY_CALL)
                    .setPriority(Notification.PRIORITY_HIGH);

            if (ringing) {
                if (!bannerMode()) {
                    b.setFullScreenIntent(openPi, true);
                }
                Intent ans = new Intent(this, InCallActivity.class);
                ans.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                ans.putExtra("act", "answer");
                b.addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_fg), "Answer",
                        PendingIntent.getActivity(this, 11, ans, flags())).build());

                Intent rej = new Intent(this, InCallActivity.class);
                rej.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                rej.putExtra("act", "decline");
                b.addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, R.drawable.ic_fg), "Decline",
                        PendingIntent.getActivity(this, 12, rej, flags())).build());
            } else {
                b.setCustomContentView(liveCard(who))
                        .setCustomBigContentView(liveCard(who))
                        .setStyle(new Notification.DecoratedCustomViewStyle());
            }

            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(NOTIF_INCALL, b.build());
            }
            InCallActivity.poke();
        } catch (Throwable ignored) {
        }
    }

    private RemoteViews liveCard(String who) {
        boolean night = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int ink = night ? 0xFFF2F4F8 : 0xFF1B1B1F;
        int muted = night ? 0xFF9AA3B2 : 0xFF5B6172;
        int pillIdle = night ? R.drawable.pill_dark : R.drawable.pill_light;
        int pillCut = night ? R.drawable.pill_cut_dark : R.drawable.pill_cut_light;
        int cutInk = night ? 0xFFFF8A8A : 0xFFC5221F;
        int onInk = 0xFFFFFFFF;
        boolean m = isMuted();
        boolean spk = isSpeaker();

        RemoteViews rv = new RemoteViews(getPackageName(), R.layout.notif_loop);
        rv.setTextViewText(R.id.nt_title, "Call chalu hai");
        rv.setTextViewText(R.id.nt_sub, who == null ? "" : who);
        rv.setTextColor(R.id.nt_title, ink);
        rv.setTextColor(R.id.nt_sub, muted);

        rv.setInt(R.id.nt_mute, "setBackgroundResource", m ? R.drawable.pill_on : pillIdle);
        rv.setImageViewResource(R.id.nt_mute_ico, m ? R.drawable.ic_mic_off : R.drawable.ic_mic);
        rv.setInt(R.id.nt_mute_ico, "setColorFilter", m ? onInk : ink);
        rv.setTextColor(R.id.nt_mute_tx, m ? onInk : ink);
        rv.setTextViewText(R.id.nt_mute_tx, m ? "Unmute" : "Mute");
        rv.setOnClickPendingIntent(R.id.nt_mute, actionPi(21, "mute"));

        rv.setInt(R.id.nt_spk, "setBackgroundResource", spk ? R.drawable.pill_on : pillIdle);
        rv.setInt(R.id.nt_spk_ico, "setColorFilter", spk ? onInk : ink);
        rv.setTextColor(R.id.nt_spk_tx, spk ? onInk : ink);
        rv.setTextViewText(R.id.nt_spk_tx, "Speaker");
        rv.setOnClickPendingIntent(R.id.nt_spk, actionPi(22, "speaker"));

        rv.setInt(R.id.nt_cut, "setBackgroundResource", pillCut);
        rv.setInt(R.id.nt_cut_ico, "setColorFilter", cutInk);
        rv.setTextColor(R.id.nt_cut_tx, cutInk);
        rv.setTextViewText(R.id.nt_cut_tx, "Cut");
        rv.setOnClickPendingIntent(R.id.nt_cut, actionPi(23, "end"));
        return rv;
    }

    public static void refreshNow() {
        try {
            DialerInCallService s = instance;
            if (s != null) {
                s.refresh();
            }
        } catch (Throwable ignored) {
        }
    }

    private PendingIntent actionPi(int code, String act) {
        Intent i = new Intent(this, CallActionReceiver.class);
        i.setAction("com.mandu.callloop.action." + act);
        return PendingIntent.getBroadcast(this, code, i, flags());
    }

    private PendingIntent inCallPi(int code, String act) {
        Intent i = new Intent(this, InCallActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        i.putExtra("act", act);
        return PendingIntent.getActivity(this, code, i, flags());
    }

    public static void setHold(boolean on) {
        try {
            Call c = current();
            if (c == null) {
                return;
            }
            if (on) {
                c.hold();
            } else {
                c.unhold();
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean isHeld() {
        try {
            Call c = current();
            return c != null && c.getDetails().getState() == Call.STATE_HOLDING;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void playDtmf(char c) {
        try {
            DialerInCallService s = instance;
            if (s != null) {
                java.lang.reflect.Method m = android.telecom.InCallService.class
                        .getMethod("playDtmfTone", char.class);
                m.invoke(s, c);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void stopDtmf() {
        try {
            DialerInCallService s = instance;
            if (s != null) {
                java.lang.reflect.Method m = android.telecom.InCallService.class
                        .getMethod("stopDtmfTone");
                m.invoke(s);
            }
        } catch (Throwable ignored) {
        }
    }

    private static int flags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    }

    private String number(Call c) {
        try {
            android.net.Uri u = c.getDetails().getHandle();
            if (u != null && u.getSchemeSpecificPart() != null) {
                return u.getSchemeSpecificPart();
            }
        } catch (Throwable ignored) {
        }
        return "Unknown";
    }

    private void makeChannel() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CH_INCALL) == null) {
                NotificationChannel ch = new NotificationChannel(
                        CH_INCALL, "Calls", NotificationManager.IMPORTANCE_HIGH);
                ch.setShowBadge(true);
                nm.createNotificationChannel(ch);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void answerCall() {
        try {
            Call c = current();
            if (c != null) {
                c.answer(0);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void declineCall() {
        try {
            Call c = current();
            if (c != null) {
                c.reject(false, null);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void endCall() {
        try {
            Call c = current();
            if (c != null) {
                c.disconnect();
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean isMuted() {
        try {
            DialerInCallService s = instance;
            return s != null && s.getCallAudioState() != null && s.getCallAudioState().isMuted();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isSpeaker() {
        try {
            DialerInCallService s = instance;
            return s != null && s.getCallAudioState() != null
                    && s.getCallAudioState().getRoute() == CallAudioState.ROUTE_SPEAKER;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void speakerNow(boolean on) {
        try {
            DialerInCallService s = instance;
            if (s != null) {
                s.setAudioRoute(on
                        ? CallAudioState.ROUTE_SPEAKER : CallAudioState.ROUTE_EARPIECE);
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean holdNow(boolean on) {
        try {
            Call c = current();
            if (c != null) {
                c.hold();
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static void muteNow(boolean muted) {
        try {
            DialerInCallService s = instance;
            if (s != null) {
                s.setMuted(muted);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void toggleMute() {
        try {
            DialerInCallService s = instance;
            if (s != null) {
                s.setMuted(!isMuted());
            }
        } catch (Throwable ignored) {
        }
    }

    public static void toggleSpeaker() {
        try {
            DialerInCallService s = instance;
            if (s != null) {
                s.setAudioRoute(isSpeaker()
                        ? CallAudioState.ROUTE_EARPIECE : CallAudioState.ROUTE_SPEAKER);
            }
        } catch (Throwable ignored) {
        }
    }
}
