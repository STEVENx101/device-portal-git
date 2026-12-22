<%@page contentType="text/html" pageEncoding="UTF-8" %>
    <!DOCTYPE html>
    <html lang="en-US" dir="ltr">

    <head>
        <meta charset="utf-8">
        <meta http-equiv="X-UA-Compatible" content="IE=edge">
        <meta name="viewport" content="width=device-width, initial-scale=1">

        <title>Fintrex | Device Finance Analytics Dashboard</title>

        <link rel="apple-touch-icon" sizes="180x180"
            href="${pageContext.request.contextPath}/assets/img/favicons/apple-touch-icon.png">
        <link rel="icon" type="image/png" sizes="32x32"
            href="${pageContext.request.contextPath}/assets/img/favicons/favicon-32x32.png">
        <link rel="icon" type="image/png" sizes="16x16"
            href="${pageContext.request.contextPath}/assets/img/favicons/favicon-16x16.png">
        <link rel="shortcut icon" type="image/x-icon"
            href="${pageContext.request.contextPath}/assets/img/favicons/favicon.ico">
        <link rel="manifest" href="${pageContext.request.contextPath}/assets/img/favicons/manifest.json">
        <meta name="msapplication-TileImage"
            content="${pageContext.request.contextPath}/assets/img/favicons/mstile-150x150.png">
        <meta name="theme-color" content="#ffffff">
        <script src="${pageContext.request.contextPath}/assets/js/config.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/simplebar/simplebar.min.js"></script>

        <link rel="preconnect" href="https://fonts.gstatic.com/">
        <link
            href="https://fonts.googleapis.com/css2?family=Plus+Jakarta+Sans:wght@300;400;500;600;700;800&display=swap"
            rel="stylesheet">
        <link href="${pageContext.request.contextPath}/vendors/simplebar/simplebar.min.css" rel="stylesheet">
        <link href="${pageContext.request.contextPath}/assets/css/theme-rtl.min.css" rel="stylesheet" id="style-rtl">
        <link href="${pageContext.request.contextPath}/assets/css/theme.min.css" rel="stylesheet" id="style-default">
        <link href="${pageContext.request.contextPath}/assets/css/user-rtl.min.css" rel="stylesheet"
            id="user-style-rtl">
        <link href="${pageContext.request.contextPath}/assets/css/user.min.css" rel="stylesheet"
            id="user-style-default">

        <!-- Chart.js and Datalabels for premium analytics rendering -->
        <script src="https://cdn.jsdelivr.net/npm/chart.js"></script>
        <script src="https://cdn.jsdelivr.net/npm/chartjs-plugin-datalabels@2"></script>
        <script>
            const isDark = document.documentElement.classList.contains('dark');
            Chart.defaults.font.family = "'Plus Jakarta Sans', sans-serif";
            Chart.defaults.font.weight = '600';
            Chart.defaults.color = isDark ? "#94a3b8" : "#475569";

            // Register ChartDataLabels globally
            Chart.register(ChartDataLabels);

            // Set global datalabels default values to display directly on charts
            Chart.defaults.plugins.datalabels.color = isDark ? "#f8fafc" : "#1e293b";
            Chart.defaults.plugins.datalabels.display = true;
            Chart.defaults.plugins.datalabels.anchor = 'end';
            Chart.defaults.plugins.datalabels.align = 'end';
            Chart.defaults.plugins.datalabels.offset = 4;
            Chart.defaults.plugins.datalabels.font = {
                family: "'Plus Jakarta Sans', sans-serif",
                weight: 'bold',
                size: 9
            };
        </script>

        <script>
            var linkRTL = document.getElementById('style-rtl');
            var userLinkRTL = document.getElementById('user-style-rtl');
            linkRTL.setAttribute('disabled', true);
            userLinkRTL.setAttribute('disabled', true);
        </script>

        <style>
            body,
            .main,
            p,
            div,
            span,
            select,
            input,
            button,
            textarea,
            .card-value,
            .card-detail-text,
            h4,
            h3,
            h5,
            .fs--1,
            .fs--2 {
                font-family: 'Plus Jakarta Sans', sans-serif !important;
            }

            h1,
            h2,
            h3,
            h4,
            h5,
            h6,
            .fw-bold,
            .fw-extrabold,
            .card-title-sub,
            .section-title,
            .navbar-brand {
                font-family: 'Plus Jakarta Sans', sans-serif !important;
                letter-spacing: -0.02em;
            }

            .kpi-card {
                transition: transform 0.2s, box-shadow 0.2s;
                border: 1px solid rgba(226, 232, 240, 0.6) !important;
                background: #ffffff !important;
                border-radius: 6px !important;
            }

            html.dark .kpi-card {
                background: rgba(15, 23, 42, 0.4) !important;
                border: 1px solid rgba(255, 255, 255, 0.05) !important;
            }

            .kpi-card:hover {
                transform: translateY(-1px);
                box-shadow: 0 4px 12px rgba(99, 102, 241, 0.08) !important;
            }

            .card-title-sub {
                font-size: 0.62rem;
                font-weight: 700;
                text-transform: uppercase;
                letter-spacing: 0.06em;
                color: #64748b !important;
            }

            .card-value {
                font-size: 1.15rem;
                font-weight: 800;
                margin-top: 0.25rem;
                letter-spacing: -0.02em;
            }

            .card-detail-text {
                font-size: 0.62rem;
                font-weight: 600;
                margin-top: 0.15rem;
                color: #94a3b8 !important;
            }

            .chart-container {
                position: relative;
                width: 100%;
            }

            .dashboard-content {
                overflow-y: auto !important;
                overflow-x: hidden !important;
                height: auto !important;
                max-height: none !important;
                padding: 10px !important;
                padding-bottom: 60px !important;
            }

            .card {
                border-radius: 6px !important;
                border: 1px solid rgba(226, 232, 240, 0.6) !important;
            }

            html.dark .card {
                background: rgba(15, 23, 42, 0.4) !important;
                border: 1px solid rgba(255, 255, 255, 0.05) !important;
            }

            .npl-highlight-card {
                border-radius: 6px !important;
                padding: 10px 14px !important;
            }

            .highlight-label {
                font-size: 0.6rem;
                font-weight: 700;
                text-transform: uppercase;
                letter-spacing: 0.05em;
            }

            .highlight-name {
                font-size: 0.9rem;
                font-weight: 800;
                margin: 2px 0;
            }

            .highlight-stat {
                font-size: 0.62rem;
                font-weight: 600;
            }

            .section-title {
                font-family: 'Outfit', sans-serif !important;
                font-size: 0.7rem;
                font-weight: 700;
                text-transform: uppercase;
                letter-spacing: 0.08em;
                color: #6366f1;
                margin-bottom: 6px;
                display: flex;
                align-items: center;
                gap: 6px;
            }

            html.dark .section-title {
                color: #f59e0b;
            }

            .section-title::after {
                content: '';
                flex: 1;
                height: 1px;
                background: linear-gradient(90deg, rgba(99, 102, 241, 0.15), transparent);
            }

            .glass-card {
                background: rgba(255, 255, 255, 0.75) !important;
                backdrop-filter: blur(12px) !important;
                -webkit-backdrop-filter: blur(12px) !important;
                border: 1px solid rgba(226, 232, 240, 0.8) !important;
                box-shadow: 0 4px 15px rgba(0, 0, 0, 0.03) !important;
                transition: transform 0.25s ease, box-shadow 0.25s ease, border-color 0.25s ease !important;
                cursor: pointer;
            }

            html.dark .glass-card {
                background: rgba(15, 23, 42, 0.45) !important;
                border: 1px solid rgba(255, 255, 255, 0.08) !important;
                box-shadow: 0 10px 30px rgba(0, 0, 0, 0.25) !important;
            }

            .glass-card:hover {
                transform: translateY(-2px);
                box-shadow: 0 8px 24px rgba(99, 102, 241, 0.12) !important;
                border-color: rgba(99, 102, 241, 0.3) !important;
            }
            .dashboard-content {
                display: flex !important;
                flex-direction: column !important;
                gap: 6px;
                padding-top: 6px !important;
                padding-bottom: 6px !important;
            }
            .dashboard-content #row-1-kpi {
                flex: 0 0 auto;
            }
            .dashboard-content #row-2-charts {
                flex: 1 1 0;
                min-height: 230px;
            }
            .dashboard-content #row-2-charts > div,
            .dashboard-content #row-3-container > div {
                display: flex;
                flex-direction: column;
            }
            .dashboard-content #row-2-charts .card,
            .dashboard-content #row-3-container .card {
                flex: 1 1 auto;
                display: flex;
                flex-direction: column;
            }
            .dashboard-content #row-2-charts .card-body,
            .dashboard-content #row-3-container .card-body {
                flex: 1 1 auto;
                display: flex;
                flex-direction: column;
                min-height: 0;
            }
            .dashboard-content #row-2-charts .dash-chart-box {
                flex: 1 1 auto !important;
                height: auto !important;
                min-height: 190px;
                position: relative;
                width: 100%;
            }
            .dashboard-content #row-3-container {
                flex: 1.35 1 0;
                min-height: 300px;
            }
            .dashboard-content #row-3-container .dash-row3-box {
                flex: 1 1 auto !important;
                height: auto !important;
                min-height: 240px;
                position: relative;
                width: 100%;
            }
        </style>
    </head>

    <body>
        <main class="main" id="top">
            <div class="container-fluid" data-layout="container">
                <script>
                    var container = document.querySelector('[data-layout]');
                    if (container) {
                        container.classList.remove('container');
                        container.classList.add('container-fluid');
                    }
                </script>
                <%@include file="../jspf/navbar.jspf" %>

                    <div class="content dashboard-content" style="position: relative;">
                        <!-- Dashboard Loading Overlay -->
                        <div id="dashboardLoader" style="display: none; position: absolute; top: 0; left: 0; width: 100%; height: 100%; background: rgba(255, 255, 255, 0.75); z-index: 9999; align-items: center; justify-content: center; flex-direction: column; border-radius: 8px;">
                            <div class="spinner-border text-primary mb-2" role="status" style="width: 2.5rem; height: 2.5rem;">
                                <span class="visually-hidden">Loading...</span>
                            </div>
                            <div class="fw-bold text-primary fs--1">Updating dashboard data for selected month...</div>
                        </div>
                        <%@include file="../jspf/topbar.jspf" %>

                            <!-- Header Area -->
                            <div class="d-flex align-items-center justify-content-between mb-2 pb-1 border-bottom">
                                <div class="d-flex align-items-center gap-3">
                                    <h4 class="mb-0 text-primary fw-bold" style="font-size: 1.25rem;">Device Finance
                                        Analytics Dashboard</h4>
                                </div>
                                <div class="d-flex align-items-center gap-3">
                                    <div class="d-flex align-items-center gap-2"
                                        style="border-right: 1px solid rgba(226, 232, 240, 0.8); padding-right: 10px;">
                                        <span class="text-muted fs--2 fw-semi-bold"><i
                                                class="fas fa-filter me-1"></i>Product:</span>
                                        <select class="form-select form-select-sm fw-bold text-primary"
                                            id="productFilterSelect" onchange="onProductChange()"
                                            style="font-size: 0.75rem; padding: 2px 25px 2px 10px; width: auto; border-radius: 4px; border: 1px solid #cbd5e1; cursor: pointer;">
                                            <option value="MF" selected>Mobile Finance (MF)</option>
                                            <option value="LF">Laptop Finance (LF)</option>
                                            <option value="TF">Travel Finance (TF)</option>
                                            <option value="TVF">TV Finance (TVF)</option>
                                        </select>
                                    </div>
                                    <div class="d-flex align-items-center gap-2"
                                        style="border-right: 1px solid rgba(226, 232, 240, 0.8); padding-right: 10px;">
                                        <span class="text-muted fs--2 fw-semi-bold"><i
                                                class="fas fa-calendar-alt me-1"></i>Month:</span>
                                        <input type="month" class="form-control form-control-sm fw-bold text-primary"
                                            id="monthFilterInput" onchange="onMonthChange()"
                                            style="font-size: 0.75rem; padding: 2px 8px; width: auto; border-radius: 4px; border: 1px solid #cbd5e1; cursor: pointer;">
                                    </div>
                                    <div class="text-muted fs--2 fw-semi-bold" id="sync-time-badge"
                                        style="border-right: 1px solid rgba(226, 232, 240, 0.8); padding-right: 10px;">
                                        Last Synced: <span class="fw-bold text-dark dark__text-white"
                                            id="last-sync-timestamp">Loading...</span>
                                    </div>
                                    <button class="btn btn-sm btn-primary d-flex align-items-center gap-1 fw-bold"
                                        id="btn-sync-now" onclick="triggerManualSync()"
                                        style="font-size: 0.68rem; padding: 4px 10px; border-radius: 4px;">
                                        <i class="fas fa-sync-alt" id="sync-icon"></i> <span id="sync-btn-text">Sync
                                            Now</span>
                                    </button>
                                </div>
                            </div>

                            <!-- Row 1: KPI Cards (6 Cards) -->
                            <div class="row g-2 mb-1" id="row-1-kpi">
                                <!-- 1. Month Disbursement -->
                                <div class="col-lg col-md-3 col-sm-6">
                                    <div class="card kpi-card shadow-sm h-100"
                                        style="border-left: 3px solid #6366f1 !important; cursor: pointer; transition: all 0.2s ease-in-out;">
                                        <div class="card-body p-2 d-flex flex-column justify-content-between">
                                            <div>
                                                <span class="card-title-sub text-muted">MONTH DISBURSEMENT</span>
                                                <div class="card-value text-primary" id="kpi-month-amount">0.00 Mn</div>
                                                <div class="card-detail-text text-muted" id="kpi-month-count">0 Accounts
                                                </div>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                                <!-- YTD Business KPI Card -->
                                <div class="col-lg col-md-3 col-sm-6">
                                    <div class="card kpi-card shadow-sm h-100"
                                        style="border-left: 3px solid #3b82f6 !important; cursor: pointer; transition: all 0.2s ease-in-out;">
                                        <div class="card-body p-2 d-flex flex-column justify-content-between">
                                            <div>
                                                <span class="card-title-sub text-muted">YTD BUSINESS</span>
                                                <div class="card-value text-info" id="kpi-ytd-amount">0.00 Mn</div>
                                                <div class="card-detail-text text-muted" id="kpi-ytd-count">0 Accounts
                                                </div>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                                <!-- Overall Business KPI Card -->
                                <div class="col-lg col-md-3 col-sm-6">
                                    <div class="card kpi-card shadow-sm h-100"
                                        style="border-left: 3px solid #8b5cf6 !important; cursor: pointer; transition: all 0.2s ease-in-out;">
                                        <div class="card-body p-2 d-flex flex-column justify-content-between">
                                            <div>
                                                <span class="card-title-sub text-muted">OVERALL BUSINESS</span>
                                                <div class="card-value text-secondary" id="kpi-overall-amount">0.00 Mn
                                                </div>
                                                <div class="card-detail-text text-muted" id="kpi-overall-count">0
                                                    Accounts</div>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                                <!-- 2. Active Portfolio -->
                                <div class="col-lg col-md-3 col-sm-6">
                                    <div class="card kpi-card shadow-sm h-100"
                                        style="border-left: 3px solid #10b981 !important; cursor: pointer; transition: all 0.2s ease-in-out;">
                                        <div class="card-body p-2 d-flex flex-column justify-content-between">
                                            <div>
                                                <span class="card-title-sub text-muted">ACTIVE PORTFOLIO</span>
                                                <div class="card-value text-success" id="kpi-portfolio-amount">0.00 Mn
                                                </div>
                                                <div class="card-detail-text text-muted" id="kpi-portfolio-count">0
                                                    Accounts</div>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                                <!-- 3. DPD 0 Portfolio -->
                                <div class="col-lg col-md-3 col-sm-6">
                                    <div class="card kpi-card shadow-sm h-100"
                                        style="border-left: 3px solid #2563eb !important; cursor: pointer; transition: all 0.2s ease-in-out;">
                                        <div class="card-body p-2 d-flex flex-column justify-content-between">
                                            <div>
                                                <div class="d-flex align-items-center justify-content-between">
                                                    <span class="card-title-sub text-muted">DPD 0 PORTFOLIO</span>
                                                    <span class="badge rounded-pill badge-soft-primary" id="kpi-dpd-zero-pct"
                                                        style="font-size: 0.62rem; padding: 2px 5px;">0.00%</span>
                                                </div>
                                                <div class="card-value text-primary" id="kpi-dpd-zero-amount">0.00 Mn
                                                </div>
                                                <div class="card-detail-text text-muted" id="kpi-dpd-zero-count">0
                                                    Accounts (0.00%)</div>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                                <!-- 4. Arrears Portfolio (was DPD Arrears) -->
                                <div class="col-lg col-md-3 col-sm-6">
                                    <div class="card kpi-card shadow-sm h-100"
                                        style="border-left: 3px solid #dc2626 !important; cursor: pointer; transition: all 0.2s ease-in-out;">
                                        <div class="card-body p-2 d-flex flex-column justify-content-between">
                                            <div>
                                                <div class="d-flex align-items-center justify-content-between">
                                                    <span class="card-title-sub text-muted">Arrears Portfolio</span>
                                                    <span class="badge rounded-pill badge-soft-danger" id="kpi-perf-arrears-pct"
                                                        style="font-size: 0.62rem; padding: 2px 5px;">0.00%</span>
                                                </div>
                                                <div class="card-value text-danger" id="kpi-perf-arrears-amount">0.00 Mn
                                                </div>
                                                <div class="card-detail-text text-muted" id="kpi-perf-arrears-count">0
                                                    Accounts (0.00%)</div>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                                <!-- 5. NPL Exposure -->
                                <div class="col-lg col-md-3 col-sm-6">
                                    <div class="card kpi-card shadow-sm h-100"
                                        style="border-left: 3px solid #ef4444 !important; cursor: pointer; transition: all 0.2s ease-in-out;">
                                        <div class="card-body p-2 d-flex flex-column justify-content-between">
                                            <div>
                                                <div class="d-flex align-items-center justify-content-between">
                                                    <span class="card-title-sub text-muted">NPL PORTFOLIO</span>
                                                    <span class="badge rounded-pill badge-soft-danger" id="kpi-npl-pct"
                                                        style="font-size: 0.62rem; padding: 2px 5px;">0.00%</span>
                                                </div>
                                                <div class="card-value text-danger" id="kpi-npl-exposure">0.00 Mn</div>
                                                <div class="card-detail-text text-muted" id="kpi-npl-count">0 Accounts (0.00%)
                                                </div>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                                <!-- 6. Settled Month -->
                                <div class="col-lg col-md-3 col-sm-6">
                                    <div class="card kpi-card shadow-sm h-100"
                                        style="border-left: 3px solid #f59e0b !important; cursor: pointer; transition: all 0.2s ease-in-out;">
                                        <div class="card-body p-2 d-flex flex-column justify-content-between">
                                            <div>
                                                <span class="card-title-sub text-muted">SETTLED MONTH</span>
                                                <div class="card-value text-warning" id="kpi-settled-amount">0.00 Mn
                                                </div>
                                                <div class="card-detail-text text-muted" id="kpi-settled-count">0
                                                    Accounts</div>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            </div>


                            <!-- Row 2: Charts (Disbursements, DPD Status, and Daily Disbursements) -->
                            <div class="row g-2 mb-1" id="row-2-charts">
                                <!-- Left: Month-Wise Disbursements (1/3 width) -->
                                <div class="col-lg-4 col-12">
                                    <div class="card shadow-sm h-100">
                                        <div class="card-body p-2">
                                            <div class="fs--2 fw-semi-bold text-muted mb-1"><i
                                                    class="fas fa-chart-line me-1"></i>Month-Wise Disbursements</div>
                                            <div class="dash-chart-box">
                                                <canvas id="businessChart"></canvas>
                                            </div>
                                        </div>
                                    </div>
                                </div>

                                <!-- Middle: Daily Disbursements (Past 7 Days / Selected Month) (1/3 width) -->
                                <div class="col-lg-4 col-12">
                                    <div class="card shadow-sm h-100">
                                        <div class="card-body p-2">
                                            <div class="fs--2 fw-semi-bold text-muted mb-1 text-truncate" id="dailyDisbursementsTitle"><i
                                                    class="fas fa-money-check-alt me-1"></i><span id="dailyDisbursementsTitleText">Daily Disbursements (Past 7 Days)</span></div>
                                            <div class="dash-chart-box">
                                                <canvas id="vendorPaymentsChart"></canvas>
                                            </div>
                                        </div>
                                    </div>
                                </div>

                                <!-- Right: DPD Status (Overdue Portfolio) (1/3 width) -->
                                <div class="col-lg-4 col-12">
                                    <div class="card shadow-sm h-100">
                                        <div class="card-body p-2">
                                            <div class="fs--2 fw-semi-bold text-muted mb-1"><i
                                                    class="fas fa-chart-bar me-1"></i>DPD Status (Overdue Portfolio)
                                            </div>
                                            <div class="dash-chart-box">
                                                <canvas id="dpdComparisonChart"></canvas>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            </div>



                            <!-- Row 3: Risk & Performance Charts (All 5 cards side-by-side, vertical content orientation) -->
                            <!-- Row 3: Risk & Performance Charts (All 5 cards side-by-side in 1 row) -->
                            <div class="row g-2 mb-0 d-flex" id="row-3-container" style="flex-wrap: nowrap !important;">
                                <!-- Card 1: Mobile Arrears: Lock vs Unlock -->
                                <div id="mobile-lock-arrears-card" style="flex: 0 0 14%; max-width: 14%; min-width: 0;">
                                    <div class="card glass-card h-100">
                                        <div class="card-body p-2">
                                            <div class="fs--2 fw-semi-bold text-muted mb-2 text-truncate"><i
                                                    class="fas fa-lock me-1"></i>Mobile Arrears: Lock vs Unlock</div>
                                            <div class="dash-row3-box">
                                                <canvas id="mobileLockArrearsChart"></canvas>
                                            </div>
                                        </div>
                                    </div>
                                </div>

                                <!-- Card 2: Transaction Channels -->
                                <div id="transaction-channels-card" style="flex: 0 0 26%; max-width: 26%; min-width: 0;">
                                    <div class="card glass-card h-100">
                                        <div class="card-body p-2">
                                            <div class="fs--2 fw-semi-bold text-muted mb-2 text-truncate"><i
                                                    class="fas fa-list me-1"></i>Transaction Channels</div>
                                            <div class="dash-row3-box" style="overflow-y: auto;">
                                                <table class="table table-sm table-striped fs--2 mb-0"
                                                    id="transactionChannelTable" style="font-size: 0.7rem; table-layout: fixed; width: 100%;">
                                                    <colgroup>
                                                        <col style="width: 38%;">
                                                        <col style="width: 27%;">
                                                        <col style="width: 35%;">
                                                    </colgroup>
                                                    <thead class="bg-200">
                                                        <tr>
                                                            <th class="text-truncate" style="max-width: 0;" title="Channel">Channel</th>
                                                            <th class="text-end text-truncate" style="max-width: 0;" title="Payments">Payments</th>
                                                            <th class="text-end text-truncate" style="max-width: 0;" title="Amount">Amount</th>
                                                        </tr>
                                                    </thead>
                                                    <tbody id="transactionChannelTableBody">
                                                        <tr>
                                                            <td colspan="3" class="text-center text-muted">Loading...
                                                            </td>
                                                        </tr>
                                                    </tbody>
                                                </table>
                                            </div>
                                        </div>
                                    </div>
                                </div>

                                <!-- Card 3: Matured vs Non-Matured -->
                                <div id="matured-np-card" style="flex: 0 0 14%; max-width: 14%; min-width: 0;">
                                    <div class="card glass-card h-100">
                                        <div class="card-body p-2 d-flex flex-column justify-content-between">
                                            <div>
                                                <div class="fs--2 fw-semi-bold text-muted mb-2 text-truncate"><i
                                                        class="fas fa-history me-1"></i>Matured vs Non-Matured</div>
                                                <div class="row g-1 align-items-center text-center">
                                                    <div class="col-12 mb-2">
                                                        <div class="fw-semi-bold text-muted"
                                                            style="font-size: 0.55rem; margin-bottom: 2px;">Matured
                                                        </div>
                                                        <div style="height: 100px; position: relative; width: 100%;">
                                                            <canvas id="maturedChart"></canvas>
                                                        </div>
                                                    </div>
                                                    <div class="col-12">
                                                        <div class="fw-semi-bold text-muted"
                                                            style="font-size: 0.55rem; margin-bottom: 2px;">Non-Matured
                                                        </div>
                                                        <div style="height: 100px; position: relative; width: 100%;">
                                                            <canvas id="nonMaturedChart"></canvas>
                                                        </div>
                                                    </div>
                                                </div>
                                            </div>
                                        </div>
                                    </div>
                                </div>

                                <!-- Card 4: Device Security Status (Interactive Provider Tabs + 2 Paired Ratio Bars) -->
                                <div id="device-security-status-card" style="flex: 0 0 20%; max-width: 20%; min-width: 0;">
                                    <div class="card glass-card h-100">
                                        <div class="card-body p-2 d-flex flex-column justify-content-between">
                                            <div>
                                                <div class="fs--2 fw-semi-bold text-muted mb-2 d-flex justify-content-between align-items-center">
                                                    <span><i class="fas fa-hdd me-1"></i>Device Security Status</span>
                                                    <span class="mobile-sec-col badge bg-soft-primary text-primary" id="sec-active-total" style="font-size: 0.58rem;">0</span>
                                                </div>

                                                <!-- Interactive Provider Filter Tabs (Mobile) -->
                                                <div class="mobile-sec-col d-flex gap-1 mb-2" id="secProviderTabs" style="background: #f1f5f9; padding: 3px; border-radius: 8px;">
                                                    <button type="button" class="btn btn-sm flex-fill py-0 px-1 sec-tab-btn active" data-provider="all" style="font-size: 0.6rem; font-weight: 700; border-radius: 6px; border: none; background: #6366f1; color: #fff;">All</button>
                                                    <button type="button" class="btn btn-sm flex-fill py-0 px-1 sec-tab-btn" data-provider="knox" title="Knox" style="font-size: 0.6rem; font-weight: 700; border-radius: 6px; border: none; background: transparent; color: #6b21a8;">Knox</button>
                                                    <button type="button" class="btn btn-sm flex-fill py-0 px-1 sec-tab-btn" data-provider="datacultr" title="Datacultr" style="font-size: 0.6rem; font-weight: 700; border-radius: 6px; border: none; background: transparent; color: #b45309;">DataC</button>
                                                    <button type="button" class="btn btn-sm flex-fill py-0 px-1 sec-tab-btn" data-provider="trustonic" title="Trustonic" style="font-size: 0.6rem; font-weight: 700; border-radius: 6px; border: none; background: transparent; color: #0369a1;">Trust</button>
                                                </div>

                                                <div class="row g-1 align-items-center">
                                                    <div class="col-12 mobile-sec-col px-1 py-1" style="min-height: 185px;">
                                                        <!-- Bar 1: Lock Status (Locked vs Unlocked) -->
                                                        <div class="mb-3 text-start">
                                                            <div class="d-flex justify-content-between align-items-center mb-1" style="font-size: 0.62rem;">
                                                                <span class="fw-bold" style="color: #dc2626;"><i class="fas fa-lock me-1"></i>Locked: <span id="lbl-sec-locked">0</span></span>
                                                                <span class="fw-bold" style="color: #059669;"><i class="fas fa-unlock me-1"></i>Unlocked: <span id="lbl-sec-unlocked">0</span></span>
                                                            </div>
                                                            <div class="progress" style="height: 22px; border-radius: 6px; font-size: 0.68rem; font-weight: 700; background: #e2e8f0;">
                                                                <div id="bar-sec-locked" class="progress-bar" role="progressbar" style="width: 0%; background-color: #ef4444 !important;"></div>
                                                                <div id="bar-sec-unlocked" class="progress-bar" role="progressbar" style="width: 0%; background-color: #10b981 !important;"></div>
                                                            </div>
                                                        </div>

                                                        <!-- Bar 2: Portfolio Health (Performing vs Non-Performing) -->
                                                        <div class="mb-3 text-start">
                                                            <div class="d-flex justify-content-between align-items-center mb-1" style="font-size: 0.62rem;">
                                                                <span class="fw-bold" style="color: #4f46e5;">Performing: <span id="lbl-sec-perf">0</span></span>
                                                                <span class="fw-bold" style="color: #d97706;">Non-Perf: <span id="lbl-sec-np">0</span></span>
                                                            </div>
                                                            <div class="progress" style="height: 22px; border-radius: 6px; font-size: 0.68rem; font-weight: 700; background: #e2e8f0;">
                                                                <div id="bar-sec-perf" class="progress-bar" role="progressbar" style="width: 0%; background-color: #6366f1 !important;"></div>
                                                                <div id="bar-sec-np" class="progress-bar" role="progressbar" style="width: 0%; background-color: #f59e0b !important;"></div>
                                                            </div>
                                                        </div>

                                                        <!-- Provider Count Summary Strip -->
                                                        <div class="d-flex justify-content-between text-center gap-1 pt-1">
                                                            <div class="flex-fill rounded-2 py-1 px-1" style="background: rgba(138,43,226,0.08);">
                                                                <div style="font-size: 0.56rem; font-weight: 700; color: #7c3aed;">KNOX</div>
                                                                <div id="cnt-prov-knox" style="font-size: 0.7rem; font-weight: 800; color: #1e293b;">0</div>
                                                            </div>
                                                            <div class="flex-fill rounded-2 py-1 px-1" style="background: rgba(245,158,11,0.10);">
                                                                <div style="font-size: 0.56rem; font-weight: 700; color: #d97706;">DATAC</div>
                                                                <div id="cnt-prov-dc" style="font-size: 0.7rem; font-weight: 800; color: #1e293b;">0</div>
                                                            </div>
                                                            <div class="flex-fill rounded-2 py-1 px-1" style="background: rgba(14,165,233,0.10);">
                                                                <div style="font-size: 0.56rem; font-weight: 700; color: #0284c7;">TRUST</div>
                                                                <div id="cnt-prov-tr" style="font-size: 0.7rem; font-weight: 800; color: #1e293b;">0</div>
                                                            </div>
                                                        </div>
                                                    </div>
                                                    <div class="col-12 laptop-sec-col mb-2" style="display: none;">
                                                        <div class="fw-semi-bold text-muted"
                                                            style="font-size: 0.55rem; margin-bottom: 2px;">Laptops
                                                            Performing</div>
                                                        <div style="height: 100px; position: relative; width: 100%;">
                                                            <canvas id="laptopPerformingChart"></canvas>
                                                        </div>
                                                    </div>
                                                    <div class="col-12 laptop-sec-col" style="display: none;">
                                                        <div class="fw-semi-bold text-muted"
                                                            style="font-size: 0.55rem; margin-bottom: 2px;">Laptops Lock
                                                        </div>
                                                        <div style="height: 100px; position: relative; width: 100%;">
                                                            <canvas id="laptopLockChart"></canvas>
                                                        </div>
                                                    </div>
                                                </div>
                                            </div>
                                            <div class="text-center text-700 fw-bold mt-2 border-top pt-2"
                                                id="device-sec-text" style="font-size: 0.6rem; line-height: 1.2; white-space: normal; word-break: break-word;">
                                                Totals:Perf: 0 (0%) | Non-Perf: 0 (0%)<br>Locked: 0 (0%) | Unlocked: 0 (0%)
                                            </div>
                                        </div>
                                    </div>
                                </div>

                                <!-- Card 5: Payments Status-Wise -->
                                <div id="payments-status-wise-card" style="flex: 0 0 26%; max-width: 26%; min-width: 0;">
                                    <div class="card glass-card h-100">
                                        <div class="card-body p-2 d-flex flex-column justify-content-between">
                                            <div>
                                                <div class="d-flex justify-content-between align-items-center mb-2">
                                                    <div class="fs--2 fw-semi-bold text-muted"><i
                                                            class="fas fa-hand-holding-usd me-1"></i>Payments
                                                        Status-Wise</div>
                                                </div>
                                            <div class="dash-row3-box" style="overflow-y: auto;">
                                                <table class="table table-sm table-striped fs--2 mb-0"
                                                    id="paymentsStatusTable" style="font-size: 0.7rem; table-layout: fixed; width: 100%;">
                                                        <colgroup>
                                                            <col style="width: 34%;">
                                                            <col style="width: 22%;">
                                                            <col style="width: 22%;">
                                                            <col style="width: 22%;">
                                                        </colgroup>
                                                        <thead class="bg-200">
                                                            <tr>
                                                                <th class="text-truncate" style="max-width: 0;" title="Month">Month</th>
                                                                <th class="text-end text-truncate" style="max-width: 0;" title="Success">Success</th>
                                                                <th class="text-end text-truncate" style="max-width: 0;" title="Pending">Pending</th>
                                                                <th class="text-end text-truncate" style="max-width: 0;" title="Failed">Failed</th>
                                                            </tr>
                                                        </thead>
                                                        <tbody id="paymentsStatusTableBody">
                                                            <tr>
                                                                <td colspan="4" class="text-center text-muted">
                                                                    Loading...</td>
                                                            </tr>
                                                        </tbody>
                                                    </table>
                                                </div>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            </div>
                    </div>
            </div>
            </div>
            </div>
            </div>
            <!-- ======================== SCRIPTS ======================== -->
            <script>
                // Global chart instances to allow clean redrawing without hover issues
                const activeCharts = {};
                const clientDashboardCache = {};
                let isPrefetching = false;
                let selectedProduct = 'MF';
                let selectedMonth = '';

                function fetchCached(url) {
                    if (clientDashboardCache[url]) {
                        return Promise.resolve(clientDashboardCache[url]);
                    }
                    return fetch(url)
                        .then(checkApiResponse)
                        .then(data => {
                            clientDashboardCache[url] = data;
                            return data;
                        });
                }

                function getSingleMonthQueryParams() {
                    let params = [];
                    if (selectedProduct) params.push('product=' + encodeURIComponent(selectedProduct));
                    if (selectedMonth) params.push('month=' + encodeURIComponent(selectedMonth));
                    return params.length ? '?' + params.join('&') : '';
                }

                function onMonthChange() {
                    selectedMonth = document.getElementById('monthFilterInput').value;
                    isPrefetching = false;
                    loadDashboardData();
                }

                const formatLKR = (val) => {
                    const millions = val / 1000000;
                    return new Intl.NumberFormat('en-US', {
                        minimumFractionDigits: 2,
                        maximumFractionDigits: 2
                    }).format(millions) + " Mn";
                };

                const formatNum = (val) => {
                    return new Intl.NumberFormat().format(val);
                };

                // Helper: build horizontal bar chart with direct data labels
                function buildHorizontalBar(canvasId, labels, amounts, gradientStart, gradientEnd, borderColor, isCollected, counts) {
                    destroyChart(canvasId);
                    const ctx = document.getElementById(canvasId).getContext('2d');
                    activeCharts[canvasId] = new Chart(ctx, {
                        type: 'bar',
                        data: {
                            labels: labels,
                            datasets: [{
                                data: amounts,
                                backgroundColor: function (context) {
                                    const index = context.dataIndex;
                                    const count = context.dataset.data.length;
                                    const isCurrent = (index === count - 1);

                                    const chart = context.chart;
                                    const { ctx: canvasCtx, chartArea } = chart;
                                    if (!chartArea) return isCurrent ? 'rgba(16, 185, 129, 0.85)' : 'rgba(99, 102, 241, 0.85)';
                                    const gradient = canvasCtx.createLinearGradient(chartArea.left, 0, chartArea.right, 0);
                                    if (isCurrent) {
                                        gradient.addColorStop(0, 'rgba(16, 185, 129, 0.15)');
                                        gradient.addColorStop(1, 'rgba(16, 185, 129, 0.85)');
                                    } else {
                                        gradient.addColorStop(0, 'rgba(99, 102, 241, 0.15)');
                                        gradient.addColorStop(1, 'rgba(99, 102, 241, 0.85)');
                                    }
                                    return gradient;
                                },
                                borderColor: function (context) {
                                    const index = context.dataIndex;
                                    const count = context.dataset.data.length;
                                    return (index === count - 1) ? '#10b981' : '#6366f1';
                                },
                                borderWidth: 1.5,
                                borderRadius: { topRight: 4, bottomRight: 4, topLeft: 0, bottomLeft: 0 },
                                barThickness: 12
                            }]
                        },
                        options: {
                            indexAxis: 'y',
                            responsive: true,
                            maintainAspectRatio: false,
                            layout: {
                                padding: { right: 55 }
                            },
                            plugins: {
                                legend: { display: false },
                                tooltip: {
                                    enabled: true,
                                    callbacks: {
                                        label: function (context) {
                                            const val = context.raw || 0;
                                            const count = (counts && counts[context.dataIndex] !== undefined && counts[context.dataIndex] !== null)
                                                ? counts[context.dataIndex]
                                                : null;
                                            if (count !== null) {
                                                return ' Amount: ' + formatLKR(val) + ' (' + formatNum(count) + ' Accounts)';
                                            }
                                            return ' Amount: ' + formatLKR(val);
                                        }
                                    }
                                },
                                datalabels: {
                                    display: true,
                                    anchor: 'end',
                                    align: 'end',
                                    color: isDark ? '#cbd5e1' : '#1e293b',
                                    font: { weight: 'bold', size: 9 },
                                    formatter: (val, ctx) => {
                                        let label = formatLKR(val);
                                        if (counts && counts[ctx.dataIndex] !== undefined && counts[ctx.dataIndex] !== null) {
                                            label += ' (' + formatNum(counts[ctx.dataIndex]) + ')';
                                        }
                                        return label;
                                    }
                                }
                            },
                            scales: {
                                x: {
                                    grid: { display: false },
                                    ticks: { display: false }
                                },
                                y: {
                                    grid: { display: false },
                                    ticks: { color: isDark ? '#94a3b8' : '#475569', font: { size: 9, weight: 'bold' } }
                                }
                            }
                        }
                    });
                }



                function checkApiResponse(response) {
                    if (response.redirected && response.url && response.url.indexOf('/login') !== -1) {
                        window.location.href = '${pageContext.request.contextPath}/login?expired=true';
                        throw new Error("Session expired");
                    }
                    if (response.status === 401 || response.status === 403) {
                        window.location.href = '${pageContext.request.contextPath}/login?expired=true';
                        throw new Error("Session expired (HTTP " + response.status + ")");
                    }
                    const contentType = response.headers.get("content-type");
                    if (contentType && contentType.indexOf("text/html") !== -1) {
                        window.location.href = '${pageContext.request.contextPath}/login?expired=true';
                        throw new Error("Session expired or invalid response");
                    }
                    if (!response.ok) {
                        throw new Error("HTTP error " + response.status);
                    }
                    return response.json();
                }

                function onProductChange() {
                    selectedProduct = document.getElementById('productFilterSelect').value;
                    loadDashboardData();
                }

                function destroyChart(canvasId) {
                    if (activeCharts[canvasId]) {
                        activeCharts[canvasId].destroy();
                        delete activeCharts[canvasId];
                    }
                }

                const drawSparkline = (canvasId, dataPoints, strokeColor, fillColor) => {
                    destroyChart(canvasId);
                    const ctx = document.getElementById(canvasId).getContext('2d');

                    let gradient = null;
                    if (fillColor) {
                        gradient = ctx.createLinearGradient(0, 0, 0, 30);
                        gradient.addColorStop(0, fillColor);
                        gradient.addColorStop(1, 'rgba(255, 255, 255, 0)');
                    }

                    activeCharts[canvasId] = new Chart(ctx, {
                        type: 'line',
                        data: {
                            labels: dataPoints.map((_, i) => i),
                            datasets: [{
                                data: dataPoints,
                                borderColor: strokeColor,
                                borderWidth: 1.5,
                                fill: !!gradient,
                                backgroundColor: gradient,
                                tension: 0.4,
                                pointRadius: 0,
                                pointHoverRadius: 2
                            }]
                        },
                        options: {
                            plugins: {
                                legend: { display: false },
                                tooltip: { enabled: false },
                                datalabels: { display: false }
                            },
                            scales: {
                                x: { display: false },
                                y: { display: false }
                            },
                            maintainAspectRatio: false,
                            responsive: true
                        }
                    });
                };

                function clearClientDashboardCache() {
                    for (const key in clientDashboardCache) {
                        delete clientDashboardCache[key];
                    }
                    isPrefetching = false;
                }

                function checkSyncStatus() {
                    fetch('${pageContext.request.contextPath}/api/dashboard/sync-info')
                        .then(checkApiResponse)
                        .then(data => {
                            document.getElementById("last-sync-timestamp").innerText = data.lastSynced || 'N/A';
                            const btn = document.getElementById("btn-sync-now");
                            const icon = document.getElementById("sync-icon");
                            const text = document.getElementById("sync-btn-text");

                            if (data.isSyncing) {
                                btn.disabled = true;
                                btn.classList.remove('btn-primary');
                                btn.classList.add('btn-secondary');
                                icon.classList.add('fa-spin');
                                text.innerText = "Syncing...";
                                // Poll status again in 3 seconds
                                setTimeout(checkSyncStatus, 3000);
                            } else {
                                if (btn.disabled) {
                                    btn.disabled = false;
                                    btn.classList.remove('btn-secondary');
                                    btn.classList.add('btn-primary');
                                    icon.classList.remove('fa-spin');
                                    text.innerText = "Sync Now";
                                    clearClientDashboardCache();
                                    loadDashboardData();
                                }
                            }
                        })
                        .catch(err => console.error("Error fetching sync status:", err));
                }

                function triggerManualSync() {
                    const btn = document.getElementById("btn-sync-now");
                    const icon = document.getElementById("sync-icon");
                    const text = document.getElementById("sync-btn-text");

                    btn.disabled = true;
                    btn.classList.remove('btn-primary');
                    btn.classList.add('btn-secondary');
                    icon.classList.add('fa-spin');
                    text.innerText = "Syncing...";

                    clearClientDashboardCache();

                    fetch('${pageContext.request.contextPath}/api/dashboard/sync-now', {
                        method: 'POST'
                    })
                        .then(checkApiResponse)
                        .then(data => {
                            // Wait 2 seconds and check status
                            setTimeout(checkSyncStatus, 2000);
                        })
                        .catch(err => {
                            console.error("Error triggering manual sync:", err);
                            btn.disabled = false;
                            btn.classList.remove('btn-secondary');
                            btn.classList.add('btn-primary');
                            icon.classList.remove('fa-spin');
                            text.innerText = "Sync Now";
                        });
                }

                function loadDashboardData() {
                    const productParam = selectedProduct ? '?product=' + encodeURIComponent(selectedProduct) : '';
                    const singleMonthParam = getSingleMonthQueryParams();

                    const statsUrl = '${pageContext.request.contextPath}/api/dashboard/stats' + singleMonthParam;
                    const businessUrl = '${pageContext.request.contextPath}/api/dashboard/business-chart' + productParam;
                    const vendorPaymentsUrl = '${pageContext.request.contextPath}/api/dashboard/vendor-payments-chart' + singleMonthParam;
                    const dpdComparisonUrl = '${pageContext.request.contextPath}/api/dashboard/dpd-comparison-chart' + productParam;
                    const paymentsStatusUrl = '${pageContext.request.contextPath}/api/dashboard/payments-status-chart' + productParam;

                    const isAllCached = !!clientDashboardCache[statsUrl] &&
                                        !!clientDashboardCache[businessUrl] &&
                                        !!clientDashboardCache[vendorPaymentsUrl] &&
                                        !!clientDashboardCache[dpdComparisonUrl] &&
                                        !!clientDashboardCache[paymentsStatusUrl];

                    const loader = document.getElementById('dashboardLoader');
                    if (loader && !isAllCached) loader.style.display = 'flex';

                    const promises = [];

                    // ============ 1. Dashboard Stats (KPI Cards) ============
                    promises.push(
                        fetchCached(statsUrl)
                            .then(data => {
                                // Primary KPIs
                                document.getElementById("kpi-month-count").innerText = formatNum(data.nMonthCount || 0) + " Accounts";
                                document.getElementById("kpi-month-amount").innerText = formatLKR(data.nMonthAmount || 0);

                                const totalPortAmount = Number(data.nPortfolioAmount || 0);
                                const totalPortCount = Number(data.nPortfolioCount || 0);

                                document.getElementById("kpi-portfolio-amount").innerText = formatLKR(totalPortAmount);
                                document.getElementById("kpi-portfolio-count").innerText = formatNum(totalPortCount) + " Accounts";

                                // 3. DPD 0 Portfolio
                                const dpd0Amount = Number(data.dpdZeroPortfolioAmount || 0);
                                const dpd0Count = Number(data.dpdZeroPortfolioCount || 0);
                                const dpd0ValPct = totalPortAmount > 0 ? ((dpd0Amount / totalPortAmount) * 100).toFixed(2) : "0.00";
                                const dpd0CntPct = totalPortCount > 0 ? ((dpd0Count / totalPortCount) * 100).toFixed(2) : "0.00";
                                document.getElementById("kpi-dpd-zero-amount").innerText = formatLKR(dpd0Amount);
                                const dpd0PctEl = document.getElementById("kpi-dpd-zero-pct");
                                if (dpd0PctEl) {
                                    dpd0PctEl.innerText = dpd0ValPct + "%";
                                    dpd0PctEl.title = "Value share: " + dpd0ValPct + "% of Active Portfolio";
                                }
                                document.getElementById("kpi-dpd-zero-count").innerText = formatNum(dpd0Count) + " Accounts (" + dpd0CntPct + "%)";

                                // 4. Arrears Portfolio
                                const perfArrearsAmount = Number(data.perfArrearsAmount || 0);
                                const perfArrearsCount = Number(data.perfArrearsCount || 0);
                                const arrearsValPct = totalPortAmount > 0 ? ((perfArrearsAmount / totalPortAmount) * 100).toFixed(2) : "0.00";
                                const arrearsCntPct = totalPortCount > 0 ? ((perfArrearsCount / totalPortCount) * 100).toFixed(2) : "0.00";
                                document.getElementById("kpi-perf-arrears-amount").innerText = formatLKR(perfArrearsAmount);
                                const arrearsPctEl = document.getElementById("kpi-perf-arrears-pct");
                                if (arrearsPctEl) {
                                    arrearsPctEl.innerText = arrearsValPct + "%";
                                    arrearsPctEl.title = "Value share: " + arrearsValPct + "% of Active Portfolio";
                                }
                                document.getElementById("kpi-perf-arrears-count").innerText = formatNum(perfArrearsCount) + " Accounts (" + arrearsCntPct + "%)";

                                // 5. NPL Portfolio
                                const nplAmount = Number(data.nNplExposure || 0);
                                const nplCount = Number(data.nNplCount || 0);
                                const nplValPct = totalPortAmount > 0 ? ((nplAmount / totalPortAmount) * 100).toFixed(2) : "0.00";
                                const nplCntPct = totalPortCount > 0 ? ((nplCount / totalPortCount) * 100).toFixed(2) : "0.00";
                                document.getElementById("kpi-npl-exposure").innerText = formatLKR(nplAmount);
                                const nplPctEl = document.getElementById("kpi-npl-pct");
                                if (nplPctEl) {
                                    nplPctEl.innerText = nplValPct + "%";
                                    nplPctEl.title = "NPL Ratio: " + nplValPct + "% of Active Portfolio";
                                }
                                document.getElementById("kpi-npl-count").innerText = formatNum(nplCount) + " Accounts (" + nplCntPct + "%)";

                                document.getElementById("kpi-settled-amount").innerText = formatLKR(data.settledAmount || 0);
                                document.getElementById("kpi-settled-count").innerText = formatNum(data.settledCount || 0) + " Accounts";

                                // YTD & Overall Business
                                document.getElementById("kpi-ytd-amount").innerText = formatLKR(data.nYtdAmount || 0);
                                document.getElementById("kpi-ytd-count").innerText = formatNum(data.nYtdCount || 0) + " Accounts";
                                document.getElementById("kpi-overall-amount").innerText = formatLKR(data.nOverallAmount || 0);
                                document.getElementById("kpi-overall-count").innerText = formatNum(data.nOverallCount || 0) + " Accounts";
                            })
                            .catch(err => console.error("Error fetching dashboard statistics:", err))
                    );

                    // ============ 2. Month Wise Business Chart (Multi-Month Trend) ============
                    promises.push(
                        fetchCached(businessUrl)
                            .then(data => {
                                const labels = data.map(i => i.month_name);
                                const amounts = data.map(i => i.business_amount || 0);
                                const counts = data.map(i => i.business_count || 0);

                                buildHorizontalBar(
                                    'businessChart',
                                    labels,
                                    amounts,
                                    'rgba(16, 185, 129, 0.15)',
                                    'rgba(16, 185, 129, 0.85)',
                                    '#10b981',
                                    false,
                                    counts
                                );
                            })
                            .catch(err => console.error("Error loading month wise business:", err))
                    );

                    // ============ 3. DPD Range Wise Chart (Multi-Month Trend) ============
                    promises.push(loadDpdComparisonChart());


                    // ============ 6. Device Status Charts ============
                    if (selectedProduct !== 'TF' && selectedProduct !== 'TVF') {
                        promises.push(
                            fetchCached('${pageContext.request.contextPath}/api/dashboard/device-status-charts' + singleMonthParam)
                                .then(data => {
                                    // Helper function for small doughnut charts
                                    const buildDoughnut = (canvasId, dataset, labelsList, colorsList) => {
                                        destroyChart(canvasId);
                                        const labels = dataset.map(item => item.state_name);
                                        const counts = dataset.map(item => item.count_val);

                                        let finalColors = colorsList;
                                        if (labels.length) {
                                            finalColors = labels.map(label => {
                                                const lowerLabel = label.toLowerCase();
                                                if (lowerLabel === 'performing' || lowerLabel === 'unlocked' || lowerLabel === 'active' || lowerLabel === 'un-locked') {
                                                    return 'rgba(16, 185, 129, 0.85)'; // Green
                                                }
                                                if (lowerLabel === 'non-performing' || lowerLabel === 'locked') {
                                                    return 'rgba(239, 68, 68, 0.85)'; // Red
                                                }
                                                return 'rgba(156, 163, 175, 0.85)'; // Gray fallback
                                            });
                                        }

                                        const centerTextPlugin = {
                                            id: 'centerTextPlugin',
                                            beforeDraw: function (chart) {
                                                const width = chart.width, height = chart.height, ctx = chart.ctx;
                                                ctx.restore();
                                                const total = chart.data.datasets[0].data.reduce((a, b) => a + b, 0);
                                                ctx.font = "bold 0.85em 'Plus Jakarta Sans', sans-serif";
                                                ctx.textBaseline = "middle";
                                                ctx.fillStyle = isDark ? "#f8fafc" : "#1e293b";
                                                const text = total.toLocaleString(),
                                                    textX = Math.round((width - ctx.measureText(text).width) / 2),
                                                    textY = chart.chartArea.top + (chart.chartArea.bottom - chart.chartArea.top) / 2;
                                                ctx.fillText(text, textX, textY);
                                                ctx.save();
                                            }
                                        };

                                        const ctx = document.getElementById(canvasId).getContext('2d');
                                        activeCharts[canvasId] = new Chart(ctx, {
                                            type: 'doughnut',
                                            data: {
                                                labels: labels.length ? labels : labelsList,
                                                datasets: [{
                                                    data: counts.length ? counts : [0, 0],
                                                    backgroundColor: finalColors,
                                                    borderWidth: 0
                                                }]
                                            },
                                            plugins: [centerTextPlugin],
                                            options: {
                                                responsive: true,
                                                maintainAspectRatio: false,
                                                cutout: '72%',
                                                plugins: {
                                                    legend: { display: false },
                                                    tooltip: {
                                    enabled: true,
                                    callbacks: {
                                        label: function (context) {
                                            const val = context.raw || 0;
                                            const count = (counts && counts[context.dataIndex] !== undefined && counts[context.dataIndex] !== null)
                                                ? counts[context.dataIndex]
                                                : null;
                                            if (count !== null) {
                                                return ' Amount: ' + formatLKR(val) + ' (' + formatNum(count) + ' Accounts)';
                                            }
                                            return ' Amount: ' + formatLKR(val);
                                        }
                                    }
                                },
                                                    datalabels: {
                                                        display: true,
                                                        color: '#ffffff',
                                                        font: { weight: 'bold', size: 9 },
                                                        formatter: (value, context) => {
                                                            let sum = context.chart.data.datasets[0].data.reduce((a, b) => a + b, 0);
                                                            if (sum === 0) return '';
                                                            let percentage = Math.round(value * 100 / sum);
                                                            return percentage >= 5 ? percentage + "%" : '';
                                                        },
                                                        anchor: 'center',
                                                        align: 'center'
                                                    }
                                                }
                                            }
                                        });
                                    };

                                    if (selectedProduct === 'MF') {
                                        document.querySelectorAll('.mobile-sec-col').forEach(el => el.style.display = '');
                                        document.querySelectorAll('.laptop-sec-col').forEach(el => el.style.display = 'none');

                                        // Store latest provider data and render interactive tabbed view
                                        const barData = data.mobileSecurityBarData || { knox: [0,0,0,0], datacultr: [0,0,0,0], trustonic: [0,0,0,0] };
                                        window._mobileSecBarData = {
                                            knox: barData.knox || [0,0,0,0],
                                            datacultr: barData.datacultr || [0,0,0,0],
                                            trustonic: barData.trustonic || [0,0,0,0]
                                        };
                                        if (!window._secProviderSelected) window._secProviderSelected = 'all';

                                        // Update 3-provider total pills
                                        const kTot = (window._mobileSecBarData.knox[0] || 0) + (window._mobileSecBarData.knox[1] || 0);
                                        const dTot = (window._mobileSecBarData.datacultr[0] || 0) + (window._mobileSecBarData.datacultr[1] || 0);
                                        const tTot = (window._mobileSecBarData.trustonic[0] || 0) + (window._mobileSecBarData.trustonic[1] || 0);
                                        document.getElementById('cnt-prov-knox').innerText = formatNum(kTot);
                                        document.getElementById('cnt-prov-dc').innerText = formatNum(dTot);
                                        document.getElementById('cnt-prov-tr').innerText = formatNum(tTot);

                                        window.renderMobileSecurityTab = function(provider) {
                                            window._secProviderSelected = provider;
                                            const d = window._mobileSecBarData || { knox: [0,0,0,0], datacultr: [0,0,0,0], trustonic: [0,0,0,0] };
                                            let locked = 0, unlocked = 0, perf = 0, np = 0, label = 'All';

                                            if (provider === 'knox') {
                                                [locked, unlocked, perf, np] = d.knox;
                                                label = 'Knox';
                                            } else if (provider === 'datacultr') {
                                                [locked, unlocked, perf, np] = d.datacultr;
                                                label = 'Datacultr';
                                            } else if (provider === 'trustonic') {
                                                [locked, unlocked, perf, np] = d.trustonic;
                                                label = 'Trustonic';
                                            } else {
                                                locked = (d.knox[0]||0) + (d.datacultr[0]||0) + (d.trustonic[0]||0);
                                                unlocked = (d.knox[1]||0) + (d.datacultr[1]||0) + (d.trustonic[1]||0);
                                                perf = (d.knox[2]||0) + (d.datacultr[2]||0) + (d.trustonic[2]||0);
                                                np = (d.knox[3]||0) + (d.datacultr[3]||0) + (d.trustonic[3]||0);
                                            }

                                            const lockSum = locked + unlocked;
                                            const perfSum = perf + np;
                                            const lockedPct = lockSum > 0 ? Math.round((locked / lockSum) * 100) : 0;
                                            const unlockedPct = lockSum > 0 ? (100 - lockedPct) : 0;
                                            const perfPct = perfSum > 0 ? Math.round((perf / perfSum) * 100) : 0;
                                            const npPct = perfSum > 0 ? (100 - perfPct) : 0;

                                            document.getElementById('sec-active-total').innerText = label + ': ' + formatNum(lockSum);
                                            document.getElementById('lbl-sec-locked').innerText = formatNum(locked);
                                            document.getElementById('lbl-sec-unlocked').innerText = formatNum(unlocked);
                                            document.getElementById('lbl-sec-perf').innerText = formatNum(perf);
                                            document.getElementById('lbl-sec-np').innerText = formatNum(np);

                                            const bLocked = document.getElementById('bar-sec-locked');
                                            const bUnlocked = document.getElementById('bar-sec-unlocked');
                                            const bPerf = document.getElementById('bar-sec-perf');
                                            const bNp = document.getElementById('bar-sec-np');

                                            bLocked.style.width = lockedPct + '%';
                                            bLocked.innerText = lockedPct >= 12 ? lockedPct + '%' : '';
                                            bUnlocked.style.width = unlockedPct + '%';
                                            bUnlocked.innerText = unlockedPct >= 12 ? unlockedPct + '%' : '';
                                            bPerf.style.width = perfPct + '%';
                                            bPerf.innerText = perfPct >= 12 ? perfPct + '%' : '';
                                            bNp.style.width = npPct + '%';
                                            bNp.innerText = npPct >= 12 ? npPct + '%' : '';

                                            // Highlight active tab
                                            const activeColors = { all: '#6366f1', knox: '#8a2be2', datacultr: '#f59e0b', trustonic: '#0ea5e9' };
                                            const idleColors = { all: '#475569', knox: '#6b21a8', datacultr: '#b45309', trustonic: '#0369a1' };
                                            document.querySelectorAll('#secProviderTabs .sec-tab-btn').forEach(btn => {
                                                const p = btn.getAttribute('data-provider');
                                                if (p === provider) {
                                                    btn.classList.add('active');
                                                    btn.style.background = activeColors[p] || '#6366f1';
                                                    btn.style.color = '#ffffff';
                                                } else {
                                                    btn.classList.remove('active');
                                                    btn.style.background = 'transparent';
                                                    btn.style.color = idleColors[p] || '#475569';
                                                }
                                            });

                                            document.getElementById("device-sec-text").innerHTML =
                                                '<span class="fw-bold text-700">' + label + ' — Perf: ' + perfPct + '% | Non-Perf: ' + npPct + '%</span><br>' +
                                                '<span class="fw-bold text-700">Locked: ' + lockedPct + '% | Unlocked: ' + unlockedPct + '%</span>';
                                        };

                                        // Bind tab clicks once
                                        if (!window._secTabsBound) {
                                            window._secTabsBound = true;
                                            document.querySelectorAll('#secProviderTabs .sec-tab-btn').forEach(btn => {
                                                btn.addEventListener('click', () => window.renderMobileSecurityTab(btn.getAttribute('data-provider')));
                                            });
                                        }

                                        window.renderMobileSecurityTab(window._secProviderSelected);
                                    } else {
                                        document.querySelectorAll('.mobile-sec-col').forEach(el => el.style.display = 'none');
                                        document.querySelectorAll('.laptop-sec-col').forEach(el => el.style.display = '');

                                        let perfTot = 0, npTot = 0, lockedTot = 0, unlockedTot = 0;
                                        if (data.laptopPerforming) {
                                            data.laptopPerforming.forEach(item => {
                                                if (item.state_name === 'Non-Performing') npTot = item.count_val || 0;
                                                else perfTot += item.count_val || 0;
                                            });
                                        }
                                        if (data.laptopLock) {
                                            data.laptopLock.forEach(item => {
                                                if (item.state_name === 'Locked') lockedTot = item.count_val || 0;
                                                else unlockedTot += item.count_val || 0;
                                            });
                                        }

                                        const perfSum = perfTot + npTot;
                                        const lockSum = lockedTot + unlockedTot;

                                        const perfPctStr = perfSum > 0 ? ' (' + Math.round((perfTot / perfSum) * 100) + '%)' : '';
                                        const npPctStr = perfSum > 0 ? ' (' + Math.round((npTot / perfSum) * 100) + '%)' : '';
                                        const lockedPctStr = lockSum > 0 ? ' (' + Math.round((lockedTot / lockSum) * 100) + '%)' : '';
                                        const unlockedPctStr = lockSum > 0 ? ' (' + Math.round((unlockedTot / lockSum) * 100) + '%)' : '';

                                        document.getElementById("device-sec-text").innerHTML =
                                            '<span class="fw-bold text-700">Totals:Perf: ' + formatNum(perfTot) + perfPctStr + ' | Non-Perf: ' + formatNum(npTot) + npPctStr + '</span><br>' +
                                            '<span class="fw-bold text-700">Locked: ' + formatNum(lockedTot) + lockedPctStr + ' | Unlocked: ' + formatNum(unlockedTot) + unlockedPctStr + '</span>';

                                        buildDoughnut('laptopPerformingChart', data.laptopPerforming || [], ['Performing', 'Non-Performing'], ['rgba(16, 185, 129, 0.85)', 'rgba(244, 63, 94, 0.85)']);
                                        buildDoughnut('laptopLockChart', data.laptopLock || [], ['Active', 'Locked'], ['rgba(99, 102, 241, 0.85)', 'rgba(245, 158, 11, 0.85)']);
                                    }
                                })
                                .catch(err => console.error("Error loading security doughnut status:", err))
                        );
                    } else {
                        destroyChart('laptopPerformingChart');
                        destroyChart('laptopLockChart');
                    }

                    // ============ 7. Daily Disbursements (Last 6-7 Days of Month) ============
                    promises.push(
                        fetchCached(vendorPaymentsUrl)
                            .then(data => {
                                let chartData = data;
                                const titleTextEl = document.getElementById('dailyDisbursementsTitleText');
                                if (titleTextEl) {
                                    if (selectedMonth && selectedMonth.includes('-')) {
                                        const parts = selectedMonth.split('-');
                                        const dateObj = new Date(parseInt(parts[0]), parseInt(parts[1]) - 1, 1);
                                        const monthStr = dateObj.toLocaleString('en-US', { month: 'short', year: 'numeric' });
                                        titleTextEl.innerText = 'Daily Disbursements (' + monthStr + ')';
                                    } else {
                                        titleTextEl.innerText = 'Daily Disbursements (Past 7 Days)';
                                    }
                                }
                                buildHorizontalBar(
                                    'vendorPaymentsChart',
                                    chartData.map(i => i.channel_name),
                                    chartData.map(i => i.total_amount || 0),
                                    'rgba(16, 185, 129, 0.15)',
                                    'rgba(16, 185, 129, 0.85)',
                                    '#10b981',
                                    false,
                                    chartData.map(i => i.account_count || i.business_count || 0)
                                );
                            })
                            .catch(err => console.error("Error loading daily disbursements chart:", err))
                    );

                    // ============ 8. Payments Status-Wise Chart (Multi-Month Trend) ============
                    promises.push(loadPaymentsStatusChart());

                    // ============ 9. Mobile Arrears Lock vs Unlock ============
                    const arrearsCard = document.getElementById('mobile-lock-arrears-card');
                    const channelsCard = document.getElementById('transaction-channels-card');
                    const maturedCard = document.getElementById('matured-np-card');
                    const securityCard = document.getElementById('device-security-status-card');
                    const paymentsCard = document.getElementById('payments-status-wise-card');
                    const row3Container = document.getElementById('row-3-container');

                    if (row3Container) {
                        row3Container.classList.toggle('product-tf', selectedProduct === 'TF' || selectedProduct === 'TVF');
                        row3Container.classList.toggle('product-tvf', selectedProduct === 'TF' || selectedProduct === 'TVF');
                    }

                    if (selectedProduct === 'TF' || selectedProduct === 'TVF') {
                        if (arrearsCard) arrearsCard.style.setProperty('display', 'none', 'important');
                        if (securityCard) securityCard.style.setProperty('display', 'none', 'important');
                        if (channelsCard) {
                            channelsCard.style.setProperty('flex', '0 0 38%', 'important');
                            channelsCard.style.setProperty('max-width', '38%', 'important');
                            channelsCard.style.setProperty('width', '38%', 'important');
                        }
                        if (maturedCard) {
                            maturedCard.style.setProperty('flex', '0 0 24%', 'important');
                            maturedCard.style.setProperty('max-width', '24%', 'important');
                            maturedCard.style.setProperty('width', '24%', 'important');
                        }
                        if (paymentsCard) {
                            paymentsCard.style.setProperty('flex', '0 0 38%', 'important');
                            paymentsCard.style.setProperty('max-width', '38%', 'important');
                            paymentsCard.style.setProperty('width', '38%', 'important');
                        }
                    } else if (selectedProduct === 'LF' || selectedProduct === 'RD') {
                        if (arrearsCard) arrearsCard.style.setProperty('display', 'none', 'important');
                        if (securityCard) {
                            securityCard.style.removeProperty('display');
                            securityCard.style.setProperty('flex', '0 0 24%', 'important');
                            securityCard.style.setProperty('max-width', '24%', 'important');
                            securityCard.style.setProperty('width', '24%', 'important');
                        }
                        if (channelsCard) {
                            channelsCard.style.setProperty('flex', '0 0 30%', 'important');
                            channelsCard.style.setProperty('max-width', '30%', 'important');
                            channelsCard.style.setProperty('width', '30%', 'important');
                        }
                        if (maturedCard) {
                            maturedCard.style.setProperty('flex', '0 0 16%', 'important');
                            maturedCard.style.setProperty('max-width', '16%', 'important');
                            maturedCard.style.setProperty('width', '16%', 'important');
                        }
                        if (paymentsCard) {
                            paymentsCard.style.setProperty('flex', '0 0 30%', 'important');
                            paymentsCard.style.setProperty('max-width', '30%', 'important');
                            paymentsCard.style.setProperty('width', '30%', 'important');
                        }
                    } else {
                        // MF (default)
                        if (arrearsCard) {
                            arrearsCard.style.removeProperty('display');
                            arrearsCard.style.setProperty('flex', '0 0 14%', 'important');
                            arrearsCard.style.setProperty('max-width', '14%', 'important');
                            arrearsCard.style.setProperty('width', '14%', 'important');
                        }
                        if (channelsCard) {
                            channelsCard.style.setProperty('flex', '0 0 26%', 'important');
                            channelsCard.style.setProperty('max-width', '26%', 'important');
                            channelsCard.style.setProperty('width', '26%', 'important');
                        }
                        if (maturedCard) {
                            maturedCard.style.setProperty('flex', '0 0 14%', 'important');
                            maturedCard.style.setProperty('max-width', '14%', 'important');
                            maturedCard.style.setProperty('width', '14%', 'important');
                        }
                        if (securityCard) {
                            securityCard.style.removeProperty('display');
                            securityCard.style.setProperty('flex', '0 0 20%', 'important');
                            securityCard.style.setProperty('max-width', '20%', 'important');
                            securityCard.style.setProperty('width', '20%', 'important');
                        }
                        if (paymentsCard) {
                            paymentsCard.style.setProperty('flex', '0 0 26%', 'important');
                            paymentsCard.style.setProperty('max-width', '26%', 'important');
                            paymentsCard.style.setProperty('width', '26%', 'important');
                        }
                    }

                    if (selectedProduct !== 'LF' && selectedProduct !== 'RD' && selectedProduct !== 'TF' && selectedProduct !== 'TVF') {
                        promises.push(
                            fetchCached('${pageContext.request.contextPath}/api/dashboard/mobile-lock-arrears')
                                .then(data => {
                                    // 1. Mobile Lock vs Unlock Chart
                                    destroyChart('mobileLockArrearsChart');
                                    const ctx1 = document.getElementById('mobileLockArrearsChart').getContext('2d');
                                    activeCharts['mobileLockArrearsChart'] = new Chart(ctx1, {
                                        type: 'bar',
                                        data: {
                                            labels: ['Locked With no Arrears', 'Active with Arrears'],
                                            datasets: [{
                                                data: [
                                                    data.lock_but_less_200 || 0,
                                                    data.unlock_but_more_200 || 0
                                                ],
                                                backgroundColor: [
                                                    'rgba(239, 68, 68, 0.85)',
                                                    'rgba(16, 185, 129, 0.85)'
                                                ],
                                                borderWidth: 0,
                                                borderRadius: 4,
                                                barThickness: 36
                                            }]
                                        },
                                        options: {
                                            responsive: true,
                                            maintainAspectRatio: false,
                                            layout: { padding: { top: 20 } },
                                            plugins: {
                                                legend: { display: false },
                                                tooltip: {
                                    enabled: true,
                                    callbacks: {
                                        label: function (context) {
                                            const val = context.raw || 0;
                                            const count = (counts && counts[context.dataIndex] !== undefined && counts[context.dataIndex] !== null)
                                                ? counts[context.dataIndex]
                                                : null;
                                            if (count !== null) {
                                                return ' Amount: ' + formatLKR(val) + ' (' + formatNum(count) + ' Accounts)';
                                            }
                                            return ' Amount: ' + formatLKR(val);
                                        }
                                    }
                                },
                                                datalabels: {
                                                    display: true,
                                                    anchor: 'end',
                                                    align: 'top',
                                                    color: isDark ? '#cbd5e1' : '#1e293b',
                                                    font: { weight: 'bold', size: 9 },
                                                    formatter: (val) => val > 0 ? formatNum(val) : '0'
                                                }
                                            },
                                            scales: {
                                                x: { grid: { display: false }, ticks: { color: isDark ? '#94a3b8' : '#475569', font: { size: 9, weight: 'bold' } } },
                                                y: { display: false, grid: { display: false } }
                                            }
                                        }
                                    });
                                })
                                .catch(err => console.error("Error loading Mobile lock arrears analysis:", err))
                        );
                    }

                    // ============ 9.1 Transaction Channels Table ============
                    promises.push(
                        fetchCached('${pageContext.request.contextPath}/api/dashboard/transaction-channel-chart' + singleMonthParam)
                            .then(data => {
                                const tbody = document.getElementById('transactionChannelTableBody');
                                let html = '';
                                data.forEach(item => {
                                    const formattedAmt = item.total_amount !== null ? parseFloat(item.total_amount).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) : '0.00';
                                    const channelName = item.channel_name || 'N/A';
                                    html += '<tr>' +
                                        '<td class="text-truncate fw-semi-bold" style="max-width: 0;" title="' + channelName + '">' + channelName + '</td>' +
                                        '<td class="text-end text-truncate" style="max-width: 0;">' + (item.tx_count || 0) + '</td>' +
                                        '<td class="text-end fw-semi-bold text-truncate" style="max-width: 0;">' + formattedAmt + '</td>' +
                                        '</tr>';
                                });
                                tbody.innerHTML = html || '<tr><td colspan="3" class="text-center text-muted">No transactions</td></tr>';
                            })
                            .catch(err => console.error("Error loading transaction channels:", err))
                    );

                    // ============ 10. Matured vs Non-Matured Contracts Performance ============
                    promises.push(
                        fetchCached('${pageContext.request.contextPath}/api/dashboard/matured-nonperforming' + singleMonthParam)
                            .then(data => {
                                let maturedPerf = 0, maturedNp = 0, nonMaturedPerf = 0, nonMaturedNp = 0;
                                data.forEach(item => {
                                    const isMatured = item.maturity_status === 'Matured';
                                    const isNp = item.performing_status === 'Non-Performing';
                                    if (isMatured) {
                                        if (isNp) maturedNp = item.contract_count || 0;
                                        else maturedPerf = item.contract_count || 0;
                                    } else {
                                        if (isNp) nonMaturedNp = item.contract_count || 0;
                                        else nonMaturedPerf = item.contract_count || 0;
                                    }
                                });

                                destroyChart('maturedChart');
                                destroyChart('nonMaturedChart');

                                const buildPie = (canvasId, dataVal, labelText) => {
                                    const ctx = document.getElementById(canvasId).getContext('2d');
                                    activeCharts[canvasId] = new Chart(ctx, {
                                        type: 'doughnut',
                                        data: {
                                            labels: ['Perf', 'NP'],
                                            datasets: [{
                                                data: dataVal,
                                                backgroundColor: ['rgba(16, 185, 129, 0.85)', 'rgba(239, 68, 68, 0.85)'],
                                                borderWidth: 1,
                                                borderColor: isDark ? '#1e293b' : '#ffffff'
                                            }]
                                        },
                                        options: {
                                            responsive: true,
                                            maintainAspectRatio: false,
                                            plugins: {
                                                                legend: { display: false },
                                                                tooltip: {
                                    enabled: true,
                                    callbacks: {
                                        label: function (context) {
                                            const val = context.raw || 0;
                                            const count = (counts && counts[context.dataIndex] !== undefined && counts[context.dataIndex] !== null)
                                                ? counts[context.dataIndex]
                                                : null;
                                            if (count !== null) {
                                                return ' Amount: ' + formatLKR(val) + ' (' + formatNum(count) + ' Accounts)';
                                            }
                                            return ' Amount: ' + formatLKR(val);
                                        }
                                    }
                                },
                                                                datalabels: {
                                                                    display: true,
                                                                    color: '#ffffff',
                                                                    font: { weight: 'bold', size: 9 },
                                                                    formatter: (value, context) => {
                                                                        let sum = context.chart.data.datasets[0].data.reduce((a, b) => a + b, 0);
                                                                        if (sum === 0) return '';
                                                                        let percentage = Math.round(value * 100 / sum);
                                                                        return percentage >= 5 ? percentage + "%" : '';
                                                                    },
                                                                    anchor: 'center',
                                                                    align: 'center'
                                                                }
                                                            },
                                            cutout: '65%'
                                        },
                                        plugins: [{
                                            id: 'centerText',
                                            beforeDraw: function (chart) {
                                                const width = chart.width, height = chart.height, ctx = chart.ctx;
                                                ctx.restore();
                                                const total = chart.data.datasets[0].data.reduce((a, b) => a + b, 0);
                                                ctx.font = "bold 0.85em 'Plus Jakarta Sans', sans-serif";
                                                ctx.textBaseline = "middle";
                                                ctx.fillStyle = isDark ? "#f8fafc" : "#1e293b";
                                                const text = total.toLocaleString(),
                                                    textX = Math.round((width - ctx.measureText(text).width) / 2),
                                                    textY = chart.chartArea.top + (chart.chartArea.bottom - chart.chartArea.top) / 2;
                                                ctx.fillText(text, textX, textY);
                                                ctx.save();
                                            }
                                        }]
                                    });
                                };

                                buildPie('maturedChart', [maturedPerf, maturedNp], 'Matured');
                                buildPie('nonMaturedChart', [nonMaturedPerf, nonMaturedNp], 'Non-Matured');
                            })
                            .catch(err => console.error("Error loading matured vs non-matured analysis:", err))
                    );

                    Promise.allSettled(promises).finally(() => {
                        if (loader) loader.style.display = 'none';
                        prefetchOtherDashboards();
                    });
                }

                function loadPaymentsStatusChart() {
                    const productParam = selectedProduct ? '?product=' + encodeURIComponent(selectedProduct) : '';
                    return fetchCached('${pageContext.request.contextPath}/api/dashboard/payments-status-chart' + productParam)
                        .then(data => {
                            const months = [...new Set(data.map(i => i.month_name))];

                            const completedData = months.map(m => {
                                const found = data.find(i => i.month_name === m && i.status_name.toLowerCase() === 'completed');
                                return found ? found.count_val : 0;
                            });
                            const pendingData = months.map(m => {
                                const found = data.find(i => i.month_name === m && i.status_name.toLowerCase() === 'pending');
                                return found ? found.count_val : 0;
                            });
                            const failedData = months.map(m => {
                                const found = data.find(i => i.month_name === m && i.status_name.toLowerCase() === 'failed');
                                return found ? found.count_val : 0;
                            });

                            const tbody = document.getElementById('paymentsStatusTableBody');
                            let html = '';
                            months.forEach((m, idx) => {
                                let shortMonth = m || '';
                                if (shortMonth.length > 8) {
                                    shortMonth = shortMonth
                                        .replace('January', 'Jan')
                                        .replace('February', 'Feb')
                                        .replace('March', 'Mar')
                                        .replace('April', 'Apr')
                                        .replace('June', 'Jun')
                                        .replace('July', 'Jul')
                                        .replace('August', 'Aug')
                                        .replace('September', 'Sep')
                                        .replace('October', 'Oct')
                                        .replace('November', 'Nov')
                                        .replace('December', 'Dec');
                                }
                                html += '<tr>' +
                                    '<td class="text-truncate fw-semi-bold" style="max-width: 0;" title="' + m + '">' + shortMonth + '</td>' +
                                    '<td class="text-end text-success fw-semi-bold text-truncate" style="max-width: 0;">' + (completedData[idx] || 0) + '</td>' +
                                    '<td class="text-end text-warning fw-semi-bold text-truncate" style="max-width: 0;">' + (pendingData[idx] || 0) + '</td>' +
                                    '<td class="text-end text-danger fw-semi-bold text-truncate" style="max-width: 0;">' + (failedData[idx] || 0) + '</td>' +
                                    '</tr>';
                            });
                            tbody.innerHTML = html || '<tr><td colspan="4" class="text-center text-muted">No data</td></tr>';
                        })
                        .catch(err => console.error("Error loading payments status:", err));
                }

                function loadDpdComparisonChart() {
                    const productParam = selectedProduct ? '?product=' + encodeURIComponent(selectedProduct) : '';
                    return fetchCached('${pageContext.request.contextPath}/api/dashboard/dpd-comparison-chart' + productParam)
                        .then(data => {
                            const labels = data.map(i => i.month_name);
                            const dpd0 = data.map(item => Math.round(((item.dpd0_val || 0) / 1000000) * 100) / 100);
                            const dpd1_30 = data.map(item => Math.round(((item.dpd1_30_val || 0) / 1000000) * 100) / 100);
                            const dpd31_60 = data.map(item => Math.round(((item.dpd31_60_val || 0) / 1000000) * 100) / 100);
                            const dpd61_90 = data.map(item => Math.round(((item.dpd61_90_val || 0) / 1000000) * 100) / 100);
                            const dpdAbove90 = data.map(item => Math.round(((item.dpdAbove90_val || 0) / 1000000) * 100) / 100);

                            destroyChart('dpdComparisonChart');
                            const ctx = document.getElementById("dpdComparisonChart").getContext('2d');
                            activeCharts['dpdComparisonChart'] = new Chart(ctx, {
                                type: 'bar',
                                data: {
                                    labels: labels,
                                    datasets: [
                                        {
                                            label: 'DPD 0',
                                            data: dpd0,
                                            backgroundColor: 'rgba(16, 185, 129, 0.85)',
                                            borderRadius: 4,
                                            barThickness: 16
                                        },
                                        {
                                            label: 'DPD 1-30',
                                            data: dpd1_30,
                                            backgroundColor: 'rgba(245, 158, 11, 0.85)',
                                            borderRadius: 4,
                                            barThickness: 16
                                        },
                                        {
                                            label: 'DPD 31-60',
                                            data: dpd31_60,
                                            backgroundColor: 'rgba(249, 115, 22, 0.85)',
                                            borderRadius: 4,
                                            barThickness: 16
                                        },
                                        {
                                            label: 'DPD 61-90',
                                            data: dpd61_90,
                                            backgroundColor: 'rgba(239, 68, 68, 0.85)',
                                            borderRadius: 4,
                                            barThickness: 16
                                        },
                                        {
                                            label: 'Over 90 DPD',
                                            data: dpdAbove90,
                                            backgroundColor: isDark ? 'rgba(167, 139, 250, 0.85)' : 'rgba(30, 41, 59, 0.85)',
                                            borderRadius: 4,
                                            barThickness: 16
                                        }
                                    ]
                                },
                                options: {
                                    indexAxis: 'y',
                                    responsive: true,
                                    maintainAspectRatio: false,
                                    scales: {
                                        x: {
                                            stacked: true,
                                            beginAtZero: true,
                                            grid: { color: isDark ? 'rgba(255,255,255,0.05)' : 'rgba(0,0,0,0.05)' },
                                            ticks: {
                                                color: isDark ? '#94a3b8' : '#475569',
                                                font: { size: 9 },
                                                callback: function (value) {
                                                    return value + ' Mn';
                                                }
                                            }
                                        },
                                        y: {
                                            stacked: true,
                                            grid: { display: false },
                                            ticks: { color: isDark ? '#94a3b8' : '#475569', font: { size: 9, weight: 'bold' } }
                                        }
                                    },
                                    plugins: {
                                        legend: {
                                            display: true,
                                            position: 'top',
                                            labels: { boxWidth: 8, padding: 4, font: { size: 8, weight: 'bold' } }
                                        },
                                        tooltip: {
                                    enabled: true,
                                    callbacks: {
                                        label: function (context) {
                                            const val = context.raw || 0;
                                            const count = (counts && counts[context.dataIndex] !== undefined && counts[context.dataIndex] !== null)
                                                ? counts[context.dataIndex]
                                                : null;
                                            if (count !== null) {
                                                return ' Amount: ' + formatLKR(val) + ' (' + formatNum(count) + ' Accounts)';
                                            }
                                            return ' Amount: ' + formatLKR(val);
                                        }
                                    }
                                },
                                        datalabels: { display: false }
                                    }
                                }
                            });
                        })
                        .catch(err => console.error("Error loading monthly DPD comparison:", err));
                }

                function prefetchOtherDashboards() {
                    if (isPrefetching) return;
                    isPrefetching = true;
                    const allProducts = ['MF', 'LF', 'TF', 'TVF'];
                    const otherProducts = allProducts.filter(p => p !== selectedProduct);

                    let sequence = Promise.resolve();
                    otherProducts.forEach(prod => {
                        sequence = sequence.then(() => {
                            const pParam = '?product=' + encodeURIComponent(prod);
                            const mParam = selectedMonth ? '?product=' + encodeURIComponent(prod) + '&month=' + encodeURIComponent(selectedMonth) : pParam;

                            const urls = [
                                '${pageContext.request.contextPath}/api/dashboard/stats' + mParam,
                                '${pageContext.request.contextPath}/api/dashboard/business-chart' + pParam,
                                '${pageContext.request.contextPath}/api/dashboard/vendor-payments-chart' + mParam,
                                '${pageContext.request.contextPath}/api/dashboard/payments-status-chart' + pParam,
                                '${pageContext.request.contextPath}/api/dashboard/dpd-comparison-chart' + pParam,
                                '${pageContext.request.contextPath}/api/dashboard/transaction-channel-chart' + mParam,
                                '${pageContext.request.contextPath}/api/dashboard/matured-nonperforming' + mParam
                            ];
                            if (prod !== 'TF' && prod !== 'TVF') {
                                urls.push('${pageContext.request.contextPath}/api/dashboard/device-status-charts' + mParam);
                            }
                            return Promise.allSettled(urls.map(url => fetchCached(url)));
                        });
                    });
                }

                document.addEventListener("DOMContentLoaded", function () {
                    const now = new Date();
                    const currentYYYYMM = now.getFullYear() + '-' + String(now.getMonth() + 1).padStart(2, '0');
                    const monthInput = document.getElementById('monthFilterInput');
                    if (monthInput) {
                        monthInput.value = currentYYYYMM;
                        selectedMonth = currentYYYYMM;
                    }
                    checkSyncStatus();
                    loadDashboardData();
                });

            </script>
            </div>
            </div>
        </main>

        <script src="${pageContext.request.contextPath}/vendors/jquery/jquery.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/popper/popper.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/bootstrap/bootstrap.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/anchorjs/anchor.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/is/is.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/fontawesome/all.min.js"></script>
        <script src="${pageContext.request.contextPath}/vendors/lodash/lodash.min.js"></script>
        <script src="${pageContext.request.contextPath}/assets/js/theme.js"></script>
    </body>

    </html>