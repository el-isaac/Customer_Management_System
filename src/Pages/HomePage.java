// java
package Pages;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;


import javafx.scene.paint.Color;

import java.awt.*;
import java.net.URL;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class HomePage {
    private Scene scene;
    private Label lbl_custNo, lbl_totalMat, lbl_projNo;

    public HomePage() {
        initializeComponents();
    }

    private void initializeComponents() {
        BorderPane root = new BorderPane();
        root.getStyleClass().add("root-pane");
        root.setPadding(new Insets(20));

        // ---------- TOP NAVBAR ----------
        HBox topBar = new HBox();
        topBar.getStyleClass().add("primary");
        NeumorphismUtil.apply(topBar, false);
        topBar.setPadding(new Insets(15));
        topBar.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("⚡ TI Electric");
        title.getStyleClass().add("page-title");
        topBar.getChildren().add(title);
        root.setTop(topBar);

        // ---------- SIDEBAR ----------
        VBox sidebar = new VBox(15);
        sidebar.getStyleClass().add("primary");
        sidebar.setPadding(new Insets(20));
        sidebar.setPrefWidth(200);
        sidebar.setMinWidth(200);
        sidebar.setMaxWidth(280);

        Button btnNewCustomer = createSidebarButton("\uD83D\uDC64 Register Customer");
        btnNewCustomer.setOnAction(e -> {
            SceneManager.showScene(new Customer_Registration().getScene());
        });

        Button btnNewProject = createSidebarButton("\uD83D\uDC77 Start Project");
        btnNewProject.setOnAction(e -> {
           SceneManager.showScene(new New_Project().getScene());
        });

        Button btnManageMaterials = createSidebarButton("\uD83D\uDCA1 Manage Materials");
        btnManageMaterials.setOnAction(e -> {
            SceneManager.showScene(new Manage_Materials().getScene());
        });

        Button btnViewQuotation = createSidebarButton("\uD83D\uDCAC Quotation");
        btnViewQuotation.setOnAction(e ->{
            SceneManager.showScene(new Quotation().getScene());
        });

        Button btnViewStatistics = createSidebarButton("\uD83D\uDCCA Statistics");
        btnViewStatistics.setOnAction(e->{
            SceneManager.showScene(new Statistics().getScene());
        });

        Button btnViewInventory = createSidebarButton("\uD83D\uDCE6 Inventory");
        btnViewInventory.setOnAction(e ->{
            SceneManager.showScene(new Inventory().getScene());
        });

        Button btnViewSetting = createSidebarButton("\uD83D\uDEE0 Setting");
        btnViewSetting.setOnAction(e ->{
            SceneManager.showScene(new Setting().getScene());
        });

        sidebar.getChildren().addAll(btnNewCustomer, btnNewProject, btnManageMaterials, btnViewQuotation, btnViewInventory, btnViewStatistics, btnViewSetting);
        root.setLeft(sidebar);

        // ---------- MAIN DASHBOARD CARDS ----------
        HBox cardsContainer = new HBox(30);
        cardsContainer.setPadding(new Insets(30));
        cardsContainer.setAlignment(Pos.CENTER);

        VBox cardCustomers = createCard("\uD83D\uDC65 Total Customers");
        lbl_custNo = createCardNumber();
        cardCustomers.getChildren().add(lbl_custNo);

        VBox cardProjects = createCard("\uD83D\uDDC3 Total Projects");
        lbl_projNo = createCardNumber();
        cardProjects.getChildren().add(lbl_projNo);

        VBox cardMaterials = createCard("\uD83D\uDD0B Total Materials");
        lbl_totalMat = createCardNumber();
        cardMaterials.getChildren().add(lbl_totalMat);

        // make cards clickable and open related pages
        cardCustomers.setOnMouseClicked(e -> {
            SceneManager.showScene(new Customer_Registration().getScene());
        });
        cardProjects.setOnMouseClicked(e -> {
            SceneManager.showScene(new New_Project().getScene());
        });
        cardMaterials.setOnMouseClicked(e -> {
            SceneManager.showScene(new Manage_Materials().getScene());
        });

        Label lbl_company = new Label("TI⚡Electric");
        lbl_company.getStyleClass().add("logo");
        NeumorphismUtil.apply(lbl_company, true);
        HBox companyLogoContainer = new HBox(30);
        companyLogoContainer.setPadding(new Insets(30));
        companyLogoContainer.setAlignment(Pos.CENTER);


        // cursor feedback
        cardCustomers.setCursor(Cursor.HAND);
        cardProjects.setCursor(Cursor.HAND);
        cardMaterials.setCursor(Cursor.HAND);

        // allow cards to grow
        HBox.setHgrow(cardCustomers, Priority.ALWAYS);
        HBox.setHgrow(cardProjects, Priority.ALWAYS);
        HBox.setHgrow(cardMaterials, Priority.ALWAYS);

        cardCustomers.setMaxWidth(Double.MAX_VALUE);
        cardProjects.setMaxWidth(Double.MAX_VALUE);
        cardMaterials.setMaxWidth(Double.MAX_VALUE);

        cardsContainer.getChildren().addAll(cardCustomers, cardProjects, cardMaterials);
        companyLogoContainer.getChildren().add(lbl_company);

        VBox title_cardsContainer = new VBox(cardsContainer, companyLogoContainer);



        HBox content = new HBox(20,sidebar, title_cardsContainer);
        content.setPadding(new Insets(20));
        content.setFillHeight(true);
        root.setCenter(content);

        HBox bottomBar = new HBox(20);
        bottomBar.setAlignment(Pos.CENTER_LEFT);
        bottomBar.setPadding(new Insets(15));

        Label ownerName = new Label("Tamim Is-haq");
        ownerName.getStyleClass().add("developer-label");


        Label developerName = new Label("Developed by Elham Isaac");
        developerName.getStyleClass().add("developer-label");

        HBox iconsBox = new HBox(15);
        iconsBox.setAlignment(Pos.CENTER_RIGHT);

        HBox ownerIcons = new HBox(15);
        ownerIcons.setAlignment(Pos.CENTER_LEFT);

        ownerIcons.getChildren().addAll(
                createIcon("M2 4h20v16H2V4zm10 7L2 6v2l10 5 10-5V6l-10 5z", "#4B5563", "Tamim_2336@hotmail.com", "mailto:Tamim_2336@hotmail.com"),
                createIcon("M6.6 10.8a15.1 15.1 0 006.6 6.6l2.2-2.2c.3-.3.7-.4 1.1-.3 1.2.4 2.5.6 3.8.6.6 0 1 .4 1 1V21c0 .6-.4 1-1 1C10.3 22 2 13.7 2 3c0-.6.4-1 1-1h4.5c.6 0 1 .4 1 1 0 1.3.2 2.6.6 3.8.1.4 0 .8-.3 1.1l-2.2 2.2z", "#16A34A", "+1 613-981-7432",""),
                createIcon("M22 12a10 10 0 1 0-11.6 9.9v-7H7.9v-3h2.5V9.4c0-2.5 1.5-3.9 3.8-3.9 1.1 0 2.2.2 2.2.2v2.4h-1.2c-1.2 0-1.6.8-1.6 1.5v1.8h2.8l-.4 3h-2.4v7A10 10 0 0 0 22 12", "#3B82F6", "", "https://facebook.com/profile.php?id=61586199810305")
        );

        iconsBox.getChildren().addAll(
                createIcon("M12 .5C5.7.5.5 5.7.5 12c0 5.1 3.3 9.4 7.8 10.9.6.1.8-.2.8-.6v-2c-3.2.7-3.9-1.4-3.9-1.4-.5-1.2-1.2-1.5-1.2-1.5-1-.7.1-.7.1-.7 1.1.1 1.7 1.1 1.7 1.1 1 .1.8 2 .8 2 .9 1.5 2.5 1 3.1.8.1-.7.4-1 .7-1.2-2.6-.3-5.3-1.3-5.3-5.7 0-1.3.5-2.3 1.1-3.1-.1-.3-.5-1.5.1-3.1 0 0 .9-.3 3.1 1.1.9-.2 1.8-.3 2.7-.3s1.8.1 2.7.3c2.2-1.4 3.1-1.1 3.1-1.1.6 1.6.2 2.8.1 3.1.7.8 1.1 1.8 1.1 3.1 0 4.4-2.7 5.3-5.3 5.7.4.3.8 1 .8 2v3c0 .4.2.7.8.6A10 10 0 0 0 23.5 12C23.5 5.7 18.3.5 12 .5z", "#444444", "", "https://github.com/el-isaac"),
                createIcon("M20.4 20.4h-3.6v-5.5c0-1.3 0-3-1.8-3s-2.1 1.4-2.1 2.9v5.6H9.3V9h3.4v1.6h.1c.5-.9 1.7-1.8 3.5-1.8 3.7 0 4.4 2.4 4.4 5.5v6.1zM5.3 7.4c-1.1 0-2-.9-2-2s.9-2 2-2 2 .9 2 2-.9 2-2 2zm1.8 13H3.5V9h3.6v11.4z", "#1877F2", "","https://linkedin.com/in/elham-isaac/en")
        );

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        bottomBar.getChildren().addAll(ownerName, ownerIcons, spacer, developerName, iconsBox);
        root.setBottom(bottomBar);

        scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());


        // Sidebar width proportional to window width
        sidebar.prefWidthProperty().bind(scene.widthProperty().multiply(0.18));

        // Cards width/height responsive to scene size minus sidebar
        cardCustomers.prefWidthProperty().bind(scene.widthProperty()
                .subtract(sidebar.prefWidthProperty())
                .subtract(120) // margins / spacing buffer
                .divide(3));
        cardProjects.prefWidthProperty().bind(cardCustomers.prefWidthProperty());
        cardMaterials.prefWidthProperty().bind(cardCustomers.prefWidthProperty());

        cardCustomers.prefHeightProperty().bind(scene.heightProperty().multiply(0.35));
        cardProjects.prefHeightProperty().bind(cardCustomers.prefHeightProperty());
        cardMaterials.prefHeightProperty().bind(cardCustomers.prefHeightProperty());

        setDataToCards(); // async database load
    }


    private Button createSidebarButton(String text) {
        Button btn = new Button(text);
        NeumorphismUtil.applyWithHover(btn);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.getStyleClass().add("sidebar-button");
        return btn;
    }

    private VBox createCard(String title) {
        VBox card = new VBox(10);
        NeumorphismUtil.applyWithHover(card);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(20));
        card.setPrefSize(100, 100);
        card.getStyleClass().add("card");

        Label lblTitle = new Label(title);
        //lblTitle.getStyleClass().add("card");
        card.getChildren().add(lblTitle);
        return card;
    }

    private Label createCardNumber() {
        Label lbl = new Label("0");
        //lbl.getStyleClass().add("card");
        return lbl;
    }

    private void setDataToCards() {
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                try (Connection conn = DatabaseConnection.getConnection()) {
                    PreparedStatement pst = conn.prepareStatement("SELECT COUNT(*) FROM customer_details");
                    ResultSet rs = pst.executeQuery();
                    if (rs.next()) {
                        int custCount = rs.getInt(1);
                        Platform.runLater(() -> lbl_custNo.setText(String.valueOf(custCount)));
                    }

                    pst = conn.prepareStatement("SELECT COUNT(*) FROM material");
                    rs = pst.executeQuery();
                    if (rs.next()) {
                        int matCount = rs.getInt(1);
                        Platform.runLater(() -> lbl_totalMat.setText(String.valueOf(matCount)));
                    }

                    pst = conn.prepareStatement("SELECT COUNT(*) FROM project");
                    rs = pst.executeQuery();
                    if (rs.next()) {
                        int projCount = rs.getInt(1);
                        Platform.runLater(() -> lbl_projNo.setText(String.valueOf(projCount)));
                    }

                } catch (SQLException e) {
                    e.printStackTrace();
                }
                return null;
            }
        };
        new Thread(task).start();
    }


    private HBox createIcon(String svgPath, String color, String text,String url){
        SVGPath icon = new SVGPath();
        NeumorphismUtil.apply(icon, false);
        icon.setContent(svgPath);

        icon.setFill(Color.web(color));
        Label label = new Label(text);
        label.getStyleClass().add("developer-label");

        HBox container = new HBox(8);
        container.setAlignment(Pos.CENTER_LEFT);
        container.setMinHeight(30);
        container.setMinWidth(30);
        container.setSpacing(10);
        container.getStyleClass().add("social-icon");

        container.getChildren().addAll(icon, label);
        container.setOnMouseClicked(e ->{
            if(url != null && !url.isEmpty()){
                openLink(url);
            }
        });
        return container;
    };

    private void openLink(String link){
        try{
            Desktop.getDesktop().browse(new java.net.URI(link));
        }catch(Exception e){
            e.printStackTrace();
        }
    }


    public Scene getScene() {
        return scene;
    }
}
