package com.aircraft.analysis;

import java.util.List;

/**
 * Z-Score anomaly detector.
 *
 * For each cycle beyond the baseline window, computes:
 *   z = |value - mean| / std
 *
 * An alert fires when |z| >= threshold (default 2.0).
 */
public class ZScoreDetector {

    public static final double DEFAULT_THRESHOLD = 2.0;

    private final BaselineStats stats;
    private final double threshold;

    public ZScoreDetector(BaselineStats stats) {
        this(stats, DEFAULT_THRESHOLD);
    }

    public ZScoreDetector(BaselineStats stats, double threshold) {
        this.stats     = stats;
        this.threshold = threshold;
    }

    public double zScore(double value) {
        return Math.abs(value - stats.mean) / stats.std;
    }

    public boolean isAlert(double value) {
        return zScore(value) >= threshold;
    }

    /**
     * Returns the first cycle index (0-based) after baseline where
     * z-score alert fires, or -1 if never detected.
     */
    public int firstDetectionIndex(List<EngineData> data, int sensorNum) {
        for (int i = BaselineStats.BASELINE_CYCLES; i < data.size(); i++) {
            if (isAlert(data.get(i).getSensor(sensorNum))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Returns the actual cycle number at the first detection, or -1.
     */
    public int firstDetectionCycle(List<EngineData> data, int sensorNum) {
        int idx = firstDetectionIndex(data, sensorNum);
        return idx >= 0 ? data.get(idx).cycle : -1;
    }

    /**
     * Computes z-scores for all cycles (for charting).
     */
    public double[] allZScores(List<EngineData> data, int sensorNum) {
        double[] zs = new double[data.size()];
        for (int i = 0; i < data.size(); i++) {
            zs[i] = zScore(data.get(i).getSensor(sensorNum));
        }
        return zs;
    }
}
