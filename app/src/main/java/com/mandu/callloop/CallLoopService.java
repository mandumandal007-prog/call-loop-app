package com.mandu.callloop;

import android.Manifest;
import android.app.Notification;
import android.app.role.RoleManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.drawable.Icon;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;
import android.telecom.TelecomManager;
import android.telephony.TelephonyManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class CallLoopService extends Service {

    public static final String ACTION_START = "com.mandu.callloop.START";
    public static final String ACTION_STOP = "com.mandu.callloop.STOP";
    public static final String ACTION_MUTE = "com.mandu.callloop.MUTE";
    public static final String ACTION_SPEAKER = "com.mandu.callloop.SPEAKER";

    public static volatile boolean liveMute = false;
    public static volatile boolean liveSpeaker = false;

    private String lastTitle = "Call Loop";
    private String lastText = "Taiyaar hai";

    private static final String CHANNEL = "call_loop";
    private static final int NOTIF_ID = 4711;
    private static final int PENDING_FLAGS =
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    public interface Listener {
        void onLoopUpdate(String status, String line);

        void onLoopFinished();
    }

    private static volatile boolean runningFlag = false;
    private static volatile Listener listener = null;
    private static volatile String cardStatus = "";
    private static volatile String cardNumber = "";
    private static volatile int cardAttempt = 0;

    public static String cardStatus() {
        return cardStatus;
    }

    public static String cardNumber() {
        return cardNumber;
    }

    public static int cardAttempt() {
        return cardAttempt;
    }

    public static boolean isRunning() {
        return runningFlag;
    }

    public static void setListener(Listener l) {
        listener = l;
    }

    private volatile boolean stopFlag = false;
    private volatile boolean incomingRinging = false;
    private volatile long busySince = 0L;
    private volatile long busyTotal = 0L;
    private PhoneStateListener phoneWatch = null;
    private Thread worker = null;
    private String number = "";
    private int intervalSec = 60;
    private int maxCalls = 0;
    private int screenMode = 0;
    private int attempt = 0;
    private PowerManager.WakeLock wake = null;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        makeChannel();
        loadPrefs();
        watchPhoneState();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            startForeground(NOTIF_ID, buildNotification("Call Loop", "Taiyaar hai"));
        } catch (Throwable ignored) {
        }
        String action = intent == null ? null : intent.getAction();

        if (ACTION_STOP.equals(action)) {
            stopFlag = true;
            runningFlag = false;
            saveRunning(false);
            finishUi();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_MUTE.equals(action)) {
            liveMute = !liveMute;
            muteOn(liveMute);
            push(lastTitle, lastText);
            return START_STICKY;
        }

        if (ACTION_SPEAKER.equals(action)) {
            liveSpeaker = !liveSpeaker;
            speakerOn(liveSpeaker);
            push(lastTitle, lastText);
            return START_STICKY;
        }

        if (ACTION_START.equals(action)) {
            String n = intent.getStringExtra("number");
            if (n != null && n.length() > 0) {
                number = n;
            }
            int iv = intent.getIntExtra("interval", intervalSec);
            intervalSec = iv < 5 ? 5 : iv;
            maxCalls = intent.getIntExtra("max", 0);
            screenMode = intent.getIntExtra("mode", 0);
            savePrefs();
            saveRunning(true);
            liveMute = false;
            liveSpeaker = false;
            startLoop();
            return START_STICKY;
        }

        if (loadRunning() && number.length() > 0) {
            startLoop();
            return START_STICKY;
        }

        stopForeground(true);
        stopSelf();
        return START_NOT_STICKY;
    }

    private void startLoop() {
        stopFlag = false;
        runningFlag = true;
        if (worker != null && worker.isAlive()) {
            return;
        }
        attempt = 0;
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "callloop:loop");
                wake.acquire(6L * 60L * 60L * 1000L);
            }
        } catch (Throwable ignored) {
        }
        worker = new Thread(new Runnable() {
            @Override
            public void run() {
                loop();
            }
        });
        worker.start();
    }

    private void loop() {
        while (!stopFlag) {
            if (maxCalls > 0 && attempt >= maxCalls) {
                say("Ho gaya: " + attempt + " call", "Max " + maxCalls + " call poore");
                break;
            }
            while (!stopFlag && prefBool("dataCheck", false) && dataWorking()) {
                say("Data chal raha hai - call nahi laga rahe", null);
                push("Call Loop chalu", "Data chal raha hai, call nahi laga rahe");
                for (int s = 0; s < 12 && !stopFlag; s++) {
                    sleep(1000);
                }
            }
            if (stopFlag) {
                break;
            }
            boolean told = false;
            while (!stopFlag && userBusy()) {
                if (!told) {
                    say("Call par ho - loop rukka hai", null);
                    push("Loop paused", "Aap call par ho - agli call nahi laga rahe");
                    told = true;
                }
                sleep(1000);
            }
            if (stopFlag) {
                break;
            }
            if (told) {
                push("Call Loop chalu", "Loop wapas chalu");
            }
            busyTotal = 0L;
            busySince = 0L;
            attempt++;
            int n = attempt;
            say("Call #" + n + " lag raha hai", "Call #" + n + " placed  " + now());
            push("Call #" + n + " ja rahi hai", "Call lag raha hai...");

            if (screenMode == 0 && !holdsDialerRole() && !Settings.canDrawOverlays(this)) {
                say("Overlay permission OFF hai", "Call #" + n + " ruka: overlay OFF");
                break;
            }

            if (!placeCall()) {
                say("Call nahi laga", "Call #" + n + " fail hua");
            } else if (holdsDialerRole()) {
                sleep(500);
            } else if (screenMode == 1) {
                sleep(600);
                goHome();
                sleep(1600);
                goHome();
            } else {
                sleep(700);
                showCard();
                sleep(1500);
                showCard();
            }

            long placedAt = SystemClock.elapsedRealtime();
            int mode = prefInt("timerMode", 2);
            boolean cutByApp = false;

            if (mode == 1) {
                boolean connected = false;
                while (!stopFlag && SystemClock.elapsedRealtime() - placedAt < 25000L) {
                    if (inCall()) {
                        connected = true;
                        break;
                    }
                    sleep(400);
                }
                if (connected) {
                    onConnected(n);
                    long t1 = SystemClock.elapsedRealtime();
                    boolean cutDone = false;
                    while (!stopFlag && SystemClock.elapsedRealtime() - t1 < 1800000L) {
                        trackBusy();
                        if (!inCall()) {
                            break;
                        }
                        if (autoCutDue(cutDone, t1)) {
                            cutDone = true;
                            doAutoCut(n);
                        }
                        sleep(600);
                    }
                    afterCall(n);
                } else {
                    say("Call #" + n + " connect nahi hua",
                            "Call #" + n + " connect nahi hua  " + now());
                }
                if (stopFlag) {
                    break;
                }
                countdown(intervalSec, n);
            } else {
                long cycleMs = intervalSec * 1000L;
                boolean connected = false;
                boolean cutDone = false;
                while (!stopFlag) {
                    trackBusy();
                    long el = activeSince(placedAt);
                    if (el >= cycleMs) {
                        break;
                    }
                    boolean up = inCall();
                    if (up && !connected) {
                        connected = true;
                        onConnected(n);
                    }
                    if (!up && !cutByApp) {
                        if (connected || el > 15000L) {
                            break;
                        }
                    }
                    if (up && autoCutDue(cutDone, placedAt)) {
                        cutDone = true;
                        if (doAutoCut(n)) {
                            cutByApp = true;
                        }
                    }
                    long remain = (cycleMs - el + 999L) / 1000L;
                    say("Agli call " + fmt(remain) + " me (#" + (n + 1) + ")", null);
                    if (remain % 5 == 0) {
                        push("Call Loop chalu", "Agli call " + fmt(remain) + " me");
                    }
                    sleep(500);
                }
                if (stopFlag) {
                    break;
                }
                endLiveCall();
                afterCall(n);
            }
        }
        runningFlag = false;
        saveRunning(false);
        releaseWake();
        finishUi();
        main.post(new Runnable() {
            @Override
            public void run() {
                stopForeground(true);
                stopSelf();
            }
        });
    }

    private void onConnected(int n) {
        say("Call #" + n + " connect hui", "Call #" + n + " connect  " + now());
        if (prefBool("muteCall", false)) {
            muteOn(true);
        }
        if (prefBool("speakerCall", false)) {
            speakerOn(true);
        }
        if (prefBool("holdCall", false)) {
            if (!holdsDialerRole()) {
                say("Hold nahi laga - default dialer chahiye",
                        "Call #" + n + ": hold ke liye default dialer chahiye");
            } else if (!DialerInCallService.holdNow(true)) {
                say("Hold nahi laga", "Call #" + n + ": hold fail hua");
            }
        }
    }

    private boolean autoCutDue(boolean cutDone, long sinceMs) {
        if (cutDone || !prefBool("autoCutOn", false)) {
            return false;
        }
        if (userBusy()) {
            return false;
        }
        int cut = prefInt("autoCutSec", 30);
        return cut >= 5 && activeSince(sinceMs) >= cut * 1000L;
    }

    private long activeSince(long base) {
        long now = SystemClock.elapsedRealtime();
        long busyNow = busySince > 0 ? now - busySince : 0L;
        return now - base - busyTotal - busyNow;
    }

    private void trackBusy() {
        boolean busy = userBusy();
        long now = SystemClock.elapsedRealtime();
        if (busy && busySince == 0L) {
            busySince = now;
        } else if (!busy && busySince > 0L) {
            busyTotal += now - busySince;
            busySince = 0L;
        }
    }

    private boolean doAutoCut(int n) {
        if (hangUp()) {
            say("Auto-cut: call kaat di", "Call #" + n + " auto-cut ho gayi");
            return true;
        }
        say("Auto-cut nahi ho paya",
                "Auto-cut ke liye call cut permission ya dialer role chahiye");
        return false;
    }

    private void afterCall(int n) {
        muteOn(false);
        speakerOn(false);
        say("Call #" + n + " khatam", "Call #" + n + " khatam  " + now());
    }

    private void endLiveCall() {
        if (!inCall()) {
            return;
        }
        hangUp();
        long t = SystemClock.elapsedRealtime();
        while (!stopFlag && SystemClock.elapsedRealtime() - t < 6000L) {
            if (!inCall()) {
                return;
            }
            sleep(400);
        }
    }

    private void countdown(int secs, int n) {
        for (int s = secs; s > 0 && !stopFlag; s--) {
            say("Agli call " + fmt(s) + " me (#" + (n + 1) + ")", null);
            if (s % 5 == 0) {
                push("Call Loop chalu", "Agli call " + fmt(s) + " me");
            }
            sleep(1000);
        }
    }

    private String fmt(long sec) {
        long v = sec < 0 ? 0 : sec;
        long m = v / 60;
        long s = v % 60;
        return (m < 10 ? "0" : "") + m + ":" + (s < 10 ? "0" : "") + s;
    }

    private boolean prefBool(String k, boolean d) {
        return prefs().getBoolean(k, d);
    }

    private int prefInt(String k, int d) {
        return prefs().getInt(k, d);
    }

    private boolean dataWorking() {
        try {
            ConnectivityManager cm =
                    (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) {
                return false;
            }
            Network n = cm.getActiveNetwork();
            if (n == null) {
                return false;
            }
            NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            return nc != null
                    && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean userBusy() {
        try {
            if (holdsDialerRole()) {
                if (DialerInCallService.ringingNow()) {
                    return true;
                }
                if (DialerInCallService.liveCallCount() > 1) {
                    return true;
                }
            }
            return incomingRinging;
        } catch (Throwable t) {
            return false;
        }
    }

    private void watchPhoneState() {
        try {
            if (phoneWatch != null) {
                return;
            }
            TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
            if (tm == null) {
                return;
            }
            phoneWatch = new PhoneStateListener() {
                @Override
                public void onCallStateChanged(int state, String number) {
                    incomingRinging = state == TelephonyManager.CALL_STATE_RINGING;
                }
            };
            tm.listen(phoneWatch, PhoneStateListener.LISTEN_CALL_STATE);
        } catch (Throwable ignored) {
        }
    }

    private void muteOn(boolean on) {
        try {
            if (holdsDialerRole()) {
                DialerInCallService.muteNow(on);
                return;
            }
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.setMicrophoneMute(on);
            }
        } catch (Throwable ignored) {
        }
    }

    private void speakerOn(boolean on) {
        try {
            if (holdsDialerRole()) {
                DialerInCallService.speakerNow(on);
                return;
            }
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                am.setSpeakerphoneOn(on);
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean hangUp() {
        try {
            if (holdsDialerRole()) {
                DialerInCallService.endCall();
                return true;
            }
            if (Build.VERSION.SDK_INT >= 28
                    && checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS)
                    == PackageManager.PERMISSION_GRANTED) {
                TelecomManager tm = (TelecomManager) getSystemService(Context.TELECOM_SERVICE);
                if (tm != null) {
                    tm.endCall();
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private boolean holdsDialerRole() {
        try {
            if (Build.VERSION.SDK_INT < 29) {
                return false;
            }
            RoleManager rm = (RoleManager) getSystemService(Context.ROLE_SERVICE);
            return rm != null && rm.isRoleHeld(RoleManager.ROLE_DIALER);
        } catch (Throwable t) {
            return false;
        }
    }

    private void goHome() {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(home);
        } catch (Throwable ignored) {
        }
    }

    private void showCard() {
        try {
            Intent card = new Intent(this, CallCardActivity.class);
            card.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(card);
        } catch (Throwable ignored) {
        }
    }

    private boolean placeCall() {
        try {
            Intent call = new Intent(Intent.ACTION_CALL);
            call.setData(Uri.parse("tel:" + number));
            call.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(call);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean inCall() {
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
            if (tm != null && checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                    == PackageManager.PERMISSION_GRANTED) {
                return tm.getCallState() != TelephonyManager.CALL_STATE_IDLE;
            }
        } catch (Throwable ignored) {
        }
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            return am != null && am.getMode() == AudioManager.MODE_IN_CALL;
        } catch (Throwable t) {
            return false;
        }
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    private String now() {
        return new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
    }

    private void say(final String status, final String line) {
        cardStatus = status;
        cardNumber = number;
        cardAttempt = attempt;
        main.post(new Runnable() {
            @Override
            public void run() {
                Listener l = listener;
                if (l != null) {
                    l.onLoopUpdate(status, line);
                }
            }
        });
    }

    private void finishUi() {
        main.post(new Runnable() {
            @Override
            public void run() {
                Listener l = listener;
                if (l != null) {
                    l.onLoopFinished();
                }
            }
        });
    }

    private void push(String title, String text) {
        lastTitle = title;
        lastText = text;
        try {
            NotificationManager nm =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.notify(NOTIF_ID, buildNotification(title, text));
            }
        } catch (Throwable ignored) {
        }
    }

    private Notification buildNotification(String title, String text) {
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, PENDING_FLAGS);

        Intent stopIntent = new Intent(this, CallLoopService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 1, stopIntent, PENDING_FLAGS);

        Intent muteIntent = new Intent(this, CallLoopService.class);
        muteIntent.setAction(ACTION_MUTE);
        PendingIntent mutePi = PendingIntent.getService(this, 2, muteIntent, PENDING_FLAGS);

        Intent spkIntent = new Intent(this, CallLoopService.class);
        spkIntent.setAction(ACTION_SPEAKER);
        PendingIntent spkPi = PendingIntent.getService(this, 3, spkIntent, PENDING_FLAGS);

        boolean night = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int ink = night ? 0xFFF2F4F8 : 0xFF1B1B1F;
        int muted = night ? 0xFF9AA3B2 : 0xFF5B6172;
        int pillIdle = night ? R.drawable.pill_dark : R.drawable.pill_light;
        int pillCut = night ? R.drawable.pill_cut_dark : R.drawable.pill_cut_light;
        int cutInk = night ? 0xFFFF8A8A : 0xFFC5221F;
        int onInk = 0xFFFFFFFF;

        RemoteViews rv = null;
        try {
            rv = new RemoteViews(getPackageName(), R.layout.notif_loop_wait);
        } catch (Throwable t) {
            rv = null;
        }
        if (rv == null) {
            Notification.Builder plain = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(this, CHANNEL)
                    : new Notification.Builder(this);
            plain.setContentTitle(title == null ? "Call Loop" : title)
                    .setContentText(text == null ? "" : text)
                    .setSmallIcon(R.drawable.ic_fg)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setContentIntent(pi)
                    .addAction(new Notification.Action.Builder(
                            Icon.createWithResource(this, R.drawable.ic_fg), "STOP", stopPi).build());
            return plain.build();
        }
        rv.setTextViewText(R.id.nt_title, title == null ? "Call Loop" : title);
        rv.setTextViewText(R.id.nt_sub, text == null ? "" : text);
        rv.setTextColor(R.id.nt_title, ink);
        rv.setTextColor(R.id.nt_sub, muted);

        rv.setInt(R.id.nt_cut, "setBackgroundResource", pillCut);
        rv.setInt(R.id.nt_cut_ico, "setColorFilter", cutInk);
        rv.setTextColor(R.id.nt_cut_tx, cutInk);
        rv.setTextViewText(R.id.nt_cut_tx, "STOP");
        rv.setOnClickPendingIntent(R.id.nt_cut, stopPi);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            b = new Notification.Builder(this, CHANNEL);
        } else {
            b = new Notification.Builder(this);
        }
        b.setContentTitle(title == null ? "Call Loop" : title)
                .setContentText(text == null ? "" : text)
                .setSmallIcon(R.drawable.ic_fg)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setContentIntent(pi)
                .setCustomContentView(rv)
                .setCustomBigContentView(rv)
                .setStyle(new Notification.DecoratedCustomViewStyle());
        if (Build.VERSION.SDK_INT < 26) {
            b.setPriority(Notification.PRIORITY_LOW);
        }
        return b.build();
    }

    private void makeChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm =
                    (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && nm.getNotificationChannel(CHANNEL) == null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL, "Call Loop", NotificationManager.IMPORTANCE_LOW);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
        }
    }

    private void releaseWake() {
        try {
            if (wake != null && wake.isHeld()) {
                wake.release();
            }
        } catch (Throwable ignored) {
        }
        wake = null;
    }

    @Override
    public void onDestroy() {
        stopFlag = true;
        runningFlag = false;
        muteOn(false);
        releaseWake();
        super.onDestroy();
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("loop", MODE_PRIVATE);
    }

    private void savePrefs() {
        prefs().edit()
                .putString("s_number", number)
                .putInt("s_interval", intervalSec)
                .putInt("s_max", maxCalls)
                .apply();
    }

    private void loadPrefs() {
        SharedPreferences p = prefs();
        number = p.getString("s_number", "");
        intervalSec = p.getInt("s_interval", 60);
        maxCalls = p.getInt("s_max", 0);
    }

    private void saveRunning(boolean v) {
        prefs().edit().putBoolean("s_running", v).apply();
    }

    private boolean loadRunning() {
        return prefs().getBoolean("s_running", false);
    }
}
