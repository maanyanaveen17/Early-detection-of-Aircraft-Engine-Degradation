package com.aircraft.analysis;

import java.util.*;

/**
 * Runs analysis across the entire fleet and computes aggregate statistics:
 *  - Detection rate (% of engines where fusion detected before failure)
 *  - Average early warning margin
 *  - Standard deviation of margins
 */
public class FleetAnalyzer {

    private final Map<Integer, List<EngineData>> engineMap;
    private final EngineAnalyzer analyzer;

    public FleetAnalyzer(Map<Integer, List<EngineData>> engineMap, int sensorNum) {
        this.engineMap = engineMap;
        this.analyzer  = new EngineAnalyzer(sensorNum);
    }

    /**
     * Analyzes all engines and returns a list of results sorted by engineId.
     */
    public List<EngineAnalysisResult> analyzeAll() {
        List<EngineAnalysisResult> results = new ArrayList<>();
        for (Map.Entry<Integer, List<EngineData>> entry : engineMap.entrySet()) {
            results.add(analyzer.analyze(entry.getKey(), entry.getValue()));
        }
        results.sort(Comparator.comparingInt(r -> r.engineId));
        return results;
    }

    /**
     * Computes fleet-wide summary statistics from a list of results.
     */
    public static FleetStats computeStats(List<EngineAnalysisResult> results) {
        int total     = results.size();
        int detected  = 0;
        List<Integer> margins = new ArrayList<>();

        for (EngineAnalysisResult r : results) {
            if (r.fusionDetected()) {
                detected++;
                if (r.fusionMargin() >= 0) {
                    margins.add(r.fusionMargin());
                }
            }
        }

        double detectionRate = total > 0 ? (double) detected / total * 100.0 : 0;

        double avgMargin = 0;
        double stdMargin = 0;
        if (!margins.isEmpty()) {
            double sum = 0;
            for (int m : margins) sum += m;
            avgMargin = sum / margins.size();

            double sqSum = 0;
            for (int m : margins) {
                double d = m - avgMargin;
                sqSum += d * d;
            }
            stdMargin = Math.sqrt(sqSum / margins.size());
        }

        return new FleetStats(total, detected, detectionRate, avgMargin, stdMargin);
    }

    // --- Inner record for fleet-wide stats ---

    public static class FleetStats {
        public final int    totalEngines;
        public final int    detectedEngines;
        public final double detectionRatePct;
        public final double avgEarlyWarning;
        public final double stdEarlyWarning;

        public FleetStats(int totalEngines, int detectedEngines,
                          double detectionRatePct, double avgEarlyWarning, double stdEarlyWarning) {
            this.totalEngines      = totalEngines;
            this.detectedEngines   = detectedEngines;
            this.detectionRatePct  = detectionRatePct;
            this.avgEarlyWarning   = avgEarlyWarning;
            this.stdEarlyWarning   = stdEarlyWarning;
        }

        @Override
        public String toString() {
            return String.format(
                "Fleet Stats:\n" +
                "  Total engines       : %d\n" +
                "  Detected (fusion)   : %d\n" +
                "  Detection rate      : %.1f%%\n" +
                "  Avg early warning   : %.1f cycles\n" +
                "  Std early warning   : %.1f cycles",
                totalEngines, detectedEngines, detectionRatePct, avgEarlyWarning, stdEarlyWarning
            );
        }
    }
}
