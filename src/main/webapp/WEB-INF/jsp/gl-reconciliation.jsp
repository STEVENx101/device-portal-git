<%@page contentType="text/html" pageEncoding="UTF-8"%>
<!DOCTYPE html>
<html lang="en-US" dir="ltr">

    <head>
        <meta charset="utf-8">
        <meta http-equiv="X-UA-Compatible" content="IE=edge">
        <meta name="viewport" content="width=device-width, initial-scale=1">

        <title>Fintrex | GL vs Portfolio Crosscheck</title>

        <link rel="apple-touch-icon" sizes="180x180" href="${pageContext.request.contextPath}/assets/img/favicons/apple-touch-icon.png">
        <link rel="icon" type="image/png" sizes="32x32" href="${pageContext.request.contextPath}/assets/img/favicons/favicon-32x32.png">
        <link rel="icon" type="image/png" sizes="16x16" href="${pageContext.request.contextPath}/assets/img/favicons/favicon-16x16.png">
        <link rel="shortcut icon" type="image/x-icon" href="${pageContext.request.contextPath}/assets/img/favicons/favicon.ico">
        <meta name="theme-color" content="#ffffff">
        <script src="${pageContext.request.contextPath}/assets/js/config.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/simplebar/simplebar.min.js"></script>

        <link rel="preconnect" href="https://fonts.gstatic.com/">
        <link href="https://fonts.googleapis.com/css?family=Open+Sans:300,400,500,600,700%7cPoppins:300,400,500,600,700,800,900&amp;display=swap" rel="stylesheet">
        <link href="${pageContext.request.contextPath}/vendors/simplebar/simplebar.min.css" rel="stylesheet">
        <link href="${pageContext.request.contextPath}/assets/css/theme-rtl.min.css" rel="stylesheet" id="style-rtl">
        <link href="${pageContext.request.contextPath}/assets/css/theme.min.css" rel="stylesheet" id="style-default">
        <link href="${pageContext.request.contextPath}/assets/css/user-rtl.min.css" rel="stylesheet" id="user-style-rtl">
        <link href="${pageContext.request.contextPath}/assets/css/user.min.css" rel="stylesheet" id="user-style-default">
        <link href="${pageContext.request.contextPath}/vendors/datatables.net-bs5/dataTables.bootstrap5.min.css" rel="stylesheet">

        <script>
            var linkRTL = document.getElementById('style-rtl');
            var userLinkRTL = document.getElementById('user-style-rtl');
            linkRTL.setAttribute('disabled', true);
            userLinkRTL.setAttribute('disabled', true);
        </script>

        <style>
            .btn-primary {
                background: linear-gradient(135deg, #6366f1 0%, #a855f7 100%) !important;
                border: none !important;
                box-shadow: 0 4px 12px rgba(99, 102, 241, 0.2) !important;
                color: #ffffff !important;
            }
            .btn-primary:hover, .btn-primary:focus, .btn-primary:active {
                background: linear-gradient(135deg, #4f46e5 0%, #9333ea 100%) !important;
                color: #ffffff !important;
            }
            .btn-success {
                background: linear-gradient(135deg, #10b981 0%, #059669 100%) !important;
                border: none !important;
                box-shadow: 0 4px 12px rgba(16, 185, 129, 0.2) !important;
                color: #ffffff !important;
            }
            .text-primary { color: #6366f1 !important; }
            .kpi-card {
                border-radius: 14px !important;
                border: 1px solid #e2e8f0 !important;
                padding: 12px 14px;
                background: #ffffff;
                height: 100%;
            }
            .kpi-label {
                font-size: 0.72rem;
                text-transform: uppercase;
                letter-spacing: 0.05em;
                color: #64748b;
                font-weight: 700;
            }
            .kpi-value {
                font-size: 1.15rem;
                font-weight: 800;
                color: #0f172a;
                margin-top: 2px;
                font-variant-numeric: tabular-nums;
            }
            .kpi-sub {
                font-size: 0.72rem;
                color: #64748b;
                margin-top: 2px;
            }
            .diff-ok { color: #059669 !important; font-weight: 700; }
            .diff-bad { color: #dc2626 !important; font-weight: 700; }
            .status-pill {
                font-size: 0.74rem;
                padding: 4px 10px;
                border-radius: 999px;
                font-weight: 600;
            }
            #tableGlRecon {
                width: 100% !important;
                table-layout: auto;
            }
            #tableGlRecon thead th {
                white-space: normal !important;
                line-height: 1.2 !important;
                font-size: 0.67rem !important;
                letter-spacing: 0.02em !important;
                padding: 6px 14px 6px 5px !important;
                vertical-align: middle !important;
            }
            #tableGlRecon tbody td {
                padding: 5px 5px !important;
                font-size: 0.74rem !important;
                white-space: nowrap;
                font-variant-numeric: tabular-nums;
            }
            #tableGlRecon tfoot th {
                background-color: #f1f5f9 !important;
                font-weight: 800 !important;
                border-top: 2px solid #cbd5e1 !important;
                font-size: 0.73rem !important;
                padding: 6px 5px !important;
                white-space: nowrap;
                font-variant-numeric: tabular-nums;
            }
        </style>
    </head>

    <body>
        <main class="main" id="top">
            <div class="container" data-layout="container">
                <script>
                    var container = document.querySelector('[data-layout]');
                    container.classList.remove('container');
                    container.classList.add('container-fluid');
                </script>

                <%@include file="../jspf/navbar.jspf" %>

                <div class="content">
                    <%@include file="../jspf/topbar.jspf" %>

                    <!-- Header -->
                    <div class="d-flex flex-wrap mb-2 align-items-center justify-content-between gap-2 mt-2">
                        <div>
                            <h4 class="mb-0 text-primary">
                                <i class="fas fa-balance-scale me-2"></i>GL vs Portfolio Crosscheck
                            </h4>
                        </div>
                        <div class="d-flex flex-wrap align-items-center gap-2">
                            <span id="openingBadge" class="status-pill bg-soft-info text-info">Opening: Checking...</span>
                            <span id="glSyncBadge" class="status-pill bg-soft-secondary text-secondary">GL Sync: Checking...</span>
                            <span id="portfolioDateBadge" class="status-pill bg-soft-primary text-primary">Portfolio As-At: -</span>
                        </div>
                    </div>

                    <!-- Alert Banner -->
                    <div id="reconAlert" class="alert d-none align-items-center justify-content-between py-2 px-3 mb-2 rounded-3" role="alert">
                        <span id="reconAlertMsg" class="fs--1"></span>
                        <button type="button" class="btn-close btn-sm" onclick="$('#reconAlert').addClass('d-none').removeClass('d-flex')"></button>
                    </div>

                    <!-- Filter & Action Panel -->
                    <div class="card glass-card mb-3">
                        <div class="card-body py-2">
                            <div class="row g-2 align-items-end">
                                <div class="col-md-2">
                                    <label class="form-label text-700 fw-semi-bold mb-1 fs--1" for="fromDate">GL From Date</label>
                                    <input type="date" class="form-control form-control-sm" id="fromDate" value="2026-06-01">
                                </div>
                                <div class="col-md-2">
                                    <label class="form-label text-700 fw-semi-bold mb-1 fs--1" for="toDate">GL To Date</label>
                                    <input type="date" class="form-control form-control-sm" id="toDate">
                                </div>
                                <div class="col-md-2">
                                    <label class="form-label text-700 fw-semi-bold mb-1 fs--1" for="filterMode">Show Accounts</label>
                                    <select class="form-select form-select-sm" id="filterMode">
                                        <option value="MISMATCH" selected>Mismatches Only (Diff ≠ 0)</option>
                                        <option value="ALL">All Accounts</option>
                                        <option value="MATCHED">Matched Only (Diff = 0)</option>
                                    </select>
                                </div>
                                <div class="col-md-2">
                                    <label class="form-label text-700 fw-semi-bold mb-1 fs--1" for="searchAccount">Account / Legacy ID</label>
                                    <input type="text" class="form-control form-control-sm" id="searchAccount" placeholder="Search account...">
                                </div>
                                <div class="col-md-4 d-flex flex-wrap justify-content-end gap-2">
                                    <input type="file" id="openingFileInput" accept=".xlsx,.xls,.csv" class="d-none">
                                    <button class="btn btn-outline-primary btn-sm text-nowrap" type="button" id="uploadOpeningBtn" title="Upload Opening Balance Excel (.xlsx / .csv)">
                                        <span class="fas fa-file-upload me-1"></span> Upload Opening Excel
                                    </button>
                                    <button class="btn btn-outline-warning btn-sm text-nowrap" type="button" id="syncGlBtn" title="Single-pass sync from cbs.account_statement">
                                        <span class="fas fa-sync-alt me-1" id="syncGlIcon"></span> Sync GL Data
                                    </button>
                                    <button class="btn btn-primary btn-sm text-nowrap" type="button" id="loadReportBtn">
                                        <span class="fas fa-search me-1"></span> Run Crosscheck
                                    </button>
                                    <button class="btn btn-success btn-sm text-nowrap" type="button" id="downloadExcelBtn">
                                        <span class="fas fa-file-excel me-1"></span> Excel
                                    </button>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- Summary KPI Strip -->
                    <div class="row g-2 mb-3">
                        <div class="col-6 col-xl">
                            <div class="kpi-card">
                                <div class="kpi-label">1. Total Opening Balance</div>
                                <div class="kpi-value" id="kpiOpening">0.00</div>
                                <div class="kpi-sub" id="kpiOpeningSub">Cap + Charges</div>
                            </div>
                        </div>
                        <div class="col-6 col-xl">
                            <div class="kpi-card">
                                <div class="kpi-label">2. GL Movement (Net)</div>
                                <div class="kpi-value" id="kpiGlMov">0.00</div>
                                <div class="kpi-sub" id="kpiGlMovSub">SUM(debit - credit)</div>
                            </div>
                        </div>
                        <div class="col-6 col-xl">
                            <div class="kpi-card">
                                <div class="kpi-label">Closing Balance GL</div>
                                <div class="kpi-value text-primary" id="kpiClosingGl">0.00</div>
                                <div class="kpi-sub">Opening + GL Movement</div>
                            </div>
                        </div>
                        <div class="col-6 col-xl">
                            <div class="kpi-card">
                                <div class="kpi-label">3. Portfolio Total</div>
                                <div class="kpi-value" id="kpiPortfolioTot">0.00</div>
                                <div class="kpi-sub" id="kpiPortfolioSub">Capital O/S + Charges</div>
                            </div>
                        </div>
                        <div class="col-12 col-xl">
                            <div class="kpi-card">
                                <div class="kpi-label">Total Difference (GL − Port)</div>
                                <div class="kpi-value" id="kpiDiff">0.00</div>
                                <div class="kpi-sub" id="kpiMatchStats">0 matched / 0 mismatch</div>
                            </div>
                        </div>
                    </div>

                    <!-- Crosscheck Table -->
                    <div class="card glass-card mb-3">
                        <div class="card-body p-2">
                            <div class="table-responsive scrollbar">
                                <table class="table table-hover table-striped align-middle mb-0 w-100 fs--1" id="tableGlRecon">
                                    <thead class="bg-200 text-900">
                                        <tr>
                                            <th>Mobile Loan<br>Number</th>
                                            <th>Legacy<br>Account ID</th>
                                            <th class="text-end">Opening<br>Capital O/S</th>
                                            <th class="text-end">Opening<br>Charges Arr.</th>
                                            <th class="text-end">Total Opening<br>Balance</th>
                                            <th class="text-end">GL<br>Movement</th>
                                            <th class="text-end">Closing<br>Balance GL</th>
                                            <th class="text-end">Capital O/S<br>(Portfolio)</th>
                                            <th class="text-end">Charges Arr.<br>(Portfolio)</th>
                                            <th class="text-end">Capital O/S +<br>Charges Arr.</th>
                                            <th class="text-end">Difference</th>
                                        </tr>
                                    </thead>
                                    <tbody></tbody>
                                    <tfoot>
                                        <tr>
                                            <th>TOTAL</th>
                                            <th></th>
                                            <th class="text-end" id="ftOpenCap">0.00</th>
                                            <th class="text-end" id="ftOpenChg">0.00</th>
                                            <th class="text-end" id="ftOpenTot">0.00</th>
                                            <th class="text-end" id="ftGlMov">0.00</th>
                                            <th class="text-end" id="ftClosingGl">0.00</th>
                                            <th class="text-end" id="ftPortCap">0.00</th>
                                            <th class="text-end" id="ftPortChg">0.00</th>
                                            <th class="text-end" id="ftPortTot">0.00</th>
                                            <th class="text-end" id="ftDiff">0.00</th>
                                        </tr>
                                    </tfoot>
                                </table>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </main>

        <div id="reconLoader" style="display: none; position: fixed; top: 0; left: 0; width: 100%; height: 100%; background: rgba(255,255,255,0.7); z-index: 9999; justify-content: center; align-items: center; flex-direction: column;">
            <div class="spinner-border text-primary" role="status" style="width: 3rem; height: 3rem;"></div>
            <span class="mt-2 fw-semi-bold" id="reconLoaderText">Loading Crosscheck Report...</span>
        </div>

        <script src="${pageContext.request.contextPath}/vendors/jquery/jquery.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/popper/popper.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/bootstrap/bootstrap.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/anchorjs/anchor.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/is/is.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/fontawesome/all.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/datatables.net/jquery.dataTables.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/datatables.net-bs5/dataTables.bootstrap5.min.js"></script>
        <script src="${pageContext.request.contextPath}/assets/js/theme.js"></script>

        <script>
            const CTX = '${pageContext.request.contextPath}';
            let dtRecon = null;
            let syncPollTimer = null;
            let uploadPollTimer = null;

            async function parseJsonSafe(res) {
                const text = await res.text();
                try {
                    return JSON.parse(text);
                } catch (e) {
                    if (res.status === 413) {
                        throw new Error('File too large (HTTP 413). Increase Tomcat/proxy upload limit or upload as CSV.');
                    }
                    throw new Error('Server returned HTTP ' + res.status + ' (non-JSON response). Please check server logs or re-login.');
                }
            }

            function fmt(val) {
                const n = Number(val);
                if (val === null || val === undefined || isNaN(n)) return '0.00';
                return n.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
            }

            function showAlert(type, msg) {
                const el = $('#reconAlert');
                el.removeClass('d-none alert-success alert-danger alert-info alert-warning')
                  .addClass('d-flex alert-' + type);
                $('#reconAlertMsg').text(msg);
            }

            function updateSyncBadge(sync) {
                const badge = $('#glSyncBadge');
                const btn = $('#syncGlBtn');
                const icon = $('#syncGlIcon');
                if (!sync) return;

                if (sync.running || sync.status === 'RUNNING') {
                    badge.attr('class', 'status-pill bg-soft-warning text-warning')
                         .text('GL Sync: Running in background...');
                    btn.prop('disabled', true);
                    icon.addClass('fa-spin');
                    if (!syncPollTimer) {
                        syncPollTimer = setInterval(pollSyncStatus, 3000);
                    }
                } else {
                    btn.prop('disabled', false);
                    icon.removeClass('fa-spin');
                    if (syncPollTimer) {
                        clearInterval(syncPollTimer);
                        syncPollTimer = null;
                    }
                    if (sync.status === 'COMPLETED') {
                        badge.attr('class', 'status-pill bg-soft-success text-success')
                             .text('GL Synced: ' + (sync.from_date || '') + ' → ' + (sync.to_date || '') + ' (' + (sync.rows_synced || 0).toLocaleString() + ' daily rows)');
                    } else if (sync.status === 'FAILED') {
                        badge.attr('class', 'status-pill bg-soft-danger text-danger')
                             .text('GL Sync Failed');
                        if (sync.message) showAlert('danger', 'Last GL Sync failed: ' + sync.message);
                    } else {
                        badge.attr('class', 'status-pill bg-soft-secondary text-secondary')
                             .text('GL Sync: Not synced yet');
                    }
                }
            }

            function pollSyncStatus() {
                fetch(CTX + '/api/gl-reconciliation/sync-status')
                    .then(r => r.json())
                    .then(sync => {
                        const wasRunning = syncPollTimer !== null;
                        updateSyncBadge(sync);
                        if (wasRunning && !sync.running) {
                            if (sync.status === 'COMPLETED') {
                                showAlert('success', sync.message || 'GL Sync completed.');
                                loadReport();
                            }
                        }
                    })
                    .catch(() => {});
            }

            function updateUploadBadge(upload, fallbackCount) {
                const badge = $('#openingBadge');
                const btn = $('#uploadOpeningBtn');
                if (upload && (upload.running || upload.status === 'RUNNING')) {
                    const loaded = Number(upload.rowsLoaded || 0).toLocaleString();
                    badge.attr('class', 'status-pill bg-soft-warning text-warning')
                         .text('Opening Import: ' + loaded + ' rows...');
                    btn.prop('disabled', true);
                    if (!uploadPollTimer) {
                        uploadPollTimer = setInterval(pollUploadStatus, 2000);
                    }
                    return;
                }
                btn.prop('disabled', false);
                if (uploadPollTimer) {
                    clearInterval(uploadPollTimer);
                    uploadPollTimer = null;
                }
                if (fallbackCount !== undefined) {
                    const cnt = Number(fallbackCount || 0);
                    badge.attr('class', cnt > 0 ? 'status-pill bg-soft-success text-success' : 'status-pill bg-soft-warning text-warning')
                         .text(cnt > 0 ? ('Opening: ' + cnt.toLocaleString() + ' accounts') : 'Opening: Not uploaded');
                }
            }

            function pollUploadStatus() {
                fetch(CTX + '/api/gl-reconciliation/upload-status')
                    .then(parseJsonSafe)
                    .then(up => {
                        const wasRunning = uploadPollTimer !== null;
                        updateUploadBadge(up);
                        if (wasRunning && !up.running) {
                            if (up.status === 'COMPLETED') {
                                showAlert('success', up.message || 'Opening Balance import completed.');
                                loadMetadata(true);
                            } else if (up.status === 'FAILED') {
                                showAlert('danger', up.message || 'Opening Balance import failed.');
                            }
                        }
                    })
                    .catch(() => {});
            }

            function loadMetadata(thenLoadReport) {
                fetch(CTX + '/api/gl-reconciliation/meta')
                    .then(parseJsonSafe)
                    .then(meta => {
                        if (meta.defaultFromDate && !$('#fromDate').val()) {
                            $('#fromDate').val(meta.defaultFromDate);
                        }
                        if (meta.latestPortfolioDate && !$('#toDate').val()) {
                            $('#toDate').val(meta.latestPortfolioDate);
                        }
                        if (meta.latestPortfolioDate) {
                            $('#portfolioDateBadge').text('Portfolio As-At: ' + meta.latestPortfolioDate);
                        }
                        updateUploadBadge(meta.upload, meta.openingCount);
                        updateSyncBadge(meta.sync);
                        if (thenLoadReport) loadReport();
                    })
                    .catch(err => showAlert('danger', 'Unable to load reconciliation metadata: ' + err.message));
            }

            function loadReport() {
                const payload = {
                    fromDate: $('#fromDate').val() || '2026-06-01',
                    toDate: $('#toDate').val() || '',
                    filterMode: $('#filterMode').val() || 'ALL',
                    search: $('#searchAccount').val() || ''
                };

                $('#reconLoaderText').text('Loading Crosscheck Report...');
                $('#reconLoader').css('display', 'flex');

                fetch(CTX + '/api/gl-reconciliation/report', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload)
                })
                .then(async r => {
                    const data = await parseJsonSafe(r);
                    if (!r.ok || data.error) throw new Error(data.message || 'Failed to load report');
                    return data;
                })
                .then(res => {
                    const t = res.totals || {};
                    const rows = res.rows || [];
                    if (res.truncated) {
                        showAlert('info', 'Showing first ' + Number(res.rowLimit || 2000).toLocaleString() + ' of ' +
                            Number(res.totalFilteredRows || 0).toLocaleString() +
                            ' accounts in table (KPI totals include ALL accounts). Use Search or click Excel to export all rows.');
                    }

                    if (res.portfolioDate) {
                        $('#portfolioDateBadge').text('Portfolio As-At: ' + res.portfolioDate);
                    }

                    // KPI Cards
                    $('#kpiOpening').text(fmt(t.total_opening_balance));
                    $('#kpiOpeningSub').text('Cap: ' + fmt(t.opening_capital) + ' | Chg: ' + fmt(t.opening_charges));
                    $('#kpiGlMov').text(fmt(t.gl_movement));
                    $('#kpiGlMovSub').text((res.fromDate || '') + ' → ' + (res.toDate || ''));
                    $('#kpiClosingGl').text(fmt(t.closing_balance_gl));
                    $('#kpiPortfolioTot').text(fmt(t.portfolio_total));
                    $('#kpiPortfolioSub').text('Cap: ' + fmt(t.portfolio_capital_os) + ' | Chg: ' + fmt(t.portfolio_charges_arr));

                    const diffVal = Number(t.difference || 0);
                    $('#kpiDiff')
                        .text(fmt(diffVal))
                        .removeClass('diff-ok diff-bad')
                        .addClass(Math.abs(diffVal) < 0.01 ? 'diff-ok' : 'diff-bad');
                    $('#kpiMatchStats').text(
                        (t.matched_count || 0).toLocaleString() + ' matched / ' +
                        (t.mismatch_count || 0).toLocaleString() + ' mismatch'
                    );

                    // Footer totals
                    $('#ftOpenCap').text(fmt(t.opening_capital));
                    $('#ftOpenChg').text(fmt(t.opening_charges));
                    $('#ftOpenTot').text(fmt(t.total_opening_balance));
                    $('#ftGlMov').text(fmt(t.gl_movement));
                    $('#ftClosingGl').text(fmt(t.closing_balance_gl));
                    $('#ftPortCap').text(fmt(t.portfolio_capital_os));
                    $('#ftPortChg').text(fmt(t.portfolio_charges_arr));
                    $('#ftPortTot').text(fmt(t.portfolio_total));
                    $('#ftDiff')
                        .text(fmt(diffVal))
                        .removeClass('diff-ok diff-bad')
                        .addClass(Math.abs(diffVal) < 0.01 ? 'diff-ok' : 'diff-bad');

                    // Table
                    if (dtRecon) {
                        dtRecon.clear().rows.add(rows).draw();
                    } else {
                        dtRecon = $('#tableGlRecon').DataTable({
                            data: rows,
                            pageLength: 25,
                            order: [[10, 'desc']],
                            columns: [
                                { data: 'mobile_loan_number', defaultContent: '-' },
                                { data: 'legacy_account_id', defaultContent: '-' },
                                { data: 'opening_capital', className: 'text-end', render: fmt },
                                { data: 'opening_charges', className: 'text-end', render: fmt },
                                { data: 'total_opening_balance', className: 'text-end fw-semi-bold', render: fmt },
                                { data: 'gl_movement', className: 'text-end', render: fmt },
                                { data: 'closing_balance_gl', className: 'text-end fw-bold text-primary', render: fmt },
                                { data: 'portfolio_capital_os', className: 'text-end', render: fmt },
                                { data: 'portfolio_charges_arr', className: 'text-end', render: fmt },
                                { data: 'portfolio_total', className: 'text-end fw-bold', render: fmt },
                                {
                                    data: 'difference',
                                    className: 'text-end',
                                    render: function(data) {
                                        const n = Number(data || 0);
                                        const cls = Math.abs(n) < 0.01 ? 'diff-ok' : 'diff-bad';
                                        return '<span class="' + cls + '">' + fmt(n) + '</span>';
                                    }
                                }
                            ]
                        });
                    }
                })
                .catch(err => showAlert('danger', err.message))
                .finally(() => $('#reconLoader').hide());
            }

            $(document).ready(function() {
                $('#loadReportBtn').on('click', loadReport);
                $('#filterMode').on('change', loadReport);
                $('#searchAccount').on('keypress', function(e) {
                    if (e.which === 13) loadReport();
                });

                // Upload Opening Balance Excel (streaming async import for 400k+ rows)
                $('#uploadOpeningBtn').on('click', () => $('#openingFileInput').click());
                $('#openingFileInput').on('change', function() {
                    const file = this.files && this.files[0];
                    if (!file) return;
                    const fd = new FormData();
                    fd.append('file', file);

                    $('#reconLoaderText').text('Uploading file to server...');
                    $('#reconLoader').css('display', 'flex');

                    fetch(CTX + '/api/gl-reconciliation/upload-opening', {
                        method: 'POST',
                        body: fd
                    })
                    .then(async r => {
                        const data = await parseJsonSafe(r);
                        if (!r.ok || data.error) throw new Error(data.message || 'Upload failed');
                        return data;
                    })
                    .then(res => {
                        showAlert('info', res.message || 'Streaming import started in background...');
                        updateUploadBadge({ running: true, status: 'RUNNING', rowsLoaded: 0 });
                    })
                    .catch(err => showAlert('danger', err.message))
                    .finally(() => {
                        $('#openingFileInput').val('');
                        $('#reconLoader').hide();
                    });
                });

                // Trigger Single-Pass Async GL Sync
                $('#syncGlBtn').on('click', function() {
                    const fromDate = $('#fromDate').val() || '2026-06-01';
                    const toDate = $('#toDate').val() || '';
                    if (!confirm('Run single-pass GL Sync from cbs.account_statement (' + fromDate + ' to ' + (toDate || 'latest') + ')?\n\nThis scans the GL table once in the background and updates the summary table.')) {
                        return;
                    }

                    fetch(CTX + '/api/gl-reconciliation/sync-gl', {
                        method: 'POST',
                        headers: { 'Content-Type': 'application/json' },
                        body: JSON.stringify({ fromDate: fromDate, toDate: toDate })
                    })
                    .then(r => r.json())
                    .then(res => {
                        showAlert('info', res.message || 'GL Sync started in background.');
                        updateSyncBadge({ running: true, status: 'RUNNING' });
                    })
                    .catch(err => showAlert('danger', 'Unable to start GL Sync: ' + err.message));
                });

                // Excel Download
                $('#downloadExcelBtn').on('click', function() {
                    const qs = new URLSearchParams();
                    if ($('#fromDate').val()) qs.append('fromDate', $('#fromDate').val());
                    if ($('#toDate').val()) qs.append('toDate', $('#toDate').val());
                    qs.append('filterMode', $('#filterMode').val() || 'ALL');
                    if ($('#searchAccount').val()) qs.append('search', $('#searchAccount').val());
                    window.location.href = CTX + '/api/gl-reconciliation/download?' + qs.toString();
                });

                loadMetadata(true);
            });
        </script>
    </body>
</html>
