package Pages;

import javafx.animation.PauseTransition;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Locale;

public class Setting {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private Scene scene;

    // company
    private TextField txt_companyName, txt_owner, txt_street, txt_zipCity, txt_phone, txt_email, txt_facebook;
    // tax & invoice
    private TextField txt_taxNumber, txt_vatId, txt_taxPercent, txt_paymentDays;
    private TextArea txt_noTaxNote;
    // bank
    private TextField txt_bankName, txt_iban, txt_bic;

    private Label lbl_hint, message;
    private Button btnSave;

    public Setting() {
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

        Label title = new Label("Einstellungen");
        title.getStyleClass().add("page-title");
        header.getChildren().addAll(btnBack, title);

        // ---------- Form fields ----------
        txt_companyName = createTextField("Firmenname");
        txt_owner = createTextField("Vor- und Nachname");
        txt_street = createTextField("Straße und Hausnummer");
        txt_zipCity = createTextField("PLZ und Ort");
        txt_phone = createTextField("+49 ...");
        txt_email = createTextField("name@beispiel.de");
        txt_facebook = createTextField("https://www.facebook.com/...");

        txt_taxNumber = createTextField("z. B. 12/345/67890");
        txt_vatId = createTextField("z. B. DE123456789 (optional)");
        txt_taxPercent = createTextField("19");
        txt_paymentDays = createTextField("14");
        txt_noTaxNote = new TextArea();
        txt_noTaxNote.setPrefRowCount(3);
        txt_noTaxNote.setWrapText(true);
        txt_noTaxNote.getStyleClass().add("primary");
        NeumorphismUtil.apply(txt_noTaxNote, true);

        txt_bankName = createTextField("Name der Bank");
        txt_iban = createTextField("DE00 0000 0000 0000 0000 00");
        txt_bic = createTextField("BIC");

        // ---------- Sections ----------
        GridPane companyGrid = createGrid();
        addRow(companyGrid, 0, "Firmenname *", txt_companyName);
        addRow(companyGrid, 1, "Inhaber/in", txt_owner);
        addRow(companyGrid, 2, "Straße & Hausnummer *", txt_street);
        addRow(companyGrid, 3, "PLZ & Ort *", txt_zipCity);
        addRow(companyGrid, 4, "Telefon", txt_phone);
        addRow(companyGrid, 5, "E-Mail", txt_email);
        addRow(companyGrid, 6, "Facebook-Link", txt_facebook);

        GridPane taxGrid = createGrid();
        addRow(taxGrid, 0, "Steuernummer *", txt_taxNumber);
        addRow(taxGrid, 1, "USt-IdNr.", txt_vatId);
        addRow(taxGrid, 2, "Steuersatz (MwSt.) in %", txt_taxPercent);
        addRow(taxGrid, 3, "Zahlungsziel (Tage)", txt_paymentDays);
        addRow(taxGrid, 4, "Hinweis ohne Steuer", txt_noTaxNote);

        GridPane bankGrid = createGrid();
        addRow(bankGrid, 0, "Bank", txt_bankName);
        addRow(bankGrid, 1, "IBAN", txt_iban);
        addRow(bankGrid, 2, "BIC", txt_bic);

        lbl_hint = new Label("⚠ Es sind noch Beispielwerte eingetragen. Bitte vervollständigen Sie Ihre Firmendaten, "
                + "bevor Sie Rechnungen versenden.");
        lbl_hint.setWrapText(true);
        lbl_hint.setStyle("-fx-text-fill: #B45309; -fx-font-weight: bold;");

        VBox content = new VBox(20,
                lbl_hint,
                section("Firmendaten",
                        "Erscheinen auf der Rechnung und auf der Startseite. Felder mit * sind Pflicht.",
                        companyGrid),
                section("Steuer & Rechnung",
                        "Der Steuersatz wird bei Projekten mit Steuer auf die Zahlung aufgeschlagen (zzgl.). "
                                + "Auf der Rechnung ist eine Steuernummer oder USt-IdNr. Pflicht (§ 14 UStG).",
                        taxGrid),
                section("Bankverbindung",
                        "Wird in der Fußzeile der Rechnung angezeigt.",
                        bankGrid));
        content.setPadding(new Insets(20));
        content.setMaxWidth(900);

        HBox centered = new HBox(content);
        centered.setAlignment(Pos.TOP_CENTER);
        HBox.setHgrow(content, Priority.ALWAYS);

        ScrollPane scrollPane = new ScrollPane(centered);
        scrollPane.getStyleClass().add("scroll-pane");
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(false);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        // ---------- Buttons (always visible at the bottom) ----------
        btnSave = new Button("Speichern");
        btnSave.getStyleClass().add("button-save");
        btnSave.setOnAction(e -> save());

        Button btnReset = new Button("Änderungen verwerfen");
        btnReset.getStyleClass().add("button-update");
        btnReset.setOnAction(e -> fillForm(CompanySettings.current(), currentTaxFraction()));

        HBox buttons = new HBox(15, btnSave, btnReset);
        buttons.setAlignment(Pos.CENTER);

        message = new Label();
        message.getStyleClass().add("success-message");

        VBox bottom = new VBox(5, buttons, message);
        bottom.setAlignment(Pos.CENTER);
        bottom.setPadding(new Insets(10, 0, 0, 0));

        BorderPane.setMargin(header, new Insets(0, 0, 10, 0));
        root.setTop(header);
        root.setCenter(scrollPane);
        root.setBottom(bottom);

        scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());

