package com.bobreplay.playback;

import android.accessibilityservice.GestureDescription;
import android.graphics.Path;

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
     * followed by a matching UP becomes a hold whose step starts at the DOWN
     * time and holds for exactly the recorded duration. Delays between
     * consecutive steps preserve the original timing.
     */
    public static List<Step> plan(List<InputEvent> events) {
        List<Step> steps = new ArrayList<>(events.size());
        long prevEventTimeNanos = 0;
        Long downStartNanos = null;
        long downDelayMs = 0;
        float downX = 0f;
        float downY = 0f;

        for (int i = 0; i < events.size(); i++) {
            InputEvent e = events.get(i);

            switch (e.type) {
                case TAP:
                    steps.add(new Step(
                            nanosToMs(e.timeNanos - prevEventTimeNanos),
                            e.x, e.y, DEFAULT_TAP_HOLD_MS));
                    prevEventTimeNanos = e.timeNanos;
                    break;
                case DOWN:
                    downStartNanos = e.timeNanos;
                    downDelayMs = nanosToMs(e.timeNanos - prevEventTimeNanos);
                    downX = e.x;
                    downY = e.y;
                    prevEventTimeNanos = e.timeNanos;
                    // the matching UP event emits the actual step
                    break;
                case UP:
                    if (downStartNanos != null) {
                        long holdMs = nanosToMs(e.timeNanos - downStartNanos);
                        steps.add(new Step(downDelayMs, downX, downY, Math.max(holdMs, 40)));
                        downStartNanos = null;
                    } else {
                        steps.add(new Step(
                                nanosToMs(e.timeNanos - prevEventTimeNanos),
                                e.x, e.y, DEFAULT_TAP_HOLD_MS));
                    }
                    prevEventTimeNanos = e.timeNanos;
                    break;
                case MOVE:
                    steps.add(new Step(
                            nanosToMs(e.timeNanos - prevEventTimeNanos),
                            e.x, e.y, 0));
                    prevEventTimeNanos = e.timeNanos;
                    break;
            }
        }
        // an unmatched DOWN turns into a tap
        if (downStartNanos != null) {
            steps.add(new Step(downDelayMs, downX, downY, DEFAULT_TAP_HOLD_MS));
        }
        return steps;
    }

    /**
     * Build an accessibility gesture stroke for one step. The gesture presses at
     * (x, y) for holdMs milliseconds, which GD receives as a tap/hold.
     * Requires API 24+.
     */
    public static GestureDescription gestureForStep(Step step) {
        Path path = new Path();
        path.moveTo(step.x, step.y);
        // A microscopic line keeps the stroke well-defined (GD registers the
        // synthesized touch as a tap/hold at this point).
        path.lineTo(step.x + 0.001f, step.y + 0.001f);
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, step.holdMs);
        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(stroke);
        return builder.build();
    }

    private static long nanosToMs(long nanos) {
        return Math.max(0, nanos / 1_000_000L);
    }
}
