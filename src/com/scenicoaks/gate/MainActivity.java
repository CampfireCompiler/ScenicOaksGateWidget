package com.scenicoaks.gate;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Store store;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        if (!store.isLoggedIn()) { goLogin(); return; }
        setContentView(R.layout.activity_main);
        // Re-render placed widgets so they pick up new artwork after an app update.
        GateWidgetProvider.refreshAll(this);

        final TextView status = findViewById(R.id.status);
        final Button open = findViewById(R.id.open_gate);
        Button logout = findViewById(R.id.logout);

        final int gid = residentGateId();
        final String name = store.getDefaultGateName();
        if (gid < 0) {
            open.setEnabled(false);
            status.setText("No gate is configured on your account.");
        }

        open.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                open.setEnabled(false);
                status.setText("Opening...");
                exec.execute(new Runnable() { public void run() {
                    boolean ok;
                    try { ok = GateApi.openGate(store, gid); }
                    catch (Exception e) { ok = false; }
                    final boolean res = ok;
                    main.post(new Runnable() { public void run() {
                        open.setEnabled(true);
                        status.setText(res ? name + " opened." : "Failed to open. Try again.");
                        Toast.makeText(MainActivity.this,
                                res ? name + " opened" : "Open failed",
                                Toast.LENGTH_SHORT).show();
                    }});
                }});
            }
        });

        final ImageButton settings = findViewById(R.id.settings);
        settings.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(this, settings);
            menu.getMenu().add(0, 1, 0, "Export key");
            menu.getMenu().add(0, 2, 1, "Import key");
            menu.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) KeyTransfer.showExport(this, store, gid);
                else KeyTransfer.showImport(this, this::recreate);
                return true;
            });
            menu.show();
        });

        logout.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                store.clear();
                GateWidgetProvider.refreshAll(MainActivity.this);
                goLogin();
            }
        });
    }

    /** The resident (non-visitor) gate, chosen at login; falls back to the first gate. */
    private int residentGateId() {
        int id = store.getDefaultGateId();
        if (id >= 0) return id;
        try {
            JSONArray gates = new JSONArray(store.getGatesJson());
            for (int i = 0; i < gates.length(); i++) {
                JSONObject g = gates.getJSONObject(i);
                if (!g.optBoolean("visitor", false)) return g.getInt("gateId");
            }
            if (gates.length() > 0) return gates.getJSONObject(0).getInt("gateId");
        } catch (Exception ignored) {}
        return -1;
    }

    private void goLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}
