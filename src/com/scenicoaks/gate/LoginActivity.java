package com.scenicoaks.gate;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LoginActivity extends Activity {
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Store store;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        if (store.isLoggedIn()) { goMain(); return; }
        setContentView(R.layout.activity_login);

        final EditText email = findViewById(R.id.email);
        final EditText code = findViewById(R.id.code);
        final TextView status = findViewById(R.id.status);
        Button send = findViewById(R.id.send_code);
        Button verify = findViewById(R.id.verify);

        email.setText(store.getEmail());

        findViewById(R.id.import_key).setOnClickListener(v ->
                KeyTransfer.showImport(this, this::goMain));

        send.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                final String em = email.getText().toString().trim();
                if (em.isEmpty()) { status.setText("Enter your email first."); return; }
                store.setEmail(em);
                status.setText("Sending code...");
                exec.execute(new Runnable() { public void run() {
                    try {
                        GateApi.requestCode(em);
                        post(status, "Code sent. Check your email, then enter it below.");
                    } catch (Exception e) {
                        post(status, "Could not send code: " + e.getMessage());
                    }
                }});
            }
        });

        verify.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                final String cd = code.getText().toString().trim();
                if (cd.isEmpty()) { status.setText("Enter the code from your email."); return; }
                status.setText("Verifying and setting up...");
                exec.execute(new Runnable() { public void run() {
                    try {
                        String[] tok = GateApi.confirmCode(cd);
                        store.setSession(tok[0], tok[1]);
                        GateApi.DiscoverResult d = GateApi.discover(tok[0]);
                        store.setAccount(d.hostId, d.communityId, d.gatesJson);
                        if (d.defaultGateId != -1) store.setDefaultGate(d.defaultGateId, d.defaultGateName);
                        main.post(new Runnable() { public void run() { goMain(); }});
                    } catch (Exception e) {
                        post(status, "Setup failed: " + e.getMessage());
                    }
                }});
            }
        });
    }

    private void post(final TextView tv, final String msg) {
        main.post(new Runnable() { public void run() { tv.setText(msg); }});
    }

    private void goMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
