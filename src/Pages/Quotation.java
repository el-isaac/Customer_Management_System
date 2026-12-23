package Pages;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.ComboBoxTableCell;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.util.Callback;
import javafx.util.Duration;
import javafx.util.StringConverter;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URL;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Angebot (quotation): fill in the details, edit the positions and save it as a PDF.
 * Nothing is stored in the database. The company data comes from the settings page.
 */
public class Quotation {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final int DEFAULT_VALID_DAYS = 30;
    private static final List<String> UNITS = List.of("psch.", "Std.", "Stk.", "m²", "m", "kg", "l");

    // =====================================================================
    //  Model
    // =====================================================================

    /** One position of the quotation (editable in the table). */
    public static class QuoteLine {
        private final StringProperty description = new SimpleStringProperty("");
        private final ObjectProperty<BigDecimal> quantity = new SimpleObjectProperty<>(BigDecimal.ONE);
        private final StringProperty unit = new SimpleStringProperty("Stk.");
        private final ObjectProperty<BigDecimal> unitPrice = new SimpleObjectProperty<>(BigDecimal.ZERO);

        public QuoteLine() {
        }

        public QuoteLine(String description, BigDecimal quantity, String unit, BigDecimal unitPrice) {
            this.description.set(description == null ? "" : description);
            this.quantity.set(quantity == null ? BigDecimal.ONE : quantity);
            this.unit.set(unit == null ? "" : unit);
            this.unitPrice.set(unitPrice == null ? BigDecimal.ZERO : unitPrice);
        }

        public StringProperty descriptionProperty() { return description; }
        public ObjectProperty<BigDecimal> quantityProperty() { return quantity; }
        public StringProperty unitProperty() { return unit; }
        public ObjectProperty<BigDecimal> unitPriceProperty() { return unitPrice; }

        public String getDescription() { return description.get(); }
        public BigDecimal getQuantity() { return quantity.get(); }
        public String getUnit() { return unit.get(); }
        public BigDecimal getUnitPrice() { return unitPrice.get(); }

        public void setDescription(String value) { description.set(value); }
        public void setQuantity(BigDecimal value) { quantity.set(value); }
        public void setUnit(String value) { unit.set(value); }
        public void setUnitPrice(BigDecimal value) { unitPrice.set(value); }

        public BigDecimal total() {
            return quantity.get().multiply(unitPrice.get()).setScale(2, RoundingMode.HALF_UP);
        }
    }

    /** A position as printed in the PDF. */
    private record PdfLine(String description, BigDecimal quantity, String unit,
                           BigDecimal unitPrice, BigDecimal total) {
    }

    /** Validated content of the form = everything the PDF needs. taxPercent is e.g. 19 (= 19 %). */
    private record QuoteData(String number, String customerName, String customerStreet, String customerCity,
                             String subject, LocalDate date, LocalDate validUntil,
                             String execution, String notes,
                             boolean taxUsed, BigDecimal taxPercent, List<PdfLine> lines) {
    }

    // =====================================================================
    //  Fields
    // =====================================================================
    private Scene scene;

    private ComboBox<Register> cmb_customer;
    private ComboBox<Item> cmb_material;
    private TextField txt_number, txt_recipient, txt_street, txt_zipCity, txt_subject, txt_execution;
    private DatePicker dp_date, dp_valid;
    private TextArea txt_notes;
    private CheckBox cb_tax;
    private TableView<QuoteLine> tbl_lines;
    private Label lbl_net, lbl_tax, lbl_gross, lbl_barTotal, message;
    private Button btnPdf;
    private TextField txt_itemDesc, txt_itemQty, txt_itemPrice;
    private ComboBox<String> cmb_itemUnit;

    private final ObservableList<Register> customers = FXCollections.observableArrayList();
    private final ObservableList<Item> materials = FXCollections.observableArrayList();
    private final ObservableList<QuoteLine> lines;

    private boolean resetting = false;

    public Quotation() {
        // changes inside a position (quantity, price, ...) must also update the totals
        Callback<QuoteLine, Observable[]> extractor = l -> new Observable[]{
                l.descriptionProperty(), l.quantityProperty(), l.unitProperty(), l.unitPriceProperty()};
        lines = FXCollections.observableArrayList(extractor);

        initializeComponents();
        clearForm();
    }

    // =====================================================================
    //  UI
    // =====================================================================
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

        Label title = new Label("Angebot erstellen");
        title.getStyleClass().add("page-title");
        header.getChildren().addAll(btnBack, title);

        // ---------- Section 1: recipient ----------
        cmb_customer = new ComboBox<>(customers);
        NeumorphismUtil.apply(cmb_customer, false);
        cmb_customer.setPromptText("Kunde aus der Kundenliste übernehmen …");
        cmb_customer.getStyleClass().add("primary");
        cmb_customer.setMaxWidth(Double.MAX_VALUE);
        cmb_customer.setConverter(new StringConverter<Register>() {
            @Override
            public String toString(Register customer) {
                return customer == null ? null : customer.getName() + " " + customer.getLastName();
            }

            @Override
            public Register fromString(String string) {
                return null;
            }
        });
        cmb_customer.setOnAction(e -> fillRecipientFromCustomer());

        txt_recipient = createTextField("Name / Firma");
        txt_street = createTextField("Straße und Hausnummer");
        txt_zipCity = createTextField("PLZ und Ort");

        GridPane recipientGrid = createGrid();
        addRow(recipientGrid, 0, "Name / Firma *", txt_recipient);
        addRow(recipientGrid, 1, "Straße & Nr.", txt_street);
        addRow(recipientGrid, 2, "PLZ & Ort", txt_zipCity);

        VBox recipientSection = section("Empfänger",
                "Sie können die Daten direkt eintragen oder einen vorhandenen Kunden übernehmen.",
                cmb_customer, recipientGrid);

        // ---------- Section 2: quotation data ----------
        txt_number = createTextField("AN-...");
        txt_subject = createTextField("z. B. Fensterreinigung Bürogebäude");
        txt_execution = createTextField("optional, z. B. voraussichtlich KW 12");

