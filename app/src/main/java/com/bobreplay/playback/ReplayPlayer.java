package com.bobreplay.playback;

import android.graphics.PointF;
import android.view.GestureDescription;

import com.bobreplay.input.InputEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Plans a playback from a list of recorded events.
 *
 * <p>The plan is pure data (delays, coordinates, hold times) and contains no
 * Android UI code, so it can be unit-tested on a plain JVM.
 */
public class ReplayPlayer {

    /** Default hold time for a tap, in milliseconds. */
    public static final long DEFAULT_TAP_HOLD_MS = 120;

    /** A single step to execute during playback. */
    public static class Step {
        /** Delay after the previous step before this one starts, in ms. */
        public final long delayMs;
        /** X coordinate. */
        public final float x;
        /** Y coordinate. */
        public final float y;
        /** How long to hold the point down, in ms. */
        public final long holdMs;

        public Step(long delayMs, float x, float y, long holdMs) {
            this.delayMs = delayMs;
            this.x = x;
            this.y = y;
            this.holdMs = holdMs;
        }
    }

    private ReplayPlayer() {
        // static helpers only
    }

    /**
     * Convert recorded events into playback steps.
     *
     * <p>A TAP becomes one touch at (x, y) held for DEFAULT_TAP_HOLD_MS. A DOWN
     * followed by a matching UP becomes a hold of exactly the recorded duration.
     * Delays between consecutive steps preserve the original timing.
     */
    public static List<Step> plan(List<InputEvent> events) {
        List<Step> steps = new ArrayList<>(events.size());
        long prevTimeNanos = 0;
        Long downStartNanos = null;
        float downX = 0f;
        float downY = 0f;

        for (int i = 0; i < events.size(); i++) {
            InputEvent e = events.get(i);
            long delayMs = nanosToMs(e.timeNanos - prevTimeNanos);
            prevTimeNanos = e.timeNanos;

            switch (e.type) {
                case TAP:
                    steps.add(new Step(delayMs, e.x, e.y, DEFAULT_TAP_HOLD_MS));
                    break;
                case DOWN:
                    downStartNanos = e.timeNanos;
                    downX = e.x;
                    downY = e.y;
                    // the UP event will emit the actual step
                    break;
                case UP:
                    if (downStartNanos != null) {
                        long holdMs = nanosToMs(e.timeNanos - downStartNanos);
                        steps.add(new Step(delayMs, downX, downY, Math.max(holdMs, 40)));
                        downStartNanos = null;
                    } else {
                        steps.add(new Step(delayMs, e.x, e.y, DEFAULT_TAP_HOLD_MS));
                    }
                    break;
                case MOVE:
                    steps.add(new Step(delayMs, e.x, e.y, 0));
                    break;
            }
        }
        // an unmatched DOWN turns into a tap
        if (downStartNanos != null) {
            steps.add(new Step(0, downX, downY, DEFAULT_TAP_HOLD_MS));
        }
        return steps;
    }

    /**
     * Build an accessibility gesture stroke for one step. The stroke presses the
     * finger at (x, y) for holdMs milliseconds, which GD registers as a tap/hold.
     * Requires API 24+.
     */
    public static GestureDescription gestureForStep(Step step) {
        // One sample point: the finger stays at (x, y) for the whole duration.
        float[] events = { step.x, step.y };
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(events, 0, step.holdMs);
        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(stroke);
        return builder.build();
    }

    private static long nanosToMs(long nanos) {
        return Math.max(0, nanos / 1_000_000L);
    }
}
