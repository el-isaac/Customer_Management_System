package Pages;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.print.*;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.InnerShadow;
import javafx.scene.image.WritableImage;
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

import java.io.File;
import java.math.BigDecimal;
import java.sql.*;

public class Project_Details {

    private int projectId;
    private Scene scene;

    private Label lbl_id = new Label();
    private Label lbl_name = new Label();
    private Label lbl_cname = new Label();
    private Label lbl_phone = new Label();
    private Label lbl_type = new Label();
    private Label lbl_address = new Label();
    private Label lbl_email= new Label();
    private Label lbl_start = new Label();
    private Label lbl_end = new Label();
    private Label lbl_actual = new Label();
    private Label lbl_payment = new Label();
    private Label lbl_totalMaterialCost = new Label();
    private Label lbl_taxUsed = new Label();
    private Label lbl_taxPercentage = new Label();
    private Label lbl_taxAmount = new Label();

    private VBox invoice;

    private TableView<Project_Materials> project_material;
    private ObservableList<Project_Materials> viewProjectItem = FXCollections.observableArrayList();

    public Project_Details(int projectId) {
        this.projectId = projectId;
        initializeComponents();
    }

    private void initializeComponents() {
        DropShadow outerShadow = new DropShadow(10, 4, 4, null);
        InnerShadow innerShadow = new InnerShadow(10, -4, -4, null);

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(20));
        root.setPrefSize(595, 842);
        root.getStyleClass().add("root");

        // ---------- Header ----------
        HBox header = new HBox(5);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setEffect(outerShadow);
        header.getStyleClass().add("primary");
        NeumorphismUtil.apply(header, false);

        Button back = new Button("← Back");
        back.getStyleClass().add("back-button");
        back.setOnAction(e -> {
            SceneManager.showScene(new New_Project().getScene());
        });

        Label title = new Label("Invoice");
        title.setAlignment(Pos.TOP_CENTER);
        title.getStyleClass().add("page-title");
        HBox.setHgrow(title, Priority.ALWAYS);
        header.getChildren().addAll(back, title);

        // ---------- Project Info ----------
        GridPane infoGrid = new GridPane();
        infoGrid.setHgap(20);
        infoGrid.setVgap(5);
        infoGrid.setPadding(new Insets(2));
        infoGrid.getStyleClass().add("primary");


        Label invoiceTitle = new Label("INVOICE");
        invoiceTitle.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: black");

        Label companyName = new Label("TI Electric");
        companyName.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #0D1B2A ");

        Label info = new Label("Phone: 613-981-7432\nE-Mail: Tamim_2336@hotmail.com\nFacebook: Facebook.com/TI Electric");


        //infoGrid.add(invoiceTitle, 0, 0);
       // GridPane.setHalignment(invoiceTitle, HPos.CENTER);
       // GridPane.setColumnSpan(invoiceTitle, 2);

        infoGrid.add(companyName, 0 ,1);
        GridPane.setHalignment(companyName, HPos.LEFT);



        int rowStart = 2;
        addInfoRow(infoGrid, rowStart + 0, "Invoice #:", lbl_id);
        addInfoRow(infoGrid, rowStart + 1, "Invoice Date:", lbl_start);
        addInfoRow(infoGrid, rowStart + 2, "Due Date:", lbl_end);

        Label gap = new Label("\n");
        Label billTo = new Label("Bill To:");
        billTo.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: black");

        infoGrid.add(gap, 0, 5);
        infoGrid.add(billTo, 0, 6);
        addInfoRow(infoGrid, rowStart + 6, "Customer Name:", lbl_cname);
        addInfoRow(infoGrid, rowStart + 7, "Address:", lbl_address);
        addInfoRow(infoGrid, rowStart + 8, "Email / Phone:", lbl_email);



        // ---------- Project Material Table ----------
        project_material = new TableView<>();
        project_material.setPrefHeight(150);
        project_material.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        project_material.getStyleClass().add("invoice-table-view");


        TableColumn<Project_Materials, String> nameCol = new TableColumn<>("Material Name");
        nameCol.setCellValueFactory(new PropertyValueFactory<>("material_name"));

        TableColumn<Project_Materials, Integer> quantityCol = new TableColumn<>("Quantity");
        quantityCol.setCellValueFactory(new PropertyValueFactory<>("quantity"));

