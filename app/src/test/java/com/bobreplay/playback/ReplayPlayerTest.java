package com.bobreplay.playback;

import com.bobreplay.input.InputEvent;
import com.bobreplay.input.InputEvent.Type;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ReplayPlayerTest {

    @Test
    public void planConvertsTapsWithDelays() {
        List<InputEvent> events = Arrays.asList(
                new InputEvent(0, Type.TAP, 10f, 20f),
                new InputEvent(300_000_000L, Type.TAP, 30f, 40f)); // 300 ms later

        List<ReplayPlayer.Step> steps = ReplayPlayer.plan(events);
        assertEquals(2, steps.size());

        assertEquals(0, steps.get(0).delayMs);
        assertEquals(10f, steps.get(0).x, 0.001f);
        assertEquals(20f, steps.get(0).y, 0.001f);
        assertEquals(ReplayPlayer.DEFAULT_TAP_HOLD_MS, steps.get(0).holdMs);

        assertEquals(300, steps.get(1).delayMs);
        assertEquals(30f, steps.get(1).x, 0.001f);
        assertEquals(40f, steps.get(1).y, 0.001f);
    }

    @Test
    public void planDownUpBecomesHold() {
        long start = 50_000_000L;
        long end = start + 250_000_000L; // 250 ms hold
        List<InputEvent> events = Arrays.asList(
                new InputEvent(start, Type.DOWN, 5f, 5f),
                new InputEvent(end, Type.UP, 5f, 5f));

        List<ReplayPlayer.Step> steps = ReplayPlayer.plan(events);
        assertEquals(1, steps.size());
        assertEquals(50, steps.get(0).delayMs);
        assertEquals(250, steps.get(0).holdMs);
    }

    @Test
    public void planEmptyInputIsEmpty() {
        List<ReplayPlayer.Step> steps = ReplayPlayer.plan(java.util.Collections.emptyList());
        assertTrue(steps.isEmpty());
    }

    @Test
    public void unmatchedDownBecomesTap() {
        List<InputEvent> events = Arrays.asList(
                new InputEvent(0, Type.DOWN, 1f, 1f));
        List<ReplayPlayer.Step> steps = ReplayPlayer.plan(events);
        assertEquals(1, steps.size());
        assertEquals(ReplayPlayer.DEFAULT_TAP_HOLD_MS, steps.get(0).holdMs);
    }
}
