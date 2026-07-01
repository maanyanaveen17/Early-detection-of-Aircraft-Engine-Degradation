package com.aircraft.analysis;

import java.util.List;

/**
 * Computes baseline statistics (mean, std) from the first N cycles of an engine's data.
 * Used to establish "normal" behavior before degradation.
 */
public class BaselineStats {

    public static final int BASELINE_CYCLES = 30;

    public final double mean;
    public final double std;

    public BaselineStats(double mean, double std) {
        this.mean = mean;
        this.std  = std;
    }

    /**
     * Computes baseline mean and std for the given sensor
     * using the first BASELINE_CYCLES readings.
     *
     * @param data      ordered list of EngineData for one engine
     * @param sensorNum 1-based sensor index (e.g., 7 or 11)
     */
    public static BaselineStats compute(List<EngineData> data, int sensorNum) {
        int n = Math.min(BASELINE_CYCLES, data.size());
        if (n == 0) return new BaselineStats(0, 1); // fallback

        // Mean
        double sum = 0;
        for (int i = 0; i < n; i++) {
            sum += data.get(i).getSensor(sensorNum);
        }
        double mean = sum / n;

        // Standard deviation (population)
        double sqSum = 0;
        for (int i = 0; i < n; i++) {
            double diff = data.get(i).getSensor(sensorNum) - mean;
            sqSum += diff * diff;
        }
        double std = Math.sqrt(sqSum / n);

        // Avoid division by zero in z-score later
        if (std < 1e-9) std = 1e-9;

        return new BaselineStats(mean, std);
    }
}
