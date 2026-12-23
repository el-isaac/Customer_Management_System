package Pages;

import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class Statistics {

    private static final int LOW_STOCK_THRESHOLD = 20;
    private static final String ALL_YEARS = "Alle Jahre";
    private static final String LOW_STOCK_RED = "#DC2626";

    private Scene scene;
    private ComboBox<String> cmb_year;
    private boolean loadingYears = false;
    private int requestCounter = 0;          // ignores outdated results when the year is changed quickly

    // ---------- KPI cards ----------
    private final Label lbl_projNo = new Label("…"), sub_projNo = new Label(" ");
    private final Label lbl_custNo = new Label("…"), sub_custNo = new Label("insgesamt");
    private final Label lbl_revenue = new Label("…"), sub_revenue = new Label(" ");
    private final Label lbl_tax = new Label("…"), sub_tax = new Label(" ");
    private final Label lbl_expenses = new Label("…"), sub_expenses = new Label(" ");
    private final Label lbl_result = new Label("…"), sub_result = new Label("Einnahmen − Ausgaben");
    private final Label lbl_stock = new Label("…"), sub_stock = new Label(" ");
    private final Label lbl_lowStock = new Label("…"), sub_lowStock = new Label("≤ " + LOW_STOCK_THRESHOLD + " Stück");

    // ---------- Charts ----------
    private BarChart<String, Number> incomeChart;
    private CategoryAxis incomeXAxis;
    private PieChart expensePie;
    private BarChart<Number, String> stockChart;
    private final Label incomeEmpty = new Label("Keine Daten für diesen Zeitraum");
    private final Label pieEmpty = new Label("Keine Ausgaben in diesem Zeitraum");
    private final Label stockEmpty = new Label("Alle Bestände sind ausreichend ✔");

    // ---------- Data ----------
    private record NameValue(String name, BigDecimal value) {
    }

    private record StatsData(int projects, int customers,
                             BigDecimal revenueNet, BigDecimal tax, BigDecimal expenses,
                             int stockUnits, int materialCount, int lowStockCount,
                             Map<Integer, BigDecimal> revenueByPeriod,
                             Map<Integer, BigDecimal> expensesByPeriod,
                             List<NameValue> expensesByCategory,
                             List<NameValue> lowStock) {
    }

    public Statistics() {
        initializeComponents();
    }

    private void initializeComponents() {
        BorderPane root = new BorderPane();
        root.getStyleClass().add("root");
        root.setPadding(new Insets(20));

        // ---------- Header ----------
        HBox header = new HBox(20);
        header.setPadding(new Insets(15));
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("primary");
        NeumorphismUtil.apply(header, false);

        Button btnBack = new Button("← Home");
        btnBack.getStyleClass().add("back-button");
        btnBack.setOnAction(e -> SceneManager.showScene(new HomePage().getScene()));

        Label title = new Label("Statistiken");
        title.getStyleClass().add("page-title");

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);

        Label lblPeriod = new Label("Zeitraum:");
        cmb_year = new ComboBox<>(FXCollections.observableArrayList(ALL_YEARS));
        cmb_year.setValue(ALL_YEARS);
        cmb_year.getStyleClass().add("primary");
        NeumorphismUtil.apply(cmb_year, false);
        cmb_year.setOnAction(e -> {
            if (!loadingYears) loadStatsAsync();
        });

        header.getChildren().addAll(btnBack, title, headerSpacer, lblPeriod, cmb_year);

        // ---------- KPI cards (4 x 2 grid) ----------
        GridPane cardGrid = new GridPane();
        cardGrid.setHgap(20);
        cardGrid.setVgap(20);
        for (int i = 0; i < 4; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(25);
            cardGrid.getColumnConstraints().add(cc);
        }

        cardGrid.add(createCard("\uD83D\uDC77 Projekte", lbl_projNo, sub_projNo, 34, () -> new New_Project().getScene()), 0, 0);
        cardGrid.add(createCard("\uD83D\uDC65 Kunden", lbl_custNo, sub_custNo, 34, () -> new Customer_Registration().getScene()), 1, 0);
        cardGrid.add(createCard("\uD83D\uDCB0 Einnahmen (netto)", lbl_revenue, sub_revenue, 24, null), 2, 0);
        cardGrid.add(createCard("\uD83E\uDDFE Steuer (MwSt.)", lbl_tax, sub_tax, 24, null), 3, 0);

        cardGrid.add(createCard("\uD83D\uDCB8 Ausgaben", lbl_expenses, sub_expenses, 24, () -> new Expenses().getScene()), 0, 1);
        cardGrid.add(createCard("\uD83D\uDCC8 Ergebnis", lbl_result, sub_result, 24, null), 1, 1);
        cardGrid.add(createCard("\uD83D\uDCE6 Lagerbestand", lbl_stock, sub_stock, 34, () -> new Inventory().getScene()), 2, 1);
        cardGrid.add(createCard("⚠ Niedriger Bestand", lbl_lowStock, sub_lowStock, 34, () -> new Inventory().getScene()), 3, 1);

        // ---------- Charts ----------
        incomeXAxis = new CategoryAxis();
        NumberAxis incomeYAxis = new NumberAxis();
        incomeYAxis.setLabel("Betrag in €");
        incomeYAxis.setTickLabelFormatter(new NumberAxis.DefaultFormatter(incomeYAxis, null, " €"));
        incomeChart = new BarChart<>(incomeXAxis, incomeYAxis);
        incomeChart.setTitle("Einnahmen und Ausgaben (netto)");
        incomeChart.setAnimated(false);
        incomeChart.setLegendSide(Side.BOTTOM);
        incomeChart.setCategoryGap(20);
        incomeChart.setBarGap(4);
        styleChart(incomeChart, 380);

        expensePie = new PieChart();
        expensePie.setTitle("Ausgaben nach Kategorie");
        expensePie.setAnimated(false);
        expensePie.setLabelsVisible(false);
        expensePie.setLegendSide(Side.RIGHT);
        expensePie.setStartAngle(90);
        styleChart(expensePie, 340);

        NumberAxis stockXAxis = new NumberAxis();
        stockXAxis.setLabel("Stück");
        stockXAxis.setMinorTickVisible(false);
        CategoryAxis stockYAxis = new CategoryAxis();
        stockChart = new BarChart<>(stockXAxis, stockYAxis);
        stockChart.setTitle("Niedrige Bestände (≤ " + LOW_STOCK_THRESHOLD + " Stück)");
        stockChart.setAnimated(false);
        stockChart.setLegendVisible(false);
        styleChart(stockChart, 340);

        StackPane incomeBox = chartBox(incomeChart, incomeEmpty);
        StackPane pieBox = chartBox(expensePie, pieEmpty);
        StackPane stockBox = chartBox(stockChart, stockEmpty);

        pieBox.setPrefWidth(100);
        stockBox.setPrefWidth(100);
        pieBox.setMaxWidth(Double.MAX_VALUE);
        stockBox.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(pieBox, Priority.ALWAYS);
        HBox.setHgrow(stockBox, Priority.ALWAYS);
        HBox lowerRow = new HBox(20, pieBox, stockBox);

        // ---------- Page ----------
        VBox content = new VBox(20,
                sectionTitle("Kennzahlen"), cardGrid,
                sectionTitle("Verlauf & Verteilung"), incomeBox, lowerRow);
        content.setPadding(new Insets(20));

        ScrollPane scrollPane = new ScrollPane(content);
        scrollPane.getStyleClass().add("scroll-pane");
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(false);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        root.setTop(header);
        BorderPane.setMargin(header, new Insets(0, 0, 10, 0));
        root.setCenter(scrollPane);

        scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());

        loadYearsAsync();
    }

    // =====================================================================
    //  Building blocks
    // =====================================================================
    private Label sectionTitle(String text) {
        Label l = new Label(text);
        l.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        return l;
    }

    private String valueStyle(int size, String color) {
        return "-fx-font-size: " + size + "px; -fx-font-weight: bold;"
                + (color != null ? " -fx-text-fill: " + color + ";" : "");
    }

    private VBox createCard(String title, Label value, Label subtitle, int valueSize, Supplier<Scene> target) {
        Label lblTitle = new Label(title);
        lblTitle.setStyle("-fx-font-size: 14px; -fx-opacity: 0.75;");
        value.setStyle(valueStyle(valueSize, null));
        subtitle.setStyle("-fx-font-size: 12px; -fx-opacity: 0.6;");

        VBox card = new VBox(6, lblTitle, value, subtitle);
        NeumorphismUtil.applyWithHover(card);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(20));
        card.setMinHeight(130);
        card.setMaxWidth(Double.MAX_VALUE);
        card.getStyleClass().add("card");

        if (target != null) {                       // cards with a page behind them are clickable
            card.setCursor(Cursor.HAND);
            card.setOnMouseClicked(e -> SceneManager.showScene(target.get()));
        }
        return card;
    }

    private void styleChart(Chart chart, double height) {
        chart.getStyleClass().add("bar-chart");
        NeumorphismUtil.apply(chart, false);
        chart.setMinHeight(height);
        chart.setPrefHeight(height);
        chart.setMaxWidth(Double.MAX_VALUE);
    }

    /** Chart with a centered hint that is shown when there is no data. */
    private StackPane chartBox(Chart chart, Label emptyLabel) {
        emptyLabel.setStyle("-fx-font-size: 14px; -fx-opacity: 0.6;");
        emptyLabel.setMouseTransparent(true);
        emptyLabel.setVisible(false);
        return new StackPane(chart, emptyLabel);
    }

    // =====================================================================
    //  Loading (all database work runs in background tasks)
    // =====================================================================
    private Integer selectedYear() {
        String value = cmb_year.getValue();
        if (value == null || value.equals(ALL_YEARS)) return null;
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Fills the period box with the years that really have data, then loads the statistics. */
    private void loadYearsAsync() {
        Task<List<Integer>> task = new Task<>() {
            @Override
            protected List<Integer> call() throws Exception {
                List<Integer> years = new ArrayList<>();
                String sql = """
                        SELECT y FROM (
                            SELECT YEAR(start_date) AS y FROM project WHERE start_date IS NOT NULL
                            UNION
                            SELECT YEAR(expense_date) AS y FROM expenses
                        ) t
                        ORDER BY y DESC
                        """;
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement pst = conn.prepareStatement(sql);
                     ResultSet rs = pst.executeQuery()) {
                    while (rs.next()) years.add(rs.getInt(1));
                }
                return years;
            }
        };

        task.setOnSucceeded(e -> {
            List<Integer> years = task.getValue();
            loadingYears = true;
            try {
                List<String> items = new ArrayList<>();
                items.add(ALL_YEARS);
                for (Integer y : years) items.add(String.valueOf(y));
                cmb_year.getItems().setAll(items);

                int current = LocalDate.now().getYear();
                if (years.contains(current)) cmb_year.setValue(String.valueOf(current));
                else if (!years.isEmpty()) cmb_year.setValue(String.valueOf(years.get(0)));
                else cmb_year.setValue(ALL_YEARS);
            } finally {
                loadingYears = false;
            }
            loadStatsAsync();
        });
        task.setOnFailed(e -> {
            task.getException().printStackTrace();
            loadStatsAsync();
        });
        runAsync(task);
    }

    private void loadStatsAsync() {
        Integer year = selectedYear();
        int requestId = ++requestCounter;

        Task<StatsData> task = new Task<>() {
            @Override
            protected StatsData call() throws Exception {
                try (Connection conn = DatabaseConnection.getConnection()) {
                    return loadStats(conn, year);
                }
            }
        };
        task.setOnSucceeded(e -> {
            if (requestId == requestCounter) showData(year, task.getValue());
        });
        task.setOnFailed(e -> {
            task.getException().printStackTrace();
            showAlert("Datenbankfehler", task.getException().getMessage());
        });
        runAsync(task);
    }

    private StatsData loadStats(Connection conn, Integer year) throws SQLException {
        String projectFilter = year == null ? "" : " WHERE YEAR(start_date) = ?";
        String expenseFilter = year == null ? "" : " WHERE YEAR(expense_date) = ?";

        int projects = queryInt(conn, "SELECT COUNT(*) FROM project" + projectFilter, year);
        int customers = queryInt(conn, "SELECT COUNT(*) FROM customer_details", null);

        // Revenue = payment (net). Tax is calculated from the payment, exactly like on the invoice.
        BigDecimal net = BigDecimal.ZERO;
        BigDecimal tax = BigDecimal.ZERO;
        String revenueSql = """
                SELECT COALESCE(SUM(payment), 0),
                       COALESCE(SUM(CASE WHEN tax_used THEN payment * tax_percentage / 100 ELSE 0 END), 0)
                FROM project""" + projectFilter;
        try (PreparedStatement pst = conn.prepareStatement(revenueSql)) {
            if (year != null) pst.setInt(1, year);
            try (ResultSet rs = pst.executeQuery()) {
                if (rs.next()) {
                    net = rs.getBigDecimal(1);
                    tax = rs.getBigDecimal(2).setScale(2, RoundingMode.HALF_UP);
                }
            }
        }

        BigDecimal expenses = BigDecimal.ZERO;
        try (PreparedStatement pst = conn.prepareStatement(
                "SELECT COALESCE(SUM(amount), 0) FROM expenses" + expenseFilter)) {
            if (year != null) pst.setInt(1, year);
            try (ResultSet rs = pst.executeQuery()) {
                if (rs.next()) expenses = rs.getBigDecimal(1);
            }
        }

        int stockUnits = queryInt(conn, "SELECT COALESCE(SUM(quantity), 0) FROM material WHERE quantity > 0", null);
        int materialCount = queryInt(conn, "SELECT COUNT(*) FROM material", null);

        int lowStockCount = 0;
        try (PreparedStatement pst = conn.prepareStatement("SELECT COUNT(*) FROM material WHERE quantity <= ?")) {
            pst.setInt(1, LOW_STOCK_THRESHOLD);
            try (ResultSet rs = pst.executeQuery()) {
                if (rs.next()) lowStockCount = rs.getInt(1);
            }
        }

        // revenue is booked in the month/year the project starts (same as before)
        Map<Integer, BigDecimal> revenueByPeriod = periodSums(conn, "project", "start_date", "payment", year);
        Map<Integer, BigDecimal> expensesByPeriod = periodSums(conn, "expenses", "expense_date", "amount", year);

        List<NameValue> categories = new ArrayList<>();
        try (PreparedStatement pst = conn.prepareStatement(
                "SELECT category, SUM(amount) AS total FROM expenses" + expenseFilter
                        + " GROUP BY category ORDER BY total DESC")) {
            if (year != null) pst.setInt(1, year);
            try (ResultSet rs = pst.executeQuery()) {
                while (rs.next()) {
                    String name = rs.getString(1);
                    categories.add(new NameValue(name == null ? "Ohne Kategorie" : name, rs.getBigDecimal(2)));
                }
            }
        }

        List<NameValue> lowStock = new ArrayList<>();
        try (PreparedStatement pst = conn.prepareStatement(
                "SELECT name, quantity FROM material WHERE quantity <= ? ORDER BY quantity ASC, name ASC LIMIT 10")) {
            pst.setInt(1, LOW_STOCK_THRESHOLD);
            try (ResultSet rs = pst.executeQuery()) {
                while (rs.next()) {
                    lowStock.add(new NameValue(rs.getString(1), BigDecimal.valueOf(rs.getInt(2))));
                }
            }
        }

        return new StatsData(projects, customers, net, tax, expenses, stockUnits, materialCount, lowStockCount,
                revenueByPeriod, expensesByPeriod, categories, lowStock);
    }

    private int queryInt(Connection conn, String sql, Integer year) throws SQLException {
        try (PreparedStatement pst = conn.prepareStatement(sql)) {
            if (year != null) pst.setInt(1, year);
            try (ResultSet rs = pst.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Sums per month (when a year is selected) or per year (all years). Table/column names are constants. */
    private Map<Integer, BigDecimal> periodSums(Connection conn, String table, String dateColumn,
                                                String amountColumn, Integer year) throws SQLException {
        String period = (year != null ? "MONTH(" : "YEAR(") + dateColumn + ")";
        String sql = "SELECT " + period + ", COALESCE(SUM(" + amountColumn + "), 0) FROM " + table
                + " WHERE " + dateColumn + " IS NOT NULL"
                + (year != null ? " AND YEAR(" + dateColumn + ") = ?" : "")
                + " GROUP BY " + period + " ORDER BY " + period;

        Map<Integer, BigDecimal> map = new TreeMap<>();
        try (PreparedStatement pst = conn.prepareStatement(sql)) {
            if (year != null) pst.setInt(1, year);
            try (ResultSet rs = pst.executeQuery()) {
                while (rs.next()) map.put(rs.getInt(1), rs.getBigDecimal(2));
            }
        }
        return map;
    }

    // =====================================================================
    //  Showing the data
    // =====================================================================
    private void showData(Integer year, StatsData d) {
        String period = year == null ? "alle Jahre" : String.valueOf(year);

        lbl_projNo.setText(String.valueOf(d.projects()));
        sub_projNo.setText(period);

        lbl_custNo.setText(String.valueOf(d.customers()));

        lbl_revenue.setText(eur(d.revenueNet()));
        sub_revenue.setText("brutto: " + eur(d.revenueNet().add(d.tax())));

        lbl_tax.setText(eur(d.tax()));
        sub_tax.setText(period);

        lbl_expenses.setText(eur(d.expenses()));
        sub_expenses.setText(period);

        BigDecimal result = d.revenueNet().subtract(d.expenses());
        lbl_result.setText(eur(result));
        lbl_result.setStyle(valueStyle(24, result.signum() < 0 ? "#B83A3A" : "#1F7A50"));

        lbl_stock.setText(String.valueOf(d.stockUnits()));
        sub_stock.setText(d.materialCount() + " Materialien");

        lbl_lowStock.setText(String.valueOf(d.lowStockCount()));
        lbl_lowStock.setStyle(valueStyle(34, d.lowStockCount() > 0 ? LOW_STOCK_RED : null));

        updateIncomeChart(year, d.revenueByPeriod(), d.expensesByPeriod());
        updateExpensePie(d.expensesByCategory());
        updateStockChart(d.lowStock());
    }

    private void updateIncomeChart(Integer year, Map<Integer, BigDecimal> revenue, Map<Integer, BigDecimal> expenses) {
        List<Integer> periods = new ArrayList<>();
        if (year != null) {
            for (int m = 1; m <= 12; m++) periods.add(m);             // all 12 months, empty ones show as 0
        } else {
            Set<Integer> all = new HashSet<>(revenue.keySet());
            all.addAll(expenses.keySet());
            periods.addAll(all);
            Collections.sort(periods);
        }

        XYChart.Series<String, Number> revenueSeries = new XYChart.Series<>();
        revenueSeries.setName("Einnahmen");
        XYChart.Series<String, Number> expenseSeries = new XYChart.Series<>();
        expenseSeries.setName("Ausgaben");
        List<String> categories = new ArrayList<>();

        for (int p : periods) {
            String label = year != null
                    ? Month.of(p).getDisplayName(TextStyle.SHORT, Locale.GERMANY)
                    : String.valueOf(p);
            categories.add(label);

            BigDecimal r = revenue.getOrDefault(p, BigDecimal.ZERO);
            BigDecimal x = expenses.getOrDefault(p, BigDecimal.ZERO);

            XYChart.Data<String, Number> revenueData = new XYChart.Data<>(label, r);
            XYChart.Data<String, Number> expenseData = new XYChart.Data<>(label, x);
            onNode(revenueData, node -> Tooltip.install(node, new Tooltip("Einnahmen " + label + ": " + eur(r))));
            onNode(expenseData, node -> Tooltip.install(node, new Tooltip("Ausgaben " + label + ": " + eur(x))));
            revenueSeries.getData().add(revenueData);
            expenseSeries.getData().add(expenseData);
        }

        incomeXAxis.setCategories(FXCollections.observableArrayList(categories));
        incomeChart.getData().setAll(revenueSeries, expenseSeries);
        incomeEmpty.setVisible(revenue.isEmpty() && expenses.isEmpty());
    }

    private void updateExpensePie(List<NameValue> list) {
        double total = 0;
        for (NameValue nv : list) total += nv.value().doubleValue();

        List<PieChart.Data> slices = new ArrayList<>();
        for (NameValue nv : list) {
            double percent = total > 0 ? nv.value().doubleValue() / total * 100 : 0;
            PieChart.Data slice = new PieChart.Data(
                    String.format(Locale.GERMANY, "%s (%.0f %%)", nv.name(), percent), nv.value().doubleValue());
            String tip = String.format(Locale.GERMANY, "%s: %s (%.1f %%)", nv.name(), eur(nv.value()), percent);
            onNode(slice, node -> Tooltip.install(node, new Tooltip(tip)));
            slices.add(slice);
        }
        expensePie.getData().setAll(slices);
        pieEmpty.setVisible(list.isEmpty());
    }

    private void updateStockChart(List<NameValue> list) {
        List<NameValue> items = new ArrayList<>(list);
        Collections.reverse(items);                      // horizontal bars: first entry is drawn at the bottom

        XYChart.Series<Number, String> series = new XYChart.Series<>();
        Set<String> usedNames = new HashSet<>();

        for (NameValue nv : items) {
            String name = nv.name() == null ? "?" : nv.name();
            String unique = name;
            for (int i = 2; !usedNames.add(unique); i++) unique = name + " (" + i + ")";   // axis needs unique names

            XYChart.Data<Number, String> data = new XYChart.Data<>(nv.value(), unique);
            String tip = name + ": " + nv.value().intValue() + " Stück";
            onNode(data, node -> {
                node.setStyle("-fx-bar-fill: " + LOW_STOCK_RED + ";");
                Tooltip.install(node, new Tooltip(tip));
            });
            series.getData().add(data);
        }
        stockChart.getData().setAll(series);
        stockEmpty.setVisible(items.isEmpty());
    }

    /** Runs the action as soon as the chart has created the node for this data point. */
    private void onNode(XYChart.Data<?, ?> data, Consumer<Node> action) {
        if (data.getNode() != null) action.accept(data.getNode());
        data.nodeProperty().addListener((obs, oldNode, newNode) -> {
            if (newNode != null) action.accept(newNode);
        });
    }

    private void onNode(PieChart.Data data, Consumer<Node> action) {
        if (data.getNode() != null) action.accept(data.getNode());
        data.nodeProperty().addListener((obs, oldNode, newNode) -> {
            if (newNode != null) action.accept(newNode);
        });
    }

    // =====================================================================
    //  Helpers
    // =====================================================================
    /** German number format: 1.234,56 € */
    private String eur(BigDecimal value) {
        DecimalFormat df = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.GERMANY));
        df.setRoundingMode(RoundingMode.HALF_UP);
        return df.format(value) + " €";
    }

    private void runAsync(Task<?> task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void showAlert(String title, String msg) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    public Scene getScene() {
        return scene;
    }
}
