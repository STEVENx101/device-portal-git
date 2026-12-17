# Fintrex Device & CBS Portal — Software Engineering System Documentation

> **Document Purpose:** Living technical specification, architecture reference, SQL query catalog, database schema inventory, and engineering changelog for the **Fintrex Device & CBS Portal** (`device-portal-git`).  
> **Maintained By:** Software Engineering  
> **Last Updated:** 2026-12-16  

---

## 1. System Overview & Tech Stack

| Layer | Technology |
|---|---|
| **Backend Framework** | Spring Boot 4.1.0 (WAR packaging), Java 17 |
| **Web / View Layer** | JSP + JSPF (`navbar.jspf`, `topbar.jspf`), Bootstrap 5, jQuery, DataTables, Choices.js |
| **Primary Database** | MySQL 8 (`device_portal`, `cbs`, `hris_new` schemas) via `JdbcTemplate` / `NamedParameterJdbcTemplate` |
| **Secondary Read-Only DB** | MySQL 8 (`fintrex_live_app_backend` on `10.16.2.178:3306`) via isolated HikariCP component |
| **Document / Excel Engine** | Apache POI 5.2.5 (`XWPF`, SAX `XSSFReader`, streaming `SXSSFWorkbook`), iText 7.2.5 (`kernel`, `layout`, `io`) |
| **Authentication** | PROD: Enterprise SSO (`https://auth.fintrexfinance.com:2083`) · UAT: Active Directory LDAP (`ldap://ad1.fintrex.lk:389`) |
| **Deployment** | Apache Tomcat WAR (`portal.war` for PROD via GitHub Runner · `portal-uat.war` via `-Puat`) |

---

## 2. Environments, Authentication & Security Architecture

### 2.1 Multi-Environment Build (`PROD` vs `UAT`)
- **Configuration files:**
  - `src/main/resources/application.yml` — shared defaults (`spring.profiles.active: ${SPRING_PROFILES_ACTIVE:@app.active.profile@}`, `max-file-size: 200MB`, `app.env: PROD`, `app.auth.mode: sso`).
  - `src/main/resources/application-dev.yml` — PROD DB (`intdb.fintrex.lk:3306/device_portal`), live Mobile App read-only DB, Tomcat letters dir (`${catalina.base:.}/letters`).
  - `src/main/resources/application-uat.yml` — UAT DB (`intdb.fintrex.test:3306/device_portal`), `app.env: UAT`, `app.auth.mode: ad`, AD LDAP (`ldap://ad1.fintrex.lk:389` / `fintrexfinance.com`), and DataCultr/Knox device lock-unlock APIs safely disabled.
- **Maven Profiles (`pom.xml`):**
  - **PROD (Default / GitHub Runner):** `mvn clean package` → builds `target/portal.war` (`dev` profile, SSO login).
  - **UAT:** `mvn clean package -Puat -DskipTests` → builds `target/portal-uat.war` (`uat` profile baked in, AD login + amber `UAT` visual badges in `login.jsp` & `navbar.jspf`).
- **Environment Exposure:** `EnvironmentContextInitializer.java` sets `isUatEnv`, `appEnv`, and `authMode` on `ServletContext` at startup for all JSP views.

### 2.2 Authentication & Logout
- **PROD SSO (`AuthController.java`):** `POST /api/login-callback` resolves user by email or username prefix from `device_portal.user`, loads `permittedScreens`, and establishes session. Logout runs a 5-step cleanup (`sessionStorage.clear()`, cookie clearing, `GET /api/logout` expiring `JSESSIONID`, and SSO server logout).
- **UAT Active Directory (`ActiveDirectoryAuthenticator.java`):** Performs a fresh non-pooled JNDI LDAP simple bind (`<username>@fintrexfinance.com`) with 5s connect/read timeouts, rejecting empty passwords (preventing anonymous LDAP binds) and clearing credentials in `finally`.

### 2.3 API & Screen RBAC (`SecurityInterceptor.java`)
- Validates every page route against `device_portal.screen` and `device_portal.user_type_screen` (fail-closed).
- Maps API prefixes in `API_SCREEN_MAP` using **path-segment boundary matching** (`path.equals(prefix) || path.startsWith(prefix + "/")`) and **longest-prefix selection**, preventing prefix collisions (e.g. `/api/facility-letters` vs `/api/facility`, `/api/payments/approve` vs `/api/payments`).

