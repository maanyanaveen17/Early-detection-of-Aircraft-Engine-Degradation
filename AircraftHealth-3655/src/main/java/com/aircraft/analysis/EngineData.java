package com.aircraft.analysis;

/**
 * Represents one cycle of sensor readings for a single engine.
 * CMAPSS columns: engine_id, cycle, op1, op2, op3, s1..s21
 */
public class EngineData {

    public final int engineId;
    public final int cycle;
    public final double[] sensors; // all 21 sensor values

    public EngineData(int engineId, int cycle, double[] sensors) {
        this.engineId = engineId;
        this.cycle = cycle;
        this.sensors = sensors;
    }

    /**
     * Returns sensor value by 1-based index (e.g., sensor 7 = index 7).
     */
    public double getSensor(int sensorNum) {
        if (sensorNum < 1 || sensorNum > sensors.length) {
            throw new IllegalArgumentException("Sensor index out of range: " + sensorNum);
        }
        return sensors[sensorNum - 1];
    }
}
