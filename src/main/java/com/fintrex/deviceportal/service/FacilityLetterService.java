package com.fintrex.deviceportal.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class FacilityLetterService {

    private static final Logger log = LoggerFactory.getLogger(FacilityLetterService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final List<LetterSeed> DEFAULT_LETTERS = List.of(
            new LetterSeed("Acceptance Receipt", "Acceptance Receipt", "ALL", 10),
            new LetterSeed("Acceptance Receipt Joint", "Acceptance Receipt Joint", "ALL", 10),
            new LetterSeed("Affidavit", "Affidavit", "ALL", 10),
            new LetterSeed("Cash Back Loan Terms & Conditions", "Cash Back Loan Terms and Conditions", "ALL", 10),
            new LetterSeed("Direct Insurance Consent Letter", "Direct Insurance Consent letter", "ALL", 10),
            new LetterSeed("Duplicate Key Letter", "Duplicate Key Letter", "ALL", 10),
            new LetterSeed("Invoice", "Invoice", "ALL", 10),
            new LetterSeed("Leasing Agreement 2025", "Leasing Agreement 2025", "ALL", 9),
            new LetterSeed("Lien Consent", "Lien Consent", "ALL", 10),
            new LetterSeed("Offer Letter", "Offer Letter", "ALL", 9),
            new LetterSeed("Offer Letter Joint", "Offer Letter Joint", "ALL", 9),
            new LetterSeed("Part Payment Request Letter", "Part Payment Request Letter", "ALL", 10),
            new LetterSeed("PG 2 Guarantors", "PG 2 Gurantors", "ALL", 10),
            new LetterSeed("PG 2 Guarantors Joint", "PG 2 Gurantors Joint", "ALL", 10),
            new LetterSeed("PG 2 Guarantors Joint 3G", "PG 2 Gurantors Joint 3G", "ALL", 10),
            new LetterSeed("Pledge Letter", "Pledge Letter", "ALL", 10),
            new LetterSeed("Refinance Consent Letter", "Refinance Consent Letter", "ALL", 10),
            new LetterSeed("RMV No Objection Letter", "RMV No Objection Letter", "ALL", 10),
            new LetterSeed("RMV No Objection Letter Joint", "RMV No Objection Letter Joint", "ALL", 10),
            new LetterSeed("RO TO RO Letter", "RO TO RO LETTER", "ALL", 10),
            new LetterSeed("Sale of Vehicle (RO to RO - One Asset)", "Sale of Vehicle for RO to RO-one asset", "ALL", 10),
            new LetterSeed("Schedule Last Page", "shedule last page", "ALL", 9),
            new LetterSeed("Stamp Duty Letter", "Stamp Duty Letter", "ALL", 10),
            new LetterSeed("Stamp Duty Letter Joint", "Stamp Duty Letter Joint", "ALL", 10),
            new LetterSeed("Vehicle Colour Change Letter", "Vehicle Colour Change Letter", "ALL", 10)
    );

    private record LetterSeed(String displayName, String fileName, String category, int fontSize) {}

    public record GeneratedLetter(byte[] bytes, String downloadFileName, String contentType) {}

    @Value("${letters.templates-dir:${catalina.base:.}/letters}")
    private String templatesDirConfig;

    private final JdbcTemplate primaryJdbc;
    private final NamedParameterJdbcTemplate primaryNamedJdbc;
    private final LetterDocumentEngine documentEngine;

    public FacilityLetterService(
            JdbcTemplate primaryJdbc,
            NamedParameterJdbcTemplate primaryNamedJdbc,
            LetterDocumentEngine documentEngine) {
        this.primaryJdbc = primaryJdbc;
        this.primaryNamedJdbc = primaryNamedJdbc;
        this.documentEngine = documentEngine;
    }

    @PostConstruct
    public void initialize() {
        ensureTemplatesDirectoryAndSyncDefaults();
        ensureDatabaseTablesAndSeed();
        ensureScreenRegistered();
    }

    public Path getTemplatesDirectory() {
        return Paths.get(templatesDirConfig).toAbsolutePath().normalize();
    }

    private void ensureTemplatesDirectoryAndSyncDefaults() {
        try {
            Path dir = getTemplatesDirectory();
            Files.createDirectories(dir);

            PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
            Resource[] resources = resolver.getResources("classpath:letters/*.docx");
            int copied = 0;
            for (Resource res : resources) {
                String filename = res.getFilename();
                if (filename == null) continue;
                Path target = dir.resolve(filename);
                if (!Files.exists(target)) {
                    try (InputStream in = res.getInputStream()) {
                        Files.copy(in, target);
                        copied++;
                    }
                }
            }
            log.info("Facility letters directory ready at {} (copied {} bundled templates).", dir, copied);
        } catch (IOException e) {
            log.warn("Unable to initialize letters directory {}: {}", templatesDirConfig, e.getMessage());
        }
    }

    private void ensureDatabaseTablesAndSeed() {
        try {
            primaryJdbc.execute("""
                    CREATE TABLE IF NOT EXISTS device_portal.letter_template (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        letter_name VARCHAR(150) NOT NULL,
                        file_name VARCHAR(200) NOT NULL UNIQUE,
                        product_category VARCHAR(30) NOT NULL DEFAULT 'ALL',
                        font_size INT NOT NULL DEFAULT 10,
                        is_active TINYINT(1) NOT NULL DEFAULT 1,
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            primaryJdbc.execute("""
                    CREATE TABLE IF NOT EXISTS cbs.facility_letter_product (
                        id INT AUTO_INCREMENT PRIMARY KEY,
                        sub_product VARCHAR(30) NOT NULL,
                        description VARCHAR(150) NOT NULL,
                        status VARCHAR(30) NOT NULL DEFAULT 'active',
                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                        KEY idx_flp_sub_status (sub_product, status)
                    )
                    """);

            primaryJdbc.execute("""
                    CREATE TABLE IF NOT EXISTS cbs.facility_letter_data (
                        id BIGINT AUTO_INCREMENT PRIMARY KEY,
                        product_category VARCHAR(20) NOT NULL DEFAULT '2W',
                        product_id VARCHAR(60) NOT NULL,
                        product_name VARCHAR(150) NOT NULL,
                        lease_code VARCHAR(80) NOT NULL,
                        agreement_no VARCHAR(100) DEFAULT NULL,
                        application_no VARCHAR(100) DEFAULT NULL,
                        status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',

                        customer_short_name VARCHAR(200) DEFAULT NULL,
                        customer_full_name VARCHAR(255) DEFAULT NULL,
                        customer_nic VARCHAR(30) DEFAULT NULL,
                        customer_address TEXT DEFAULT NULL,
                        customer_address_l1 VARCHAR(200) DEFAULT NULL,
                        customer_address_l2 VARCHAR(200) DEFAULT NULL,
                        customer_address_l3 VARCHAR(150) DEFAULT NULL,

                        co_borrower_short_name VARCHAR(200) DEFAULT NULL,
                        co_borrower_full_name VARCHAR(255) DEFAULT NULL,
                        co_borrower_nic VARCHAR(30) DEFAULT NULL,
                        co_borrower_address TEXT DEFAULT NULL,
                        co_borrower_address_l1 VARCHAR(200) DEFAULT NULL,
                        co_borrower_address_l2 VARCHAR(200) DEFAULT NULL,
                        co_borrower_address_l3 VARCHAR(150) DEFAULT NULL,

                        registration_no VARCHAR(60) DEFAULT NULL,
                        chassis_no VARCHAR(100) DEFAULT NULL,
                        engine_no VARCHAR(100) DEFAULT NULL,
                        asset_make VARCHAR(100) DEFAULT NULL,
                        asset_model VARCHAR(100) DEFAULT NULL,
                        make_model VARCHAR(200) DEFAULT NULL,
                        yom VARCHAR(20) DEFAULT NULL,

                        vendor_name VARCHAR(200) DEFAULT NULL,
                        vendor_nic VARCHAR(30) DEFAULT NULL,
                        vendor_address TEXT DEFAULT NULL,

                        facility_amount DECIMAL(18,2) DEFAULT NULL,
                        tenor INT DEFAULT NULL,
                        interest_rate DECIMAL(8,4) DEFAULT NULL,
                        total_upfront_charges DECIMAL(18,2) DEFAULT NULL,
                        facility_activation_date DATE DEFAULT NULL,
                        rental_start_date DATE DEFAULT NULL,
                        rental_end_date DATE DEFAULT NULL,
                        payment_schedule_text TEXT DEFAULT NULL,

                        insurance_company VARCHAR(200) DEFAULT NULL,
                        insurance_policy_no VARCHAR(100) DEFAULT NULL,

                        guarantor1_name VARCHAR(200) DEFAULT NULL,
                        guarantor1_nic VARCHAR(30) DEFAULT NULL,
                        guarantor1_address TEXT DEFAULT NULL,
                        guarantor2_name VARCHAR(200) DEFAULT NULL,
                        guarantor2_nic VARCHAR(30) DEFAULT NULL,
                        guarantor2_address TEXT DEFAULT NULL,
                        guarantor3_name VARCHAR(200) DEFAULT NULL,
                        guarantor3_nic VARCHAR(30) DEFAULT NULL,
                        guarantor3_address TEXT DEFAULT NULL,

                        created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                        updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
                        KEY idx_fld_cat_prod (product_category, product_id),
                        KEY idx_fld_lease_code (lease_code),
                        KEY idx_fld_agreement_no (agreement_no)
                    )
                    """);

            primaryJdbc.execute("""
                    CREATE TABLE IF NOT EXISTS device_portal.letter_print_log (
                        id BIGINT AUTO_INCREMENT PRIMARY KEY,
                        product_category VARCHAR(30),
                        product_id VARCHAR(60),
                        product_name VARCHAR(150),
                        letter_name VARCHAR(150) NOT NULL,
                        lease_id VARCHAR(60),
                        agreement_no VARCHAR(100),
                        customer_name VARCHAR(255),
                        letter_type VARCHAR(50) NOT NULL,
                        output_format VARCHAR(10) NOT NULL DEFAULT 'PDF',
                        generated_by VARCHAR(100),
                        generated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            for (LetterSeed seed : DEFAULT_LETTERS) {
                primaryJdbc.update("""
                        INSERT IGNORE INTO device_portal.letter_template
                            (letter_name, file_name, product_category, font_size, is_active)
                        VALUES (?, ?, ?, ?, 1)
                        """, seed.displayName(), seed.fileName(), seed.category(), seed.fontSize());
            }
        } catch (Exception e) {
            log.warn("Unable to initialize facility letter tables: {}", e.getMessage());
        }
    }

    private void ensureScreenRegistered() {
        try {
            Integer count = primaryJdbc.queryForObject(
                    "SELECT COUNT(*) FROM device_portal.screen WHERE path = '/facility-letters'",
                    Integer.class);
            if (count != null && count == 0) {
                primaryJdbc.update(
                        "INSERT INTO device_portal.screen (name, path, icon, group_name) VALUES (?, ?, ?, ?)",
                        "Facility Letters", "/facility-letters", "fas fa-file-signature", "General");
                Integer screenId = primaryJdbc.queryForObject(
                        "SELECT id FROM device_portal.screen WHERE path = '/facility-letters' LIMIT 1",
                        Integer.class);
                if (screenId != null) {
                    primaryJdbc.update(
                            "INSERT IGNORE INTO device_portal.user_type_screen (user_type_id, screen_id) VALUES (1, ?)",
                            screenId);
                }
                log.info("Registered '/facility-letters' screen and granted access to Admin role.");
            }
        } catch (Exception e) {
            log.warn("Unable to auto-register '/facility-letters' screen: {}", e.getMessage());
        }
    }

    public List<Map<String, Object>> getLetterTemplates(String category) {
        if (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) {
            return primaryJdbc.queryForList("""
                    SELECT id, letter_name, file_name, product_category, font_size
                    FROM device_portal.letter_template
                    WHERE is_active = 1 AND (product_category = 'ALL' OR product_category = ?)
                    ORDER BY letter_name ASC
                    """, category.trim());
        }
        return primaryJdbc.queryForList("""
                SELECT id, letter_name, file_name, product_category, font_size
                FROM device_portal.letter_template
                WHERE is_active = 1
                ORDER BY letter_name ASC
                """);
    }

    public List<Map<String, Object>> searchProducts(String category, String query) {
        String sql = """
                SELECT id AS `value`, description AS `text`
                FROM cbs.facility_letter_product
                WHERE status LIKE '%active%'
                  AND (:category = '' OR UPPER(sub_product) = UPPER(:category))
                  AND (:q = '' OR description LIKE :qLike)
                ORDER BY description ASC
                LIMIT 100
                """;
        String q = query == null ? "" : query.trim();
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("category", category == null ? "" : category.trim())
                .addValue("q", q)
                .addValue("qLike", "%" + q + "%");
        return primaryNamedJdbc.queryForList(sql, params);
    }

    public List<Map<String, Object>> searchLeases(String productId, String productName, String query) {
        String q = query == null ? "" : query.trim();
        String sql = """
                SELECT id AS `value`,
                       CONCAT(COALESCE(NULLIF(agreement_no, ''), lease_code),
                              CASE WHEN COALESCE(customer_short_name, customer_full_name, '') <> ''
                                   THEN CONCAT(' — ', COALESCE(customer_short_name, customer_full_name))
                                   ELSE '' END) AS `text`
                FROM cbs.facility_letter_data
                WHERE product_id = :product
                  AND (:q = '' OR lease_code LIKE :qLike OR agreement_no LIKE :qLike OR customer_full_name LIKE :qLike)
                ORDER BY id DESC
                LIMIT 100
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("product", productId == null ? "" : productId.trim())
                .addValue("q", q)
                .addValue("qLike", "%" + q + "%");
        return primaryNamedJdbc.queryForList(sql, params);
    }

    public List<Map<String, Object>> getRecentPrintLogs() {
        return primaryJdbc.queryForList("""
                SELECT id, product_category, product_name, letter_name, agreement_no,
                       customer_name, letter_type, output_format, generated_by,
                       DATE_FORMAT(generated_at, '%Y-%m-%d %H:%i') AS generated_at
                FROM device_portal.letter_print_log
                ORDER BY id DESC
                LIMIT 30
                """);
    }

    public GeneratedLetter generateLetter(
            String leaseId,
            String productCategory,
            String productId,
            String productName,
            String letterFileName,
            String letterType,
            String outputFormat,
            String username) {

        Map<String, Object> templateMeta = primaryJdbc.queryForList("""
                SELECT letter_name, file_name, font_size
                FROM device_portal.letter_template
                WHERE file_name = ? AND is_active = 1
                LIMIT 1
                """, letterFileName).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Letter template not found: " + letterFileName));

        String displayName = String.valueOf(templateMeta.get("letter_name"));
        String resolvedFileName = String.valueOf(templateMeta.get("file_name"));
        int fontSize = ((Number) templateMeta.get("font_size")).intValue();

        Path templatePath = getTemplatesDirectory().resolve(resolvedFileName + ".docx").normalize();
        if (!templatePath.startsWith(getTemplatesDirectory()) || !Files.exists(templatePath)) {
            throw new IllegalArgumentException("Template file missing in Tomcat letters directory: " + resolvedFileName + ".docx");
        }

        LetterDocumentEngine.RenderMode mode = LetterDocumentEngine.RenderMode.fromString(letterType);
        boolean isDocFormatBlank = (leaseId == null || leaseId.isBlank()) && mode == LetterDocumentEngine.RenderMode.DOC_FORMAT;

        Map<String, String> placeholders;
        String cusFullName = "Document Template";
        String agreementNo = "-";

        if (isDocFormatBlank) {
            placeholders = buildBlankPlaceholders();
        } else {
            if (leaseId == null || leaseId.isBlank()) {
                throw new IllegalArgumentException("Please select an Agreement No.");
            }
            PlaceholderResult loaded = loadLeasePlaceholders(leaseId.trim(), displayName);
            placeholders = loaded.placeholders();
            cusFullName = loaded.cusFullName().isBlank() ? "Customer" : loaded.cusFullName();
            agreementNo = loaded.agreementNo();
        }

        boolean isDocx = "DOCX".equalsIgnoreCase(outputFormat);
        byte[] bytes = isDocx
                ? documentEngine.generateDocx(templatePath, placeholders, mode)
                : documentEngine.generatePdf(templatePath, placeholders, mode, fontSize);

        String safeFileBase = (displayName + " - " + cusFullName).replaceAll("[\\\\/:*?\"<>|]", "_");
        String downloadName = safeFileBase + (isDocx ? ".docx" : ".pdf");
        String contentType = isDocx
                ? "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                : "application/pdf";

        try {
            primaryJdbc.update("""
                    INSERT INTO device_portal.letter_print_log
                        (product_category, product_id, product_name, letter_name, lease_id,
                         agreement_no, customer_name, letter_type, output_format, generated_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    productCategory, productId, productName, displayName, leaseId,
                    agreementNo, cusFullName, mode.name(), isDocx ? "DOCX" : "PDF", username);
        } catch (Exception e) {
            log.warn("Unable to write letter_print_log: {}", e.getMessage());
        }

        return new GeneratedLetter(bytes, downloadName, contentType);
    }

    private record PlaceholderResult(Map<String, String> placeholders, String cusFullName, String agreementNo) {}

    private PlaceholderResult loadLeasePlaceholders(String leaseId, String letterDisplayName) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("id", leaseId);
        List<Map<String, Object>> rows = primaryNamedJdbc.queryForList(
                "SELECT * FROM cbs.facility_letter_data WHERE id = :id LIMIT 1", params);

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("No facility record found in cbs.facility_letter_data for ID: " + leaseId);
        }
        Map<String, Object> r = rows.get(0);

        String cusFullName = str(r.get("customer_full_name"));
        String cusShortName = str(r.get("customer_short_name"));
        if (cusShortName.isBlank()) cusShortName = cusFullName;

        String cusL1 = str(r.get("customer_address_l1"));
        String cusL2 = str(r.get("customer_address_l2"));
        String cusL3 = str(r.get("customer_address_l3"));
        String cusAddress = str(r.get("customer_address"));
        if (cusAddress.isBlank()) {
            cusAddress = joinNonBlank(" ", cusL1, cusL2, cusL3);
        }

        String coL1 = str(r.get("co_borrower_address_l1"));
        String coL2 = str(r.get("co_borrower_address_l2"));
        String coL3 = str(r.get("co_borrower_address_l3"));
        String coAddress = str(r.get("co_borrower_address"));
        if (coAddress.isBlank()) {
            coAddress = joinNonBlank(" ", coL1, coL2, coL3);
        }

        String regNoOnly = str(r.get("registration_no"));
        String chassisNo = str(r.get("chassis_no"));
        String regOrChassis = regNoOnly.isBlank() ? chassisNo : regNoOnly;

        String assetMake = str(r.get("asset_make"));
        String assetModel = str(r.get("asset_model"));
        String makeModel = str(r.get("make_model"));
        if (makeModel.isBlank()) {
            makeModel = joinNonBlank(" ", assetMake, assetModel);
        }

        String leaseAmount = formatMoney(r.get("facility_amount"));
        String upfrontCharges = formatMoney(r.get("total_upfront_charges"));
        String interestRate = formatRate(r.get("interest_rate"));
        String agreementNo = str(r.get("agreement_no"));
        if (agreementNo.isBlank()) agreementNo = str(r.get("lease_code"));

        String actDate = str(r.get("facility_activation_date"));
        String actDateWord = formatActivationDateWords(actDate);

        String rentalStartDate = str(r.get("rental_start_date"));
        String rentalEndDate = str(r.get("rental_end_date"));
        String dueDate = "";
        if (!rentalStartDate.isBlank()) {
            try {
                dueDate = dayWithSuffix(LocalDate.parse(rentalStartDate.substring(0, 10)).getDayOfMonth());
            } catch (Exception ignored) {
            }
        }

        String tblData = formatInstallmentSchedule(str(r.get("payment_schedule_text")));

        Map<String, String> p = new HashMap<>();
        p.put("cShortName", cusShortName);
        p.put("cFullName", cusFullName);
        p.put("cAddress", cusAddress);
        p.put("nicNo", padRight13(str(r.get("customer_nic"))));

        boolean isRmv = "RMV No Objection Letter".equalsIgnoreCase(letterDisplayName);
        p.put("regNo", isRmv ? regNoOnly : regOrChassis);
        p.put("chassisNo", chassisNo);
        p.put("vendorName", str(r.get("vendor_name")));
        p.put("vendorAddress", str(r.get("vendor_address")));
        p.put("vendorNic", str(r.get("vendor_nic")));
        p.put("makeModel", makeModel);
        p.put("astMake", nonBlankOrSpace(assetMake));
        p.put("mdel", nonBlankOrSpace(assetModel));
        p.put("engineNo", str(r.get("engine_no")));
        p.put("makeYear", str(r.get("yom")));
        p.put("leaseAmount", leaseAmount);
        p.put("amountInWord", NumberToWordsConverter.convert(leaseAmount));
        p.put("agreementNo", agreementNo.isBlank() ? "                                 " : agreementNo);
        p.put("facilityActivateDate", actDate.isBlank() ? "                                 " : actDate);
        p.put("facilityActiveDateWord", actDateWord);

        String tenor = str(r.get("tenor"));
        p.put("tenorMonth", tenor.isBlank() ? "     " : tenor);
        p.put("lRate", interestRate);
        p.put("leaseRate", NumberToWordsConverter.convert(interestRate));
        p.put("cvgfh", upfrontCharges);
        p.put("tblData", tblData);

        // Co-applicant & address lines
        p.put("ApNm", nonBlankOrSpace(r.get("co_borrower_short_name")));
        p.put("nnia", nonBlankOrSpace(padRight13(str(r.get("co_borrower_nic")))));
        p.put("JcNm", nonBlankOrSpace(r.get("co_borrower_full_name")));
        p.put("colpadrs", nonBlankOrSpace(coAddress));
        p.put("jansm", nonBlankOrSpace(cusL1));
        p.put("Dgadr2", nonBlankOrSpace(cusL2));
        p.put("Ghafg3", nonBlankOrSpace(cusL3));
        p.put("coAdrs", nonBlankOrSpace(coL1));
        p.put("vbhyu", nonBlankOrSpace(coL2));
        p.put("tyhjk", nonBlankOrSpace(coL3));

        // Insurance
        p.put("comn", nonBlankOrSpace(r.get("insurance_company")));
        p.put("polno", nonBlankOrSpace(r.get("insurance_policy_no")));

        // Guarantors 1, 2, 3
        p.put("ghname", str(r.get("guarantor1_name")));
        p.put("ghnic", str(r.get("guarantor1_nic")));
        p.put("adrsth", str(r.get("guarantor1_address")));
        p.put("ghnames", str(r.get("guarantor2_name")));
        p.put("g2Nic", str(r.get("guarantor2_nic")));
        p.put("g2Address", str(r.get("guarantor2_address")));
        p.put("gcnm", nonBlankOrSpace(r.get("guarantor3_name")));
        p.put("ganc", nonBlankOrSpace(r.get("guarantor3_nic")));
        p.put("gdars", nonBlankOrSpace(r.get("guarantor3_address")));

        // Rental dates
        p.put("rentalStartDate", rentalStartDate.isBlank() ? "                            " : rentalStartDate);
        p.put("rentalEndDate", rentalEndDate.isBlank() ? "                            " : rentalEndDate);
        p.put("dfg", dueDate);
        p.put("dueDate", dueDate);

        return new PlaceholderResult(p, cusFullName, agreementNo);
    }

    private Map<String, String> buildBlankPlaceholders() {
        String[] keys = {
                "cShortName", "cFullName", "cAddress", "nicNo", "regNo", "chassisNo",
                "vendorName", "vendorAddress", "vendorNic", "makeModel", "astMake", "mdel",
                "engineNo", "makeYear", "leaseAmount", "amountInWord", "agreementNo",
                "facilityActivateDate", "facilityActiveDateWord", "tenorMonth", "lRate", "leaseRate",
                "cvgfh", "tblData", "ApNm", "nnia", "JcNm", "colpadrs", "jansm", "Dgadr2", "Ghafg3",
                "coAdrs", "vbhyu", "tyhjk", "comn", "polno", "ghname", "ghnic", "adrsth",
                "ghnames", "g2Nic", "g2Address", "gcnm", "ganc", "gdars",
                "rentalStartDate", "rentalEndDate", "dfg", "dueDate"
        };
        Map<String, String> map = new HashMap<>();
        for (String k : keys) {
            map.put(k, "                    ");
        }
        return map;
    }

    private String formatInstallmentSchedule(String raw) {
        if (raw == null || raw.isBlank() || "null".equalsIgnoreCase(raw)) {
            return "";
        }
        String trimmed = raw.trim();
        if (!trimmed.startsWith("[")) {
            return trimmed;
        }
        try {
            JsonNode arr = MAPPER.readTree(trimmed);
            if (!arr.isArray()) return trimmed;
            NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
            List<String> lines = new ArrayList<>();
            for (JsonNode node : arr) {
                String nbr = node.path("nbr").asText("");
                long net = node.path("net").asLong(0);
                String spacer = nbr.contains("-")
                        ? "                                 "
                        : "                                      ";
                lines.add(nbr + spacer + nf.format(net));
            }
            return String.join("\n ", lines);
        } catch (Exception e) {
            return trimmed;
        }
    }

    private static String formatActivationDateWords(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return "";
        try {
            LocalDate d = LocalDate.parse(dateStr.substring(0, 10));
            return dayWithSuffix(d.getDayOfMonth()) + " Day Of " +
                    d.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
        } catch (Exception e) {
            return dateStr;
        }
    }

    private static String formatMoney(Object val) {
        if (val == null) return "";
        try {
            BigDecimal bd = new BigDecimal(String.valueOf(val).replace(",", "").trim());
            return new DecimalFormat("#,##0.00").format(bd);
        } catch (Exception e) {
            return str(val);
        }
    }

    private static String formatRate(Object val) {
        if (val == null) return "";
        try {
            BigDecimal bd = new BigDecimal(String.valueOf(val).trim()).stripTrailingZeros();
            return bd.toPlainString();
        } catch (Exception e) {
            return str(val);
        }
    }

    private static String dayWithSuffix(int day) {
        String suffix = (day >= 11 && day <= 13) ? "th"
                : (day % 10 == 1) ? "st"
                : (day % 10 == 2) ? "nd"
                : (day % 10 == 3) ? "rd" : "th";
        return day + suffix;
    }

    private static String padRight13(String s) {
        if (s == null || s.isEmpty()) return "";
        if (s.length() >= 13) return s.substring(0, 13);
        return String.format("%-13s", s);
    }

    private static String joinNonBlank(String sep, String... parts) {
        List<String> out = new ArrayList<>();
        for (String part : parts) {
            if (part != null && !part.isBlank()) out.add(part.trim());
        }
        return String.join(sep, out);
    }

    private static String str(Object obj) {
        return obj == null ? "" : String.valueOf(obj).trim();
    }

    private static String nonBlankOrSpace(Object obj) {
        String s = str(obj);
        return s.isEmpty() ? " " : s;
    }
}
