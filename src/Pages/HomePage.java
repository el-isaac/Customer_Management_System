package Pages;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.SVGPath;

import java.awt.Desktop;
import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URL;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

public class HomePage {

    // =====================================================================
    //  Company contact data comes from the settings page (Einstellungen)
    // =====================================================================
    private final CompanySettings company = CompanySettings.current();

    private static final String DEVELOPER_NAME = "Elham Isaac";
    private static final String GITHUB_URL     = "https://github.com/el-isaac";
    private static final String LINKEDIN_URL   = "https://linkedin.com/in/elham-isaac/en";

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // ---------- UI ----------
    private Scene scene;
    private final Label lbl_custNo = new Label("…");
    private final Label lbl_projNo = new Label("…");
    private final Label lbl_projSub = new Label(" ");
    private final Label lbl_matNo = new Label("…");
    private final Label lbl_expNo = new Label("…");
    private TableView<RecentProject> tbl_recent;

    // ---------- Data ----------
    private record RecentProject(int id, String name, String customer, String period, String amount) {
    }

    private record DashboardData(int customers, int projects, int ongoing, int materials,
                                 BigDecimal expensesThisMonth, List<RecentProject> recent) {
    }

    public HomePage() {
        initializeComponents();
    }

    private void initializeComponents() {
        BorderPane root = new BorderPane();
        root.getStyleClass().add("root-pane");
        root.setPadding(new Insets(20));

        // ---------- TOP BAR: logo + name left, date right ----------
        HBox topBar = new HBox(15);
        topBar.getStyleClass().add("primary");
        NeumorphismUtil.apply(topBar, false);
        topBar.setPadding(new Insets(12, 20, 12, 20));
        topBar.setAlignment(Pos.CENTER_LEFT);

        ImageView logo = createLogo();
        if (logo != null) topBar.getChildren().add(logo);

        Label brand = new Label(company.companyName());
        brand.getStyleClass().add("page-title");

        Region topSpacer = new Region();
        HBox.setHgrow(topSpacer, Priority.ALWAYS);

        Label lblDate = new Label(LocalDate.now()
                .format(DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", Locale.GERMANY)));
        lblDate.setStyle("-fx-font-size: 14px; -fx-opacity: 0.75;");

        topBar.getChildren().addAll(brand, topSpacer, lblDate);
        BorderPane.setMargin(topBar, new Insets(0, 0, 20, 0));
        root.setTop(topBar);

        // ---------- SIDEBAR (grouped) ----------
        VBox sidebar = new VBox(10);
        sidebar.getStyleClass().add("primary");
        sidebar.setPadding(new Insets(20));
        sidebar.setMinWidth(200);
        sidebar.setMaxWidth(280);
        NeumorphismUtil.apply(sidebar, false);

        Region sidebarSpacer = new Region();
        VBox.setVgrow(sidebarSpacer, Priority.ALWAYS);

        sidebar.getChildren().addAll(
                sectionLabel("Kunden & Projekte"),
                navButton("\uD83D\uDC64 Kunden registrieren", () -> new Customer_Registration().getScene()),
                navButton("\uD83D\uDC77 Neues Projekt starten", () -> new New_Project().getScene()),
                navButton("\uD83D\uDCAC Angebote", () -> new Quotation().getScene()),

                sectionLabel("Verwaltung"),
                navButton("\uD83D\uDCA1 Materialien verwalten", () -> new Manage_Materials().getScene()),
                navButton("\uD83D\uDCE6 Inventar", () -> new Inventory().getScene()),
                navButton("\uD83E\uDDFE Ausgaben", () -> new Expenses().getScene()),

                sectionLabel("Auswertung"),
                navButton("\uD83D\uDCCA Statistiken", () -> new Statistics().getScene()),

                sidebarSpacer,
                navButton("\uD83D\uDEE0 Einstellungen", () -> new Setting().getScene())
        );
        BorderPane.setMargin(sidebar, new Insets(0, 20, 0, 0));
        root.setLeft(sidebar);

        // ---------- DASHBOARD ----------
        Label lblGreeting = new Label(greeting() + (company.ownerFirstName().isBlank() ? "" : ", " + company.ownerFirstName()));
        lblGreeting.setStyle("-fx-font-size: 26px; -fx-font-weight: bold;");
        Label lblSub = new Label("Hier ist der aktuelle Überblick über Ihren Betrieb.");
        lblSub.setStyle("-fx-font-size: 14px; -fx-opacity: 0.7;");
        VBox welcome = new VBox(4, lblGreeting, lblSub);

        // KPI cards
        Label lblCustSub = new Label("registriert");
        Label lblMatSub = new Label("verschiedene Artikel");
        Label lblExpSub = new Label(LocalDate.now()
                .format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMANY)));

        VBox cardCustomers = createCard("\uD83D\uDC65 Kunden", lbl_custNo, lblCustSub,
                () -> new Customer_Registration().getScene());
        VBox cardProjects = createCard("\uD83D\uDDC3 Projekte", lbl_projNo, lbl_projSub,
                () -> new New_Project().getScene());
        VBox cardMaterials = createCard("\uD83D\uDD0B Materialien", lbl_matNo, lblMatSub,
                () -> new Manage_Materials().getScene());
        VBox cardExpenses = createCard("\uD83E\uDDFE Ausgaben", lbl_expNo, lblExpSub,
                () -> new Expenses().getScene());
        lbl_expNo.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");   // amounts are longer than counts

        HBox cards = new HBox(20, cardCustomers, cardProjects, cardMaterials, cardExpenses);
        cards.setAlignment(Pos.CENTER);

        // Recent projects
        Label lblRecent = new Label("Zuletzt angelegte Projekte");
        lblRecent.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        Label lblHint = new Label("Doppelklick öffnet die Rechnung");
        lblHint.setStyle("-fx-font-size: 12px; -fx-opacity: 0.6;");
        Region hintSpacer = new Region();
        HBox.setHgrow(hintSpacer, Priority.ALWAYS);
        HBox recentHeader = new HBox(10, lblRecent, hintSpacer, lblHint);
        recentHeader.setAlignment(Pos.BOTTOM_LEFT);

        tbl_recent = buildRecentTable();
        VBox.setVgrow(tbl_recent, Priority.ALWAYS);

        VBox dashboard = new VBox(20, welcome, cards, recentHeader, tbl_recent);
        dashboard.setPadding(new Insets(0, 0, 0, 0));
        root.setCenter(dashboard);

        // ---------- FOOTER ----------
        HBox bottomBar = new HBox(20);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.setPadding(new Insets(15, 0, 0, 0));

        Label ownerName = new Label("© " + LocalDate.now().getYear() + " " + company.companyName());
        ownerName.getStyleClass().add("developer-label");

        HBox ownerIcons = new HBox(15);
        ownerIcons.setAlignment(Pos.CENTER_LEFT);
        if (!company.email().isBlank()) ownerIcons.getChildren().add(createIcon(
                "M2 4h20v16H2V4zm10 7L2 6v2l10 5 10-5V6l-10 5z",
                "#4B5563", company.email(), "mailto:" + company.email(), "E-Mail schreiben"));
        if (!company.phone().isBlank()) ownerIcons.getChildren().add(createIcon(
                "M6.6 10.8a15.1 15.1 0 006.6 6.6l2.2-2.2c.3-.3.7-.4 1.1-.3 1.2.4 2.5.6 3.8.6.6 0 1 .4 1 1V21c0 .6-.4 1-1 1C10.3 22 2 13.7 2 3c0-.6.4-1 1-1h4.5c.6 0 1 .4 1 1 0 1.3.2 2.6.6 3.8.1.4 0 .8-.3 1.1l-2.2 2.2z",
                "#16A34A", company.phone(), null, null));
        if (!company.facebookUrl().isBlank()) {
            ownerIcons.getChildren().add(createIcon(
                    "M22 12a10 10 0 1 0-11.6 9.9v-7H7.9v-3h2.5V9.4c0-2.5 1.5-3.9 3.8-3.9 1.1 0 2.2.2 2.2.2v2.4h-1.2c-1.2 0-1.6.8-1.6 1.5v1.8h2.8l-.4 3h-2.4v7A10 10 0 0 0 22 12",
                    "#1877F2", "", company.facebookUrl(), "Facebook"));
        }

        Label developerName = new Label("Developed by " + DEVELOPER_NAME);
        developerName.getStyleClass().add("developer-label");

        HBox devIcons = new HBox(15);
        devIcons.setAlignment(Pos.CENTER_RIGHT);
        devIcons.getChildren().add(createIcon(
                "M12 .5C5.7.5.5 5.7.5 12c0 5.1 3.3 9.4 7.8 10.9.6.1.8-.2.8-.6v-2c-3.2.7-3.9-1.4-3.9-1.4-.5-1.2-1.2-1.5-1.2-1.5-1-.7.1-.7.1-.7 1.1.1 1.7 1.1 1.7 1.1 1 .1.8 2 .8 2 .9 1.5 2.5 1 3.1.8.1-.7.4-1 .7-1.2-2.6-.3-5.3-1.3-5.3-5.7 0-1.3.5-2.3 1.1-3.1-.1-.3-.5-1.5.1-3.1 0 0 .9-.3 3.1 1.1.9-.2 1.8-.3 2.7-.3s1.8.1 2.7.3c2.2-1.4 3.1-1.1 3.1-1.1.6 1.6.2 2.8.1 3.1.7.8 1.1 1.8 1.1 3.1 0 4.4-2.7 5.3-5.3 5.7.4.3.8 1 .8 2v3c0 .4.2.7.8.6A10 10 0 0 0 23.5 12C23.5 5.7 18.3.5 12 .5z",
                "#444444", "", GITHUB_URL, "GitHub"));
        devIcons.getChildren().add(createIcon(
                "M20.4 20.4h-3.6v-5.5c0-1.3 0-3-1.8-3s-2.1 1.4-2.1 2.9v5.6H9.3V9h3.4v1.6h.1c.5-.9 1.7-1.8 3.5-1.8 3.7 0 4.4 2.4 4.4 5.5v6.1zM5.3 7.4c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm1.8 13H3.5V9h3.6v11.4z",
                "#0A66C2", "", LINKEDIN_URL, "LinkedIn"));

        Region footerSpacer = new Region();
        HBox.setHgrow(footerSpacer, Priority.ALWAYS);

        bottomBar.getChildren().addAll(ownerName, ownerIcons, footerSpacer, developerName, devIcons);
        root.setBottom(bottomBar);

        scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());

