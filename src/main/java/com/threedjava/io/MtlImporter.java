package com.threedjava.io;

import com.threedjava.math.Vec3;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Minimal MTL reader: first material Kd + map_Kd. */
public final class MtlImporter {

    public static final class MaterialData {
        public Vec3 kd = new Vec3(0.8, 0.8, 0.8);
        public String mapKd;
    }

    private MtlImporter() { }

    public static MaterialData readFirst(Path path) throws IOException {
        MaterialData m = new MaterialData();
        if (!Files.exists(path)) return m;
        try (BufferedReader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] t = line.split("\\s+");
                if (t.length == 0) continue;
                switch (t[0]) {
                    case "Kd" -> { if (t.length >= 4) m.kd = new Vec3(d(t[1]), d(t[2]), d(t[3])); }
                    case "map_Kd" -> { if (t.length >= 2) m.mapKd = line.substring(line.indexOf(' ')).trim(); }
                    default -> { }
                }
            }
        }
        return m;
    }

    private static double d(String s) { return Double.parseDouble(s); }
}