---

## 3. Module 1 — Facility Letters Generation & Reprint Engine

**Route:** `/facility-letters`  
**Core Files:** `FacilityLetterController.java`, `FacilityLetterService.java`, `LetterDocumentEngine.java`, `NumberToWordsConverter.java`, `facility-letters.jsp`

### 3.1 Architecture & Workflow
1. **Template Sync:** 25 bundled `.docx` templates in `src/main/resources/letters/` are synced on startup (`@PostConstruct`) to Tomcat's `${catalina.base}/letters` (`letters.templates-dir`).
2. **Document Engine (`LetterDocumentEngine.java`):** Pure-Java Apache POI + iText 7 renderer supporting 3 modes:
   - `Full_Document`: Full template text, borders, images, and replaced values.
   - `Doc_Format`: Static template layout with blank placeholder spaces (optional agreement).
   - `Pre_Printed_Document`: Values only at exact coordinates (static text, borders, and images hidden) for pre-printed stationery.
   - Includes **split-run normalization** (`consolidateSplitPlaceholderRuns`) to merge Word XML runs split mid-token (e.g. `cFull` + `Name`) and replaces longest placeholder keys first.
3. **Reprint Audit Log (`device_portal.letter_print_log`):** Saves full letter metadata + exact `placeholders_json` snapshot on every generation. Clicking **View / PDF / DOCX** on `/api/facility-letters/logs/{id}/reprint` re-renders the exact historical snapshot and increments `reprint_count`.

### 3.2 REST Endpoints (`/api/facility-letters`)
| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/templates` | Active templates from `device_portal.letter_template` |
| `GET` | `/products?q=` | Active lending products (`cbs.product` where `is_lending = 1`) |
| `GET` | `/leases?productId=&q=` | Live loans from `cbs.loan` joined with `cbs.client` |
| `POST` | `/generate` | Generates PDF/DOCX, writes `letter_print_log` snapshot, streams file |
| `GET` | `/logs?q=` | Searchable log of last 100 generated letters with full details |
| `GET` | `/logs/{id}/reprint?format=PDF\|DOCX&inline=true\|false` | Reprints exact saved letter & updates reprint audit fields |

### 3.3 SQL Queries Used

#### A. Lending Products Dropdown (`searchProducts`)
```sql
SELECT CAST(pr.code_val AS CHAR) AS `value`,
       pr.product_name AS `text`
FROM cbs.product pr
WHERE pr.is_lending = 1
  AND COALESCE(pr.is_active, 1) = 1
  AND (:q = '' OR pr.product_name LIKE :qLike OR pr.product_code LIKE :qLike)
ORDER BY COALESCE(pr.display_order, 9999) ASC, pr.product_name ASC
LIMIT 200;
```

#### B. Agreement / Loan Search (`searchLeases`)
```sql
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
LIMIT 150;
```

#### C. Main Letter Placeholder Data Fetch (`loadLeasePlaceholders`)
```sql
SELECT
    l.account_no, l.legacy_account_no, l.application_no, l.product,
    l.start_date, l.maturity_date, l.disbursed_date,
    l.loan_amount, l.rate, l.period, l.rental, l.due_day, l.security,
    pr.code_val AS product_code_val, pr.product_name,
    cust.full_name AS customer_full_name, cust.short_name AS customer_short_name,
    cust.id_no AS customer_nic, cust.address AS customer_address,
    g1.full_name AS guarantor1_name, g1.id_no AS guarantor1_nic, g1.address AS guarantor1_address,
    g2.full_name AS guarantor2_name, g2.id_no AS guarantor2_nic, g2.address AS guarantor2_address,
    g3.full_name AS guarantor3_name, g3.id_no AS guarantor3_nic, g3.address AS guarantor3_address,
    ins.insurance_company, ins.insurance_policy_no,
    oth.registration_no, oth.chassis_no, oth.engine_no,
    oth.asset_make, oth.asset_model, oth.make_model, oth.yom,
    oth.vendor_name, oth.vendor_nic, oth.vendor_address,
    oth.total_upfront_charges, oth.payment_schedule_text,
    co.short_name AS co_borrower_short_name, co.full_name AS co_borrower_full_name,
    co.id_no AS co_borrower_nic, co.address AS co_borrower_address
