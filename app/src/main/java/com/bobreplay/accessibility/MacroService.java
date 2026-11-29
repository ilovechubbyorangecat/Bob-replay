package com.bobreplay.accessibility;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.annotation.TargetApi;
import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.widget.Toast;

import com.bobreplay.input.InputEvent;
import com.bobreplay.playback.ReplayPlayer;
import com.bobreplay.store.ReplayStore;

import java.util.ArrayList;
import java.util.List;

/**
 * Accessibility service used by Bob Replay.
 *
 * <h2>Recording</h2>
 * While recording is enabled, tap events (TYPE_VIEW_CLICKED) originating from
 * Geometry Dash are collected with timestamps. No root is required; the user only
 * has to enable this service in Settings &gt; Accessibility.
 *
 * <h2>Playback</h2>
 * Playback replays recorded taps as synthetic gestures via
 * {@link AccessibilityService#dispatchGesture}, which GD receives as normal
 * touch input. Again, no root required.
 *
 * <p>Note: accessibility click events are the granularity available without
 * modifying GD itself. For frame-exact capture of GD's own touch handling, see
 * the APK injection path in docs/GD_22091_COMPAT.md and tools/inject_gd.py.
 */
public class MacroService extends AccessibilityService {

    /** Singleton set in {@link #onServiceConnected}. */
    public static MacroService instance;

    /** Geometry Dash package name on Android. Verify with `pm list packages | grep -i geometry`. */
    public static final String GD_PACKAGE = "com.robtopx.geometryjump";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private volatile boolean recording = false;
    private long sessionStartNanos = 0;
    private final List<InputEvent> sessionEvents = new ArrayList<>();
    private List<InputEvent> lastLoaded = null;

    @Override
    protected void onServiceConnected() {
        instance = this;
    }

    @Override
    public void onDestroy() {
        if (instance == this) {
            instance = null;
        }
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!recording) {
            return;
        }
        String pkg = event.getPackageName() != null ? event.getPackageName().toString() : "";
        if (!GD_PACKAGE.equals(pkg)) {
            return;
        }
        if (event.getEventType() == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            android.graphics.Rect bounds = new android.graphics.Rect();
            boolean gotBounds = false;
            if (event.getSource() != null) {
                gotBounds = event.getSource().getBoundsInScreen(bounds);
                event.getSource().recycle();
            }
            if (gotBounds) {
                long now = System.nanoTime() - sessionStartNanos;
                float cx = (bounds.left + bounds.right) / 2f;
                float cy = (bounds.top + bounds.bottom) / 2f;
                synchronized (sessionEvents) {
                    sessionEvents.add(new InputEvent(now, InputEvent.Type.TAP, cx, cy));
                }
            }
        }
    }

    @Override
    public void onInterrupt() {
        // nothing to do
    }

    /**
     * Call this to check whether this service is currently bound and enabled.
     */
    public static boolean isConnected() {
        return instance != null;
    }

    /**
     * Check whether any accessibility service is enabled (best-effort hint).
     */
    public static boolean anyAccessibilityEnabled(Context context) {
        AccessibilityManager am =
                (AccessibilityManager) context.getSystemService(Context.ACCESSIBILITY_SERVICE);
        return am != null && am.isEnabled();
    }

    /** Start a new recording session. */
    public synchronized void startRecording() {
        sessionEvents.clear();
        sessionStartNanos = System.nanoTime();
        recording = true;
    }

    /** Stop recording and return a copy of the captured events. */
    public synchronized List<InputEvent> stopRecording() {
        recording = false;
        return new ArrayList<>(sessionEvents);
    }

    /** Events captured in the current session (live view). */
    public synchronized List<InputEvent> currentEvents() {
        return new ArrayList<>(sessionEvents);
    }

    /** Keep the last loaded replay so the overlay can replay it. */
    public void setLastLoaded(List<InputEvent> events) {
        this.lastLoaded = events;
    }

    public List<InputEvent> getLastLoaded() {
        return lastLoaded;
    }

    /**
     * Play a list of events through synthetic gestures. Steps are dispatched
     * at their original relative timing using absolute deadlines so drift does
     * not accumulate.
     */
    public void play(List<InputEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        final List<ReplayPlayer.Step> steps = ReplayPlayer.plan(events);
        if (steps.isEmpty()) {
            return;
        }
        Toast.makeText(this, "Playing " + steps.size() + " events", Toast.LENGTH_SHORT).show();

        long playbackStart = SystemClock.uptimeMillis();
        long absoluteDelayMs = 0;
        for (final ReplayPlayer.Step step : steps) {
            absoluteDelayMs += step.delayMs;
            handler.postAtTime(new Runnable() {
                @TargetApi(Build.VERSION_CODES.N)
                @Override
                public void run() {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        dispatchGesture(ReplayPlayer.gestureForStep(step), null, null);
                    }
                }
            }, playbackStart + absoluteDelayMs);
        }
    }
}
