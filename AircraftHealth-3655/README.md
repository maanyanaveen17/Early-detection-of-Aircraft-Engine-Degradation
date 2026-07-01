# ✈ Aircraft Health Monitoring System
**NASA CMAPSS | Engine Degradation Detection | JavaFX Dashboard**

---

## Project Structure

```
AircraftHealthMonitor/
├── pom.xml
├── data/                          ← Place train_FD001.txt here
├── src/main/java/com/aircraft/
│   ├── analysis/
│   │   ├── EngineData.java         Single cycle of sensor readings
│   │   ├── DataLoader.java         Parses CMAPSS .txt file
│   │   ├── BaselineStats.java      Mean/Std from first 30 cycles
│   │   ├── ZScoreDetector.java     z = |value - mean| / std
│   │   ├── SlopeDetector.java      Sliding window slope detection
│   │   ├── FusionDetector.java     Z-Score AND Slope combined
│   │   ├── EngineAnalyzer.java     Per-engine analysis pipeline
│   │   ├── EngineAnalysisResult.java Result data class
│   │   └── FleetAnalyzer.java      Multi-engine fleet statistics
│   ├── ui/
│   │   └── Dashboard.java          JavaFX dashboard
│   └── main/
│       ├── App.java                JavaFX entry point
│       └── FleetEvaluator.java     CLI fleet analysis script
└── src/main/resources/
    └── dashboard.css               Chart & UI styles
```

---

## Prerequisites

| Tool    | Version  | Download |
|---------|----------|----------|
| JDK     | 17+      | https://adoptium.net |
| Maven   | 3.8+     | https://maven.apache.org |
| JavaFX  | 21.0.2   | Auto-downloaded via Maven |

---

## Setup & Run

### 1. Get the Dataset
Download [train_FD001.txt](https://data.nasa.gov/Aeorspace/CMAPSS-Jet-Engine-Simulated-Data/ff5v-kuh6) from NASA.
Place it anywhere accessible — the UI lets you browse to it at runtime.

### 2. Build with Maven
```bash
cd AircraftHealthMonitor
mvn clean compile
```

### 3a. Run the JavaFX Dashboard (recommended)
```bash
mvn javafx:run
```
Or in VS Code: open the project, press **F5** → select "Launch Aircraft Health Monitor".

### 3b. Run CLI Fleet Evaluator
```bash
mvn exec:java \
  -Dexec.mainClass=com.aircraft.main.FleetEvaluator \
  -Dexec.args="path/to/train_FD001.txt"
```

---

## VS Code Setup (without Maven terminal)

1. Install extensions:
   - **Extension Pack for Java** (Microsoft)
   - **Maven for Java** (Microsoft)

2. Open the `AircraftHealthMonitor/` folder.

3. VS Code will auto-detect the Maven project. Wait for it to finish importing.

4. Run via:
   - **Run > Start Debugging** → picks up `.vscode/launch.json`
   - Or click the ▶ button next to `main()` in `App.java`

> **Note:** If JavaFX modules are not found, set `PATH_TO_FX` environment variable
> to your JavaFX SDK lib directory, or let Maven handle it automatically via `javafx-maven-plugin`.

---

## How It Works

### Detection Pipeline (per engine, per sensor)

```
Raw data  →  Baseline (cycles 1–30)  →  mean, std
                                         ↓
                               Z-Score = |value - mean| / std
                               Alert if Z ≥ 2.0

                               Slope = (last - first) / 10
                               Alert if |slope| ≥ 0.05

                               Fusion = Z-Alert AND Slope-Alert
```

### Key Metrics
| Metric            | Definition |
|-------------------|------------|
| Failure Cycle     | Last recorded cycle for the engine |
| Z Detection Cycle | First cycle where Z-Score ≥ 2.0 |
| Fusion Detection  | First cycle where both Z and Slope alert |
| Early Warning     | `failureCycle − detectionCycle` |

### Fleet Statistics
- **Detection Rate**: % of engines with fusion detection
- **Avg Early Warning**: Mean margin across detected engines
- **Std Early Warning**: Variability of margins

---

## Dashboard Features

- **Engine dropdown**: Select any engine (1–100)
- **Sensor dropdown**: Switch between sensors 1–21 (7 and 11 recommended)
- **Sensor chart**: Raw sensor values with baseline mean, Z-detection and fusion detection markers
- **Z-Score chart**: |Z-Score| over time with threshold line
- **Diagnostics panel**: Failure cycle, Z alert, fusion alert, early warning margin
- **Fleet bar**: Overall detection rate, average and std of early warning

---

## Recommended Sensors for FD001

| Sensor | Physical meaning               | Variation |
|--------|-------------------------------|-----------|
| 7      | Total pressure at HPC outlet   | Good      |
| 11     | Physical core speed (Nc)       | Good      |
| 12     | Health index proxy             | Moderate  |
| 15     | Bleed enthalpy                 | Moderate  |

---

## Tuning Parameters

Edit these constants to adjust sensitivity:

| File                    | Constant             | Default | Effect |
|-------------------------|----------------------|---------|--------|
| `BaselineStats.java`    | `BASELINE_CYCLES`    | 30      | Longer baseline = more stable mean |
| `ZScoreDetector.java`   | `DEFAULT_THRESHOLD`  | 2.0     | Lower = more sensitive |
| `SlopeDetector.java`    | `DEFAULT_THRESHOLD`  | 0.05    | Lower = more sensitive |
| `SlopeDetector.java`    | `WINDOW_SIZE`        | 10      | Larger = smoother slope |
