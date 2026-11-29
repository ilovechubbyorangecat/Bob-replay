package com.bobreplay.input;

import java.util.Arrays;

/**
 * A single recorded user input event.
 *
 * <p>All timestamps are relative to the recording session start (System.nanoTime()
 * delta), so a replay can be played back at the same speed on any device.
 */
public class InputEvent {
    public enum Type {
        TAP, DOWN, UP, MOVE
    }

    /** Time offset from session start, in nanoseconds. */
    public final long timeNanos;
    /** Event type. */
    public final Type type;
    /** Screen X coordinate. */
    public final float x;
    /** Screen Y coordinate. */
    public final float y;
    /** Pointer id (multi-touch). */
    public final int pointerId;

    public InputEvent(long timeNanos, Type type, float x, float y, int pointerId) {
        this.timeNanos = timeNanos;
        this.type = type;
        this.x = x;
        this.y = y;
        this.pointerId = pointerId;
    }

    public InputEvent(long timeNanos, Type type, float x, float y) {
        this(timeNanos, type, x, y, 0);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        InputEvent that = (InputEvent) o;
        return timeNanos == that.timeNanos
                && type == that.type
                && Float.compare(that.x, x) == 0
                && Float.compare(that.y, y) == 0
                && pointerId == that.pointerId;
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(new Object[] { timeNanos, type, x, y, pointerId });
    }

    @Override
    public String toString() {
        return String.format("t=%d type=%s x=%.1f y=%.1f", timeNanos, type, x, y);
    }
}
