package com.aircraft.analysis;

/**
 * Holds the analysis results for a single engine.
 */
public class EngineAnalysisResult {

    public final int engineId;
    public final int failureCycle;          // last recorded cycle = failure
    public final int zDetectionCycle;       // first Z-score alert cycle (-1 = not detected)
    public final int slopeDetectionCycle;   // first slope alert cycle  (-1 = not detected)
    public final int fusionDetectionCycle;  // first fusion alert cycle (-1 = not detected)

    public EngineAnalysisResult(int engineId,
                                int failureCycle,
                                int zDetectionCycle,
                                int slopeDetectionCycle,
                                int fusionDetectionCycle) {
        this.engineId             = engineId;
        this.failureCycle         = failureCycle;
        this.zDetectionCycle      = zDetectionCycle;
        this.slopeDetectionCycle  = slopeDetectionCycle;
        this.fusionDetectionCycle = fusionDetectionCycle;
    }

    /** Early warning margin for Z-Score detection. */
    public int zMargin() {
        return zDetectionCycle > 0 ? failureCycle - zDetectionCycle : -1;
    }

    /** Early warning margin for fusion detection. */
    public int fusionMargin() {
        return fusionDetectionCycle > 0 ? failureCycle - fusionDetectionCycle : -1;
    }

    public boolean zDetected()      { return zDetectionCycle      > 0; }
    public boolean slopeDetected()  { return slopeDetectionCycle  > 0; }
    public boolean fusionDetected() { return fusionDetectionCycle > 0; }

    @Override
    public String toString() {
        return String.format(
            "Engine %3d | Failure: %4d | Z: %4s (margin %4s) | Fusion: %4s (margin %4s)",
            engineId,
            failureCycle,
            zDetectionCycle      > 0 ? zDetectionCycle      : "N/A",
            zMargin()            >= 0 ? zMargin()            : "N/A",
            fusionDetectionCycle > 0 ? fusionDetectionCycle : "N/A",
            fusionMargin()       >= 0 ? fusionMargin()       : "N/A"
        );
    }
}
