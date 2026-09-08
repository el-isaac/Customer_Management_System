package Pages;

import java.io.*;
import java.math.BigDecimal;

public class Config {

    private static final String APP_NAME = "Customer_Management_System";

    //Default percentage 25%
    private static BigDecimal percentage = new BigDecimal("0.25");

    private static final String APP_DIRECTORY = getAppDirectory();

    private static final String FILE_PATH = APP_DIRECTORY + File.separator + "config.txt";

    public static BigDecimal getPercentage(){
        return percentage;
    }

    public static void setPercentage(BigDecimal newPercentage){
        if(newPercentage.compareTo(BigDecimal.ZERO) >= 0){
            percentage = newPercentage;
            saveToFile();
        }
    }


    //save to file
    private static void saveToFile(){
        try{
            File directory = new File(APP_DIRECTORY);

            //create directory if it doesn't exist
            if(!directory.exists()){
                directory.mkdirs();
            }
            try(BufferedWriter writer = new BufferedWriter(new FileWriter(FILE_PATH))){
                writer.write(percentage.toString());
            }

        }catch(IOException e){
            e.printStackTrace();
        }

    }

    //load from file
    public static void loadFromFile(){
        File file = new File(FILE_PATH);

        // if file doesn't exit, create it with default value
        if(!file.exists()){
            saveToFile();
            return;
        }
        try(BufferedReader reader = new BufferedReader(new FileReader(FILE_PATH));
                ){
            String line = reader.readLine();
            if(line != null && !line.trim().isEmpty()){
                BigDecimal loadPercentage = new BigDecimal(line.trim());

                // don't allo negative values
                if(loadPercentage.compareTo(BigDecimal.ZERO) >= 0){
                    percentage = loadPercentage;
                }
            }
        }catch(Exception e){
            e.printStackTrace();
        }
    }

    // get app directory (same folder as jar)
    private static String getAppDirectory(){
     String os = System.getProperty("os.name").toLowerCase();

     String directory;

     if(os.contains("win")){
         // %APPDATA%/Customer_Management_System

         String appData = System.getenv("APPDATA");
         if(appData == null || appData.isBlank()){
             appData = System.getProperty("user.home");
         }
         directory = appData + File.separator + APP_NAME;
     } else if(os.contains("mac")){
         // ~/Library/Application Support/Customer_Management_System
         directory = System.getProperty("user.home") + File.separator + "Library" + File.separator + "Application Support" + File.separator + APP_NAME;
     }else{
            // Linux / other Unix Systems
            // ~/.customer_management_system
         directory = System.getProperty("user.home") + File.separator + ".customer_management_system";
     }
     // make sure the directory exists
        File file = new File(directory);
        if(!file.exists()){
            file.mkdirs();
        }
        return directory;
    }
}