        dp_date = createDatePicker();
        dp_valid = createDatePicker();
        dp_date.valueProperty().addListener((obs, oldDate, newDate) -> {
            // keep "gültig bis" 30 days after the date, as long as it was not changed by hand
            LocalDate valid = dp_valid.getValue();
            if (!resetting && oldDate != null && newDate != null && valid != null
                    && valid.equals(oldDate.plusDays(DEFAULT_VALID_DAYS))) {
                dp_valid.setValue(newDate.plusDays(DEFAULT_VALID_DAYS));
            }
        });

        GridPane dataGrid = createGrid();
        addRow(dataGrid, 0, "Angebotsnummer *", txt_number);
        addRow(dataGrid, 1, "Betreff *", txt_subject);
        addRow(dataGrid, 2, "Angebotsdatum", dp_date);
        addRow(dataGrid, 3, "Gültig bis", dp_valid);
        addRow(dataGrid, 4, "Ausführungszeitraum", txt_execution);

        VBox dataSection = section("Angebot",
                "Die Angebotsnummer wird vorgeschlagen und kann geändert werden.", dataGrid);

        // ---------- Section 3: positions ----------
        cmb_material = new ComboBox<>(materials);
        NeumorphismUtil.apply(cmb_material, false);
        cmb_material.getStyleClass().add("primary");
        cmb_material.setPromptText("Material aus der Materialliste als Position hinzufügen …");
        cmb_material.setMaxWidth(Double.MAX_VALUE);
        cmb_material.setConverter(new StringConverter<Item>() {
            @Override
            public String toString(Item item) {
                return item == null ? null : item.getName();
            }

            @Override
            public Item fromString(String string) {
                return null;
            }
        });
        cmb_material.setOnAction(e -> addMaterialLine());

        tbl_lines = buildLinesTable();

        // quick entry for a new position: description, quantity, unit and price
        txt_itemDesc = createTextField("Beschreibung (z. B. Fensterreinigung)");
        txt_itemQty = createTextField("Menge");
        txt_itemQty.setPrefWidth(80);
        txt_itemQty.setMaxWidth(80);
        cmb_itemUnit = new ComboBox<>(FXCollections.observableArrayList(UNITS));
        cmb_itemUnit.getStyleClass().add("primary");
        NeumorphismUtil.apply(cmb_itemUnit, false);
        cmb_itemUnit.setPrefWidth(100);
        txt_itemPrice = createTextField("Preis netto €");
        txt_itemPrice.setPrefWidth(130);
        txt_itemPrice.setMaxWidth(130);
        txt_itemDesc.setOnAction(e -> txt_itemPrice.requestFocus());
        txt_itemPrice.setOnAction(e -> addPositionFromForm());          // Enter adds the position

        HBox itemRow = new HBox(10, txt_itemDesc, txt_itemQty, cmb_itemUnit, txt_itemPrice);
        HBox.setHgrow(txt_itemDesc, Priority.ALWAYS);
        itemRow.setAlignment(Pos.CENTER_LEFT);

        Label lblNewItem = new Label("Neue Position:  Beschreibung · Menge · Einheit · Einzelpreis (netto)");
        lblNewItem.setStyle("-fx-font-weight: bold;");

        Button btnAddItem = new Button("Position hinzufügen");
        btnAddItem.getStyleClass().add("button-save");
        btnAddItem.setOnAction(e -> addPositionFromForm());

        Button btnRemoveLine = new Button("Markierte Position entfernen");
        btnRemoveLine.getStyleClass().add("button-danger");
        btnRemoveLine.setOnAction(e -> removeSelectedLine());

        HBox itemButtons = new HBox(10, btnAddItem, btnRemoveLine);
        itemButtons.setAlignment(Pos.CENTER_LEFT);

        VBox positionsSection = section("Positionen und Preis",
                "Beschreibung, Menge, Einheit und Preis eintragen und auf „Position hinzufügen“ klicken. "
                        + "Für einen Pauschalpreis: Menge 1, Einheit „psch.“ und den Preis eintragen. "
                        + "Die Summe wird automatisch berechnet. Zellen in der Tabelle lassen sich per Doppelklick ändern.",
                lblNewItem, itemRow, itemButtons, cmb_material, tbl_lines);

        // ---------- Section 4: totals and notes ----------
        cb_tax = new CheckBox("zzgl. Steuer (MwSt. " + percentText() + ")");
        cb_tax.getStyleClass().add("primary");
        NeumorphismUtil.apply(cb_tax, false);
        cb_tax.setOnAction(e -> updateSummary());

        lbl_net = new Label();
        lbl_net.getStyleClass().add("label");
        lbl_tax = new Label();
        lbl_tax.getStyleClass().add("label");
        lbl_gross = new Label();
        lbl_gross.getStyleClass().add("total-label");
        NeumorphismUtil.apply(lbl_gross, false);

        txt_notes = new TextArea();
        txt_notes.setPromptText("Hinweise / Anmerkungen (optional, erscheinen auf dem Angebot)");
        txt_notes.setPrefRowCount(3);
        txt_notes.setWrapText(true);
        txt_notes.getStyleClass().add("primary");
        NeumorphismUtil.apply(txt_notes, true);

        VBox totalsSection = section("Summe & Hinweise", null,
                cb_tax, lbl_net, lbl_tax, lbl_gross, txt_notes);

        // ---------- Page ----------
        VBox content = new VBox(20, recipientSection, dataSection, positionsSection, totalsSection);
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
        btnPdf = new Button("Als PDF speichern");
        btnPdf.getStyleClass().add("button-save");
        btnPdf.setOnAction(e -> exportPdf());

        Button btnClear = new Button("Formular leeren");
        btnClear.getStyleClass().add("button-update");
        btnClear.setOnAction(e -> clearForm());

        HBox buttons = new HBox(15, btnPdf, btnClear);
        buttons.setAlignment(Pos.CENTER);

        message = new Label();
        message.getStyleClass().add("success-message");

        lbl_barTotal = new Label();
        lbl_barTotal.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        VBox bottom = new VBox(5, lbl_barTotal, buttons, message);
        bottom.setAlignment(Pos.CENTER);
        bottom.setPadding(new Insets(10, 0, 0, 0));

