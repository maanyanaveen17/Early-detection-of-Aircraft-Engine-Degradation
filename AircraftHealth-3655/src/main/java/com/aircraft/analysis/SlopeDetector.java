package com.aircraft.analysis;

import java.util.List;

/**
 * Slope-based anomaly detector using a sliding window.
 *
 * For window of size W ending at index i:
 *   slope = (value[i] - value[i - W + 1]) / W
 *
 * An alert fires when |slope| >= threshold.
 * The default threshold is tuned for typical CMAPSS sensor ranges.
 */
public class SlopeDetector {

    public static final int    WINDOW_SIZE        = 10;
    public static final double DEFAULT_THRESHOLD  = 0.05; // tunable

    private final double threshold;
    private final int    windowSize;

    public SlopeDetector() {
        this(DEFAULT_THRESHOLD, WINDOW_SIZE);
    }

    public SlopeDetector(double threshold, int windowSize) {
        this.threshold  = threshold;
        this.windowSize = windowSize;
    }

    public double slope(double first, double last) {
        return (last - first) / windowSize;
    }

    public boolean isAlert(double first, double last) {
        return Math.abs(slope(first, last)) >= threshold;
    }

    /**
     * Returns the first cycle index (0-based) after baseline where
     * slope alert fires, or -1 if never detected.
     * Only checks from (baseline + windowSize) onward to have a full window.
     */
    public int firstDetectionIndex(List<EngineData> data, int sensorNum) {
        int start = Math.max(BaselineStats.BASELINE_CYCLES, windowSize - 1);
        for (int i = start; i < data.size(); i++) {
            double last  = data.get(i).getSensor(sensorNum);
            double first = data.get(i - windowSize + 1).getSensor(sensorNum);
            if (isAlert(first, last)) {
                return i;
            }
        }
        return -1;
    }

    public int firstDetectionCycle(List<EngineData> data, int sensorNum) {
        int idx = firstDetectionIndex(data, sensorNum);
        return idx >= 0 ? data.get(idx).cycle : -1;
    }

    /**
     * Computes slope values for all valid windows (for charting).
     * Indices 0..windowSize-2 are filled with 0.
     */
    public double[] allSlopes(List<EngineData> data, int sensorNum) {
        double[] slopes = new double[data.size()];
        for (int i = windowSize - 1; i < data.size(); i++) {
            double last  = data.get(i).getSensor(sensorNum);
            double first = data.get(i - windowSize + 1).getSensor(sensorNum);
            slopes[i] = slope(first, last);
        }
        return slopes;
    }
}
