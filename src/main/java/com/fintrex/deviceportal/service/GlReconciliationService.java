package com.fintrex.deviceportal.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.util.XMLHelper;
import org.apache.poi.xssf.eventusermodel.ReadOnlySharedStringsTable;
import org.apache.poi.xssf.eventusermodel.XSSFReader;
import org.apache.poi.xssf.eventusermodel.XSSFSheetXMLHandler;
import org.apache.poi.xssf.model.StylesTable;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFComment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.xml.sax.InputSource;
import org.xml.sax.XMLReader;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Date;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class GlReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(GlReconciliationService.class);
    public static final LocalDate DEFAULT_FROM_DATE = LocalDate.of(2026, 6, 1);
    private static final int UI_ROW_LIMIT = 2000;
    private static final int DB_INSERT_CHUNK = 1000;

    private final JdbcTemplate jdbc;
    private final ExecutorService syncExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "gl-reconcile-sync");
        t.setDaemon(true);
        return t;
    });
    private final ExecutorService uploadExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "gl-reconcile-upload");
        t.setDaemon(true);
        return t;
    });

    private final AtomicBoolean syncRunning = new AtomicBoolean(false);
    private final AtomicBoolean uploadRunning = new AtomicBoolean(false);
    private final AtomicLong uploadRowsProcessed = new AtomicLong(0);
    private volatile String uploadStatus = "IDLE";
    private volatile String uploadMessage = "";

    public GlReconciliationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    public void initialize() {
        ensureTables();
        ensureScreenRegistered();
    }

    @PreDestroy
    public void shutdown() {
        syncExecutor.shutdownNow();
        uploadExecutor.shutdownNow();
    }

    private void ensureTables() {
        try {
            jdbc.execute("""
                    CREATE TABLE IF NOT EXISTS device_portal.gl_reconcile_opening (
                        account_no VARCHAR(60) NOT NULL PRIMARY KEY,
                        legacy_account_id VARCHAR(60) DEFAULT NULL,
                        opening_capital DECIMAL(18,2) NOT NULL DEFAULT 0.00,
                        opening_charges DECIMAL(18,2) NOT NULL DEFAULT 0.00,
                        total_opening_balance DECIMAL(18,2) NOT NULL DEFAULT 0.00,
                        uploaded_by VARCHAR(100) DEFAULT NULL,
                        uploaded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
                    )
                    """);

            jdbc.execute("""
                    CREATE TABLE IF NOT EXISTS device_portal.gl_daily_movement (
                        trx_date DATE NOT NULL,
                        account_no VARCHAR(60) NOT NULL,
                        total_debit DECIMAL(18,2) NOT NULL DEFAULT 0.00,
                        total_credit DECIMAL(18,2) NOT NULL DEFAULT 0.00,
                        net_movement DECIMAL(18,2) NOT NULL DEFAULT 0.00,
                        row_count INT NOT NULL DEFAULT 0,
                        PRIMARY KEY (trx_date, account_no),
                        KEY idx_gdm_account (account_no)
                    )
                    """);

            jdbc.execute("""
                    CREATE TABLE IF NOT EXISTS device_portal.gl_sync_log (
                        id BIGINT AUTO_INCREMENT PRIMARY KEY,
                        from_date DATE NOT NULL,
                        to_date DATE NOT NULL,
                        status VARCHAR(30) NOT NULL,
                        rows_synced INT NOT NULL DEFAULT 0,
                        message TEXT DEFAULT NULL,
                        triggered_by VARCHAR(100) DEFAULT NULL,
                        started_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                        finished_at TIMESTAMP NULL DEFAULT NULL
                    )
                    """);
        } catch (Exception e) {
            log.warn("Unable to initialize GL reconciliation tables: {}", e.getMessage());
        }
    }

    private void ensureScreenRegistered() {
        try {
            Integer count = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM device_portal.screen WHERE path = '/gl-reconciliation'",
                    Integer.class);
            if (count != null && count == 0) {
                jdbc.update(
                        "INSERT INTO device_portal.screen (name, path, icon, group_name) VALUES (?, ?, ?, ?)",
                        "GL vs Portfolio Crosscheck", "/gl-reconciliation", "fas fa-balance-scale", "Reports");
                Integer screenId = jdbc.queryForObject(
                        "SELECT id FROM device_portal.screen WHERE path = '/gl-reconciliation' LIMIT 1",
                        Integer.class);
                if (screenId != null) {
                    jdbc.update(
                            "INSERT IGNORE INTO device_portal.user_type_screen (user_type_id, screen_id) VALUES (1, ?)",
                            screenId);
                }
                log.info("Registered '/gl-reconciliation' screen and granted access to Admin role.");
            }
        } catch (Exception e) {
            log.warn("Unable to auto-register '/gl-reconciliation' screen: {}", e.getMessage());
        }
    }

    public LocalDate getLatestPortfolioDate(LocalDate upToDate) {
        try {
            Date d;
            if (upToDate != null) {
                d = jdbc.queryForObject(
                        "SELECT MAX(portfolio_date) FROM cbs.portfolio WHERE portfolio_date IS NOT NULL AND portfolio_date <= ?",
                        Date.class, Date.valueOf(upToDate));
                if (d != null) return d.toLocalDate();
            }
            d = jdbc.queryForObject(
                    "SELECT MAX(portfolio_date) FROM cbs.portfolio WHERE portfolio_date IS NOT NULL",
                    Date.class);
            return d != null ? d.toLocalDate() : LocalDate.now();
        } catch (Exception e) {
            log.warn("Unable to read latest portfolio_date: {}", e.getMessage());
            return LocalDate.now();
        }
    }

    public Map<String, Object> getMetadata() {
        Map<String, Object> meta = new LinkedHashMap<>();
        LocalDate latestPortfolioDate = getLatestPortfolioDate(null);
        meta.put("defaultFromDate", DEFAULT_FROM_DATE.toString());
        meta.put("latestPortfolioDate", latestPortfolioDate.toString());

        try {
            Map<String, Object> openStats = jdbc.queryForMap("""
                    SELECT COUNT(*) AS cnt,
                           COALESCE(SUM(total_opening_balance), 0) AS total_opening,
                           MAX(uploaded_at) AS last_uploaded,
                           MAX(uploaded_by) AS uploaded_by
                    FROM device_portal.gl_reconcile_opening
                    """);
            meta.put("openingCount", openStats.get("cnt"));
            meta.put("openingTotal", openStats.get("total_opening"));
            meta.put("openingUploadedAt", openStats.get("last_uploaded") != null ? String.valueOf(openStats.get("last_uploaded")) : null);
            meta.put("openingUploadedBy", openStats.get("uploaded_by"));
        } catch (Exception e) {
            meta.put("openingCount", 0);
            meta.put("openingTotal", BigDecimal.ZERO);
        }

        try {
            Map<String, Object> glStats = jdbc.queryForMap("""
                    SELECT COUNT(*) AS daily_rows,
                           COUNT(DISTINCT account_no) AS account_count,
                           MIN(trx_date) AS min_date,
                           MAX(trx_date) AS max_date
                    FROM device_portal.gl_daily_movement
                    """);
            meta.put("glDailyRows", glStats.get("daily_rows"));
            meta.put("glAccountCount", glStats.get("account_count"));
            meta.put("glMinDate", glStats.get("min_date") != null ? String.valueOf(glStats.get("min_date")) : null);
            meta.put("glMaxDate", glStats.get("max_date") != null ? String.valueOf(glStats.get("max_date")) : null);
        } catch (Exception e) {
            meta.put("glDailyRows", 0);
            meta.put("glAccountCount", 0);
        }

        meta.put("sync", getSyncStatus());
        meta.put("upload", getUploadStatus());
        return meta;
    }

    public Map<String, Object> getUploadStatus() {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("running", uploadRunning.get());
        res.put("status", uploadStatus);
        res.put("rowsLoaded", uploadRowsProcessed.get());
        res.put("message", uploadMessage);
        return res;
    }

    public Map<String, Object> getSyncStatus() {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("running", syncRunning.get());
        try {
            List<Map<String, Object>> logs = jdbc.queryForList("""
                    SELECT id, from_date, to_date, status, rows_synced, message, triggered_by,
                           DATE_FORMAT(started_at, '%Y-%m-%d %H:%i:%s') AS started_at,
                           DATE_FORMAT(finished_at, '%Y-%m-%d %H:%i:%s') AS finished_at
                    FROM device_portal.gl_sync_log
                    ORDER BY id DESC
                    LIMIT 1
                    """);
            if (!logs.isEmpty()) {
                res.putAll(logs.get(0));
            } else {
                res.put("status", "NEVER_RUN");
            }
        } catch (Exception e) {
            res.put("status", "UNKNOWN");
            res.put("message", e.getMessage());
        }
        return res;
    }

    /**
     * Streams large Opening Balance files (400k+ rows) to a temp file and imports
     * asynchronously using Apache POI SAX (low memory) + multi-row SQL inserts.
     */
    public Map<String, Object> startOpeningUpload(MultipartFile file, String username) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Please select an Excel (.xlsx) or CSV (.csv) file to upload.");
        }
        if (!uploadRunning.compareAndSet(false, true)) {
            return Map.of("started", false, "message", "An Opening Balance import is already running.");
        }

        String origName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "opening.xlsx";
        String lower = origName.toLowerCase(Locale.ROOT);
        String ext = lower.endsWith(".csv") ? ".csv" : (lower.endsWith(".xls") ? ".xls" : ".xlsx");

        Path tempFile;
        try {
            tempFile = Files.createTempFile("gl_opening_", ext);
            file.transferTo(tempFile.toFile());
        } catch (Exception e) {
            uploadRunning.set(false);
            throw new RuntimeException("Failed to save uploaded file: " + e.getMessage(), e);
        }

        uploadRowsProcessed.set(0);
        uploadStatus = "RUNNING";
        uploadMessage = "Starting streaming import of " + origName + "...";

        uploadExecutor.submit(() -> {
            try {
                log.info("Starting streaming Opening Balance import from {} (user: {})", origName, username);
                jdbc.execute("TRUNCATE TABLE device_portal.gl_reconcile_opening");

                if (ext.equals(".csv")) {
                    streamImportCsv(tempFile, username);
                } else if (ext.equals(".xlsx")) {
                    streamImportXlsxSax(tempFile, username);
                } else {
                    streamImportLegacyXls(tempFile, username);
                }

                Long finalCount = jdbc.queryForObject("SELECT COUNT(*) FROM device_portal.gl_reconcile_opening", Long.class);
                BigDecimal totalOpen = jdbc.queryForObject("SELECT COALESCE(SUM(total_opening_balance), 0) FROM device_portal.gl_reconcile_opening", BigDecimal.class);
                uploadRowsProcessed.set(finalCount != null ? finalCount : uploadRowsProcessed.get());
                uploadStatus = "COMPLETED";
                uploadMessage = "Imported " + String.format("%,d", uploadRowsProcessed.get())
                        + " accounts (Total Opening Balance: "
                        + String.format("%,.2f", totalOpen != null ? totalOpen.doubleValue() : 0.0) + ").";
                log.info("Completed Opening Balance import: {}", uploadMessage);
            } catch (Exception e) {
                log.error("Opening Balance streaming import failed", e);
                uploadStatus = "FAILED";
                uploadMessage = "Import failed: " + e.getMessage();
            } finally {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (Exception ignored) {
                }
                uploadRunning.set(false);
            }
        });

        return Map.of(
                "started", true,
                "message", "File uploaded. Streaming import started in background..."
        );
    }

    private void streamImportXlsxSax(Path xlsxPath, String username) throws Exception {
        List<OpeningRow> buffer = new ArrayList<>(DB_INSERT_CHUNK);
        try (OPCPackage pkg = OPCPackage.open(xlsxPath.toFile(), PackageAccess.READ)) {
            ReadOnlySharedStringsTable strings = new ReadOnlySharedStringsTable(pkg);
            XSSFReader reader = new XSSFReader(pkg);
            StylesTable styles = reader.getStylesTable();
            DataFormatter formatter = new DataFormatter();

            XSSFReader.SheetIterator iter = (XSSFReader.SheetIterator) reader.getSheetsData();
            if (!iter.hasNext()) {
                throw new IllegalArgumentException("Uploaded Excel workbook has no sheets.");
            }

            try (InputStream sheetStream = iter.next()) {
                XMLReader parser = XMLHelper.newXMLReader();
                OpeningSheetHandler handler = new OpeningSheetHandler(buffer, username);
                parser.setContentHandler(new XSSFSheetXMLHandler(styles, null, strings, handler, formatter, false));
                parser.parse(new InputSource(sheetStream));
                flushOpeningBatch(buffer, username);
            }
        }
    }

    private void streamImportCsv(Path csvPath, String username) throws Exception {
        List<OpeningRow> buffer = new ArrayList<>(DB_INSERT_CHUNK);
        int idxMobile = 0, idxLegacy = 1, idxCap = 2, idxChg = 3, idxTot = 4;
        boolean headerChecked = false;

        try (BufferedReader br = new BufferedReader(new InputStreamReader(Files.newInputStream(csvPath), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                String[] cols = parseCsvLine(line);
                if (!headerChecked) {
                    headerChecked = true;
                    String first = cols.length > 0 ? normalizeHeader(cols[0]) : "";
                    if (first.contains("mobile") || first.contains("account") || first.contains("loan")) {
                        for (int c = 0; c < cols.length; c++) {
                            String h = normalizeHeader(cols[c]);
                            if (h.contains("mobileloannumber") || h.equals("accountno") || h.equals("accountnumber")) idxMobile = c;
                            else if (h.contains("legacyaccount")) idxLegacy = c;
                            else if (h.contains("openingcapital")) idxCap = c;
                            else if (h.contains("openingcharges")) idxChg = c;
                            else if (h.contains("totalopening")) idxTot = c;
                        }
                        continue;
                    }
                }
                OpeningRow row = buildOpeningRowFromStrings(
                        colAt(cols, idxMobile),
                        colAt(cols, idxLegacy),
                        colAt(cols, idxCap),
                        colAt(cols, idxChg),
                        colAt(cols, idxTot)
                );
                if (row != null) {
                    buffer.add(row);
                    if (buffer.size() >= DB_INSERT_CHUNK) {
                        flushOpeningBatch(buffer, username);
                    }
                }
            }
        }
        flushOpeningBatch(buffer, username);
    }

    private void streamImportLegacyXls(Path xlsPath, String username) throws Exception {
        List<OpeningRow> buffer = new ArrayList<>(DB_INSERT_CHUNK);
        DataFormatter formatter = new DataFormatter();
        try (InputStream in = Files.newInputStream(xlsPath); Workbook wb = WorkbookFactory.create(in)) {
            Sheet sheet = wb.getSheetAt(0);
            if (sheet == null) return;
            int idxMobile = 0, idxLegacy = 1, idxCap = 2, idxChg = 3, idxTot = 4;
            Row header = sheet.getRow(sheet.getFirstRowNum());
            if (header != null) {
                for (int c = 0; c < header.getLastCellNum(); c++) {
                    String h = normalizeHeader(formatter.formatCellValue(header.getCell(c)));
                    if (h.contains("mobileloannumber") || h.equals("accountno") || h.equals("accountnumber")) idxMobile = c;
                    else if (h.contains("legacyaccount")) idxLegacy = c;
                    else if (h.contains("openingcapital")) idxCap = c;
                    else if (h.contains("openingcharges")) idxChg = c;
                    else if (h.contains("totalopening")) idxTot = c;
                }
            }
            for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                OpeningRow item = buildOpeningRowFromStrings(
                        formatter.formatCellValue(row.getCell(idxMobile)),
                        formatter.formatCellValue(row.getCell(idxLegacy)),
                        formatter.formatCellValue(row.getCell(idxCap)),
                        formatter.formatCellValue(row.getCell(idxChg)),
                        formatter.formatCellValue(row.getCell(idxTot))
                );
                if (item != null) {
                    buffer.add(item);
                    if (buffer.size() >= DB_INSERT_CHUNK) {
                        flushOpeningBatch(buffer, username);
                    }
                }
            }
        }
        flushOpeningBatch(buffer, username);
    }

    private class OpeningSheetHandler implements XSSFSheetXMLHandler.SheetContentsHandler {
        private final List<OpeningRow> buffer;
        private final String username;
        private final Map<Integer, String> currentRow = new HashMap<>();
        private int currentRowNum = -1;
        private int idxMobile = 0, idxLegacy = 1, idxCap = 2, idxChg = 3, idxTot = 4;
        private boolean headerParsed = false;

        OpeningSheetHandler(List<OpeningRow> buffer, String username) {
            this.buffer = buffer;
            this.username = username;
        }

        @Override
        public void startRow(int rowNum) {
            currentRow.clear();
            currentRowNum = rowNum;
        }

        @Override
        public void cell(String cellReference, String formattedValue, XSSFComment comment) {
            if (cellReference == null) return;
            int colIdx = new CellReference(cellReference).getCol();
            currentRow.put(colIdx, formattedValue != null ? formattedValue : "");
        }

        @Override
        public void endRow(int rowNum) {
            if (currentRow.isEmpty()) return;
            if (!headerParsed && rowNum == 0) {
                headerParsed = true;
                String first = normalizeHeader(currentRow.getOrDefault(0, ""));
                if (first.contains("mobile") || first.contains("account") || first.contains("loan")) {
                    for (Map.Entry<Integer, String> e : currentRow.entrySet()) {
                        String h = normalizeHeader(e.getValue());
                        if (h.contains("mobileloannumber") || h.equals("accountno") || h.equals("accountnumber")) idxMobile = e.getKey();
                        else if (h.contains("legacyaccount")) idxLegacy = e.getKey();
                        else if (h.contains("openingcapital")) idxCap = e.getKey();
                        else if (h.contains("openingcharges")) idxChg = e.getKey();
                        else if (h.contains("totalopening")) idxTot = e.getKey();
                    }
                    return;
                }
            }
            headerParsed = true;
            OpeningRow item = buildOpeningRowFromStrings(
                    currentRow.getOrDefault(idxMobile, ""),
                    currentRow.getOrDefault(idxLegacy, ""),
                    currentRow.getOrDefault(idxCap, ""),
                    currentRow.getOrDefault(idxChg, ""),
                    currentRow.getOrDefault(idxTot, "")
            );
            if (item != null) {
                buffer.add(item);
                if (buffer.size() >= DB_INSERT_CHUNK) {
                    flushOpeningBatch(buffer, username);
                }
            }
        }
    }

    private OpeningRow buildOpeningRowFromStrings(String rawMobile, String rawLegacy, String rawCap, String rawChg, String rawTot) {
        String acct = cleanAccountId(rawMobile);
        if (acct.isEmpty() || acct.equalsIgnoreCase("total") || acct.equalsIgnoreCase("grandtotal")) {
            return null;
        }
        String legacy = rawLegacy != null ? rawLegacy.trim() : "";
        BigDecimal cap = parseDecimalStr(rawCap);
        BigDecimal chg = parseDecimalStr(rawChg);
        BigDecimal tot = (rawTot != null && !rawTot.trim().isEmpty()) ? parseDecimalStr(rawTot) : cap.add(chg);
        return new OpeningRow(acct, legacy, cap, chg, tot);
    }

    private void flushOpeningBatch(List<OpeningRow> buffer, String username) {
        if (buffer.isEmpty()) return;

        // Multi-row INSERT for blazing speed (1,000 rows per SQL round-trip)
        StringBuilder sb = new StringBuilder(
                "INSERT INTO device_portal.gl_reconcile_opening " +
                "(account_no, legacy_account_id, opening_capital, opening_charges, total_opening_balance, uploaded_by) VALUES ");
        Object[] params = new Object[buffer.size() * 6];
        int p = 0;
        for (int i = 0; i < buffer.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append("(?,?,?,?,?,?)");
            OpeningRow r = buffer.get(i);
            params[p++] = r.accountNo;
            params[p++] = r.legacyAccountId.isBlank() ? null : r.legacyAccountId;
            params[p++] = r.openingCapital;
            params[p++] = r.openingCharges;
            params[p++] = r.totalOpeningBalance;
            params[p++] = username;
        }
        sb.append(" ON DUPLICATE KEY UPDATE ")
          .append("legacy_account_id = COALESCE(VALUES(legacy_account_id), legacy_account_id), ")
          .append("opening_capital = opening_capital + VALUES(opening_capital), ")
          .append("opening_charges = opening_charges + VALUES(opening_charges), ")
          .append("total_opening_balance = total_opening_balance + VALUES(total_opening_balance)");

        jdbc.update(sb.toString(), params);
        long processed = uploadRowsProcessed.addAndGet(buffer.size());
        uploadMessage = "Importing... " + String.format("%,d", processed) + " rows loaded";
        buffer.clear();
    }

    public Map<String, Object> startGlSync(LocalDate fromDate, LocalDate toDate, String username) {
        LocalDate effectiveFrom = fromDate != null ? fromDate : DEFAULT_FROM_DATE;
        LocalDate effectiveTo = toDate != null ? toDate : getLatestPortfolioDate(null);

        if (!syncRunning.compareAndSet(false, true)) {
            return Map.of("started", false, "message", "A GL sync is already running in the background.");
        }

        jdbc.update("""
                INSERT INTO device_portal.gl_sync_log (from_date, to_date, status, rows_synced, message, triggered_by)
                VALUES (?, ?, 'RUNNING', 0, 'Scanning cbs.account_statement in single-pass...', ?)
                """, Date.valueOf(effectiveFrom), Date.valueOf(effectiveTo), username);

        Long logId = jdbc.queryForObject("SELECT MAX(id) FROM device_portal.gl_sync_log", Long.class);

        syncExecutor.submit(() -> {
            try {
                log.info("Starting single-pass GL sync from {} to {} (triggered by {})", effectiveFrom, effectiveTo, username);

                String singlePassSql = """
                        SELECT
                            parsed_date AS trx_date,
                            account_no,
                            SUM(debit_amt) AS total_debit,
                            SUM(credit_amt) AS total_credit,
                            SUM(debit_amt - credit_amt) AS net_movement,
                            COUNT(*) AS row_count
                        FROM (
                            SELECT
                                COALESCE(
                                    STR_TO_DATE(REPLACE(TRIM(trx_date), '  ', ' '), '%b %e %Y'),
                                    STR_TO_DATE(LEFT(TRIM(trx_date), 10), '%Y-%m-%d')
                                ) AS parsed_date,
                                SUBSTRING_INDEX(TRIM(SUBSTRING_INDEX(particulars, 'AccountID -', -1)), ' ', 1) AS account_no,
                                COALESCE(debit, 0) AS debit_amt,
                                COALESCE(credit, 0) AS credit_amt
                            FROM cbs.account_statement
                            WHERE particulars LIKE '%AccountID -%'
                        ) t
                        WHERE t.parsed_date >= ?
                          AND t.parsed_date <= ?
                        GROUP BY t.parsed_date, t.account_no
                        """;

                List<DailyMovementRow> rows = jdbc.query(
                        singlePassSql,
                        (rs, rowNum) -> {
                            Date d = rs.getDate("trx_date");
                            String acct = cleanAccountId(rs.getString("account_no"));
                            return new DailyMovementRow(
                                    d != null ? d.toLocalDate() : null,
                                    acct,
                                    nz(rs.getBigDecimal("total_debit")),
                                    nz(rs.getBigDecimal("total_credit")),
                                    nz(rs.getBigDecimal("net_movement")),
                                    rs.getInt("row_count")
                            );
                        },
                        Date.valueOf(effectiveFrom),
                        Date.valueOf(effectiveTo)
                );

                Map<String, DailyMovementRow> merged = new LinkedHashMap<>();
                for (DailyMovementRow r : rows) {
                    if (r.trxDate == null || r.accountNo.isEmpty()) continue;
                    String key = r.trxDate + "|" + r.accountNo;
                    merged.merge(key, r, (a, b) -> new DailyMovementRow(
                            a.trxDate, a.accountNo,
                            a.totalDebit.add(b.totalDebit),
                            a.totalCredit.add(b.totalCredit),
                            a.netMovement.add(b.netMovement),
                            a.rowCount + b.rowCount
                    ));
                }

                jdbc.update(
                        "DELETE FROM device_portal.gl_daily_movement WHERE trx_date >= ? AND trx_date <= ?",
                        Date.valueOf(effectiveFrom), Date.valueOf(effectiveTo));

                List<DailyMovementRow> cleanList = new ArrayList<>(merged.values());
                for (int i = 0; i < cleanList.size(); i += DB_INSERT_CHUNK) {
                    List<DailyMovementRow> chunk = cleanList.subList(i, Math.min(i + DB_INSERT_CHUNK, cleanList.size()));
                    flushGlDailyChunk(chunk);
                }

                String msg = "Synced " + String.format("%,d", cleanList.size())
                        + " daily account-movement rows (" + effectiveFrom + " to " + effectiveTo + ").";
                if (logId != null) {
                    jdbc.update("""
                            UPDATE device_portal.gl_sync_log
                            SET status = 'COMPLETED', rows_synced = ?, message = ?, finished_at = NOW()
                            WHERE id = ?
                            """, cleanList.size(), msg, logId);
                }
                log.info("Completed single-pass GL sync: {}", msg);
            } catch (Exception e) {
                log.error("GL sync failed", e);
                if (logId != null) {
                    jdbc.update("""
                            UPDATE device_portal.gl_sync_log
                            SET status = 'FAILED', message = ?, finished_at = NOW()
                            WHERE id = ?
                            """, e.getMessage(), logId);
                }
            } finally {
                syncRunning.set(false);
            }
        });

        return Map.of(
                "started", true,
                "fromDate", effectiveFrom.toString(),
                "toDate", effectiveTo.toString(),
                "message", "Single-pass GL sync started in background."
        );
    }

    private void flushGlDailyChunk(List<DailyMovementRow> chunk) {
        if (chunk.isEmpty()) return;
        StringBuilder sb = new StringBuilder(
                "INSERT INTO device_portal.gl_daily_movement " +
                "(trx_date, account_no, total_debit, total_credit, net_movement, row_count) VALUES ");
        Object[] params = new Object[chunk.size() * 6];
        int p = 0;
        for (int i = 0; i < chunk.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append("(?,?,?,?,?,?)");
            DailyMovementRow r = chunk.get(i);
            params[p++] = Date.valueOf(r.trxDate);
            params[p++] = r.accountNo;
            params[p++] = r.totalDebit;
            params[p++] = r.totalCredit;
            params[p++] = r.netMovement;
            params[p++] = r.rowCount;
        }
        jdbc.update(sb.toString(), params);
    }

    public Map<String, Object> getReconciliationReport(LocalDate fromDate, LocalDate toDate, String filterMode, String search) {
        return buildReconciliationData(fromDate, toDate, filterMode, search, UI_ROW_LIMIT);
    }

    private Map<String, Object> buildReconciliationData(
            LocalDate fromDate, LocalDate toDate, String filterMode, String search, int maxRows) {

        LocalDate effectiveFrom = fromDate != null ? fromDate : DEFAULT_FROM_DATE;
        LocalDate effectiveTo = toDate != null ? toDate : getLatestPortfolioDate(null);
        LocalDate portfolioDate = getLatestPortfolioDate(effectiveTo);

        // 1. Opening balances
        Map<String, OpeningRow> openingMap = new LinkedHashMap<>();
        jdbc.query("""
                SELECT account_no, legacy_account_id, opening_capital, opening_charges, total_opening_balance
                FROM device_portal.gl_reconcile_opening
                """, rs -> {
            String acct = cleanAccountId(rs.getString("account_no"));
            openingMap.put(acct, new OpeningRow(
                    acct,
                    rs.getString("legacy_account_id") != null ? rs.getString("legacy_account_id").trim() : "",
                    nz(rs.getBigDecimal("opening_capital")),
                    nz(rs.getBigDecimal("opening_charges")),
                    nz(rs.getBigDecimal("total_opening_balance"))
            ));
        });

        // 2. Aggregated GL movement per account for selected date range
        Map<String, BigDecimal> glMovementMap = new HashMap<>();
        jdbc.query("""
                SELECT account_no, SUM(net_movement) AS gl_movement
                FROM device_portal.gl_daily_movement
                WHERE trx_date >= ? AND trx_date <= ?
                GROUP BY account_no
                """, rs -> {
            String acct = cleanAccountId(rs.getString("account_no"));
            glMovementMap.put(acct, nz(rs.getBigDecimal("gl_movement")));
        }, Date.valueOf(effectiveFrom), Date.valueOf(effectiveTo));

        // 3. Portfolio balances as at latest portfolio_date <= toDate
        Map<String, PortfolioRow> portfolioMap = new HashMap<>();
        jdbc.query("""
                SELECT account_no,
                       SUM(COALESCE(future_capital, 0)) AS capital_os,
                       SUM(COALESCE(Charges, 0)) AS charges_arr
                FROM cbs.portfolio
                WHERE portfolio_date = ?
                GROUP BY account_no
                """, rs -> {
            String acct = cleanAccountId(rs.getString("account_no"));
            portfolioMap.put(acct, new PortfolioRow(
                    acct,
                    nz(rs.getBigDecimal("capital_os")),
                    nz(rs.getBigDecimal("charges_arr"))
            ));
        }, Date.valueOf(portfolioDate));

        Set<String> allAccounts = new LinkedHashSet<>(openingMap.size() + 1024);
        allAccounts.addAll(openingMap.keySet());
        allAccounts.addAll(glMovementMap.keySet());
        allAccounts.addAll(portfolioMap.keySet());

        String q = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";
        String mode = filterMode != null ? filterMode.trim().toUpperCase(Locale.ROOT) : "ALL";

        List<Map<String, Object>> filteredRows = new ArrayList<>();
        BigDecimal sumOpenCap = BigDecimal.ZERO;
        BigDecimal sumOpenChg = BigDecimal.ZERO;
        BigDecimal sumOpenTot = BigDecimal.ZERO;
        BigDecimal sumGlMov = BigDecimal.ZERO;
        BigDecimal sumClosingGl = BigDecimal.ZERO;
        BigDecimal sumPortCap = BigDecimal.ZERO;
        BigDecimal sumPortChg = BigDecimal.ZERO;
        BigDecimal sumPortTot = BigDecimal.ZERO;
        BigDecimal sumDiff = BigDecimal.ZERO;
        int mismatchCount = 0;
        int matchedCount = 0;
        int totalFilteredCount = 0;

        BigDecimal tolerance = new BigDecimal("0.01");

        for (String acct : allAccounts) {
            OpeningRow open = openingMap.get(acct);
            BigDecimal glMov = glMovementMap.getOrDefault(acct, BigDecimal.ZERO);
            PortfolioRow port = portfolioMap.get(acct);

            String legacyId = open != null ? open.legacyAccountId : "";
            BigDecimal openCap = open != null ? open.openingCapital : BigDecimal.ZERO;
            BigDecimal openChg = open != null ? open.openingCharges : BigDecimal.ZERO;
            BigDecimal openTot = open != null ? open.totalOpeningBalance : BigDecimal.ZERO;
            BigDecimal closingGl = openTot.add(glMov);

            BigDecimal portCap = port != null ? port.capitalOs : BigDecimal.ZERO;
            BigDecimal portChg = port != null ? port.chargesArr : BigDecimal.ZERO;
            BigDecimal portTot = portCap.add(portChg);

            BigDecimal diff = closingGl.subtract(portTot);
            boolean isMismatch = diff.abs().compareTo(tolerance) >= 0;

            if (!q.isEmpty()) {
                boolean matchAcct = acct.toLowerCase(Locale.ROOT).contains(q);
                boolean matchLegacy = legacyId.toLowerCase(Locale.ROOT).contains(q);
                if (!matchAcct && !matchLegacy) continue;
            }

            sumOpenCap = sumOpenCap.add(openCap);
            sumOpenChg = sumOpenChg.add(openChg);
            sumOpenTot = sumOpenTot.add(openTot);
            sumGlMov = sumGlMov.add(glMov);
            sumClosingGl = sumClosingGl.add(closingGl);
            sumPortCap = sumPortCap.add(portCap);
            sumPortChg = sumPortChg.add(portChg);
            sumPortTot = sumPortTot.add(portTot);
            sumDiff = sumDiff.add(diff);
            if (isMismatch) mismatchCount++; else matchedCount++;

            if ("MISMATCH".equals(mode) && !isMismatch) continue;
            if ("MATCHED".equals(mode) && isMismatch) continue;

            totalFilteredCount++;
            if (maxRows <= 0 || filteredRows.size() < maxRows) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("mobile_loan_number", acct);
                row.put("legacy_account_id", legacyId);
                row.put("opening_capital", openCap.setScale(2, RoundingMode.HALF_UP));
                row.put("opening_charges", openChg.setScale(2, RoundingMode.HALF_UP));
                row.put("total_opening_balance", openTot.setScale(2, RoundingMode.HALF_UP));
                row.put("gl_movement", glMov.setScale(2, RoundingMode.HALF_UP));
                row.put("closing_balance_gl", closingGl.setScale(2, RoundingMode.HALF_UP));
                row.put("portfolio_capital_os", portCap.setScale(2, RoundingMode.HALF_UP));
                row.put("portfolio_charges_arr", portChg.setScale(2, RoundingMode.HALF_UP));
                row.put("portfolio_total", portTot.setScale(2, RoundingMode.HALF_UP));
                row.put("difference", diff.setScale(2, RoundingMode.HALF_UP));
                row.put("is_mismatch", isMismatch);
                filteredRows.add(row);
            }
        }

        Map<String, Object> totals = new LinkedHashMap<>();
        totals.put("opening_capital", sumOpenCap.setScale(2, RoundingMode.HALF_UP));
        totals.put("opening_charges", sumOpenChg.setScale(2, RoundingMode.HALF_UP));
        totals.put("total_opening_balance", sumOpenTot.setScale(2, RoundingMode.HALF_UP));
        totals.put("gl_movement", sumGlMov.setScale(2, RoundingMode.HALF_UP));
        totals.put("closing_balance_gl", sumClosingGl.setScale(2, RoundingMode.HALF_UP));
        totals.put("portfolio_capital_os", sumPortCap.setScale(2, RoundingMode.HALF_UP));
        totals.put("portfolio_charges_arr", sumPortChg.setScale(2, RoundingMode.HALF_UP));
        totals.put("portfolio_total", sumPortTot.setScale(2, RoundingMode.HALF_UP));
        totals.put("difference", sumDiff.setScale(2, RoundingMode.HALF_UP));
        totals.put("total_accounts", matchedCount + mismatchCount);
        totals.put("matched_count", matchedCount);
        totals.put("mismatch_count", mismatchCount);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fromDate", effectiveFrom.toString());
        result.put("toDate", effectiveTo.toString());
        result.put("portfolioDate", portfolioDate.toString());
        result.put("totals", totals);
        result.put("rows", filteredRows);
        result.put("totalFilteredRows", totalFilteredCount);
        result.put("truncated", maxRows > 0 && totalFilteredCount > maxRows);
        result.put("rowLimit", maxRows);
        return result;
    }

    @SuppressWarnings("unchecked")
    public byte[] exportToExcel(LocalDate fromDate, LocalDate toDate, String filterMode, String search) {
        Map<String, Object> report = buildReconciliationData(fromDate, toDate, filterMode, search, 0);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) report.get("rows");
        Map<String, Object> totals = (Map<String, Object>) report.get("totals");

        // SXSSFWorkbook streams rows to disk in windows of 500 -> handles 500k+ rows in < 50MB RAM
        try (SXSSFWorkbook wb = new SXSSFWorkbook(500); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            wb.setCompressTempFiles(true);
            Sheet sheet = wb.createSheet("GL vs Portfolio Crosscheck");

            CellStyle headerStyle = wb.createCellStyle();
            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            DataFormat df = wb.createDataFormat();
            CellStyle numStyle = wb.createCellStyle();
            numStyle.setDataFormat(df.getFormat("#,##0.00"));

            CellStyle totalStyle = wb.createCellStyle();
            Font totalFont = wb.createFont();
            totalFont.setBold(true);
            totalStyle.setFont(totalFont);
            totalStyle.setDataFormat(df.getFormat("#,##0.00"));
            totalStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            totalStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            String[] headers = {
                    "Mobile Loan Number",
                    "LegacyAccountID",
                    "Opening Capital Outstanding",
                    "Opening Charges Arrears",
                    "Total Opening Balance",
                    "GL Movement",
                    "Closing Balance GL",
                    "Capital Outstanding (Portfolio)",
                    "Charges Arrears (Portfolio)",
                    "Capital O/S + Charges Arrears",
                    "Difference"
            };
            String[] keys = {
                    "mobile_loan_number",
                    "legacy_account_id",
                    "opening_capital",
                    "opening_charges",
                    "total_opening_balance",
                    "gl_movement",
                    "closing_balance_gl",
                    "portfolio_capital_os",
                    "portfolio_charges_arr",
                    "portfolio_total",
                    "difference"
            };

            Row hRow = sheet.createRow(0);
            for (int c = 0; c < headers.length; c++) {
                Cell cell = hRow.createCell(c);
                cell.setCellValue(headers[c]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(c, c < 2 ? 22 * 256 : 20 * 256);
            }

            int rIdx = 1;
            for (Map<String, Object> item : rows) {
                Row row = sheet.createRow(rIdx++);
                row.createCell(0).setCellValue(String.valueOf(item.getOrDefault(keys[0], "")));
                row.createCell(1).setCellValue(String.valueOf(item.getOrDefault(keys[1], "")));
                for (int c = 2; c < keys.length; c++) {
                    Cell cell = row.createCell(c);
                    BigDecimal val = (BigDecimal) item.getOrDefault(keys[c], BigDecimal.ZERO);
                    cell.setCellValue(val.doubleValue());
                    cell.setCellStyle(numStyle);
                }
            }

            Row tRow = sheet.createRow(rIdx);
            Cell lbl = tRow.createCell(0);
            lbl.setCellValue("TOTAL");
            lbl.setCellStyle(totalStyle);
            Cell blank = tRow.createCell(1);
            blank.setCellValue("");
            blank.setCellStyle(totalStyle);
            for (int c = 2; c < keys.length; c++) {
                Cell cell = tRow.createCell(c);
                BigDecimal val = (BigDecimal) totals.getOrDefault(keys[c], BigDecimal.ZERO);
                cell.setCellValue(val.doubleValue());
                cell.setCellStyle(totalStyle);
            }

            wb.write(baos);
            wb.dispose();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate Excel export: " + e.getMessage(), e);
        }
    }

    private static String normalizeHeader(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static String cleanAccountId(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        s = s.replaceAll("[^A-Za-z0-9]+$", "");
        return s;
    }

    private static BigDecimal parseDecimalStr(String raw) {
        if (raw == null) return BigDecimal.ZERO;
        String s = raw.replace(",", "").trim();
        if (s.isEmpty() || "-".equals(s)) return BigDecimal.ZERO;
        try {
            return new BigDecimal(s).setScale(2, RoundingMode.HALF_UP);
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    private static String colAt(String[] cols, int idx) {
        return (idx >= 0 && idx < cols.length && cols[idx] != null) ? cols[idx] : "";
    }

    private static String[] parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                inQuotes = !inQuotes;
            } else if (ch == ',' && !inQuotes) {
                out.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        out.add(cur.toString().trim());
        return out.toArray(new String[0]);
    }

    private static BigDecimal nz(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }

    private record OpeningRow(String accountNo, String legacyAccountId, BigDecimal openingCapital,
                              BigDecimal openingCharges, BigDecimal totalOpeningBalance) {}

    private record DailyMovementRow(LocalDate trxDate, String accountNo, BigDecimal totalDebit,
                                    BigDecimal totalCredit, BigDecimal netMovement, int rowCount) {}

    private record PortfolioRow(String accountNo, BigDecimal capitalOs, BigDecimal chargesArr) {}
}
