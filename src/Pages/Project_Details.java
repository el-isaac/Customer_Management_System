package Pages;

import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;

import java.io.ByteArrayInputStream;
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
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Project_Details {

    // keep references, otherwise Java may garbage-collect the loggers and reset the level
    private static final Logger PDFBOX_LOGGER = Logger.getLogger("org.apache.pdfbox");
    private static final Logger FONTBOX_LOGGER = Logger.getLogger("org.apache.fontbox");

    static {
        PDFBOX_LOGGER.setLevel(Level.SEVERE);
        FONTBOX_LOGGER.setLevel(Level.SEVERE);
    }

    // Company and invoice data come from the settings page (Einstellungen) and are stored in the database.
    private final CompanySettings company = CompanySettings.current();

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    // ---------- Daten ----------
    private final int projectId;
    private final String invoiceNumber;
    private final LocalDate invoiceDate = LocalDate.now();
    private boolean loaded = false;

    private int customerId;
    private String customerName = "";
    private String customerStreet = "";
    private String customerCity = "";

    private String projectName = "";
    private String projectType = "";
    private String projectLocation = "";
    private LocalDate startDate;
    private LocalDate endDate;

    private boolean taxUsed;
    private BigDecimal taxPercent = BigDecimal.ZERO;
    private BigDecimal netAmount = BigDecimal.ZERO;    // Nettobetrag (actual_cost)
    private BigDecimal taxAmount = BigDecimal.ZERO;    // Umsatzsteuer
    private BigDecimal grossAmount = BigDecimal.ZERO;  // Rechnungsbetrag (brutto)
    private BigDecimal paidAmount = BigDecimal.ZERO;   // bereits gezahlt (payment)

    private Scene scene;

    public Project_Details(int projectId) {
        this.projectId = projectId;
        this.invoiceNumber = String.format("RE-%05d", projectId);
        loadProjectDetails();
        initializeComponents();
    }

    // =====================================================================
    //  UI
    // =====================================================================
    private void initializeComponents() {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(20));
        root.getStyleClass().add("root");

        // ---------- Header ----------
        HBox header = new HBox(5);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("primary");
        NeumorphismUtil.apply(header, false);

        Button back = new Button("← Zurück");
        back.getStyleClass().add("back-button");
        back.setOnAction(e -> SceneManager.showScene(new New_Project().getScene()));

        Label title = new Label("Rechnung");
        title.setAlignment(Pos.TOP_CENTER);
        title.getStyleClass().add("page-title");
        HBox.setHgrow(title, Priority.ALWAYS);
        header.getChildren().addAll(back, title);

        // ---------- Invoice (white paper) ----------
        VBox invoice = new VBox(18);
        invoice.setPadding(new Insets(40));
        invoice.setPrefWidth(800);
        invoice.setMaxWidth(800);
        invoice.setStyle("-fx-background-color: white; -fx-background-radius: 6;");

        if (loaded) {
            invoice.getChildren().addAll(
                    buildLetterhead(),
                    buildAddressBlock(),
                    label("Rechnung Nr. " + invoiceNumber, 22, true),
                    paragraph("Vielen Dank für Ihren Auftrag. Wir stellen Ihnen folgende Leistungen in Rechnung:", 12),
                    buildPositionTable(),
                    buildTotals(),
                    buildNotes(),
                    buildFooter()
            );
        } else {
            invoice.getChildren().add(label("Das Projekt wurde nicht gefunden.", 14, true));
        }

        HBox invoiceBox = new HBox(invoice);
        invoiceBox.setPadding(new Insets(20));
        invoiceBox.setAlignment(Pos.TOP_CENTER);

        ScrollPane scrollPane = new ScrollPane(invoiceBox);
        scrollPane.getStyleClass().add("scroll-pane");
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(false);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        // ---------- Footer ----------
        HBox footer = new HBox();
        footer.setAlignment(Pos.CENTER);
        footer.setPadding(new Insets(10));

        Button print = new Button("Als PDF speichern");
        print.getStyleClass().add("button-save");
        print.setDisable(!loaded);
        print.setOnAction(e -> savePageAsPDF());
        footer.getChildren().add(print);

        root.setTop(header);
        root.setCenter(scrollPane);
        root.setBottom(footer);

        scene = new Scene(root, 900, 800);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());
    }

    // ----- Briefkopf: Firma links, Kontaktdaten rechts -----
    private HBox buildLetterhead() {
        Label name = label(company.companyName(), 26, true);
        name.setStyle(name.getStyle() + " -fx-text-fill: #0D1B2A;");
        VBox left = new VBox(2, name, label(company.ownerLine(), 11, false));

        VBox right = new VBox(2,
                label(company.street(), 11, false),
                label(company.zipCity(), 11, false),
                label("Tel.: " + company.phone(), 11, false),
                label("E-Mail: " + company.email(), 11, false));
        right.setAlignment(Pos.TOP_RIGHT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        ImageView logo = createLogoView();
        if (logo == null) return new HBox(left, spacer, right);

        Region spacer2 = new Region();
        HBox.setHgrow(spacer2, Priority.ALWAYS);
        return new HBox(left, spacer, logo, spacer2, right);
    }

    /** The company logo for the on-screen invoice (null if the image file cannot be found). */
    private ImageView createLogoView() {
        byte[] bytes = loadLogoBytes();
        if (bytes == null) return null;

        Image image = new Image(new ByteArrayInputStream(bytes));
        if (image.isError()) return null;

        ImageView view = new ImageView(image);
        view.setFitHeight(60);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        return view;
    }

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

    // ----- Absenderzeile, Empfänger links, Rechnungsdaten rechts -----
    private VBox buildAddressBlock() {
        Label senderLine = label(senderLine(), 9, false);
        senderLine.setStyle(senderLine.getStyle() + " -fx-underline: true;");

        VBox recipient = new VBox(2);
        for (String line : recipientLines()) {
            recipient.getChildren().add(label(line, 13, false));
        }

        GridPane meta = new GridPane();
        meta.setHgap(15);
        meta.setVgap(4);
        int r = 0;
        for (String[] row : metaRows()) {
            meta.add(label(row[0], 12, false), 0, r);
            Label value = label(row[1], 12, false);
            meta.add(value, 1, r);
            GridPane.setHalignment(value, HPos.RIGHT);
            r++;
        }

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox row = new HBox(recipient, spacer, meta);
        return new VBox(8, senderLine, row);
    }

    // ----- Leistungstabelle (eine Position) -----
    private GridPane buildPositionTable() {
        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(6);
        grid.getColumnConstraints().addAll(
                fixedColumn(40), growColumn(), fixedColumn(70), fixedColumn(130), fixedColumn(130));

        grid.add(label("Pos.", 11, true), 0, 0);
        grid.add(label("Beschreibung", 11, true), 1, 0);
        addRight(grid, label("Menge", 11, true), 2, 0);
        addRight(grid, label("Einzelpreis netto", 11, true), 3, 0);
        addRight(grid, label("Gesamt netto", 11, true), 4, 0);
        grid.add(new Separator(), 0, 1, 5, 1);

        grid.add(label("1", 12, false), 0, 2);
        grid.add(paragraph(positionText(), 12), 1, 2);
        addRight(grid, label("1", 12, false), 2, 2);
        addRight(grid, label(eur(netAmount), 12, false), 3, 2);
        addRight(grid, label(eur(netAmount), 12, false), 4, 2);
        grid.add(new Separator(), 0, 3, 5, 1);
        return grid;
    }

    // ----- Summen -----
    private HBox buildTotals() {
        GridPane g = new GridPane();
        g.setHgap(40);
        g.setVgap(5);
        int r = 0;

        addTotalRow(g, r++, "Nettobetrag", eur(netAmount), false);
        if (taxUsed) {
            addTotalRow(g, r++, "zzgl. " + percent(taxPercent) + " Umsatzsteuer", eur(taxAmount), false);
        }
        g.add(new Separator(), 0, r++, 2, 1);
        addTotalRow(g, r++, "Rechnungsbetrag", eur(grossAmount), true);
        if (paidAmount.signum() > 0) {
            addTotalRow(g, r++, "Bereits gezahlt", "- " + eur(paidAmount), false);
            addTotalRow(g, r++, "Noch zu zahlen", eur(openAmount()), true);
        }

        HBox box = new HBox(g);
        box.setAlignment(Pos.CENTER_RIGHT);
        return box;
    }

    // ----- Hinweise, Zahlungsbedingungen, Grußformel -----
    private VBox buildNotes() {
        VBox box = new VBox(10);
        if (!taxUsed) {
            box.getChildren().add(paragraph(company.noTaxNote(), 11));
        }
        box.getChildren().add(paragraph(paymentText(), 12));
        box.getChildren().add(new VBox(2,
                label("Mit freundlichen Grüßen", 12, false),
                label(company.companyName(), 12, true)));
        return box;
    }

    // ----- Fußzeile mit Firmen-, Kontakt- und Bankdaten -----
    private VBox buildFooter() {
        HBox columns = new HBox(40);
        for (List<String> col : footerColumns()) {
            VBox v = new VBox(1);
            for (String line : col) {
                Label l = label(line, 10, false);
                l.setStyle(l.getStyle() + " -fx-text-fill: #555555;");
                v.getChildren().add(l);
            }
            columns.getChildren().add(v);
        }
        VBox box = new VBox(8, new Separator(), columns);
        box.setPadding(new Insets(20, 0, 0, 0));
        return box;
    }

    // ---------- UI helpers ----------
    private Label label(String text, int size, boolean bold) {
        Label l = new Label(text);
        l.setStyle("-fx-text-fill: #1b1b1b; -fx-font-size: " + size + "px;"
                + (bold ? " -fx-font-weight: bold;" : ""));
        return l;
    }

    private Label paragraph(String text, int size) {
        Label l = label(text, size, false);
        l.setWrapText(true);
        return l;
    }

    private void addRight(GridPane grid, Label l, int col, int row) {
        grid.add(l, col, row);
        GridPane.setHalignment(l, HPos.RIGHT);
    }

    private void addTotalRow(GridPane g, int row, String name, String value, boolean bold) {
        int size = bold ? 14 : 12;
        g.add(label(name, size, bold), 0, row);
        Label v = label(value, size, bold);
        g.add(v, 1, row);
        GridPane.setHalignment(v, HPos.RIGHT);
    }

    private ColumnConstraints fixedColumn(double width) {
        ColumnConstraints cc = new ColumnConstraints(width);
        cc.setMinWidth(width);
        cc.setMaxWidth(width);
        return cc;
    }

    private ColumnConstraints growColumn() {
        ColumnConstraints cc = new ColumnConstraints();
        cc.setHgrow(Priority.ALWAYS);
        return cc;
    }

    private void showAlert(Alert.AlertType type, String title, String msg) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    // =====================================================================
    //  Datenbank
    // =====================================================================
    private void loadProjectDetails() {
        String query = """
                SELECT p.project_id, p.project_name, p.project_type, p.project_location,
                       p.start_date, p.end_date, p.actual_cost, p.payment,
                       p.tax_used, p.tax_percentage, p.tax_amount,
                       c.id AS customer_id, c.name, c.last_name, c.street, c.house_number,
                       c.city, c.zip
                FROM project p
                LEFT JOIN customer_details c ON p.customer_id = c.id
                WHERE p.project_id = ?
                """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pst = conn.prepareStatement(query)) {

            pst.setInt(1, projectId);

            try (ResultSet rs = pst.executeQuery()) {
                if (rs.next()) {
                    customerId = rs.getInt("customer_id");
                    customerName = (nz(rs.getString("name")) + " " + nz(rs.getString("last_name"))).trim();
                    customerStreet = (nz(rs.getString("street")) + " " + nz(rs.getString("house_number"))).trim();
                    customerCity = (nz(rs.getString("zip")) + " " + nz(rs.getString("city"))).trim();

                    projectName = nz(rs.getString("project_name"));
                    projectType = nz(rs.getString("project_type"));
                    projectLocation = nz(rs.getString("project_location"));
                    java.sql.Date sd = rs.getDate("start_date");
                    java.sql.Date ed = rs.getDate("end_date");
                    startDate = sd != null ? sd.toLocalDate() : null;
                    endDate = ed != null ? ed.toLocalDate() : null;

                    // Zahlung = Nettobetrag der Rechnung; Steuer wird immer aus der Zahlung berechnet
                    netAmount = nzDecimal(rs.getBigDecimal("payment"));
                    paidAmount = BigDecimal.ZERO;

                    taxUsed = rs.getBoolean("tax_used");
                    taxPercent = nzDecimal(rs.getBigDecimal("tax_percentage"));

                    taxAmount = taxUsed
                            ? netAmount.multiply(taxPercent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO;
                    grossAmount = netAmount.add(taxAmount);
                    loaded = true;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    // =====================================================================
    //  Gemeinsame Texte / Formatierung (Vorschau + PDF)
    // =====================================================================
    private String senderLine() {
        return company.companyName() + " · " + company.street() + " · " + company.zipCity();
    }

    private List<String> recipientLines() {
        List<String> lines = new ArrayList<>();
        if (!customerName.isBlank()) lines.add(customerName);
        if (!customerStreet.isBlank()) lines.add(customerStreet);
        if (!customerCity.isBlank()) lines.add(customerCity);
        return lines;
    }

    private List<String[]> metaRows() {
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"Rechnungsnummer:", invoiceNumber});
        rows.add(new String[]{"Rechnungsdatum:", DATE_FORMAT.format(invoiceDate)});
        rows.add(new String[]{"Leistungszeitraum:", servicePeriod()});
        if (customerId > 0) {
            rows.add(new String[]{"Kundennummer:", String.valueOf(customerId)});
        }
        return rows;
    }

    private String servicePeriod() {
        if (startDate != null && endDate != null && !startDate.equals(endDate)) {
            return DATE_FORMAT.format(startDate) + " – " + DATE_FORMAT.format(endDate);
        }
        LocalDate single = startDate != null ? startDate : (endDate != null ? endDate : invoiceDate);
        return DATE_FORMAT.format(single);
    }

    private String positionText() {
        StringBuilder sb = new StringBuilder(projectName.isBlank() ? "Dienstleistung" : projectName);
        if (!projectType.isBlank()) sb.append(" (").append(projectType).append(")");
        if (!projectLocation.isBlank()) sb.append("\nLeistungsort: ").append(projectLocation);
        return sb.toString();
    }

    private BigDecimal openAmount() {
        return grossAmount.subtract(paidAmount).max(BigDecimal.ZERO);
    }

    private String paymentText() {
        BigDecimal open = openAmount();
        if (open.signum() <= 0) {
            return "Der Rechnungsbetrag wurde bereits vollständig beglichen. Vielen Dank für Ihr Vertrauen!";
        }
        return "Bitte überweisen Sie den Betrag von " + eur(open) + " bis spätestens "
                + DATE_FORMAT.format(invoiceDate.plusDays(company.paymentDays()))
                + " ohne Abzug auf das unten angegebene Konto. Verwendungszweck: " + invoiceNumber + ".";
    }

    private List<List<String>> footerColumns() {
        List<String> companyLines = List.of(company.companyName(), company.ownerLine(), company.street(), company.zipCity());

        List<String> contact = new ArrayList<>();
        contact.add("Tel.: " + company.phone());
        contact.add("E-Mail: " + company.email());
        contact.add("Steuernummer: " + company.taxNumber());
        if (!company.vatId().isBlank()) contact.add("USt-IdNr.: " + company.vatId());

        List<String> bank = List.of("Bankverbindung", company.bankName(), "IBAN: " + company.iban(), "BIC: " + company.bic());

        return List.of(companyLines, contact, bank);
    }

    /** Deutsches Zahlenformat: 1.234,56 € */
    private String eur(BigDecimal value) {
        DecimalFormat df = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.GERMANY));
        df.setRoundingMode(RoundingMode.HALF_UP);
        return df.format(value) + " €";
    }

    /** 19 -> "19 %", 7.5 -> "7,5 %" */
    private String percent(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',') + " %";
    }

    private String nz(String s) {
        return s == null ? "" : s;
    }

    private BigDecimal nzDecimal(BigDecimal d) {
        return d == null ? BigDecimal.ZERO : d;
    }

    // =====================================================================
    //  PDF-Export (DIN-5008-ähnliches Layout, A4)
    // =====================================================================
    private void savePageAsPDF() {
        Stage currentStage = (Stage) scene.getWindow();

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Rechnung speichern");
        fileChooser.setInitialFileName("Rechnung_" + invoiceNumber + ".pdf");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF-Dateien", "*.pdf"));

        File file = fileChooser.showSaveDialog(currentStage);
        if (file == null) {
            return;
        }

        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(document, page)) {
                drawInvoice(document, cs);
            }

            document.save(file);
            showAlert(Alert.AlertType.INFORMATION, "Gespeichert",
                    "Die Rechnung wurde erfolgreich gespeichert:\n" + file.getAbsolutePath());

        } catch (Exception e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Fehler", "Die PDF-Datei konnte nicht erstellt werden:\n" + e.getMessage());
        }
    }

    private void drawInvoice(PDDocument document, PDPageContentStream cs) throws IOException {
        PDFont font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

        final float left = 56f;
        final float right = 539f;
        float y;

        // ----- Briefkopf -----
        drawText(cs, company.companyName(), left, 790, bold, 18);
        drawText(cs, company.ownerLine(), left, 775, font, 9);

        y = 790;
        for (String line : List.of(company.street(), company.zipCity(),
                "Tel.: " + company.phone(), "E-Mail: " + company.email())) {
            drawTextRight(cs, line, right, y, font, 9);
            y -= 12;
        }

        drawLogo(document, cs, font, bold, left, right);

        // ----- Absenderzeile (Fensterumschlag) -----
        drawText(cs, senderLine(), left, 712, font, 7);
        drawLine(cs, left, left + 250, 709);

        // ----- Empfänger -----
        y = 692;
        for (String line : recipientLines()) {
            drawText(cs, line, left, y, font, 11);
            y -= 14;
        }

        // ----- Rechnungsdaten rechts -----
        y = 692;
        for (String[] row : metaRows()) {
            drawText(cs, row[0], 330f, y, font, 10);
            drawTextRight(cs, row[1], right, y, font, 10);
            y -= 14;
        }

        // ----- Titel + Einleitung -----
        y = 600;
        drawText(cs, "Rechnung Nr. " + invoiceNumber, left, y, bold, 16);
        y -= 24;
        y = drawParagraph(cs,
                "Vielen Dank für Ihren Auftrag. Wir stellen Ihnen folgende Leistungen in Rechnung:",
                left, y, font, 10, right - left, 13);
        y -= 14;

        // ----- Tabelle -----
        final float colDesc = 86f, colQtyR = 330f, colUnitR = 435f, colTotalR = right;

        drawText(cs, "Pos.", left, y, bold, 9);
        drawText(cs, "Beschreibung", colDesc, y, bold, 9);
        drawTextRight(cs, "Menge", colQtyR, y, bold, 9);
        drawTextRight(cs, "Einzelpreis netto", colUnitR, y, bold, 9);
        drawTextRight(cs, "Gesamt netto", colTotalR, y, bold, 9);
        y -= 6;
        drawLine(cs, left, right, y);
        y -= 16;

        drawText(cs, "1", left, y, font, 10);
        drawTextRight(cs, "1", colQtyR, y, font, 10);
        drawTextRight(cs, eur(netAmount), colUnitR, y, font, 10);
        drawTextRight(cs, eur(netAmount), colTotalR, y, font, 10);

        float rowY = y;
        for (String part : positionText().split("\n")) {
            for (String l : wrap(part, font, 10, 190)) {
                drawText(cs, l, colDesc, rowY, font, 10);
                rowY -= 12;
            }
        }
        y = rowY - 2;
        drawLine(cs, left, right, y);
        y -= 22;

        // ----- Summen -----
        final float totLabelX = 330f;
        y = drawTotalRow(cs, "Nettobetrag", eur(netAmount), totLabelX, right, y, font, 10);
        if (taxUsed) {
            y = drawTotalRow(cs, "zzgl. " + percent(taxPercent) + " Umsatzsteuer", eur(taxAmount),
                    totLabelX, right, y, font, 10);
        }
        drawLine(cs, totLabelX, right, y + 8);
        y -= 3;
        y = drawTotalRow(cs, "Rechnungsbetrag", eur(grossAmount), totLabelX, right, y, bold, 11);
        if (paidAmount.signum() > 0) {
            y = drawTotalRow(cs, "Bereits gezahlt", "- " + eur(paidAmount), totLabelX, right, y, font, 10);
            y = drawTotalRow(cs, "Noch zu zahlen", eur(openAmount()), totLabelX, right, y, bold, 11);
        }
        y -= 12;

        // ----- Hinweise / Zahlung / Gruß -----
        if (!taxUsed) {
            y = drawParagraph(cs, company.noTaxNote(), left, y, font, 9, right - left, 12);
            y -= 8;
        }
        y = drawParagraph(cs, paymentText(), left, y, font, 10, right - left, 13);
        y -= 14;
        drawText(cs, "Mit freundlichen Grüßen", left, y, font, 10);
        y -= 14;
        drawText(cs, company.companyName(), left, y, bold, 10);

        // ----- Fußzeile -----
        final float footerTop = 92f;
        drawLine(cs, left, right, footerTop);
        float[] xs = {left, 215f, 385f};
        List<List<String>> cols = footerColumns();
        for (int i = 0; i < cols.size(); i++) {
            float fy = footerTop - 12;
            for (String line : cols.get(i)) {
                drawText(cs, line, xs[i], fy, font, 8);
                fy -= 10;
            }
        }
    }

    /**
     * Draws the logo in the free space between the company name (left) and the contact block (right).
     * Nothing else on the page is moved. If there is no room or no logo file, it is skipped.
     */
    private void drawLogo(PDDocument document, PDPageContentStream cs, PDFont font, PDFont bold,
                          float left, float right) throws IOException {
        byte[] bytes = loadLogoBytes();
        if (bytes == null) return;

        PDImageXObject logo = PDImageXObject.createFromByteArray(document, bytes, "logo");

        // where the company name / owner line end
        float nameEnd = left + bold.getStringWidth(safe(company.companyName(), bold)) / 1000f * 18;
        float ownerEnd = left + font.getStringWidth(safe(company.ownerLine(), font)) / 1000f * 9;
        float leftLimit = Math.max(nameEnd, ownerEnd) + 25;

        // where the contact block starts
        float contactStart = right;
        for (String line : List.of(company.street(), company.zipCity(),
                "Tel.: " + company.phone(), "E-Mail: " + company.email())) {
            float lineWidth = font.getStringWidth(safe(line, font)) / 1000f * 9;
            contactStart = Math.min(contactStart, right - lineWidth);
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

        cs.drawImage(logo, x, y, logoW, logoH);
    }

    // ---------- PDF helpers ----------
    private void drawText(PDPageContentStream cs, String text, float x, float y, PDFont font, float size)
            throws IOException {
        cs.beginText();
        cs.setFont(font, size);
        cs.newLineAtOffset(x, y);
        cs.showText(safe(text, font));
        cs.endText();
    }

    private void drawTextRight(PDPageContentStream cs, String text, float rightX, float y, PDFont font, float size)
            throws IOException {
        String t = safe(text, font);
        float width = font.getStringWidth(t) / 1000f * size;
        drawText(cs, t, rightX - width, y, font, size);
    }

    /** Draws wrapped text and returns the y position for the next line. */
    private float drawParagraph(PDPageContentStream cs, String text, float x, float y, PDFont font,
                                float size, float maxWidth, float leading) throws IOException {
        for (String line : wrap(text, font, size, maxWidth)) {
            drawText(cs, line, x, y, font, size);
            y -= leading;
        }
        return y;
    }

    private float drawTotalRow(PDPageContentStream cs, String name, String value, float labelX, float rightX,
                               float y, PDFont font, float size) throws IOException {
        drawText(cs, name, labelX, y, font, size);
        drawTextRight(cs, value, rightX, y, font, size);
        return y - 15;
    }

    private void drawLine(PDPageContentStream cs, float x1, float x2, float y) throws IOException {
        cs.setLineWidth(0.5f);
        cs.moveTo(x1, y);
        cs.lineTo(x2, y);
        cs.stroke();
    }

    private List<String> wrap(String text, PDFont font, float size, float maxWidth) throws IOException {
        List<String> lines = new ArrayList<>();
        for (String paragraph : nz(text).split("\n")) {
            StringBuilder current = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                String candidate = current.length() == 0 ? word : current + " " + word;
                float width = font.getStringWidth(safe(candidate, font)) / 1000f * size;
                if (current.length() == 0 || width <= maxWidth) {
                    current = new StringBuilder(candidate);
                } else {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                }
            }
            lines.add(current.toString());
        }
        return lines;
    }

    /** Replaces characters the PDF font cannot encode (the PDF would otherwise fail to save). */
    private String safe(String text, PDFont font) {
        if (text == null) return "";
        String cleaned = text.replace('\u00A0', ' ').replace('\n', ' ').replace('\r', ' ');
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

    public Scene getScene() {
        return scene;
    }
}
