package com.aircraft.analysis;

/**
 * Represents a single degradation alert fired for a specific engine and sensor.
 */
public class AlertEntry {

    public enum AlertType {
        Z_SCORE("Z-Score"),
        FUSION("Fusion (Z + Slope)");

        public final String label;
        AlertType(String label) { this.label = label; }
    }

    public final int       engineId;
    public final int       sensorNum;
    public final AlertType type;
    public final int       detectionCycle;
    public final int       failureCycle;
    public final int       earlyWarningCycles;

    public AlertEntry(int engineId, int sensorNum, AlertType type,
                      int detectionCycle, int failureCycle) {
        this.engineId           = engineId;
        this.sensorNum          = sensorNum;
        this.type               = type;
        this.detectionCycle     = detectionCycle;
        this.failureCycle       = failureCycle;
        this.earlyWarningCycles = failureCycle - detectionCycle;
    }

    @Override
    public String toString() {
        return String.format("Engine %3d | Sensor %2d | %-22s | Detected @ cycle %4d | Failure @ %4d | Warning: %4d cycles",
            engineId, sensorNum, type.label, detectionCycle, failureCycle, earlyWarningCycles);
    }
}
