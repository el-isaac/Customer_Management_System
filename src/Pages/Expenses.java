package Pages;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class Expenses {

    private Scene scene;

    private TextField txt_description, txt_amount, txt_search;
    private ComboBox<String> cmb_category, cmb_paymentMethod;
    private DatePicker dp_date;
    private TextArea txt_notes;

    private TableView<Expense> table;
    private ObservableList<Expense> expenseList = FXCollections.observableArrayList();
    private Label message;

    public Expenses() {
        initializeComponents();
    }

    private void initializeComponents() {
        BorderPane root = new BorderPane();
        root.getStyleClass().add("root");
        root.setPadding(new Insets(20));

        // ---------- TOP BAR ----------
        HBox topBar = new HBox(20);
        topBar.setPadding(new Insets(10));
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.getStyleClass().add("primary");
        NeumorphismUtil.apply(topBar, false);

        Label title = new Label("Ausgaben verwalten");
        title.getStyleClass().add("page-title");

        Button btnHome = new Button("← Home");
        btnHome.getStyleClass().add("back-button");
        btnHome.setOnAction(e -> SceneManager.showScene(new HomePage().getScene()));

        txt_search = createTextField("Suchen...");
        txt_search.setMaxWidth(300);
        txt_search.setMinWidth(200);
        txt_search.textProperty().addListener((observable, oldValue, newValue) -> loadExpensesAsync());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        topBar.getChildren().addAll(btnHome, title, spacer, txt_search);

        // ---------- LEFT FORM ----------
        VBox form = new VBox(15);
        form.setPadding(new Insets(30));
        form.setPrefWidth(350);
        form.getStyleClass().add("primary");
        VBox.setVgrow(form, Priority.ALWAYS);
        NeumorphismUtil.apply(form, false);

        txt_description = createTextField("Beschreibung");

        cmb_category = new ComboBox<>(FXCollections.observableArrayList(
                "Material", "Miete", "Gehälter", "Transport", "Strom / Wasser",
                "Büro", "Wartung", "Sonstiges"));
        styleControl(cmb_category, "Kategorie");

        txt_amount = createTextField("Betrag €");

        dp_date = new DatePicker(LocalDate.now());
        styleControl(dp_date, "Datum");

        cmb_paymentMethod = new ComboBox<>(FXCollections.observableArrayList(
                "Bar", "Karte", "Überweisung", "PayPal"));
        styleControl(cmb_paymentMethod, "Zahlungsart");

        txt_notes = new TextArea();
        txt_notes.setPromptText("Notizen (optional)");
        txt_notes.setPrefRowCount(3);
        txt_notes.setWrapText(true);
        txt_notes.getStyleClass().add("primary");
        NeumorphismUtil.apply(txt_notes, true);

        HBox buttonBar = new HBox(10);
        buttonBar.setAlignment(Pos.CENTER);
        Button btnAdd = new Button("Hinzufügen");
        Button btnUpdate = new Button("Aktualisieren");
        Button btnDelete = new Button("Löschen");
        Button btnClear = new Button("Leeren");

        btnAdd.getStyleClass().add("button-save");
        btnUpdate.getStyleClass().add("button-update");
        btnDelete.getStyleClass().add("button-danger");
        btnClear.getStyleClass().add("button-update");

        buttonBar.getChildren().addAll(btnAdd, btnUpdate, btnDelete, btnClear);

        message = new Label();
        message.getStyleClass().add("success-message");

        form.getChildren().addAll(txt_description, cmb_category, txt_amount, dp_date,
                cmb_paymentMethod, txt_notes, buttonBar, message);

        // ---------- RIGHT TABLE ----------
        table = new TableView<>();
        table.setPrefWidth(600);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.getStyleClass().add("table-view");
        NeumorphismUtil.apply(table, true);

        TableColumn<Expense, Integer> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(new PropertyValueFactory<>("id"));

        TableColumn<Expense, String> descCol = new TableColumn<>("Beschreibung");
        descCol.setCellValueFactory(new PropertyValueFactory<>("description"));

        TableColumn<Expense, String> categoryCol = new TableColumn<>("Kategorie");
        categoryCol.setCellValueFactory(new PropertyValueFactory<>("category"));

        TableColumn<Expense, BigDecimal> amountCol = new TableColumn<>("Betrag €");
        amountCol.setCellValueFactory(new PropertyValueFactory<>("amount"));
        formatAsCurrency(amountCol);

        TableColumn<Expense, LocalDate> dateCol = new TableColumn<>("Datum");
        dateCol.setCellValueFactory(new PropertyValueFactory<>("expenseDate"));
        formatAsDate(dateCol);

        TableColumn<Expense, String> paymentCol = new TableColumn<>("Zahlungsart");
        paymentCol.setCellValueFactory(new PropertyValueFactory<>("paymentMethod"));

        table.getColumns().addAll(idCol, descCol, categoryCol, amountCol, dateCol, paymentCol);
        table.setItems(expenseList);

        loadExpensesAsync();

        // ---------- EVENTS ----------
        table.setOnMouseClicked(e -> {
            Expense selected = table.getSelectionModel().getSelectedItem();
            if (selected != null) {
                txt_description.setText(selected.getDescription());
                cmb_category.setValue(selected.getCategory());
                txt_amount.setText(String.valueOf(selected.getAmount()));
                dp_date.setValue(selected.getExpenseDate());
                cmb_paymentMethod.setValue(selected.getPaymentMethod());
                txt_notes.setText(selected.getNotes());
            }
        });

        btnAdd.setOnAction(e -> addExpenseAsync());
        btnUpdate.setOnAction(e -> updateExpenseAsync());
        btnDelete.setOnAction(e -> deleteExpenseAsync());
        btnClear.setOnAction(e -> {
            table.getSelectionModel().clearSelection();
            clearForm();
        });

        // ---------- LAYOUT ----------
        HBox content = new HBox(20, form, table);
        content.setPadding(new Insets(20));
        content.setFillHeight(true);

        HBox.setHgrow(form, Priority.ALWAYS);
        HBox.setHgrow(table, Priority.ALWAYS);

        root.setTop(topBar);
        root.setCenter(content);

        scene = new Scene(root);

        // Responsive bindings
        form.prefWidthProperty().bind(scene.widthProperty().multiply(0.25));
        table.prefWidthProperty().bind(scene.widthProperty().subtract(form.prefWidthProperty()).subtract(40));
        table.prefHeightProperty().bind(scene.heightProperty().subtract(topBar.heightProperty()).subtract(30));

        // Apply CSS
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());
    }

    // ---------- Helpers ----------
    private TextField createTextField(String prompt) {
        TextField tf = new TextField();
        tf.getStyleClass().add("primary");
        NeumorphismUtil.apply(tf, true);
        tf.setPromptText(prompt);
        return tf;
    }

    private void styleControl(Control control, String prompt) {
        control.getStyleClass().add("primary");
        NeumorphismUtil.apply(control, true);
        if (control instanceof ComboBox<?> cb) {
            cb.setPromptText(prompt);
            cb.setMaxWidth(Double.MAX_VALUE);
        } else if (control instanceof DatePicker dp) {
            dp.setPromptText(prompt);
            dp.setMaxWidth(Double.MAX_VALUE);
        }
    }

    private void clearForm() {
        txt_description.clear();
        cmb_category.setValue(null);
        txt_amount.clear();
        dp_date.setValue(LocalDate.now());
        cmb_paymentMethod.setValue(null);
        txt_notes.clear();
    }

    private void showMessage(String msg) {
        message.setText(msg);
        javafx.animation.PauseTransition pause =
                new javafx.animation.PauseTransition(javafx.util.Duration.seconds(3));
        pause.setOnFinished(e -> message.setText(""));
        pause.play();
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    /** Called after add / update / delete: reset form + selection and reload the table. */
    private void afterChange(String successMessage) {
        showMessage(successMessage);
        table.getSelectionModel().clearSelection();
        clearForm();
        loadExpensesAsync();
    }

    /** Reads the amount (accepts "12,50" and "12.50"). Returns null if invalid or not > 0. */
    private BigDecimal parseAmount(String text) {
        try {
            BigDecimal value = new BigDecimal(text.trim().replace(',', '.'));
            if (value.signum() <= 0) return null;
            return value.setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Expense mapRow(ResultSet rs) throws SQLException {
        Date sqlDate = rs.getDate("expense_date");
        return new Expense(
                rs.getInt("id"),
                rs.getString("description"),
                rs.getString("category"),
                rs.getBigDecimal("amount"),
                sqlDate != null ? sqlDate.toLocalDate() : null,
                rs.getString("payment_method"),
                rs.getString("notes")
        );
    }

    // ---------- Database Operations (Async) ----------

    /** Loads all expenses, filtered by the current text in the search field. */
    private void loadExpensesAsync() {
        String keyword = txt_search == null ? "" : txt_search.getText().trim();

        Task<ObservableList<Expense>> task = new Task<>() {
            @Override
            protected ObservableList<Expense> call() throws Exception {
                ObservableList<Expense> list = FXCollections.observableArrayList();
                String sql = """
                        SELECT * FROM expenses
                        WHERE description LIKE ? OR category LIKE ? OR payment_method LIKE ?
                        ORDER BY expense_date DESC, id DESC
                        """;
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement ps = conn.prepareStatement(sql)) {
                    String like = "%" + keyword + "%";
                    ps.setString(1, like);
                    ps.setString(2, like);
                    ps.setString(3, like);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            list.add(mapRow(rs));
                        }
                    }
                }
                return list;
            }
        };

        task.setOnSucceeded(e -> expenseList.setAll(task.getValue()));
        task.setOnFailed(e -> showAlert(Alert.AlertType.ERROR, "Datenbankfehler",
                task.getException().getMessage()));

        new Thread(task).start();
    }

    // ---------- Add Expense ----------
    private void addExpenseAsync() {

        // prevent adding a new expense while editing an existing one
        if (table.getSelectionModel().getSelectedItem() != null) {
            showAlert(Alert.AlertType.WARNING, "Warnung",
                    "Sie bearbeiten gerade eine Ausgabe. Bitte aktualisieren, löschen oder leeren Sie das Formular, bevor Sie eine neue Ausgabe hinzufügen.");
            return;
        }

        Expense input = readForm(0);
        if (input == null) return;

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                             "INSERT INTO expenses (description, category, amount, expense_date, payment_method, notes) VALUES (?, ?, ?, ?, ?, ?)")) {
                    ps.setString(1, input.getDescription());
                    ps.setString(2, input.getCategory());
                    ps.setBigDecimal(3, input.getAmount());
                    ps.setDate(4, Date.valueOf(input.getExpenseDate()));
                    ps.setString(5, input.getPaymentMethod());
                    ps.setString(6, input.getNotes());
                    ps.executeUpdate();
                }
                return null;
            }
        };

        task.setOnSucceeded(e -> afterChange("Die Ausgabe wurde erfolgreich hinzugefügt!"));
        task.setOnFailed(e -> showAlert(Alert.AlertType.ERROR, "Datenbankfehler",
                task.getException().getMessage()));

        new Thread(task).start();
    }

    // ---------- Update Expense ----------
    private void updateExpenseAsync() {
        Expense selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Keine Auswahl", "Bitte wählen Sie zuerst eine Ausgabe aus.");
            return;
        }

        Expense input = readForm(selected.getId());
        if (input == null) return;

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement ps = conn.prepareStatement(
                             "UPDATE expenses SET description=?, category=?, amount=?, expense_date=?, payment_method=?, notes=? WHERE id=?")) {
                    ps.setString(1, input.getDescription());
                    ps.setString(2, input.getCategory());
                    ps.setBigDecimal(3, input.getAmount());
                    ps.setDate(4, Date.valueOf(input.getExpenseDate()));
                    ps.setString(5, input.getPaymentMethod());
                    ps.setString(6, input.getNotes());
                    ps.setInt(7, input.getId());
                    ps.executeUpdate();
                }
                return null;
            }
        };

        task.setOnSucceeded(e -> afterChange("Die Ausgabe wurde erfolgreich aktualisiert!"));
        task.setOnFailed(e -> showAlert(Alert.AlertType.ERROR, "Datenbankfehler",
                task.getException().getMessage()));

        new Thread(task).start();
    }

    // ---------- Delete Expense ----------
    private void deleteExpenseAsync() {
        Expense selected = table.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.WARNING, "Keine Auswahl", "Bitte wählen Sie zuerst eine Ausgabe aus.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Möchten Sie diese Ausgabe wirklich löschen?", ButtonType.YES, ButtonType.NO);
        confirm.showAndWait();
        if (confirm.getResult() != ButtonType.YES) return;

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement ps = conn.prepareStatement("DELETE FROM expenses WHERE id=?")) {
                    ps.setInt(1, selected.getId());
                    ps.executeUpdate();
                }
                return null;
            }
        };

        task.setOnSucceeded(e -> afterChange("Die Ausgabe wurde erfolgreich gelöscht!"));
        task.setOnFailed(e -> showAlert(Alert.AlertType.ERROR, "Datenbankfehler",
                task.getException().getMessage()));

        new Thread(task).start();
    }

    /** Validates the form. Returns an Expense with the given id, or null (after showing a warning). */
    private Expense readForm(int id) {
        String description = txt_description.getText().trim();
        String category = cmb_category.getValue();
        LocalDate date = dp_date.getValue();

        if (description.isEmpty() || category == null || date == null || txt_amount.getText().trim().isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Ungültige Eingabe",
                    "Beschreibung, Kategorie, Betrag und Datum sind Pflichtfelder.");
            return null;
        }

        BigDecimal amount = parseAmount(txt_amount.getText());
        if (amount == null) {
            showAlert(Alert.AlertType.ERROR, "Ungültige Eingabe",
                    "Der Betrag muss eine gültige Zahl größer als 0 sein.");
            return null;
        }

        return new Expense(id, description, category, amount, date,
                cmb_paymentMethod.getValue(), txt_notes.getText().trim());
    }

    private void formatAsCurrency(TableColumn<Expense, BigDecimal> column) {
        column.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) {
                    setText(null);
                } else {
                    setText(value.setScale(2, RoundingMode.HALF_UP) + " €");
                }
            }
        });
    }

    private void formatAsDate(TableColumn<Expense, LocalDate> column) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");
        column.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(LocalDate value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : formatter.format(value));
            }
        });
    }

    public Scene getScene() {
        return scene;
    }
}
