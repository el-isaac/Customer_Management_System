package Pages;

import java.io.*;
import java.math.BigDecimal;

public class Config {

    private static BigDecimal percentage = new BigDecimal("0.25");

    private static final String FILE_PATH = getAppDirectory() + File.separator + "config.txt";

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
        try(BufferedWriter writer = new BufferedWriter(new FileWriter(FILE_PATH))){
            writer.write(percentage.toString());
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
            if(line != null && !line.isEmpty()){
                percentage = new BigDecimal(line);
            }
        }catch(Exception e){
            e.printStackTrace();
        }
    }

    // get app directory (same folder as jar)
    private static String getAppDirectory(){
        try{
            return new File(
                    Config.class.getProtectionDomain()
                            .getCodeSource()
                            .getLocation()
                            .toURI()
            ).getParent();
        }catch(Exception e){
            e.printStackTrace();
            return ".";
        }
    }



}
