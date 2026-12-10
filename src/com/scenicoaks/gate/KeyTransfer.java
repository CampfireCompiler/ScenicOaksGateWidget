package com.scenicoaks.gate;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import org.json.JSONObject;

/**
 * Export and import of the household gate key.
 *
 * Every emailed-code sign-in ends the account's previous session, so a
 * household shares one key: one phone signs in, the others import its key.
 * The key is the same JSON the iPhone setup page produces (the complete
 * open-gate request body), so it also works in the iPhone shortcut.
 */
public final class KeyTransfer {
    static final String DEFAULT_COMMUNITY = "hI5cdTxlBX"; // Scenic Oaks
    static final int DEFAULT_GATE = 2;                     // Scenic Oaks Main Gate (resident)

    private KeyTransfer() {}

    static String exportKey(Store s, int gateId) throws Exception {
        JSONObject k = new JSONObject();
        k.put("communityId", s.getCommunityId());
        k.put("hostId", s.getHostId());
        k.put("userId", s.getUserId());
        k.put("sessionToken", s.getToken());
        k.put("gateId", gateId);
        k.put("triggerType", "key");
        return k.toString();
    }

    static final class Parsed {
        String token, userId, hostId, communityId;
        int gateId;
    }

    /** Accepts the full key, or the older {token, userId, hostId} form; tolerates text around it. */
    static Parsed parse(String text) throws Exception {
        String t = text == null ? "" : text.trim();
        int a = t.indexOf('{'), b = t.lastIndexOf('}');
        if (a < 0 || b < a) throw new Exception("That doesn't look like a gate key.");
        JSONObject k = new JSONObject(t.substring(a, b + 1));
        Parsed p = new Parsed();
        p.token = k.optString("sessionToken", k.optString("token", ""));
        p.userId = k.optString("userId", "");
        p.hostId = k.optString("hostId", "");
        p.communityId = k.optString("communityId", DEFAULT_COMMUNITY);
        p.gateId = k.optInt("gateId", DEFAULT_GATE);
        if (p.token.isEmpty() || p.userId.isEmpty() || p.hostId.isEmpty()) {
            throw new Exception("That gate key is incomplete.");
        }
        return p;
    }

    // ---- export ---------------------------------------------------------------

    static void showExport(final Activity act, Store s, int gateId) {
        final String key;
        try { key = exportKey(s, gateId); }
        catch (Exception e) { toast(act, "Couldn't export the key."); return; }

        new AlertDialog.Builder(act)
            .setTitle("Export gate key")
            .setMessage("This key opens the gate as you. Share it only with people in your household. "
                + "On Android they use Import key; on iPhone they paste it when adding the Open Gate shortcut.\n\n"
                + "If anyone on this account signs in with an emailed code again, this key stops working "
                + "on every phone and needs to be shared again.")
            .setPositiveButton("Copy", (d, w) -> copy(act, key))
            .setNeutralButton("Share", (d, w) -> {
                Intent send = new Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, key);
                act.startActivity(Intent.createChooser(send, "Share gate key"));
            })
            .setNegativeButton("Cancel", null)
            .show();
    }

    private static void copy(Activity act, String key) {
        ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("Gate key", key);
        if (Build.VERSION.SDK_INT >= 33) {
            // Keeps the key out of the clipboard preview on Android 13+.
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
            clip.getDescription().setExtras(extras);
        }
        cm.setPrimaryClip(clip);
        toast(act, "Gate key copied");
    }

    // ---- import ---------------------------------------------------------------

    static void showImport(final Activity act, final Runnable onImported) {
        final EditText field = new EditText(act);
        field.setHint("Paste the gate key here");
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setMinLines(3);
        String clip = clipboardText(act);
        if (clip.contains("sessionToken") || clip.contains("\"token\"")) field.setText(clip);

        FrameLayout box = new FrameLayout(act);
        int pad = Math.round(20 * act.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(field);

        new AlertDialog.Builder(act)
            .setTitle("Import gate key")
            .setMessage("Paste the key someone in your household exported from this app or copied from the iPhone setup page.")
            .setView(box)
            .setPositiveButton("Import", (d, w) -> importKey(act, field.getText().toString(), onImported))
            .setNegativeButton("Cancel", null)
            .show();
    }

    private static void importKey(final Activity act, final String text, final Runnable onImported) {
        final Parsed p;
        try { p = parse(text); }
        catch (Exception e) { toast(act, e.getMessage()); return; }

        toast(act, "Checking key...");
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            String problem;
            try { problem = GateApi.checkKey(p.token, p.hostId); }
            catch (Exception e) { problem = "Couldn't reach Gate Sentry. Check your connection and try again."; }
            final String why = problem;
            main.post(() -> {
                if (why != null) { toast(act, why); return; }
                Store s = new Store(act);
                s.setSession(p.token, p.userId);
                s.setAccount(p.hostId, p.communityId, "[]");
                s.setDefaultGate(p.gateId, "Gate");
                GateWidgetProvider.refreshAll(act);
                toast(act, "Gate key imported");
                if (onImported != null) onImported.run();
            });
        }).start();
    }

    private static String clipboardText(Context ctx) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData c = cm.getPrimaryClip();
            if (c != null && c.getItemCount() > 0) {
                CharSequence t = c.getItemAt(0).coerceToText(ctx);
                if (t != null) return t.toString();
            }
        } catch (Exception ignored) {}
        return "";
    }

    private static void toast(Context ctx, String msg) {
        Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show();
    }
}
