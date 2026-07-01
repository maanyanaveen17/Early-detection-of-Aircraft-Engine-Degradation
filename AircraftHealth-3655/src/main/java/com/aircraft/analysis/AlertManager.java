package com.aircraft.analysis;

import java.util.*;

/**
 * Scans ALL engines across ALL 21 sensors (or a specified set) and
 * collects every fusion and Z-score alert into a sorted list.
 *
 * This powers:
 *  - The "Scan All Sensors" popup in the dashboard
 *  - Per-engine cross-sensor reporting
 */
public class AlertManager {

    private final Map<Integer, List<EngineData>> engineMap;

    public AlertManager(Map<Integer, List<EngineData>> engineMap) {
        this.engineMap = engineMap;
    }

    /**
     * Scans a single engine across all 21 sensors and returns all fired alerts.
     * Alerts are sorted: Fusion first, then Z-Score; within each type by earlyWarning desc.
     */
    public List<AlertEntry> scanEngine(int engineId) {
        List<EngineData> data = engineMap.get(engineId);
        if (data == null || data.isEmpty()) return Collections.emptyList();

        List<AlertEntry> alerts = new ArrayList<>();
        int failureCycle = data.get(data.size() - 1).cycle;

        for (int sensor = 1; sensor <= 21; sensor++) {
            BaselineStats  baseline = BaselineStats.compute(data, sensor);
            ZScoreDetector zDet     = new ZScoreDetector(baseline);
            SlopeDetector  sDet     = new SlopeDetector();
            FusionDetector fDet     = new FusionDetector(zDet, sDet);

            int zCycle      = zDet.firstDetectionCycle(data, sensor);
            int fusionCycle = fDet.firstDetectionCycle(data, sensor);

            if (fusionCycle > 0) {
                alerts.add(new AlertEntry(engineId, sensor,
                    AlertEntry.AlertType.FUSION, fusionCycle, failureCycle));
            }
            if (zCycle > 0) {
                alerts.add(new AlertEntry(engineId, sensor,
                    AlertEntry.AlertType.Z_SCORE, zCycle, failureCycle));
            }
        }

        alerts.sort(Comparator
            .comparing((AlertEntry a) -> a.type)
            .thenComparingInt(a -> -a.earlyWarningCycles));

        return alerts;
    }

    /**
     * Scans a single engine for ONE specific sensor — used for per-sensor alerts.
     */
    public List<AlertEntry> scanEngineSensor(int engineId, int sensorNum) {
        List<EngineData> data = engineMap.get(engineId);
        if (data == null || data.isEmpty()) return Collections.emptyList();

        List<AlertEntry> alerts = new ArrayList<>();
        int failureCycle = data.get(data.size() - 1).cycle;

        BaselineStats  baseline = BaselineStats.compute(data, sensorNum);
        ZScoreDetector zDet     = new ZScoreDetector(baseline);
        SlopeDetector  sDet     = new SlopeDetector();
        FusionDetector fDet     = new FusionDetector(zDet, sDet);

        int zCycle      = zDet.firstDetectionCycle(data, sensorNum);
        int fusionCycle = fDet.firstDetectionCycle(data, sensorNum);

        if (fusionCycle > 0) {
            alerts.add(new AlertEntry(engineId, sensorNum,
                AlertEntry.AlertType.FUSION, fusionCycle, failureCycle));
        }
        if (zCycle > 0) {
            alerts.add(new AlertEntry(engineId, sensorNum,
                AlertEntry.AlertType.Z_SCORE, zCycle, failureCycle));
        }

        return alerts;
    }

    /**
     * Scans ALL engines across ALL 21 sensors.
     * Returns merged list sorted by engine, then alert type, then sensor.
     */
    public List<AlertEntry> scanAll() {
        List<AlertEntry> all = new ArrayList<>();
        for (int engineId : engineMap.keySet()) {
            all.addAll(scanEngine(engineId));
        }
        all.sort(Comparator
            .comparingInt((AlertEntry a) -> a.engineId)
            .thenComparing(a -> a.type)
            .thenComparingInt(a -> a.sensorNum));
        return all;
    }

    /**
     * Returns only the BEST alert per engine (earliest fusion detection across all sensors).
     * Useful for a concise "which engines are in danger" overview.
     */
    public List<AlertEntry> bestAlertPerEngine() {
        List<AlertEntry> result = new ArrayList<>();
        for (int engineId : engineMap.keySet()) {
            List<AlertEntry> engineAlerts = scanEngine(engineId);
            // Prefer fusion; within fusion pick highest earlyWarning
            engineAlerts.stream()
                .filter(a -> a.type == AlertEntry.AlertType.FUSION)
                .max(Comparator.comparingInt(a -> a.earlyWarningCycles))
                .ifPresent(result::add);
        }
        result.sort(Comparator.comparingInt(a -> a.engineId));
        return result;
    }
}
