#!/usr/bin/env python3
# -*- coding: utf-8 -*-

import csv
import re
import sys

# Google Play Store Listing Requirements & ASO Rules:
# 1. App Title (appName): Max 30 characters. Brand + short value message.
#    No emojis, no ALL CAPS, no promo buzzwords ("Free", "Best", "#1", "Top", etc.).
# 2. Short Description: Max 80 characters. High-impact value hook for ASO.
# 3. Full Description: Max 4000 characters. Structured, natural keywords, zero spam.
# 4. Matches all 21 languages supported in the app (en-US + 20 localized languages).

BANNED_TITLE_WORDS = re.compile(
    r"\b(free|best|#1|top|gratis|promoci[oó]n|mi[eễ]n ph[ií]|t[oố]t nh[aấ]t|gratuit|kostenlos|migliore|лучш|бесплатн|無料|무료|免费|مجاني|मुफ़्त|ฟรี|ücretsiz|darmowy|bezpłatny)\b",
    re.IGNORECASE,
)
EMOJI_RE = re.compile(r"[\U00010000-\U0010ffff]")

STORE_DATA = [
    {
        "code": "en-US",
        "name": "English (United States)",
        "title": "Hubit: Fast TV Files & Bridge",  # 29 chars
        "short_desc": "Send files to TV over Wi-Fi, grab web links, play IPTV and clean storage.",  # 75 chars
        "full_desc": """Hubit! is an all-in-one Wi-Fi file transfer tool, multi-thread downloader, media hub, IPTV player, and storage cleaner built for Android TV, Google TV, phones, and tablets.

Send APKs, videos, music, documents, and clipboard text between your phone, PC, and TV over local Wi-Fi—no cables, USB sticks, or cloud accounts needed.

KEY FEATURES:

1. THE BRIDGE – WI-FI DASHBOARD & WEB REMOTE
• Instant Browser Access: Open the on-screen IP or scan the QR code from any phone or PC to upload and browse TV files.
• Search, Preview & Batch ZIP: Filter folders, preview videos/audio/images in your browser, and download multiple files as a single ZIP.
• 4-Digit PIN Protection: Lock your local Bridge session with a PIN and automatic lockout after repeated wrong attempts.
• Clipboard & Web Remote: Paste passwords, links, and navigate TV playback directly from your phone.

2. DOWNLOADS & TV WEB BROWSER
• Multi-Thread Downloader: Accelerate APKs, videos, and large files with live notification controls (Pause, Resume, Retry, Cancel).
• Remote-Friendly Browser: Browse comfortably with D-pad controls, bookmarks, history, and a persistent AdBlocker toggle.
• Multi-Link Media Sniffer: Automatically detects playable streams and direct download links while browsing.

3. THE HUB – FILES, FTP/SMB, IPTV & APPS
• File & Media Organizer: Browse Videos, Audio, Documents, APKs, and folders with sorting by name/size/date, New Folder, ZIP export, and audio queue playback.
• Local FTP & SMB Shares: Connect to NAS or PC network folders and search remote files smoothly.
• IPTV Player & Editor: Import local or remote M3U/M3U8 lists, filter by group, add/edit/export channels, and pin favorites to Home.
• Sideloaded App Manager: Discover, launch, install, and uninstall apps hidden from the standard TV launcher.

4. CLEANER – STORAGE ANALYZER & RAM BOOST
• Storage Analyzer & Large Files: Inspect disk usage and bulk-clean oversized or leftover APK installer files.
• Deep Cache & RAM Boost: Free memory and temporary clutter for smoother 4K playback, with optional scheduled cleanup.

5. PRIVATE & READY IN 21 LANGUAGES
• 100% Local Processing: Transfers stay on your home Wi-Fi with zero analytics tracking or ad SDKs.
• Full Backup & Multilingual UI: Export/restore JSON backups and switch between English and 20 translated languages."""
    },
    {
        "code": "vi",
        "name": "Vietnamese",
        "title": "Hubit: Truyền File & Web TV",  # 27 chars
        "short_desc": "Gửi file qua Wi-Fi lên TV, tải nhanh, xem IPTV và dọn bộ nhớ gọn nhẹ.",  # 71 chars
        "full_desc": """Hubit! là ứng dụng tiện ích toàn diện giúp truyền file qua Wi-Fi, tải dữ liệu đa luồng, quản lý tệp, phát IPTV và dọn dẹp bộ nhớ cho Android TV, Google TV, điện thoại và máy tính bảng.

Chuyển nhanh file, gói APK, video, nhạc và văn bản clipboard giữa điện thoại, máy tính và TV trong mạng Wi-Fi nội bộ—không cần dây cáp, USB hay tài khoản đám mây.

TÍNH NĂNG CHÍNH:

1. THE BRIDGE – BẢNG ĐIỀU KHIỂN WEB & REMOTE WIFI
• Kết nối trình duyệt tức thì: Mở địa chỉ IP hoặc quét mã QR trên điện thoại/PC để tải lên và quản lý file trên TV.
• Tìm kiếm, xem trước & tải ZIP: Lọc thư mục, xem trước ảnh/nhạc/video trên web và nén nhiều tệp thành file ZIP để tải về.
• Khóa mã PIN 4 số: Bảo vệ phiên truyền file cục bộ kèm tự động tạm khóa nếu nhập sai nhiều lần.
• Đồng bộ Clipboard & Điều khiển từ xa: Gửi mật khẩu, link dài và điều khiển TV ngay từ trình duyệt điện thoại.

2. TẢI XUỐNG & TRÌNH DUYỆT WEB CHO TV
• Trình tải đa luồng: Tăng tốc tải APK và video lớn kèm nút Tạm dừng, Tiếp tục, Thử lại ngay trên thông báo.
• Trình duyệt tối ưu D-pad: Lướt web bằng remote với dấu trang, lịch sử và công tắc chặn quảng cáo.
• Bắt đa liên kết media: Tự động phát hiện nhiều luồng phát và tệp tải về khi lướt web.

3. THE HUB – TỆP TIN, FTP/SMB, IPTV & ỨNG DỤNG
• Quản lý tệp & media: Sắp xếp theo tên/dung lượng/ngày, tạo thư mục mới, chia sẻ ZIP và hàng đợi phát nhạc.
• Chia sẻ mạng FTP & SMB: Kết nối NAS hoặc thư mục PC nội bộ và tìm kiếm tệp từ xa nhanh chóng.
• Trình phát & sửa IPTV: Nhập danh sách M3U/M3U8, lọc theo nhóm, thêm/sửa/xuất kênh và ghim kênh yêu thích ra Màn hình chính.
• Quản lý app Sideload: Mở, cài đặt và gỡ bỏ các ứng dụng ẩn trên giao diện TV.

4. DỌN DẸP – PHÂN TÍCH Ổ ĐĨA & TĂNG TỐC RAM
• Tìm tệp lớn & xóa hàng loạt: Kiểm tra dung lượng trống, xóa tệp nặng hoặc gói APK cài đặt dư thừa.
• Giải phóng RAM & bộ đệm: Tối ưu bộ nhớ giúp xem phim 4K mượt mà với lịch dọn dẹp tùy chọn.

5. RIÊNG TƯ & HỖ TRỢ 21 NGÔN NGỮ
• Hoàn toàn nội bộ: Dữ liệu truyền trực tiếp qua Wi-Fi gia đình, không thu thập dữ liệu hay chèn SDK quảng cáo.
• Sao lưu JSON & đa ngôn ngữ: Dễ dàng sao lưu cấu hình và chuyển đổi 21 ngôn ngữ hiển thị."""
    },
    {
        "code": "es-ES",
        "name": "Spanish (Spain)",
        "title": "Hubit: Archivos y Puente TV",  # 27 chars
        "short_desc": "Envía archivos al TV por Wi-Fi, descarga enlaces, reproduce IPTV y limpia.",  # 75 chars
        "full_desc": """Hubit! es una utilidad todo en uno para transferir archivos por Wi-Fi, descargar enlaces multihilo, gestionar medios, reproducir IPTV y liberar espacio en Android TV, Google TV, móviles y tabletas.

Transfiere APK, vídeos, música, documentos y textos entre tu teléfono, PC y televisor mediante tu Wi-Fi local, sin cables, memorias USB ni cuentas en la nube.

FUNCIONES CLAVE:

1. THE BRIDGE – PANEL WEB WI-FI Y MANDO
• Acceso inmediato: Abre la IP en pantalla o escanea el QR desde tu móvil o PC para subir y explorar archivos del TV.
• Buscar, previsualizar y ZIP: Filtra carpetas, reproduce vídeos/audio en el navegador y descarga varios archivos en un ZIP.
• Bloqueo con PIN de 4 dígitos: Protege el acceso local con bloqueo automático ante intentos fallidos.
• Portapapeles y mando web: Envía enlaces o contraseñas largas y controla la reproducción desde el teléfono.

2. DESCARGAS Y NAVEGADOR DE TV
• Descargas multihilo: Acelera APK y archivos grandes con controles directos en la notificación (Pausa, Reanudar, Cancelar).
• Navegador adaptado a TV: Usa el mando cómodamente con marcadores, historial y bloqueo de anuncios persistente.
• Detector multienlace: Captura automáticamente transmisiones y enlaces descargables mientras navegas.

3. THE HUB – ARCHIVOS, FTP/SMB, IPTV Y APPS
• Gestor de archivos y biblioteca: Ordena por nombre/tamaño/fecha, crea carpetas, comparte en ZIP y usa cola de audio.
• Redes locales FTP y SMB: Conecta carpetas de tu PC o NAS y busca archivos remotos fácilmente.
• Reproductor y editor IPTV: Importa listas M3U/M3U8, filtra grupos, edita/exporta canales y fija favoritos en Inicio.
• Gestor de apps sideload: Descubre, abre, instala y desinstala aplicaciones ocultas del launcher de TV.

4. LIMPIADOR – ANALIZADOR DE DISCO Y RAM
• Buscador de archivos grandes: Detecta qué ocupa espacio y elimina en lote instaladores APK o archivos pesados.
• Caché y RAM en 1 toque: Libera memoria para reproducir vídeo 4K sin cortes, con limpieza programable.

5. PRIVACIDAD Y 21 IDIOMAS
• 100% local: Todas las transferencias ocurren en tu red Wi-Fi doméstica, sin rastreadores ni SDKs de anuncios.
• Copia JSON y 21 idiomas: Exporta/restaura tu configuración y cambia de idioma al instante."""
    },
    {
        "code": "pt-BR",
        "name": "Portuguese (Brazil)",
        "title": "Hubit: Arquivos e Ponte TV",  # 26 chars
        "short_desc": "Envie arquivos por Wi-Fi para TV, baixe links, veja IPTV e limpe espaço.",  # 74 chars
        "full_desc": """Hubit! é um utilitário completo para transferir arquivos via Wi-Fi, acelerar downloads, organizar mídias, assistir IPTV e limpar armazenamento no Android TV, Google TV, celulares e tablets.

Envie APKs, vídeos, músicas, documentos e textos entre celular, PC e TV na sua rede Wi-Fi local, sem cabos, pen drives ou contas na nuvem.

RECURSOS PRINCIPAIS:

1. THE BRIDGE – PAINEL WEB WI-FI E CONTROLE
• Acesso rápido pelo navegador: Abra o IP ou escaneie o QR Code no celular ou PC para enviar e gerenciar arquivos da TV.
• Busca, prévia e ZIP em lote: Filtre pastas, visualize vídeos/áudio no navegador e baixe vários itens em um único ZIP.
• Proteção por PIN de 4 dígitos: Trave o acesso local com bloqueio temporário automático após tentativas incorretas.
• Área de transferência e controle web: Envie links ou senhas longas e controle a TV pelo navegador do celular.

2. DOWNLOADS E NAVEGADOR PARA TV
• Downloads multithread: Baixe APKs e arquivos grandes com controles na notificação (Pausar, Retomar, Cancelar).
• Navegador para controle remoto: Navegue facilmente com favoritos, histórico e bloqueador de anúncios persistente.
• Captura de vários links: Detecta fluxos de mídia e arquivos baixáveis automaticamente durante a navegação.

3. THE HUB – ARQUIVOS, FTP/SMB, IPTV E APPS
• Organizador de arquivos: Ordene por nome/tamanho/data, crie pastas, compartilhe em ZIP e monte fila de áudio.
• Pastas de rede FTP e SMB: Conecte-se a servidores NAS ou PC locais e pesquise arquivos remotos.
• Player e editor de IPTV: Importe listas M3U/M3U8, filtre por grupo, edite/exporte canais e fixe favoritos no Início.
• Gerenciador de apps sideload: Encontre, abra, instale e desinstale aplicativos ocultos da tela inicial da TV.

4. LIMPADOR – ANALISADOR DE DISCO E RAM
• Localizador de arquivos grandes: Veja o uso de espaço e remova em lote APKs antigos ou arquivos pesados.
• Cache e reforço de RAM: Libere memória para vídeo 4K fluido, com limpeza agendada opcional.

5. PRIVACIDADE E 21 IDIOMAS
• Tudo local: Nenhuma coleta de dados ou SDK de anúncios—suas transferências ficam no Wi-Fi da sua casa.
• Backup JSON e 21 idiomas: Exporte/restaure ajustes e alterne entre 21 idiomas com facilidade."""
    },
    {
        "code": "fr-FR",
        "name": "French (France)",
        "title": "Hubit: Fichiers & Pont TV",  # 26 chars
        "short_desc": "Transférez vos fichiers en Wi-Fi sur TV, téléchargez, lisez IPTV et nettoyez.",  # 79 chars
        "full_desc": """Hubit! est un utilitaire tout-en-un pour transférer des fichiers en Wi-Fi, accélérer les téléchargements, gérer vos médias, lire l'IPTV et libérer du stockage sur Android TV, Google TV, smartphones et tablettes.

Échangez APK, vidéos, musiques, documents et textes entre téléphone, PC et TV sur votre Wi-Fi local—sans câble, clé USB ni compte cloud.

FONCTIONS CLÉS :

1. THE BRIDGE – TABLEAU WEB WI-FI & TÉLÉCOMMANDE
• Accès navigateur instantané : Ouvrez l'IP ou scannez le QR code pour envoyer et parcourir les fichiers du téléviseur.
• Recherche, aperçu & ZIP : Filtrez les dossiers, prévisualisez vidéos/audio dans le navigateur et téléchargez en ZIP.
• Code PIN à 4 chiffres : Sécurisez l'accès local avec verrouillage automatique après plusieurs essais erronés.
• Presse-papiers & télécommande web : Envoyez liens ou mots de passe et pilotez la TV depuis votre téléphone.

2. TÉLÉCHARGEMENTS & NAVIGATEUR TV
• Moteur multi-connexions : Accélérez APK et gros fichiers avec boutons Pause, Reprendre et Annuler en notification.
• Navigateur adapté à la télécommande : Favoris, historique et bloqueur de publicités persistant intégrés.
• Détecteur multi-liens : Repère automatiquement les flux vidéo et liens téléchargeables sur le web.

3. THE HUB – FICHIERS, FTP/SMB, IPTV & APPS
• Explorateur complet : Tri par nom/taille/date, Nouveau dossier, partage ZIP et file d'attente audio.
• Partages réseau FTP & SMB : Accédez à vos dossiers PC ou NAS et recherchez des fichiers à distance.
• Lecteur & éditeur IPTV : Importez des listes M3U/M3U8, filtrez par groupe, modifiez/exportez et épinglez vos favoris.
• Gestionnaire d'apps sideloadées : Lancez, installez et désinstallez les apps absentes de l'accueil TV.

4. NETTOYEUR – ANALYSE DISQUE & RAM
• Recherche de gros fichiers : Repérez les fichiers volumineux et supprimez en lot APK résiduels ou doublons.
• Cache & boost RAM : Libérez la mémoire pour une lecture 4K fluide, avec nettoyage planifié en option.

5. CONFIDENTIALITÉ & 21 LANGUES
• 100 % local : Aucun suivi publicitaire ni envoi cloud—tout reste sur votre réseau Wi-Fi domestique.
• Sauvegarde JSON & 21 langues : Exportez/restaurez vos réglages et changez de langue à tout moment."""
    },
    {
        "code": "de-DE",
        "name": "German (Germany)",
        "title": "Hubit: TV Dateien & Brücke",  # 27 chars
        "short_desc": "Dateien per WLAN ans TV senden, Links laden, IPTV spielen & Speicher leeren.",  # 78 chars
        "full_desc": """Hubit! ist das kompakte Werkzeug für WLAN-Dateiübertragung, Multi-Thread-Downloads, Dateiverwaltung, IPTV-Wiedergabe und Speicherbereinigung auf Android TV, Google TV, Smartphones und Tablets.

Senden Sie APKs, Videos, Musik, Dokumente und Texte zwischen Handy, PC und Fernseher über Ihr lokales WLAN – ohne Kabel, USB-Stick oder Cloud-Konto.

HAUPTFUNKTIONEN:

1. THE BRIDGE – WLAN-DASHBOARD & WEB-FERNBEDIENUNG
• Sofortiger Browser-Zugriff: IP-Adresse öffnen oder QR-Code scannen, um TV-Dateien direkt hochzuladen und zu verwalten.
• Suche, Vorschau & Batch-ZIP: Ordner filtern, Medien direkt im Browser ansehen und mehrere Dateien als ZIP laden.
• 4-stelliger PIN-Schutz: Schützt die Bridge-Sitzung mit automatischer Sperre nach Fehlversuchen.
• Zwischenablage & Web-Remote: Lange Links oder Passwörter senden und die Wiedergabe vom Handy steuern.

2. DOWNLOADS & TV-WEBBROWSER
• Multi-Thread-Downloader: Schnelle APK- und Video-Downloads mit Pause-, Fortsetzen- und Abbruch-Steuerung in der Benachrichtigung.
• TV-Browser für Fernbedienung: Lesezeichen, Verlauf und dauerhafter Werbeblocker integriert.
• Multi-Link-Medienspürer: Erkennt herunterladbare Video- und Audio-Streams beim Surfen automatisch.

3. THE HUB – DATEIEN, FTP/SMB, IPTV & APPS
• Dateimanager & Mediathek: Sortieren nach Name/Größe/Datum, neuer Ordner, ZIP-Teilen und Audio-Warteschlange.
• Lokale FTP- & SMB-Freigaben: Mit PC oder NAS verbinden und Netzwerkdateien gezielt durchsuchen.
• IPTV-Player & Editor: M3U/M3U8-Listen importieren, Gruppen filtern, Kanäle bearbeiten/exportieren und Favoriten anheften.
• Sideload-App-Manager: Versteckte Apps auf dem TV finden, starten, installieren und deinstallieren.

4. REINIGER – SPEICHERANALYSE & RAM-BOOST
• Große-Dateien-Finder: Speicherfresser erkennen und alte APK-Installer oder große Dateien gesammelt löschen.
• Cache & RAM-Optimierung: Speicher für flüssige 4K-Wiedergabe freigeben, optional nach Zeitplan.

5. PRIVAT & IN 21 SPRACHEN
• 100 % lokal: Keine Cloud-Uploads, kein Tracking und keine Werbe-SDKs.
• JSON-Backup & 21 Sprachen: Einstellungen sichern/wiederherstellen und jederzeit zwischen 21 Sprachen wechseln."""
    },
    {
        "code": "it-IT",
        "name": "Italian (Italy)",
        "title": "Hubit: File TV e Ponte Wi-Fi",  # 28 chars
        "short_desc": "Invia file alla TV via Wi-Fi, scarica link, guarda IPTV e libera spazio.",  # 74 chars
        "full_desc": """Hubit! è l'app completa per trasferire file via Wi-Fi, accelerare i download, gestire archivi, riprodurre IPTV e pulire la memoria su Android TV, Google TV, smartphone e tablet.

Scambia APK, video, musica, documenti e testi tra telefono, PC e televisore sulla rete Wi-Fi locale, senza cavi, chiavette USB o account cloud.

FUNZIONI PRINCIPALI:

1. THE BRIDGE – PANNELLO WEB WI-FI E TELECOMANDO
• Accesso browser immediato: Apri l'IP o inquadra il QR code dal telefono per caricare e gestire i file della TV.
• Ricerca, anteprima e ZIP: Filtra cartelle, guarda video o foto nel browser e scarica più file in un unico ZIP.
• Blocco PIN a 4 cifre: Proteggi la connessione locale con blocco automatico dopo tentativi errati.
• Appunti e telecomando web: Invia password o URL lunghi e controlla la TV direttamente dal cellulare.

2. DOWNLOAD E BROWSER TV
• Motore multi-thread: Scarica APK e file grandi con controlli rapidi in notifica (Pausa, Riprendi, Annulla).
• Browser per telecomando: Segnalibri, cronologia e blocco annunci persistente integrati.
• Rilevatore multi-link: Individua automaticamente flussi video e file scaricabili durante la navigazione.

3. THE HUB – FILE, FTP/SMB, IPTV E APP
• Gestore file e media: Ordina per nome/dimensione/data, crea cartelle, condividi ZIP e gestisci la coda audio.
• Cartelle di rete FTP e SMB: Collegati a PC o NAS locali e cerca i file remoti in un attimo.
• Lettore ed editor IPTV: Importa liste M3U/M3U8, filtra per gruppo, modifica/esporta canali e fissa i preferiti in Home.
• Gestore app sideload: Trova, avvia, installa e disinstalla app nascoste dalla schermata TV.

4. PULIZIA – ANALISI DISCO E RAM BOOST
• Ricerca file grandi: Scopri cosa occupa spazio ed elimina in blocco file pesanti o APK residui.
• Cache e RAM in 1 tocco: Libera memoria per una riproduzione 4K fluida, anche con pulizia programmata.

5. PRIVACY E 21 LINGUE
• 100% locale: Nessun tracciamento né SDK pubblicitari; tutti i dati restano nella tua rete Wi-Fi.
• Backup JSON e 21 lingue: Esporta o ripristina le impostazioni e scegli tra 21 lingue."""
    },
    {
        "code": "ru-RU",
        "name": "Russian (Russia)",
        "title": "Hubit: Файлы ТВ и Мост Wi-Fi",  # 28 chars
        "short_desc": "Файлы на ТВ по Wi-Fi, быстрая загрузка, IPTV-плеер и очистка памяти.",  # 69 chars
        "full_desc": """Hubit! — универсальный инструмент для передачи файлов по Wi-Fi, многопоточной загрузки, управления хранилищем, просмотра IPTV и очистки памяти на Android TV, Google TV, смартфонах и планшетах.

Передавайте APK, видео, музыку, документы и текст между телефоном, ПК и телевизором по домашней сети Wi-Fi без кабелей, флешек и облачных сервисов.

ОСНОВНЫЕ ВОЗМОЖНОСТИ:

1. THE BRIDGE – ВЕБ-ПАНЕЛЬ И ПУЛЬТ ПО WI-FI
• Мгновенный доступ из браузера: Откройте IP-адрес или отсканируйте QR-код с телефона для загрузки и просмотра файлов ТВ.
• Поиск, предпросмотр и ZIP: Фильтруйте папки, просматривайте медиа в браузере и скачивайте файлы одним ZIP-архивом.
• Защита 4-значным PIN-кодом: Локальный доступ под защитой PIN с автоблокировкой после неверных попыток.
• Буфер обмена и веб-пульт: Отправляйте длинные ссылки и пароли и управляйте ТВ со смартфона.

2. ЗАГРУЗЧИК И ТВ-БРАУЗЕР
• Многопоточные загрузки: Быстрое скачивание APK и крупных файлов с кнопками паузы, продолжения и отмены в уведомлении.
• Браузер под пульт: Закладки, история и постоянный блокировщик рекламы.
• Поиск медиа-ссылок: Автоматически находит видеопотоки и файлы для загрузки при просмотре сайтов.

3. THE HUB – ФАЙЛЫ, FTP/SMB, IPTV И ПРИЛОЖЕНИЯ
• Файловый менеджер: Сортировка по имени/размеру/дате, создание папок, отправка ZIP и очередь аудио.
• Сетевые папки FTP и SMB: Подключайтесь к ПК или NAS и ищите файлы по локальной сети.
• Плеер и редактор IPTV: Импорт M3U/M3U8, фильтры по группам, правка/экспорт каналов и закрепление избранного на Главной.
• Менеджер приложений: Поиск, запуск, установка и удаление сторонних (sideload) приложений.

4. ОЧИСТКА – АНАЛИЗ ДИСКА И УСКОРЕНИЕ RAM
• Поиск крупных файлов: Находите объёмные файлы и массово удаляйте лишние или остаточные APK.
• Кэш и очистка RAM: Освобождайте память для плавного 4K-видео, включая очистку по расписанию.

5. ПРИВАТНОСТЬ И 21 ЯЗЫК
• Полностью локально: Без рекламы, аналитики и облачных серверов — только ваша сеть Wi-Fi.
• Резервные копии JSON и 21 язык: Сохраняйте и восстанавливайте настройки на любом из 21 языков."""
    },
    {
        "code": "ja-JP",
        "name": "Japanese (Japan)",
        "title": "Hubit: Wi-Fi転送・TVファイル管理",  # 22 chars
        "short_desc": "Wi-FiでTVへファイル送信、高速DL、IPTV再生、空き容量の整理まで。",  # 39 chars
        "full_desc": """Hubit! は、Android TV・Google TV・スマホ・タブレット向けのWi-Fiファイル転送、マルチスレッドダウンロード、メディア管理、IPTV再生、容量最適化ツールです。

ケーブルやUSBメモリ、クラウドアカウントなしで、同じWi-Fi内のスマホ・PCとテレビ間でAPK、動画、音楽、ドキュメント、テキストをすばやくやり取りできます。

主な機能：

1. THE BRIDGE – Wi-Fiダッシュボード＆Webリモコン
• ブラウザからすぐ接続: 画面のIPアドレスを開くかQRコードを読み取って、テレビのファイル送受信が可能。
• 検索・プレビュー・一括ZIP: フォルダ検索やブラウザ内での動画/音声/画像プレビュー、複数ファイルのZIP一括保存に対応。
• 4桁PINロック: ローカル接続をPINで保護し、連続誤入力時は自動で一時ロック。
• クリップボード＆Webリモコン: 長いURLやパスワードを送信し、スマホからテレビ操作も行えます。

2. ダウンロード＆TVブラウザ
• マルチスレッドDL: APKや大容量ファイルを高速保存。通知から一時停止・再開・キャンセル操作が可能。
• リモコン対応ブラウザ: ブックマーク、履歴、継続的な広告ブロック機能を搭載。
• マルチリンク検出: 閲覧中の動画ストリームやダウンロード可能なリンクを自動検出します。

3. THE HUB – ファイル・FTP/SMB・IPTV・アプリ管理
• ファイル＆メディア整理: 名前/サイズ/日付順の並び替え、新規フォルダ作成、ZIP共有、音声再生キューに対応。
• ローカルFTP / SMB共有: PCやNASの共有フォルダへ接続し、リモートファイルも検索可能。
• IPTVプレイヤー＆編集: M3U/M3U8の取り込み、グループ絞り込み、チャンネル追加・編集・書き出し、ホーム固定に対応。
• サイドロードアプリ管理: TV標準ホームに表示されないアプリを検索・起動・インストール・アンインストール。

4. クリーナー – ストレージ分析＆RAM解放
• 大容量ファイル検索: 容量を圧迫するファイルや不要なAPKを一括削除して空き容量を確保。
• キャッシュ削除＆RAM整理: 4K再生を快適にするメモリ解放や定期クリーンアップに対応。

5. 安心のローカル動作＆21言語対応
• 広告SDK・追跡なし: すべての転送は自宅Wi-Fi内で完結し、外部サーバーへ送信されません。
• JSONバックアップ＆21言語: 設定の書き出し・復元と21言語の切り替えに対応。"""
    },
    {
        "code": "ko-KR",
        "name": "Korean (South Korea)",
        "title": "Hubit: TV 파일 전송 및 Wi-Fi 브리지",  # 24 chars
        "short_desc": "Wi-Fi로 TV 파일 전송, 빠른 다운로드, IPTV 재생, 저장공간 정리.",  # 40 chars
        "full_desc": """Hubit!은 Android TV, Google TV, 스마트폰, 태블릿을 위한 올인원 Wi-Fi 파일 전송, 멀티스레드 다운로더, 파일 탐색기, IPTV 플레이어 및 저장공간 정리 앱입니다.

케이블, USB 메모리, 클라우드 로그인 없이 같은 Wi-Fi 네트워크의 휴대폰, PC, TV 간에 APK, 동영상, 음악, 문서, 텍스트를 빠르게 주고받으세요.

주요 기능:

1. THE BRIDGE – Wi-Fi 웹 대시보드 & 웹 리모컨
• 브라우저 즉시 연결: 화면의 IP 주소를 열거나 QR 코드를 스캔해 TV 파일을 바로 업로드하고 관리하세요.
• 검색, 미리보기 & 일괄 ZIP: 폴더 필터링, 브라우저 내 미디어 미리보기, 여러 파일 한 번에 ZIP 다운로드 지원.
• 4자리 PIN 잠금: 로컬 브리지 접속을 PIN으로 보호하고 연속 오류 시 자동 잠금 적용.
• 클립보드 & 웹 리모컨: 긴 URL이나 비밀번호를 전송하고 스마트폰에서 TV를 제어하세요.

2. 다운로드 & TV 웹 브라우저
• 멀티스레드 다운로드: APK와 대용량 파일을 빠르게 저장하고 알림에서 일시정지/재개/취소 제어.
• 리모컨 최적화 브라우저: 북마크, 방문 기록, 지속형 광고 차단 기능 제공.
• 멀티 링크 스니퍼: 웹 탐색 중 다운로드 가능한 영상·음성 스트림을 자동 감지합니다.

3. THE HUB – 파일, FTP/SMB, IPTV & 앱 관리
• 파일 & 미디어 정리: 이름/크기/날짜 정렬, 새 폴더 생성, ZIP 공유, 오디오 재생 대기열 지원.
• 로컬 FTP & SMB 공유: PC나 NAS 공유 폴더에 연결하고 원격 파일을 검색하세요.
• IPTV 플레이어 & 편집기: M3U/M3U8 불러오기, 그룹 필터, 채널 추가/수정/내보내기, 홈 즐겨찾기 고정.
• 사이드로드 앱 관리자: 기본 TV 홈에 보이지 않는 앱을 찾아 실행, 설치, 삭제할 수 있습니다.

4. 클리너 – 저장공간 분석 & RAM 정리
• 대용량 파일 찾기: 용량을 많이 차지하는 파일과 남은 APK 설치 파일을 일괄 삭제하세요.
• 캐시 & RAM 정리: 쾌적한 4K 재생을 위한 메모리 확보 및 예약 정리 지원.

5. 로컬 보안 & 21개 언어 지원
• 광고·추적 SDK 없음: 모든 전송은 집 Wi-Fi 내부에서만 처리됩니다.
• JSON 백업 & 21개 언어: 설정을 백업/복원하고 21개 언어로 전환하세요."""
    },
    {
        "code": "zh-CN",
        "name": "Chinese (Simplified)",
        "title": "Hubit: 电视无线传输与文件管理",  # 17 chars
        "short_desc": "Wi-Fi传文件到电视，多线程下载，看IPTV与清理大文件空间。",  # 33 chars
        "full_desc": """Hubit! 是一款专为 Android TV、Google TV、手机与平板打造的一站式局域网传文件、多线程下载、文件管理、IPTV 播放与存储清理工具。

无需数据线、U盘或云端账号，在同一 Wi-Fi 下即可在手机、电脑与电视之间传输 APK、视频、音乐、文档与剪贴板文本。

核心功能：

1. THE BRIDGE – Wi-Fi 网页控制台与遥控器
• 浏览器直连：手机或电脑打开屏幕 IP 或扫码，即可向电视上传并管理文件。
• 搜索、预览与批量 ZIP：支持按名称筛选，浏览器直接预览音视频和图片，并可打包 ZIP 批量下载。
• 4 位 PIN 码保护：为局域网传输启用 PIN 锁，多次输错自动临时锁定。
• 跨屏剪贴板与网页遥控：手机发送长链接或密码，并在浏览器中遥控电视。

2. 下载器与电视浏览器
• 多线程下载引擎：快速下载 APK 和大文件，支持在通知栏直接暂停、继续或取消。
• 遥控器友好浏览器：支持书签、历史记录与持久化广告拦截开关。
• 多链接嗅探：浏览网页时自动识别可下载的视频流与文件链接。

3. THE HUB – 文件、FTP/SMB、IPTV 与应用
• 文件与媒体库：支持按名称/大小/日期排序、新建文件夹、ZIP 分享与音频播放队列。
• 本地 FTP 与 SMB 共享：连接电脑或 NAS 共享目录，并支持远程文件搜索。
• IPTV 播放与编辑：导入 M3U/M3U8 列表，按分组筛选，新增/编辑/导出频道并固定常用频道到首页。
• 侧载应用管理：查看、启动、安装或卸载电视桌面未显示的应用。

4. 清理工具 – 磁盘分析与内存加速
• 大文件查找与批量清理：直观查看空间占用，一键批量删除大文件与残留 APK 安装包。
• 缓存与内存优化：释放内存保障 4K 流畅播放，支持按计划自动清理。

5. 隐私安全与 21 种语言
• 全程本地运行：所有传输均在家中 Wi-Fi 完成，无广告 SDK 或行为追踪。
• JSON 备份与 21 种语言：支持导出/恢复配置，内置 21 种语言自由切换。"""
    },
    {
        "code": "ar",
        "name": "Arabic",
        "title": "Hubit: نقل ملفات التلفاز Wi-Fi",  # 28 chars
        "short_desc": "أرسل الملفات للتلفاز عبر Wi-Fi، حمّل الروابط، شغّل IPTV ونظّف الذاكرة.",  # 75 chars
        "full_desc": """Hubit! تطبيق متكامل لنقل الملفات عبر Wi-Fi، والتحميل متعدد المسارات، وإدارة الملفات، وتشغيل IPTV، وتنظيف المساحة لأجهزة Android TV وGoogle TV والهواتف والأجهزة اللوحية.

انقل ملفات APK والفيديو والموسيقى والمستندات والنصوص بين الهاتف والكمبيوتر والتلفاز عبر شبكة Wi-Fi المنزلية دون كابلات أو أقراص USB أو حسابات سحابية.

أبرز المزايا:

1. THE BRIDGE – لوحة ويب محلية وجهاز تحكم
• وصول فوري من المتصفح: افتح عنوان IP أو امسح رمز QR من هاتفك أو حاسوبك لرفع الملفات وتصفحها.
• بحث ومعاينة وضغط ZIP: ابحث داخل المجلدات، وعاين الفيديو والصوت والصور في المتصفح، وحمّل ملفات متعددة كملف ZIP واحد.
• حماية برمز PIN من 4 أرقام: اقفل الجلسة مع حظر مؤقت تلقائي بعد المحاولات الخاطئة.
• الحافظة والتحكم عن بُعد: أرسل الروابط وكلمات المرور وتحكم بالتلفاز من متصفح الهاتف.

2. التنزيلات ومتصفح التلفاز
• محرك تحميل متعدد المسارات: سرّع تنزيل ملفات APK والملفات الكبيرة مع أزرار الإيقاف والاستئناف والإلغاء من الإشعارات.
• متصفح مناسب للريموت: يدعم الإشارات المرجعية والسجل وحظر الإعلانات الدائم.
• كاشف الروابط المتعددة: يلتقط روابط الفيديو والملفات القابلة للتنزيل تلقائياً أثناء التصفح.

3. THE HUB – الملفات وFTP/SMB وIPTV والتطبيقات
• منظم الملفات والوسائط: فرز حسب الاسم أو الحجم أو التاريخ، وإنشاء مجلد جديد، ومشاركة ZIP، وقائمة تشغيل صوتية.
• مشاركات الشبكة FTP وSMB: اتصل بمجلدات الحاسوب أو NAS وابحث عن الملفات عن بُعد.
• مشغل ومحرر IPTV: استيراد قوائم M3U/M3U8، وتصفية المجموعات، وإضافة أو تعديل أو تصدير القنوات وتثبيت المفضلة بالرئيسية.
• مدير التطبيقات الجانبية: اعثر على التطبيقات المخفية وشغّلها وثبّتها أو أزلها بسهولة.

4. المنظف – محلل التخزين والذاكرة
• مكتشف الملفات الكبيرة: اعرف ما يشغل المساحة واحذف الملفات الكبيرة أو ملفات APK المتبقية دفعة واحدة.
• تنظيف الكاش والرام: حرّر الذاكرة لتشغيل 4K بسلاسة مع خيار التنظيف المجدول.

5. الخصوصية ودعم 21 لغة
• معالجة محلية 100%: تبقى جميع الملفات داخل شبكة Wi-Fi الخاصة بك دون تتبع أو إعلانات.
• نسخ احتياطي JSON و21 لغة: صدّر إعداداتك واستعدها وبدّل بين 21 لغة بسهولة."""
    },
    {
        "code": "hi-IN",
        "name": "Hindi (India)",
        "title": "Hubit: TV फ़ाइल और Wi-Fi ब्रिज",  # 29 chars
        "short_desc": "Wi-Fi से TV पर फ़ाइल भेजें, लिंक डाउनलोड करें, IPTV चलाएं और स्पेस खाली करें।",  # 79 chars
        "full_desc": """Hubit! Android TV, Google TV, फ़ोन और टैबलेट के लिए Wi-Fi फ़ाइल ट्रांसफ़र, मल्टी-थ्रेड डाउनलोडर, मीडिया हब, IPTV प्लेयर और स्टोरेज क्लीनर का ऑल-इन-वन ऐप है।

अपने स्थानीय Wi-Fi पर फ़ोन, PC और TV के बीच APK, वीडियो, संगीत, दस्तावेज़ और टेक्स्ट भेजें—बिना केबल, USB ड्राइव या क्लाउड अकाउंट के।

मुख्य विशेषताएँ:

1. THE BRIDGE – Wi-Fi डैशबोर्ड और वेब रिमोट
• तुरंत ब्राउज़र एक्सेस: फ़ोन या PC से स्क्रीन का IP खोलें या QR कोड स्कैन करके TV फ़ाइलें अपलोड व ब्राउज़ करें।
• सर्च, प्रीव्यू और बैच ZIP: फ़ोल्डर फ़िल्टर करें, ब्राउज़र में वीडियो/ऑडियो/फ़ोटो देखें और कई फ़ाइलें एक ZIP में डाउनलोड करें।
• 4-अंकीय PIN सुरक्षा: स्थानीय एक्सेस को PIN से लॉक करें; गलत प्रयासों पर स्वतः अस्थायी लॉक लगता है।
• क्लिपबोर्ड व वेब रिमोट: लंबे लिंक या पासवर्ड भेजें और फ़ोन ब्राउज़र से TV नियंत्रित करें।

2. डाउनलोड और TV वेब ब्राउज़र
• मल्टी-थ्रेड डाउनलोडर: APK और बड़ी फ़ाइलें तेज़ी से डाउनलोड करें—नोटिफ़िकेशन से रोकें, फिर चलाएं या रद्द करें।
• रिमोट-अनुकूल ब्राउज़र: बुकमार्क, हिस्ट्री और स्थायी विज्ञापन-ब्लॉक स्विच के साथ आसान ब्राउज़िंग।
• मल्टी-लिंक मीडिया स्निफ़र: ब्राउज़ करते समय डाउनलोड योग्य स्ट्रीम और लिंक स्वतः पहचानता है।

3. THE HUB – फ़ाइलें, FTP/SMB, IPTV और ऐप्स
• फ़ाइल व मीडिया मैनेजर: नाम/आकार/तारीख से क्रम, नया फ़ोल्डर, ZIP शेयर और ऑडियो प्लेयर कतार।
• लोकल FTP और SMB शेयर: PC या NAS फ़ोल्डर से जुड़ें और रिमोट फ़ाइलें खोजें।
• IPTV प्लेयर व एडिटर: M3U/M3U8 सूचियाँ आयात करें, ग्रुप फ़िल्टर करें, चैनल जोड़ें/संपादित/निर्यात करें और पसंदीदा होम पर पिन करें।
• साइडलोड ऐप मैनेजर: TV लॉन्चर में छिपे ऐप्स खोजें, चलाएं, इंस्टॉल करें या हटाएं।

4. क्लीनर – स्टोरेज विश्लेषक और RAM बूस्ट
• बड़ी फ़ाइल खोजक: स्पेस खपत देखें और बड़ी फ़ाइलें या पुराने APK एक साथ साफ़ करें।
• कैश व RAM बूस्ट: 4K वीडियो सुचारु चलाने के लिए मेमोरी खाली करें, शेड्यूल क्लीनअप विकल्प के साथ।

5. निजी और 21 भाषाओं में उपलब्ध
• 100% लोकल: बिना ट्रैकिंग या विज्ञापन SDK के आपका डेटा घर के Wi-Fi में रहता है।
• JSON बैकअप और 21 भाषाएँ: सेटिंग्स निर्यात/पुनर्स्थापित करें और 21 भाषाओं में उपयोग करें।"""
    },
    {
        "code": "id",
        "name": "Indonesian",
        "title": "Hubit: File & Jembatan TV",  # 25 chars
        "short_desc": "Kirim file ke TV via Wi-Fi, unduh tautan, putar IPTV, bersihkan memori.",  # 75 chars
        "full_desc": """Hubit! adalah utilitas lengkap untuk transfer file Wi-Fi, pengunduh multi-thread, pengelola file, pemutar IPTV, dan pembersih penyimpanan di Android TV, Google TV, ponsel, dan tablet.

Kirim APK, video, musik, dokumen, dan teks antara ponsel, PC, dan TV lewat Wi-Fi lokal—tanpa kabel, flashdisk, atau akun cloud.

FITUR UTAMA:

1. THE BRIDGE – DASBOR WI-FI & REMOTE WEB
• Akses Browser Instan: Buka alamat IP atau pindai QR dari ponsel/PC untuk unggah dan kelola file TV.
• Cari, Pratinjau & ZIP Massal: Saring folder, pratinjau video/audio/foto di browser, dan unduh banyak file sekaligus sebagai ZIP.
• Kunci PIN 4 Digit: Lindungi akses lokal dengan PIN serta penguncian otomatis jika salah berulang kali.
• Papan Klip & Remote Web: Kirim tautan atau kata sandi panjang dan kendalikan TV langsung dari ponsel.

2. UNDUHAN & BROWSER WEB TV
• Pengunduh Multi-Thread: Percepat unduhan APK dan file besar dengan kontrol jeda, lanjutkan, dan batal di notifikasi.
• Browser Ramah Remote: Lengkap dengan markah, riwayat, dan pemblokir iklan persisten.
• Pelacak Multi-Tautan: Mendeteksi aliran media dan tautan unduhan secara otomatis saat menjelajah.

3. THE HUB – FILE, FTP/SMB, IPTV & APLIKASI
• Pengatur File & Media: Urutkan menurut nama/ukuran/tanggal, Buat Folder, bagikan ZIP, dan antrean audio.
• Berbagi Jaringan FTP & SMB: Hubungkan folder PC atau NAS lokal dan cari file jarak jauh dengan cepat.
• Pemutar & Editor IPTV: Impor daftar M3U/M3U8, saring grup, tambah/ubah/ekspor saluran, dan sematkan favorit ke Beranda.
• Pengelola Aplikasi Sideload: Temukan, buka, pasang, dan hapus aplikasi yang tersembunyi di layar utama TV.

4. PEMBERSIH – ANALISIS PENYIMPANAN & RAM
• Pencari File Besar: Pantau pemakaian ruang dan hapus massal file berukuran besar atau sisa penginstal APK.
• Pembersih Cache & RAM: Bebaskan memori untuk pemutaran 4K yang lancar, dengan opsi jadwal otomatis.

5. PRIVAT & TERSEDIA DALAM 21 BAHASA
• 100% Lokal: Semua transfer tetap di Wi-Fi rumah tanpa SDK iklan atau pelacakan.
• Cadangan JSON & 21 Bahasa: Ekspor/pulihkan pengaturan dan beralih di antara 21 bahasa dengan mudah."""
    },
    {
        "code": "th",
        "name": "Thai",
        "title": "Hubit: ส่งไฟล์ TV และเว็บ",  # 26 chars
        "short_desc": "ส่งไฟล์เข้าทีวีผ่าน Wi-Fi โหลดลิงก์ ดู IPTV และล้างพื้นที่จัดเก็บ",  # 68 chars
        "full_desc": """Hubit! คือเครื่องมือครบวงจรสำหรับส่งไฟล์ผ่าน Wi-Fi ดาวน์โหลดหลายเธรด จัดการไฟล์ เล่น IPTV และล้างพื้นที่บน Android TV, Google TV, มือถือ และแท็บเล็ต

ส่งไฟล์ APK วิดีโอ เพลง เอกสาร และข้อความระหว่างมือถือ คอมพิวเตอร์ และทีวีผ่าน Wi-Fi ในบ้าน—ไม่ต้องใช้สาย USB หรือบัญชีคลาวด์

ฟีเจอร์หลัก:

1. THE BRIDGE – แดชบอร์ด Wi-Fi และรีโมตเว็บ
• เชื่อมต่อผ่านเบราว์เซอร์ทันที: เปิด IP หรือสแกน QR จากมือถือ/PC เพื่ออัปโหลดและจัดการไฟล์บนทีวี
• ค้นหา ดูตัวอย่าง และโหลด ZIP: กรองโฟลเดอร์ ดูตัวอย่างสื่อในเบราว์เซอร์ และดาวน์โหลดหลายไฟล์เป็น ZIP เดียว
• ล็อกด้วย PIN 4 หลัก: ป้องกันการเข้าถึงในเครือข่ายพร้อมล็อกชั่วคราวอัตโนมัติเมื่อใส่ผิดหลายครั้ง
• คลิปบอร์ดและรีโมตเว็บ: ส่งลิงก์หรือรหัสผ่านยาวๆ และควบคุมทีวีจากเบราว์เซอร์มือถือ

2. ตัวดาวน์โหลดและเว็บเบราว์เซอร์สำหรับทีวี
• ดาวน์โหลดหลายเธรด: เร่งความเร็วไฟล์ APK และไฟล์ใหญ่ พร้อมปุ่มหยุดชั่วคราว/ทำต่อ/ยกเลิกในการแจ้งเตือน
• เบราว์เซอร์รองรับรีโมต: มีบุ๊กมาร์ก ประวัติ และการบล็อกโฆษณาแบบบันทึกค่าไว้
• ตรวจจับหลายลิงก์สื่อ: ค้นหาสตรีมวิดีโอและลิงก์ดาวน์โหลดอัตโนมัติขณะท่องเว็บ

3. THE HUB – ไฟล์, FTP/SMB, IPTV และแอป
• จัดการไฟล์และสื่อ: เรียงตามชื่อ/ขนาด/วันที่ สร้างโฟลเดอร์ แชร์ ZIP และคิวเล่นเพลง
• แชร์เครือข่าย FTP และ SMB: เชื่อมต่อโฟลเดอร์ PC หรือ NAS และค้นหาไฟล์ระยะไกลได้สะดวก
• เล่นและแก้ไข IPTV: นำเข้า M3U/M3U8 กรองตามกลุ่ม เพิ่ม/แก้ไข/ส่งออกช่อง และปักหมุดช่องโปรดไว้หน้าแรก
• จัดการแอป Sideload: ค้นหา เปิด ติดตั้ง และถอนการติดตั้งแอปที่ซ่อนจากหน้าหลักทีวี

4. ตัวล้างเครื่อง – วิเคราะห์พื้นที่และเพิ่ม RAM
• ค้นหาไฟล์ขนาดใหญ่: ตรวจสอบพื้นที่ที่ใช้และลบไฟล์ใหญ่หรือไฟล์ APK ค้างสต็อกเป็นชุด
• ล้างแคชและเพิ่ม RAM: คืนหน่วยความจำเพื่อการรับชม 4K ที่ลื่นไหล พร้อมตั้งเวลาล้างอัตโนมัติ

5. เป็นส่วนตัวและรองรับ 21 ภาษา
• ทำงานในเครื่อง 100%: ข้อมูลอยู่ใน Wi-Fi บ้านคุณ ไม่มี SDK โฆษณาหรือการติดตาม
• สำรองข้อมูล JSON และ 21 ภาษา: ส่งออก/กู้คืนการตั้งค่าและสลับได้ 21 ภาษา"""
    },
    {
        "code": "tr-TR",
        "name": "Turkish (Turkey)",
        "title": "Hubit: TV Dosya ve Wi-Fi Köprü",  # 29 chars
        "short_desc": "Wi-Fi ile TV'ye dosya gönderin, bağlantı indirin, IPTV izleyin ve temizleyin.",  # 79 chars
        "full_desc": """Hubit!; Android TV, Google TV, telefon ve tabletler için Wi-Fi dosya aktarımı, çoklu bağlantılı indirici, dosya yöneticisi, IPTV oynatıcı ve depolama temizleyicisini bir araya getirir.

Ev Wi-Fi ağınız üzerinden telefon, bilgisayar ve TV arasında APK, video, müzik, belge ve pano metinlerini kablo, USB bellek veya bulut hesabı olmadan paylaşın.

ÖNE ÇIKAN ÖZELLİKLER:

1. THE BRIDGE – WI-FI WEB PANELİ VE KUMANDA
• Anında Tarayıcı Erişimi: Telefon veya PC'den IP adresini açın ya da QR kodu tarayıp TV dosyalarını yönetin.
• Arama, Önizleme ve Toplu ZIP: Klasörleri filtreleyin, medya dosyalarını tarayıcıda önizleyin ve çoklu ZIP indirin.
• 4 Haneli PIN Koruması: Yerel erişimi PIN ile kilitleyin; art arda hatalı girişte otomatik geçici kilitleme devreye girer.
• Pano ve Web Kumanda: Uzun bağlantı veya parolaları gönderin ve TV oynatımını telefon tarayıcısından yönetin.

2. İNDİRİCİ VE TV WEB TARAYICISI
• Çoklu Bağlantılı İndirme: Bildirim panelinden Duraklat, Sürdür ve İptal kontrolleriyle APK ve büyük dosyaları hızlandırın.
• Kumanda Uyumlu Tarayıcı: Yer imleri, geçmiş ve kalıcı reklam engelleme anahtarı sunar.
• Çoklu Medya Yakalayıcı: Gezinirken indirilebilir medya akışlarını ve bağlantıları otomatik algılar.

3. THE HUB – DOSYALAR, FTP/SMB, IPTV VE UYGULAMALAR
• Dosya ve Medya Yöneticisi: Ad/boyut/tarih sıralama, Yeni Klasör, ZIP paylaşımı ve ses çalma kuyruğu.
• Yerel FTP ve SMB Paylaşımları: PC veya NAS klasörlerine bağlanın ve uzak dosyalarda arama yapın.
• IPTV Oynatıcı ve Düzenleyici: M3U/M3U8 içe aktarın, grup filtreleyin, kanal ekleyin/düzenleyin/dışa aktarın ve Ana Sayfaya sabitleyin.
• Sideload Uygulama Yöneticisi: TV ana ekranında görünmeyen uygulamaları bulun, açın, kurun veya kaldırın.

4. TEMİZLEYİCİ – DİSK ANALİZİ VE RAM ARTIRMA
• Büyük Dosya Bulucu: Depolama kullanımını inceleyin ve büyük dosyaları veya artık APK kurulumlarını topluca silin.
• Önbellek ve RAM Temizliği: Akıcı 4K oynatım için belleği boşaltın, dilerseniz zamanlı temizlik kurun.

5. GİZLİLİK VE 21 DİL DESTEĞİ
• %100 Yerel: Reklam SDK'sı veya izleme yok; aktarımlar yalnızca ev Wi-Fi ağınızda gerçekleşir.
• JSON Yedekleme ve 21 Dil: Ayarlarınızı dışa/içe aktarın ve 21 dil arasında geçiş yapın."""
    },
    {
        "code": "pl-PL",
        "name": "Polish (Poland)",
        "title": "Hubit: Pliki TV i Most Wi-Fi",  # 28 chars
        "short_desc": "Przesyłaj pliki na TV przez Wi-Fi, pobieraj, odtwarzaj IPTV i czyść pamięć.",  # 79 chars
        "full_desc": """Hubit! to wszechstronne narzędzie do przesyłania plików przez Wi-Fi, wielowątkowego pobierania, porządkowania multimediów, odtwarzania IPTV i czyszczenia pamięci dla Android TV, Google TV, telefonów i tabletów.

Przesyłaj APK, wideo, muzykę, dokumenty i tekst ze schowka między telefonem, komputerem a telewizorem w lokalnej sieci Wi-Fi — bez kabli, pendrive'ów i kont w chmurze.

NAJWAŻNIEJSZE FUNKCJE:

1. THE BRIDGE – PANEL WWW WI-FI I PILOT
• Szybki dostęp z przeglądarki: Otwórz adres IP lub zeskanuj kod QR telefonem, aby wysyłać i przeglądać pliki TV.
• Szukanie, podgląd i ZIP: Filtruj foldery, przeglądaj multimedia w przeglądarce i pobieraj wiele plików w jednym ZIP.
• Ochrona 4-cyfrowym PIN-em: Zabezpiecz dostęp lokalny kodem PIN z automatyczną blokadą po błędnych próbach.
• Schowek i pilot webowy: Wysyłaj długie linki lub hasła i steruj odtwarzaniem z telefonu.

2. MENEDŻER POBIERANIA I PRZEGLĄDARKA TV
• Pobieranie wielowątkowe: Szybkie pobieranie APK i dużych plików z akcjami Wstrzymaj, Wznów i Anuluj w powiadomieniu.
• Przeglądarka pod pilota: Zakładki, historia oraz trwały przełącznik blokowania reklam.
• Wykrywanie wielu linków: Automatycznie przechwytuje strumienie audio/wideo podczas przeglądania stron.

3. THE HUB – PLIKI, FTP/SMB, IPTV I APLIKACJE
• Eksplorator plików i mediów: Sortowanie po nazwie/rozmiarze/dacie, Nowy folder, udostępnianie ZIP i kolejka audio.
• Udziały sieciowe FTP i SMB: Łącz się z folderami PC lub NAS i przeszukuj zdalne pliki.
• Odtwarzacz i edytor IPTV: Importuj listy M3U/M3U8, filtruj grupy, dodawaj/edytuj/eksportuj kanały i przypinaj ulubione na Start.
• Menedżer aplikacji sideload: Odnajduj, uruchamiaj, instaluj i odinstalowuj aplikacje ukryte na ekranie TV.

4. CZYSZCZENIE – ANALIZATOR DYSKU I RAM
• Wyszukiwarka dużych plików: Sprawdzaj zajętość pamięci i usuwaj zbiorczo duże pliki lub zbędne instalatory APK.
• Pamięć podręczna i RAM: Zwalniaj pamięć dla płynnego 4K, także według harmonogramu.

5. PRYWATNOŚĆ I 21 JĘZYKÓW
• 100% lokalnie: Bez SDK reklamowych i śledzenia — wszystko zostaje w domowym Wi-Fi.
• Kopia JSON i 21 języków: Eksportuj/przywracaj ustawienia i wybieraj spośród 21 języków."""
    },
    {
        "code": "nl-NL",
        "name": "Dutch (Netherlands)",
        "title": "Hubit: TV Bestanden & Wi-Fi",  # 27 chars
        "short_desc": "Stuur bestanden via wifi naar tv, download links, kijk IPTV en ruim op.",  # 75 chars
        "full_desc": """Hubit! is het alles-in-één hulpmiddel voor wifi-bestandsoverdracht, snelle downloads, bestandsbeheer, IPTV en opslagreiniging op Android TV, Google TV, telefoons en tablets.

Verstuur APK's, video's, muziek, documenten en tekst tussen telefoon, pc en tv via je lokale wifinetwerk — zonder kabels, usb-sticks of cloudaccounts.

BELANGRIJKSTE FUNCTIES:

1. THE BRIDGE – WIFI-DASHBOARD & WEB-AFSTANDSBEDIENING
• Directe browsertoegang: Open het IP-adres of scan de QR-code op je telefoon om tv-bestanden te uploaden en beheren.
• Zoeken, voorvertoning & batch-ZIP: Filter mappen, bekijk media in de browser en download meerdere bestanden als één ZIP.
• 4-cijferige pincode: Beveilig lokale toegang met een pincode en automatische vergrendeling na foute pogingen.
• Klembord & webremote: Stuur lange links of wachtwoorden en bedien je tv vanuit de telefoonbrowser.

2. DOWNLOADS & TV-WEBBROWSER
• Multi-thread downloads: Versnel APK's en grote bestanden met Pauzeren, Hervatten en Annuleren in de melding.
• Browser voor afstandsbediening: Bladwijzers, geschiedenis en een blijvende advertentieblokkering.
• Multi-link mediasniffer: Herkent automatisch downloadbare videostreams en links tijdens het surfen.

3. THE HUB – BESTANDEN, FTP/SMB, IPTV & APPS
• Bestands- en mediabeheer: Sorteren op naam/grootte/datum, Nieuwe map, ZIP delen en audio-wachtrij.
• Lokale FTP- & SMB-shares: Verbind met pc- of NAS-mappen en doorzoek externe bestanden.
• IPTV-speler & editor: Importeer M3U/M3U8-lijsten, filter groepen, bewerk/exporteer zenders en pin favorieten op Home.
• Sideloaded app-beheer: Vind, start, installeer en verwijder apps die verborgen zijn op het tv-startscherm.

4. OPSCHONEN – SCHIJFANALYSE & RAM-BOOST
• Grote bestanden vinden: Zie wat ruimte inneemt en verwijder grote bestanden of overgebleven APK's in één keer.
• Cache & RAM vrijmaken: Maak geheugen vrij voor vloeiende 4K-weergave, optioneel volgens schema.

5. PRIVÉ & IN 21 TALEN
• 100% lokaal: Geen advertentie-SDK's of tracking; alles blijft binnen je eigen wifinetwerk.
• JSON-back-up & 21 talen: Exporteer of herstel instellingen en kies uit 21 talen."""
    },
    {
        "code": "uk",
        "name": "Ukrainian",
        "title": "Hubit: Файли ТВ і Wi-Fi Міст",  # 28 chars
        "short_desc": "Файли на ТВ через Wi-Fi, швидке завантаження, IPTV та очищення пам'яті.",  # 73 chars
        "full_desc": """Hubit! — універсальний інструмент для передачі файлів через Wi-Fi, багатопотокового завантаження, керування диском, перегляду IPTV та очищення пам'яті на Android TV, Google TV, смартфонах і планшетах.

Передавайте APK, відео, музику, документи й текст буфера обміну між телефоном, ПК і телевізором у домашній мережі Wi-Fi — без кабелів, флешок чи хмарних акаунтів.

ОСНОВНІ МОЖЛИВОСТІ:

1. THE BRIDGE – ВЕБ-ПАНЕЛЬ WI-FI ТА ПУЛЬТ
• Миттєвий доступ із браузера: Відкрийте IP-адресу або відскануйте QR-код зі смартфона, щоб завантажувати й переглядати файли ТВ.
• Пошук, передперегляд і ZIP: Фільтруйте теки, переглядайте медіа у браузері та зберігайте кілька файлів одним ZIP-архівом.
• Захист 4-значним PIN-кодом: Захистіть локальний доступ з автоблокуванням після хибних спроб.
• Буфер обміну і веб-пульт: Надсилайте довгі посилання й паролі та керуйте телевізором зі смартфона.

2. ЗАВАНТАЖЕННЯ ТА ТВ-БРАУЗЕР
• Багатопотоковий завантажувач: Прискорюйте APK і великі файли з кнопками Пауза, Продовжити та Скасувати у сповіщенні.
• Браузер для пульта: Закладки, історія та постійне блокування реклами.
• Мультипошук медіа: Автоматично знаходить відеопотоки та посилання для завантаження під час перегляду.

3. THE HUB – ФАЙЛИ, FTP/SMB, IPTV І ДОДАТКИ
• Файловий менеджер і медіа: Сортування за назвою/розміром/датою, Нова тека, надсилання ZIP і черга аудіо.
• Мережеві теки FTP та SMB: Підключайте ПК або NAS і шукайте віддалені файли.
• Програвач і редактор IPTV: Імпортуйте M3U/M3U8, фільтруйте групи, додавайте/редагуйте/експортуйте канали й закріплюйте обране.
• Менеджер sideload-додатків: Знаходьте, запускайте, встановлюйте та видаляйте приховані додатки.

4. ОЧИЩЕННЯ – АНАЛІЗ ДИСКА ТА RAM
• Пошук великих файлів: Перевіряйте зайнятий простір і масово видаляйте великі файли чи залишкові APK.
• Кеш і звільнення RAM: Звільняйте пам'ять для плавного 4K-відео, зокрема за розкладом.

5. ПРИВАТНІСТЬ І 21 МОВА
• 100% локально: Жодної реклами, аналітики чи хмарних серверів — усе у вашій домашній Wi-Fi мережі.
• Резервні копії JSON і 21 мова: Експортуйте й відновлюйте налаштування будь-якою з 21 мови."""
    },
    {
        "code": "ms",
        "name": "Malay",
        "title": "Hubit: Fail TV & Jambatan WiFi",  # 29 chars
        "short_desc": "Hantar fail ke TV guna Wi-Fi, muat turun pantas, main IPTV & kemas storan.",  # 76 chars
        "full_desc": """Hubit! ialah utiliti serba lengkap untuk pemindahan fail Wi-Fi, muat turun berbilang bebenang, pengurus fail, pemain IPTV dan pembersih storan bagi Android TV, Google TV, telefon serta tablet.

Hantar APK, video, muzik, dokumen dan teks antara telefon, PC dan TV melalui Wi-Fi tempatan — tanpa kabel, pemacu USB atau akaun awan.

CIRI UTAMA:

1. THE BRIDGE – PAPAN PEMUKA WI-FI & ALAT KAWALAN WEB
• Akses Pelayar Segera: Buka alamat IP atau imbas kod QR dari telefon atau PC untuk muat naik dan urus fail TV.
• Carian, Pratonton & ZIP Pukal: Tapis folder, pratonton media dalam pelayar dan muat turun banyak fail sebagai satu ZIP.
• Kunci PIN 4 Digit: Lindungi akses setempat dengan PIN dan kunci sementara automatik selepas percubaan salah.
• Papan Keratan & Alat Kawalan Web: Hantar pautan atau kata laluan panjang dan kawal TV terus dari telefon.

2. MUAT TURUN & PELAYAR WEB TV
• Pemacu Muat Turun Berbilang Bebenang: Pecutkan muat turun APK dan fail besar dengan kawalan Jeda, Sambung dan Batal pada pemberitahuan.
• Pelayar Mesra Alat Kawalan: Penanda halaman, sejarah dan penyekat iklan kekal terbina.
• Pengesan Berbilang Pautan: Mengesan strim media dan pautan muat turun secara automatik semasa melayari web.

3. THE HUB – FAIL, FTP/SMB, IPTV & APLIKASI
• Pengatur Fail & Media: Susun ikut nama/saiz/tarikh, Folder Baharu, kongsi ZIP dan baris gilir audio.
• Perkongsian Rangkaian FTP & SMB: Sambung ke folder PC atau NAS tempatan dan cari fail jauh dengan pantas.
• Pemain & Penyunting IPTV: Import senarai M3U/M3U8, tapis kumpulan, tambah/sunting/eksport saluran dan pin kegemaran ke Utama.
• Pengurus Aplikasi Sideload: Cari, buka, pasang dan nyahpasang aplikasi tersembunyi pada skrin TV.

4. PEMBERSIH – PENGANALISIS STORAN & RAM
• Pencari Fail Besar: Semak penggunaan ruang dan padam secara pukal fail besar atau sisa pemasang APK.
• Pembersihan Cache & RAM: Bebaskan memori untuk tontonan 4K yang lancar, dengan pilihan jadual automatik.

5. PRIVASI & 21 BAHASA
• 100% Setempat: Tiada SDK iklan atau penjejakan; semua data kekal dalam rangkaian Wi-Fi rumah anda.
• Sandaran JSON & 21 Bahasa: Eksport/pulihkan tetapan dan tukar antara 21 bahasa dengan mudah."""
    },
    {
        "code": "ro",
        "name": "Romanian",
        "title": "Hubit: Fișiere TV și Punte",  # 26 chars
        "short_desc": "Trimite fișiere pe TV prin Wi-Fi, descarcă rapid, vezi IPTV și curăță spațiu.",  # 79 chars
        "full_desc": """Hubit! este utilitarul complet pentru transfer de fișiere prin Wi-Fi, descărcări multi-thread, manager de fișiere, player IPTV și curățare a spațiului pe Android TV, Google TV, telefoane și tablete.

Trimite APK-uri, videoclipuri, muzică, documente și text între telefon, PC și televizor prin rețeaua Wi-Fi locală — fără cabluri, stick-uri USB sau conturi cloud.

FUNCȚII PRINCIPALE:

1. THE BRIDGE – PANOU WEB WI-FI ȘI TELECOMANDĂ
• Acces instant din browser: Deschide IP-ul sau scanează codul QR de pe telefon sau PC pentru a încărca și gestiona fișierele TV.
• Căutare, previzualizare și ZIP: Filtrează foldere, previzualizează audio/video/imagini în browser și descarcă mai multe fișiere într-un ZIP.
• Protecție cu PIN din 4 cifre: Blochează accesul local cu blocare temporară automată după încercări greșite.
• Clipboard și telecomandă web: Trimite linkuri sau parole lungi și controlează televizorul de pe telefon.

2. DESCĂRCĂRI ȘI BROWSER TV
• Descărcare multi-thread: Accelerează APK-urile și fișierele mari cu acțiuni Pauză, Reluare și Anulare în notificare.
• Browser pentru telecomandă: Marcaje, istoric și blocare persistentă a reclamelor.
• Detector multi-link: Identifică automat fluxurile media și linkurile descărcabile în timpul navigării.

3. THE HUB – FIȘIERE, FTP/SMB, IPTV ȘI APLICAȚII
• Manager de fișiere și media: Sortare după nume/mărime/dată, Folder nou, partajare ZIP și coadă audio.
• Partajări locale FTP și SMB: Conectează-te la foldere PC sau NAS și caută rapid fișiere la distanță.
• Player și editor IPTV: Importă liste M3U/M3U8, filtrează grupuri, adaugă/editează/exportă canale și fixează favorite pe Acasă.
• Manager aplicații sideload: Găsește, lansează, instalează și dezinstalează aplicațiile ascunse de pe ecranul TV.

4. CURĂȚARE – ANALIZOR STOCARE ȘI RAM
• Căutare fișiere mari: Vezi ce ocupă spațiu și șterge în bloc fișierele mari sau APK-urile rămase.
• Cache și eliberare RAM: Eliberează memorie pentru redare 4K fluentă, cu opțiune de curățare programată.

5. CONFIDENȚIALITATE ȘI 21 DE LIMBI
• 100% local: Fără SDK-uri publicitare sau urmărire; transferurile rămân în rețeaua Wi-Fi de acasă.
• Backup JSON și 21 de limbi: Exportă/restaurează setările și alege din 21 de limbi."""
    },
]


