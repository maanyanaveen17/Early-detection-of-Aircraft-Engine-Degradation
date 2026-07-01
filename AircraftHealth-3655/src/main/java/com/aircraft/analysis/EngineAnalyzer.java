package com.aircraft.analysis;

import java.util.List;

/**
 * Runs the full detection pipeline for a single engine and a given sensor.
 * 1. Compute baseline stats
 * 2. Run Z-Score detector
 * 3. Run Slope detector
 * 4. Run Fusion detector
 * 5. Return EngineAnalysisResult
 */
public class EngineAnalyzer {

    private final int sensorNum;

    /** Default: use sensor 7 as primary signal */
    public EngineAnalyzer() {
        this(7);
    }

    public EngineAnalyzer(int sensorNum) {
        this.sensorNum = sensorNum;
    }

    public int getSensorNum() {
        return sensorNum;
    }

    public EngineAnalysisResult analyze(int engineId, List<EngineData> data) {
        if (data == null || data.isEmpty()) {
            return new EngineAnalysisResult(engineId, -1, -1, -1, -1);
        }

        int failureCycle = data.get(data.size() - 1).cycle;

        BaselineStats baseline = BaselineStats.compute(data, sensorNum);
        ZScoreDetector  zDet   = new ZScoreDetector(baseline);
        SlopeDetector   sDet   = new SlopeDetector();
        FusionDetector  fDet   = new FusionDetector(zDet, sDet);

        int zCycle      = zDet.firstDetectionCycle(data, sensorNum);
        int slopeCycle  = sDet.firstDetectionCycle(data, sensorNum);
        int fusionCycle = fDet.firstDetectionCycle(data, sensorNum);

        return new EngineAnalysisResult(engineId, failureCycle, zCycle, slopeCycle, fusionCycle);
    }
}
