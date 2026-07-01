package com.aircraft.ui;

import com.aircraft.analysis.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.*;

import java.io.File;
import java.util.*;

/**
 * Aircraft Health Monitor Dashboard — JavaFX
 *
 * Changes in this version:
 *  1. Any sensor 1–21 is fully analysed (not just 7/11).
 *  2. Alert popup fires when degradation is detected for the selected engine+sensor.
 *  3. "Scan All Sensors" fleet-wide button shows every engine+sensor combination
 *     that triggered an alert, in a sortable table.
 *  4. Double-clicking a row in the scan table jumps to that engine+sensor.
 */
public class Dashboard extends Application {

    // ── Palette ──────────────────────────────────────────────────────
    private static final String BG_DARK      = "#0a0e1a";
    private static final String BG_CARD      = "#0f1525";
    private static final String BG_PANEL     = "#141c2e";
    private static final String ACCENT_AMBER = "#f0a500";
    private static final String ACCENT_CYAN  = "#00d4ff";
    private static final String ACCENT_RED   = "#ff4757";
    private static final String ACCENT_GREEN = "#2ed573";
    private static final String TEXT_PRIMARY = "#e8eaf0";
    private static final String TEXT_MUTED   = "#6b7894";
    private static final String BORDER       = "#1e2a42";

    // ── State ────────────────────────────────────────────────────────
    private Map<Integer, List<EngineData>> engineMap;
    private int currentSensor    = 7;
    // Track last engine+sensor combo that showed an alert popup (avoid re-firing)
    private int lastAlertedEngine = -1;
    private int lastAlertedSensor = -1;

    // ── UI nodes ─────────────────────────────────────────────────────
    private ComboBox<Integer>         engineSelector;
    private ComboBox<Integer>         sensorSelector;
    private LineChart<Number, Number> sensorChart;
    private LineChart<Number, Number> zScoreChart;
    private NumberAxis                zScoreYAxis;
    private Label  lblFailure, lblZDetect, lblFusion, lblMargin;
    private Label  lblFleetRate, lblFleetAvg, lblFleetStd;
    private Label  statusLabel;
    private ProgressBar fleetRateBar;
    private Stage  primaryStage;

    // ─────────────────────────────────────────────────────────────────
    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        stage.setTitle("✈  Aircraft Health Monitor — NASA CMAPSS");

        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: " + BG_DARK + ";");
        root.setTop(buildTopBar(stage));
        root.setLeft(buildSidePanel());
        root.setCenter(buildChartArea());
        root.setBottom(buildFleetBar());