def generate_csv():
    errors = []
    seen_codes = set()
    for item in STORE_DATA:
        code = item["code"]
        if code in seen_codes:
            errors.append(f"Duplicate language code: {code}")
        seen_codes.add(code)

        title = item["title"]
        short_desc = item["short_desc"]
        full_desc = item["full_desc"]

        if len(title) > 30:
            errors.append(f"[{code}] App Title exceeds 30 chars ({len(title)}): '{title}'")
        if len(short_desc) > 80:
            errors.append(f"[{code}] Short Description exceeds 80 chars ({len(short_desc)}): '{short_desc}'")
        if len(full_desc) > 4000:
            errors.append(f"[{code}] Full Description exceeds 4000 chars ({len(full_desc)})")
        if EMOJI_RE.search(title) or EMOJI_RE.search(short_desc):
            errors.append(f"[{code}] Emoji detected in title or short_desc")
        if BANNED_TITLE_WORDS.search(title):
            errors.append(f"[{code}] Prohibited promotional word in title: '{title}'")
        letters = [ch for ch in title if ch.isalpha()]
        if letters and all(ch.isupper() for ch in letters):
            errors.append(f"[{code}] ALL CAPS title prohibited: '{title}'")

    if len(STORE_DATA) != 21:
        errors.append(f"Expected 21 locales (en-US + 20 languages), got {len(STORE_DATA)}")

    if errors:
        print("Validation errors detected:")
        for err in errors:
            print("  ERROR:", err)
        sys.exit(1)

    csv_path = "store_listings.csv"
    with open(csv_path, "w", newline="", encoding="utf-8-sig") as f:
        writer = csv.writer(f)
        writer.writerow([
            "Language Code",
            "Language Name",
            "App Title (<= 30 chars)",
            "Short Description (<= 80 chars)",
            "Full Description (<= 4000 chars)",
        ])
        for item in STORE_DATA:
            writer.writerow([
                item["code"],
                item["name"],
                item["title"],
                item["short_desc"],
                item["full_desc"],
            ])

    print(f"Successfully generated {csv_path} with {len(STORE_DATA)} verified Play-compliant localizations!")


if __name__ == "__main__":
    generate_csv()
