package Pages;

import javafx.application.Platform;
import javafx.collections.ObservableList;
import javafx.scene.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.geometry.*;

import java.math.BigDecimal;

public class Setting {

    private Scene scene;

    public Setting(){
        initializeComponents();
    }

    private void initializeComponents(){
        BorderPane root = new BorderPane();
        root.getStyleClass().add("root-pane");
        root.setPadding(new Insets(20));

        HBox header = new HBox(20);
        header.setPadding(new Insets(15));
        header.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("Setting");
        title.getStyleClass().add("page-title");


        Button btnBack = new Button("← Home");
        btnBack.getStyleClass().add("button-primary");
        btnBack.setOnAction(e ->{
            SceneManager.showScene(new HomePage().getScene());
        });

        header.getChildren().addAll(btnBack, title);

        VBox content = new VBox();
        content.setPadding(new Insets(20));
        content.setSpacing(20);
        content.getStyleClass().add("form-box");

        Label lbl_cbValue = new Label("Enter Percentage Value");
        TextField txt_cbValue = new TextField("");
        txt_cbValue.getStyleClass().add("input-field");
        txt_cbValue.setMaxWidth(Double.MAX_VALUE);
        txt_cbValue.setMaxWidth(100);
        txt_cbValue.setPromptText("%");

        Button save = new Button("Save");
        save.getStyleClass().add("button-primary");
        save.setOnAction(e ->{
            String input = txt_cbValue.getText().trim();

            try{
                BigDecimal value = new BigDecimal(input);

                //validate range 0-100
                if(value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(new BigDecimal("100")) > 0){
                    showAlert("Invalid Input", "Please enter a percentage value betweeb 1 and 100.");
                    return;
                }

                BigDecimal percentageValue = value.divide(new BigDecimal("100"));  // convert 10 -> 0.10
                Config.setPercentage(percentageValue);
                showAlert("Success","Percentage updated successfully");
            }catch(NumberFormatException ex){
                showAlert("Invalid Input", "Please enter a valid numeric value.");
            }
        });



        content.getChildren().addAll(lbl_cbValue, txt_cbValue, save);//
        content.setAlignment(Pos.TOP_LEFT);



        root.setTop(header);
        root.setCenter(content);

        scene = new Scene(root);
        scene.getStylesheets().add(getClass().getResource("styles.css").toExternalForm());

    }


    private void showAlert(String title, String msg){
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();

    }


    public Scene getScene(){
        return scene;
    }

}
