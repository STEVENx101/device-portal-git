package com.fintrex.deviceportal.service;

import jakarta.annotation.PostConstruct;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class PortfolioDpdAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(PortfolioDpdAnalysisService.class);

    private static final List<String> BUCKET_KEYS = List.of(
            "dpd_0", "dpd_1_30", "dpd_31_60", "dpd_61_90",
            "dpd_91_120", "dpd_121_150", "dpd_151_180", "dpd_181_above",
            "legal_amt", "writeoff_amt", "total_amt", "npl_pct", "collection_amt"
    );

    private static final long METADATA_CACHE_TTL_MS = 5 * 60_000L; // 5 minutes
    private final Object metadataCacheLock = new Object();
    private volatile Map<String, Object> metadataCache;
    private volatile long metadataCachedAt = 0L;

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;

    public PortfolioDpdAnalysisService(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
    }

    @PostConstruct
    public void ensureScreenRegistered() {
        try {
            Integer cnt = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM device_portal.screen WHERE path = '/portfolio-dpd-analysis'",
                    Integer.class);
            if (cnt != null && cnt == 0) {
                jdbc.update(
                        "INSERT INTO device_portal.screen (name, path, icon, group_name) VALUES (?, ?, ?, ?)",
                        "Portfolio DPD Analysis", "/portfolio-dpd-analysis", "fas fa-layer-group", "Reports");
                Integer screenId = jdbc.queryForObject(
                        "SELECT id FROM device_portal.screen WHERE path = '/portfolio-dpd-analysis' LIMIT 1",
                        Integer.class);
                if (screenId != null) {
                    jdbc.update(
                            "INSERT IGNORE INTO device_portal.user_type_screen (user_type_id, screen_id) VALUES (1, ?)",
                            screenId);
                }
                log.info("Registered '/portfolio-dpd-analysis' screen and granted access to Admin role.");
            }
        } catch (Exception e) {
            log.warn("Unable to auto-register '/portfolio-dpd-analysis' screen: {}", e.getMessage());
        }
    }

    public Map<String, Object> getMetadata() {
        long now = System.currentTimeMillis();
        Map<String, Object> cached = metadataCache;
        if (cached != null && (now - metadataCachedAt) < METADATA_CACHE_TTL_MS) {
            return cached;
        }

        synchronized (metadataCacheLock) {
            now = System.currentTimeMillis();
            if (metadataCache != null && (now - metadataCachedAt) < METADATA_CACHE_TTL_MS) {
                return metadataCache;
            }

            // Use GROUP BY on raw portfolio_date (no DATE_FORMAT in SQL) so MySQL can use a Loose Index Scan
            List<java.sql.Date> rawDates = jdbc.queryForList("""
                    SELECT portfolio_date
                    FROM cbs.portfolio
                    WHERE portfolio_date IS NOT NULL
                    GROUP BY portfolio_date
                    ORDER BY portfolio_date DESC
                    LIMIT 120
                    """, java.sql.Date.class);

            List<String> dates = new ArrayList<>(rawDates.size());
            for (java.sql.Date d : rawDates) {
                if (d != null) dates.add(d.toLocalDate().toString());
            }

            List<Map<String, Object>> products = jdbc.queryForList("""
                    SELECT product_name,
                           product_code,
                           CAST(code_val AS CHAR) AS code_val,
                           COALESCE(is_lending, 0) AS is_lending,
                           COALESCE(is_device, 0) AS is_device,
                           COALESCE(display_order, 9999) AS display_order
                    FROM cbs.product
                    WHERE COALESCE(is_active, 1) = 1
                      AND COALESCE(is_device, 0) = 1
                    ORDER BY COALESCE(display_order, 9999) ASC, product_name ASC
                    """);

            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("dates", dates);
            meta.put("latestDate", dates.isEmpty() ? null : dates.get(0));
            meta.put("products", products);

            metadataCache = Collections.unmodifiableMap(meta);
            metadataCachedAt = System.currentTimeMillis();
            return metadataCache;
        }
    }

    public Map<String, Object> getAnalysis(
            String asAtDate,
            String compareMode,
            String scope,
            List<String> productCodes,
            String generatedBy) {

        String resolvedDate = (asAtDate != null && !asAtDate.isBlank())
                ? asAtDate.trim()
                : jdbc.queryForObject(
                        "SELECT DATE_FORMAT(MAX(portfolio_date), '%Y-%m-%d') FROM cbs.portfolio WHERE portfolio_date IS NOT NULL",
                        String.class);

        if (resolvedDate == null || resolvedDate.isBlank()) {
            throw new IllegalStateException("No portfolio data found in cbs.portfolio.");
        }

        String normalizedCompare = compareMode != null ? compareMode.trim().toUpperCase(Locale.ROOT) : "NONE";
        String compareDate = resolveCompareDate(resolvedDate, normalizedCompare);

        // Single-pass query for both current & comparison dates (no CAST on l.product, no cbs.product join)
        List<String> datesToFetch = new ArrayList<>();
        datesToFetch.add(resolvedDate);
        if (compareDate != null && !compareDate.equals(resolvedDate)) {
            datesToFetch.add(compareDate);
        }
        Map<String, List<Map<String, Object>>> snapshotsByDate = fetchSnapshotsSinglePass(datesToFetch, productCodes);

        List<Map<String, Object>> currentRows = new ArrayList<>(snapshotsByDate.getOrDefault(resolvedDate, List.of()));
        Map<String, Object> currentTotals = computeTotals(currentRows);
        Map<String, BigDecimal> currentPctRow = computeBucketPercentages(currentTotals);

        Map<String, Map<String, Object>> prevByProduct = new LinkedHashMap<>();
        Map<String, Object> prevTotals = null;
        Map<String, Object> diffTotals = null;

        if (compareDate != null) {
            List<Map<String, Object>> prevRows = snapshotsByDate.getOrDefault(compareDate, List.of());
            for (Map<String, Object> pr : prevRows) {
                prevByProduct.put(String.valueOf(pr.get("product_code")), pr);
            }
            prevTotals = computeTotals(prevRows);
            diffTotals = computeDiff(currentTotals, prevTotals);

            // Include products present only in previous period so comparison stays complete
            Set<String> seenCodes = new HashSet<>();
            for (Map<String, Object> row : currentRows) {
                String code = String.valueOf(row.get("product_code"));
                seenCodes.add(code);
                Map<String, Object> prev = prevByProduct.getOrDefault(code, zeroRow(code, String.valueOf(row.get("product_name"))));
                row.put("prev", prev);
                row.put("diff", computeDiff(row, prev));
            }
            for (Map<String, Object> prev : prevRows) {
                String code = String.valueOf(prev.get("product_code"));
                if (!seenCodes.contains(code)) {
                    Map<String, Object> zeroCur = zeroRow(code, String.valueOf(prev.get("product_name")));
                    zeroCur.put("is_device", prev.get("is_device"));
                    zeroCur.put("prev", prev);
                    zeroCur.put("diff", computeDiff(zeroCur, prev));
                    currentRows.add(zeroCur);
                }
            }
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("asAtDate", resolvedDate);
        res.put("compareMode", normalizedCompare);
        res.put("compareDate", compareDate);
        res.put("scope", scope != null ? scope.toUpperCase(Locale.ROOT) : "ALL");
        res.put("generatedBy", generatedBy != null ? generatedBy : "system");
        res.put("rows", currentRows);
        res.put("totals", currentTotals);
        res.put("percentages", currentPctRow);
        res.put("prevTotals", prevTotals);
        res.put("diffTotals", diffTotals);
        return res;
    }

    private String resolveCompareDate(String currentDateStr, String compareMode) {
        if ("PREV_DAY".equals(compareMode)) {
            return jdbc.queryForObject("""
                    SELECT DATE_FORMAT(MAX(portfolio_date), '%Y-%m-%d')
                    FROM cbs.portfolio
                    WHERE portfolio_date < ?
                    """, String.class, currentDateStr);
        }
        if ("PREV_MONTH".equals(compareMode)) {
            LocalDate cur = LocalDate.parse(currentDateStr.substring(0, 10));
            LocalDate firstOfCurrentMonth = cur.withDayOfMonth(1);
            return jdbc.queryForObject("""
                    SELECT DATE_FORMAT(MAX(portfolio_date), '%Y-%m-%d')
                    FROM cbs.portfolio
                    WHERE portfolio_date < ?
                    """, String.class, firstOfCurrentMonth.toString());
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, List<Map<String, Object>>> fetchSnapshotsSinglePass(List<String> portfolioDates, List<String> productCodes) {
        Map<String, Object> meta = getMetadata();
        List<Map<String, Object>> deviceProducts = (List<Map<String, Object>>) meta.getOrDefault("products", List.of());

        Set<String> requestedCodes = new HashSet<>();
        if (productCodes != null) {
            for (String pc : productCodes) {
                if (pc != null && !pc.isBlank()) requestedCodes.add(pc.trim().toUpperCase(Locale.ROOT));
            }
        }

        // Map normalized numeric code_val -> product metadata, and collect exact l.product IN (...) strings
        Map<String, Map<String, Object>> productByNormVal = new LinkedHashMap<>();
        Set<String> sqlProductVals = new LinkedHashSet<>();
        for (Map<String, Object> p : deviceProducts) {
            String pCode = String.valueOf(p.get("product_code")).trim();
            if (!requestedCodes.isEmpty() && !requestedCodes.contains(pCode.toUpperCase(Locale.ROOT))) {
                continue;
            }
            String rawCodeVal = p.get("code_val") != null ? String.valueOf(p.get("code_val")).trim() : "";
            if (rawCodeVal.isEmpty()) continue;

            String normKey = normalizeCodeVal(rawCodeVal);
            productByNormVal.put(normKey, p);
            sqlProductVals.add(rawCodeVal);
            sqlProductVals.add(normKey);
            try {
                int num = Integer.parseInt(normKey);
                sqlProductVals.add(String.format("%03d", num));
            } catch (NumberFormatException ignored) {
            }
        }

        if (sqlProductVals.isEmpty() || portfolioDates.isEmpty()) {
            return Collections.emptyMap();
        }

        String sql = """
                SELECT
                    p.portfolio_date AS p_date,
                    l.product AS product_val,
                    COALESCE(SUM(CASE WHEN COALESCE(p.loan_status, '') NOT IN ('L', 'W') AND COALESCE(p.dpd, 0) <= 0 THEN COALESCE(p.exposure, 0) ELSE 0 END), 0) AS dpd_0,
                    COALESCE(SUM(CASE WHEN COALESCE(p.loan_status, '') NOT IN ('L', 'W') AND p.dpd BETWEEN 1 AND 30 THEN COALESCE(p.exposure, 0) ELSE 0 END), 0) AS dpd_1_30,
                    COALESCE(SUM(CASE WHEN COALESCE(p.loan_status, '') NOT IN ('L', 'W') AND p.dpd BETWEEN 31 AND 60 THEN COALESCE(p.exposure, 0) ELSE 0 END), 0) AS dpd_31_60,
                    COALESCE(SUM(CASE WHEN COALESCE(p.loan_status, '') NOT IN ('L', 'W') AND p.dpd BETWEEN 61 AND 90 THEN COALESCE(p.exposure, 0) ELSE 0 END), 0) AS dpd_61_90,
                    COALESCE(SUM(CASE WHEN COALESCE(p.loan_status, '') NOT IN ('L', 'W') AND p.dpd BETWEEN 91 AND 120 THEN COALESCE(p.exposure, 0) ELSE 0 END), 0) AS dpd_91_120,
                    COALESCE(SUM(CASE WHEN COALESCE(p.loan_status, '') NOT IN ('L', 'W') AND p.dpd BETWEEN 121 AND 150 THEN COALESCE(p.exposure, 0) ELSE 0 END), 0) AS dpd_121_150,
                    COALESCE(SUM(CASE WHEN COALESCE(p.loan_status, '') NOT IN ('L', 'W') AND p.dpd BETWEEN 151 AND 180 THEN COALESCE(p.exposure, 0) ELSE 0 END), 0) AS dpd_151_180,
                    COALESCE(SUM(CASE WHEN COALESCE(p.loan_status, '') NOT IN ('L', 'W') AND p.dpd >= 181 THEN COALESCE(p.exposure, 0) ELSE 0 END), 0) AS dpd_181_above,
                    COALESCE(SUM(CASE WHEN p.loan_status = 'L' THEN COALESCE(p.exposure, 0) ELSE 0 END), 0) AS legal_amt,
                    COALESCE(SUM(CASE WHEN p.loan_status = 'W' THEN COALESCE(p.exposure, 0) ELSE 0 END), 0) AS writeoff_amt,
                    COALESCE(SUM(CASE WHEN p.performing_status = 'Non-Performing' THEN COALESCE(p.exposure, 0) ELSE 0 END), 0) AS npl_amt,
                    COALESCE(SUM(COALESCE(p.current_month_collection, 0)), 0) AS collection_amt
                FROM cbs.portfolio p
                INNER JOIN cbs.loan l
                    ON p.account_no = l.account_no
                    AND p.series = l.account_series
                WHERE p.portfolio_date IN (:pDates)
                  AND l.product IN (:productVals)
                GROUP BY p.portfolio_date, l.product
                """;

        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("pDates", portfolioDates)
                .addValue("productVals", sqlProductVals);

        List<Map<String, Object>> raw = namedJdbc.queryForList(sql, params);

        // Merge by (date, normalized product_code) in case both '5' and '005' exist in cbs.loan
        Map<String, Map<String, Map<String, Object>>> merged = new LinkedHashMap<>();
        for (Map<String, Object> r : raw) {
            Object dtObj = r.get("p_date");
            String dtStr = (dtObj instanceof java.sql.Date sd)
                    ? sd.toLocalDate().toString()
                    : String.valueOf(dtObj).substring(0, 10);
            String prodVal = r.get("product_val") != null ? String.valueOf(r.get("product_val")).trim() : "";
            String normKey = normalizeCodeVal(prodVal);
            Map<String, Object> prodMeta = productByNormVal.get(normKey);

            String productCode = prodMeta != null ? String.valueOf(prodMeta.get("product_code")) : prodVal;
            String productName = prodMeta != null ? String.valueOf(prodMeta.get("product_name")) : ("Product " + prodVal);
            int displayOrder = prodMeta != null && prodMeta.get("display_order") instanceof Number n ? n.intValue() : 9999;

            Map<String, Map<String, Object>> byCode = merged.computeIfAbsent(dtStr, k -> new LinkedHashMap<>());
            Map<String, Object> acc = byCode.computeIfAbsent(productCode, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("product_code", productCode);
                m.put("product_name", productName);
                m.put("is_device", 1);
                m.put("display_order", displayOrder);
                m.put("dpd_0", BigDecimal.ZERO);
                m.put("dpd_1_30", BigDecimal.ZERO);
                m.put("dpd_31_60", BigDecimal.ZERO);
                m.put("dpd_61_90", BigDecimal.ZERO);
                m.put("dpd_91_120", BigDecimal.ZERO);
                m.put("dpd_121_150", BigDecimal.ZERO);
                m.put("dpd_151_180", BigDecimal.ZERO);
                m.put("dpd_181_above", BigDecimal.ZERO);
                m.put("legal_amt", BigDecimal.ZERO);
                m.put("writeoff_amt", BigDecimal.ZERO);
                m.put("npl_amt", BigDecimal.ZERO);
                m.put("collection_amt", BigDecimal.ZERO);
                return m;
            });

            for (String col : List.of("dpd_0", "dpd_1_30", "dpd_31_60", "dpd_61_90",
                    "dpd_91_120", "dpd_121_150", "dpd_151_180", "dpd_181_above",
                    "legal_amt", "writeoff_amt", "npl_amt", "collection_amt")) {
                acc.put(col, bd(acc.get(col)).add(bd(r.get(col))));
            }
        }

        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, Map<String, Object>>> entry : merged.entrySet()) {
            List<Map<String, Object>> rows = new ArrayList<>();
            for (Map<String, Object> acc : entry.getValue().values()) {
                BigDecimal total = bd(acc.get("dpd_0"))
                        .add(bd(acc.get("dpd_1_30")))
                        .add(bd(acc.get("dpd_31_60")))
                        .add(bd(acc.get("dpd_61_90")))
                        .add(bd(acc.get("dpd_91_120")))
                        .add(bd(acc.get("dpd_121_150")))
                        .add(bd(acc.get("dpd_151_180")))
                        .add(bd(acc.get("dpd_181_above")))
                        .add(bd(acc.get("legal_amt")))
                        .add(bd(acc.get("writeoff_amt")));
                BigDecimal nplAmt = bd(acc.get("npl_amt"));
                BigDecimal nplPct = total.compareTo(BigDecimal.ZERO) > 0
                        ? nplAmt.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                acc.put("total_amt", total);
                acc.put("npl_pct", nplPct);
                rows.add(acc);
            }
            rows.sort(Comparator
                    .comparingInt((Map<String, Object> m) -> m.get("display_order") instanceof Number n ? n.intValue() : 9999)
                    .thenComparing(m -> String.valueOf(m.get("product_name")), String.CASE_INSENSITIVE_ORDER));
            result.put(entry.getKey(), rows);
        }
        return result;
    }

    private static String normalizeCodeVal(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        try {
            return String.valueOf(Integer.parseInt(t));
        } catch (NumberFormatException e) {
            return t;
        }
    }

    private Map<String, Object> computeTotals(List<Map<String, Object>> rows) {
        BigDecimal d0 = BigDecimal.ZERO, d30 = BigDecimal.ZERO, d60 = BigDecimal.ZERO, d90 = BigDecimal.ZERO;
        BigDecimal d120 = BigDecimal.ZERO, d150 = BigDecimal.ZERO, d180 = BigDecimal.ZERO, d181 = BigDecimal.ZERO;
        BigDecimal legal = BigDecimal.ZERO, writeoff = BigDecimal.ZERO, total = BigDecimal.ZERO, nplAmt = BigDecimal.ZERO, collection = BigDecimal.ZERO;

        for (Map<String, Object> r : rows) {
            d0 = d0.add(bd(r.get("dpd_0")));
            d30 = d30.add(bd(r.get("dpd_1_30")));
            d60 = d60.add(bd(r.get("dpd_31_60")));
            d90 = d90.add(bd(r.get("dpd_61_90")));
            d120 = d120.add(bd(r.get("dpd_91_120")));
            d150 = d150.add(bd(r.get("dpd_121_150")));
            d180 = d180.add(bd(r.get("dpd_151_180")));
            d181 = d181.add(bd(r.get("dpd_181_above")));
            legal = legal.add(bd(r.get("legal_amt")));
            writeoff = writeoff.add(bd(r.get("writeoff_amt")));
            total = total.add(bd(r.get("total_amt")));
            nplAmt = nplAmt.add(bd(r.get("npl_amt")));
            collection = collection.add(bd(r.get("collection_amt")));
        }

        BigDecimal nplPct = total.compareTo(BigDecimal.ZERO) > 0
                ? nplAmt.multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        Map<String, Object> t = new LinkedHashMap<>();
        t.put("dpd_0", d0);
        t.put("dpd_1_30", d30);
        t.put("dpd_31_60", d60);
        t.put("dpd_61_90", d90);
        t.put("dpd_91_120", d120);
        t.put("dpd_121_150", d150);
        t.put("dpd_151_180", d180);
        t.put("dpd_181_above", d181);
        t.put("legal_amt", legal);
        t.put("writeoff_amt", writeoff);
        t.put("total_amt", total);
        t.put("npl_amt", nplAmt);
        t.put("npl_pct", nplPct);
        t.put("collection_amt", collection);
        return t;
    }

    private Map<String, BigDecimal> computeBucketPercentages(Map<String, Object> totals) {
        BigDecimal grand = bd(totals.get("total_amt"));
        Map<String, BigDecimal> pct = new LinkedHashMap<>();
        for (String key : List.of("dpd_0", "dpd_1_30", "dpd_31_60", "dpd_61_90",
                "dpd_91_120", "dpd_121_150", "dpd_151_180", "dpd_181_above", "legal_amt", "writeoff_amt")) {
            BigDecimal val = bd(totals.get(key));
            BigDecimal p = grand.compareTo(BigDecimal.ZERO) > 0
                    ? val.multiply(BigDecimal.valueOf(100)).divide(grand, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            pct.put(key, p);
        }
        pct.put("total_amt", grand.compareTo(BigDecimal.ZERO) > 0
                ? BigDecimal.valueOf(100).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        return pct;
    }

    private Map<String, Object> computeDiff(Map<String, Object> cur, Map<String, Object> prev) {
        Map<String, Object> diff = new LinkedHashMap<>();
        for (String key : BUCKET_KEYS) {
            diff.put(key, bd(cur.get(key)).subtract(bd(prev.get(key))));
        }
        return diff;
    }

    private Map<String, Object> zeroRow(String code, String name) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("product_code", code);
        r.put("product_name", name);
        for (String key : BUCKET_KEYS) {
            r.put(key, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }
        r.put("npl_amt", BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        return r;
    }

    @SuppressWarnings("unchecked")
    public byte[] exportExcel(
            String asAtDate,
            String compareMode,
            String scope,
            List<String> productCodes,
            String generatedBy) throws IOException {

        Map<String, Object> data = getAnalysis(asAtDate, compareMode, scope, productCodes, generatedBy);
        List<Map<String, Object>> rows = (List<Map<String, Object>>) data.get("rows");
        Map<String, Object> totals = (Map<String, Object>) data.get("totals");
        Map<String, BigDecimal> pcts = (Map<String, BigDecimal>) data.get("percentages");
        Map<String, Object> prevTotals = (Map<String, Object>) data.get("prevTotals");
        Map<String, Object> diffTotals = (Map<String, Object>) data.get("diffTotals");
        String compareDate = (String) data.get("compareDate");

        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet("Portfolio DPD Analysis");

            Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 13);
            CellStyle titleStyle = wb.createCellStyle();
            titleStyle.setFont(titleFont);
            titleStyle.setAlignment(HorizontalAlignment.CENTER);

            Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            CellStyle headerStyle = wb.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            DataFormat df = wb.createDataFormat();
            CellStyle numStyle = wb.createCellStyle();
            numStyle.setDataFormat(df.getFormat("#,##0.00"));
            numStyle.setAlignment(HorizontalAlignment.RIGHT);

            CellStyle pctStyle = wb.createCellStyle();
            pctStyle.setDataFormat(df.getFormat("0.00\"%\""));
            pctStyle.setAlignment(HorizontalAlignment.RIGHT);

            Font boldFont = wb.createFont();
            boldFont.setBold(true);
            CellStyle totalLabelStyle = wb.createCellStyle();
            totalLabelStyle.setFont(boldFont);
            totalLabelStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            totalLabelStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            CellStyle totalNumStyle = wb.createCellStyle();
            totalNumStyle.cloneStyleFrom(numStyle);
            totalNumStyle.setFont(boldFont);
            totalNumStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            totalNumStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            CellStyle totalPctStyle = wb.createCellStyle();
            totalPctStyle.cloneStyleFrom(pctStyle);
            totalPctStyle.setFont(boldFont);
            totalPctStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            totalPctStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            int rIdx = 0;
            Row r0 = sheet.createRow(rIdx++);
            Cell c0 = r0.createCell(0);
            c0.setCellValue("Fintrex Finance PLC — Portfolio DPD Analysis (As at " + data.get("asAtDate") + ")"
                    + (compareDate != null ? " vs " + compareDate : ""));
            c0.setCellStyle(titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 13));
            rIdx++;

            String[] headers = {"Product", "0", "1-30", "31-60", "61-90", "91-120", "121-150", "151-180",
                    "181&Above", "LEGAL", "Write-Off", "Total", "NPL%", "Collection"};
            Row hRow = sheet.createRow(rIdx++);
            for (int i = 0; i < headers.length; i++) {
                Cell hc = hRow.createCell(i);
                hc.setCellValue(headers[i]);
                hc.setCellStyle(headerStyle);
            }

            for (Map<String, Object> row : rows) {
                rIdx = writeDataRow(sheet, rIdx, String.valueOf(row.get("product_name")), row, null, numStyle, pctStyle);
                if (compareDate != null && row.get("prev") instanceof Map<?, ?> prevMap && row.get("diff") instanceof Map<?, ?> diffMap) {
                    rIdx = writeDataRow(sheet, rIdx, "   ↳ Prev (" + compareDate + ")", (Map<String, Object>) prevMap, null, numStyle, pctStyle);
                    rIdx = writeDataRow(sheet, rIdx, "   ↳ Variance (Δ)", (Map<String, Object>) diffMap, null, numStyle, pctStyle);
                }
            }

            rIdx = writeDataRow(sheet, rIdx, "Sub Total", totals, totalLabelStyle, totalNumStyle, totalPctStyle);
            if (compareDate != null && prevTotals != null && diffTotals != null) {
                rIdx = writeDataRow(sheet, rIdx, "Prev Sub Total (" + compareDate + ")", prevTotals, totalLabelStyle, totalNumStyle, totalPctStyle);
                rIdx = writeDataRow(sheet, rIdx, "Sub Total Variance (Δ)", diffTotals, totalLabelStyle, totalNumStyle, totalPctStyle);
            }

            // Percentage row
            Row pRow = sheet.createRow(rIdx++);
            pRow.createCell(0).setCellValue("%");
            String[] pctCols = {"dpd_0", "dpd_1_30", "dpd_31_60", "dpd_61_90", "dpd_91_120",
                    "dpd_121_150", "dpd_151_180", "dpd_181_above", "legal_amt", "writeoff_amt", "total_amt"};
            for (int i = 0; i < pctCols.length; i++) {
                Cell cell = pRow.createCell(i + 1);
                cell.setCellValue(pcts.getOrDefault(pctCols[i], BigDecimal.ZERO).doubleValue());
                cell.setCellStyle(pctStyle);
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }
            wb.write(baos);
            return baos.toByteArray();
        }
    }

    private int writeDataRow(Sheet sheet, int rIdx, String label, Map<String, Object> row,
                             CellStyle labelStyle, CellStyle numStyle, CellStyle pctStyle) {
        Row r = sheet.createRow(rIdx);
        Cell lc = r.createCell(0);
        lc.setCellValue(label);
        if (labelStyle != null) lc.setCellStyle(labelStyle);

        for (int i = 0; i < BUCKET_KEYS.size(); i++) {
            String key = BUCKET_KEYS.get(i);
            Cell c = r.createCell(i + 1);
            c.setCellValue(bd(row.get(key)).doubleValue());
            c.setCellStyle("npl_pct".equals(key) ? pctStyle : numStyle);
        }
        return rIdx + 1;
    }

    private static BigDecimal bd(Object val) {
        if (val == null) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (val instanceof BigDecimal b) return b.setScale(2, RoundingMode.HALF_UP);
        try {
            return new BigDecimal(String.valueOf(val)).setScale(2, RoundingMode.HALF_UP);
        } catch (Exception e) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
    }
}