FROM cbs.loan l
LEFT JOIN cbs.product pr          ON CAST(l.product AS UNSIGNED) = pr.code_val
LEFT JOIN cbs.client cust         ON cust.client_code = l.client
LEFT JOIN cbs.client g1           ON g1.client_code = l.guarantor1
LEFT JOIN cbs.client g2           ON g2.client_code = l.guarantor2
LEFT JOIN cbs.client g3           ON g3.client_code = l.guarantor3
LEFT JOIN cbs.leasing_insurance ins ON ins.account_no = l.account_no
LEFT JOIN cbs.leasing_details oth   ON oth.account_no = l.account_no
LEFT JOIN cbs.client co           ON co.client_code = oth.co_borrower_client_code
WHERE l.account_no = :acct OR l.legacy_account_no = :acct
LIMIT 1;
```

#### D. Collateral Backfill Utility Query (`cbs.account_collateral` → `cbs.leasing_details`)
```sql
INSERT INTO cbs.leasing_details (
    account_no, registration_no, chassis_no, engine_no, asset_make, asset_model, make_model
)
SELECT
    TRIM(c.account_no),
    NULLIF(TRIM(c.registration_no), ''),
    NULLIF(TRIM(c.chassis_no), ''),
    NULLIF(TRIM(c.engine_no), ''),
    NULLIF(TRIM(c.make), ''),
    NULLIF(TRIM(c.model), ''),
    NULLIF(TRIM(CONCAT_WS(' ', NULLIF(TRIM(c.make), ''), NULLIF(TRIM(c.model), ''))), '')
FROM cbs.account_collateral c
WHERE c.account_no IS NOT NULL AND TRIM(c.account_no) <> ''
ON DUPLICATE KEY UPDATE
    registration_no = COALESCE(VALUES(registration_no), cbs.leasing_details.registration_no),
    chassis_no      = COALESCE(VALUES(chassis_no), cbs.leasing_details.chassis_no),
    engine_no       = COALESCE(VALUES(engine_no), cbs.leasing_details.engine_no),
    asset_make      = COALESCE(VALUES(asset_make), cbs.leasing_details.asset_make),
    asset_model     = COALESCE(VALUES(asset_model), cbs.leasing_details.asset_model),
    make_model      = COALESCE(VALUES(make_model), cbs.leasing_details.make_model);
```

### 3.4 Key Placeholder Mapping Rules (49 Tokens Total)
- **Customer & Co-Borrower Address Lines:** `cbs.client.address` is automatically split on `,` into `jansm` / `Dgadr2` / `Ghafg3` (and `coAdrs` / `vbhyu` / `tyhjk` for co-borrower).
- **NIC Padding:** `nicNo` and `nnia` are right-padded to 13 characters (`padRight13`).
- **Amounts & Rates in Words:** `amountInWord` and `leaseRate` are generated via `NumberToWordsConverter`.
- **Due Day:** Derived from `cbs.loan.due_day` (fallback: day-of-month of `start_date`) with ordinal suffix (`1st`, `15th`, `23rd`) into `dueDate` and `dfg`.
- **RMV Rule:** `regNo` uses `registration_no` strictly for `RMV No Objection Letter`; other templates fall back to `chassis_no` → `cbs.loan.security`.

---

## 4. Module 2 — GL vs Portfolio Crosscheck (Reconciliation)

**Route:** `/gl-reconciliation`  
**Core Files:** `GlReconciliationController.java`, `GlReconciliationService.java`, `gl-reconciliation.jsp`

### 4.1 High-Scale Engineering Design
- **428k+ Row Opening Balance Import:** Uses asynchronous **Apache POI SAX streaming** (`OPCPackage` + `XSSFReader` + `XSSFSheetXMLHandler`) and `.csv` streaming (< 50 MB RAM) flushing in **1,000-row multi-row `INSERT ... ON DUPLICATE KEY UPDATE`** batches, with live progress polling (`/upload-status`).
- **80M+ Row Unindexed GL Statement Sync:** Runs a **single-pass asynchronous background SQL scan** of `cbs.account_statement` (avoiding repeated full scans), parses varchar `trx_date` (`'Jun  1 2026'`), extracts `account_no` after `'AccountID -'`, and stores daily per-account totals into indexed `device_portal.gl_daily_movement`.
- **Reconciliation Formula (11 Output Columns):**
  - `Total Opening Balance` = `Opening Capital Outstanding + Opening Charges Arrears`
  - `GL Movement` = `SUM(debit - credit)` from `From Date` (`2026-06-01`) to `To Date`
  - `Closing Balance GL` = `Total Opening Balance + GL Movement`
  - `Portfolio Total` = `future_capital + Charges` (latest `portfolio_date <= To Date`)
  - `Difference` = `Closing Balance GL − Portfolio Total`
- **UI & Streaming Export:** Defaults to **Mismatches Only (`|Difference| >= 0.01`)**, displays 5 KPI cards across 100% of accounts, caps browser table to 2,000 rows for responsiveness, and exports all 400k+ rows via **`SXSSFWorkbook(500)`** with a Grand Total footer row.

### 4.2 REST Endpoints (`/api/gl-reconciliation`)
| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/meta` | Opening balance stats, GL sync range, latest `portfolio_date` |
| `POST` | `/upload-opening` | Async streaming upload of `.xlsx`/`.xls`/`.csv` Opening Balance |
| `GET` | `/upload-status` | Live row count & status during Opening Balance import |
| `POST` | `/sync-gl` | Triggers single-pass async GL sync from `cbs.account_statement` |
| `GET` | `/sync-status` | Live sync status from `device_portal.gl_sync_log` |
| `POST` | `/report` | Full outer merge across all 3 datasets + KPI totals |
| `GET` | `/download` | Streaming `SXSSFWorkbook` `.xlsx` export of all 11 columns + TOTAL row |

