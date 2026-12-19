package app.applock;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Tela de senha que aparece por cima do app bloqueado. */
public class LockActivity extends Activity {
    private String pkg;
    private TextView title;
    private TextView error;
    private EditText pw;
    private Store store;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        store = new Store(this);

        LinearLayout root = Ui.center(this);
        title = Ui.text(this, "", 22, true);
        root.addView(title);

        pw = Ui.password(this, "Senha");
        root.addView(pw, Ui.wrap(this, 24));

        error = Ui.text(this, "", 14, false);
        error.setTextColor(0xFFC62828);
        root.addView(error, Ui.wrap(this, 8));

        Button ok = Ui.button(this, "Desbloquear");
        root.addView(ok, Ui.wrap(this, 8));
        ok.setOnClickListener(v -> tryUnlock());
        pw.setImeOptions(EditorInfo.IME_ACTION_DONE);
        pw.setOnEditorActionListener((v, id, e) -> {
            tryUnlock();
            return true;
        });

        setContentView(root);
        readIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readIntent(intent);
    }

    private void readIntent(Intent i) {
        pkg = i.getStringExtra("pkg");
        String name = pkg;
        try {
            PackageManager pm = getPackageManager();
            name = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (Exception ignore) {
        }
        title.setText(name + " está bloqueado");
        pw.setText("");
        error.setText("");
    }

    private void tryUnlock() {
        if (store.check(pw.getText().toString())) {
            AppLockService.unlocked = pkg;
            finish();
        } else {
            error.setText("Senha errada");
            pw.setText("");
        }
    }

    @Override
    public void onBackPressed() {
        goHome();
    }

    @Override
    protected void onUserLeaveHint() {
        finish();
    }

    private void goHome() {
        Intent h = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(h);
        finish();
    }
}
