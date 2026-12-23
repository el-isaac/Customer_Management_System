package Pages;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Company and invoice data that used to be hard-coded in HomePage and Project_Details.
 * It is edited on the settings page and stored in the table "app_settings" of the database
 * (the table is created automatically, DatabaseConnection does not need to be changed).
 */
public record CompanySettings(
        String companyName,
        String ownerName,
        String street,
        String zipCity,
        String phone,
        String email,
        String facebookUrl,
        String taxNumber,
        String vatId,
        String bankName,
        String iban,
        String bic,
        int paymentDays,
        String noTaxNote) {

    private static final String CREATE_TABLE =
            "CREATE TABLE IF NOT EXISTS app_settings ("
                    + "setting_key VARCHAR(100) PRIMARY KEY, setting_value VARCHAR(1000))";

    private static CompanySettings cached;

    /** Never null, always trimmed. */
    public CompanySettings {
        companyName = clean(companyName);
        ownerName = clean(ownerName);
        street = clean(street);
        zipCity = clean(zipCity);
        phone = clean(phone);
        email = clean(email);
        facebookUrl = clean(facebookUrl);
        taxNumber = clean(taxNumber);
        vatId = clean(vatId);
        bankName = clean(bankName);
        iban = clean(iban);
        bic = clean(bic);
        noTaxNote = clean(noTaxNote);
        paymentDays = Math.max(0, paymentDays);
    }

    // =====================================================================
    //  Helpers for the pages
    // =====================================================================

    /** "Inh. Max Mustermann" (empty if no owner is set). */
    public String ownerLine() {
        return ownerName.isBlank() ? "" : "Inh. " + ownerName;
    }

    /** First word of the owner name, used for the greeting on the home page. */
    public String ownerFirstName() {
        String[] parts = ownerName.trim().split("\\s+");
        return parts.length > 0 ? parts[0] : "";
    }

    /** True while example values from the defaults are still in use. */
    public boolean hasPlaceholders() {
        CompanySettings d = defaults();
        return street.equals(d.street) || zipCity.equals(d.zipCity) || taxNumber.equals(d.taxNumber)
                || bankName.equals(d.bankName) || iban.equals(d.iban) || bic.equals(d.bic);
    }

    // =====================================================================
    //  Defaults, loading, saving
    // =====================================================================
    public static CompanySettings defaults() {
        return new CompanySettings(
                "F&R Clean", "Rahmat", "Musterstraße 1", "12345 Musterstadt",
                "+49 176 31147765", "Rahmat@hotmail.com", "",
                "00/000/00000", "",
                "Musterbank", "DE00 0000 0000 0000 0000 00", "XXXXXXXXXXX",
                14, "Gemäß § 19 UStG wird keine Umsatzsteuer berechnet.");
    }

    /** The current settings (loaded once, kept in memory, updated by save). */
    public static synchronized CompanySettings current() {
        if (cached == null) cached = load();
        return cached;
    }

    private static CompanySettings load() {
        Map<String, String> map = new HashMap<>();
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement()) {
            st.executeUpdate(CREATE_TABLE);
            try (ResultSet rs = st.executeQuery("SELECT setting_key, setting_value FROM app_settings")) {
                while (rs.next()) map.put(rs.getString(1), rs.getString(2));
            }
        } catch (SQLException e) {
            e.printStackTrace();                    // fall back to the defaults
        }
        return fromMap(map);
    }

    public static synchronized void save(CompanySettings settings) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (Statement st = conn.createStatement()) {
                    st.executeUpdate(CREATE_TABLE);
                }
                try (PreparedStatement update = conn.prepareStatement(
                        "UPDATE app_settings SET setting_value = ? WHERE setting_key = ?");
                     PreparedStatement insert = conn.prepareStatement(
                             "INSERT INTO app_settings (setting_key, setting_value) VALUES (?, ?)")) {

                    for (Map.Entry<String, String> entry : settings.toMap().entrySet()) {
                        update.setString(1, entry.getValue());
                        update.setString(2, entry.getKey());
                        if (update.executeUpdate() == 0) {
                            insert.setString(1, entry.getKey());
                            insert.setString(2, entry.getValue());
                            insert.executeUpdate();
                        }
                    }
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
        cached = settings;
    }

    // =====================================================================
    //  Mapping to the key/value table
    // =====================================================================
    private Map<String, String> toMap() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("company.name", companyName);
        m.put("company.owner", ownerName);
        m.put("company.street", street);
        m.put("company.zip_city", zipCity);
        m.put("company.phone", phone);
        m.put("company.email", email);
        m.put("company.facebook", facebookUrl);
        m.put("tax.number", taxNumber);
        m.put("tax.vat_id", vatId);
        m.put("bank.name", bankName);
        m.put("bank.iban", iban);
        m.put("bank.bic", bic);
        m.put("invoice.payment_days", String.valueOf(paymentDays));
        m.put("invoice.no_tax_note", noTaxNote);
        return m;
    }

    private static CompanySettings fromMap(Map<String, String> m) {
        CompanySettings d = defaults();
        return new CompanySettings(
                value(m, "company.name", d.companyName),
                value(m, "company.owner", d.ownerName),
                value(m, "company.street", d.street),
                value(m, "company.zip_city", d.zipCity),
                value(m, "company.phone", d.phone),
                value(m, "company.email", d.email),
                value(m, "company.facebook", d.facebookUrl),
                value(m, "tax.number", d.taxNumber),
                value(m, "tax.vat_id", d.vatId),
                value(m, "bank.name", d.bankName),
                value(m, "bank.iban", d.iban),
                value(m, "bank.bic", d.bic),
                parseInt(m.get("invoice.payment_days"), d.paymentDays),
                value(m, "invoice.no_tax_note", d.noTaxNote));
    }

    /** A stored empty value stays empty; only a missing key falls back to the default. */
    private static String value(Map<String, String> m, String key, String fallback) {
        return m.containsKey(key) ? clean(m.get(key)) : fallback;
    }

    private static int parseInt(String text, int fallback) {
        try {
            return text == null ? fallback : Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static String clean(String s) {
        return s == null ? "" : s.trim();
    }
}
