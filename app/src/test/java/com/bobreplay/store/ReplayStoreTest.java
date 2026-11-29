package com.bobreplay.store;

import com.bobreplay.input.InputEvent;
import com.bobreplay.input.InputEvent.Type;

import org.junit.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ReplayStoreTest {

    @Test
    public void saveAndLoadRoundTrip() throws IOException {
        File dir = Files.createTempDirectory("bobreplay-test").toFile();
        ReplayStore store = new ReplayStore(dir);

        List<InputEvent> events = Arrays.asList(
                new InputEvent(0, Type.TAP, 100f, 200f),
                new InputEvent(166666667L, Type.TAP, 150f, 220f),
                new InputEvent(333333333L, Type.DOWN, 300f, 400f));

        store.save("level_practice", events);
        assertTrue(new File(dir, "level_practice.replay").exists());

        List<InputEvent> loaded = store.load("level_practice.replay");
        assertNotNull(loaded);
        assertEquals(3, loaded.size());

        assertEquals(0, loaded.get(0).timeNanos);
        assertEquals(Type.TAP, loaded.get(0).type);
        assertEquals(100f, loaded.get(0).x, 0.001f);
        assertEquals(200f, loaded.get(0).y, 0.001f);

        assertEquals(166666667L, loaded.get(1).timeNanos);
        assertEquals(Type.TAP, loaded.get(1).type);
        assertEquals(150f, loaded.get(1).x, 0.001f);

        assertEquals(333333333L, loaded.get(2).timeNanos);
        assertEquals(Type.DOWN, loaded.get(2).type);
        assertEquals(300f, loaded.get(2).x, 0.001f);

        // missing file
        assertNull(store.load("does_not_exist.replay"));
    }

    @Test
    public void listReplaysNewestFirst() throws IOException {
        File dir = Files.createTempDirectory("bobreplay-test").toFile();
        ReplayStore store = new ReplayStore(dir);
        store.save("alpha", java.util.Collections.emptyList());
        store.save("beta", java.util.Collections.emptyList());

        List<String> names = store.listReplays();
        assertEquals(2, names.size());
        assertEquals("beta.replay", names.get(0));
        assertEquals("alpha.replay", names.get(1));
    }

    @Test
    public void emptyEventListSavesAndLoads() throws IOException {
        File dir = Files.createTempDirectory("bobreplay-test").toFile();
        ReplayStore store = new ReplayStore(dir);
        store.save("empty", java.util.Collections.emptyList());
        List<InputEvent> loaded = store.load("empty.replay");
        assertNotNull(loaded);
        assertEquals(0, loaded.size());
    }
}
