package app.applock;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    private static final class Item {
        String pkg;
        String label;
        Drawable icon;
    }

    private Store store;
    private boolean authed;
    private boolean toSettings;

    private final List<Item> items = new ArrayList<>();
    private final Set<String> selected = new HashSet<>();
    private Adapter adapter;
    private TextView count;
    private Button access;
    private TextView hint;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        store = new Store(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!authed) {
            showAuth();
        } else {
            refreshStatus();
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (toSettings) {
            toSettings = false; // foi ativar a acessibilidade: não pede senha de novo
        } else {
            authed = false;
        }
    }

    // ---------- senha do app ----------

    private void showAuth() {
        final boolean first = !store.hasPassword();
        LinearLayout root = Ui.center(this);
        root.addView(Ui.text(this, first ? "Crie uma senha" : "AppLock", 24, true));

        final EditText p1 = Ui.password(this, "Senha");
        root.addView(p1, Ui.wrap(this, 24));
        final EditText p2 = first ? Ui.password(this, "Repita a senha") : null;
        if (p2 != null) root.addView(p2, Ui.wrap(this, 8));

        Button ok = Ui.button(this, first ? "Criar senha" : "Entrar");
        root.addView(ok, Ui.wrap(this, 16));
        ok.setOnClickListener(v -> {
            String a = p1.getText().toString();
            if (first) {
                if (a.length() < 4) {
                    toast("Mínimo de 4 caracteres");
                } else if (!a.equals(p2.getText().toString())) {
                    toast("As senhas não são iguais");
                } else {
                    store.setPassword(a);
                    authed = true;
                    showList();
                }
            } else if (store.check(a)) {
                authed = true;
                showList();
            } else {
                toast("Senha errada");
                p1.setText("");
            }
        });
        setContentView(root);
    }

    // ---------- lista de apps ----------

    private void showList() {
        selected.clear();
        selected.addAll(store.locked());

        LinearLayout root = Ui.column(this);
        root.addView(Ui.text(this, "AppLock", 24, true));

        count = Ui.text(this, "", 14, false);
        root.addView(count, Ui.wrap(this, 4));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button all = Ui.button(this, "Selecionar tudo");
        Button none = Ui.button(this, "Limpar");
        row.addView(all, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(none, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row, Ui.wrap(this, 8));

        access = Ui.button(this, "");
        root.addView(access, Ui.wrap(this, 0));
        access.setOnClickListener(v -> {
            toSettings = true;
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        });

        hint = Ui.text(this,
                "Ative o AppLock em Acessibilidade. Se aparecer \"configuração restrita\", vá em "
                        + "Info do app > menu (três pontos) > Permitir configurações restritas e tente de novo.",
                12, false);
        root.addView(hint, Ui.wrap(this, 0));

        ListView list = new ListView(this);
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            String pkg = items.get(pos).pkg;
            if (!selected.remove(pkg)) selected.add(pkg);
            saveSelection();
        });
        root.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        all.setOnClickListener(v -> {
            for (Item it : items) selected.add(it.pkg);
            saveSelection();
        });
        none.setOnClickListener(v -> {
            selected.clear();
            saveSelection();
        });

        setContentView(root);
        refreshStatus();
        updateCount();
        loadApps();
    }

    private void saveSelection() {
        store.setLocked(selected);
        adapter.notifyDataSetChanged();
        updateCount();
    }

    private void updateCount() {
        count.setText(selected.size() + " de " + items.size() + " apps bloqueados");
    }

    private void refreshStatus() {
        if (access == null) return;
        boolean on = serviceEnabled();
        access.setText(on ? "Bloqueio ativo ✓" : "Ativar bloqueio (Acessibilidade)");
        hint.setVisibility(on ? View.GONE : View.VISIBLE);
    }

    private boolean serviceEnabled() {
        String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (s == null) return false;
        ComponentName cn = new ComponentName(this, AppLockService.class);
        return s.contains(cn.flattenToString()) || s.contains(cn.flattenToShortString());
    }

    private void loadApps() {
        final Context ctx = this;
        new Thread(() -> {
            PackageManager pm = ctx.getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            Set<String> seen = new HashSet<>();
            final List<Item> out = new ArrayList<>();
            for (ResolveInfo ri : pm.queryIntentActivities(main, 0)) {
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(ctx.getPackageName()) || !seen.add(pkg)) continue;
                Item it = new Item();
                it.pkg = pkg;
                it.label = String.valueOf(ri.loadLabel(pm));
                it.icon = ri.loadIcon(pm);
                out.add(it);
            }
            Collections.sort(out, new Comparator<Item>() {
                @Override
                public int compare(Item a, Item b) {
                    return a.label.compareToIgnoreCase(b.label);
                }
            });
            runOnUiThread(() -> {
                items.clear();
                items.addAll(out);
                if (adapter != null) adapter.notifyDataSetChanged();
                if (count != null) updateCount();
            });
        }).start();
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // ---------- adapter ----------

    private final class Adapter extends BaseAdapter {
        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int i) {
            return items.get(i);
        }

        @Override
        public long getItemId(int i) {
            return i;
        }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            LinearLayout row;
            ImageView icon;
            TextView name;
            CheckBox box;
            if (convert == null) {
                Context c = MainActivity.this;
                row = new LinearLayout(c);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                int p = Ui.dp(c, 10);
                row.setPadding(0, p, 0, p);

                icon = new ImageView(c);
                row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(c, 40), Ui.dp(c, 40)));

                name = new TextView(c);
                name.setTextSize(16);
                LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                np.leftMargin = Ui.dp(c, 12);
                row.addView(name, np);

                box = new CheckBox(c);
                box.setClickable(false);
                box.setFocusable(false);
                row.addView(box);

                row.setTag(new View[]{icon, name, box});
            } else {
                row = (LinearLayout) convert;
            }
            View[] v = (View[]) row.getTag();
            Item it = items.get(pos);
            ((ImageView) v[0]).setImageDrawable(it.icon);
            ((TextView) v[1]).setText(it.label);
            ((CheckBox) v[2]).setChecked(selected.contains(it.pkg));
            return row;
        }
    }
}