        TableColumn<Project_Materials, BigDecimal> priceCol = new TableColumn<>("Unit Price");
        priceCol.setCellValueFactory(new PropertyValueFactory<>("price"));
        formatAsCurrency(priceCol);

        TableColumn<Project_Materials, BigDecimal> totalCol = new TableColumn<>("Total Price $");
        totalCol.setCellValueFactory(new PropertyValueFactory<>("total"));
        formatAsCurrency(totalCol);

        project_material.getColumns().addAll( nameCol, quantityCol, priceCol, totalCol);

        VBox tableContainer = new VBox(10, project_material);
        tableContainer.setPadding(new Insets(10));
        tableContainer.setEffect(outerShadow);
        tableContainer.getStyleClass().add("invoice-table-container");

        GridPane infoGrid2 = new GridPane();
        infoGrid2.setHgap(20);
        infoGrid2.setVgap(5);
        infoGrid2.setPadding(new Insets(2));
        infoGrid2.getStyleClass().add("invoice-info");


        addInfoRow(infoGrid2, 0,"Actual Cost:", lbl_actual);
        addInfoRow(infoGrid2, 1,"Payment:", lbl_payment);
        addInfoRow(infoGrid2, 2, "Tax Used:", lbl_taxUsed);
        addInfoRow(infoGrid2, 3, "Tax %:", lbl_taxPercentage);
        addInfoRow(infoGrid2, 4, "Tax Amount:", lbl_taxAmount);
        addInfoRow(infoGrid2, 5, "Total Material Cost:", lbl_totalMaterialCost);

        invoice = new VBox(40, invoiceTitle, infoGrid, tableContainer, infoGrid2);
        invoice.setPadding(new Insets(40));
        invoice.setSpacing(20);
        invoice.setPrefWidth(1000);
        invoice.setPrefHeight(1200);
        invoice.setMaxWidth(800);
        invoice.setMaxHeight(1200);
        invoice.getStyleClass().add("");

        HBox invoiceBox = new HBox();
        invoiceBox.setPadding(new Insets(20));
        invoiceBox.setAlignment(Pos.CENTER);
        invoiceBox.getChildren().addAll(invoice);

        // Make table container and table grow with window
        VBox.setVgrow(tableContainer, Priority.ALWAYS);
        VBox.setVgrow(project_material, Priority.ALWAYS);

        // ---------- Footer ----------
        HBox footer = new HBox();
        footer.setAlignment(Pos.CENTER);
        footer.setPadding(new Insets(10));

        Button print = new Button("Save as");
        print.getStyleClass().add("button-save");
        print.setOnAction(e -> savePageAsPDF());

        ScrollPane scrollPane = new ScrollPane(invoiceBox);
        scrollPane.getStyleClass().add("scroll-pane");
        scrollPane.setFitToWidth(true);
        scrollPane.setFitToHeight(false);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        footer.getChildren().add(print);
        root.setTop(header);
        root.setCenter(scrollPane);
        root.setBottom(footer);

