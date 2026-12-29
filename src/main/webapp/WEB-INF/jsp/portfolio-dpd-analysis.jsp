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
        .pda-header-bar {
            background: linear-gradient(135deg, #0f172a 0%, #1e293b 60%, #334155 100%);
            border-radius: 14px;
            padding: 1.1rem 1.4rem;
            color: #ffffff;
        }
        .pda-pill-group {
            display: inline-flex;
            background: #f1f5f9;
            border: 1px solid #e2e8f0;
            border-radius: 10px;
            padding: 3px;
            gap: 2px;
        }
        .pda-pill {
            border: none;
            background: transparent;
            color: #475569;
            font-size: 0.78rem;
            font-weight: 600;
            padding: 0.36rem 0.75rem;
            border-radius: 7px;
            cursor: pointer;
            transition: all 0.15s ease;
            white-space: nowrap;
        }
        .pda-pill.active {
            background: #2563eb;
            color: #ffffff;
            box-shadow: 0 2px 6px rgba(37, 99, 235, 0.25);
        }
        .pda-pill.device-pill.active {
            background: #0d9488;
            box-shadow: 0 2px 6px rgba(13, 148, 136, 0.25);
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

        /* Report Sheet Styling (matching executive print layout) */
        .pda-report-sheet {
            background: #ffffff;
            border: 1px solid #e2e8f0;
            border-radius: 14px;
            padding: 1.4rem 1.4rem 1.2rem;
            box-shadow: 0 2px 10px rgba(15, 23, 42, 0.04);
        }
        .pda-sheet-title {
            text-align: center;
            margin-bottom: 0.85rem;
        }
        .pda-sheet-title h5 {
            font-weight: 800;
            color: #0f172a;
            margin-bottom: 0.15rem;
        }
        .pda-sheet-title .sub1 {
            font-size: 0.95rem;
            font-weight: 600;
            color: #334155;
        }
        .pda-sheet-title .sub2 {
            font-size: 0.82rem;
            color: #64748b;
        }
        .pda-table {
            width: 100%;
            border-collapse: collapse;
            font-size: 0.78rem;
        }
        .pda-table thead th {
            background: #f8fafc;
            color: #1e293b;
            font-weight: 700;
            text-align: right;
            padding: 0.55rem 0.5rem;
            border: 1px solid #cbd5e1;
            white-space: nowrap;
        }
        .pda-table thead th:first-child {
            text-align: left;
            min-width: 170px;
        }
        .pda-table tbody td {
            padding: 0.48rem 0.5rem;
            border: 1px solid #e2e8f0;
            text-align: right;
            font-family: 'JetBrains Mono', monospace !important;
            font-size: 0.75rem;
            color: #0f172a;
            white-space: nowrap;
        }
        .pda-table tbody td:first-child {
            text-align: left;
            font-family: 'Inter', sans-serif !important;
            font-weight: 600;
        }
        .pda-row-prev td {
            background: #f8fafc;
            color: #64748b !important;
            font-size: 0.71rem !important;
            padding-top: 0.32rem !important;
            padding-bottom: 0.32rem !important;
        }
        .pda-row-diff td {
            background: #fffbeb;
            font-size: 0.71rem !important;
            font-weight: 600;
            padding-top: 0.32rem !important;
            padding-bottom: 0.32rem !important;
        }
        .pda-row-subtotal td {
            background: #0f172a !important;
            color: #ffffff !important;
            font-weight: 700;
            border-color: #1e293b !important;
        }
        .pda-row-subtotal-prev td {
            background: #1e293b !important;
            color: #cbd5e1 !important;
            font-size: 0.72rem !important;
            border-color: #334155 !important;
        }
        .pda-row-subtotal-diff td {
            background: #334155 !important;
            color: #fde68a !important;
            font-size: 0.72rem !important;
            font-weight: 700;
            border-color: #475569 !important;
        }
        .pda-row-pct td {
            background: #f1f5f9;
            color: #334155;
            font-weight: 700;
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

            <!-- Header -->
            <div class="pda-header-bar d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3 mt-2 no-print">
                <div>
                    <h4 class="mb-0 text-white fw-bold" style="font-size: 1.15rem;">Portfolio DPD Analysis</h4>
                    <div style="font-size: 0.78rem; color: #cbd5e1;">Product-wise DPD bucket exposure, Legal, NPL% &amp; Monthly Collection with Previous Day / Month comparison</div>
                </div>
                <div class="d-flex align-items-center gap-2">
                    <button type="button" id="btnExportExcel" class="btn btn-sm btn-success fw-semibold px-3">
                        <span class="fas fa-file-excel me-1"></span> Export Excel
                    </button>
                    <button type="button" onclick="window.print()" class="btn btn-sm btn-outline-light fw-semibold px-3">
                        <span class="fas fa-print me-1"></span> Print
                    </button>
                </div>
            </div>

            <!-- Filter Bar -->
            <div class="pda-card p-3 mb-3 no-print">
                <div class="d-flex flex-wrap align-items-end gap-3">
                    <div>
                        <label class="form-label mb-1 fw-bold text-uppercase" style="font-size: 0.68rem; color: #64748b;">As-At Date</label>
                        <select id="selectAsAtDate" class="form-select form-select-sm" style="min-width: 150px; border-radius: 9px;"></select>
                    </div>

                    <div>
                        <label class="form-label mb-1 fw-bold text-uppercase d-block" style="font-size: 0.68rem; color: #64748b;">Compare With</label>
                        <div class="pda-pill-group" id="compareGroup">
                            <button type="button" class="pda-pill active" data-compare="NONE">None</button>
                            <button type="button" class="pda-pill" data-compare="PREV_DAY">Previous Day</button>
                            <button type="button" class="pda-pill" data-compare="PREV_MONTH">Previous Month</button>
                        </div>
                    </div>

                    <div class="flex-grow-1" style="min-width: 260px; max-width: 460px;">
                        <label class="form-label mb-1 fw-bold text-uppercase" style="font-size: 0.68rem; color: #64748b;">Device Finance Products (Optional)</label>
                        <select id="selectProducts" multiple></select>
                    </div>

                    <div>
                        <button type="button" id="btnRefresh" class="btn btn-sm btn-primary fw-semibold px-3" style="height: 36px; border-radius: 9px;">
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
                <div class="pda-sheet-title">
                    <h5>Fintrex Finance PLC</h5>
                    <div class="sub1">Portfolio DPD Analysis</div>
                    <div class="sub2" id="sheetScopeSub">Device Finance Products</div>
                </div>

                <div class="d-flex flex-wrap justify-content-between align-items-center mb-2" style="font-size: 0.8rem; color: #334155;">
                    <div>
                        <strong>As at <span id="sheetAsAtDate">-</span></strong>
                        <span id="sheetCompareBadge" class="badge bg-soft-primary text-primary ms-2 d-none"></span>
                    </div>
                    <div>Report Generated by - <strong id="sheetGenBy">-</strong></div>
                </div>

                <div class="table-responsive">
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
                                <th>181&amp;Above</th>
                                <th>LEGAL</th>
                                <th>Total</th>
                                <th>NPL%</th>
                                <th>Collection</th>
                            </tr>
                        </thead>
                        <tbody id="pdaTableBody">
                            <tr><td colspan="13" class="text-center text-muted py-4">Loading Portfolio DPD Analysis...</td></tr>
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
        'legal_amt', 'total_amt', 'npl_pct', 'collection_amt'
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

    function loadReport() {
        clearError();
        $('#pdaTableBody').html('<tr><td colspan="13" class="text-center text-muted py-4">Loading Portfolio DPD Analysis...</td></tr>');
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

                const selNames = productChoices ? productChoices.getValue().map(x => x.label) : [];
                $('#sheetScopeSub').text(selNames.length ? selNames.join(', ') : 'All Device Finance Products');

                if (data.compareDate) {
                    const modeLbl = data.compareMode === 'PREV_MONTH' ? 'Prev Month' : 'Prev Day';
                    $('#sheetCompareBadge').text('Comparing ' + modeLbl + ': ' + data.compareDate).removeClass('d-none');
                } else {
                    $('#sheetCompareBadge').addClass('d-none');
                }

                renderComparisonStrip(data);

                const rows = data.rows || [];
                if (!rows.length) {
                    $('#pdaTableBody').html('<tr><td colspan="13" class="text-center text-muted py-4">No portfolio records found for the selected filters.</td></tr>');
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
                    '<td>' + fmtPct(p.total_amt) + '</td>' +
                    '<td></td><td></td></tr>';

                $('#pdaTableBody').html(html);
            })
            .catch(err => {
                showError('Unable to load Portfolio DPD Analysis: ' + err.message);
                $('#pdaTableBody').html('<tr><td colspan="13" class="text-center text-danger py-4">Failed to load data.</td></tr>');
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
            loadReport();
        });

        $('#selectAsAtDate').on('change', loadReport);
        $('#btnRefresh').on('click', loadReport);
        $('#btnExportExcel').on('click', function () {
            window.location.href = CTX + '/api/portfolio-dpd-analysis/export?' + buildQueryParams();
        });

        // Load metadata (available portfolio dates + products)
        fetch(CTX + '/api/portfolio-dpd-analysis/metadata')
            .then(r => r.json())
            .then(meta => {
                allProducts = meta.products || [];
                const dates = meta.dates || [];
                const dtSel = $('#selectAsAtDate');
                dtSel.empty();
                dates.forEach(d => dtSel.append($('<option>').val(d).text(d)));
                populateProductDropdown();
                loadReport();
            })
            .catch(err => showError('Unable to load report metadata: ' + err.message));
    });
</script>
</body>
</html>
