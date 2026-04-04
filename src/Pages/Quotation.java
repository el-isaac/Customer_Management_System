package Pages;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.scene.*;
import javafx.scene.layout.*;
import javafx.geometry.*;
import javafx.scene.control.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Optional;


public class Quotation {
    private Scene scene;
    private ComboBox<Item> list_material;
    private Label lbl_selected, lbl_materialCost, lbl_materialCostAfterPercent, lbl_totalPercentCost;
    private CheckBox cb;


    private ObservableList<Item> items = FXCollections.observableArrayList();
    private ObservableList<SelectedItem> selectedItems = FXCollections.observableArrayList();



    public Quotation(){
        initializeComponents();
    }

    private void initializeComponents(){

        BorderPane root = new BorderPane();
        root.getStyleClass().add("root");
        root.setPadding(new Insets(20));

        HBox topBar = new HBox(20);
        topBar.getStyleClass().add("primary");
        NeumorphismUtil.apply(topBar, false);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(20));

        Label title = new Label("Quotation");
        title.getStyleClass().add("page-title");


        Button btnBack = new Button("← Home");
        btnBack.getStyleClass().add("back-button");
        btnBack.setOnAction(e->{
          SceneManager.showScene(new HomePage().getScene());
        });

        topBar.getChildren().addAll(btnBack, title);

        VBox  content = new VBox(10);
        content.setPadding(new Insets(3));
        content.setSpacing(20);
        content.getStyleClass().add("primary");
        NeumorphismUtil.apply(content, true);

        Label selectMaterialLabel = new Label("Select Material");
        selectMaterialLabel.getStyleClass().add("section-label");

        cb = new CheckBox("Include Percentage (%)");
        cb.getStyleClass().add("primary");
        NeumorphismUtil.apply(cb, false);
        cb.setOnAction(e -> updateSelectedLabel());


        list_material = new ComboBox<>(items);
        NeumorphismUtil.apply(list_material, false);
        list_material.getStyleClass().add("list-view");
        list_material.setPromptText("Material List");
        list_material.setOnAction(e -> selectMaterial());
        lbl_selected = new Label("Selected Items: None");
        lbl_materialCost = new Label("Total Material Cost: $0.00");
        lbl_totalPercentCost = new Label("+ Percentage : $0.00" );
        lbl_materialCostAfterPercent = new Label("Total: $0.00");
        lbl_materialCostAfterPercent.getStyleClass().add("total-label");
        NeumorphismUtil.apply(lbl_materialCostAfterPercent, false);

        content.getChildren().addAll(selectMaterialLabel ,list_material, lbl_selected, lbl_materialCost, lbl_totalPercentCost,cb, lbl_materialCostAfterPercent);
        content.setAlignment(Pos.TOP_CENTER);

        root.setTop(topBar);
        root.setCenter(content);

        loadMaterials();
        scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());


    }

    private void selectMaterial(){
        Item selected = list_material.getSelectionModel().getSelectedItem();
        if(selected == null) return;


        //int availableQty = selected.getQuantity(); //stock from DB

        TextInputDialog dialog = new TextInputDialog("1");
        dialog.setTitle("Material Quantity");
        dialog.setHeaderText("Enter Quantity for " + selected.getName());

        Optional<String>  result = dialog.showAndWait();

        result.ifPresent(q ->{
            try{
                int quantity = Integer.parseInt(q);

                if(quantity <= 0){
                    showAlert("Invalid Quantity", "Quantity must be greater than zero");
                    return;
                }

                // prevent duplicate material entry
                for(SelectedItem si: selectedItems){
                    if(si.getItem().getId() == selected.getId()){
                        showAlert("Duplicate Material", "This material is already added.");
                        return;
                    }
                }

                selectedItems.add(new SelectedItem(selected, quantity));
                updateSelectedLabel();

            }catch(NumberFormatException ex){
                showAlert("Invalid Input", "Please enter a valid number");
            }
        });

        Platform.runLater(()->
                list_material.getSelectionModel().clearSelection()
        );
    }

    private void updateSelectedLabel(){
        if(selectedItems.isEmpty()){
            lbl_selected.setText("Selected Items: None");

            lbl_materialCost.setText("Total Material Cost: $0.00");
            return;
        }
        BigDecimal percent = cb.isSelected() ? Config.getPercentage() : BigDecimal.ZERO; // get percentage value from config
        StringBuilder sb = new StringBuilder("Selected Items: \n");
        BigDecimal total = BigDecimal.ZERO;
        for(SelectedItem sel : selectedItems){
            BigDecimal lineTotal = sel.getTotalPrice();  // before percentage
           // BigDecimal increased = lineTotal.multiply(BigDecimal.ONE.add(percent)); // add %
            total = total.add(lineTotal); // accumulate total with increased price

            sb.append(sel.getItem().getName())
                    .append(" x ")
                    .append(sel.getQuantity())
                    .append(" = $")
                    .append(lineTotal)
                    .append("\n");
        }

        // Calculate total after adding 25% to the total material cost
        BigDecimal totalWithPercent = total.multiply(BigDecimal.ONE.add(percent)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPercent = totalWithPercent.subtract(total); // Calculate just the 25% amount

        lbl_selected.setText(sb.toString());
        lbl_materialCost.setText("Total Material Cost: $" + total);
        //lbl_totalPercentCost.setText((percent.multiply(new BigDecimal("100")).setScale(0)) + "%: +$" + totalPercent);

        if(!cb.isSelected()){
            lbl_totalPercentCost.setText("Percent: $0.00");
        }else{
            lbl_totalPercentCost.setText(
                    (percent.multiply(new BigDecimal("100")).setScale(0)) + "%: +$" + totalPercent
            );
        }

        lbl_materialCostAfterPercent.setText("Total: $" + totalWithPercent);
    }

    private void loadMaterials(){
        Task<ObservableList<Item>> task = new Task<>() {
            protected ObservableList<Item> call() throws Exception{
                ObservableList<Item> matItems = FXCollections.observableArrayList();
                try(Connection conn = DatabaseConnection.getConnection();
                    PreparedStatement pst = conn.prepareStatement("Select id, name, price, quantity from material");
                    ResultSet rs = pst.executeQuery()){
                    while(rs.next()){
                    matItems.add(new Item(rs.getInt("id"), rs.getString("name"), rs.getBigDecimal("price"), rs.getInt("quantity")));
                    }
                }
                return matItems;
            }
        };
        task.setOnSucceeded(e -> items.setAll(task.getValue()));
        new Thread(task).start();
    }

    private void showAlert(String title, String msg){
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    public Scene getScene(){
        return scene;
    }

}
