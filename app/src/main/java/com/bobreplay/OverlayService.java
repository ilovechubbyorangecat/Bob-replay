package com.bobreplay;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import com.bobreplay.accessibility.MacroService;
import com.bobreplay.input.InputEvent;
import com.bobreplay.store.ReplayStore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Floating overlay UI service. Shows a small panel on top of other apps (e.g.
 * Geometry Dash) with Record / Stop / Save / Load / Play controls for replays.
 *
 * <p>Recording captures taps via the accessibility service; STOP ends the
 * session and SAVE persists it to a timestamped .replay file. Requires the
 * SYSTEM_ALERT_WINDOW overlay permission (granted via Settings &gt; Special app
 * access &gt; Display over other apps, see MainActivity).
 */
public class OverlayService extends Service {
    private WindowManager wm;
    private View panel;
    private TextView statusView;
    private ReplayStore store;
    private List<InputEvent> lastLoaded;

    public static OverlayService instance;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        store = new ReplayStore(this);
        wm = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Toast.makeText(this, R.string.toast_overlay_perm_missing, Toast.LENGTH_LONG).show();
            stopSelf();
            return START_NOT_STICKY;
        }
        showPanel();
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        hidePanel();
        instance = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void showPanel() {
        if (panel != null) {
            return;
        }
        panel = LayoutInflater.from(this).inflate(R.layout.overlay_panel, null);
        statusView = panel.findViewById(R.id.overlay_status);

        panel.findViewById(R.id.btn_record).setOnClickListener(v -> onRecord());
        panel.findViewById(R.id.btn_stop).setOnClickListener(v -> onStop());
        panel.findViewById(R.id.btn_save).setOnClickListener(v -> onSave());
        panel.findViewById(R.id.btn_load_last).setOnClickListener(v -> onLoadLast());
        panel.findViewById(R.id.btn_play_last).setOnClickListener(v -> onPlayLast());
        panel.findViewById(R.id.btn_close).setOnClickListener(v -> stopSelf());

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                        ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 24;
        params.y = 88;
        params.packageName = getPackageName();

        wm.addView(panel, params);
        updateStatus("Idle");
    }

    private void hidePanel() {
        if (panel != null) {
            wm.removeView(panel);
            panel = null;
        }
    }

    private void onRecord() {
        if (MacroService.instance == null) {
            toast(R.string.toast_acc_required);
            return;
        }
        MacroService.instance.startRecording();
        lastLoaded = null;
        updateStatus("Recording...");
    }

    private void onStop() {
        if (MacroService.instance == null) {
            return;
        }
        List<InputEvent> events = MacroService.instance.stopRecording();
        if (events.isEmpty()) {
            updateStatus("Idle");
            return;
        }
        toast(getString(R.string.toast_recorded, events.size()));
        updateStatus("Stopped: " + events.size() + " events (press Save)");
    }

    /** Save the most recently recorded events (or the last loaded replay) with a timestamped name. */
    private void onSave() {
        List<InputEvent> events = lastLoaded != null ? lastLoaded : MacroService.instance != null
                ? MacroService.instance.currentEvents() : null;
        if (events == null || events.isEmpty()) {
            toast(getString(R.string.toast_no_replay));
            return;
        }
        String name = "replay_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        try {
            store.save(name, events);
            lastLoaded = events;
            toast(getString(R.string.toast_saved, name));
            updateStatus("Saved: " + name);
            if (MacroService.instance != null) {
                MacroService.instance.setLastLoaded(events);
            }
        } catch (Exception e) {
            toast("Save failed: " + e.getMessage());
        }
    }

    private void onLoadLast() {
        List<String> names = store.listReplays();
        if (names.isEmpty()) {
            toast(getString(R.string.toast_no_replay));
            return;
        }
        try {
            lastLoaded = store.load(names.get(0));
            updateStatus("Loaded: " + names.get(0) + " (" + lastLoaded.size() + " events)");
            if (MacroService.instance != null) {
                MacroService.instance.setLastLoaded(lastLoaded);
            }
        } catch (Exception e) {
            toast("Load failed: " + e.getMessage());
        }
    }

    private void onPlayLast() {
        List<InputEvent> events = lastLoaded != null ? lastLoaded : MacroService.instance != null
                ? MacroService.instance.getLastLoaded() : null;
        if (events == null || events.isEmpty()) {
            toast(getString(R.string.toast_no_replay));
            return;
        }
        if (MacroService.instance == null) {
            toast(R.string.toast_acc_required);
            return;
        }
        MacroService.instance.play(events);
        toast(getString(R.string.toast_playing, events.size()));
        updateStatus("Playing...");
    }

    private void updateStatus(final String text) {
        new Handler(Looper.getMainLooper()).post(() -> {
            if (statusView != null) {
                statusView.setText(text);
            }
        });
    }

    private void toast(final int resId) {
        toast(getString(resId));
    }

    private void toast(final String text) {
        new Handler(Looper.getMainLooper()).post(() ->
                Toast.makeText(OverlayService.this, text, Toast.LENGTH_SHORT).show());
    }
}
