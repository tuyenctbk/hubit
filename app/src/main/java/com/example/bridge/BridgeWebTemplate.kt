package com.example.bridge

object BridgeWebTemplate {

    fun getFaviconSvg(): String = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64" width="64" height="64">
  <defs>
    <linearGradient id="bg" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="#080E1E"/>
      <stop offset="50%" stop-color="#0F172A"/>
      <stop offset="100%" stop-color="#0284C7"/>
    </linearGradient>
    <linearGradient id="glow" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="#00E5FF"/>
      <stop offset="100%" stop-color="#6366F1"/>
    </linearGradient>
  </defs>
  <rect width="64" height="64" rx="16" fill="url(#bg)"/>
  <circle cx="32" cy="32" r="24" fill="none" stroke="url(#glow)" stroke-width="3" stroke-dasharray="80 30"/>
  <circle cx="32" cy="32" r="15" fill="#00E5FF" fill-opacity="0.2"/>
  <text x="32" y="41" font-family="-apple-system, system-ui, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif" font-size="24" font-weight="900" fill="#00E5FF" text-anchor="middle" letter-spacing="-1">H!</text>
</svg>"""

    fun getWebDashboardHtml(defaultLang: String, pinRequired: Boolean): String = """<!DOCTYPE html>
<html lang="$defaultLang">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
    <meta name="theme-color" content="#0b0f19">
    <title>Hubit! – TV Web Bridge</title>
    <link rel="icon" type="image/svg+xml" href="/favicon.svg">
    <link rel="apple-touch-icon" href="/favicon.svg">
    <style>
        * { box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; -webkit-tap-highlight-color: transparent; }
        body { background: #0b0f19; color: #f8fafc; padding: 16px 16px 72px; min-height: 100vh; max-width: 620px; margin: 0 auto; }
        .topbar { display: flex; justify-content: flex-end; gap: 6px; }
        .lang-btn { background: #1e293b; color: #cbd5e1; border: 1px solid #334155; border-radius: 8px; padding: 6px 12px; font-size: 12px; font-weight: 700; cursor: pointer; min-height: 36px; }
        .lang-btn.active { background: #00e5ff; color: #000; border-color: #00e5ff; }
        .header { text-align: center; margin-bottom: 18px; padding-top: 4px; }
        .logo-badge { display: inline-flex; align-items: center; justify-content: center; width: 48px; height: 48px; border-radius: 50%; background: linear-gradient(135deg, #00e5ff, #0284c7, #6366f1); margin-bottom: 8px; box-shadow: 0 0 18px rgba(0, 229, 255, 0.35); font-size: 22px; font-weight: 900; color: #000; }
        .header h1 { font-size: 22px; color: #00e5ff; font-weight: 800; letter-spacing: -0.4px; }
        .header p { color: #94a3b8; font-size: 13px; margin-top: 4px; }
        .card { background: #151d2a; border: 1px solid #1e293b; border-radius: 16px; padding: 16px; margin-bottom: 14px; box-shadow: 0 10px 25px rgba(0,0,0,0.3); }
        .card-header { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 10px; flex-wrap: wrap; }
        .card-title { font-size: 14px; font-weight: 700; color: #00e5ff; display: flex; align-items: center; gap: 8px; }
        .drop-zone { border: 2px dashed #00e5ff; border-radius: 12px; padding: 20px 14px; text-align: center; background: rgba(0, 229, 255, 0.03); cursor: pointer; transition: 0.2s; }
        .drop-zone:hover, .drop-zone.active { background: rgba(0, 229, 255, 0.1); border-color: #38bdf8; }
        .drop-text { color: #cbd5e1; font-size: 14px; font-weight: 600; }
        .drop-subtext { color: #64748b; font-size: 11px; margin-top: 4px; }
        input[type="file"] { display: none; }
        .input-group { display: flex; gap: 8px; margin-top: 8px; }
        input[type="text"], input[type="search"], input[type="password"] { flex: 1; min-width: 0; background: #0b0f19; border: 1px solid #334155; border-radius: 10px; padding: 10px 12px; color: #fff; font-size: 14px; outline: none; transition: 0.2s; }
        input[type="text"]:focus, input[type="search"]:focus, input[type="password"]:focus { border-color: #00e5ff; box-shadow: 0 0 10px rgba(0, 229, 255, 0.2); }
        button { background: linear-gradient(135deg, #00e5ff, #0284c7); color: #000; border: none; border-radius: 10px; padding: 10px 14px; font-weight: 700; cursor: pointer; transition: 0.15s; font-size: 13px; white-space: nowrap; }
        button:active { transform: scale(0.96); }
        button:disabled { opacity: 0.45; cursor: not-allowed; transform: none; }
        .btn-ghost { background: #1e293b; color: #cbd5e1; border: 1px solid #334155; padding: 6px 10px; font-size: 12px; border-radius: 8px; }
        .btn-preview { background: #312e81; color: #e0e7ff; border: 1px solid #4f46e5; padding: 6px 10px; font-size: 12px; border-radius: 8px; }
        .btn-dl { background: #10b981; color: #042f2e; text-decoration: none; border-radius: 8px; padding: 6px 10px; font-size: 12px; font-weight: 700; white-space: nowrap; }
        .filter-chips { display: flex; gap: 6px; overflow-x: auto; padding: 8px 0 4px; scrollbar-width: none; }
        .filter-chips::-webkit-scrollbar { display: none; }
        .chip { background: #0b0f19; color: #94a3b8; border: 1px solid #334155; border-radius: 999px; padding: 5px 11px; font-size: 12px; font-weight: 600; cursor: pointer; }
        .chip.active { background: #00e5ff; color: #000; border-color: #00e5ff; }
        .batch-bar { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-top: 8px; padding: 8px 10px; background: #0b0f19; border: 1px solid #1e293b; border-radius: 10px; flex-wrap: wrap; }
        .list { display: flex; flex-direction: column; gap: 8px; margin-top: 8px; max-height: 320px; overflow-y: auto; }
        .list-item { display: flex; align-items: center; justify-content: space-between; gap: 10px; background: #0b0f19; border: 1px solid #1e293b; border-radius: 10px; padding: 10px 12px; }
        .item-left { display: flex; align-items: center; gap: 10px; min-width: 0; flex: 1; }
        .file-check { width: 18px; height: 18px; accent-color: #00e5ff; cursor: pointer; flex-shrink: 0; }
        .item-info { min-width: 0; flex: 1; }
        .item-title { font-size: 13px; font-weight: 700; color: #f8fafc; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
        .item-meta { font-size: 11px; color: #94a3b8; margin-top: 2px; }
        .item-actions { display: flex; gap: 6px; align-items: center; flex-shrink: 0; }
        .empty { text-align: center; color: #64748b; font-size: 12px; padding: 16px 8px; }
        .remote-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; max-width: 320px; margin: 0 auto; }
        .btn-remote { background: #1e293b; color: #f8fafc; border: 1px solid #334155; height: 50px; border-radius: 12px; font-size: 16px; font-weight: bold; display: flex; align-items: center; justify-content: center; user-select: none; }
        .btn-remote:active { background: #00e5ff; color: #000; transform: scale(0.95); }
        .btn-remote.btn-ok { background: #00e5ff; color: #000; font-weight: 900; }
        .btn-remote.btn-special { background: #0f172a; border-color: #475569; font-size: 12px; }
        .status-toast { position: fixed; bottom: 20px; left: 50%; transform: translateX(-50%); background: #10b981; color: #fff; padding: 10px 20px; border-radius: 20px; font-weight: 600; font-size: 13px; display: none; box-shadow: 0 4px 15px rgba(0,0,0,0.5); z-index: 250; text-align: center; max-width: 90%; }
        .progress-bar-container { display: none; margin-top: 10px; background: #1e293b; border-radius: 8px; overflow: hidden; height: 8px; }
        .progress-bar-fill { background: linear-gradient(90deg, #00e5ff, #10b981); height: 100%; width: 0%; transition: width 0.2s; }
        .overlay { position: fixed; inset: 0; background: rgba(11, 15, 25, 0.94); display: none; align-items: center; justify-content: center; padding: 20px; z-index: 200; }
        .overlay.visible { display: flex; }
        .pin-box { width: 100%; max-width: 360px; background: #151d2a; border: 1px solid #00e5ff; border-radius: 18px; padding: 24px; text-align: center; box-shadow: 0 20px 50px rgba(0,0,0,0.6); }
        .pin-box h2 { color: #00e5ff; font-size: 18px; margin-bottom: 8px; }
        .pin-box p { color: #94a3b8; font-size: 13px; margin-bottom: 16px; }
        .pin-input { width: 100%; text-align: center; letter-spacing: 8px; font-size: 24px; font-weight: 800; margin-bottom: 12px; }
        .pin-error { color: #f43f5e; font-size: 12px; min-height: 18px; margin-bottom: 10px; }
        .preview-box { width: 100%; max-width: 560px; background: #151d2a; border: 1px solid #334155; border-radius: 18px; padding: 16px; box-shadow: 0 20px 50px rgba(0,0,0,0.7); }
        .preview-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 12px; }
        .preview-title { font-size: 14px; font-weight: 700; color: #f8fafc; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
        .preview-media { width: 100%; max-height: 65vh; border-radius: 12px; background: #000; display: flex; align-items: center; justify-content: center; overflow: hidden; }
        .preview-media video, .preview-media img { width: 100%; max-height: 65vh; object-fit: contain; border-radius: 12px; }
        .preview-media audio { width: 100%; padding: 16px 8px; }
    </style>
</head>
<body>
    <div class="overlay" id="pinOverlay">
        <div class="pin-box">
            <h2 data-i18n="pinTitle">Enter Pairing PIN</h2>
            <p data-i18n="pinDesc">Enter the 4-digit PIN shown on your Android TV screen</p>
            <input type="text" id="pinInput" class="pin-input" maxlength="4" inputmode="numeric" placeholder="0000">
            <div class="pin-error" id="pinError"></div>
            <button style="width:100%" onclick="submitPin()" data-i18n="pinUnlockBtn">Unlock Bridge</button>
        </div>
    </div>

    <div class="overlay" id="previewOverlay" onclick="if (event.target === this) closePreview()">
        <div class="preview-box">
            <div class="preview-head">
                <div class="preview-title" id="previewTitle"></div>
                <button class="btn-ghost" onclick="closePreview()" data-i18n="closeBtn">Close</button>
            </div>
            <div class="preview-media" id="previewContainer"></div>
        </div>
    </div>

    <div class="topbar">
        <button class="lang-btn" id="btnEn" onclick="setLang('en')">EN</button>
        <button class="lang-btn" id="btnVi" onclick="setLang('vi')">VI</button>
    </div>

    <div class="header">
        <div class="logo-badge">H!</div>
        <h1 data-i18n="title">Hubit! TV Bridge</h1>
        <p data-i18n="subtitle">Transfer files, preview media &amp; control TV</p>
    </div>

    <div class="card">
        <div class="card-header">
            <div class="card-title" data-i18n="uploadTitle">Send Files to TV</div>
        </div>
        <div class="drop-zone" id="dropZone" onclick="document.getElementById('fileInput').click()">
            <div class="drop-text" data-i18n="dropText">Tap to choose a file or drag &amp; drop here</div>
            <div class="drop-subtext" data-i18n="dropSub">APK, Video, Music, Images &amp; Documents</div>
        </div>
        <input type="file" id="fileInput" onchange="uploadSelectedFile(this.files[0])">
        <div class="progress-bar-container" id="uploadProgressContainer">
            <div class="progress-bar-fill" id="uploadProgressBar"></div>
        </div>
    </div>

    <div class="card">
        <div class="card-header">
            <div class="card-title" data-i18n="tvFilesTitle">Files on TV</div>
            <button class="btn-ghost" onclick="loadFiles()" data-i18n="refreshBtn">Refresh</button>
        </div>
        <div class="input-group" style="margin-top:0">
            <input type="search" id="fileSearchInput" data-i18n-placeholder="searchPlaceholder" placeholder="Search TV files..." oninput="renderFiles()">
        </div>
        <div class="filter-chips" id="fileTypeChips">
            <button class="chip active" data-type="ALL" onclick="setTypeFilter('ALL')" data-i18n="filterAll">All</button>
            <button class="chip" data-type="VIDEO" onclick="setTypeFilter('VIDEO')" data-i18n="filterVideo">Video</button>
            <button class="chip" data-type="AUDIO" onclick="setTypeFilter('AUDIO')" data-i18n="filterAudio">Audio</button>
            <button class="chip" data-type="IMAGE" onclick="setTypeFilter('IMAGE')" data-i18n="filterImage">Images</button>
            <button class="chip" data-type="APK" onclick="setTypeFilter('APK')">APK</button>
        </div>
        <div class="batch-bar" id="batchBar" style="display:none">
            <button class="btn-ghost" id="selectAllBtn" onclick="toggleSelectAll()"></button>
            <button id="downloadZipBtn" onclick="downloadSelectedZip()" disabled></button>
        </div>
        <div class="list" id="filesList"></div>
    </div>

    <div class="card">
        <div class="card-header">
            <div class="card-title" data-i18n="urlTitle">Send Link to TV</div>
        </div>
        <div class="input-group">
            <input type="text" id="urlInput" data-i18n-placeholder="urlPlaceholder" placeholder="Paste http(s):// file or stream link...">
            <button onclick="sendUrl()" data-i18n="downloadBtn">Download</button>
        </div>
    </div>

    <div class="card">
        <div class="card-header">
            <div class="card-title" data-i18n="clipTitle">Shared Clipboard</div>
            <div style="display:flex; gap:6px;">
                <button class="btn-ghost" onclick="clearAllClipboard()" data-i18n="clearAllBtn" style="color:#f87171;">Clear All</button>
                <button class="btn-ghost" onclick="loadClipboard()" data-i18n="refreshBtn">Refresh</button>
            </div>
        </div>
        <div class="input-group">
            <input type="text" id="clipboardInput" data-i18n-placeholder="clipPlaceholder" placeholder="Enter Wi-Fi password, link, or text...">
            <button onclick="sendClipboard()" data-i18n="sendBtn">Send</button>
        </div>
        <div class="list" id="clipboardList"></div>
    </div>

    <div class="card">
        <div class="card-header">
            <div class="card-title" data-i18n="remoteTitle">TV Remote Control</div>
        </div>
        <div class="remote-grid">
            <div></div>
            <button class="btn-remote" onclick="sendRemote('UP')">&#9650;</button>
            <div></div>

            <button class="btn-remote" onclick="sendRemote('LEFT')">&#9664;</button>
            <button class="btn-remote btn-ok" onclick="sendRemote('ENTER')">OK</button>
            <button class="btn-remote" onclick="sendRemote('RIGHT')">&#9654;</button>

            <div></div>
            <button class="btn-remote" onclick="sendRemote('DOWN')">&#9660;</button>
            <div></div>

            <button class="btn-remote btn-special" onclick="sendRemote('BACK')" data-i18n="btnBack">Back</button>
            <button class="btn-remote btn-special" onclick="sendRemote('HOME')" data-i18n="btnHome">Home</button>
            <button class="btn-remote btn-special" onclick="sendRemote('MUTE')" data-i18n="btnMute">Mute</button>

            <button class="btn-remote btn-special" onclick="sendRemote('VOL_DOWN')" data-i18n="btnVolDown">Vol -</button>
            <button class="btn-remote btn-special" onclick="sendRemote('MENU')" data-i18n="btnMenu">Menu</button>
            <button class="btn-remote btn-special" onclick="sendRemote('VOL_UP')" data-i18n="btnVolUp">Vol +</button>
        </div>
    </div>

    <div class="status-toast" id="toast"></div>

    <script>
        const i18n = {
            en: {
                title: 'Hubit! TV Bridge',
                subtitle: 'Transfer files, preview media & control TV',
                uploadTitle: 'Send Files to TV',
                dropText: 'Tap to choose a file or drag & drop here',
                dropSub: 'APK, Video, Music, Images & Documents',
                tvFilesTitle: 'Files on TV',
                refreshBtn: 'Refresh',
                searchPlaceholder: 'Search TV files...',
                filterAll: 'All',
                filterVideo: 'Video',
                filterAudio: 'Audio',
                filterImage: 'Images',
                selectAllBtn: 'Select All',
                clearSelBtn: 'Clear Selection',
                zipBtn: 'Download ZIP',
                previewBtn: 'Preview',
                closeBtn: 'Close',
                urlTitle: 'Send Link to TV',
                urlPlaceholder: 'Paste http(s):// file or stream link...',
                downloadBtn: 'Download',
                clipTitle: 'Shared Clipboard',
                clipPlaceholder: 'Enter Wi-Fi password, link, or text...',
                sendBtn: 'Send',
                copyBtn: 'Copy',
                remoteTitle: 'TV Remote Control',
                btnBack: 'Back', btnHome: 'Home', btnMute: 'Mute',
                btnVolDown: 'Vol -', btnMenu: 'Menu', btnVolUp: 'Vol +',
                emptyFiles: 'No matching files on TV',
                emptyClip: 'No clipboard items yet',
                getBtn: 'Save',
                uploading: 'Uploading: ',
                uploaded: 'Sent to TV: ',
                uploadErr: 'Upload failed',
                connErr: 'Connection lost to TV',
                urlSent: 'Download command sent to TV',
                urlErr: 'Please enter a valid http(s):// URL',
                clipSent: 'Sent to TV clipboard',
                clipCopied: 'Copied to phone clipboard',
                clipErr: 'Clipboard sync failed',
                remoteSent: 'Sent: ',
                remoteErr: 'Remote command failed',
                streamOnly: 'Stream',
                pinTitle: 'Enter Pairing PIN',
                pinDesc: 'Enter the 4-digit PIN shown on your Android TV screen',
                pinUnlockBtn: 'Unlock Bridge',
                pinInvalid: 'Invalid PIN. Check the TV screen and try again.',
                pinLocked: 'Too many failed attempts. Wait ',
                deleteBtn: 'Delete',
                clearAllBtn: 'Clear All',
                confirmDelFile: 'Delete this file from TV?',
                confirmDelClip: 'Clear all clipboard entries?',
                deletedToast: 'Deleted',
                clearedToast: 'Clipboard cleared',
                zipPreparing: 'Preparing ZIP download...'
            },
            vi: {
                title: 'Hubit! TV Bridge',
                subtitle: 'Chuyển file, xem trước media & điều khiển TV',
                uploadTitle: 'Gửi file lên TV',
                dropText: 'Chạm để chọn file hoặc kéo thả vào đây',
                dropSub: 'Hỗ trợ APK, Video, Nhạc, Ảnh & Tài liệu',
                tvFilesTitle: 'File trên TV',
                refreshBtn: 'Làm mới',
                searchPlaceholder: 'Tìm file trên TV...',
                filterAll: 'Tất cả',
                filterVideo: 'Video',
                filterAudio: 'Nhạc',
                filterImage: 'Ảnh',
                selectAllBtn: 'Chọn hết',
                clearSelBtn: 'Bỏ chọn',
                zipBtn: 'Tải ZIP',
                previewBtn: 'Xem',
                closeBtn: 'Đóng',
                urlTitle: 'Gửi link tải lên TV',
                urlPlaceholder: 'Dán link http(s):// tệp hoặc luồng phát...',
                downloadBtn: 'Tải về',
                clipTitle: 'Clipboard chung',
                clipPlaceholder: 'Nhập mật khẩu Wi-Fi, link hoặc văn bản...',
                sendBtn: 'Gửi',
                copyBtn: 'Chép',
                remoteTitle: 'Điều khiển TV từ xa',
                btnBack: 'Quay lại', btnHome: 'Trang chủ', btnMute: 'Tắt tiếng',
                btnVolDown: 'Âm -', btnMenu: 'Menu', btnVolUp: 'Âm +',
                emptyFiles: 'Không có file nào phù hợp',
                emptyClip: 'Chưa có mục clipboard nào',
                getBtn: 'Lưu',
                uploading: 'Đang gửi: ',
                uploaded: 'Đã gửi lên TV: ',
                uploadErr: 'Lỗi gửi file',
                connErr: 'Mất kết nối tới TV',
                urlSent: 'TV đã nhận lệnh tải',
                urlErr: 'Vui lòng nhập link http(s):// hợp lệ',
                clipSent: 'Đã gửi vào clipboard TV',
                clipCopied: 'Đã sao chép vào điện thoại',
                clipErr: 'Gửi clipboard thất bại',
                remoteSent: 'Đã gửi phím: ',
                remoteErr: 'Gửi lệnh remote thất bại',
                streamOnly: 'Luồng phát',
                pinTitle: 'Nhập mã PIN ghép nối',
                pinDesc: 'Nhập mã PIN 4 chữ số đang hiển thị trên màn hình TV',
                pinUnlockBtn: 'Mở khóa Bridge',
                pinInvalid: 'Mã PIN không đúng. Vui lòng kiểm tra trên TV.',
                pinLocked: 'Quá nhiều lần thử sai. Vui lòng chờ ',
                deleteBtn: 'Xóa',
                clearAllBtn: 'Xóa hết',
                confirmDelFile: 'Xóa tệp này khỏi TV?',
                confirmDelClip: 'Xóa toàn bộ clipboard?',
                deletedToast: 'Đã xóa',
                clearedToast: 'Đã xóa toàn bộ clipboard',
                zipPreparing: 'Đang tạo gói ZIP...'
            }
        };

        const PIN_REQUIRED = $pinRequired;
        const urlParams = new URLSearchParams(window.location.search);
        let pairingPin = urlParams.get('pin') || localStorage.getItem('hubit_pin') || '';
        if (urlParams.get('pin')) {
            localStorage.setItem('hubit_pin', pairingPin);
        }

        let allFiles = [];
        let activeTypeFilter = 'ALL';
        const selectedFileIds = new Set();

        function apiHeaders(extra = {}) {
            const headers = Object.assign({}, extra);
            if (pairingPin) headers['X-Hubit-Pin'] = pairingPin;
            return headers;
        }

        function showPinOverlay(showError = false) {
            document.getElementById('pinOverlay').classList.add('visible');
            document.getElementById('pinError').textContent = showError ? t('pinInvalid') : '';
            setTimeout(() => document.getElementById('pinInput').focus(), 100);
        }

        function hidePinOverlay() {
            document.getElementById('pinOverlay').classList.remove('visible');
            document.getElementById('pinError').textContent = '';
        }

        function submitPin() {
            const val = document.getElementById('pinInput').value.trim();
            fetch('/api/auth', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ pin: val })
            })
            .then(async r => {
                if (r.status === 429) {
                    const data = await r.json().catch(() => ({}));
                    const waitSec = data.retryAfterSec || 60;
                    document.getElementById('pinOverlay').classList.add('visible');
                    document.getElementById('pinError').textContent = t('pinLocked') + waitSec + 's.';
                    return;
                }
                if (!r.ok) {
                    showPinOverlay(true);
                    return;
                }
                pairingPin = val;
                localStorage.setItem('hubit_pin', val);
                hidePinOverlay();
                loadFiles();
                loadClipboard();
            })
            .catch(() => showPinOverlay(true));
        }

        function apiFetch(url, options = {}) {
            options.headers = apiHeaders(options.headers || {});
            return fetch(url, options).then(r => {
                if (r.status === 401) {
                    showPinOverlay(true);
                    throw new Error('PIN required');
                }
                return r;
            });
        }

        let lang = localStorage.getItem('hubit_lang') || '$defaultLang';
        if (lang !== 'en' && lang !== 'vi') lang = 'en';

        function t(key) { return (i18n[lang] && i18n[lang][key]) || i18n.en[key] || key; }

        function setLang(newLang) {
            lang = newLang;
            localStorage.setItem('hubit_lang', lang);
            document.documentElement.lang = lang;
            document.getElementById('btnEn').classList.toggle('active', lang === 'en');
            document.getElementById('btnVi').classList.toggle('active', lang === 'vi');
            document.querySelectorAll('[data-i18n]').forEach(el => {
                el.textContent = t(el.getAttribute('data-i18n'));
            });
            document.querySelectorAll('[data-i18n-placeholder]').forEach(el => {
                el.setAttribute('placeholder', t(el.getAttribute('data-i18n-placeholder')));
            });
            renderFiles();
            if (!PIN_REQUIRED || pairingPin) {
                loadClipboard();
            }
        }

        function vibratePhone() {
            if (window.navigator && window.navigator.vibrate) window.navigator.vibrate(20);
        }

        function showToast(msg, isError = false) {
            const el = document.getElementById('toast');
            el.textContent = msg;
            el.style.background = isError ? '#e11d48' : '#059669';
            el.style.display = 'block';
            clearTimeout(window.__toastTimer);
            window.__toastTimer = setTimeout(() => { el.style.display = 'none'; }, 2600);
        }

        function formatBytes(bytes) {
            if (!bytes || bytes <= 0) return '—';
            if (bytes >= 1073741824) return (bytes / 1073741824).toFixed(2) + ' GB';
            if (bytes >= 1048576) return (bytes / 1048576).toFixed(1) + ' MB';
            if (bytes >= 1024) return Math.round(bytes / 1024) + ' KB';
            return bytes + ' B';
        }

        function setTypeFilter(type) {
            activeTypeFilter = type;
            document.querySelectorAll('#fileTypeChips .chip').forEach(btn => {
                btn.classList.toggle('active', btn.getAttribute('data-type') === type);
            });
            renderFiles();
        }

        function previewCategory(f) {
            if (!f.downloadable) return null;
            const tUpper = (f.type || '').toUpperCase();
            if (tUpper === 'VIDEO' || tUpper === 'AUDIO' || tUpper === 'IMAGE') return tUpper;
            const name = (f.title || '').toLowerCase();
            if (/\.(mp4|mkv|webm|mov)$/.test(name)) return 'VIDEO';
            if (/\.(mp3|m4a|wav|aac|ogg|flac)$/.test(name)) return 'AUDIO';
            if (/\.(jpg|jpeg|png|webp|gif)$/.test(name)) return 'IMAGE';
            return null;
        }

        function openPreview(f, kind) {
            const overlay = document.getElementById('previewOverlay');
            const titleEl = document.getElementById('previewTitle');
            const container = document.getElementById('previewContainer');
            titleEl.textContent = f.title || '';
            container.innerHTML = '';

            const pinSuffix = pairingPin ? '&pin=' + encodeURIComponent(pairingPin) : '';
            const src = '/api/download?id=' + encodeURIComponent(f.id) + '&inline=1' + pinSuffix;

            if (kind === 'VIDEO') {
                const v = document.createElement('video');
                v.controls = true;
                v.playsInline = true;
                v.autoplay = true;
                v.src = src;
                container.appendChild(v);
            } else if (kind === 'AUDIO') {
                const a = document.createElement('audio');
                a.controls = true;
                a.autoplay = true;
                a.src = src;
                container.appendChild(a);
            } else {
                const img = document.createElement('img');
                img.src = src;
                img.alt = f.title || 'Preview';
                container.appendChild(img);
            }
            overlay.classList.add('visible');
        }

        function closePreview() {
            const overlay = document.getElementById('previewOverlay');
            const container = document.getElementById('previewContainer');
            container.querySelectorAll('video, audio').forEach(el => { try { el.pause(); } catch (e) {} });
            container.innerHTML = '';
            overlay.classList.remove('visible');
        }

        function getFilteredFiles() {
            const q = (document.getElementById('fileSearchInput').value || '').trim().toLowerCase();
            return allFiles.filter(f => {
                const matchesType = activeTypeFilter === 'ALL' || (f.type || '').toUpperCase() === activeTypeFilter;
                const matchesSearch = !q || (f.title || '').toLowerCase().includes(q);
                return matchesType && matchesSearch;
            });
        }

        function updateBatchBar(filteredFiles) {
            const downloadable = filteredFiles.filter(f => f.downloadable);
            const bar = document.getElementById('batchBar');
            if (downloadable.length === 0) {
                bar.style.display = 'none';
                return;
            }
            bar.style.display = 'flex';
            const validSelected = [...selectedFileIds].filter(id => allFiles.some(f => f.id === id && f.downloadable));
            const allVisibleSelected = downloadable.every(f => selectedFileIds.has(f.id));
            document.getElementById('selectAllBtn').textContent = allVisibleSelected ? t('clearSelBtn') : t('selectAllBtn');
            const zipBtn = document.getElementById('downloadZipBtn');
            zipBtn.textContent = t('zipBtn') + ' (' + validSelected.length + ')';
            zipBtn.disabled = validSelected.length === 0;
        }

        function toggleSelectAll() {
            const downloadable = getFilteredFiles().filter(f => f.downloadable);
            const allVisibleSelected = downloadable.length > 0 && downloadable.every(f => selectedFileIds.has(f.id));
            if (allVisibleSelected) {
                downloadable.forEach(f => selectedFileIds.delete(f.id));
            } else {
                downloadable.forEach(f => selectedFileIds.add(f.id));
            }
            renderFiles();
        }

        function downloadSelectedZip() {
            const ids = [...selectedFileIds].filter(id => allFiles.some(f => f.id === id && f.downloadable));
            if (ids.length === 0) return;
            vibratePhone();
            showToast(t('zipPreparing'));
            const pinSuffix = pairingPin ? '&pin=' + encodeURIComponent(pairingPin) : '';
            window.location.href = '/api/download-zip?ids=' + encodeURIComponent(ids.join(',')) + pinSuffix;
        }

        function renderFiles() {
            const container = document.getElementById('filesList');
            container.innerHTML = '';
            const files = getFilteredFiles();
            updateBatchBar(files);

            if (files.length === 0) {
                const empty = document.createElement('div');
                empty.className = 'empty';
                empty.textContent = t('emptyFiles');
                container.appendChild(empty);
                return;
            }

            files.forEach(f => {
                const row = document.createElement('div');
                row.className = 'list-item';

                const left = document.createElement('div');
                left.className = 'item-left';

                if (f.downloadable) {
                    const cb = document.createElement('input');
                    cb.type = 'checkbox';
                    cb.className = 'file-check';
                    cb.checked = selectedFileIds.has(f.id);
                    cb.onchange = () => {
                        if (cb.checked) selectedFileIds.add(f.id);
                        else selectedFileIds.delete(f.id);
                        updateBatchBar(getFilteredFiles());
                    };
                    left.appendChild(cb);
                }

                const info = document.createElement('div');
                info.className = 'item-info';

                const title = document.createElement('div');
                title.className = 'item-title';
                title.textContent = f.title;

                const meta = document.createElement('div');
                meta.className = 'item-meta';
                meta.textContent = f.type + ' • ' + formatBytes(f.size);

                info.appendChild(title);
                info.appendChild(meta);
                left.appendChild(info);
                row.appendChild(left);

                const actions = document.createElement('div');
                actions.className = 'item-actions';

                const pKind = previewCategory(f);
                if (pKind) {
                    const pBtn = document.createElement('button');
                    pBtn.className = 'btn-preview';
                    pBtn.textContent = t('previewBtn');
                    pBtn.onclick = () => openPreview(f, pKind);
                    actions.appendChild(pBtn);
                }

                if (f.downloadable) {
                    const link = document.createElement('a');
                    link.className = 'btn-dl';
                    const pinSuffix = pairingPin ? '&pin=' + encodeURIComponent(pairingPin) : '';
                    link.href = '/api/download?id=' + encodeURIComponent(f.id) + pinSuffix;
                    link.textContent = t('getBtn');
                    actions.appendChild(link);
                } else {
                    const tag = document.createElement('span');
                    tag.className = 'item-meta';
                    tag.textContent = t('streamOnly');
                    actions.appendChild(tag);
                }

                const delBtn = document.createElement('button');
                delBtn.className = 'btn-ghost';
                delBtn.style.color = '#f87171';
                delBtn.textContent = t('deleteBtn');
                delBtn.onclick = () => deleteTvFile(f.id);
                actions.appendChild(delBtn);

                row.appendChild(actions);
                container.appendChild(row);
            });
        }

        function loadFiles() {
            apiFetch('/api/files')
                .then(r => r.json())
                .then(data => {
                    allFiles = data.files || [];
                    const validIds = new Set(allFiles.map(f => f.id));
                    [...selectedFileIds].forEach(id => { if (!validIds.has(id)) selectedFileIds.delete(id); });
                    renderFiles();
                })
                .catch(() => {});
        }

        function deleteTvFile(id) {
            if (!confirm(t('confirmDelFile'))) return;
            apiFetch('/api/files/delete', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ id: id })
            })
            .then(r => {
                if (!r.ok) throw new Error();
                selectedFileIds.delete(id);
                showToast(t('deletedToast'));
                loadFiles();
            })
            .catch(() => showToast(t('connErr'), true));
        }

        function loadClipboard() {
            apiFetch('/api/clipboard')
                .then(r => r.json())
                .then(data => {
                    const container = document.getElementById('clipboardList');
                    container.innerHTML = '';
                    const items = data.items || [];
                    if (items.length === 0) {
                        const empty = document.createElement('div');
                        empty.className = 'empty';
                        empty.textContent = t('emptyClip');
                        container.appendChild(empty);
                        return;
                    }
                    items.forEach(c => {
                        const row = document.createElement('div');
                        row.className = 'list-item';

                        const info = document.createElement('div');
                        info.className = 'item-info';

                        const title = document.createElement('div');
                        title.className = 'item-title';
                        title.textContent = c.content;

                        const meta = document.createElement('div');
                        meta.className = 'item-meta';
                        meta.textContent = c.senderName || 'TV';

                        info.appendChild(title);
                        info.appendChild(meta);
                        row.appendChild(info);

                        const actions = document.createElement('div');
                        actions.className = 'item-actions';

                        const btn = document.createElement('button');
                        btn.className = 'btn-ghost';
                        btn.textContent = t('copyBtn');
                        btn.onclick = () => {
                            if (navigator.clipboard && navigator.clipboard.writeText) {
                                navigator.clipboard.writeText(c.content).then(() => showToast(t('clipCopied'))).catch(() => fallbackCopyText(c.content));
                            } else {
                                fallbackCopyText(c.content);
                            }
                        };
                        actions.appendChild(btn);

                        const delBtn = document.createElement('button');
                        delBtn.className = 'btn-ghost';
                        delBtn.style.color = '#f87171';
                        delBtn.textContent = t('deleteBtn');
                        delBtn.onclick = () => deleteClipItem(c.id);
                        actions.appendChild(delBtn);

                        row.appendChild(actions);
                        container.appendChild(row);
                    });
                })
                .catch(() => {});
        }

        function deleteClipItem(id) {
            apiFetch('/api/clipboard/delete', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ id: id })
            })
            .then(r => {
                if (!r.ok) throw new Error();
                showToast(t('deletedToast'));
                loadClipboard();
            })
            .catch(() => showToast(t('connErr'), true));
        }

        function clearAllClipboard() {
            if (!confirm(t('confirmDelClip'))) return;
            apiFetch('/api/clipboard/delete', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ all: true })
            })
            .then(r => {
                if (!r.ok) throw new Error();
                showToast(t('clearedToast'));
                loadClipboard();
            })
            .catch(() => showToast(t('connErr'), true));
        }

        function uploadSelectedFile(file) {
            if (!file) return;
            vibratePhone();
            const progressContainer = document.getElementById('uploadProgressContainer');
            const progressBar = document.getElementById('uploadProgressBar');
            progressContainer.style.display = 'block';
            progressBar.style.width = '0%';
            showToast(t('uploading') + file.name);

            const xhr = new XMLHttpRequest();
            xhr.open('POST', '/api/upload', true);
            xhr.setRequestHeader('X-File-Name', encodeURIComponent(file.name));
            xhr.setRequestHeader('Content-Type', 'application/octet-stream');
            if (pairingPin) xhr.setRequestHeader('X-Hubit-Pin', pairingPin);

            xhr.upload.onprogress = function(e) {
                if (e.lengthComputable) {
                    progressBar.style.width = Math.round((e.loaded / e.total) * 100) + '%';
                }
            };
            xhr.onload = function() {
                progressContainer.style.display = 'none';
                if (xhr.status === 200) {
                    vibratePhone();
                    showToast(t('uploaded') + file.name);
                    setTimeout(loadFiles, 500);
                } else if (xhr.status === 401) {
                    showPinOverlay(true);
                } else {
                    showToast(t('uploadErr'), true);
                }
                document.getElementById('fileInput').value = '';
            };
            xhr.onerror = function() {
                progressContainer.style.display = 'none';
                showToast(t('connErr'), true);
                document.getElementById('fileInput').value = '';
            };
            xhr.send(file);
        }

        function sendUrl() {
            vibratePhone();
            const input = document.getElementById('urlInput');
            const val = input.value.trim();
            if (!val || (!val.startsWith('http://') && !val.startsWith('https://'))) {
                showToast(t('urlErr'), true);
                return;
            }
            apiFetch('/api/url', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ url: val })
            })
            .then(r => {
                if (!r.ok) throw new Error();
                return r.json();
            })
            .then(() => {
                showToast(t('urlSent'));
                input.value = '';
                setTimeout(loadFiles, 800);
            })
            .catch(() => showToast(t('connErr'), true));
        }

        function sendClipboard() {
            vibratePhone();
            const input = document.getElementById('clipboardInput');
            const val = input.value.trim();
            if (!val) return;
            apiFetch('/api/clipboard', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ text: val })
            })
            .then(r => {
                if (!r.ok) throw new Error();
                return r.json();
            })
            .then(() => {
                showToast(t('clipSent'));
                input.value = '';
                setTimeout(loadClipboard, 400);
            })
            .catch(() => showToast(t('clipErr'), true));
        }

        function sendRemote(key) {
            vibratePhone();
            apiFetch('/api/remote', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ key: key })
            })
            .then(r => {
                if (!r.ok) throw new Error();
                showToast(t('remoteSent') + key);
            })
            .catch(() => showToast(t('remoteErr'), true));
        }

        const dropZone = document.getElementById('dropZone');
        ['dragenter', 'dragover'].forEach(name => {
            dropZone.addEventListener(name, (e) => { e.preventDefault(); dropZone.classList.add('active'); }, false);
        });
        ['dragleave', 'drop'].forEach(name => {
            dropZone.addEventListener(name, (e) => { e.preventDefault(); dropZone.classList.remove('active'); }, false);
        });
        dropZone.addEventListener('drop', (e) => {
            const files = e.dataTransfer.files;
            if (files.length > 0) uploadSelectedFile(files[0]);
        });

        document.getElementById('pinInput').addEventListener('keydown', (e) => {
            if (e.key === 'Enter') submitPin();
        });

        function fallbackCopyText(text) {
            try {
                const ta = document.createElement('textarea');
                ta.value = text;
                ta.style.position = 'fixed';
                ta.style.left = '-9999px';
                document.body.appendChild(ta);
                ta.select();
                const ok = document.execCommand('copy');
                document.body.removeChild(ta);
                if (ok) showToast(t('clipCopied'));
            } catch (e) {}
        }

        setLang(lang);
        if (!PIN_REQUIRED || pairingPin) {
            loadFiles();
        } else {
            showPinOverlay(false);
        }
    </script>
</body>
</html>"""
}
