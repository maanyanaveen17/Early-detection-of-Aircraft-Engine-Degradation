package com.aircraft.main;

import com.aircraft.analysis.*;
import java.util.*;

/**
 * CLI-based fleet evaluation script.
 * Run this to see a full text report for all engines.
 *
 * Usage (from project root):
 *   mvn compile exec:java -Dexec.mainClass=com.aircraft.main.FleetEvaluator -Dexec.args="path/to/train_FD001.txt"
 */
public class FleetEvaluator {

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: FleetEvaluator <path-to-train_FD001.txt>");
            System.exit(1);
        }

        String filePath = args[0];
        int sensorNum = 7; // default sensor

        System.out.println("═══════════════════════════════════════════════════════════════");
        System.out.println("  Aircraft Health Monitoring — Fleet Evaluation");
        System.out.println("  Dataset : " + filePath);
        System.out.println("  Sensor  : " + sensorNum);
        System.out.println("═══════════════════════════════════════════════════════════════\n");

        System.out.println("Loading dataset…");
        Map<Integer, List<EngineData>> engineMap = DataLoader.loadAll(filePath);
        System.out.println("Loaded " + engineMap.size() + " engines.\n");

        FleetAnalyzer fleet = new FleetAnalyzer(engineMap, sensorNum);
        List<EngineAnalysisResult> results = fleet.analyzeAll();

        System.out.println("Per-Engine Results:");
        System.out.println("─────────────────────────────────────────────────────────────");
        for (EngineAnalysisResult r : results) {
            System.out.println(r);
        }

        System.out.println();
        FleetAnalyzer.FleetStats stats = FleetAnalyzer.computeStats(results);
        System.out.println("─────────────────────────────────────────────────────────────");
        System.out.println(stats);
        System.out.println("═══════════════════════════════════════════════════════════════");
    }
}
