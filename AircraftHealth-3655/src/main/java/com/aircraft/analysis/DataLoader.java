package com.aircraft.analysis;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Loads and parses the NASA CMAPSS dataset (train_FD001.txt).
 * Format: space-separated, columns:
 *   0: engine_id
 *   1: cycle
 *   2-4: operational settings (3 columns)
 *   5-25: sensor measurements s1..s21 (21 columns)
 */
public class DataLoader {

    /**
     * Loads all engine data from the dataset file.
     * Returns a map: engineId -> list of EngineData (sorted by cycle).
     */
    public static Map<Integer, List<EngineData>> loadAll(String filePath) throws IOException {
        Map<Integer, List<EngineData>> engineMap = new TreeMap<>();

        List<String> lines = Files.readAllLines(Paths.get(filePath));
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;

            String[] parts = line.split("\\s+");
            if (parts.length < 26) continue; // need at least engine_id, cycle, 3 ops, 21 sensors

            int engineId = Integer.parseInt(parts[0]);
            int cycle    = Integer.parseInt(parts[1]);
            // parts[2..4] are operational settings — skip
            double[] sensors = new double[21];
            for (int i = 0; i < 21; i++) {
                sensors[i] = Double.parseDouble(parts[5 + i]);
            }

            engineMap.computeIfAbsent(engineId, k -> new ArrayList<>())
                     .add(new EngineData(engineId, cycle, sensors));
        }

        // Sort each engine's data by cycle (usually already sorted, but be safe)
        for (List<EngineData> list : engineMap.values()) {
            list.sort(Comparator.comparingInt(e -> e.cycle));
        }

        return engineMap;
    }

    /**
     * Loads data for a single engine only.
     */
    public static List<EngineData> loadEngine(String filePath, int engineId) throws IOException {
        Map<Integer, List<EngineData>> all = loadAll(filePath);
        return all.getOrDefault(engineId, Collections.emptyList());
    }
}
