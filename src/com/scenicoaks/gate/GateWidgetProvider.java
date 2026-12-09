package com.scenicoaks.gate;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.RemoteViews;
import android.widget.Toast;

/**
 * Base widget behavior. Concrete sizes extend this: GateWidgetSmall (1x1),
 * GateWidgetLarge (2x2) and the banner widgets (GateWidgetWide subclasses).
 * Tapping opens the resident gate.
 */
public class GateWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_OPEN = "com.scenicoaks.gate.ACTION_OPEN";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) render(ctx, mgr, id);
    }

    /** Widget layout; the 1x1 overrides this. */
    protected int layoutRes() { return R.layout.widget_gate; }

    /** Artwork shown when signed in; the 1x1 overrides this. */
    protected int openArt() { return R.drawable.widget_open_wide; }

    /** Artwork shown when signed out. */
    protected int setupArt() { return R.drawable.widget_setup; }

    private void render(Context ctx, AppWidgetManager mgr, int id) {
        Store s = new Store(ctx);
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), layoutRes());

        PendingIntent pi;
        if (s.isLoggedIn()) {
            rv.setImageViewResource(R.id.widget_image, openArt());
            rv.setContentDescription(R.id.widget_image, "Open Gate");
            Intent i = new Intent(ctx, getClass());
            i.setAction(ACTION_OPEN);
            pi = PendingIntent.getBroadcast(ctx, 0, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        } else {
            rv.setImageViewResource(R.id.widget_image, setupArt());
            rv.setContentDescription(R.id.widget_image, "Set up");
            Intent i = new Intent(ctx, LoginActivity.class);
            pi = PendingIntent.getActivity(ctx, 1, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        }
        rv.setOnClickPendingIntent(R.id.widget_root, pi);
        mgr.updateAppWidget(id, rv);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (!ACTION_OPEN.equals(intent.getAction())) return;

        final Context app = ctx.getApplicationContext();
        final Store s = new Store(app);
        final Handler main = new Handler(Looper.getMainLooper());

        if (!s.isLoggedIn()) {
            toast(main, app, "Open the app to sign in first");
            return;
        }
        final int gid = s.getDefaultGateId();
        if (gid < 0) { toast(main, app, "No gate selected"); return; }

        toast(main, app, "Opening " + s.getDefaultGateName() + "...");
        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            public void run() {
                boolean ok;
                try { ok = GateApi.openGate(s, gid); }
                catch (Exception e) { ok = false; }
                toast(main, app, ok ? s.getDefaultGateName() + " opened" : "Open failed");
                pr.finish();
            }
        }).start();
    }

    private void toast(Handler main, final Context ctx, final String msg) {
        main.post(new Runnable() { public void run() {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
        }});
    }

    private static final Class<?>[] ALL = {
        GateWidgetSmall.class, GateWidgetLarge.class,
        GateWidget1x4.class, GateWidget1x5.class, GateWidget2x4.class, GateWidget2x5.class,
    };

    /** Re-render every placed widget of every size (after login/logout or an update). */
    public static void refreshAll(Context ctx) {
        for (Class<?> c : ALL) refresh(ctx, c);
    }

    private static void refresh(Context ctx, Class<?> cls) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, cls));
        Intent i = new Intent(ctx, cls);
        i.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
        i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
        ctx.sendBroadcast(i);
    }
}
