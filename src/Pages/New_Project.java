package Pages;

import javafx.animation.PauseTransition;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class New_Project {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private Scene scene;

    private TextField txt_location, txt_payment, txt_projectName, txt_search;
    private DatePicker dt_startDate, dt_endDate;
    private ComboBox<Register> cmb_customer;
    private ComboBox<String> cmb_projectType;
    private Label lbl_tax, lbl_totalWithTax, message;
    private TableView<Project> tbl_project;
    private Project selectedProjectForUpdate = null;
    private CheckBox cb;
    private Button btnUpdate;

    private final ObservableList<Project> projectList = FXCollections.observableArrayList();
    private final ObservableList<Register> customers = FXCollections.observableArrayList();

    private boolean loadingData = false;

    /** Everything the form contains, validated and calculated on the JavaFX thread. */
    private record ProjectData(String name, int customerId, String type, String location,
                               LocalDate start, LocalDate end,
                               BigDecimal payment,
                               boolean taxUsed, BigDecimal taxPercentage, BigDecimal taxAmount) {
    }

    public New_Project() {
        initializeComponents();
        clearForm();
    }

    private void initializeComponents() {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(20));
        root.getStyleClass().add("root");

        // ---------- Header ----------
        HBox header = new HBox(20);
        NeumorphismUtil.apply(header, false);
        header.getStyleClass().add("primary");
        Button btn_home = new Button("← Home");
        btn_home.getStyleClass().add("back-button");
        btn_home.setOnAction(e -> SceneManager.showScene(new HomePage().getScene()));

        txt_search = createTextField("Suchen...");
        txt_search.setMaxWidth(400);
        txt_search.setMinWidth(300);
        txt_search.textProperty().addListener((obs, oldValue, newValue) -> loadProjectTableAsync());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label title = new Label("Neues Projekt hinzufügen");
        title.getStyleClass().add("page-title");
        header.getChildren().addAll(btn_home, title, spacer, txt_search);
        header.setAlignment(Pos.CENTER_LEFT);
        root.setTop(header);

        // ---------- Left form ----------
        VBox form = new VBox(15);
        form.getStyleClass().add("form");
        form.setMaxWidth(350);
        VBox.setVgrow(form, Priority.ALWAYS);
        NeumorphismUtil.apply(form, false);

        txt_projectName = createTextField("Projektname");

        cmb_customer = new ComboBox<>(customers);
        NeumorphismUtil.apply(cmb_customer, false);
        cmb_customer.setPromptText("Kunde auswählen");
        cmb_customer.getStyleClass().add("primary");
        cmb_customer.setMaxWidth(Double.MAX_VALUE);
        cmb_customer.setConverter(new StringConverter<Register>() {
            @Override
            public String toString(Register customer) {
                if (customer == null) return null;
                return customer.getName() + " " + customer.getLastName();
            }

            @Override
            public Register fromString(String string) {
                return null;
            }
        });

        cmb_projectType = new ComboBox<>();
        NeumorphismUtil.apply(cmb_projectType, false);
        cmb_projectType.getItems().addAll("Residential", "Commercial", "Industrial", "Other");
        cmb_projectType.setPromptText("Projektart auswählen");
        cmb_projectType.getStyleClass().add("primary");
        cmb_projectType.setMaxWidth(Double.MAX_VALUE);

        txt_location = createTextField("Projektstandort");

        dt_startDate = new DatePicker();
        dt_endDate = new DatePicker();

        StringConverter<LocalDate> converter = new StringConverter<>() {
            private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");

            @Override
            public String toString(LocalDate date) {
                return date == null ? "" : formatter.format(date);
            }

            @Override
            public LocalDate fromString(String string) {
                if (string == null || string.trim().isEmpty()) return null;
                try {
                    return LocalDate.parse(string.trim(), formatter);
                } catch (Exception e) {
                    return null;   // invalid text -> treated as empty instead of crashing
                }
            }
        };
        dt_startDate.setConverter(converter);
        dt_endDate.setConverter(converter);
        dt_startDate.getStyleClass().add("date-picker");
        dt_endDate.getStyleClass().add("date-picker");
        NeumorphismUtil.apply(dt_startDate, true);
        NeumorphismUtil.apply(dt_endDate, true);
        dt_startDate.setMaxWidth(Double.MAX_VALUE);
        dt_endDate.setMaxWidth(Double.MAX_VALUE);

        // Payment (= net amount) + tax on payment
        txt_payment = createTextField("Zahlung (netto) €");
        txt_payment.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!loadingData) updateSummary();
        });

        cb = new CheckBox("zzgl. Steuer (MwSt.)");
        cb.getStyleClass().add("primary");
        NeumorphismUtil.apply(cb, false);
        cb.setOnAction(e -> updateSummary());

        lbl_tax = new Label();
        lbl_tax.getStyleClass().add("label");
        lbl_totalWithTax = new Label();
        lbl_totalWithTax.getStyleClass().add("total-label");
        NeumorphismUtil.apply(lbl_totalWithTax, false);

        message = new Label();
        message.getStyleClass().add("success-message");

        HBox buttonsBox = new HBox(10);
        buttonsBox.setAlignment(Pos.CENTER);

        Button btn_add = new Button("Bestätigen");
        btn_add.getStyleClass().add("button-save");
        btn_add.setOnAction(e -> addProjectAction());

        btnUpdate = new Button("Aktualisieren");
        btnUpdate.getStyleClass().add("button-update");
        btnUpdate.setDisable(true);
        btnUpdate.setOnAction(e -> handleUpdate());

        Button btnClear = new Button("Leeren");
        btnClear.getStyleClass().add("button-update");
        btnClear.setOnAction(e -> clearForm());

        buttonsBox.getChildren().addAll(btn_add, btnUpdate, btnClear);

        form.getChildren().addAll(
                txt_projectName, cmb_customer, cmb_projectType, txt_location,
                new Label("Startdatum:"), dt_startDate,
                new Label("Enddatum:"), dt_endDate,
                new Label("Zahlung (netto)"), txt_payment,
                cb, lbl_tax, lbl_totalWithTax,
                buttonsBox, message
        );
        form.setMaxWidth(Double.MAX_VALUE);

        // ScrollPane so the form stays usable on small heights
        ScrollPane formScroll = new ScrollPane(form);
        NeumorphismUtil.apply(formScroll, false);
        formScroll.setFitToWidth(true);
        formScroll.setFitToHeight(true);
        formScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        formScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        formScroll.setMaxWidth(Double.MAX_VALUE);
        formScroll.getStyleClass().add("scroll-pane");

        // ---------- Right table ----------
        tbl_project = new TableView<>();
        NeumorphismUtil.apply(tbl_project, true);
        tbl_project.getStyleClass().add("table-view");
        tbl_project.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        tbl_project.setItems(projectList);
        setupProjectTable();

        // ---------- Main content ----------
        HBox content = new HBox(20, formScroll, tbl_project);
        content.setPadding(new Insets(20));
        content.setFillHeight(true);
        HBox.setHgrow(formScroll, Priority.ALWAYS);
        HBox.setHgrow(tbl_project, Priority.ALWAYS);

        root.setCenter(content);

        scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());

        // responsive bindings so the form and table scale with the scene
        formScroll.prefWidthProperty().bind(scene.widthProperty().multiply(0.35));
        tbl_project.prefWidthProperty().bind(scene.widthProperty().multiply(0.63));
        tbl_project.prefHeightProperty().bind(scene.heightProperty().subtract(140));

        loadProjectTableAsync();
        loadCustomersAsync();
    }

    private TextField createTextField(String prompt) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.getStyleClass().add("primary");
        NeumorphismUtil.apply(tf, true);
        tf.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(tf, Priority.ALWAYS);
        return tf;
    }

    // =====================================================================
    //  Calculations  (tax is based on the PAYMENT)
    // =====================================================================

    /** Accepts "1500", "1500.50", "1500,50" and "1.500,50". Empty = 0. Returns null if invalid. */
    private BigDecimal parseMoney(String text) {
        String s = text == null ? "" : text.trim();
        if (s.isEmpty()) return BigDecimal.ZERO;
        if (s.contains(",")) s = s.replace(".", "").replace(',', '.');
        try {
            return new BigDecimal(s).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Tax = payment x tax rate (only if the checkbox is selected). */
    private BigDecimal calcTax(BigDecimal payment) {
        if (!cb.isSelected()) return BigDecimal.ZERO;
        return payment.multiply(Config.getPercentage()).setScale(2, RoundingMode.HALF_UP);
    }

    private String percentText() {
        return Config.getPercentage().multiply(HUNDRED)
                .stripTrailingZeros().toPlainString().replace('.', ',') + " %";
    }

    private String eur(BigDecimal value) {
        return "€" + value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** Refreshes the tax and total labels. */
    private void updateSummary() {
        BigDecimal payment = parseMoney(txt_payment.getText());
        if (payment == null) {                 // invalid text in the payment field
            lbl_tax.setText("Steuer: -");
            lbl_totalWithTax.setText("Gesamtbetrag (brutto): -");
            return;
        }

        BigDecimal tax = calcTax(payment);
        lbl_tax.setText(cb.isSelected()
                ? percentText() + " Steuer: +" + eur(tax)
                : "Steuer: " + eur(BigDecimal.ZERO));
        lbl_totalWithTax.setText("Gesamtbetrag (brutto): " + eur(payment.add(tax)));
    }

    // =====================================================================
    //  Form <-> data
    // =====================================================================

    /** Validates the form and calculates the amounts. Returns null (after showing a message) if invalid. */
    private ProjectData readForm() {
        String name = txt_projectName.getText().trim();
        Register customer = cmb_customer.getSelectionModel().getSelectedItem();

        if (name.isEmpty() || customer == null) {
            showAlert(Alert.AlertType.WARNING, "Fehlende Angaben",
                    "Bitte geben Sie einen Projektnamen ein und wählen Sie einen Kunden aus.");
            return null;
        }

        LocalDate start = dt_startDate.getValue();
        LocalDate end = dt_endDate.getValue();
        if (start == null || end == null) {
            showAlert(Alert.AlertType.WARNING, "Fehlende Angaben", "Start- und Enddatum dürfen nicht leer sein.");
            return null;
        }
        if (end.isBefore(start)) {
            showAlert(Alert.AlertType.WARNING, "Ungültiges Datum", "Das Enddatum darf nicht vor dem Startdatum liegen.");
            return null;
        }

        BigDecimal payment = parseMoney(txt_payment.getText());
        if (payment == null || payment.signum() < 0) {
            showAlert(Alert.AlertType.ERROR, "Ungültige Eingabe",
                    "Die Zahlung muss eine gültige Zahl sein (z. B. 1500 oder 1500,50).");
            return null;
        }

        boolean taxUsed = cb.isSelected();
        BigDecimal taxPercentage = taxUsed ? Config.getPercentage().multiply(HUNDRED) : BigDecimal.ZERO;
        BigDecimal taxAmount = calcTax(payment);

        return new ProjectData(name, customer.getId(), cmb_projectType.getValue(), txt_location.getText().trim(),
                start, end, payment, taxUsed, taxPercentage, taxAmount);
    }

    private void clearForm() {
        loadingData = true;
        try {
            txt_projectName.clear();
            cmb_customer.setValue(null);
            cmb_projectType.setValue(null);
            txt_location.clear();
            txt_payment.clear();
            cb.setSelected(false);
            dt_startDate.setValue(null);
            dt_endDate.setValue(null);
        } finally {
            loadingData = false;
        }
        selectedProjectForUpdate = null;
        tbl_project.getSelectionModel().clearSelection();
        btnUpdate.setDisable(true);
        updateSummary();
    }

    private void loadProjectToForm(Project project) {
        loadingData = true;
        try {
            txt_projectName.setText(project.getPname());
            cmb_projectType.setValue(project.getPtype());
            txt_location.setText(project.getLocation());

            dt_startDate.setValue(project.getStart_date() != null ? project.getStart_date().toLocalDate() : null);
            dt_endDate.setValue(project.getEnd_date() != null ? project.getEnd_date().toLocalDate() : null);

            cb.setSelected(project.isTaxUsed());
            txt_payment.setText(project.getPayment() != null
                    ? project.getPayment().setScale(2, RoundingMode.HALF_UP).toPlainString() : "");

            cmb_customer.setValue(null);
            for (Register r : customers) {
                if (r.getId() == project.getCid()) {
                    cmb_customer.getSelectionModel().select(r);
                    break;
                }
            }
        } finally {
            loadingData = false;
        }
        updateSummary();
    }

    // =====================================================================
    //  Add / Update / Delete
    // =====================================================================
    private void addProjectAction() {
        // prevent adding a new project while editing an existing project
        if (selectedProjectForUpdate != null) {
            showAlert(Alert.AlertType.WARNING, "Warnung",
                    "Sie bearbeiten gerade ein Projekt. Bitte aktualisieren Sie es oder klicken Sie auf „Leeren“, bevor Sie ein neues Projekt hinzufügen.");
            return;
        }

        ProjectData data = readForm();
        if (data == null) return;

        Task<Integer> task = new Task<>() {
            @Override
            protected Integer call() throws Exception {
                return insertProject(data);
            }
        };
        task.setOnSucceeded(e -> afterSave("Das Projekt wurde erfolgreich hinzugefügt!"));
        task.setOnFailed(e -> showAlert(Alert.AlertType.ERROR, "Datenbankfehler", task.getException().getMessage()));
        runAsync(task);
    }

    private void handleUpdate() {
        if (selectedProjectForUpdate == null) {
            showAlert(Alert.AlertType.WARNING, "Keine Auswahl", "Bitte wählen Sie zuerst ein Projekt aus.");
            return;
        }

        ProjectData data = readForm();
        if (data == null) return;

        int projectId = selectedProjectForUpdate.getPid();

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                updateProject(projectId, data);
                return null;
            }
        };
        task.setOnSucceeded(e -> afterSave("Das Projekt wurde erfolgreich aktualisiert!"));
        task.setOnFailed(e -> showAlert(Alert.AlertType.ERROR, "Datenbankfehler", task.getException().getMessage()));
        runAsync(task);
    }

    private void deleteProjectAsync(int id) {
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement pst = conn.prepareStatement("DELETE FROM project WHERE project_id = ?")) {
                    pst.setInt(1, id);
                    pst.executeUpdate();
                }
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            if (selectedProjectForUpdate != null && selectedProjectForUpdate.getPid() == id) {
                clearForm();
            }
            loadProjectTableAsync();
        });
        task.setOnFailed(e -> showAlert(Alert.AlertType.ERROR, "Datenbankfehler", task.getException().getMessage()));
        runAsync(task);
    }

    private void afterSave(String successMessage) {
        loadProjectTableAsync();
        clearForm();
        message.setText(successMessage);
        PauseTransition pause = new PauseTransition(Duration.seconds(3));
        pause.setOnFinished(ev -> message.setText(""));
        pause.play();
    }

    // =====================================================================
    //  Database
    //  (The material / project_material tables and the actual_cost column
    //   stay in the database for future use; this page does not touch them,
    //   except actual_cost which now simply holds the payment.)
    // =====================================================================
    private static final String INSERT_SQL =
            "INSERT INTO project (project_name, customer_id, project_type, project_location, start_date, end_date, "
                    + "actual_cost, payment, tax_used, tax_percentage, tax_amount) VALUES (?,?,?,?,?,?,?,?,?,?,?)";

    private static final String UPDATE_SQL = """
            UPDATE project
            SET project_name = ?, customer_id = ?, project_type = ?, project_location = ?,
                start_date = ?, end_date = ?, actual_cost = ?, payment = ?,
                tax_used = ?, tax_percentage = ?, tax_amount = ?
            WHERE project_id = ?
            """;

    private void bindProject(PreparedStatement pst, ProjectData d) throws SQLException {
        pst.setString(1, d.name());
        pst.setInt(2, d.customerId());
        pst.setString(3, d.type());
        pst.setString(4, d.location());
        pst.setDate(5, Date.valueOf(d.start()));
        pst.setDate(6, Date.valueOf(d.end()));
        pst.setBigDecimal(7, d.payment());      // actual_cost = payment (no material deduction anymore)
        pst.setBigDecimal(8, d.payment());
        pst.setBoolean(9, d.taxUsed());
        pst.setBigDecimal(10, d.taxPercentage());
        pst.setBigDecimal(11, d.taxAmount());
    }

    private int insertProject(ProjectData d) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pst = conn.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
            bindProject(pst, d);
            pst.executeUpdate();
            try (ResultSet rs = pst.getGeneratedKeys()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private void updateProject(int projectId, ProjectData d) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pst = conn.prepareStatement(UPDATE_SQL)) {
            bindProject(pst, d);
            pst.setInt(12, projectId);
            if (pst.executeUpdate() == 0) {
                throw new SQLException("Das Projekt wurde nicht gefunden.");
            }
        }
    }

    // =====================================================================
    //  Loading (table, customers)
    // =====================================================================

    /** Loads the projects, filtered by the current text of the search field. */
    private void loadProjectTableAsync() {
        String keyword = txt_search == null ? "" : txt_search.getText().trim();

        Task<List<Project>> task = new Task<>() {
            @Override
            protected List<Project> call() throws Exception {
                List<Project> projects = new ArrayList<>();
                String sql = """
                        SELECT p.project_id, p.project_name, p.customer_id,
                               CASE WHEN c.id IS NULL THEN 'Gelöschter Kunde'
                                    ELSE TRIM(COALESCE(c.name, '') || ' ' || COALESCE(c.last_name, '')) END AS customer_name,
                               p.project_type, p.project_location, p.start_date, p.end_date,
                               p.payment, p.actual_cost, p.tax_used, p.tax_percentage, p.tax_amount
                        FROM project p
                        LEFT JOIN customer_details c ON p.customer_id = c.id
                        WHERE ? = ''
                           OR p.project_name LIKE ? OR c.name LIKE ? OR c.last_name LIKE ?
                           OR p.project_type LIKE ? OR p.project_location LIKE ?
                        ORDER BY p.project_id DESC
                        """;
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement pst = conn.prepareStatement(sql)) {
                    String like = "%" + keyword + "%";
                    pst.setString(1, keyword);
                    for (int i = 2; i <= 6; i++) pst.setString(i, like);

                    try (ResultSet rs = pst.executeQuery()) {
                        while (rs.next()) {
                            projects.add(new Project(
                                    rs.getInt("project_id"),
                                    rs.getString("project_name"),
                                    rs.getInt("customer_id"),
                                    rs.getString("customer_name"),
                                    rs.getString("project_type"),
                                    rs.getString("project_location"),
                                    rs.getDate("start_date"),
                                    rs.getDate("end_date"),
                                    rs.getBigDecimal("payment"),
                                    rs.getBigDecimal("actual_cost"),
                                    rs.getBoolean("tax_used"),
                                    rs.getBigDecimal("tax_percentage"),
                                    rs.getBigDecimal("tax_amount")
                            ));
                        }
                    }
                }
                return projects;
            }
        };

        task.setOnSucceeded(e -> projectList.setAll(task.getValue()));
        task.setOnFailed(e -> showAlert(Alert.AlertType.ERROR, "Datenbankfehler", task.getException().getMessage()));
        runAsync(task);
    }

    private void loadCustomersAsync() {
        Task<List<Register>> task = new Task<>() {
            @Override
            protected List<Register> call() throws Exception {
                List<Register> list = new ArrayList<>();
                try (Connection conn = DatabaseConnection.getConnection();
                     Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery("SELECT * FROM customer_details")) {

                    while (rs.next()) {
                        list.add(new Register(
                                rs.getInt("id"),
                                rs.getString("name"),
                                rs.getString("last_name"),
                                rs.getString("street"),
                                rs.getString("house_number"),
                                rs.getString("city"),
                                rs.getString("zip"),
                                rs.getString("contact"),
                                rs.getString("email")
                        ));
                    }
                }
                return list;
            }
        };
        task.setOnSucceeded(e -> customers.setAll(task.getValue()));
        runAsync(task);
    }

    // =====================================================================
    //  Table
    // =====================================================================
    private void setupProjectTable() {
        tbl_project.getColumns().clear();

        TableColumn<Project, Integer> pidCol = new TableColumn<>("PID");
        pidCol.setCellValueFactory(new PropertyValueFactory<>("pid"));
        pidCol.setPrefWidth(20);

        TableColumn<Project, String> pnameCol = new TableColumn<>("Projekt Name");
        pnameCol.setCellValueFactory(new PropertyValueFactory<>("pname"));
        pnameCol.setPrefWidth(100);

        TableColumn<Project, Integer> cidCol = new TableColumn<>("CID");
        cidCol.setCellValueFactory(new PropertyValueFactory<>("cid"));
        cidCol.setPrefWidth(20);

        TableColumn<Project, String> cNameCol = new TableColumn<>("Kunde Name");
        cNameCol.setCellValueFactory(new PropertyValueFactory<>("cname"));
        cNameCol.setPrefWidth(120);

        TableColumn<Project, String> ptypeCol = new TableColumn<>("Projektart");
        ptypeCol.setCellValueFactory(new PropertyValueFactory<>("ptype"));
        ptypeCol.setPrefWidth(80);

        TableColumn<Project, String> locationCol = new TableColumn<>("Projektstandort");
        locationCol.setCellValueFactory(new PropertyValueFactory<>("location"));
        locationCol.setPrefWidth(100);

        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");

        TableColumn<Project, Date> sDateCol = new TableColumn<>("Startdatum");
        sDateCol.setCellValueFactory(new PropertyValueFactory<>("start_date"));
        sDateCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Date date, boolean empty) {
                super.updateItem(date, empty);
                setText(empty || date == null ? null : date.toLocalDate().format(formatter));
            }
        });

        TableColumn<Project, Date> eDateCol = new TableColumn<>("Enddatum");
        eDateCol.setCellValueFactory(new PropertyValueFactory<>("end_date"));
        eDateCol.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(Date date, boolean empty) {
                super.updateItem(date, empty);
                setText(empty || date == null ? null : date.toLocalDate().format(formatter));
            }
        });

        TableColumn<Project, BigDecimal> paymentCol = new TableColumn<>("Zahlung €");
        paymentCol.setCellValueFactory(new PropertyValueFactory<>("payment"));
        formatAsCurrency(paymentCol);
        paymentCol.setPrefWidth(100);

        tbl_project.getColumns().addAll(pidCol, pnameCol, cidCol, cNameCol, ptypeCol, locationCol,
                sDateCol, eDateCol, paymentCol);

        tbl_project.setRowFactory(tv -> {
            TableRow<Project> row = new TableRow<>();
            ContextMenu menu = new ContextMenu();
            MenuItem delete = new MenuItem("löschen");
            delete.getStyleClass().add("Warnung");
            delete.setOnAction(e -> {
                Project selected = row.getItem();
                if (selected == null) return;

                Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
                alert.setTitle("Löschen bestätigen");
                alert.setHeaderText("Projekt löschen: " + selected.getPname());
                alert.setContentText("Sind Sie sicher?");

                Optional<ButtonType> result = alert.showAndWait();
                if (result.isPresent() && result.get() == ButtonType.OK) {
                    deleteProjectAsync(selected.getPid());
                }
            });
            menu.getItems().add(delete);

            row.setOnMouseClicked(event -> {
                if (row.isEmpty()) return;

                if (event.getClickCount() == 1 && event.getButton() == MouseButton.PRIMARY) {
                    selectedProjectForUpdate = row.getItem();
                    loadProjectToForm(selectedProjectForUpdate);
                    btnUpdate.setDisable(false);
                }

                if (event.getClickCount() == 2 && event.getButton() == MouseButton.PRIMARY) {
                    Project_Details details = new Project_Details(row.getItem().getPid());
                    SceneManager.showScene(details.getScene());
                } else if (event.getButton() == MouseButton.SECONDARY) {
                    menu.show(row, event.getScreenX(), event.getScreenY());
                }
            });
            return row;
        });
    }

    private void formatAsCurrency(TableColumn<Project, BigDecimal> column) {
        column.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    setText(null);
                } else {
                    setText("€" + value.setScale(2, RoundingMode.HALF_UP));
                }
            }
        });
    }

    // =====================================================================
    //  Helpers
    // =====================================================================
    private void runAsync(Task<?> task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    public Scene getScene() {
        return scene;
    }
}