### 4.3 SQL Queries Used

#### A. Single-Pass GL Sync (`startGlSync`)
```sql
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
GROUP BY t.parsed_date, t.account_no;
```

#### B. Crosscheck Report Queries (`buildReconciliationData`)
```sql
-- 1. Opening Balances
SELECT account_no, legacy_account_id, opening_capital, opening_charges, total_opening_balance
FROM device_portal.gl_reconcile_opening;

-- 2. Net GL Movement for Selected Date Range
SELECT account_no, SUM(net_movement) AS gl_movement
FROM device_portal.gl_daily_movement
WHERE trx_date >= ? AND trx_date <= ?
GROUP BY account_no;

-- 3. Portfolio As-At Latest portfolio_date <= To Date
SELECT account_no,
       SUM(COALESCE(future_capital, 0)) AS capital_os,
       SUM(COALESCE(Charges, 0)) AS charges_arr
FROM cbs.portfolio
WHERE portfolio_date = ?
GROUP BY account_no;
```

---

## 5. Module 3 — Mobile App Live Dashboard

**Route:** `/mobile-app-dashboard`  
**Core Files:** `MobileAppDataSourceConfig.java`, `MobileAppDashboardService.java`, `MobileAppDashboardController.java`, `mobile-app-dashboard.jsp`

### 5.1 Architecture Notes
- Connects read-only to `fintrex_live_app_backend` (`10.16.2.178:3306`) using an isolated HikariCP `@Component` (`MobileAppDataSourceConfig`) — intentionally **not** exposed as a Spring `@Bean DataSource`/`NamedParameterJdbcTemplate` so Spring Boot's primary CBS `NamedParameterJdbcTemplate` never backs off.
- Baseline filter: records `>= 2026-06-01`, with From/To date range picker and `vs Prev Day / vs Prev Month` comparison.

### 5.2 Key SQL Queries (`fintrex_live_app_backend`)
- **App Downloads / Initiated:** `COUNT(*)` from `user_device` (`DATE(created_date_time) BETWEEN :fromDate AND :toDate`).
- **Active Customers & Non-Fintrex Users:** `app_user` (`status = 'ACTIVE'`, `valid_fintrex_user = b'0'`).
- **Savings Accounts Opened:** `user_bank_account uba JOIN app_user au ON au.nic = uba.nic WHERE uba.type = 'OWN' AND au.is_ekyc_verified = 1`.
- **eKYC Submission Status:** `ekyccustomer_profile` grouped by `submission_status IN ('APPROVED', 'PENDING', 'REJECTED')`.
- **Successful Transactions, 14-Day Trend & CEFT Revenue (LKR 25 × 4 codes):** `` `transaction` `` where `UPPER(status) = 'SUCCESS'`.

---

## 6. Module 4 — Loan Debits Exception Report

**Route:** `/loan-debits-exception`  
**Core Files:** `CbsReportService.java`, `CbsReportController.java`, `loan-debits-exception.jsp`