        // sidebar width proportional to the window (clamped by min/max width above)
        sidebar.prefWidthProperty().bind(scene.widthProperty().multiply(0.18));

        loadDashboardAsync();
    }

    // =====================================================================
    //  Building blocks
    // =====================================================================
    private ImageView createLogo() {
        Image image = null;

        URL resource = getClass().getResource("logo-transparent.png");   // inside the project (Pages package)
        if (resource != null) {
            image = new Image(resource.toExternalForm());
        } else {
            File file = new File("logo-transparent.png");                // next to the program
            if (file.exists()) image = new Image(file.toURI().toString());
        }

        if (image == null || image.isError()) return null;              // no logo -> just show the name

        ImageView view = new ImageView(image);
        view.setFitHeight(45);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        return view;
    }

    private Label sectionLabel(String text) {
        Label l = new Label(text.toUpperCase(Locale.GERMANY));
        l.setStyle("-fx-font-size: 11px; -fx-font-weight: bold; -fx-opacity: 0.55;");
        l.setPadding(new Insets(8, 0, 0, 4));
        return l;
    }

    private Button navButton(String text, Supplier<Scene> target) {
        Button btn = new Button(text);
        NeumorphismUtil.applyWithHover(btn);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.getStyleClass().add("sidebar-button");
        btn.setOnAction(e -> SceneManager.showScene(target.get()));
        return btn;
    }

    private VBox createCard(String title, Label number, Label subtitle, Supplier<Scene> target) {
        Label lblTitle = new Label(title);
        lblTitle.setStyle("-fx-font-size: 14px; -fx-opacity: 0.75;");
        number.setStyle("-fx-font-size: 36px; -fx-font-weight: bold;");
        subtitle.setStyle("-fx-font-size: 12px; -fx-opacity: 0.6;");

        VBox card = new VBox(6, lblTitle, number, subtitle);
        NeumorphismUtil.applyWithHover(card);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(20));
        card.setMinHeight(140);
        card.setPrefWidth(100);                       // equal width for all cards...
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);         // ...that grows with the window
        card.getStyleClass().add("card");
        card.setCursor(Cursor.HAND);
        card.setOnMouseClicked(e -> SceneManager.showScene(target.get()));
        return card;
    }

    private TableView<RecentProject> buildRecentTable() {
        TableView<RecentProject> table = new TableView<>();
        table.getStyleClass().add("table-view");
        NeumorphismUtil.apply(table, true);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Noch keine Projekte vorhanden."));
        table.setMinHeight(200);

        TableColumn<RecentProject, String> idCol = new TableColumn<>("Nr.");
        idCol.setCellValueFactory(cd -> new SimpleStringProperty(String.valueOf(cd.getValue().id())));
        idCol.setMaxWidth(80);

        TableColumn<RecentProject, String> nameCol = new TableColumn<>("Projekt");
        nameCol.setCellValueFactory(cd -> new SimpleStringProperty(cd.getValue().name()));

        TableColumn<RecentProject, String> customerCol = new TableColumn<>("Kunde");
        customerCol.setCellValueFactory(cd -> new SimpleStringProperty(cd.getValue().customer()));

        TableColumn<RecentProject, String> periodCol = new TableColumn<>("Zeitraum");
        periodCol.setCellValueFactory(cd -> new SimpleStringProperty(cd.getValue().period()));

        TableColumn<RecentProject, String> amountCol = new TableColumn<>("Zahlung (netto)");
        amountCol.setCellValueFactory(cd -> new SimpleStringProperty(cd.getValue().amount()));
        amountCol.setStyle("-fx-alignment: CENTER-RIGHT;");

        table.getColumns().addAll(idCol, nameCol, customerCol, periodCol, amountCol);

        table.setRowFactory(tv -> {
            TableRow<RecentProject> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (!row.isEmpty() && e.getClickCount() == 2 && e.getButton() == MouseButton.PRIMARY) {
                    SceneManager.showScene(new Project_Details(row.getItem().id()).getScene());
                }
            });
            return row;
        });
        return table;
    }

    private HBox createIcon(String svgPath, String color, String text, String url, String tooltip) {
        SVGPath icon = new SVGPath();
        NeumorphismUtil.apply(icon, false);
        icon.setContent(svgPath);
        icon.setFill(Color.web(color));

        Label label = new Label(text);
        label.getStyleClass().add("developer-label");

        HBox container = new HBox(10);
        container.setAlignment(Pos.CENTER_LEFT);
        container.setMinHeight(30);
        container.setMinWidth(30);
        container.getStyleClass().add("social-icon");
        container.getChildren().addAll(icon, label);

        if (url != null && !url.isBlank()) {          // only real links are clickable
            container.setCursor(Cursor.HAND);
            container.setOnMouseClicked(e -> openLink(url));
            if (tooltip != null) Tooltip.install(container, new Tooltip(tooltip));
        }
        return container;
    }

    private String greeting() {
        int hour = LocalTime.now().getHour();
        if (hour < 11) return "Guten Morgen";
        if (hour < 18) return "Guten Tag";
        return "Guten Abend";
    }

    // =====================================================================
    //  Dashboard data (one background task, one connection)
    // =====================================================================
    private void loadDashboardAsync() {
        Task<DashboardData> task = new Task<>() {
            @Override
            protected DashboardData call() throws Exception {
                try (Connection conn = DatabaseConnection.getConnection()) {
                    int customers = count(conn, "SELECT COUNT(*) FROM customer_details");
                    int projects = count(conn, "SELECT COUNT(*) FROM project");
                    int ongoing = count(conn, "SELECT COUNT(*) FROM project WHERE end_date >= CURRENT_DATE");
                    int materials = count(conn, "SELECT COUNT(*) FROM material");
                    return new DashboardData(customers, projects, ongoing, materials,
                            expensesThisMonth(conn), recentProjects(conn));
                }
            }
        };

        task.setOnSucceeded(e -> showData(task.getValue()));
        task.setOnFailed(e -> task.getException().printStackTrace());   // cards keep their "…" placeholder

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void showData(DashboardData d) {
        lbl_custNo.setText(String.valueOf(d.customers()));
        lbl_projNo.setText(String.valueOf(d.projects()));
        lbl_projSub.setText(d.ongoing() + " laufend");
        lbl_matNo.setText(String.valueOf(d.materials()));
        lbl_expNo.setText(eur(d.expensesThisMonth()));
        tbl_recent.setItems(FXCollections.observableArrayList(d.recent()));
    }

    private int count(Connection conn, String sql) throws SQLException {
        try (PreparedStatement pst = conn.prepareStatement(sql);
             ResultSet rs = pst.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private BigDecimal expensesThisMonth(Connection conn) throws SQLException {
        LocalDate first = LocalDate.now().withDayOfMonth(1);
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE expense_date >= ? AND expense_date < ?";
        try (PreparedStatement pst = conn.prepareStatement(sql)) {
            pst.setDate(1, Date.valueOf(first));
            pst.setDate(2, Date.valueOf(first.plusMonths(1)));
            try (ResultSet rs = pst.executeQuery()) {
                return rs.next() ? rs.getBigDecimal(1) : BigDecimal.ZERO;
            }
        }
    }

    private List<RecentProject> recentProjects(Connection conn) throws SQLException {
        String sql = """
                SELECT p.project_id, p.project_name,
                       CASE WHEN c.id IS NULL THEN 'Gelöschter Kunde'
                            ELSE TRIM(COALESCE(c.name, '') || ' ' || COALESCE(c.last_name, '')) END AS customer_name,
                       p.start_date, p.end_date, p.payment
                FROM project p
                LEFT JOIN customer_details c ON p.customer_id = c.id
                ORDER BY p.project_id DESC
                LIMIT 5
                """;
        List<RecentProject> list = new ArrayList<>();
        try (PreparedStatement pst = conn.prepareStatement(sql);
             ResultSet rs = pst.executeQuery()) {
            while (rs.next()) {
                Date start = rs.getDate("start_date");
                Date end = rs.getDate("end_date");
                String period = (start != null ? DATE_FORMAT.format(start.toLocalDate()) : "-")
                        + " – " + (end != null ? DATE_FORMAT.format(end.toLocalDate()) : "-");
                BigDecimal payment = rs.getBigDecimal("payment");

                list.add(new RecentProject(
                        rs.getInt("project_id"),
                        rs.getString("project_name"),
                        rs.getString("customer_name"),
                        period,
                        payment != null ? eur(payment) : "-"));
            }
        }
        return list;
    }

    /** German number format: 1.234,56 € */
    private String eur(BigDecimal value) {
        DecimalFormat df = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.GERMANY));
        df.setRoundingMode(RoundingMode.HALF_UP);
        return df.format(value) + " €";
    }

    // =====================================================================
    //  Links (run off the UI thread, with checks)
    // =====================================================================
    private void openLink(String link) {
        Thread thread = new Thread(() -> {
            try {
                if (!Desktop.isDesktopSupported()) return;
                Desktop desktop = Desktop.getDesktop();
                URI uri = new URI(link);
                if (link.startsWith("mailto:") && desktop.isSupported(Desktop.Action.MAIL)) {
                    desktop.mail(uri);
                } else if (desktop.isSupported(Desktop.Action.BROWSE)) {
                    desktop.browse(uri);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    public Scene getScene() {
        return scene;
    }
}
