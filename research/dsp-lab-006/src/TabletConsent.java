// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.lab006;

import android.app.Activity;
import android.app.Application;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;
import android.view.ViewTreeObserver;

/** Trusted private host. Call on the main thread only on an explicit
 * operator action after physical checks. Screen size is not attestation. */
public final class TabletConsent implements Application.ActivityLifecycleCallbacks,
        ViewTreeObserver.OnWindowFocusChangeListener {
    private static TabletConsent current;
    private final Activity host;
    private final ViewTreeObserver observer;
    private long expires;
    private TabletConsent(Activity a) {
        host=a;
        observer=a.getWindow().getDecorView().getViewTreeObserver();
    }
    public static boolean confirm(Activity a, boolean verifiedPhysicalTabletAndAuthorized) {
        if (Looper.myLooper()!=Looper.getMainLooper()) return false;
        synchronized (LabBridge.class) {
            if (current!=null) current.cancel();
            else LabBridge.stop();
            if (!verifiedPhysicalTabletAndAuthorized || a==null || a.isFinishing() ||
                a.isDestroyed() || !a.hasWindowFocus() || Build.VERSION.SDK_INT<24 ||
                !Process.is64Bit() || a.getResources().getConfiguration().smallestScreenWidthDp<600)
                return false;
            TabletConsent c=new TabletConsent(a);
            if (!c.observer.isAlive()) return false;
            c.observer.addOnWindowFocusChangeListener(c);
            a.getApplication().registerActivityLifecycleCallbacks(c);
            current=c;
            c.expires=SystemClock.elapsedRealtime()+30000;
            return true;
        }
    }
    // Called by JNI while LabBridge.class is held.
    private static boolean consume() {
        if (!Thread.holdsLock(LabBridge.class) || current==null) return false;
        long end=current.expires;
        current.expires=0;
        return SystemClock.elapsedRealtime()<end;
    }
    static void invalidate() {
        if (current!=null) current.expires=0;
    }
    private void cancel() {
        synchronized (LabBridge.class) {
            if (current!=this) return;
            LabBridge.stop();
            current=null;
            host.getApplication().unregisterActivityLifecycleCallbacks(this);
            if (observer.isAlive()) observer.removeOnWindowFocusChangeListener(this);
        }
    }
    public void onWindowFocusChanged(boolean focused) { if (!focused) cancel(); }
    public void onActivityPaused(Activity a) { if (host==a) cancel(); }
    public void onActivityStopped(Activity a) { if (host==a) cancel(); }
    public void onActivityDestroyed(Activity a) { if (host==a) cancel(); }
    public void onActivityCreated(Activity a,Bundle b) {}
    public void onActivityStarted(Activity a) {}
    public void onActivityResumed(Activity a) {}
    public void onActivitySaveInstanceState(Activity a,Bundle b) {}
}