        BorderPane.setMargin(header, new Insets(0, 0, 10, 0));
        root.setTop(header);
        root.setCenter(scrollPane);
        root.setBottom(bottom);

        scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());

        lines.addListener((ListChangeListener<QuoteLine>) c -> {
            if (!resetting) updateSummary();
        });

        loadCustomersAsync();
        loadMaterialsAsync();
    }

    // ---------- small UI helpers ----------
    private TextField createTextField(String prompt) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.getStyleClass().add("primary");
        NeumorphismUtil.apply(tf, true);
        tf.setMaxWidth(Double.MAX_VALUE);
        return tf;
    }

    private DatePicker createDatePicker() {
        DatePicker dp = new DatePicker();
        dp.setConverter(new StringConverter<>() {
            @Override
            public String toString(LocalDate date) {
                return date == null ? "" : DATE_FORMAT.format(date);
            }

            @Override
            public LocalDate fromString(String string) {
                if (string == null || string.trim().isEmpty()) return null;
                try {
                    return LocalDate.parse(string.trim(), DATE_FORMAT);
                } catch (Exception e) {
                    return null;
                }
            }
        });
        dp.getStyleClass().add("date-picker");
        NeumorphismUtil.apply(dp, true);
        dp.setMaxWidth(Double.MAX_VALUE);
        return dp;
    }

    private GridPane createGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(15);
        grid.setVgap(12);
        ColumnConstraints labelColumn = new ColumnConstraints();
        labelColumn.setMinWidth(160);
        labelColumn.setPrefWidth(190);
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

    private VBox section(String titleText, String description, javafx.scene.Node... children) {
        Label title = new Label(titleText);
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        VBox box = new VBox(12, title);
        if (description != null) {
            Label desc = new Label(description);
            desc.setWrapText(true);
            desc.setStyle("-fx-font-size: 12px; -fx-opacity: 0.7;");
            box.getChildren().add(desc);
        }
        box.getChildren().addAll(children);
        box.setPadding(new Insets(20));
        box.setStyle("-fx-background-color: -main-color; -fx-background-radius: 12;");
        NeumorphismUtil.apply(box, false);
        return box;
    }

    // ---------- positions table (editable) ----------
    private TableView<QuoteLine> buildLinesTable() {
        TableView<QuoteLine> table = new TableView<>(lines);
        table.setEditable(true);
        table.getStyleClass().add("table-view");
        NeumorphismUtil.apply(table, true);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Noch keine Positionen – mit „+ Position“ oder über die Materialliste hinzufügen."));
        table.setMinHeight(240);
        table.setPrefHeight(260);

        TableColumn<QuoteLine, QuoteLine> posCol = new TableColumn<>("Pos.");
        posCol.setCellValueFactory(cd -> new ReadOnlyObjectWrapper<>(cd.getValue()));
        posCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(QuoteLine item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : String.valueOf(getIndex() + 1));
            }
        });
        posCol.setEditable(false);
        posCol.setMaxWidth(50);
        posCol.setSortable(false);

        TableColumn<QuoteLine, String> descCol = new TableColumn<>("Beschreibung");
        descCol.setCellValueFactory(cd -> cd.getValue().descriptionProperty());
        descCol.setCellFactory(TextFieldTableCell.forTableColumn());
        descCol.setOnEditCommit(e ->
                e.getRowValue().setDescription(e.getNewValue() == null ? "" : e.getNewValue().trim()));
        descCol.setMinWidth(160);
        descCol.setSortable(false);

        TableColumn<QuoteLine, BigDecimal> qtyCol = new TableColumn<>("Menge");
        qtyCol.setCellValueFactory(cd -> cd.getValue().quantityProperty());
        qtyCol.setCellFactory(TextFieldTableCell.forTableColumn(quantityConverter()));
        qtyCol.setOnEditCommit(e -> {
            BigDecimal value = e.getNewValue();
            if (value != null && value.signum() > 0) e.getRowValue().setQuantity(value);
            else table.refresh();                                // invalid input: keep the old value
        });
        qtyCol.setStyle("-fx-alignment: CENTER-RIGHT;");
        qtyCol.setMaxWidth(80);
        qtyCol.setSortable(false);

        TableColumn<QuoteLine, String> unitCol = new TableColumn<>("Einheit");
        unitCol.setCellValueFactory(cd -> cd.getValue().unitProperty());
        unitCol.setCellFactory(ComboBoxTableCell.forTableColumn(
                FXCollections.observableArrayList(UNITS)));
        unitCol.setOnEditCommit(e -> {
            if (e.getNewValue() != null) e.getRowValue().setUnit(e.getNewValue());
        });
        unitCol.setMaxWidth(80);
        unitCol.setSortable(false);

        TableColumn<QuoteLine, BigDecimal> priceCol = new TableColumn<>("Einzelpreis netto");
        priceCol.setCellValueFactory(cd -> cd.getValue().unitPriceProperty());
        priceCol.setCellFactory(TextFieldTableCell.forTableColumn(moneyConverter()));
        priceCol.setOnEditCommit(e -> {
            BigDecimal value = e.getNewValue();
            if (value != null && value.signum() >= 0) e.getRowValue().setUnitPrice(value);
            else table.refresh();
        });
        priceCol.setStyle("-fx-alignment: CENTER-RIGHT;");
        priceCol.setSortable(false);

        TableColumn<QuoteLine, BigDecimal> totalCol = new TableColumn<>("Gesamt netto");
        totalCol.setCellValueFactory(cd -> Bindings.createObjectBinding(
                () -> cd.getValue().total(),
                cd.getValue().quantityProperty(), cd.getValue().unitPriceProperty()));
        totalCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(BigDecimal value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : eur(value));
            }
        });
        totalCol.setEditable(false);
        totalCol.setStyle("-fx-alignment: CENTER-RIGHT;");
        totalCol.setSortable(false);

        table.getColumns().addAll(posCol, descCol, qtyCol, unitCol, priceCol, totalCol);

        table.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DELETE) removeSelectedLine();
        });
        return table;
    }

    private void removeSelectedLine() {
        QuoteLine selected = tbl_lines.getSelectionModel().getSelectedItem();
        if (selected != null) lines.remove(selected);
    }

    // =====================================================================
    //  Calculations
    // =====================================================================
    private BigDecimal netTotal() {
        BigDecimal sum = BigDecimal.ZERO;
        for (QuoteLine l : lines) sum = sum.add(l.total());
        return sum;
    }

    private BigDecimal taxFraction() {
        BigDecimal fraction = Config.getPercentage();
        return fraction == null ? BigDecimal.ZERO : fraction;
    }

    private BigDecimal taxOf(BigDecimal net) {
        if (!cb_tax.isSelected()) return BigDecimal.ZERO;
        return net.multiply(taxFraction()).setScale(2, RoundingMode.HALF_UP);
    }

    private String percentText() {
        return taxFraction().multiply(HUNDRED).stripTrailingZeros().toPlainString().replace('.', ',') + " %";
    }

    private void updateSummary() {
        BigDecimal net = netTotal();
        BigDecimal tax = taxOf(net);

        lbl_net.setText("Nettobetrag: " + eur(net));
        lbl_tax.setText(cb_tax.isSelected()
                ? percentText() + " Steuer: +" + eur(tax)
                : "Steuer: " + eur(BigDecimal.ZERO));
        String grossText = (cb_tax.isSelected() ? "Gesamtbetrag (brutto): " : "Gesamtbetrag: ") + eur(net.add(tax));
        lbl_gross.setText(grossText);
        lbl_barTotal.setText(grossText);
    }

    /** German number format: 1.234,56 € */
    private static String eur(BigDecimal value) {
        DecimalFormat df = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.GERMANY));
        df.setRoundingMode(RoundingMode.HALF_UP);
        return df.format(value) + " €";
    }

    private StringConverter<BigDecimal> quantityConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(BigDecimal value) {
                // no thousands separator: "1.200" would be read as 1,2 when editing
                return value == null ? "" : new DecimalFormat("0.##",
                        DecimalFormatSymbols.getInstance(Locale.GERMANY)).format(value);
            }

            @Override
            public BigDecimal fromString(String text) {
                return parseDecimal(text);
            }
        };
    }

    private StringConverter<BigDecimal> moneyConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(BigDecimal value) {
                return value == null ? "" : new DecimalFormat("#,##0.00",
                        DecimalFormatSymbols.getInstance(Locale.GERMANY)).format(value);
            }

            @Override
            public BigDecimal fromString(String text) {
                return parseDecimal(text);
            }
        };
    }

    /** Accepts "12", "12.5", "12,5" and "1.234,50". Returns null if invalid. */
    private BigDecimal parseDecimal(String text) {
        String s = text == null ? "" : text.trim();
        if (s.isEmpty()) return null;
        if (s.contains(",")) s = s.replace(".", "").replace(',', '.');
        try {
            return new BigDecimal(s).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // =====================================================================
    //  Form handling
    // =====================================================================
    private void clearForm() {
        resetting = true;
        try {
            cmb_customer.setValue(null);
            txt_recipient.clear();
            txt_street.clear();
            txt_zipCity.clear();
            txt_number.setText("AN-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")));
            txt_subject.clear();
            txt_execution.clear();
            txt_notes.clear();
            cb_tax.setSelected(false);
            lines.clear();
            txt_itemDesc.clear();
            txt_itemQty.setText("1");
            cmb_itemUnit.setValue("psch.");
            txt_itemPrice.clear();
            dp_date.setValue(LocalDate.now());
            dp_valid.setValue(LocalDate.now().plusDays(DEFAULT_VALID_DAYS));
        } finally {
            resetting = false;
        }
        updateSummary();
    }

    /** Copies name and address of the chosen customer into the recipient fields. */
    private void fillRecipientFromCustomer() {
        Register selected = cmb_customer.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        final int id = selected.getId();

        Task<String[]> task = new Task<>() {
            @Override
            protected String[] call() throws Exception {
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement pst = conn.prepareStatement(
                             "SELECT name, last_name, street, house_number, zip, city FROM customer_details WHERE id = ?")) {
                    pst.setInt(1, id);
                    try (ResultSet rs = pst.executeQuery()) {
                        if (rs.next()) {
                            return new String[]{
                                    (nz(rs.getString("name")) + " " + nz(rs.getString("last_name"))).trim(),
                                    (nz(rs.getString("street")) + " " + nz(rs.getString("house_number"))).trim(),
                                    (nz(rs.getString("zip")) + " " + nz(rs.getString("city"))).trim()};
                        }
                    }
                }
                return new String[]{"", "", ""};
            }
        };
        task.setOnSucceeded(e -> {
            String[] r = task.getValue();
            txt_recipient.setText(r[0]);
            txt_street.setText(r[1]);
            txt_zipCity.setText(r[2]);
        });
        task.setOnFailed(e -> error("Datenbankfehler", task.getException().getMessage()));
        runAsync(task);

        Platform.runLater(() -> cmb_customer.getSelectionModel().clearSelection());
    }

    private void addMaterialLine() {
        Item selected = cmb_material.getSelectionModel().getSelectedItem();
        if (selected == null) return;

        TextInputDialog dialog = new TextInputDialog("1");
        dialog.setTitle("Menge");
        dialog.setHeaderText("Menge für „" + selected.getName() + "“ eingeben");
        Optional<String> result = dialog.showAndWait();

        result.ifPresent(text -> {
            BigDecimal qty = parseDecimal(text);
            if (qty == null || qty.signum() <= 0) {
                warn("Ungültige Menge", "Bitte geben Sie eine Zahl größer als 0 ein.");
                return;
            }
            QuoteLine line = new QuoteLine(selected.getName(), qty, "Stk.",
                    selected.getPrice() == null ? BigDecimal.ZERO : selected.getPrice());
            lines.add(line);
            tbl_lines.scrollTo(line);
        });

        Platform.runLater(() -> cmb_material.getSelectionModel().clearSelection());
    }

    /** Adds the position typed into the entry form (description, quantity, unit, price). */
    private void addPositionFromForm() {
        String description = txt_itemDesc.getText().trim();
        BigDecimal qty = parseDecimal(txt_itemQty.getText());
        BigDecimal price = parseDecimal(txt_itemPrice.getText());

        if (description.isEmpty()) {
            warn("Position", "Bitte geben Sie eine Beschreibung ein.");
            txt_itemDesc.requestFocus();
            return;
        }
        if (qty == null || qty.signum() <= 0) {
            warn("Position", "Die Menge muss eine Zahl größer als 0 sein.");
            txt_itemQty.requestFocus();
            return;
        }
        if (price == null || price.signum() < 0) {
            warn("Position", "Bitte geben Sie den Preis (netto) als Zahl ein, z. B. 450 oder 450,50.");
            txt_itemPrice.requestFocus();
            return;
        }

        QuoteLine line = new QuoteLine(description, qty, cmb_itemUnit.getValue(), price);
        lines.add(line);
        tbl_lines.scrollTo(line);

        txt_itemDesc.clear();
        txt_itemQty.setText("1");
        txt_itemPrice.clear();
        txt_itemDesc.requestFocus();
    }

    /** Validates the form. Returns null (after showing a message) if something is missing. */
    private QuoteData readForm() {
        String number = txt_number.getText().trim();
        String recipient = txt_recipient.getText().trim();
        String subject = txt_subject.getText().trim();
        LocalDate date = dp_date.getValue();
        LocalDate valid = dp_valid.getValue();

        if (recipient.isEmpty()) {
            warn("Fehlende Angaben", "Bitte geben Sie den Empfänger (Name / Firma) ein.");
            txt_recipient.requestFocus();
            return null;
        }
        if (number.isEmpty()) {
            warn("Fehlende Angaben", "Bitte geben Sie eine Angebotsnummer ein.");
            txt_number.requestFocus();
            return null;
        }
        if (subject.isEmpty()) {
            warn("Fehlende Angaben", "Bitte geben Sie einen Betreff ein.");
            txt_subject.requestFocus();
            return null;
        }
        if (date == null || valid == null) {
            warn("Fehlende Angaben", "Bitte geben Sie Angebotsdatum und Gültigkeit an.");
            return null;
        }
        if (valid.isBefore(date)) {
            warn("Ungültiges Datum", "„Gültig bis“ darf nicht vor dem Angebotsdatum liegen.");
            return null;
        }
        if (lines.isEmpty()) {
            warn("Keine Positionen", "Bitte fügen Sie mindestens eine Position hinzu.");
            return null;
        }

        List<PdfLine> snapshot = new ArrayList<>();
        int position = 1;
        for (QuoteLine l : lines) {
            String description = l.getDescription().trim();
            if (description.isEmpty()) {
                warn("Position " + position, "Bitte geben Sie eine Beschreibung ein.");
                return null;
            }
            if (l.getQuantity().signum() <= 0 || l.getUnitPrice().signum() < 0) {
                warn("Position " + position, "Die Menge muss größer als 0 und der Preis darf nicht negativ sein.");
                return null;
            }
            snapshot.add(new PdfLine(description, l.getQuantity(), l.getUnit(), l.getUnitPrice(), l.total()));
            position++;
        }

        boolean taxUsed = cb_tax.isSelected();
        BigDecimal taxPercent = taxUsed ? taxFraction().multiply(HUNDRED) : BigDecimal.ZERO;

        return new QuoteData(number, recipient, txt_street.getText().trim(), txt_zipCity.getText().trim(),
                subject, date, valid, txt_execution.getText().trim(), txt_notes.getText().trim(),
                taxUsed, taxPercent, snapshot);
    }

    // =====================================================================
    //  Loading customers and materials (read only, for the two dropdowns)
    // =====================================================================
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
                                rs.getInt("id"), rs.getString("name"), rs.getString("last_name"),
                                rs.getString("street"), rs.getString("house_number"), rs.getString("city"),
                                rs.getString("zip"), rs.getString("contact"), rs.getString("email")));
                    }
                }
                return list;
            }
        };
        task.setOnSucceeded(e -> customers.setAll(task.getValue()));
        runAsync(task);
    }

    private void loadMaterialsAsync() {
        Task<List<Item>> task = new Task<>() {
            @Override
            protected List<Item> call() throws Exception {
                List<Item> list = new ArrayList<>();
                try (Connection conn = DatabaseConnection.getConnection();
                     PreparedStatement pst = conn.prepareStatement("SELECT id, name, price, quantity FROM material");
                     ResultSet rs = pst.executeQuery()) {
                    while (rs.next()) {
                        list.add(new Item(rs.getInt("id"), rs.getString("name"),
                                rs.getBigDecimal("price"), rs.getInt("quantity")));
                    }
                }
                return list;
            }
        };
        task.setOnSucceeded(e -> materials.setAll(task.getValue()));
        runAsync(task);
    }

    // =====================================================================
    //  Save as PDF
    // =====================================================================
    private void exportPdf() {
        QuoteData data = readForm();
        if (data == null) return;

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Angebot speichern");
        chooser.setInitialFileName("Angebot_" + data.number().replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF-Dateien", "*.pdf"));
        File file = chooser.showSaveDialog(scene.getWindow());
        if (file == null) return;

        btnPdf.setDisable(true);
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                writePdf(file, data, CompanySettings.current());
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            btnPdf.setDisable(false);
            showMessage("PDF gespeichert ✔");
            Alert info = new Alert(Alert.AlertType.INFORMATION,
                    "Das Angebot wurde gespeichert:\n" + file.getAbsolutePath());
            info.setHeaderText(null);
            info.showAndWait();
        });
        task.setOnFailed(e -> {
            btnPdf.setDisable(false);
            error("PDF-Fehler", "Die PDF-Datei konnte nicht erstellt werden:\n" + task.getException().getMessage());
        });
        runAsync(task);
    }

    // ---------- PDF layout constants ----------
    private static final float LEFT = 56f;
    private static final float RIGHT = 539f;
    private static final float FOOTER_TOP = 92f;
    private static final float BOTTOM_LIMIT = 130f;      // content must stay above this line

    private static final float COL_DESC = 86f;
    private static final float COL_QTY_R = 312f;
    private static final float COL_UNIT = 320f;
    private static final float COL_PRICE_R = 442f;
    private static final float DESC_WIDTH = 185f;

    // ---------- PDF state (only used while a PDF is being written) ----------
    private PDDocument pdfDoc;
    private PDPageContentStream pdfCs;
    private PDFont pdfFont;
    private PDFont pdfBold;
    private float pdfY;
    private final List<PDPage> pdfPages = new ArrayList<>();
    private QuoteData pdfData;
    private CompanySettings pdfCompany;
    private BigDecimal pdfNet, pdfTax, pdfGross;

    private synchronized void writePdf(File file, QuoteData data, CompanySettings company) throws IOException {
        pdfData = data;
        pdfCompany = company;
        pdfPages.clear();

        pdfNet = BigDecimal.ZERO;
        for (PdfLine l : data.lines()) pdfNet = pdfNet.add(l.total());
        pdfTax = data.taxUsed()
                ? pdfNet.multiply(data.taxPercent()).divide(HUNDRED, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        pdfGross = pdfNet.add(pdfTax);

        try (PDDocument document = new PDDocument()) {
            pdfDoc = document;
            pdfFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            pdfBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

            try {
                startPage(true);
                drawTitleAndIntro();
                drawTableHeader();
                drawRows();
                drawTotals();
                drawTerms();
                drawClosing();
                drawAcceptance();
            } finally {
                closeStream();
            }

            drawPageNumbers();
            document.save(file);
        }
    }

    private void closeStream() throws IOException {
        if (pdfCs != null) {
            pdfCs.close();
            pdfCs = null;
        }
    }

    private void startPage(boolean first) throws IOException {
        closeStream();
        PDPage page = new PDPage(PDRectangle.A4);
        pdfDoc.addPage(page);
        pdfPages.add(page);
        pdfCs = new PDPageContentStream(pdfDoc, page);

        drawFooter();
        if (first) {
            drawLetterhead();
        } else {
            drawText("Angebot Nr. " + pdfData.number(), LEFT, 800, pdfBold, 10);
            drawTextRight(pdfCompany.companyName(), RIGHT, 800, pdfFont, 9);
            drawLine(LEFT, RIGHT, 792);
            pdfY = 770;
        }
    }

    /** Starts a new page when the next block (height h) does not fit any more. */
    private void ensureSpace(float h) throws IOException {
        if (pdfY - h < BOTTOM_LIMIT) startPage(false);
    }

    // ---------- first page ----------
    private void drawLetterhead() throws IOException {
        CompanySettings c = pdfCompany;

        drawText(c.companyName(), LEFT, 790, pdfBold, 18);
        drawText(c.ownerLine(), LEFT, 775, pdfFont, 9);

        float ry = 790;
        for (String line : List.of(c.street(), c.zipCity(), "Tel.: " + c.phone(), "E-Mail: " + c.email())) {
            drawTextRight(line, RIGHT, ry, pdfFont, 9);
            ry -= 12;
        }

        drawLogo();

        // sender line above the address (window envelope)
        drawText(c.companyName() + " · " + c.street() + " · " + c.zipCity(), LEFT, 712, pdfFont, 7);
        drawLine(LEFT, LEFT + 250, 709);

        // recipient
        float ay = 692;
        for (String line : List.of(pdfData.customerName(), pdfData.customerStreet(), pdfData.customerCity())) {
            if (line.isBlank()) continue;
            drawText(line, LEFT, ay, pdfFont, 11);
            ay -= 14;
        }

        // quotation data
        float my = 692;
        String[][] meta = {
                {"Angebotsnummer:", pdfData.number()},
                {"Angebotsdatum:", DATE_FORMAT.format(pdfData.date())},
                {"Gültig bis:", DATE_FORMAT.format(pdfData.validUntil())}
        };
        for (String[] row : meta) {
            drawText(row[0], 330f, my, pdfFont, 10);
            drawTextRight(row[1], RIGHT, my, pdfFont, 10);
            my -= 14;
        }
    }

    private void drawTitleAndIntro() throws IOException {
        pdfY = 600;
        drawText("Angebot Nr. " + pdfData.number(), LEFT, pdfY, pdfBold, 16);
        pdfY -= 22;
        pdfY = drawParagraph("Betreff: " + pdfData.subject(), LEFT, pdfY, pdfBold, 11, RIGHT - LEFT, 14);
        pdfY -= 4;
        pdfY = drawParagraph("Vielen Dank für Ihre Anfrage. Gerne unterbreiten wir Ihnen das folgende Angebot:",
                LEFT, pdfY, pdfFont, 10, RIGHT - LEFT, 13);
        pdfY -= 14;
    }

    // ---------- positions table ----------
    private void drawTableHeader() throws IOException {
        drawText("Pos.", LEFT, pdfY, pdfBold, 9);
        drawText("Beschreibung", COL_DESC, pdfY, pdfBold, 9);
        drawTextRight("Menge", COL_QTY_R, pdfY, pdfBold, 9);
        drawText("Einheit", COL_UNIT, pdfY, pdfBold, 9);
        drawTextRight("Einzelpreis netto", COL_PRICE_R, pdfY, pdfBold, 9);
        drawTextRight("Gesamt netto", RIGHT, pdfY, pdfBold, 9);
        pdfY -= 6;
        drawLine(LEFT, RIGHT, pdfY);
        pdfY -= 16;
    }

    private void drawRows() throws IOException {
        int position = 1;
        for (PdfLine line : pdfData.lines()) {
            List<String> descLines = new ArrayList<>();
            for (String part : nz(line.description()).split("\n")) {
                descLines.addAll(wrap(part, pdfFont, 10, DESC_WIDTH));
            }
            if (descLines.isEmpty()) descLines.add("");

            float rowHeight = 12 * (descLines.size() - 1) + 20;
            if (pdfY - rowHeight < BOTTOM_LIMIT) {
                startPage(false);
                drawTableHeader();
            }

            drawText(String.valueOf(position), LEFT, pdfY, pdfFont, 10);
            drawTextRight(quantityText(line.quantity()), COL_QTY_R, pdfY, pdfFont, 10);
            drawText(nz(line.unit()), COL_UNIT, pdfY, pdfFont, 10);
            drawTextRight(eur(line.unitPrice()), COL_PRICE_R, pdfY, pdfFont, 10);
            drawTextRight(eur(line.total()), RIGHT, pdfY, pdfFont, 10);

            float ly = pdfY;
            for (String s : descLines) {
                drawText(s, COL_DESC, ly, pdfFont, 10);
                ly -= 12;
            }
            float lastBaseline = ly + 12;
            drawLightLine(LEFT, RIGHT, lastBaseline - 6);
            pdfY = lastBaseline - 20;
            position++;
        }
        pdfY += 6;
    }

    // ---------- totals, terms, closing, acceptance ----------
    private void drawTotals() throws IOException {
        ensureSpace(110);
        pdfY -= 8;

        final float labelX = 330f;
        pdfY = totalRow("Nettobetrag", eur(pdfNet), labelX, pdfFont, 10);
        if (pdfData.taxUsed()) {
            pdfY = totalRow("zzgl. " + percentOf(pdfData.taxPercent()) + " Umsatzsteuer", eur(pdfTax),
                    labelX, pdfFont, 10);
        }
        drawLine(labelX, RIGHT, pdfY + 8);
        pdfY -= 3;
        pdfY = totalRow(pdfData.taxUsed() ? "Gesamtbetrag (brutto)" : "Gesamtbetrag", eur(pdfGross),
                labelX, pdfBold, 11);
        pdfY -= 8;

        if (!pdfData.taxUsed() && !pdfCompany.noTaxNote().isBlank()) {
            pdfY = paragraphBlock(pdfCompany.noTaxNote(), pdfFont, 9, 12);
        }
    }

    private void drawTerms() throws IOException {
        List<String> terms = new ArrayList<>();
        terms.add("Gültigkeit: Dieses Angebot ist gültig bis zum " + DATE_FORMAT.format(pdfData.validUntil()) + ".");
        if (!pdfData.execution().isBlank()) {
            terms.add("Voraussichtlicher Ausführungszeitraum: " + pdfData.execution());
        }
        int days = pdfCompany.paymentDays();
        terms.add(days > 0
                ? "Zahlungsbedingungen: Zahlbar innerhalb von " + days + " Tagen nach Rechnungserhalt ohne Abzug."
                : "Zahlungsbedingungen: Zahlbar sofort nach Rechnungserhalt ohne Abzug.");
        if (!pdfData.notes().isBlank()) {
            terms.add("Hinweise: " + pdfData.notes());
        }

        pdfY -= 6;
        for (String term : terms) {
            pdfY = paragraphBlock(term, pdfFont, 10, 13);
            pdfY -= 4;
        }
    }

    private void drawClosing() throws IOException {
        pdfY -= 6;
        pdfY = paragraphBlock("Wir freuen uns auf Ihren Auftrag und stehen Ihnen für Rückfragen gerne zur Verfügung.",
                pdfFont, 10, 13);
        ensureSpace(50);
        pdfY -= 8;
        drawText("Mit freundlichen Grüßen", LEFT, pdfY, pdfFont, 10);
        pdfY -= 14;
        drawText(pdfCompany.companyName(), LEFT, pdfY, pdfBold, 10);
        pdfY -= 30;
    }

    private void drawAcceptance() throws IOException {
        ensureSpace(90);
        drawText("Angebot angenommen", LEFT, pdfY, pdfBold, 10);
        pdfY -= 38;
        drawLine(LEFT, LEFT + 190, pdfY);
        drawLine(300f, RIGHT, pdfY);
        pdfY -= 11;
        drawText("Ort, Datum", LEFT, pdfY, pdfFont, 8);
        drawText("Unterschrift Auftraggeber", 300f, pdfY, pdfFont, 8);
    }

    private float totalRow(String label, String value, float labelX, PDFont font, float size) throws IOException {
        drawText(label, labelX, pdfY, font, size);
        drawTextRight(value, RIGHT, pdfY, font, size);
        return pdfY - 15;
    }

    /** Wrapped paragraph that moves to a new page if it does not fit. Returns the next y position. */
    private float paragraphBlock(String text, PDFont font, float size, float leading) throws IOException {
        List<String> wrapped = wrap(text, font, size, RIGHT - LEFT);
        ensureSpace(wrapped.size() * leading + 6);
        float ly = pdfY;
        for (String line : wrapped) {
            drawText(line, LEFT, ly, font, size);
            ly -= leading;
        }
        return ly;
    }

    // ---------- footer and page numbers ----------
    private void drawFooter() throws IOException {
        CompanySettings c = pdfCompany;
        drawLine(LEFT, RIGHT, FOOTER_TOP);

        List<String> companyLines = List.of(c.companyName(), c.ownerLine(), c.street(), c.zipCity());

        List<String> contact = new ArrayList<>();
        contact.add("Tel.: " + c.phone());
        contact.add("E-Mail: " + c.email());
        contact.add("Steuernummer: " + c.taxNumber());
        if (!c.vatId().isBlank()) contact.add("USt-IdNr.: " + c.vatId());

        List<String> bank = List.of("Bankverbindung", c.bankName(), "IBAN: " + c.iban(), "BIC: " + c.bic());

        float[] xs = {LEFT, 215f, 385f};
        List<List<String>> columns = List.of(companyLines, contact, bank);
        for (int i = 0; i < columns.size(); i++) {
            float fy = FOOTER_TOP - 12;
            for (String line : columns.get(i)) {
                drawText(line, xs[i], fy, pdfFont, 8);
                fy -= 10;
            }
        }
    }

    /** Adds "Seite x von y" to every page once the number of pages is known. */
    private void drawPageNumbers() throws IOException {
        int total = pdfPages.size();
        for (int i = 0; i < total; i++) {
            try (PDPageContentStream c = new PDPageContentStream(pdfDoc, pdfPages.get(i),
                    PDPageContentStream.AppendMode.APPEND, true, true)) {
                String text = "Seite " + (i + 1) + " von " + total;
                float width = pdfFont.getStringWidth(text) / 1000f * 8;
                c.beginText();
                c.setFont(pdfFont, 8);
                c.newLineAtOffset(RIGHT - width, 30);
                c.showText(text);
                c.endText();
            }
        }
    }

    // ---------- logo ----------
    /** Reads logo-transparent.png from the Pages package, or from the program folder. */
    private byte[] loadLogoBytes() {
        try {
            URL resource = getClass().getResource("logo-transparent.png");
            if (resource != null) {
                try (InputStream in = resource.openStream()) {
                    return in.readAllBytes();
                }
            }
            File file = new File("logo-transparent.png");
            if (file.exists()) return Files.readAllBytes(file.toPath());
        } catch (IOException e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * Draws the logo in the free space between the company name (left) and the contact block (right).
     * Nothing else on the page is moved. If there is no room or no logo file, it is skipped.
     */
    private void drawLogo() throws IOException {
        byte[] bytes = loadLogoBytes();
        if (bytes == null) return;

        PDImageXObject logo = PDImageXObject.createFromByteArray(pdfDoc, bytes, "logo");
        CompanySettings c = pdfCompany;

        // where the company name / owner line end
        float nameEnd = LEFT + pdfBold.getStringWidth(safe(c.companyName(), pdfBold)) / 1000f * 18;
        float ownerEnd = LEFT + pdfFont.getStringWidth(safe(c.ownerLine(), pdfFont)) / 1000f * 9;
        float leftLimit = Math.max(nameEnd, ownerEnd) + 25;

        // where the contact block starts
        float contactStart = RIGHT;
        for (String line : List.of(c.street(), c.zipCity(), "Tel.: " + c.phone(), "E-Mail: " + c.email())) {
            float lineWidth = pdfFont.getStringWidth(safe(line, pdfFont)) / 1000f * 9;
            contactStart = Math.min(contactStart, RIGHT - lineWidth);
        }
        float rightLimit = contactStart - 25;

        float boxWidth = rightLimit - leftLimit;
        float boxHeight = 50f;
        if (boxWidth < 40f) return;                       // not enough room: no logo instead of overlapping text

        float scale = Math.min(boxWidth / logo.getWidth(), boxHeight / logo.getHeight());
        float logoW = logo.getWidth() * scale;
        float logoH = logo.getHeight() * scale;
        float x = leftLimit + (boxWidth - logoW) / 2;
        float y = 757 + (boxHeight - logoH) / 2;          // box: y 757 to 807, next to name and contact block

        pdfCs.drawImage(logo, x, y, logoW, logoH);
    }

    // ---------- PDF drawing helpers ----------
    private void drawText(String text, float x, float y, PDFont font, float size) throws IOException {
        pdfCs.beginText();
        pdfCs.setFont(font, size);
        pdfCs.newLineAtOffset(x, y);
        pdfCs.showText(safe(text, font));
        pdfCs.endText();
    }

    private void drawTextRight(String text, float rightX, float y, PDFont font, float size) throws IOException {
        String t = safe(text, font);
        float width = font.getStringWidth(t) / 1000f * size;
        drawText(t, rightX - width, y, font, size);
    }

    private float drawParagraph(String text, float x, float y, PDFont font, float size,
                                float maxWidth, float leading) throws IOException {
        for (String line : wrap(text, font, size, maxWidth)) {
            drawText(line, x, y, font, size);
            y -= leading;
        }
        return y;
    }

    private void drawLine(float x1, float x2, float y) throws IOException {
        pdfCs.setStrokingColor(0f, 0f, 0f);
        pdfCs.setLineWidth(0.5f);
        pdfCs.moveTo(x1, y);
        pdfCs.lineTo(x2, y);
        pdfCs.stroke();
    }

    private void drawLightLine(float x1, float x2, float y) throws IOException {
        pdfCs.setStrokingColor(0.8f, 0.8f, 0.8f);
        pdfCs.setLineWidth(0.5f);
        pdfCs.moveTo(x1, y);
        pdfCs.lineTo(x2, y);
        pdfCs.stroke();
        pdfCs.setStrokingColor(0f, 0f, 0f);
    }

    private List<String> wrap(String text, PDFont font, float size, float maxWidth) throws IOException {
        List<String> result = new ArrayList<>();
        for (String paragraph : nz(text).split("\n")) {
            StringBuilder current = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                String candidate = current.length() == 0 ? word : current + " " + word;
                float width = font.getStringWidth(safe(candidate, font)) / 1000f * size;
                if (current.length() == 0 || width <= maxWidth) {
                    current = new StringBuilder(candidate);
                } else {
                    result.add(current.toString());
                    current = new StringBuilder(word);
                }
            }
            result.add(current.toString());
        }
        return result;
    }

    /** Replaces characters the PDF font cannot encode (otherwise saving would fail). */
    private String safe(String text, PDFont font) {
        if (text == null) return "";
        String cleaned = text.replace('\u00A0', ' ').replace('\n', ' ').replace('\r', ' ').replace('\t', ' ');
        StringBuilder sb = new StringBuilder();
        for (char c : cleaned.toCharArray()) {
            try {
                font.getStringWidth(String.valueOf(c));
                sb.append(c);
            } catch (Exception e) {
                sb.append('?');
            }
        }
        return sb.toString();
    }

    /** 2 -> "2", 2.5 -> "2,5" */
    private static String quantityText(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    /** 19 -> "19 %", 7.5 -> "7,5 %" */
    private static String percentOf(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',') + " %";
    }

    // =====================================================================
    //  Helpers
    // =====================================================================
    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private void showMessage(String text) {
        message.setText(text);
        PauseTransition pause = new PauseTransition(Duration.seconds(3));
        pause.setOnFinished(ev -> message.setText(""));
        pause.play();
    }

    private void warn(String title, String msg) {
        showAlert(Alert.AlertType.WARNING, title, msg);
    }

    private void error(String title, String msg) {
        showAlert(Alert.AlertType.ERROR, title, msg);
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    private void runAsync(Task<?> task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    public Scene getScene() {
        return scene;
    }
}
