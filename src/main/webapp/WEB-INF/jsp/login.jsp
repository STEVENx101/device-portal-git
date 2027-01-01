<%-- Document : login Created on : Jul 6, 2026, 12:43:02 PM Author : poornap --%>


    <%@page contentType="text/html" pageEncoding="UTF-8" %>
    <%
        boolean isUatEnv = Boolean.TRUE.equals(application.getAttribute("isUatEnv"));
        String appAuthMode = application.getAttribute("authMode") != null ? String.valueOf(application.getAttribute("authMode")) : "sso";
        boolean isAdAuth = "ad".equalsIgnoreCase(appAuthMode);
        String loginCsrfToken = (String) session.getAttribute(com.fintrex.deviceportal.controller.AuthController.LOGIN_CSRF_ATTR);
        if (loginCsrfToken == null || loginCsrfToken.isBlank()) {
            loginCsrfToken = com.fintrex.deviceportal.controller.AuthController.generateCsrfToken();
            session.setAttribute(com.fintrex.deviceportal.controller.AuthController.LOGIN_CSRF_ATTR, loginCsrfToken);
        }
    %>
        <!DOCTYPE html>
        <html lang="en-US" dir="ltr">

        <head>
            <meta charset="utf-8">
            <meta http-equiv="X-UA-Compatible" content="IE=edge">
            <meta name="viewport" content="width=device-width, initial-scale=1">

            <title><%= isUatEnv ? "[UAT] " : "" %>Fintrex | Dashboard &amp; Device Finance Portal</title>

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
                href="https://fonts.googleapis.com/css?family=Open+Sans:300,400,500,600,700%7cPoppins:300,400,500,600,700,800,900&amp;display=swap"
                rel="stylesheet">
            <link href="${pageContext.request.contextPath}/vendors/simplebar/simplebar.min.css" rel="stylesheet">
            <link href="${pageContext.request.contextPath}/assets/css/theme-rtl.min.css" rel="stylesheet"
                id="style-rtl">
            <link href="${pageContext.request.contextPath}/assets/css/theme.min.css" rel="stylesheet"
                id="style-default">
            <link href="${pageContext.request.contextPath}/assets/css/user-rtl.min.css" rel="stylesheet"
                id="user-style-rtl">
            <link href="${pageContext.request.contextPath}/assets/css/user.min.css" rel="stylesheet"
                id="user-style-default">
            <script>
                var isRTL = JSON.parse(localStorage.getItem('isRTL'));
                if (isRTL) {
                    var linkDefault = document.getElementById('style-default');
                    var userLinkDefault = document.getElementById('user-style-default');
                    linkDefault.setAttribute('disabled', true);
                    userLinkDefault.setAttribute('disabled', true);
                    document.querySelector('html').setAttribute('dir', 'rtl');
                } else {
                    var linkRTL = document.getElementById('style-rtl');
                    var userLinkRTL = document.getElementById('user-style-rtl');
                    linkRTL.setAttribute('disabled', true);
                    userLinkRTL.setAttribute('disabled', true);
                }
            </script>
        </head>

        <style>
            body {
                background-color: #f8fafc !important;
                background-image:
                    radial-gradient(at 0% 0%, rgba(139, 92, 246, 0.03) 0px, transparent 50%),
                    radial-gradient(at 100% 100%, rgba(99, 102, 241, 0.03) 0px, transparent 50%),
                    linear-gradient(rgba(99, 102, 241, 0.02) 1px, transparent 1px),
                    linear-gradient(90deg, rgba(99, 102, 241, 0.02) 1px, transparent 1px) !important;
                background-size: 100% 100%, 100% 100%, 24px 24px, 24px 24px !important;
                transition: background-color 0.3s, color 0.3s;
            }

            /* Dark theme background override */
            html.dark body {
                background-color: #0b0f19 !important;
                background-image:
                    radial-gradient(at 0% 0%, rgba(139, 92, 246, 0.08) 0px, transparent 50%),
                    radial-gradient(at 100% 100%, rgba(99, 102, 241, 0.05) 0px, transparent 50%),
                    linear-gradient(rgba(255, 255, 255, 0.015) 1px, transparent 1px),
                    linear-gradient(90deg, rgba(255, 255, 255, 0.015) 1px, transparent 1px) !important;
                background-size: 100% 100%, 100% 100%, 24px 24px, 24px 24px !important;
                color: #f8fafc !important;
            }

            .log-bg {
                background: transparent !important;
            }

            .ft-size {
                font-size: small;
            }

            /* Glassmorphic login card styling */
            .login-card {
                border-radius: 16px !important;
                border: 1px solid rgba(0, 0, 0, 0.06) !important;
                box-shadow: 0 20px 40px rgba(0, 0, 0, 0.05) !important;
                background: rgba(255, 255, 255, 0.8) !important;
                backdrop-filter: blur(20px);
                -webkit-backdrop-filter: blur(20px);
                overflow: hidden;
            }

            html.dark .login-card {
                background: rgba(15, 23, 42, 0.45) !important;
                border: 1px solid rgba(255, 255, 255, 0.08) !important;
                box-shadow: 0 20px 50px rgba(0, 0, 0, 0.4) !important;
            }

            /* Left banner section */
            .banner-section {
                background: linear-gradient(135deg, rgba(99, 102, 241, 0.03) 0%, rgba(139, 92, 246, 0.03) 100%);
                border-right: 1px solid rgba(0, 0, 0, 0.04);
            }

            html.dark .banner-section {
                background: linear-gradient(135deg, rgba(139, 92, 246, 0.08) 0%, rgba(99, 102, 241, 0.03) 100%) !important;
                border-right: 1px solid rgba(255, 255, 255, 0.05) !important;
            }


            /* Text styles override */
            html.dark h3 {
                color: #f8fafc !important;
                font-weight: 700;
                letter-spacing: 0.5px;
            }

            /* Premium CTA button overrides */
            .btn-sso {
                background: linear-gradient(135deg, #8b5cf6 0%, #6d28d9 100%) !important;
                border: none !important;
                color: #ffffff !important;
                padding: 12px 24px !important;
                font-weight: 600 !important;
                border-radius: 8px !important;
                box-shadow: 0 4px 15px rgba(139, 92, 246, 0.3) !important;
                transition: transform 0.2s, box-shadow 0.2s !important;
            }

            .btn-sso:hover {
                transform: translateY(-1px);
                box-shadow: 0 6px 20px rgba(139, 92, 246, 0.4) !important;
            }

            .btn-sso:active {
                transform: translateY(1px);
            }
        </style>

        <body>
            <main class="main" id="top">
                <div class="container-fluid log-bg">
                    <div class="row min-vh-100 flex-center g-0">
                        <div class="col-lg-5 col-xxl-5 py-3 position-relative">
                            <div class="card login-card z-index-1">
                                <div class="card-body p-0">
                                    <div class="row g-0 h-100">
                                        <div class="col-md-5 text-center banner-section">
                                            <div class="position-relative p-4 pt-md-5 pb-md-7 light">
                                                <div class="row">
                                                    <div class="col-sm-12">
                                                        <!--<img src="assets/img/fintrex-logo.png" width="70%">-->
                                                    </div>
                                                </div>
                                                <div class="bg-holder bg-auth-card-shape">
                                                    <img src="assets/img/login_img.png" width="100%"
                                                        style="opacity: 0.8">
                                                </div>
                                                <div class="z-index-1 position-relative">
                                                    <p class="opacity-75 text-white"></p>
                                                </div>
                                            </div>
                                            <div class="mt-3 mb-4 mt-md-4 mb-md-5 light">
                                                <p class="text-white"><br><a
                                                        class="text-decoration-underline link-light"
                                                        href="register.html"></a></p>
                                                <p class="mb-0 mt-4 mt-md-5 fs--1 fw-semi-bold text-white opacity-75"><a
                                                        class="text-decoration-underline text-white" href="#!"></a> <a
                                                        class="text-decoration-underline text-white" href="#!"> </a></p>
                                            </div>
                                        </div>
                                        <div class="col-md-7 d-flex flex-center">
                                            <div class="p-4 p-md-5 flex-grow-1">
                                                <div class="row flex-between-center">
                                                    <div class="col-auto mb-3 d-flex align-items-center gap-2">
                                                        <h3 class="mb-0">LOGIN</h3>
                                                        <% if (isUatEnv) { %>
                                                            <span class="badge" style="background:#f59e0b;color:#111827;font-size:0.72rem;font-weight:800;letter-spacing:0.06em;padding:5px 10px;border-radius:999px;">UAT ENVIRONMENT</span>
                                                        <% } %>
                                                    </div>
                                                </div>
                                                <div id="error-message" class="alert alert-danger p-2 fs--1"
                                                    style="display: none;"></div>

                                                <% if (isAdAuth) { %>
                                                    <form id="adLoginForm">
                                                        <div class="mb-3">
                                                            <label class="form-label fs--1 fw-semi-bold" for="adUsername">Username</label>
                                                            <input class="form-control" id="adUsername" name="username" type="text" placeholder="Enter username" required autofocus autocomplete="username" />
                                                        </div>
                                                        <div class="mb-3">
                                                            <label class="form-label fs--1 fw-semi-bold" for="adPassword">Password</label>
                                                            <input class="form-control" id="adPassword" name="password" type="password" placeholder="Enter password" required autocomplete="current-password" />
                                                        </div>
                                                        <button id="adLoginBtn" class="btn btn-sso d-block w-100 mt-3" type="submit">
                                                            <span class="fas fa-sign-in-alt me-2"></span>Login
                                                        </button>
                                                    </form>
                                                <% } else { %>
                                                    <button id="ssoLoginBtn" class="btn btn-sso d-block w-100"
                                                        type="button">
                                                        <span class="fas fa-key me-2"></span>Login with SSO
                                                    </button>
                                                <% } %>
                                            </div>
                                        </div>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </main>


            <script src="${pageContext.request.contextPath}/vendors/popper/popper.min.js"></script>
            <script src="${pageContext.request.contextPath}/vendors/bootstrap/bootstrap.min.js"></script>
            <script src="${pageContext.request.contextPath}/vendors/anchorjs/anchor.min.js"></script>
            <script src="${pageContext.request.contextPath}/vendors/is/is.min.js"></script>
            <script src="${pageContext.request.contextPath}/vendors/fontawesome/all.min.js"></script>
            <script src="${pageContext.request.contextPath}/vendors/lodash/lodash.min.js"></script>
            <script
                src="${pageContext.request.contextPath}/polyfill.io/v3/polyfill.min58be.js?features=window.scroll"></script>
            <script src="${pageContext.request.contextPath}/vendors/list.js/list.min.js"></script>
            <script src="${pageContext.request.contextPath}/assets/js/theme.js"></script>

            <script>
                const AUTH_SERVER = 'https://auth.fintrexfinance.com:2083';
                const CTX = '<%= request.getContextPath() %>';
                const LOGIN_CSRF_TOKEN = '<%= loginCsrfToken %>';

                function getRedirectTarget() {
                    const p = new URLSearchParams(window.location.search);
                    const raw = (p.get('redirect') || '').trim();
                    if (raw && raw.startsWith('/') && !raw.startsWith('//') && !raw.includes('://') && !raw.includes('\\')) {
                        return raw;
                    }
                    return '/dashboard';
                }

                async function redirectToLoginSSO() {
                    const target = getRedirectTarget();
                    // Route directly to the whitelisted device-portal/login endpoint
                    const clientRedirectUrl = window.location.origin + CTX + '/login?sso=true';
                    window.location.href = AUTH_SERVER + '/auth/login?client_redirect_uri=' + encodeURIComponent(clientRedirectUrl) + '&redirect=' + encodeURIComponent(target);
                }

                async function handleSSOClick() {
                    const errorDiv = document.getElementById('error-message');
                    if (errorDiv) errorDiv.style.display = 'none';

                    const ssoBtn = document.getElementById('ssoLoginBtn');
                    ssoBtn.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>Connecting to SSO...';
                    ssoBtn.disabled = true;

                    try {
                        // Check if they already have an active session on the auth server
                        const res = await fetch(AUTH_SERVER + '/me', { credentials: 'include' });
                        if (res.ok) {
                            const ssoUser = await res.json();

                            // Establish local session (server verifies SSO token/cookie with AUTH_SERVER + CSRF token)
                            const localRes = await fetch(CTX + '/api/login-callback', {
                                method: 'POST',
                                headers: {
                                    'Content-Type': 'application/json',
                                    'X-CSRF-Token': LOGIN_CSRF_TOKEN
                                },
                                credentials: 'same-origin',
                                body: JSON.stringify(ssoUser)
                            });

                            if (localRes.ok) {
                                // Asynchronously fire pre-fetch dashboard data into browser cache in parallel background
                                const endpoints = [
                                    '/api/dashboard/stats',
                                    '/api/dashboard/business-chart',
                                    '/api/dashboard/dpd-comparison-chart',
                                    '/api/dashboard/device-status-charts',
                                    '/api/dashboard/highest-npl-model',
                                    '/api/dashboard/highest-npl-dealer',
                                    '/api/dashboard/vendor-payments-chart',
                                    '/api/dashboard/collections-dealer-wise'
                                ];
                                endpoints.forEach(ep => {
                                    fetch(CTX + ep).catch(err => console.warn("Preload failed for " + ep, err));
                                });
                                window.location.replace(CTX + getRedirectTarget());
                                return;
                            } else {
                                // Do NOT redirect back to SSO (prevents infinite ?sso=true loop); show exact server error
                                let msg = 'SSO login failed (HTTP ' + localRes.status + ').';
                                try {
                                    const errBody = await localRes.json();
                                    if (errBody && errBody.message) msg = errBody.message;
                                } catch (_) {}
                                if (errorDiv) {
                                    errorDiv.textContent = msg;
                                    errorDiv.style.display = 'block';
                                }
                                ssoBtn.innerHTML = '<span class="fas fa-key me-2"></span>Login with SSO';
                                ssoBtn.disabled = false;
                                return;
                            }
                        }
                    } catch (err) {
                        console.error('SSO verification check failed:', err);
                    }

                    // If check fails or not logged in, proceed to redirect to auth server login page
                    redirectToLoginSSO();
                }

                const ssoBtnEl = document.getElementById('ssoLoginBtn');
                if (ssoBtnEl) {
                    ssoBtnEl.addEventListener('click', handleSSOClick);
                    // Auto-trigger callback if returning from SSO server
                    const urlParams = new URLSearchParams(window.location.search);
                    if (urlParams.get('sso') === 'true') {
                        handleSSOClick();
                    }
                }

                const adForm = document.getElementById('adLoginForm');
                if (adForm) {
                    adForm.addEventListener('submit', async function (e) {
                        e.preventDefault();
                        const errorDiv = document.getElementById('error-message');
                        const btn = document.getElementById('adLoginBtn');
                        if (errorDiv) errorDiv.style.display = 'none';

                        const username = document.getElementById('adUsername').value.trim();
                        const password = document.getElementById('adPassword').value;

                        btn.disabled = true;
                        btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2" role="status"></span>Signing in...';

                        try {
                            const body = new URLSearchParams();
                            body.append('username', username);
                            body.append('password', password);

                            const res = await fetch(CTX + '/login', {
                                method: 'POST',
                                headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
                                credentials: 'same-origin',
                                body: body.toString()
                            });
                            const data = await res.json();
                            if (res.ok && data.success) {
                                window.location.replace(CTX + getRedirectTarget());
                                return;
                            }
                            if (errorDiv) {
                                errorDiv.textContent = data.message || 'Invalid username or password.';
                                errorDiv.style.display = 'block';
                            }
                        } catch (err) {
                            if (errorDiv) {
                                errorDiv.textContent = 'Login request failed: ' + err.message;
                                errorDiv.style.display = 'block';
                            }
                        } finally {
                            btn.disabled = false;
                            btn.innerHTML = '<span class="fas fa-sign-in-alt me-2"></span>Login';
                        }
                    });
                }
            </script>
        </body>

        </html>