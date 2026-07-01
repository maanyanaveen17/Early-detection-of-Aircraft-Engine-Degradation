package com.aircraft.analysis;

import java.util.List;

/**
 * Fusion detector: fires an alert only when BOTH
 * the Z-Score detector AND the Slope detector agree.
 *
 * This reduces false positives compared to using either detector alone.
 */
public class FusionDetector {

    private final ZScoreDetector zScoreDetector;
    private final SlopeDetector  slopeDetector;
    private final int            windowSize;

    public FusionDetector(ZScoreDetector zScoreDetector, SlopeDetector slopeDetector) {
        this.zScoreDetector = zScoreDetector;
        this.slopeDetector  = slopeDetector;
        this.windowSize     = SlopeDetector.WINDOW_SIZE;
    }

    /**
     * Returns true if both detectors agree at cycle index i.
     */
    public boolean isFusionAlert(List<EngineData> data, int index, int sensorNum) {
        if (index < windowSize - 1) return false;

        double value = data.get(index).getSensor(sensorNum);
        double first = data.get(index - windowSize + 1).getSensor(sensorNum);
        double last  = value;

        return zScoreDetector.isAlert(value) && slopeDetector.isAlert(first, last);
    }

    /**
     * Returns the first cycle index (0-based) after baseline where
     * BOTH detectors agree, or -1 if never detected.
     */
    public int firstDetectionIndex(List<EngineData> data, int sensorNum) {
        int start = Math.max(BaselineStats.BASELINE_CYCLES, windowSize - 1);
        for (int i = start; i < data.size(); i++) {
            if (isFusionAlert(data, i, sensorNum)) {
                return i;
            }
        }
        return -1;
    }

    public int firstDetectionCycle(List<EngineData> data, int sensorNum) {
        int idx = firstDetectionIndex(data, sensorNum);
        return idx >= 0 ? data.get(idx).cycle : -1;
    }
}