        scene = new Scene(root, 900, 800);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());

        // Responsive bindings: scale grid and table to scene size
        infoGrid.maxWidthProperty().bind(scene.widthProperty().subtract(40));
        tableContainer.prefWidthProperty().bind(scene.widthProperty().subtract(40));
        project_material.prefWidthProperty().bind(scene.widthProperty().subtract(60));

        // Lets table height take a proportional area of the window
        project_material.prefHeightProperty().bind(scene.heightProperty().multiply(0.42));

        // Optional: when shown, ensure controls recalculate sizes
        scene.windowProperty().addListener((obs, oldwindow, newWindow) ->{
            if(newWindow != null){
                newWindow.setOnShown(e -> project_material.refresh());
            }
        });

        loadProjectDetails();
        loadProjectMaterial();
    }

    private void addInfoRow(GridPane grid, int row, String labelText, Label valueLabel) {
        Label lbl = new Label(labelText);
        lbl.getStyleClass().add("label-bold");
        valueLabel.getStyleClass().add("label-value");
        grid.add(lbl, 0, row);
        grid.add(valueLabel, 1, row);
    }

    private void loadProjectDetails() {
        String query = "SELECT p.project_id, p.project_name, c.name AS customer_name, c.last_name, c.email, c.contact, c.street, c.house_number, c.city, c.zip, " +
                "p.start_date, p.end_date, p.actual_cost, p.payment, " +
                "p.tax_used, p.tax_percentage, p.tax_amount " +
                "FROM project p " +
                "JOIN customer_details c ON p.customer_id = c.id " +
                "WHERE p.project_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pst = conn.prepareStatement(query)) {
            pst.setInt(1, projectId);
            ResultSet rs = pst.executeQuery();
            if (rs.next()) {
                lbl_id.setText(String.valueOf(rs.getInt("project_id")));
                lbl_name.setText(rs.getString("project_name"));
                lbl_cname.setText(rs.getString("customer_name") + " " + rs.getString("last_name"));

                lbl_email.setText(rs.getString("email") + " / " + rs.getString("contact"));
                lbl_address.setText(rs.getString("street") + " " + rs.getString("house_number") + ", " + rs.getString("city") + " " + rs.getString("zip"));
                lbl_start.setText(String.valueOf(rs.getDate("start_date")));
                lbl_end.setText(String.valueOf(rs.getDate("end_date")));
                lbl_actual.setText("$" + rs.getBigDecimal("actual_cost"));
                lbl_payment.setText("$" + rs.getBigDecimal("payment"));

                //tax Info
                lbl_taxUsed.setText(rs.getBoolean("tax_used") ? "Yes" : "No");

                BigDecimal taxPercentage = rs.getBigDecimal("tax_percentage");
                BigDecimal taxAmount = rs.getBigDecimal("tax_amount");

                lbl_taxPercentage.setText("%" + taxPercentage);
                //lbl_taxAmount.setText("$" + taxAmount.toPlainString());

                lbl_taxAmount.setText("$" + taxAmount);

                //lbl_totalMaterialCost.setText("%" + finalTotal.toPlainString());

            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void loadProjectMaterial() {
        //String query = "SELECT pm.id AS material_id, m.name AS material_name, pm.quantity, pm.unit_price, pm.total_price, " +
          //      "(SELECT SUM(pm2.total_price) FROM project_material pm2 WHERE pm2.project_id = pm.project_id) AS grand_total_cost " +
            //    "FROM project_material pm JOIN material m ON pm.material_id = m.id WHERE pm.project_id = ?";

        String query = """
                SELECT pm.id AS material_id,
                COALESCE(m.name, 'Deleted Material') AS material_name,
                pm.quantity,
                pm.unit_price,
                pm.total_price,
                (SELECT SUM(pm2.total_price) FROM project_material pm2 WHERE pm2.project_id = pm.project_id) AS grand_total_cost
                FROM project_material pm
                LEFT JOIN material m ON pm.material_id = m.id WHERE pm.project_id = ?
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement pst = conn.prepareStatement(query)) {

            pst.setInt(1, projectId);
            ResultSet rs = pst.executeQuery();

            viewProjectItem.clear();

            BigDecimal subtotal = BigDecimal.ZERO;

            while (rs.next()) {
                int id = rs.getInt("material_id");
                String name = rs.getString("material_name");
                int quantity = rs.getInt("quantity");
                BigDecimal price = rs.getBigDecimal("unit_price");
                BigDecimal total = rs.getBigDecimal("total_price");

                subtotal = subtotal.add(total);
                lbl_totalMaterialCost.setText("$" + subtotal.toPlainString());

                viewProjectItem.add(new Project_Materials(projectId, name, quantity, price, total));
            }
            lbl_totalMaterialCost.setText("$" + subtotal.toPlainString());
            project_material.setItems(viewProjectItem);
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void formatAsCurrency(TableColumn<Project_Materials, BigDecimal> column){
        column.setCellFactory(col -> new TableCell<Project_Materials, BigDecimal>(){
            @Override
            protected void updateItem(BigDecimal value, boolean empty){
                super.updateItem(value, empty);
                if(empty || value == null){
                    setText(null);
                }else{
                    setText("$" + value.toPlainString());
                }
            }
        });
    }

    private void savePageAsPDF(){

        Stage currentStage = (Stage) scene.getWindow();

        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Save PDF");

        fileChooser.setInitialFileName("invoice.pdf");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PDF Files", "*.pdf"));

        File file = fileChooser.showSaveDialog(currentStage);

        if(file == null) {
            return;
        }

        try {

            PDDocument document = new PDDocument();
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);

            PDFont font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDFont boldFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

            PDPageContentStream cs = new PDPageContentStream(document, page);

            float y = 780; // start top of page\
            float margin = 50;

            // Header
            cs.beginText();
            cs.setFont(boldFont, 22);
            cs.newLineAtOffset(250, y);
            cs.showText("Invoice");
            cs.endText();

            y -= 40;

            // Company Info
            y = writeLine(cs, "TI Electric", margin, y, boldFont, 16);
            y = writeLine(cs, "Phone: 613-981-7432", margin, y, font, 12);
            y = writeLine(cs, "Email: Tamim_2336@hotmail.com", margin, y, font, 12);
            y = writeLine(cs, "Facebook: Facebook.com/TI Electric", margin, y, font, 12);

            y -= 20;

            //Invoice Ino
            y = writeLine(cs, "Invoice #: " + lbl_id.getText(), margin, y, boldFont, 12);
            y = writeLine(cs, "Invoice Date: " + lbl_start.getText(), margin, y, font, 12);
            y = writeLine(cs, "Due Date: " + lbl_end.getText(), margin, y, font, 12);
            y -= 20;

            //Bill to
            y = writeLine(cs, "Bill to: ", margin, y, boldFont, 14);
            y = writeLine(cs, "Customer Name: " + lbl_name.getText(), margin, y, font, 12);
            y = writeLine(cs, "Address: " +lbl_address.getText(), margin, y, font, 12);
            y = writeLine(cs, "Email / Phone: " + lbl_email.getText() + " / " + lbl_phone.getText(), margin, y, font, 12);

            y -= 25;

            // table header
            cs.beginText();
            cs.setFont(boldFont, 12);
            cs.newLineAtOffset(margin, y);

            cs.showText("Description");
            cs.newLineAtOffset(220, 0);
            cs.showText("Qty");
            cs.newLineAtOffset(80, 0);
            cs.showText("Price");
            cs.newLineAtOffset(80, 0);
            cs.showText("Total");
            cs.endText();

            y -= 5;

            cs.moveTo(margin, y);
            cs.lineTo(550, y);
            cs.stroke();

            y -= 20;

            // table data
            BigDecimal subtotal = BigDecimal.ZERO;
            for (Project_Materials item : viewProjectItem) {

                subtotal = subtotal.add(item.getTotal());

                cs.beginText();
                cs.setFont(font, 11);
                cs.newLineAtOffset(margin, y);

                cs.showText(item.getMaterial_name());

                cs.newLineAtOffset(220, 0);
                cs.showText(String.valueOf(item.getQuantity()));

                cs.newLineAtOffset(80, 0);
                cs.showText(String.valueOf(item.getPrice()));

                cs.newLineAtOffset(80, 0);
                cs.showText(String.valueOf(item.getTotal()));

                cs.endText();

                y -= 20;
            }

            // total
            BigDecimal taxAmount = lbl_taxAmount.getText().isEmpty()
                    ? BigDecimal.ZERO
                    : new BigDecimal(lbl_taxAmount.getText().replace("$", ""));

            BigDecimal totalDue = subtotal.add(taxAmount);

            y = writeLine(cs, "Subtotal: $" + subtotal, 350, y, boldFont, 12);

            y = writeLine(cs, "HST (" + lbl_taxPercentage.getText() + "): $" + taxAmount,
                    350, y, boldFont, 12);

            y = writeLine(cs, "Total Due: $" + String.format("%.2f", totalDue),
                    350, y, boldFont, 14);

            y -=30;

            // Payment Method
            y = writeLine(cs, "Payment Method: Cash / E-Transfer / Cheque",
                    margin, y, font, 12);

            y -=20;

            // footer

            y = writeLine(cs, "Thanks for choosing TI Electric!",
                    margin, y, boldFont, 13);
            cs.close();

            document.save(file);
            document.close();

            System.out.println("PDF saved successfully: " + file.getAbsolutePath());

        }catch(Exception e){
            e.printStackTrace();
        }
    }

    private float writeLine(PDPageContentStream cs, String text, float x, float y, PDFont font, int fontSize) throws Exception{
        cs.beginText();
        cs.setFont(font, fontSize);
        cs.newLineAtOffset(x, y);
        cs.showText(text);
        cs.endText();

        return y - 18; // move down for next line
    }


    public Scene getScene() {
        return scene;
    }
}
