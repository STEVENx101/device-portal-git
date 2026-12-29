<%@page contentType="text/html" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="en-US" dir="ltr">
<head>
    <meta charset="utf-8">
    <meta http-equiv="X-UA-Compatible" content="IE=edge">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Portfolio DPD Analysis | Fintrex Portal</title>

    <link rel="shortcut icon" type="image/x-icon" href="${pageContext.request.contextPath}/assets/img/favicons/favicon.ico">
    <script src="${pageContext.request.contextPath}/assets/js/config.js"></script>
    <script src="${pageContext.request.contextPath}/vendors/simplebar/simplebar.min.js"></script>

    <link rel="preconnect" href="https://fonts.gstatic.com/">
    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&family=JetBrains+Mono:wght@500;600&display=swap" rel="stylesheet">
    <link href="${pageContext.request.contextPath}/vendors/simplebar/simplebar.min.css" rel="stylesheet">
    <link href="${pageContext.request.contextPath}/vendors/choices/choices.min.css" rel="stylesheet">
    <link href="${pageContext.request.contextPath}/assets/css/theme.min.css" rel="stylesheet" id="style-default">
    <link href="${pageContext.request.contextPath}/assets/css/user.min.css" rel="stylesheet" id="user-style-default">

    <style>
        body { font-family: 'Inter', sans-serif !important; background: #f8fafc; }
        .pda-card {
            background: #ffffff;
            border: 1px solid #e2e8f0;
            border-radius: 14px;
            box-shadow: 0 2px 10px rgba(15, 23, 42, 0.04);
        }
        .pda-btn-primary {
            background: linear-gradient(135deg, #6366f1 0%, #a855f7 100%) !important;
            border: none !important;
            color: #ffffff !important;
            box-shadow: 0 4px 12px rgba(99, 102, 241, 0.22) !important;
        }
        .pda-btn-primary:hover {
            background: linear-gradient(135deg, #4f46e5 0%, #9333ea 100%) !important;
            color: #ffffff !important;
        }
        .pda-btn-success {
            background: linear-gradient(135deg, #10b981 0%, #059669 100%) !important;
            border: none !important;
            color: #ffffff !important;
            box-shadow: 0 4px 12px rgba(16, 185, 129, 0.2) !important;
        }
        .pda-pill-group {
            display: inline-flex;
            background: #f1f5f9;
            border: 1px solid #e2e8f0;
            border-radius: 9px;
            padding: 3px;
            gap: 2px;
        }
        .pda-pill {
            border: none;
            background: transparent;
            color: #475569;
            font-size: 0.74rem;
            font-weight: 600;
            padding: 0.3rem 0.65rem;
            border-radius: 7px;
            cursor: pointer;
            transition: all 0.15s ease;
            white-space: nowrap;
        }
        .pda-pill.active {
            background: linear-gradient(135deg, #6366f1 0%, #a855f7 100%);
            color: #ffffff;
            box-shadow: 0 2px 6px rgba(99, 102, 241, 0.28);
        }
        .pda-kpi {
            background: #ffffff;
            border: 1px solid #e2e8f0;
            border-radius: 12px;
            padding: 0.85rem 1.05rem;
        }
        .pda-kpi-label {
            font-size: 0.72rem;
            font-weight: 700;
            text-transform: uppercase;
            letter-spacing: 0.04em;
            color: #64748b;
        }
        .pda-kpi-val {
            font-family: 'JetBrains Mono', monospace !important;
            font-size: 1.15rem;
            font-weight: 700;
            color: #0f172a;
        }
        .pda-delta-up { color: #059669; font-weight: 600; }
        .pda-delta-down { color: #dc2626; font-weight: 600; }
        .pda-delta-flat { color: #64748b; font-weight: 600; }

        /* Compact 1-screen Report Sheet */
        .pda-report-sheet {
            background: #ffffff;
            border: 1px solid #e2e8f0;
            border-radius: 14px;
            padding: 0.85rem 0.9rem;
            box-shadow: 0 2px 10px rgba(15, 23, 42, 0.04);
        }
        .pda-table {
            width: 100%;
            table-layout: fixed;
            border-collapse: collapse;
        }
        .pda-table thead th {
            background: #f8fafc;
            color: #334155;
            font-weight: 700;
            font-size: 0.67rem;
            line-height: 1.15;
            text-align: right;
            padding: 0.45rem 0.28rem;
            border: 1px solid #cbd5e1;
            white-space: normal;
            word-break: break-word;
            vertical-align: middle;
        }
        .pda-table thead th:first-child {
            text-align: left;
            width: 12.5%;
            padding-left: 0.45rem;
        }
        .pda-table thead th:nth-child(13) {
            width: 5%;
        }
        .pda-table tbody td {
            padding: 0.38rem 0.26rem;
            border: 1px solid #e2e8f0;
            text-align: right;
            font-family: 'JetBrains Mono', monospace !important;
            font-variant-numeric: tabular-nums;
            font-size: 0.66rem;
            color: #0f172a;
            white-space: nowrap;
            overflow: hidden;
            text-overflow: ellipsis;
        }
        .pda-table tbody td:first-child {
            text-align: left;
            font-family: 'Inter', sans-serif !important;
            font-size: 0.72rem;
            font-weight: 600;
            padding-left: 0.45rem;
            white-space: normal;
            line-height: 1.2;
        }
        .pda-row-prev td {
            background: #f8fafc;
            color: #64748b !important;
            font-size: 0.62rem !important;
            padding-top: 0.24rem !important;
            padding-bottom: 0.24rem !important;
        }
        .pda-row-diff td {
            background: #fffbeb;
            font-size: 0.62rem !important;
            font-weight: 600;
            padding-top: 0.24rem !important;
            padding-bottom: 0.24rem !important;
        }
        .pda-row-subtotal td {
            background: #eef2ff !important;
            color: #312e81 !important;
            font-weight: 700;
            border-color: #c7d2fe !important;
        }
        .pda-row-subtotal-prev td {
            background: #f5f3ff !important;
            color: #5b21b6 !important;
            font-size: 0.63rem !important;
            border-color: #ddd6fe !important;
        }
        .pda-row-subtotal-diff td {
            background: #fefce8 !important;
            font-size: 0.63rem !important;
            font-weight: 700;
            border-color: #fde68a !important;
        }
        .pda-row-pct td {
            background: #f8fafc;
            color: #475569;
            font-weight: 700;
        }
        /* Skeleton Loader */
        @keyframes pdaShimmer {
            0% { background-position: -400px 0; }
            100% { background-position: 400px 0; }
        }
        .pda-skel {
            display: inline-block;
            height: 12px;
            width: 82%;
            border-radius: 5px;
            background: linear-gradient(90deg, #e2e8f0 25%, #f1f5f9 50%, #e2e8f0 75%);
            background-size: 800px 100%;
            animation: pdaShimmer 1.3s infinite linear;
        }
        .pda-device-tag {
            display: inline-block;
            font-size: 0.63rem;
            font-weight: 700;
            padding: 1px 6px;
            border-radius: 999px;
            background: #ccfbf1;
            color: #0f766e;
            margin-left: 6px;
            vertical-align: middle;
        }
        .choices { margin-bottom: 0; min-width: 240px; }
        .choices__inner {
            min-height: 36px !important;
            padding: 3px 8px !important;
            border-radius: 9px !important;
            border-color: #cbd5e1 !important;
            background: #ffffff !important;
            font-size: 0.78rem !important;
        }
        @media print {
            .no-print, .navbar-vertical-modern, .topbar-modern { display: none !important; }
            .content { margin: 0 !important; padding: 0 !important; }
            .pda-report-sheet { border: none !important; box-shadow: none !important; padding: 0 !important; }
            .pda-table { font-size: 0.68rem !important; }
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

            <!-- Combined Header & Filter Card -->
            <div class="pda-card p-3 mb-3 mt-2 no-print">
                <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 pb-2 mb-2 border-bottom">
                    <div class="d-flex align-items-center gap-2">
                        <span class="d-inline-flex align-items-center justify-content-center rounded-3 text-white"
                              style="width: 32px; height: 32px; background: linear-gradient(135deg, #6366f1 0%, #a855f7 100%);">
                            <span class="fas fa-layer-group" style="font-size: 0.85rem;"></span>
                        </span>
                        <h5 class="mb-0 fw-bold" style="color: #0f172a; font-size: 1.05rem;">Portfolio DPD Analysis</h5>
                    </div>
                    <div class="d-flex align-items-center gap-2">
                        <button type="button" id="btnExportExcel" class="btn btn-sm pda-btn-success fw-semibold px-3" disabled>
                            <span class="fas fa-file-excel me-1"></span> Export Excel
                        </button>
                    </div>
                </div>

                <div class="d-flex flex-wrap align-items-end gap-3">
                    <div>
                        <label class="form-label mb-1 fw-bold text-uppercase" style="font-size: 0.66rem; color: #64748b;">As-At Date</label>
                        <input type="date" id="selectAsAtDate" class="form-control form-control-sm" style="min-width: 145px; height: 36px; border-radius: 9px;">
                    </div>

                    <div>
                        <label class="form-label mb-1 fw-bold text-uppercase d-block" style="font-size: 0.66rem; color: #64748b;">Compare With</label>
                        <div class="pda-pill-group" id="compareGroup">
                            <button type="button" class="pda-pill active" data-compare="NONE">None</button>
                            <button type="button" class="pda-pill" data-compare="PREV_DAY">Previous Day</button>
                            <button type="button" class="pda-pill" data-compare="PREV_MONTH">Previous Month</button>
                        </div>
                    </div>

                    <div class="flex-grow-1" style="min-width: 240px; max-width: 440px;">
                        <label class="form-label mb-1 fw-bold text-uppercase" style="font-size: 0.66rem; color: #64748b;">Device Finance Products (Optional)</label>
                        <select id="selectProducts" multiple></select>
                    </div>

                    <div>
                        <button type="button" id="btnRefresh" class="btn btn-sm pda-btn-primary fw-semibold px-3" style="height: 36px; border-radius: 9px;" disabled>
                            <span class="fas fa-sync-alt me-1"></span> Apply
                        </button>
                    </div>
                </div>
            </div>

            <!-- Alert -->
            <div id="pdaAlert" class="alert alert-danger d-none mb-3" role="alert"></div>

            <!-- Comparison Summary KPI Strip (shown when Prev Day / Prev Month active) -->
            <div id="compareSummaryRow" class="row g-3 mb-3 d-none">
                <div class="col-12 col-md-4">
                    <div class="pda-kpi">
                        <div class="pda-kpi-label">Total Portfolio (<span id="kpiCompareLabel"></span>)</div>
                        <div class="pda-kpi-val mt-1" id="kpiTotalCur">-</div>
                        <div style="font-size: 0.75rem;" class="mt-1" id="kpiTotalDelta">-</div>
                    </div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="pda-kpi">
                        <div class="pda-kpi-label">NPL Ratio (Non-Performing %)</div>
                        <div class="pda-kpi-val mt-1" id="kpiNplCur">-</div>
                        <div style="font-size: 0.75rem;" class="mt-1" id="kpiNplDelta">-</div>
                    </div>
                </div>
                <div class="col-12 col-md-4">
                    <div class="pda-kpi">
                        <div class="pda-kpi-label">Current Month Collection</div>
                        <div class="pda-kpi-val mt-1" id="kpiColCur">-</div>
                        <div style="font-size: 0.75rem;" class="mt-1" id="kpiColDelta">-</div>
                    </div>
                </div>
            </div>

            <!-- Report Sheet -->
            <div class="pda-report-sheet">
                <div class="d-flex flex-wrap justify-content-between align-items-center mb-2" style="font-size: 0.76rem; color: #334155;">
                    <div>
                        <strong>As at <span id="sheetAsAtDate">-</span></strong>
                        <span id="sheetCompareBadge" class="badge ms-2 d-none" style="background: #eef2ff; color: #4f46e5;"></span>
                    </div>
                    <div>Report Generated by - <strong id="sheetGenBy">-</strong></div>
                </div>

                <div>
                    <table class="pda-table">
                        <thead>
                            <tr>
                                <th>Product</th>
                                <th>0</th>
                                <th>1-30</th>
                                <th>31-60</th>
                                <th>61-90</th>
                                <th>91-120</th>
                                <th>121-150</th>
                                <th>151-180</th>
                                <th>181 &amp;<br>Above</th>
                                <th>LEGAL</th>
                                <th>Write-<br>Off</th>
                                <th>Total</th>
                                <th>NPL%</th>
                                <th>Collection</th>
                            </tr>
                        </thead>
                        <tbody id="pdaTableBody">
                            <tr><td colspan="14" class="text-center text-muted py-4">Select filters above and click <strong>Apply</strong> to load Portfolio DPD Analysis.</td></tr>
                        </tbody>
                    </table>
                </div>
            </div>
        </div>
    </div>
</main>

<script src="${pageContext.request.contextPath}/vendors/jquery/jquery.min.js"></script>
<script src="${pageContext.request.contextPath}/vendors/popper/popper.min.js"></script>
<script src="${pageContext.request.contextPath}/vendors/bootstrap/bootstrap.min.js"></script>
<script src="${pageContext.request.contextPath}/vendors/fontawesome/all.min.js"></script>
<script src="${pageContext.request.contextPath}/vendors/choices/choices.min.js"></script>
<script src="${pageContext.request.contextPath}/assets/js/theme.js"></script>

<script>
    const CTX = '${pageContext.request.contextPath}';
    let allProducts = [];
    let productChoices = null;
    let activeCompare = 'NONE';
    const activeScope = 'DEVICE';

    const BUCKET_COLS = [
        'dpd_0', 'dpd_1_30', 'dpd_31_60', 'dpd_61_90',
        'dpd_91_120', 'dpd_121_150', 'dpd_151_180', 'dpd_181_above',
        'legal_amt', 'writeoff_amt', 'total_amt', 'npl_pct', 'collection_amt'
    ];

    function fmtNum(v) {
        const n = Number(v || 0);
        return n.toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    }

    function fmtSignedNum(v) {
        const n = Number(v || 0);
        const sign = n > 0 ? '+' : '';
        return sign + fmtNum(n);
    }

    function fmtPct(v) {
        const n = Number(v || 0);
        return n.toFixed(2) + '%';
    }

    function fmtSignedPct(v) {
        const n = Number(v || 0);
        const sign = n > 0 ? '+' : '';
        return sign + n.toFixed(2) + '%';
    }

    function escapeHtml(s) {
        return String(s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
    }

    function showError(msg) {
        $('#pdaAlert').text(msg).removeClass('d-none');
    }

    function clearError() {
        $('#pdaAlert').addClass('d-none').text('');
    }

    function populateProductDropdown() {
        productChoices.clearStore();
        productChoices.setChoices(
            allProducts.map(p => ({
                value: p.product_code,
                label: p.product_name
            })),
            'value', 'label', true
        );
    }

    function buildQueryParams() {
        const params = new URLSearchParams();
        const dt = $('#selectAsAtDate').val();
        if (dt) params.append('asAtDate', dt);
        params.append('compareMode', activeCompare);
        params.append('scope', activeScope);
        const selected = productChoices ? productChoices.getValue(true) : [];
        if (Array.isArray(selected)) {
            selected.forEach(code => params.append('products', code));
        }
        return params.toString();
    }

    function renderCells(row, isDiff) {
        return BUCKET_COLS.map(col => {
            const val = Number(row[col] || 0);
            if (col === 'npl_pct') {
                if (isDiff) {
                    const cls = val > 0 ? 'pda-delta-down' : (val < 0 ? 'pda-delta-up' : 'pda-delta-flat');
                    return '<td class="' + cls + '">' + fmtSignedPct(val) + '</td>';
                }
                return '<td>' + fmtPct(val) + '</td>';
            }
            if (isDiff) {
                // For overdue buckets & legal, increase is red; for 0, Total, Collection, increase is green
                const goodWhenUp = (col === 'dpd_0' || col === 'total_amt' || col === 'collection_amt');
                let cls = 'pda-delta-flat';
                if (val > 0) cls = goodWhenUp ? 'pda-delta-up' : 'pda-delta-down';
                else if (val < 0) cls = goodWhenUp ? 'pda-delta-down' : 'pda-delta-up';
                return '<td class="' + cls + '">' + fmtSignedNum(val) + '</td>';
            }
            return '<td>' + fmtNum(val) + '</td>';
        }).join('');
    }

    function renderComparisonStrip(data) {
        if (!data.compareDate || !data.prevTotals || !data.diffTotals) {
            $('#compareSummaryRow').addClass('d-none');
            return;
        }
        const cur = data.totals;
        const prev = data.prevTotals;
        const diff = data.diffTotals;
        const label = (data.compareMode === 'PREV_MONTH' ? 'vs Prev Month ' : 'vs Prev Day ') + data.compareDate;
        $('#kpiCompareLabel').text(label);

        $('#kpiTotalCur').text('LKR ' + fmtNum(cur.total_amt));
        const totDiff = Number(diff.total_amt || 0);
        const totPrev = Number(prev.total_amt || 0);
        const totPct = totPrev > 0 ? ((totDiff / totPrev) * 100) : 0;
        $('#kpiTotalDelta').html(
            '<span class="' + (totDiff >= 0 ? 'pda-delta-up' : 'pda-delta-down') + '">' +
            fmtSignedNum(totDiff) + ' (' + fmtSignedPct(totPct) + ')</span> <span class="text-muted">from ' + fmtNum(totPrev) + '</span>'
        );

        $('#kpiNplCur').text(fmtPct(cur.npl_pct));
        const nplDiff = Number(diff.npl_pct || 0);
        $('#kpiNplDelta').html(
            '<span class="' + (nplDiff <= 0 ? 'pda-delta-up' : 'pda-delta-down') + '">' +
            fmtSignedPct(nplDiff) + ' pts</span> <span class="text-muted">from ' + fmtPct(prev.npl_pct) + '</span>'
        );

        $('#kpiColCur').text('LKR ' + fmtNum(cur.collection_amt));
        const colDiff = Number(diff.collection_amt || 0);
        const colPrev = Number(prev.collection_amt || 0);
        const colPct = colPrev > 0 ? ((colDiff / colPrev) * 100) : 0;
        $('#kpiColDelta').html(
            '<span class="' + (colDiff >= 0 ? 'pda-delta-up' : 'pda-delta-down') + '">' +
            fmtSignedNum(colDiff) + ' (' + fmtSignedPct(colPct) + ')</span> <span class="text-muted">from ' + fmtNum(colPrev) + '</span>'
        );

        $('#compareSummaryRow').removeClass('d-none');
    }

    function renderSkeletonRows(count) {
        let html = '';
        for (let i = 0; i < count; i++) {
            html += '<tr>';
            for (let c = 0; c < 14; c++) {
                html += '<td><span class="pda-skel" style="width:' + (c === 0 ? '75%' : '85%') + ';"></span></td>';
            }
            html += '</tr>';
        }
        return html;
    }

    function loadReport() {
        clearError();
        $('#compareSummaryRow').addClass('d-none');
        $('#pdaTableBody').html(renderSkeletonRows(6));
        $('#btnRefresh').prop('disabled', true);

        fetch(CTX + '/api/portfolio-dpd-analysis/data?' + buildQueryParams())
            .then(async r => {
                const json = await r.json();
                if (!r.ok || json.error) throw new Error(json.message || 'HTTP ' + r.status);
                return json;
            })
            .then(data => {
                $('#sheetAsAtDate').text(data.asAtDate || '-');
                $('#sheetGenBy').text(data.generatedBy || '-');

                if (data.compareDate) {
                    const modeLbl = data.compareMode === 'PREV_MONTH' ? 'Prev Month' : 'Prev Day';
                    $('#sheetCompareBadge').text('Comparing ' + modeLbl + ': ' + data.compareDate).removeClass('d-none');
                } else {
                    $('#sheetCompareBadge').addClass('d-none');
                }

                renderComparisonStrip(data);

                const rows = data.rows || [];
                if (!rows.length) {
                    $('#pdaTableBody').html('<tr><td colspan="14" class="text-center text-muted py-4">No portfolio records found for the selected filters.</td></tr>');
                    return;
                }

                let html = '';
                rows.forEach(r => {
                    html += '<tr><td>' + escapeHtml(r.product_name) + '</td>' + renderCells(r, false) + '</tr>';
                    if (data.compareDate && r.prev && r.diff) {
                        html += '<tr class="pda-row-prev"><td>&nbsp;&nbsp;&#8627; Prev (' + escapeHtml(data.compareDate) + ')</td>' + renderCells(r.prev, false) + '</tr>';
                        html += '<tr class="pda-row-diff"><td>&nbsp;&nbsp;&#8627; Variance (&Delta;)</td>' + renderCells(r.diff, true) + '</tr>';
                    }
                });

                // Sub Total
                html += '<tr class="pda-row-subtotal"><td>Sub Total</td>' + renderCells(data.totals || {}, false) + '</tr>';
                if (data.compareDate && data.prevTotals && data.diffTotals) {
                    html += '<tr class="pda-row-subtotal-prev"><td>Prev Sub Total (' + escapeHtml(data.compareDate) + ')</td>' + renderCells(data.prevTotals, false) + '</tr>';
                    html += '<tr class="pda-row-subtotal-diff"><td>Sub Total Variance (&Delta;)</td>' + renderCells(data.diffTotals, true) + '</tr>';
                }

                // % Distribution Row
                const p = data.percentages || {};
                html += '<tr class="pda-row-pct"><td>%</td>' +
                    '<td>' + fmtPct(p.dpd_0) + '</td>' +
                    '<td>' + fmtPct(p.dpd_1_30) + '</td>' +
                    '<td>' + fmtPct(p.dpd_31_60) + '</td>' +
                    '<td>' + fmtPct(p.dpd_61_90) + '</td>' +
                    '<td>' + fmtPct(p.dpd_91_120) + '</td>' +
                    '<td>' + fmtPct(p.dpd_121_150) + '</td>' +
                    '<td>' + fmtPct(p.dpd_151_180) + '</td>' +
                    '<td>' + fmtPct(p.dpd_181_above) + '</td>' +
                    '<td>' + fmtPct(p.legal_amt) + '</td>' +
                    '<td>' + fmtPct(p.writeoff_amt) + '</td>' +
                    '<td>' + fmtPct(p.total_amt) + '</td>' +
                    '<td></td><td></td></tr>';

                $('#pdaTableBody').html(html);
            })
            .catch(err => {
                showError('Unable to load Portfolio DPD Analysis: ' + err.message);
                $('#pdaTableBody').html('<tr><td colspan="14" class="text-center text-danger py-4">Failed to load data.</td></tr>');
            })
            .finally(() => $('#btnRefresh').prop('disabled', false));
    }

    $(document).ready(function () {
        productChoices = new Choices('#selectProducts', {
            removeItemButton: true,
            searchEnabled: true,
            placeholderValue: 'All products in scope...'
        });

        $('#compareGroup').on('click', '.pda-pill', function () {
            $('#compareGroup .pda-pill').removeClass('active');
            $(this).addClass('active');
            activeCompare = $(this).data('compare');
        });

        $('#btnRefresh').on('click', loadReport);
        $('#btnExportExcel').on('click', function () {
            window.location.href = CTX + '/api/portfolio-dpd-analysis/export?' + buildQueryParams();
        });

        // Default As-At Date calendar to today's local date
        const today = new Date();
        const yyyy = today.getFullYear();
        const mm = String(today.getMonth() + 1).padStart(2, '0');
        const dd = String(today.getDate()).padStart(2, '0');
        $('#selectAsAtDate').val(yyyy + '-' + mm + '-' + dd);

        // Load Device Finance products (instant) and wait for user to click Apply
        fetch(CTX + '/api/portfolio-dpd-analysis/metadata')
            .then(r => r.json())
            .then(meta => {
                allProducts = meta.products || [];
                populateProductDropdown();
                $('#btnRefresh, #btnExportExcel').prop('disabled', false);
            })
            .catch(err => showError('Unable to load report metadata: ' + err.message));
    });
</script>
</body>
</html>