### 6.1 Purpose & Exact SQL Query
Identifies duplicate monthly debits in `cbs.loan_debits` (same `account_no`, same `narration`, same `YYYY-MM` month with `COUNT(*) > 1`), with Month / Date Range / Narration / Account filters and Excel export:

```sql
SELECT d.tran_id, d.account_no, d.legacy_account, d.`date` AS trx_date,
       d.amount, COALESCE(d.narration, '') AS narration,
       COALESCE(d.sms_sent, '') AS sms_sent, dup.dup_count
FROM cbs.loan_debits d
INNER JOIN (
    SELECT account_no, COALESCE(narration, '') AS narration_key,
           DATE_FORMAT(`date`, '%Y-%m') AS debit_month, COUNT(*) AS dup_count
    FROM cbs.loan_debits
    GROUP BY account_no, COALESCE(narration, ''), DATE_FORMAT(`date`, '%Y-%m')
    HAVING COUNT(*) > 1
) dup
  ON d.account_no = dup.account_no
 AND COALESCE(d.narration, '') = dup.narration_key
 AND DATE_FORMAT(d.`date`, '%Y-%m') = dup.debit_month
ORDER BY dup.debit_month DESC, d.account_no ASC, d.narration ASC, d.`date` ASC, d.tran_id ASC;
```

---

## 7. Database Schema Inventory (Owned / Managed Tables)

| Schema.Table | Primary Key | Purpose |
|---|---|---|
| `device_portal.letter_template` | `id` | 25 seeded `.docx` facility letter templates & font sizes |
| `device_portal.letter_print_log` | `id` | Full audit log + `placeholders_json` snapshot + reprint counters |
| `cbs.leasing_insurance` | `account_no` | Linked to `cbs.loan.account_no` (`insurance_company`, `insurance_policy_no`) |
| `cbs.leasing_details` | `account_no` | Linked to `cbs.loan.account_no` (`co_borrower_client_code` → `cbs.client`, vehicle fields, vendor fields, upfront charges, schedule) |
| `device_portal.gl_reconcile_opening` | `account_no` | Uploaded Opening Balance Excel/CSV (428k+ accounts) |
| `device_portal.gl_daily_movement` | `(trx_date, account_no)` | Pre-aggregated daily GL `SUM(debit - credit)` from 80M-row `cbs.account_statement` |
| `device_portal.gl_sync_log` | `id` | Execution history & status of single-pass GL sync jobs |

---

## 8. Engineering Changelog (KPI Deliverable Log)

| Date | Commit | Deliverable / Change |
|---|---|---|
| 2026-12 | `2f2e07b`..`cce948b` | Built **Loan Debits Exception Report** (`/loan-debits-exception`) with duplicate monthly debit query & Excel export |
| 2026-12 | `4f81bad` | Built **Mobile App Live Dashboard** (`/mobile-app-dashboard`) with read-only HikariCP DS, 8 KPI cards, eKYC status & CEFT revenue |
| 2026-12 | `f04e974` | Implemented 5-step SSO/session **Logout Fix** (`/api/logout` + `JSESSIONID` expiration) |
| 2026-12 | `2778c79` | Fixed `SecurityInterceptor` API prefix-collision vulnerability using segment-boundary + longest-prefix matching |
| 2026-12 | `5574ea8`..`3115bb2` | Built **GL vs Portfolio Crosscheck** (`/gl-reconciliation`) with 428k-row SAX streaming Excel/CSV upload, 80M-row single-pass GL sync, `SXSSFWorkbook` export & compact 1-screen UI |
| 2026-12 | `fa4cfa4`..`51a14f7` | Built & normalized **Facility Letters** (`/facility-letters`) using live `cbs.loan` (`is_lending = 1`), `cbs.client`, `cbs.leasing_details`, `cbs.leasing_insurance`, pure-Java POI/iText 7 engine & full reprint log |
| 2026-12 | *(UAT Build)* | Added **UAT Environment Profile** (`application-uat.yml`, Maven `-Puat` → `portal-uat.war`), Active Directory LDAP auth, externalized PROD API URLs, and UAT visual badges |
| 2026-12-17 | *(Pending push)* | Upgraded `LetterDocumentEngine` for exact DOCX layout fidelity (page size, margins, paragraph spacing/indents, tabs/breaks, exact table grid widths, per-edge border `none`/`nil` detection, `gridSpan`/`vMerge`, and optional LibreOffice `soffice` native PDF conversion) |
