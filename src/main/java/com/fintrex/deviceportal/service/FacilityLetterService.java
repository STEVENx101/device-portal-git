package com.fintrex.deviceportal.service;

import com.fasterxml.jackson.core.type.TypeReference;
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
            new LetterSeed("Sale of Vehicle (RO to RO - One Asset)", "Sale of Vehicle for RO to RO-one asset", "ALL",
                    10),
            new LetterSeed("Schedule Last Page", "shedule last page", "ALL", 9),
            new LetterSeed("Stamp Duty Letter", "Stamp Duty Letter", "ALL", 10),
            new LetterSeed("Stamp Duty Letter Joint", "Stamp Duty Letter Joint", "ALL", 10),
            new LetterSeed("Vehicle Colour Change Letter", "Vehicle Colour Change Letter", "ALL", 10));

    private record LetterSeed(String displayName, String fileName, String category, int fontSize) {
    }

    public record GeneratedLetter(byte[] bytes, String downloadFileName, String contentType) {
    }

    private static final String CBS_PDF_PREFIX = "cbs::";

    @Value("${letters.templates-dir:${catalina.base:.}/letters}")
    private String templatesDirConfig;

    @Value("${letters.cbs-templates-dir:${catalina.base:.}/letters-cbs}")
    private String cbsTemplatesDirConfig;

    private final JdbcTemplate primaryJdbc;
    private final NamedParameterJdbcTemplate primaryNamedJdbc;
    private final LetterDocumentEngine documentEngine;
    private final PdfTemplateOverlayEngine pdfOverlayEngine;

    public FacilityLetterService(
            JdbcTemplate primaryJdbc,
            NamedParameterJdbcTemplate primaryNamedJdbc,
            LetterDocumentEngine documentEngine,
            PdfTemplateOverlayEngine pdfOverlayEngine) {
        this.primaryJdbc = primaryJdbc;
        this.primaryNamedJdbc = primaryNamedJdbc;
        this.documentEngine = documentEngine;
        this.pdfOverlayEngine = pdfOverlayEngine;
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

    public Path getCbsTemplatesDirectory() {
        Path configured = Paths.get(cbsTemplatesDirConfig).toAbsolutePath().normalize();
        if (Files.isDirectory(configured)) {
            return configured;
        }
        Path localNewLeaseDocs = Paths.get("docs", "NEW lease doc").toAbsolutePath().normalize();
        if (Files.isDirectory(localNewLeaseDocs)) {
            return localNewLeaseDocs;
        }
        Path localLeaseDocs = Paths.get("docs", "Lease documents").toAbsolutePath().normalize();
        if (Files.isDirectory(localLeaseDocs)) {
            return localLeaseDocs;
        }
        Path localDocs = Paths.get("docs", "TEMPLATE DOCUMENTS FOR CBS").toAbsolutePath().normalize();
        if (Files.isDirectory(localDocs)) {
            return localDocs;
        }
        return configured;
    }

    /**
     * Scans the external CBS PDF templates folder (outside Git).
     * Supports:
     *  - NEW lease doc layout: "<ClientType - 2W, 3W & 4W Registerd|Unregsitered>/<Compulsory|Optional>/<Letter>.pdf"
     *  - Flat 1-level layout: "<ClientType> 2W, 3W, 4W Registered|Unregistered/<Letter>.pdf"
     */
    public List<Map<String, Object>> getCbsPdfTemplates() {
        Path root = getCbsTemplatesDirectory();
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        List<Map<String, Object>> list = new ArrayList<>();
        try (var stream = Files.walk(root)) {
            List<Path> pdfs = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pdf"))
                    .sorted()
                    .toList();

            for (Path pdf : pdfs) {
                Path rel = root.relativize(pdf);
                String relUnix = rel.toString().replace('\\', '/');
                String[] parts = relUnix.split("/");

                String folder = parts.length >= 1 ? parts[0] : "";
                String fl = folder.toLowerCase(Locale.ROOT);
                String clientType;
                String regStatus;
                String subGroup = "";

                if (fl.contains("co. applicant") || fl.contains("co applicant") || fl.contains("joint")) {
                    clientType = "Applicant & Co. Applicant";
                } else if (fl.contains("limited") || fl.contains("corporate")) {
                    clientType = "Limited Liability";
                } else if (fl.contains("individual")) {
                    clientType = "Individual";
                } else {
                    clientType = parts.length >= 2 ? parts[1] : folder;
                }

                // Handle folder typos ("Registerd", "Unregisterd", "Unregsitered")
                if (fl.contains("unreg")) {
                    regStatus = "Unregistered";
                } else if (fl.contains("reg")) {
                    regStatus = "Registered";
                } else {
                    regStatus = "All";
                }

                if (parts.length >= 3) {
                    String p1 = parts[1].trim();
                    if ("Compulsory".equalsIgnoreCase(p1) || "Optional".equalsIgnoreCase(p1)) {
                        subGroup = p1;
                    } else if (parts.length >= 4) {
                        subGroup = parts[2].trim();
                    }
                }

                String rawName = pdf.getFileName().toString();
                String baseName = rawName.substring(0, rawName.length() - 4)
                        .replaceFirst("^\\d+\\.\\s*", "")
                        .replaceAll("\\s{2,}", " ")
                        .trim();
                String displayName = subGroup.isEmpty() ? baseName : ("[" + subGroup + "] " + baseName);

                Map<String, Object> item = new LinkedHashMap<>();
                item.put("file_name", CBS_PDF_PREFIX + relUnix);
                item.put("letter_name", displayName);
                item.put("client_type", clientType);
                item.put("product_pack", regStatus);
                item.put("reg_status", regStatus);
                item.put("sub_group", subGroup);
                item.put("template_format", "PDF");
                list.add(item);
            }
            list.sort(Comparator
                    .comparingInt((Map<String, Object> m) -> "Compulsory".equalsIgnoreCase(String.valueOf(m.get("sub_group"))) ? 0 : 1)
                    .thenComparing(m -> String.valueOf(m.get("letter_name")), String.CASE_INSENSITIVE_ORDER));
        } catch (IOException e) {
            log.warn("Unable to scan CBS PDF templates directory {}: {}", root, e.getMessage());
        }
        return list;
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
                if (filename == null)
                    continue;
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
            // Remove legacy temporary tables if they exist
            try {
                primaryJdbc.execute("DROP TABLE IF EXISTS cbs.facility_letter_data");
                primaryJdbc.execute("DROP TABLE IF EXISTS cbs.facility_letter_product");
                primaryJdbc.execute("DROP TABLE IF EXISTS device_portal.letter_insurance_details");
                primaryJdbc.execute("DROP TABLE IF EXISTS device_portal.letter_other_details");
            } catch (Exception ignored) {
            }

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
                    CREATE TABLE IF NOT EXISTS cbs.leasing_insurance (
                        account_no VARCHAR(60) NOT NULL PRIMARY KEY,
                        insurance_company VARCHAR(200) DEFAULT NULL,
                        insurance_policy_no VARCHAR(100) DEFAULT NULL
                    )
                    """);

            primaryJdbc.execute("""
                    CREATE TABLE IF NOT EXISTS cbs.leasing_details (
                        account_no VARCHAR(60) NOT NULL PRIMARY KEY,
                        co_borrower_client_code VARCHAR(25) DEFAULT NULL,
                        registration_no VARCHAR(60) DEFAULT NULL,
                        chassis_no VARCHAR(100) DEFAULT NULL,
                        engine_no VARCHAR(100) DEFAULT NULL,
                        asset_make VARCHAR(100) DEFAULT NULL,
                        asset_model VARCHAR(100) DEFAULT NULL,
                        make_model VARCHAR(200) DEFAULT NULL,
                        yom VARCHAR(20) DEFAULT NULL,
                        vendor_name VARCHAR(200) DEFAULT NULL,
                        vendor_nic VARCHAR(40) DEFAULT NULL,
                        vendor_address TEXT DEFAULT NULL,
                        total_upfront_charges DECIMAL(18,2) DEFAULT NULL,
                        payment_schedule_text TEXT DEFAULT NULL
                    )
                    """);

            ensureColumn("cbs", "leasing_details", "vendor_name", "VARCHAR(200) DEFAULT NULL");
            ensureColumn("cbs", "leasing_insurance", "insurance_address", "VARCHAR(300) DEFAULT NULL");

            primaryJdbc.execute("""
                    CREATE TABLE IF NOT EXISTS device_portal.letter_print_log (
                        id BIGINT AUTO_INCREMENT PRIMARY KEY,
                        product_category VARCHAR(30) DEFAULT NULL,
                        product_id VARCHAR(60) DEFAULT NULL,
                        product_name VARCHAR(150) DEFAULT NULL,
                        letter_name VARCHAR(150) NOT NULL,
                        letter_file_name VARCHAR(200) DEFAULT NULL,
                        font_size INT NOT NULL DEFAULT 10,
                        lease_id VARCHAR(60) DEFAULT NULL,
                        agreement_no VARCHAR(100) DEFAULT NULL,
                        customer_name VARCHAR(255) DEFAULT NULL,
                        customer_nic VARCHAR(40) DEFAULT NULL,
                        facility_amount DECIMAL(18,2) DEFAULT NULL,
                        letter_type VARCHAR(50) NOT NULL,
                        output_format VARCHAR(10) NOT NULL DEFAULT 'PDF',
                        placeholders_json LONGTEXT DEFAULT NULL,
                        reprint_count INT NOT NULL DEFAULT 0,
                        last_reprinted_by VARCHAR(100) DEFAULT NULL,
                        last_reprinted_at TIMESTAMP NULL DEFAULT NULL,
                        generated_by VARCHAR(100) DEFAULT NULL,
                        generated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                    )
                    """);

            // Safely add new columns if letter_print_log already existed from an earlier
            // version
            ensureColumn("device_portal", "letter_print_log", "letter_file_name", "VARCHAR(200) DEFAULT NULL");
            ensureColumn("device_portal", "letter_print_log", "font_size", "INT NOT NULL DEFAULT 10");
            ensureColumn("device_portal", "letter_print_log", "customer_nic", "VARCHAR(40) DEFAULT NULL");
            ensureColumn("device_portal", "letter_print_log", "facility_amount", "DECIMAL(18,2) DEFAULT NULL");
            ensureColumn("device_portal", "letter_print_log", "placeholders_json", "LONGTEXT DEFAULT NULL");
            ensureColumn("device_portal", "letter_print_log", "reprint_count", "INT NOT NULL DEFAULT 0");
            ensureColumn("device_portal", "letter_print_log", "last_reprinted_by", "VARCHAR(100) DEFAULT NULL");
            ensureColumn("device_portal", "letter_print_log", "last_reprinted_at", "TIMESTAMP NULL DEFAULT NULL");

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

    private void ensureColumn(String schema, String table, String column, String definition) {
        try {
            Integer cnt = primaryJdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.COLUMNS
                    WHERE TABLE_SCHEMA = ? AND TABLE_NAME = ? AND COLUMN_NAME = ?
                    """, Integer.class, schema, table, column);
            if (cnt != null && cnt == 0) {
                primaryJdbc.execute("ALTER TABLE " + schema + "." + table + " ADD COLUMN " + column + " " + definition);
            }
        } catch (Exception e) {
            log.debug("Column check/add skipped for {}.{}.{}: {}", schema, table, column, e.getMessage());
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

    public List<Map<String, Object>> getLetterTemplates() {
        return primaryJdbc.queryForList("""
                SELECT id, letter_name, file_name, product_category, font_size
                FROM device_portal.letter_template
                WHERE is_active = 1
                ORDER BY letter_name ASC
                """);
    }

    /**
     * Fetches active lending products from cbs.product (is_lending = 1).
     */
    public List<Map<String, Object>> searchProducts(String query) {
        String sql = """
                SELECT CAST(pr.code_val AS CHAR) AS `value`,
                       pr.product_name AS `text`
                FROM cbs.product pr
                WHERE pr.is_lending = 1
                  AND COALESCE(pr.is_active, 1) = 1
                  AND (:q = '' OR pr.product_name LIKE :qLike OR pr.product_code LIKE :qLike)
                ORDER BY COALESCE(pr.display_order, 9999) ASC, pr.product_name ASC
                LIMIT 200
                """;
        String q = query == null ? "" : query.trim();
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("q", q)
                .addValue("qLike", "%" + q + "%");
        return primaryNamedJdbc.queryForList(sql, params);
    }

    /**
     * Fetches loans from cbs.loan for the selected lending product (matched via
     * cbs.product.code_val).
     */
    public List<Map<String, Object>> searchLeases(String productId, String query) {
        String q = query == null ? "" : query.trim();
        String pId = productId == null ? "" : productId.trim();
        String sql = """
                SELECT l.account_no AS `value`,
                       CONCAT(
                           COALESCE(NULLIF(TRIM(l.legacy_account_no), ''), l.account_no),
                           CASE WHEN COALESCE(NULLIF(TRIM(cust.short_name), ''), NULLIF(TRIM(cust.full_name), ''), '') <> ''
                                THEN CONCAT(' — ', COALESCE(NULLIF(TRIM(cust.short_name), ''), TRIM(cust.full_name)))
                                ELSE '' END
                       ) AS `text`
                FROM cbs.loan l
                JOIN cbs.product pr
                    ON CAST(l.product AS UNSIGNED) = pr.code_val
                LEFT JOIN cbs.client cust
                    ON cust.client_code = l.client
                WHERE pr.is_lending = 1
                  AND (:product = ''
                       OR TRIM(l.product) = TRIM(:product)
                       OR CAST(l.product AS UNSIGNED) = CAST(:product AS UNSIGNED))
                  AND (:q = ''
                       OR l.account_no LIKE :qLike
                       OR l.legacy_account_no LIKE :qLike
                       OR l.application_no LIKE :qLike
                       OR cust.full_name LIKE :qLike
                       OR cust.short_name LIKE :qLike
                       OR cust.id_no LIKE :qLike)
                ORDER BY l.start_date DESC, l.account_no DESC
                LIMIT 150
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("product", pId)
                .addValue("q", q)
                .addValue("qLike", "%" + q + "%");
        return primaryNamedJdbc.queryForList(sql, params);
    }

    public List<Map<String, Object>> getRecentPrintLogs(String query) {
        String q = query == null ? "" : query.trim();
        String sql = """
                SELECT id, product_id, product_name, letter_name, letter_file_name,
                       lease_id, agreement_no, customer_name, customer_nic, facility_amount,
                       letter_type, output_format, generated_by, reprint_count,
                       last_reprinted_by,
                       DATE_FORMAT(generated_at, '%Y-%m-%d %H:%i') AS generated_at,
                       DATE_FORMAT(last_reprinted_at, '%Y-%m-%d %H:%i') AS last_reprinted_at
                FROM device_portal.letter_print_log
                WHERE (:q = ''
                       OR agreement_no LIKE :qLike
                       OR lease_id LIKE :qLike
                       OR customer_name LIKE :qLike
                       OR customer_nic LIKE :qLike
                       OR letter_name LIKE :qLike
                       OR product_name LIKE :qLike)
                ORDER BY id DESC
                LIMIT 100
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("q", q)
                .addValue("qLike", "%" + q + "%");
        return primaryNamedJdbc.queryForList(sql, params);
    }

    public GeneratedLetter generateLetter(
            String accountNo,
            String productId,
            String productName,
            String letterFileName,
            String letterType,
            String outputFormat,
            String existingAgreementNo,
            String username) {

        boolean isCbsPdf = letterFileName != null && letterFileName.startsWith(CBS_PDF_PREFIX);
        String displayName;
        String resolvedFileName;
        int fontSize = 10;
        Path templatePath;

        if (isCbsPdf) {
            resolvedFileName = letterFileName;
            templatePath = resolveCbsPdfTemplatePath(letterFileName);
            String fn = templatePath.getFileName().toString();
            displayName = fn.toLowerCase(Locale.ROOT).endsWith(".pdf") ? fn.substring(0, fn.length() - 4) : fn;
        } else {
            Map<String, Object> templateMeta = primaryJdbc.queryForList("""
                    SELECT letter_name, file_name, font_size
                    FROM device_portal.letter_template
                    WHERE file_name = ? AND is_active = 1
                    LIMIT 1
                    """, letterFileName).stream().findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Letter template not found: " + letterFileName));

            displayName = String.valueOf(templateMeta.get("letter_name"));
            resolvedFileName = String.valueOf(templateMeta.get("file_name"));
            fontSize = ((Number) templateMeta.get("font_size")).intValue();
            templatePath = resolveTemplatePath(resolvedFileName);
        }

        LetterDocumentEngine.RenderMode mode = LetterDocumentEngine.RenderMode.fromString(letterType);
        boolean isDocFormatBlank = (accountNo == null || accountNo.isBlank())
                && mode == LetterDocumentEngine.RenderMode.DOC_FORMAT;

        Map<String, String> placeholders;
        String cusFullName = "Document Template";
        String cusNic = "";
        String agreementNo = "-";
        BigDecimal facilityAmount = null;
        String resolvedProductId = productId;
        String resolvedProductName = productName;

        if (isDocFormatBlank) {
            placeholders = buildBlankPlaceholders();
        } else {
            if (accountNo == null || accountNo.isBlank()) {
                throw new IllegalArgumentException("Please select an Agreement No.");
            }
            PlaceholderResult loaded = loadLeasePlaceholders(accountNo.trim(), displayName);
            placeholders = loaded.placeholders();
            if (existingAgreementNo != null && !existingAgreementNo.isBlank()) {
                placeholders.put("existingAgreementNo", existingAgreementNo.trim());
            }
            cusFullName = loaded.cusFullName().isBlank() ? "Customer" : loaded.cusFullName();
            cusNic = loaded.cusNic();
            agreementNo = loaded.agreementNo();
            facilityAmount = loaded.facilityAmount();
            if ((resolvedProductId == null || resolvedProductId.isBlank()) && !loaded.productId().isBlank()) {
                resolvedProductId = loaded.productId();
            }
            if ((resolvedProductName == null || resolvedProductName.isBlank()) && !loaded.productName().isBlank()) {
                resolvedProductName = loaded.productName();
            }
        }

        boolean isDocx = "DOCX".equalsIgnoreCase(outputFormat);
        if (isCbsPdf && isDocx) {
            throw new IllegalArgumentException(
                    "CBS PDF templates are native PDF only and cannot be downloaded as DOCX.");
        }
        byte[] bytes = isCbsPdf
                ? pdfOverlayEngine.generatePdf(templatePath, placeholders, mode)
                : (isDocx
                        ? documentEngine.generateDocx(templatePath, placeholders, mode)
                        : documentEngine.generatePdf(templatePath, placeholders, mode, fontSize));

        String safeFileBase = (displayName + " - " + cusFullName).replaceAll("[\\\\/:*?\"<>|]", "_");
        String downloadName = safeFileBase + (isDocx ? ".docx" : ".pdf");
        String contentType = isDocx
                ? "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                : "application/pdf";

        try {
            String placeholdersJson = MAPPER.writeValueAsString(placeholders);
            primaryJdbc.update("""
                    INSERT INTO device_portal.letter_print_log
                        (product_id, product_name, letter_name, letter_file_name, font_size,
                         lease_id, agreement_no, customer_name, customer_nic, facility_amount,
                         letter_type, output_format, placeholders_json, generated_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    resolvedProductId, resolvedProductName, displayName, resolvedFileName, fontSize,
                    accountNo, agreementNo, cusFullName, cusNic, facilityAmount,
                    mode.name(), isDocx ? "DOCX" : "PDF", placeholdersJson, username);
        } catch (Exception e) {
            log.warn("Unable to write letter_print_log: {}", e.getMessage());
        }

        return new GeneratedLetter(bytes, downloadName, contentType);
    }

    /**
     * Reprints a previously generated letter directly from
     * device_portal.letter_print_log
     * using its saved placeholder snapshot (or re-fetching from cbs.loan for older
     * logs).
     */
    public GeneratedLetter reprintLetter(long logId, String outputFormatOverride, String username) {
        Map<String, Object> record = primaryJdbc.queryForList("""
                SELECT id, letter_name, letter_file_name, font_size, lease_id, agreement_no,
                       customer_name, letter_type, output_format, placeholders_json
                FROM device_portal.letter_print_log
                WHERE id = ?
                LIMIT 1
                """, logId).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Letter log record not found: #" + logId));

        String displayName = str(record.get("letter_name"));
        String fileName = str(record.get("letter_file_name"));
        int fontSize = record.get("font_size") instanceof Number n ? n.intValue() : 10;

        if (fileName.isBlank()) {
            Map<String, Object> tmpl = primaryJdbc.queryForList("""
                    SELECT file_name, font_size FROM device_portal.letter_template
                    WHERE letter_name = ? LIMIT 1
                    """, displayName).stream().findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Template not found for letter: " + displayName));
            fileName = str(tmpl.get("file_name"));
            if (tmpl.get("font_size") instanceof Number n)
                fontSize = n.intValue();
        }

        boolean isCbsPdf = fileName.startsWith(CBS_PDF_PREFIX);
        Path templatePath = isCbsPdf ? resolveCbsPdfTemplatePath(fileName) : resolveTemplatePath(fileName);
        LetterDocumentEngine.RenderMode mode = LetterDocumentEngine.RenderMode
                .fromString(str(record.get("letter_type")));
        String fmt = (outputFormatOverride != null && !outputFormatOverride.isBlank())
                ? outputFormatOverride.trim().toUpperCase(Locale.ROOT)
                : str(record.get("output_format"));
        boolean isDocx = !isCbsPdf && "DOCX".equalsIgnoreCase(fmt);

        Map<String, String> placeholders = null;
        String json = str(record.get("placeholders_json"));
        if (!json.isBlank()) {
            try {
                placeholders = MAPPER.readValue(json, new TypeReference<Map<String, String>>() {
                });
            } catch (Exception e) {
                log.warn("Unable to parse saved placeholders_json for log #{}: {}", logId, e.getMessage());
            }
        }

        if (placeholders == null) {
            String leaseId = str(record.get("lease_id"));
            if (!leaseId.isBlank()) {
                placeholders = loadLeasePlaceholders(leaseId, displayName).placeholders();
            } else {
                placeholders = buildBlankPlaceholders();
            }
        }

        byte[] bytes = isCbsPdf
                ? pdfOverlayEngine.generatePdf(templatePath, placeholders, mode)
                : (isDocx
                        ? documentEngine.generateDocx(templatePath, placeholders, mode)
                        : documentEngine.generatePdf(templatePath, placeholders, mode, fontSize));

        try {
            primaryJdbc.update("""
                    UPDATE device_portal.letter_print_log
                    SET reprint_count = COALESCE(reprint_count, 0) + 1,
                        last_reprinted_by = ?,
                        last_reprinted_at = NOW()
                    WHERE id = ?
                    """, username, logId);
        } catch (Exception e) {
            log.warn("Unable to update reprint counter for log #{}: {}", logId, e.getMessage());
        }

        String cusFullName = str(record.get("customer_name"));
        if (cusFullName.isBlank())
            cusFullName = "Customer";
        String safeFileBase = (displayName + " - " + cusFullName + " (Reprint)").replaceAll("[\\\\/:*?\"<>|]", "_");
        String downloadName = safeFileBase + (isDocx ? ".docx" : ".pdf");
        String contentType = isDocx
                ? "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                : "application/pdf";

        return new GeneratedLetter(bytes, downloadName, contentType);
    }

    private Path resolveTemplatePath(String resolvedFileName) {
        Path templatePath = getTemplatesDirectory().resolve(resolvedFileName + ".docx").normalize();
        if (!templatePath.startsWith(getTemplatesDirectory()) || !Files.exists(templatePath)) {
            throw new IllegalArgumentException(
                    "Template file missing in Tomcat letters directory: " + resolvedFileName + ".docx");
        }
        return templatePath;
    }

    private Path resolveCbsPdfTemplatePath(String prefixedRelPath) {
        String rel = prefixedRelPath.substring(CBS_PDF_PREFIX.length());
        Path root = getCbsTemplatesDirectory();
        Path resolved = root.resolve(rel).normalize();
        if (!resolved.startsWith(root) || !Files.exists(resolved)) {
            throw new IllegalArgumentException(
                    "CBS PDF template not found on server: " + rel + " (expected under " + root + ")");
        }
        return resolved;
    }

    private record PlaceholderResult(
            Map<String, String> placeholders,
            String cusFullName,
            String cusNic,
            String agreementNo,
            BigDecimal facilityAmount,
            String productId,
            String productName) {
    }

    private PlaceholderResult loadLeasePlaceholders(String accountNo, String letterDisplayName) {
        String sql = """
                SELECT
                    l.account_no,
                    l.legacy_account_no,
                    l.application_no,
                    l.product,
                    l.start_date,
                    l.maturity_date,
                    l.disbursed_date,
                    l.loan_amount,
                    l.rate,
                    l.period,
                    l.rental,
                    l.due_day,
                    l.security,
                    pr.code_val AS product_code_val,
                    pr.product_name,
                    cust.full_name AS customer_full_name,
                    cust.short_name AS customer_short_name,
                    cust.id_no AS customer_nic,
                    cust.address AS customer_address,
                    g1.full_name AS guarantor1_name,
                    g1.id_no AS guarantor1_nic,
                    g1.address AS guarantor1_address,
                    g2.full_name AS guarantor2_name,
                    g2.id_no AS guarantor2_nic,
                    g2.address AS guarantor2_address,
                    g3.full_name AS guarantor3_name,
                    g3.id_no AS guarantor3_nic,
                    g3.address AS guarantor3_address,
                    ins.insurance_company,
                    ins.insurance_policy_no,
                    ins.insurance_address,
                    oth.registration_no,
                    oth.chassis_no,
                    oth.engine_no,
                    oth.asset_make,
                    oth.asset_model,
                    oth.make_model,
                    oth.yom,
                    oth.vendor_name,
                    oth.vendor_nic,
                    oth.vendor_address,
                    oth.total_upfront_charges,
                    oth.payment_schedule_text,
                    co.short_name AS co_borrower_short_name,
                    co.full_name AS co_borrower_full_name,
                    co.id_no AS co_borrower_nic,
                    co.address AS co_borrower_address
                FROM cbs.loan l
                LEFT JOIN cbs.product pr
                    ON CAST(l.product AS UNSIGNED) = pr.code_val
                LEFT JOIN cbs.client cust
                    ON cust.client_code = l.client
                LEFT JOIN cbs.client g1
                    ON g1.client_code = l.guarantor1
                LEFT JOIN cbs.client g2
                    ON g2.client_code = l.guarantor2
                LEFT JOIN cbs.client g3
                    ON g3.client_code = l.guarantor3
                LEFT JOIN cbs.leasing_insurance ins
                    ON ins.account_no = l.account_no
                LEFT JOIN cbs.leasing_details oth
                    ON oth.account_no = l.account_no
                LEFT JOIN cbs.client co
                    ON co.client_code = oth.co_borrower_client_code
                WHERE l.account_no = :acct OR l.legacy_account_no = :acct
                LIMIT 1
                """;
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("acct", accountNo);
        List<Map<String, Object>> rows = primaryNamedJdbc.queryForList(sql, params);

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("No loan record found in cbs.loan for account: " + accountNo);
        }
        Map<String, Object> r = rows.get(0);

        String cusFullName = toTitleCase(str(r.get("customer_full_name")));
        String cusShortName = toTitleCase(str(r.get("customer_short_name")));
        if (cusShortName.isBlank())
            cusShortName = cusFullName;
        String cusNic = str(r.get("customer_nic"));
        String cusAddress = str(r.get("customer_address"));

        String agreementNo = str(r.get("legacy_account_no"));
        if (agreementNo.isBlank())
            agreementNo = str(r.get("account_no"));

        BigDecimal loanAmountBd = toBigDecimal(r.get("loan_amount"));
        String leaseAmount = formatMoney(r.get("loan_amount"));
        String interestRate = formatRate(r.get("rate"));
        String tenor = str(r.get("period"));
        String rentalFormatted = formatMoney(r.get("rental"));

        String actDateRaw = str(r.get("disbursed_date"));
        if (actDateRaw.isBlank())
            actDateRaw = str(r.get("start_date"));
        String actDate = formatDisplayDate(actDateRaw);
        String actDateWord = formatActivationDateWords(actDateRaw);

        String rentalStartRaw = str(r.get("start_date"));
        String rentalEndRaw = str(r.get("maturity_date"));
        String rentalStartDate = formatDayMonth(rentalStartRaw);
        String rentalEndDate = formatDayMonth(rentalEndRaw);
        String startYearShort = extractYear2(rentalStartRaw);
        String maturityYearShort = extractYear2(rentalEndRaw);

        String dueDate = "";
        String dueDayRaw = str(r.get("due_day"));
        if (!dueDayRaw.isBlank()) {
            try {
                dueDate = dayWithSuffix(Integer.parseInt(dueDayRaw));
            } catch (Exception ignored) {
                dueDate = dueDayRaw;
            }
        } else if (!rentalStartRaw.isBlank()) {
            try {
                dueDate = dayWithSuffix(LocalDate.parse(rentalStartRaw.substring(0, 10)).getDayOfMonth());
            } catch (Exception ignored) {
            }
        }

        String tblData = str(r.get("payment_schedule_text"));
        if (tblData.isBlank() && !tenor.isBlank() && !rentalFormatted.isBlank()) {
            tblData = tenor + " Monthly Rentals of LKR " + rentalFormatted;
        }

        String regNoOnly = str(r.get("registration_no"));
        String chassisNo = str(r.get("chassis_no"));
        String securityVal = str(r.get("security"));
        String regOrFallback = !regNoOnly.isBlank() ? regNoOnly : (!chassisNo.isBlank() ? chassisNo : securityVal);

        String assetMake = str(r.get("asset_make"));
        String assetModel = str(r.get("asset_model"));
        String makeModel = str(r.get("make_model"));
        if (makeModel.isBlank()) {
            makeModel = (assetMake + " " + assetModel).trim();
        }

        String[] cusAddrParts = splitAddress3(cusAddress);
        String coAddress = str(r.get("co_borrower_address"));
        String[] coAddrParts = splitAddress3(coAddress);

        String coFullName = toTitleCase(str(r.get("co_borrower_full_name")));
        String coShortName = toTitleCase(str(r.get("co_borrower_short_name")));
        if (coShortName.isBlank())
            coShortName = coFullName;

        String g1Name = toTitleCase(str(r.get("guarantor1_name")));
        String g2Name = toTitleCase(str(r.get("guarantor2_name")));
        String g3Name = toTitleCase(str(r.get("guarantor3_name")));
        String vendorNameFormatted = toTitleCase(str(r.get("vendor_name")));

        String upfrontCharges = formatMoney(r.get("total_upfront_charges"));
        boolean isRmv = "RMV No Objection Letter".equalsIgnoreCase(letterDisplayName);

        Map<String, String> p = new HashMap<>();
        p.put("cShortName", cusShortName);
        p.put("cFullName", cusFullName);
        p.put("cAddress", cusAddress);
        p.put("nicNo", padRight13(cusNic));

        p.put("regNo", isRmv ? regNoOnly : regOrFallback);
        p.put("chassisNo", nonBlankOrSpace(chassisNo));
        p.put("vendorName", nonBlankOrSpace(vendorNameFormatted));
        p.put("vendorAddress", nonBlankOrSpace(r.get("vendor_address")));
        p.put("vendorNic", nonBlankOrSpace(r.get("vendor_nic")));
        p.put("makeModel", nonBlankOrSpace(makeModel));
        p.put("astMake", nonBlankOrSpace(assetMake));
        p.put("mdel", nonBlankOrSpace(assetModel));
        p.put("engineNo", nonBlankOrSpace(r.get("engine_no")));
        p.put("makeYear", nonBlankOrSpace(r.get("yom")));
        p.put("leaseAmount", leaseAmount);
        p.put("amountInWord", NumberToWordsConverter.convert(leaseAmount));
        p.put("agreementNo", agreementNo.isBlank() ? "                                 " : agreementNo);
        p.put("existingAgreementNo", "");
        p.put("facilityActivateDate", actDate.isBlank() ? "                                 " : actDate);
        p.put("facilityActiveDateWord", actDateWord);

        p.put("tenorMonth", tenor.isBlank() ? "     " : tenor);
        p.put("lRate", interestRate);
        p.put("leaseRate", NumberToWordsConverter.convert(interestRate));
        p.put("cvgfh", nonBlankOrSpace(upfrontCharges));
        p.put("tblData", tblData);

        // Co-applicant (from cbs.client via co_borrower_client_code) & auto-split
        // address lines
        p.put("ApNm", nonBlankOrSpace(coShortName));
        p.put("nnia", nonBlankOrSpace(padRight13(str(r.get("co_borrower_nic")))));
        p.put("JcNm", nonBlankOrSpace(coFullName));
        p.put("colpadrs", nonBlankOrSpace(coAddress));
        p.put("jansm", nonBlankOrSpace(cusAddrParts[0]));
        p.put("Dgadr2", nonBlankOrSpace(cusAddrParts[1]));
        p.put("Ghafg3", nonBlankOrSpace(cusAddrParts[2]));
        p.put("coAdrs", nonBlankOrSpace(coAddrParts[0]));
        p.put("vbhyu", nonBlankOrSpace(coAddrParts[1]));
        p.put("tyhjk", nonBlankOrSpace(coAddrParts[2]));

        // Insurance (from cbs.leasing_insurance)
        p.put("comn", nonBlankOrSpace(r.get("insurance_company")));
        p.put("polno", nonBlankOrSpace(r.get("insurance_policy_no")));
        p.put("insAddress", nonBlankOrSpace(r.get("insurance_address")));

        // Guarantors 1, 2, 3 (from cbs.client, title-cased)
        p.put("ghname", g1Name);
        p.put("ghnic", str(r.get("guarantor1_nic")));
        p.put("adrsth", str(r.get("guarantor1_address")));
        p.put("ghnames", g2Name);
        p.put("g2Nic", str(r.get("guarantor2_nic")));
        p.put("g2Address", str(r.get("guarantor2_address")));
        p.put("gcnm", nonBlankOrSpace(g3Name));
        p.put("ganc", nonBlankOrSpace(r.get("guarantor3_nic")));
        p.put("gdars", nonBlankOrSpace(r.get("guarantor3_address")));

        // Rental dates & derived composite fields for CBS PDF templates
        p.put("rentalStartDate", rentalStartDate.isBlank() ? "                            " : rentalStartDate);
        p.put("rentalEndDate", rentalEndDate.isBlank() ? "                            " : rentalEndDate);
        p.put("startYearShort", startYearShort);
        p.put("maturityYearShort", maturityYearShort);
        p.put("dfg", dueDate);
        p.put("dueDate", dueDate);
        p.put("rentalAmount", rentalFormatted);
        p.put("ratePercent", interestRate.isBlank() ? "" : interestRate + "%");
        p.put("monthRange", tenor.isBlank() ? "" : ("1 - " + tenor));
        p.put("tenorFromTo", (!rentalStartRaw.isBlank() && !rentalEndRaw.isBlank())
                ? (formatDisplayDate(rentalStartRaw) + " to " + formatDisplayDate(rentalEndRaw))
                : tenor);

        // Activation date split parts (Date / Month / 2-digit Year for "dated [Date] day of [Month] 20[Year]")
        String actDayOrd = "";
        String actMonthNm = "";
        String actYear2 = "";
        if (!actDateRaw.isBlank() && actDateRaw.length() >= 10) {
            try {
                LocalDate ad = LocalDate.parse(actDateRaw.substring(0, 10));
                actDayOrd = dayWithSuffix(ad.getDayOfMonth());
                actMonthNm = ad.format(DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH));
                actYear2 = String.format("%02d", ad.getYear() % 100);
            } catch (Exception ignored) {
            }
        }
        p.put("actDayOrdinal", actDayOrd);
        p.put("actMonthName", actMonthNm);
        p.put("actYearShort", actYear2);

        String coNic = str(r.get("co_borrower_nic"));
        p.put("client1And2ShortNames", coShortName.isBlank() ? cusShortName : (cusShortName + " & " + coShortName));
        p.put("client1And2FullNames", coFullName.isBlank() ? cusFullName : (cusFullName + " & " + coFullName));
        p.put("client1And2Nic", coNic.isBlank() ? cusNic : (cusNic + " / " + coNic));
        p.put("client1And2Addresses", coAddress.isBlank() ? cusAddress : (cusAddress + " / " + coAddress));
        p.put("clientNameWithNic", cusNic.isBlank() ? cusFullName : (cusFullName + " (" + cusNic + ")"));
        p.put("clientFullNameAndAddress", cusAddress.isBlank() ? cusFullName : (cusFullName + ", " + cusAddress));
        String coNameAddr = coFullName.isBlank() ? "" : (coAddress.isBlank() ? coFullName : (coFullName + ", " + coAddress));
        p.put("client1And2FullNameAndAddress", coNameAddr.isBlank()
                ? p.get("clientFullNameAndAddress")
                : (p.get("clientFullNameAndAddress") + " & " + coNameAddr));

        List<String> addrLines = new ArrayList<>();
        for (String part : cusAddrParts) {
            if (part != null && !part.isBlank())
                addrLines.add(part);
        }
        p.put("clientAddressLines123", String.join("\n", addrLines));

        List<String> guarantorsList = new ArrayList<>();
        if (!g1Name.isBlank())
            guarantorsList.add("1. " + g1Name);
        if (!g2Name.isBlank())
            guarantorsList.add("2. " + g2Name);
        if (!g3Name.isBlank())
            guarantorsList.add("3. " + g3Name);
        p.put("guarantorsNumbered", String.join("\n", guarantorsList));

        return new PlaceholderResult(
                p,
                cusFullName,
                cusNic,
                agreementNo,
                loanAmountBd,
                str(r.get("product_code_val")),
                str(r.get("product_name")));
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

    private static String formatActivationDateWords(String dateStr) {
        if (dateStr == null || dateStr.isBlank())
            return "";
        try {
            LocalDate d = LocalDate.parse(dateStr.substring(0, 10));
            return dayWithSuffix(d.getDayOfMonth()) + " Day Of " +
                    d.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH));
        } catch (Exception e) {
            return dateStr;
        }
    }

    private static String formatDisplayDate(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return "";
        try {
            LocalDate d = LocalDate.parse(dateStr.substring(0, 10));
            return d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH));
        } catch (Exception e) {
            return dateStr;
        }
    }

    private static String formatDayMonth(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return "";
        try {
            LocalDate d = LocalDate.parse(dateStr.substring(0, 10));
            return dayWithSuffix(d.getDayOfMonth()) + " " +
                    d.format(DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH));
        } catch (Exception e) {
            return dateStr;
        }
    }

    private static String extractYear2(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) return "";
        try {
            LocalDate d = LocalDate.parse(dateStr.substring(0, 10));
            return String.format("%02d", d.getYear() % 100);
        } catch (Exception e) {
            return "";
        }
    }

    private static String toTitleCase(String input) {
        if (input == null || input.isBlank()) return "";
        Set<String> keepUpper = Set.of("PLC", "PLC.", "LTD", "LTD.", "LLC", "PTE", "PVT", "(PVT)", "NDB", "BOC", "HNB", "DFCC", "SDB");
        String[] words = input.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            if (i > 0) sb.append(' ');
            String w = words[i];
            String upper = w.toUpperCase(Locale.ROOT);
            if (keepUpper.contains(upper)) {
                sb.append(upper.equals("(PVT)") ? "(Pvt)" : (upper.equals("PVT") ? "Pvt" : upper));
                continue;
            }
            if (w.contains(".") && w.replace(".", "").length() <= 4 && w.matches("[A-Za-z.]+")) {
                sb.append(upper);
                continue;
            }
            StringBuilder wb = new StringBuilder(w.length());
            boolean capNext = true;
            for (int c = 0; c < w.length(); c++) {
                char ch = w.charAt(c);
                if (Character.isLetter(ch)) {
                    wb.append(capNext ? Character.toUpperCase(ch) : Character.toLowerCase(ch));
                    capNext = false;
                } else {
                    wb.append(ch);
                    capNext = (ch == '-' || ch == '(' || ch == '/' || ch == '.');
                }
            }
            sb.append(wb);
        }
        return sb.toString();
    }

    private static BigDecimal toBigDecimal(Object val) {
        if (val == null)
            return null;
        try {
            return new BigDecimal(String.valueOf(val).replace(",", "").trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static String formatMoney(Object val) {
        if (val == null)
            return "";
        try {
            BigDecimal bd = new BigDecimal(String.valueOf(val).replace(",", "").trim());
            return new DecimalFormat("#,##0.00").format(bd);
        } catch (Exception e) {
            return str(val);
        }
    }

    private static String formatRate(Object val) {
        if (val == null)
            return "";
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
        if (s == null || s.isEmpty())
            return "";
        if (s.length() >= 13)
            return s.substring(0, 13);
        return String.format("%-13s", s);
    }

    private static String[] splitAddress3(String address) {
        String[] parts = new String[] { "", "", "" };
        if (address == null || address.isBlank())
            return parts;
        String[] raw = address.split(",", 3);
        for (int i = 0; i < Math.min(raw.length, 3); i++) {
            parts[i] = raw[i].trim();
        }
        return parts;
    }

    private static String str(Object obj) {
        return obj == null ? "" : String.valueOf(obj).trim();
    }

    private static String nonBlankOrSpace(Object obj) {
        String s = str(obj);
        return s.isEmpty() ? " " : s;
    }
}