        Scene scene = new Scene(root, 1300, 820);
        scene.getStylesheets().add(
            getClass().getResource("/dashboard.css") != null
                ? getClass().getResource("/dashboard.css").toExternalForm() : "");
        stage.setScene(scene);
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        stage.show();
    }

    // ── Top Bar ──────────────────────────────────────────────────────
    private HBox buildTopBar(Stage stage) {
        HBox bar = new HBox(16);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(14, 24, 14, 24));
        bar.setStyle("-fx-background-color: " + BG_PANEL
            + "; -fx-border-color: " + BORDER + "; -fx-border-width: 0 0 1 0;");

        Label logo = new Label("✈");
        logo.setStyle("-fx-font-size: 22px; -fx-text-fill: " + ACCENT_AMBER + ";");

        Label title = new Label("AIRCRAFT HEALTH MONITOR");
        title.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: "
            + TEXT_PRIMARY + "; -fx-font-family: 'Courier New';");
        Label sub = new Label("NASA CMAPSS | Degradation Analysis");
        sub.setStyle("-fx-font-size: 11px; -fx-text-fill: " + TEXT_MUTED + ";");
        VBox titles = new VBox(2, title, sub);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button scanBtn = styledButton("🔍  Scan All Sensors", ACCENT_CYAN);
        scanBtn.setOnAction(e -> showFleetAlertScan());

        Button loadBtn = styledButton("📂  Load Dataset", ACCENT_AMBER);
        loadBtn.setOnAction(e -> loadDataset(stage));

        statusLabel = new Label("No dataset loaded");
        statusLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: " + TEXT_MUTED
            + "; -fx-font-family: 'Courier New';");

        bar.getChildren().addAll(logo, titles, spacer, statusLabel, scanBtn, loadBtn);
        return bar;
    }

    // ── Side Panel ───────────────────────────────────────────────────
    private VBox buildSidePanel() {
        VBox panel = new VBox(20);
        panel.setPadding(new Insets(20, 16, 20, 16));
        panel.setPrefWidth(235);
        panel.setStyle("-fx-background-color: " + BG_PANEL
            + "; -fx-border-color: " + BORDER + "; -fx-border-width: 0 1 0 0;");

        engineSelector = new ComboBox<>();
        engineSelector.setPromptText("Select Engine");
        styleComboBox(engineSelector);
        engineSelector.setMaxWidth(Double.MAX_VALUE);
        engineSelector.setOnAction(e -> {
            lastAlertedEngine = -1;
            updateCharts();
        });

        sensorSelector = new ComboBox<>(FXCollections.observableArrayList(
            1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19,20,21));
        sensorSelector.setValue(7);
        styleComboBox(sensorSelector);
        sensorSelector.setMaxWidth(Double.MAX_VALUE);
        sensorSelector.setOnAction(e -> {
            if (sensorSelector.getValue() != null) {
                currentSensor = sensorSelector.getValue();
                lastAlertedSensor = -1;
                updateCharts();
            }
        });

        lblFailure = statCard("FAILURE CYCLE",  "—", ACCENT_RED);
        lblZDetect = statCard("Z-SCORE ALERT",  "—", ACCENT_AMBER);
        lblFusion  = statCard("FUSION ALERT",   "—", ACCENT_CYAN);
        lblMargin  = statCard("EARLY WARNING",  "—", ACCENT_GREEN);
        VBox statsPanel = new VBox(8, lblFailure, lblZDetect, lblFusion, lblMargin);

        Label threshInfo = new Label(
            "Z threshold  : ±2.0σ\n"
            + "Slope window : 10 cycles\n"
            + "Baseline     : first 30 cycles\n"
            + "Sensors      : 1 – 21 (all)");
        threshInfo.setStyle("-fx-font-size: 10.5px; -fx-text-fill: " + TEXT_MUTED
            + "; -fx-font-family: 'Courier New'; -fx-line-spacing: 3;");
        threshInfo.setWrapText(true);

        panel.getChildren().addAll(
            sectionLabel("ENGINE SELECTION"), engineSelector,
            new Separator(),
            sectionLabel("SENSOR"), sensorSelector,
            new Separator(),
            sectionLabel("ENGINE DIAGNOSTICS"), statsPanel,
            new Separator(),
            sectionLabel("CONFIG"), threshInfo
        );
        return panel;
    }

    // ── Chart Area ───────────────────────────────────────────────────
    private VBox buildChartArea() {
        VBox area = new VBox(12);
        area.setPadding(new Insets(16, 16, 0, 16));
        area.setStyle("-fx-background-color: " + BG_DARK + ";");

        NumberAxis xa1 = new NumberAxis(), ya1 = new NumberAxis();
        xa1.setLabel("Cycle"); ya1.setLabel("Sensor Value");
        styleAxis(xa1); styleAxis(ya1);
        sensorChart = new LineChart<>(xa1, ya1);
        sensorChart.setTitle("Sensor Reading vs Cycle");
        sensorChart.setAnimated(false);
        sensorChart.setCreateSymbols(false);
        styleChart(sensorChart);
        VBox.setVgrow(sensorChart, Priority.ALWAYS);

        NumberAxis xa2 = new NumberAxis();
        zScoreYAxis = new NumberAxis();
        xa2.setLabel("Cycle"); zScoreYAxis.setLabel("|Z-Score|");
        styleAxis(xa2); styleAxis(zScoreYAxis);
        zScoreChart = new LineChart<>(xa2, zScoreYAxis);
        zScoreChart.setTitle("|Z-Score| vs Cycle");
        zScoreChart.setAnimated(false);
        zScoreChart.setCreateSymbols(false);
        styleChart(zScoreChart);
        VBox.setVgrow(zScoreChart, Priority.ALWAYS);

        area.getChildren().addAll(sensorChart, zScoreChart);
        return area;
    }

    // ── Fleet Bar ────────────────────────────────────────────────────
    private HBox buildFleetBar() {
        HBox bar = new HBox(32);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(12, 24, 12, 24));
        bar.setStyle("-fx-background-color: " + BG_PANEL
            + "; -fx-border-color: " + BORDER + "; -fx-border-width: 1 0 0 0;");

        Label fl = new Label("FLEET ANALYSIS");
        fl.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-text-fill: "
            + ACCENT_AMBER + "; -fx-font-family: 'Courier New';");

        lblFleetRate = fleetStat("Detection Rate", "—");
        lblFleetAvg  = fleetStat("Avg Warning",    "—");
        lblFleetStd  = fleetStat("Std Warning",    "—");

        fleetRateBar = new ProgressBar(0);
        fleetRateBar.setPrefWidth(160);
        fleetRateBar.setPrefHeight(8);
        fleetRateBar.setStyle("-fx-accent: " + ACCENT_GREEN + "; -fx-background-color: " + BORDER + ";");

        bar.getChildren().addAll(fl, new VBox(4, lblFleetRate, fleetRateBar), lblFleetAvg, lblFleetStd);
        return bar;
    }

    // ── Load Dataset ─────────────────────────────────────────────────
    private void loadDataset(Stage stage) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Open CMAPSS Dataset");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text Files (*.txt)", "*.txt"));
        File file = fc.showOpenDialog(stage);
        if (file == null) return;

        statusLabel.setText("Loading…");
        try {
            engineMap = DataLoader.loadAll(file.getAbsolutePath());
            List<Integer> ids = new ArrayList<>(engineMap.keySet());
            engineSelector.setItems(FXCollections.observableArrayList(ids));
            if (!ids.isEmpty()) engineSelector.setValue(ids.get(0));

            FleetAnalyzer fleet = new FleetAnalyzer(engineMap, 7);
            List<EngineAnalysisResult> all = fleet.analyzeAll();
            FleetAnalyzer.FleetStats stats = FleetAnalyzer.computeStats(all);
            lblFleetRate.setText(String.format("Detection Rate   %.1f%%", stats.detectionRatePct));
            lblFleetAvg.setText(String.format("Avg Warning   %.1f cycles", stats.avgEarlyWarning));
            lblFleetStd.setText(String.format("Std Warning   %.1f cycles", stats.stdEarlyWarning));
            fleetRateBar.setProgress(stats.detectionRatePct / 100.0);

            statusLabel.setText(String.format("Loaded: %d engines | %s", engineMap.size(), file.getName()));
            statusLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: " + ACCENT_GREEN
                + "; -fx-font-family: 'Courier New';");

            lastAlertedEngine = -1;
            lastAlertedSensor = -1;
            updateCharts();

        } catch (Exception ex) {
            statusLabel.setText("Error: " + ex.getMessage());
            statusLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: " + ACCENT_RED
                + "; -fx-font-family: 'Courier New';");
        }
    }

    // ── Update Charts — works for every sensor 1–21 ──────────────────
    private void updateCharts() {
        if (engineMap == null || engineSelector.getValue() == null) return;

        int engineId = engineSelector.getValue();
        List<EngineData> data = engineMap.get(engineId);
        if (data == null || data.isEmpty()) return;

        currentSensor = sensorSelector.getValue() != null ? sensorSelector.getValue() : 7;

        // Run the full detection pipeline for the selected sensor
        BaselineStats  baseline = BaselineStats.compute(data, currentSensor);
        ZScoreDetector zDet     = new ZScoreDetector(baseline);
        SlopeDetector  sDet     = new SlopeDetector();
        FusionDetector fDet     = new FusionDetector(zDet, sDet);

        int failureCycle = data.get(data.size() - 1).cycle;
        int zCycle       = zDet.firstDetectionCycle(data, currentSensor);
        int fusionCycle  = fDet.firstDetectionCycle(data, currentSensor);
        int lastCycle    = failureCycle;

        // ── Sensor chart ──────────────────────────────────────────────
        sensorChart.getData().clear();
        sensorChart.setTitle("Sensor " + currentSensor + "  —  Engine " + engineId);

        XYChart.Series<Number, Number> sensorSeries = new XYChart.Series<>();
        sensorSeries.setName("Sensor " + currentSensor);
        for (EngineData d : data)
            sensorSeries.getData().add(new XYChart.Data<>(d.cycle, d.getSensor(currentSensor)));

        XYChart.Series<Number, Number> baselineSeries = new XYChart.Series<>();
        baselineSeries.setName("Baseline mean");
        baselineSeries.getData().add(new XYChart.Data<>(data.get(0).cycle, baseline.mean));
        baselineSeries.getData().add(new XYChart.Data<>(lastCycle, baseline.mean));

        sensorChart.getData().addAll(sensorSeries, baselineSeries);

        if (zCycle      > 0) addVerticalMarker(sensorChart, data, zCycle,      "Z-Alert", ACCENT_AMBER);
        if (fusionCycle > 0) addVerticalMarker(sensorChart, data, fusionCycle, "Fusion",  ACCENT_CYAN);
        addVerticalMarker(sensorChart, data, failureCycle, "Failure", ACCENT_RED);

        final XYChart.Series<Number, Number> ss = sensorSeries;
        final XYChart.Series<Number, Number> bs = baselineSeries;
        Platform.runLater(() -> {
            if (ss.getNode() != null)
                ss.getNode().setStyle("-fx-stroke: " + ACCENT_CYAN + "; -fx-stroke-width: 2px;");
            if (bs.getNode() != null)
                bs.getNode().setStyle("-fx-stroke: " + ACCENT_AMBER
                    + "; -fx-stroke-width: 1.5px; -fx-stroke-dash-array: 6 4;");
            for (int idx = 2; idx < sensorChart.getData().size(); idx++) {
                XYChart.Series<Number, Number> m = sensorChart.getData().get(idx);
                String name = m.getName();
                String col = name.startsWith("Z") ? ACCENT_AMBER
                           : name.startsWith("F") ? ACCENT_CYAN : ACCENT_RED;
                if (m.getNode() != null)
                    m.getNode().setStyle("-fx-stroke: " + col
                        + "; -fx-stroke-width: 2px; -fx-stroke-dash-array: 5 3;");
            }
        });

        // ── Z-Score chart ─────────────────────────────────────────────
        zScoreChart.getData().clear();
        zScoreChart.setTitle("|Z-Score|  —  Sensor " + currentSensor + "  —  Engine " + engineId);
        zScoreYAxis.setAutoRanging(true);

        double[] zScores = zDet.allZScores(data, currentSensor);
        double maxZ = Arrays.stream(zScores).max().orElse(0);
        double yUpper = Math.max(maxZ * 1.1, 4.0);

        XYChart.Series<Number, Number> zSeries = new XYChart.Series<>();
        zSeries.setName("|Z-Score|");
        for (int i = 0; i < data.size(); i++)
            zSeries.getData().add(new XYChart.Data<>(data.get(i).cycle, zScores[i]));

        XYChart.Series<Number, Number> threshSeries = new XYChart.Series<>();
        threshSeries.setName("Threshold 2.0σ");
        threshSeries.getData().add(new XYChart.Data<>(data.get(0).cycle, ZScoreDetector.DEFAULT_THRESHOLD));
        threshSeries.getData().add(new XYChart.Data<>(lastCycle,         ZScoreDetector.DEFAULT_THRESHOLD));

        zScoreChart.getData().addAll(zSeries, threshSeries);

        Platform.runLater(() -> {
            zScoreYAxis.setAutoRanging(false);
            zScoreYAxis.setLowerBound(0);
            zScoreYAxis.setUpperBound(yUpper);
            zScoreYAxis.setTickUnit(Math.max(0.5, Math.floor(yUpper / 8.0)));
            if (zSeries.getNode() != null)
                zSeries.getNode().setStyle("-fx-stroke: " + ACCENT_AMBER + "; -fx-stroke-width: 2px;");
            if (threshSeries.getNode() != null)
                threshSeries.getNode().setStyle(
                    "-fx-stroke: #ff2244; -fx-stroke-width: 3.5px;"
                    + " -fx-effect: dropshadow(gaussian, #ff224488, 6, 0.6, 0, 0);");
        });

        // ── Stat cards ────────────────────────────────────────────────
        updateStatLabel(lblFailure, "FAILURE CYCLE",
            String.valueOf(failureCycle), ACCENT_RED);
        updateStatLabel(lblZDetect, "Z-SCORE ALERT",
            zCycle > 0 ? "Cycle " + zCycle : "Not Detected", ACCENT_AMBER);
        updateStatLabel(lblFusion, "FUSION ALERT",
            fusionCycle > 0 ? "Cycle " + fusionCycle : "Not Detected", ACCENT_CYAN);
        int margin = fusionCycle > 0 ? failureCycle - fusionCycle : -1;
        updateStatLabel(lblMargin, "EARLY WARNING",
            margin >= 0 ? margin + " cycles" : "N/A", ACCENT_GREEN);

        // ── Alert popup — fires once per unique engine+sensor combination ──
        boolean alreadyAlerted =
            (engineId == lastAlertedEngine && currentSensor == lastAlertedSensor);
        if (!alreadyAlerted && (zCycle > 0 || fusionCycle > 0)) {
            lastAlertedEngine = engineId;
            lastAlertedSensor = currentSensor;
            final int ze = zCycle, fe = fusionCycle, fc2 = failureCycle;
            Platform.runLater(() ->
                showAlertPopup(engineId, currentSensor, ze, fe, fc2));
        }
    }

    // ── Per-sensor alert popup ────────────────────────────────────────
    private void showAlertPopup(int engineId, int sensorNum,
                                int zCycle, int fusionCycle, int failureCycle) {
        Stage popup = new Stage();
        popup.initOwner(primaryStage);
        popup.initModality(Modality.APPLICATION_MODAL);
        popup.initStyle(StageStyle.UNDECORATED);

        VBox root = new VBox(0);
        root.setStyle("-fx-background-color: " + BG_DARK
            + "; -fx-border-color: " + ACCENT_RED + "; -fx-border-width: 2;");

        // Title bar
        HBox titleBar = new HBox();
        titleBar.setPadding(new Insets(12, 16, 12, 16));
        titleBar.setAlignment(Pos.CENTER_LEFT);
        titleBar.setStyle("-fx-background-color: " + ACCENT_RED + "22;");
        Label icon    = new Label("⚠  DEGRADATION ALERT DETECTED");
        icon.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: "
            + ACCENT_RED + "; -fx-font-family: 'Courier New';");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        Button closeX = plainCloseBtn(popup);
        titleBar.getChildren().addAll(icon, sp, closeX);

        // Info grid
        GridPane grid = new GridPane();
        grid.setPadding(new Insets(20, 28, 12, 28));
        grid.setHgap(36); grid.setVgap(14);

        addInfoRow(grid, 0, "ENGINE",        "Engine " + engineId,        ACCENT_CYAN);
        addInfoRow(grid, 1, "SENSOR",        "Sensor " + sensorNum,       ACCENT_CYAN);
        addInfoRow(grid, 2, "FAILURE CYCLE", String.valueOf(failureCycle), ACCENT_RED);
        addInfoRow(grid, 3, "Z-SCORE ALERT",
            zCycle > 0 ? "Cycle " + zCycle : "Not triggered", ACCENT_AMBER);
        addInfoRow(grid, 4, "FUSION ALERT",
            fusionCycle > 0 ? "Cycle " + fusionCycle : "Not triggered", ACCENT_CYAN);

        int bestMargin = fusionCycle > 0 ? failureCycle - fusionCycle
                       : zCycle     > 0 ? failureCycle - zCycle : -1;
        addInfoRow(grid, 5, "EARLY WARNING",
            bestMargin >= 0 ? bestMargin + " cycles before failure" : "N/A", ACCENT_GREEN);

        // Severity banner
        String severity; String sevColor;
        if (fusionCycle > 0 && bestMargin > 50) {
            severity = "LOW RISK — Detected well in advance";    sevColor = ACCENT_GREEN;
        } else if (fusionCycle > 0 && bestMargin > 20) {
            severity = "MEDIUM RISK — Monitor closely";           sevColor = ACCENT_AMBER;
        } else if (fusionCycle > 0) {
            severity = "HIGH RISK — Very little warning time";    sevColor = ACCENT_RED;
        } else {
            severity = "Z-SCORE ONLY — Slope not confirmed yet";  sevColor = ACCENT_AMBER;
        }
        Label sevLbl = new Label("  " + severity);
        sevLbl.setMaxWidth(Double.MAX_VALUE);
        sevLbl.setPadding(new Insets(10, 28, 10, 28));
        sevLbl.setStyle("-fx-background-color: " + sevColor + "22; -fx-text-fill: "
            + sevColor + "; -fx-font-family: 'Courier New';"
            + "-fx-font-size: 12px; -fx-font-weight: bold;");

        // Action bar
        HBox actions = new HBox(12);
        actions.setPadding(new Insets(16, 24, 20, 24));
        actions.setAlignment(Pos.CENTER_RIGHT);

        Button scanEngBtn = styledButton("🔍 Scan All Sensors for This Engine", ACCENT_CYAN);
        scanEngBtn.setOnAction(e -> { popup.close(); showEngineAlertDetail(engineId); });

        Button okBtn = styledButton("OK", ACCENT_AMBER);
        okBtn.setOnAction(e -> popup.close());

        actions.getChildren().addAll(scanEngBtn, okBtn);
        root.getChildren().addAll(titleBar, grid, sevLbl, actions);

        Scene scene = new Scene(root, 540, 400);
        scene.getStylesheets().add(
            getClass().getResource("/dashboard.css") != null
                ? getClass().getResource("/dashboard.css").toExternalForm() : "");
        popup.setScene(scene);
        popup.setResizable(false);
        popup.show();
        popup.setX(primaryStage.getX() + (primaryStage.getWidth()  - 540) / 2);
        popup.setY(primaryStage.getY() + (primaryStage.getHeight() - 400) / 2);
    }

    // ── Per-engine cross-sensor alert detail ─────────────────────────
    private void showEngineAlertDetail(int engineId) {
        AlertManager mgr    = new AlertManager(engineMap);
        List<AlertEntry> alerts = mgr.scanEngine(engineId);

        Stage popup = new Stage();
        popup.initOwner(primaryStage);
        popup.initModality(Modality.APPLICATION_MODAL);
        popup.setTitle("Engine " + engineId + " — All-Sensor Scan");

        VBox root = new VBox(0);
        root.setStyle("-fx-background-color: " + BG_DARK
            + "; -fx-border-color: " + ACCENT_CYAN + "; -fx-border-width: 2;");

        HBox titleBar = new HBox(8);
        titleBar.setPadding(new Insets(12, 16, 12, 16));
        titleBar.setAlignment(Pos.CENTER_LEFT);
        titleBar.setStyle("-fx-background-color: " + ACCENT_CYAN + "18;");
        Label t = new Label("ENGINE " + engineId + "  —  ALL-SENSOR ALERT SCAN");
        t.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: "
            + ACCENT_CYAN + "; -fx-font-family: 'Courier New';");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        titleBar.getChildren().addAll(t, sp, plainCloseBtn(popup));

        long fusionCount = alerts.stream()
            .filter(a -> a.type == AlertEntry.AlertType.FUSION).count();
        long sensorCount = alerts.stream()
            .mapToInt(a -> a.sensorNum).distinct().count();

        Label summary = new Label(String.format(
            "  %d fusion alerts  |  %d total alerts  |  across %d sensors   "
            + "(double-click row to view in chart)",
            fusionCount, alerts.size(), sensorCount));
        summary.setStyle("-fx-font-size: 11px; -fx-text-fill: " + TEXT_MUTED
            + "; -fx-font-family: 'Courier New'; -fx-padding: 8 16 6 16;");

        TableView<AlertEntry> table = buildAlertTable(alerts);
        table.setPrefHeight(380);
        VBox.setVgrow(table, Priority.ALWAYS);

        Button close = styledButton("Close", ACCENT_AMBER);
        close.setOnAction(e -> popup.close());
        HBox footer = new HBox(close);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.setPadding(new Insets(10, 16, 14, 16));

        root.getChildren().addAll(titleBar, summary, table, footer);

        Scene scene = new Scene(root, 780, 520);
        scene.getStylesheets().add(
            getClass().getResource("/dashboard.css") != null
                ? getClass().getResource("/dashboard.css").toExternalForm() : "");
        popup.setScene(scene);
        popup.show();
        popup.setX(primaryStage.getX() + (primaryStage.getWidth()  - 780) / 2);
        popup.setY(primaryStage.getY() + (primaryStage.getHeight() - 520) / 2);
    }

    // ── Fleet-wide alert scan (all engines × all sensors) ────────────
    private void showFleetAlertScan() {
        if (engineMap == null) {
            Alert a = new Alert(Alert.AlertType.INFORMATION,
                "Please load a dataset first.", ButtonType.OK);
            a.showAndWait();
            return;
        }

        Stage popup = new Stage();
        popup.initOwner(primaryStage);
        popup.initModality(Modality.APPLICATION_MODAL);
        popup.setTitle("Fleet-Wide Alert Scan");

        VBox root = new VBox(0);
        root.setStyle("-fx-background-color: " + BG_DARK
            + "; -fx-border-color: " + ACCENT_CYAN + "; -fx-border-width: 2;");

        HBox titleBar = new HBox(8);
        titleBar.setPadding(new Insets(12, 16, 12, 16));
        titleBar.setAlignment(Pos.CENTER_LEFT);
        titleBar.setStyle("-fx-background-color: " + ACCENT_CYAN + "18;");
        Label t = new Label("🔍  FLEET-WIDE ALERT SCAN  —  ALL ENGINES × ALL 21 SENSORS");
        t.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: "
            + ACCENT_CYAN + "; -fx-font-family: 'Courier New';");
        Region sp = new Region(); HBox.setHgrow(sp, Priority.ALWAYS);
        titleBar.getChildren().addAll(t, sp, plainCloseBtn(popup));

        ProgressBar progress = new ProgressBar(-1);
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setStyle("-fx-accent: " + ACCENT_CYAN + ";");

        Label scanning = new Label("  Scanning all engines and sensors, please wait…");
        scanning.setStyle("-fx-font-size: 12px; -fx-text-fill: " + ACCENT_AMBER
            + "; -fx-padding: 14; -fx-font-family: 'Courier New';");

        root.getChildren().addAll(titleBar, progress, scanning);

        Scene scene = new Scene(root, 940, 600);
        scene.getStylesheets().add(
            getClass().getResource("/dashboard.css") != null
                ? getClass().getResource("/dashboard.css").toExternalForm() : "");
        popup.setScene(scene);
        popup.show();
        popup.setX(primaryStage.getX() + (primaryStage.getWidth()  - 940) / 2);
        popup.setY(primaryStage.getY() + (primaryStage.getHeight() - 600) / 2);

        // Background scan thread
        new Thread(() -> {
            AlertManager mgr = new AlertManager(engineMap);
            List<AlertEntry> all = mgr.scanAll();

            long fusionCount = all.stream()
                .filter(a -> a.type == AlertEntry.AlertType.FUSION).count();
            long enginesWithFusion = all.stream()
                .filter(a -> a.type == AlertEntry.AlertType.FUSION)
                .mapToInt(a -> a.engineId).distinct().count();

            Platform.runLater(() -> {
                root.getChildren().remove(progress);
                root.getChildren().remove(scanning);

                Label summary = new Label(String.format(
                    "  Total alerts: %d  |  Fusion alerts: %d  |  "
                    + "Engines with fusion: %d / %d  |  "
                    + "Double-click a row to jump to that engine+sensor",
                    all.size(), fusionCount, enginesWithFusion, engineMap.size()));
                summary.setStyle("-fx-font-size: 11px; -fx-text-fill: " + TEXT_MUTED
                    + "; -fx-font-family: 'Courier New'; -fx-padding: 8 16 6 16;");

                TableView<AlertEntry> table = buildAlertTable(all);
                VBox.setVgrow(table, Priority.ALWAYS);

                Button close = styledButton("Close", ACCENT_AMBER);
                close.setOnAction(e -> popup.close());
                HBox footer = new HBox(close);
                footer.setAlignment(Pos.CENTER_RIGHT);
                footer.setPadding(new Insets(8, 16, 14, 16));

                root.getChildren().addAll(summary, table, footer);
            });
        }, "fleet-alert-scan").start();
    }

    // ── Reusable alert table ─────────────────────────────────────────
    @SuppressWarnings("unchecked")
    private TableView<AlertEntry> buildAlertTable(List<AlertEntry> alerts) {
        TableView<AlertEntry> table = new TableView<>(
            FXCollections.observableArrayList(alerts));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        styleTable(table);

        TableColumn<AlertEntry, String> colEngine = col("Engine", 70);
        colEngine.setCellValueFactory(d ->
            new SimpleStringProperty("Engine " + d.getValue().engineId));

        TableColumn<AlertEntry, String> colSensor = col("Sensor", 70);
        colSensor.setCellValueFactory(d ->
            new SimpleStringProperty("Sensor " + d.getValue().sensorNum));

        TableColumn<AlertEntry, String> colType = col("Alert Type", 170);
        colType.setCellValueFactory(d ->
            new SimpleStringProperty(d.getValue().type.label));
        colType.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                setText(item);
                String color = item.contains("Fusion") ? ACCENT_CYAN : ACCENT_AMBER;
                setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;"
                    + "-fx-font-family: 'Courier New'; -fx-font-size: 11px;");
            }
        });

        TableColumn<AlertEntry, String> colDetect = col("Detected Cycle", 120);
        colDetect.setCellValueFactory(d ->
            new SimpleStringProperty(String.valueOf(d.getValue().detectionCycle)));

        TableColumn<AlertEntry, String> colFail = col("Failure Cycle", 110);
        colFail.setCellValueFactory(d ->
            new SimpleStringProperty(String.valueOf(d.getValue().failureCycle)));

        TableColumn<AlertEntry, String> colMargin = col("Warning (cycles)", 140);
        colMargin.setCellValueFactory(d ->
            new SimpleStringProperty(String.valueOf(d.getValue().earlyWarningCycles)));
        colMargin.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); return; }
                setText(item);
                int val = Integer.parseInt(item);
                String color = val > 50 ? ACCENT_GREEN : val > 20 ? ACCENT_AMBER : ACCENT_RED;
                setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;"
                    + "-fx-font-family: 'Courier New'; -fx-font-size: 11px;");
            }
        });

        table.getColumns().addAll(colEngine, colSensor, colType, colDetect, colFail, colMargin);

        // Double-click: jump to that engine+sensor in main dashboard
        table.setRowFactory(tv -> {
            TableRow<AlertEntry> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    AlertEntry entry = row.getItem();
                    // Close any open popups by jumping through selectors
                    engineSelector.setValue(entry.engineId);
                    sensorSelector.setValue(entry.sensorNum);
                    currentSensor = entry.sensorNum;
                    lastAlertedEngine = entry.engineId;  // suppress re-alert on navigation
                    lastAlertedSensor = entry.sensorNum;
                    updateCharts();
                    // Close the popup window that contains this table
                    Node n = row.getScene().getRoot();
                    if (n.getScene() != null && n.getScene().getWindow() != null)
                        ((Stage) n.getScene().getWindow()).close();
                }
            });
            return row;
        });
        return table;
    }

    // ── Vertical marker on chart ──────────────────────────────────────
    private void addVerticalMarker(LineChart<Number, Number> chart,
                                   List<EngineData> data, int cycle,
                                   String label, String color) {
        XYChart.Series<Number, Number> marker = new XYChart.Series<>();
        marker.setName(label + " @ " + cycle);
        NumberAxis yAxis = (NumberAxis) chart.getYAxis();
        double lo = yAxis.getLowerBound();
        double hi = yAxis.getUpperBound();
        marker.getData().add(new XYChart.Data<>(cycle, lo < 0 ? lo : 0));
        marker.getData().add(new XYChart.Data<>(cycle, hi == 0 ? 1000 : hi));
        chart.getData().add(marker);
        if (marker.getNode() != null)
            marker.getNode().setStyle("-fx-stroke: " + color
                + "; -fx-stroke-width: 1.8px; -fx-stroke-dash-array: 5 3;");
    }

    // ── Helpers ──────────────────────────────────────────────────────
    private Label sectionLabel(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-font-size: 10px; -fx-font-weight: bold; -fx-text-fill: "
            + TEXT_MUTED + "; -fx-font-family: 'Courier New';");
        return l;
    }

    private Label statCard(String key, String value, String accentColor) {
        Label keyLbl = new Label(key);
        keyLbl.setStyle("-fx-font-size: 9px; -fx-text-fill: " + TEXT_MUTED
            + "; -fx-font-family: 'Courier New';");
        Label valLbl = new Label(value);
        valLbl.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: "
            + accentColor + "; -fx-font-family: 'Courier New';");
        VBox card = new VBox(2, keyLbl, valLbl);
        card.setMaxWidth(Double.MAX_VALUE);
        card.setPadding(new Insets(8, 12, 8, 12));
        card.setStyle("-fx-background-color: " + BG_CARD
            + "; -fx-background-radius: 4; -fx-border-color: " + accentColor
            + "33; -fx-border-radius: 4;");
        Label wrapper = new Label();
        wrapper.setGraphic(card);
        wrapper.setMaxWidth(Double.MAX_VALUE);
        wrapper.setPrefWidth(Double.MAX_VALUE);
        wrapper.setUserData(new Object[]{keyLbl, valLbl, accentColor, card});
        return wrapper;
    }

    @SuppressWarnings("unchecked")
    private void updateStatLabel(Label wrapper, String key, String value, String accent) {
        Object[] d = (Object[]) wrapper.getUserData();
        if (d == null) return;
        ((Label) d[0]).setText(key);
        Label valLbl = (Label) d[1];
        valLbl.setText(value);
        valLbl.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: "
            + accent + "; -fx-font-family: 'Courier New';");
        ((VBox) d[3]).setStyle("-fx-background-color: " + BG_CARD
            + "; -fx-background-radius: 4; -fx-border-color: " + accent
            + "55; -fx-border-radius: 4;");
    }

    private Label fleetStat(String key, String val) {
        Label l = new Label(key + "   " + val);
        l.setStyle("-fx-font-size: 11.5px; -fx-text-fill: " + TEXT_PRIMARY
            + "; -fx-font-family: 'Courier New';");
        return l;
    }

    private Button styledButton(String text, String color) {
        Button b = new Button(text);
        String base  = "-fx-background-color: transparent; -fx-border-color: " + color
            + "; -fx-border-radius: 4; -fx-text-fill: " + color
            + "; -fx-font-size: 12px; -fx-padding: 7 16 7 16;"
            + "-fx-cursor: hand; -fx-font-family: 'Courier New';";
        String hover = "-fx-background-color: " + color + "22; -fx-border-color: " + color
            + "; -fx-border-radius: 4; -fx-text-fill: " + color
            + "; -fx-font-size: 12px; -fx-padding: 7 16 7 16;"
            + "-fx-cursor: hand; -fx-font-family: 'Courier New';";
        b.setStyle(base);
        b.setOnMouseEntered(e -> b.setStyle(hover));
        b.setOnMouseExited(e -> b.setStyle(base));
        return b;
    }

    private Button plainCloseBtn(Stage targetStage) {
        Button b = new Button("✕");
        b.setStyle("-fx-background-color: transparent; -fx-text-fill: " + TEXT_MUTED
            + "; -fx-font-size: 14px; -fx-cursor: hand; -fx-border-color: transparent;");
        b.setOnAction(e -> targetStage.close());
        return b;
    }

    private <T> void styleComboBox(ComboBox<T> cb) {
        cb.setStyle("-fx-background-color: " + BG_CARD
            + "; -fx-border-color: " + BORDER + "; -fx-border-radius: 4;"
            + "-fx-text-fill: " + TEXT_PRIMARY + "; -fx-font-size: 12px;"
            + "-fx-font-family: 'Courier New';");
    }

    private void styleAxis(Axis<?> axis) {
        axis.setStyle("-fx-tick-label-fill: " + TEXT_MUTED
            + "; -fx-font-family: 'Courier New'; -fx-font-size: 10px;");
    }

    private void styleChart(LineChart<Number, Number> chart) {
        chart.setStyle("-fx-background-color: " + BG_CARD + "; -fx-padding: 8;");
        Node bg = chart.lookup(".chart-plot-background");
        if (bg != null) bg.setStyle("-fx-background-color: " + BG_DARK + ";");
        chart.setLegendVisible(true);
        chart.setPrefHeight(300);
    }

    private void styleTable(TableView<?> table) {
        table.setStyle("-fx-background-color: " + BG_CARD
            + "; -fx-table-cell-border-color: " + BORDER + ";"
            + "-fx-font-family: 'Courier New'; -fx-font-size: 12px;");
    }

    private void addInfoRow(GridPane grid, int row, String label, String value, String color) {
        Label k = new Label(label);
        k.setStyle("-fx-font-size: 10px; -fx-text-fill: " + TEXT_MUTED
            + "; -fx-font-family: 'Courier New';");
        Label v = new Label(value);
        v.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: "
            + color + "; -fx-font-family: 'Courier New';");
        grid.add(k, 0, row);
        grid.add(v, 1, row);
    }

    private <T> TableColumn<AlertEntry, String> col(String title, double width) {
        TableColumn<AlertEntry, String> c = new TableColumn<>(title);
        c.setPrefWidth(width);
        return c;
    }
}
