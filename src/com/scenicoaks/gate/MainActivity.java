package com.scenicoaks.gate;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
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
    private LinearLayout list;
    private TextView status;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        if (!store.isLoggedIn()) { goLogin(); return; }
        setContentView(R.layout.activity_main);
        list = findViewById(R.id.gate_list);
        status = findViewById(R.id.status);

        Button logout = findViewById(R.id.logout);
        logout.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                store.clear();
                GateWidgetProvider.refreshAll(MainActivity.this);
                goLogin();
            }
        });

        renderGates();
    }

    private void renderGates() {
        list.removeAllViews();
        try {
            JSONArray gates = new JSONArray(store.getGatesJson());
            if (gates.length() == 0) {
                TextView t = new TextView(this);
                t.setText("No gates found on your account.");
                list.addView(t);
                return;
            }
            for (int i = 0; i < gates.length(); i++) {
                JSONObject g = gates.getJSONObject(i);
                final int gid = g.getInt("gateId");
                final String name = g.optString("name", "Gate " + gid);
                list.addView(gateRow(gid, name));
            }
        } catch (Exception e) {
            status.setText("Could not read gates: " + e.getMessage());
        }
    }

    private View gateRow(final int gid, final String name) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 12, 0, 12);

        final TextView star = new TextView(this);
        boolean isDefault = store.getDefaultGateId() == gid;
        star.setText(isDefault ? "★" : "☆");
        star.setTextSize(24);
        star.setPadding(0, 0, 24, 0);
        star.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                store.setDefaultGate(gid, name);
                GateWidgetProvider.refreshAll(MainActivity.this);
                renderGates();
            }
        });
        row.addView(star);

        TextView label = new TextView(this);
        label.setText(name);
        label.setTextSize(16);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        label.setLayoutParams(lp);
        row.addView(label);

        Button open = new Button(this);
        open.setText("Open");
        open.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                open.setEnabled(false);
                status.setText("Opening " + name + "...");
                exec.execute(new Runnable() { public void run() {
                    boolean ok;
                    try { ok = GateApi.openGate(store, gid); }
                    catch (Exception e) { ok = false; }
                    final boolean res = ok;
                    main.post(new Runnable() { public void run() {
                        open.setEnabled(true);
                        status.setText(res ? name + " opened." : "Failed to open " + name + ".");
                        Toast.makeText(MainActivity.this,
                                res ? name + " opened" : "Open failed",
                                Toast.LENGTH_SHORT).show();
                    }});
                }});
            }
        });
        row.addView(open);
        return row;
    }

    private void goLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}
