package Pages;

import java.io.File;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.DriverManager;
import java.sql.Statement;

public class DatabaseConnection {
    private static final String APP_NAME = "Customer_Management_System";

    private static final String username = "sa";
    private static final String password = "";

    /*
        Returns the location where the database file will be stored based on the operating system.

        Window:
        %APPDATA%/Customer_Management_System/data

        macOS:
        ~/Library/Application Support/Customer_Management_System/data

        Linux:
        ~/.customer_management_system/data

    */

    private static String getDatabaseDirectory(){

        String os = System.getProperty("os.name").toLowerCase();

        String databaseDirectory;

        if(os.contains("win")){

            String appData = System.getenv("APPDATA");

            if(appData == null || appData.isBlank()){
                appData = System.getProperty("user.home");
            }
            databaseDirectory =
                    appData
                            + File.separator
                            + APP_NAME
                            + File.separator
                            + "data";
        }else if(os.contains("mac")){

            databaseDirectory =
                    System.getProperty("user.home")
                            + File.separator
                            + "Library"
                            + File.separator
                            + "Application Support"
                            + File.separator
                            + APP_NAME
                            + File.separator
                            + "data";
        } else {
            // Linux / other Unix Systems
            databaseDirectory =
                    System.getProperty("user.home")
                            + File.separator
                            + ".customer_management_system"
                            + File.separator
                            + "data";
        }

        File directory = new File(databaseDirectory);

        if(!directory.exists()){
            boolean created = directory.mkdirs();

            if(!created && !directory.exists()){
                throw new RuntimeException("Could not create database directory: " + databaseDirectory);
            }
        }
        return databaseDirectory;
    }

    // Returns the H2 database URL.
    private static String getDatabaseUrl(){
        String databaseDirectory = getDatabaseDirectory();

        return "jdbc:h2:file:"
                + databaseDirectory
                + File.separator
                + "mydb";
    }


    public static Connection getConnection() throws SQLException{
        return DriverManager.getConnection(getDatabaseUrl(),username,password);
    }

    //this method will create table if they don't exist
    public static void setupDatabase() {
        String createCustomerTable = """
                
                           create table if not exists customer_details (
                               id int auto_increment primary key not null,
                               name varchar(50),
                               last_name varchar(50),
                               street varchar(80),
                               house_number varchar(50),
      
                               city varchar (80),
                               zip varchar(50),
                               contact varchar(20),
                               email varchar(50)
                           )
                """;
        String createMaterialTable = """
                create table if not exists material(
                id int auto_increment primary key not null,
                name varchar(50),
                type varchar(50),
                price decimal(10,2)
                )
                
                """;
        String createProjectMaterialTable = """
                create table if not exists project_material (
                    id int auto_increment primary key not null,
                    project_id int,
                    material_id int,
                    quantity int,
                    unit_price decimal(10,2),
                    total_price decimal(10,2),
                    
                    constraint  fk_projectmaterial_project
                           foreign key (project_id) references project(project_id) on delete cascade,
                    constraint fk_projectmaterial_material
                            foreign key (material_id) references material(id) on delete set null
                )
                """;
        String createProjectTable = """
                create table if not exists project (
                    project_id int auto_increment primary key not null,
                    customer_id int,
                    project_name varchar(50),
                    project_type varchar(50),
                    project_location varchar(50),
                    start_date date,
                    end_date date,
                    actual_cost decimal(10,2),
                    payment decimal(10,2),
                    
                    constraint fk_project_customer
                        foreign key (customer_id) references customer_details(id)
                        on delete set null
                )
                """;
        String createExpensesTable = """
                create table if not exists expenses (
                    id int auto_increment primary key not null,
                    description varchar(100) not null,
                    category varchar(50) not null,
                    amount decimal(10,2) not null,
                    expense_date date not null,
                    payment_method varchar(30),
                    notes varchar(500)
                )
                """;

        // try-with-resources so the connection is always closed
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {

            // create tables (does NOT affect existing tables)
            stmt.executeUpdate(createCustomerTable);
            stmt.executeUpdate(createMaterialTable);
            stmt.executeUpdate(createProjectTable);
            stmt.executeUpdate(createProjectMaterialTable);
            stmt.executeUpdate(createExpensesTable);

            // database migration: add quantity column safely
            addQuantityColumnIntoMaterialTable(stmt);
            addTaxColumnsIntoProjectTable(stmt);

            System.out.println("Datebase setup completed.");

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private static void addTaxColumnsIntoProjectTable(Statement stmt){
        try{

            stmt.executeUpdate("""
                    ALTER TABLE project
                    ADD COLUMN IF NOT EXISTS tax_used BOOLEAN DEFAULT FALSE
                    """);

            stmt.executeUpdate("""
                    ALTER TABLE project
                    ADD COLUMN IF NOT EXISTS tax_percentage DECIMAL(5,2) DEFAULT 0
                    """);
            stmt.executeUpdate("""
                    ALTER TABLE project
                    ADD COLUMN IF NOT EXISTS tax_amount DECIMAL(10,2) DEFAULT 0
                    """);


            System.out.println("Tax columns added to project table successfully.");
        }catch(SQLException e){
            System.out.println("Tax columns already exist in project table.");
        }

    }

    private static void addQuantityColumnIntoMaterialTable(Statement stmt){
        try{
            stmt.executeUpdate("""
                    ALTER TABLE material
                    ADD COLUMN IF NOT EXISTS quantity INT DEFAULT 0
                    """);
        }catch(SQLException e){
            System.out.println("Quantity column already exists in material table.");
        }
    }
}
