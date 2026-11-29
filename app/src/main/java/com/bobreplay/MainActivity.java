package com.bobreplay;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.bobreplay.accessibility.MacroService;
import com.bobreplay.input.InputEvent;
import com.bobreplay.store.ReplayStore;

import java.util.List;

/**
 * Entry point for Bob Replay.
 *
 * <p>Grants the two special permissions the tool needs (overlay drawing and the
 * accessibility service), launches the floating overlay, and manages saved
 * replays.
 */
public class MainActivity extends Activity {
    private ReplayStore store;
    private ListView listView;
    private ArrayAdapter<String> adapter;
    private String selectedReplay;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        store = new ReplayStore(this);

        TextView status = findViewById(R.id.status);
        listView = findViewById(R.id.list_replays);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) -> {
            selectedReplay = adapter.getItem(position);
        });

        findViewById(R.id.btn_grant_overlay).setOnClickListener(v -> requestOverlayPermission());
        findViewById(R.id.btn_open_accessibility).setOnClickListener(v -> openAccessibilitySettings());
        findViewById(R.id.btn_start_overlay).setOnClickListener(v -> startOverlay());
        findViewById(R.id.btn_refresh).setOnClickListener(v -> refreshReplays());
        findViewById(R.id.btn_play_selected).setOnClickListener(v -> playSelected());

        refreshStatus(status);
        refreshReplays();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus(findViewById(R.id.status));
        refreshReplays();
    }

    private void requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivity(intent);
            } else {
                Toast.makeText(this, "Overlay permission already granted", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void openAccessibilitySettings() {
        startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
    }

    private void startOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            requestOverlayPermission();
            return;
        }
        startService(new Intent(this, OverlayService.class));
    }

    private void refreshReplays() {
        try {
            List<String> names = store.listReplays();
            adapter.clear();
            if (names.isEmpty()) {
                adapter.add(getString(R.string.replay_empty));
            } else {
                adapter.addAll(names);
            }
            selectedReplay = names.isEmpty() ? null : names.get(0);
        } catch (Exception e) {
            Toast.makeText(this, "List failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void playSelected() {
        if (selectedReplay == null || selectedReplay.equals(getString(R.string.replay_empty))) {
            Toast.makeText(this, R.string.toast_no_replay, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            List<InputEvent> events = store.load(selectedReplay);
            if (events == null || events.isEmpty()) {
                Toast.makeText(this, R.string.toast_no_replay, Toast.LENGTH_SHORT).show();
                return;
            }
            if (MacroService.instance != null) {
                MacroService.instance.setLastLoaded(events);
                MacroService.instance.play(events);
                Toast.makeText(this, getString(R.string.toast_playing, events.size()), Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, R.string.toast_acc_required, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Play failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void refreshStatus(TextView status) {
        boolean overlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M
                || Settings.canDrawOverlays(this);
        boolean acc = MacroService.anyAccessibilityEnabled(this);
        boolean connected = MacroService.isConnected();
        StringBuilder sb = new StringBuilder();
        sb.append(overlay ? "Overlay permission: granted\n" : "Overlay permission: missing\n");
        sb.append(acc ? "Accessibility: enabled\n" : "Accessibility: not enabled\n");
        sb.append(connected ? "Macro service: connected" : "Macro service: not connected");
        status.setText(sb.toString());
    }
}