        fillForm(CompanySettings.current(), currentTaxFraction());
    }

    // =====================================================================
    //  UI helpers
    // =====================================================================
    private TextField createTextField(String prompt) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.getStyleClass().add("primary");
        NeumorphismUtil.apply(tf, true);
        tf.setMaxWidth(Double.MAX_VALUE);
        return tf;
    }

    private GridPane createGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(15);
        grid.setVgap(12);

        ColumnConstraints labelColumn = new ColumnConstraints();
        labelColumn.setMinWidth(190);
        labelColumn.setPrefWidth(220);
        ColumnConstraints fieldColumn = new ColumnConstraints();
        fieldColumn.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labelColumn, fieldColumn);
        return grid;
    }

    private void addRow(GridPane grid, int row, String labelText, Control field) {
        Label label = new Label(labelText);
        label.setStyle("-fx-font-weight: bold;");
        grid.add(label, 0, row);
        grid.add(field, 1, row);
        GridPane.setHgrow(field, Priority.ALWAYS);
    }

    private VBox section(String titleText, String description, GridPane grid) {
        Label title = new Label(titleText);
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        Label desc = new Label(description);
        desc.setWrapText(true);
        desc.setStyle("-fx-font-size: 12px; -fx-opacity: 0.7;");

        VBox box = new VBox(12, title, desc, grid);
        box.setPadding(new Insets(20));
        box.setStyle("-fx-background-color: -main-color; -fx-background-radius: 12;");
        NeumorphismUtil.apply(box, false);
        return box;
    }

    private void showMessage(String text) {
        message.setText(text);
        PauseTransition pause = new PauseTransition(Duration.seconds(3));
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

    /** Shows a warning and puts the cursor into the field that needs to be fixed. */
    private void warn(Control field, String title, String msg) {
        showAlert(Alert.AlertType.WARNING, title, msg);
        if (field != null) field.requestFocus();
    }

    private void runAsync(Task<?> task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    // =====================================================================
    //  Form <-> data
    // =====================================================================
    private BigDecimal currentTaxFraction() {
        BigDecimal fraction = Config.getPercentage();
        return fraction == null ? BigDecimal.ZERO : fraction;
    }

    /** 0.19 -> "19", 0.075 -> "7,5" */
    private String percentText(BigDecimal fraction) {
        return fraction.multiply(HUNDRED).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private void fillForm(CompanySettings s, BigDecimal taxFraction) {
        txt_companyName.setText(s.companyName());
        txt_owner.setText(s.ownerName());
        txt_street.setText(s.street());
        txt_zipCity.setText(s.zipCity());
        txt_phone.setText(s.phone());
        txt_email.setText(s.email());
        txt_facebook.setText(s.facebookUrl());

        txt_taxNumber.setText(s.taxNumber());
        txt_vatId.setText(s.vatId());
        txt_taxPercent.setText(percentText(taxFraction));
        txt_paymentDays.setText(String.valueOf(s.paymentDays()));
        txt_noTaxNote.setText(s.noTaxNote());

        txt_bankName.setText(s.bankName());
        txt_iban.setText(s.iban());
        txt_bic.setText(s.bic());

        lbl_hint.setVisible(s.hasPlaceholders());
        lbl_hint.setManaged(s.hasPlaceholders());
    }

    /** Tax rate as a fraction (19 -> 0.19), or null if the input is invalid. */
    private BigDecimal parseTaxFraction() {
        String text = txt_taxPercent.getText().trim().replace(',', '.');
        try {
            BigDecimal value = new BigDecimal(text);
            if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(HUNDRED) > 0) {
                warn(txt_taxPercent, "Ungültige Eingabe", "Bitte geben Sie einen Steuersatz zwischen 0 und 100 ein.");
                return null;
            }
            return value.divide(HUNDRED);
        } catch (NumberFormatException e) {
            warn(txt_taxPercent, "Ungültige Eingabe", "Bitte geben Sie einen gültigen numerischen Steuersatz ein.");
            return null;
        }
    }

    /** Validates the form. Returns null (after showing a message) if something is wrong. */
    private CompanySettings readSettings() {
        String companyName = txt_companyName.getText().trim();
        String street = txt_street.getText().trim();
        String zipCity = txt_zipCity.getText().trim();
        String taxNumber = txt_taxNumber.getText().trim();
        String vatId = txt_vatId.getText().trim();
        String email = txt_email.getText().trim();
        String facebook = txt_facebook.getText().trim();
        String iban = formatIban(txt_iban.getText());
        String bic = txt_bic.getText().trim().replace(" ", "").toUpperCase(Locale.ROOT);
        String note = txt_noTaxNote.getText().trim();

        if (companyName.isEmpty()) {
            warn(txt_companyName, "Pflichtfeld", "Bitte geben Sie den Firmennamen ein.");
            return null;
        }
        if (street.isEmpty()) {
            warn(txt_street, "Pflichtfeld", "Bitte geben Sie Straße und Hausnummer ein.");
            return null;
        }
        if (zipCity.isEmpty()) {
            warn(txt_zipCity, "Pflichtfeld", "Bitte geben Sie PLZ und Ort ein.");
            return null;
        }
        if (taxNumber.isEmpty() && vatId.isEmpty()) {
            warn(txt_taxNumber, "Pflichtfeld",
                    "Auf einer Rechnung muss die Steuernummer oder die USt-IdNr. stehen (§ 14 UStG).");
            return null;
        }
        if (!email.isEmpty() && !email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            warn(txt_email, "Ungültige E-Mail", "Bitte geben Sie eine gültige E-Mail-Adresse ein.");
            return null;
        }
        if (!facebook.isEmpty() && !facebook.matches("(?i)https?://\\S+")) {
            warn(txt_facebook, "Ungültiger Link", "Der Link muss mit http:// oder https:// beginnen.");
            return null;
        }
        // the example IBAN may stay untouched; anything else must be a real IBAN
        if (!iban.isEmpty() && !iban.equals(CompanySettings.defaults().iban()) && !isValidIban(iban)) {
            warn(txt_iban, "Ungültige IBAN", "Bitte prüfen Sie die IBAN (Länge und Prüfziffer stimmen nicht).");
            return null;
        }
        if (!bic.isEmpty() && !bic.equals(CompanySettings.defaults().bic())
                && !bic.matches("[A-Z]{6}[A-Z0-9]{2}([A-Z0-9]{3})?")) {
            warn(txt_bic, "Ungültige BIC", "Die BIC hat 8 oder 11 Zeichen.");
            return null;
        }

        int paymentDays;
        try {
            paymentDays = Integer.parseInt(txt_paymentDays.getText().trim());
            if (paymentDays < 0 || paymentDays > 365) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            warn(txt_paymentDays, "Ungültige Eingabe", "Das Zahlungsziel muss eine ganze Zahl zwischen 0 und 365 sein.");
            return null;
        }

        if (note.length() > 500) {
            warn(txt_noTaxNote, "Text zu lang", "Der Hinweistext darf höchstens 500 Zeichen haben.");
            return null;
        }

        return new CompanySettings(companyName, txt_owner.getText(), street, zipCity,
                txt_phone.getText(), email, facebook, taxNumber, vatId,
                txt_bankName.getText(), iban, bic, paymentDays, note);
    }

    private void save() {
        BigDecimal taxFraction = parseTaxFraction();
        if (taxFraction == null) return;

        CompanySettings settings = readSettings();
        if (settings == null) return;

        btnSave.setDisable(true);

        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                CompanySettings.save(settings);
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            Config.setPercentage(taxFraction);
            fillForm(settings, taxFraction);          // shows the cleaned-up values (e.g. grouped IBAN)
            btnSave.setDisable(false);
            showMessage("Einstellungen wurden gespeichert ✔");
        });
        task.setOnFailed(e -> {
            btnSave.setDisable(false);
            showAlert(Alert.AlertType.ERROR, "Datenbankfehler", task.getException().getMessage());
        });
        runAsync(task);
    }

    // =====================================================================
    //  IBAN
    // =====================================================================
    /** "de89370400440532013000" -> "DE89 3704 0044 0532 0130 00" */
    private String formatIban(String input) {
        String compact = input == null ? "" : input.replace(" ", "").toUpperCase(Locale.ROOT);
        return compact.replaceAll("(.{4})(?=.)", "$1 ");
    }

    /** Format check plus the standard mod-97 check digit test. */
    private boolean isValidIban(String iban) {
        String s = iban.replace(" ", "").toUpperCase(Locale.ROOT);
        if (!s.matches("[A-Z]{2}\\d{2}[A-Z0-9]{11,30}")) return false;
        if (s.startsWith("DE") && s.length() != 22) return false;

        String rearranged = s.substring(4) + s.substring(0, 4);
        StringBuilder digits = new StringBuilder();
        for (char c : rearranged.toCharArray()) {
            digits.append(Character.isDigit(c) ? String.valueOf(c) : String.valueOf(c - 'A' + 10));
        }
        return new BigInteger(digits.toString()).mod(BigInteger.valueOf(97)).intValue() == 1;
    }

    public Scene getScene() {
        return scene;
    }
}
