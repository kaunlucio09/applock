package app.applock;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;

/** Detecta qual app abriu e mostra a tela de senha se ele estiver bloqueado. */
public class AppLockService extends AccessibilityService {

    /** App liberado no momento (até você sair dele ou apagar a tela). */
    static volatile String unlocked;

    private Store store;
    private long lastShown;

    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            unlocked = null;
        }
    };

    @Override
    protected void onServiceConnected() {
        store = new Store(this);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screenOff, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(screenOff, f);
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e == null || store == null) return;
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence cs = e.getPackageName();
        if (cs == null) return;
        String pkg = cs.toString();
        if (ignored(pkg)) return;

        if (store.locked().contains(pkg)) {
            if (!pkg.equals(unlocked)) show(pkg);
        } else {
            unlocked = null; // saiu do app liberado
        }
    }

    private boolean ignored(String pkg) {
        if (pkg.equals(getPackageName()) || pkg.equals("com.android.systemui") || pkg.equals("android")) {
            return true;
        }
        InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) {
            for (InputMethodInfo m : im.getEnabledInputMethodList()) {
                if (pkg.equals(m.getPackageName())) return true; // teclado
            }
        }
        return false;
    }

    private void show(String pkg) {
        long now = SystemClock.uptimeMillis();
        if (now - lastShown < 600) return;
        lastShown = now;
        Intent i = new Intent(this, LockActivity.class)
                .putExtra("pkg", pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_NO_ANIMATION
                        | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        startActivity(i);
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onDestroy() {
        try {
            unregisterReceiver(screenOff);
        } catch (Exception ignore) {
        }
        super.onDestroy();
    }
}
