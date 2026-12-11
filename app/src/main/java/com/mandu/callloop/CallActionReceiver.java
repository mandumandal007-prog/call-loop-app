package com.mandu.callloop;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Notification buttons land here so they toggle the call instead of opening a screen. */
public class CallActionReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        try {
            String a = intent == null ? null : intent.getAction();
            if (a == null) {
                return;
            }
            if (a.endsWith(".mute")) {
                DialerInCallService.toggleMute();
            } else if (a.endsWith(".speaker")) {
                DialerInCallService.toggleSpeaker();
            } else if (a.endsWith(".end")) {
                DialerInCallService.endCall();
            }
            DialerInCallService.refreshNow();
        } catch (Throwable ignored) {
        }
    }
}
