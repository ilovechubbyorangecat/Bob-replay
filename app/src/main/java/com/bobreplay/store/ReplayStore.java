package com.bobreplay.store;

import android.content.Context;

import com.bobreplay.input.InputEvent;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Persists replay recordings as small line-based text files in the app's external
 * files directory (no storage permissions required).
 *
 * <p>File format (.replay):
 * <pre>
 * # Bob Replay v1
 * t=0 type=tap x=120.0 y=340.0
 * t=167000000 type=tap x=125.0 y=345.0
 * </pre>
 * Lines starting with '#' are comments. Each event line holds:
 * t=timeNanos type={tap,down,up,move} x=X y=Y [pointer=N]
 */
public class ReplayStore {
    public static final String EXTENSION = ".replay";
    public static final int FORMAT_VERSION = 1;

    private final File dir;

    public ReplayStore(Context context) {
        // getExternalFilesDir needs no permissions and is scoped to this app.
        this(resolveDir(context));
    }

    /** Test-friendly constructor taking the files directory directly. */
    ReplayStore(File dir) {
        this.dir = dir;
        if (!dir.exists() && !dir.mkdirs()) {
            // nothing to fall back to in tests; dir may still be used as-is
        }
    }

    private static File resolveDir(Context context) {
        File external = context.getExternalFilesDir(null);
        if (external != null) {
            return external;
        }
        return context.getFilesDir();
    }

    /** Directory containing replay files. */
    public File dir() {
        return dir;
    }

    /** Names of all stored replays, newest first. */
    public List<String> listReplays() {
        File[] files = dir.listFiles((d, name) -> name.endsWith(EXTENSION));
        if (files == null) {
            return Collections.emptyList();
        }
        List<String> names = new ArrayList<>(files.length);
        for (File f : files) {
            names.add(f.getName());
        }
        Collections.sort(names, Collections.reverseOrder());
        return names;
    }

    public File fileFor(String name) {
        return new File(dir, name);
    }

    /** Save a replay under the given name (extension added if missing). */
    public void save(String name, List<InputEvent> events) throws IOException {
        File file = fileFor(normalize(name));
        try (BufferedWriter w = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            w.write("# Bob Replay v" + FORMAT_VERSION);
            w.newLine();
            w.write("# events=" + events.size());
            w.newLine();
            for (InputEvent e : events) {
                w.write(formatEvent(e));
                w.newLine();
            }
        }
    }

    /** Load a replay by file name. Returns null if the file does not exist. */
    public List<InputEvent> load(String name) throws IOException {
        File file = fileFor(normalize(name));
        if (!file.exists()) {
            return null;
        }
        List<InputEvent> events = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(
                new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                InputEvent e = parseEvent(line);
                if (e != null) {
                    events.add(e);
                }
            }
        }
        return events;
    }

    private static String normalize(String name) {
        if (name == null) {
            throw new IllegalArgumentException("name must not be null");
        }
        return name.endsWith(EXTENSION) ? name : name + EXTENSION;
    }

    private static String formatEvent(InputEvent e) {
        return String.format("t=%d type=%s x=%.2f y=%.2f pointer=%d",
                e.timeNanos, e.type.name().toLowerCase(), e.x, e.y, e.pointerId);
    }

    private static InputEvent parseEvent(String line) {
        try {
            long t = 0;
            InputEvent.Type type = InputEvent.Type.TAP;
            float x = 0f;
            float y = 0f;
            int pointer = 0;
            for (String token : line.split("\\s+")) {
                String[] kv = token.split("=", 2);
                if (kv.length != 2) {
                    continue;
                }
                switch (kv[0]) {
                    case "t":
                        t = Long.parseLong(kv[1]);
                        break;
                    case "type":
                        type = InputEvent.Type.valueOf(kv[1].toUpperCase());
                        break;
                    case "x":
                        x = Float.parseFloat(kv[1]);
                        break;
                    case "y":
                        y = Float.parseFloat(kv[1]);
                        break;
                    case "pointer":
                        pointer = Integer.parseInt(kv[1]);
                        break;
                }
            }
            return new InputEvent(t, type, x, y, pointer);
        } catch (Exception ignored) {
            return null;
        }
    }
}
