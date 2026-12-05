# Privacy Policy & Transparency — Meraki Finance

**Effective version:** v1.0.0 · **License:** MIT (100% Free and Open Source Software)

> Meraki Finance is built on a simple guarantee: **your financial life belongs exclusively to you and your device.**

---

## English

### 1. Zero Network Access
- `AndroidManifest.xml` declares **zero `INTERNET` permission** (`android.permission.INTERNET` is absent).
- The app declares **no `QUERY_ALL_PACKAGES` permission**, includes **no analytics, telemetry, crash-reporting, or advertising SDKs**, and sets `dependenciesInfo { includeInApk = false; includeInBundle = false }` for reproducible, inspectable FOSS builds (F-Droid & GitHub Releases).

### 2. Data Stored Locally on Your Device
All data created or imported in Meraki Finance resides strictly in local app storage on your phone:
- **SQLite (`Room` database):** Income sources, budget categories and subcategories, confirmed and pending transactions, recurring fixed expenses, and learned keyword rules.
- **DataStore Preferences:** Display currency, salary billing cycle configuration, notification alert thresholds, privacy mask mode, biometric lock preference, screenshot blocking (`FLAG_SECURE`), user display name/avatar badge, and user-selected monitored banking app packages.
- **Per-App Language (`SharedPreferences` / Android `LocaleManager`):** Selected UI language (`System`, `English`, `Português (Brasil)`).

### 3. Opt-In Banking Notification Capture (`NotificationListenerService`)
Automatic expense capture is **100% opt-in**:
- Android requires explicit user consent in System Notification Access settings before `BankNotificationListenerService` receives any notification.
- **Strict Whitelist Filtering:** Incoming notifications are checked against the financial apps you explicitly enabled (supported bank catalog + any custom packages you choose to add). Notifications from chat, email, social media, or any non-whitelisted app are discarded immediately without parsing or storage.
- Parsed debits/purchases are stored exclusively in your local database. Incoming credits/noise/duplicates are ignored locally.

### 4. Opt-In Capture Diagnostics (Volatile RAM Only)
- Capture Diagnostics is **disabled by default** (`opt-in`).
- When enabled, `NotificationDiagnosticsBuffer` holds up to 15 recent truncated events strictly in **volatile memory (RAM)**.
- Diagnostic entries are never persisted to disk, are cleared when you disable diagnostics or close the app process, and are only exported if you explicitly tap **Copy anonymized report**.

### 5. Local Backups & Reports (Storage Access Framework)
When exporting or restoring data, Meraki Finance uses Android's native Storage Access Framework (SAF) file picker — it never accesses broad device storage silently:
- **Encrypted Backup (`.enc.json`):** Encrypted 100% offline using **AES-256-GCM** with key derivation via **PBKDF2WithHmacSHA256** from a password you provide. Your password is never saved on the device and cannot be recovered.
- **Standard JSON, CSV Statements & PDF Reports:** Generated offline on-device and saved only where you choose.

### 6. Security Controls & Deletion
- You can enable **Biometric / Device PIN Lock** and **Screen Protection (`FLAG_SECURE`)** under **Settings > Security & Privacy**.
- You retain 100% ownership and deletion control: remove individual transactions or rules at any time, disable notification capture, clear app storage, or uninstall the app to wipe all local data.

---

## Português (Brasil)

### 1. Zero Acesso à Rede
- O `AndroidManifest.xml` **não declara permissão `INTERNET`**.
- O app também **não declara `QUERY_ALL_PACKAGES`**, não inclui SDKs de anúncios, telemetria ou crash analytics, e mantém `dependenciesInfo { includeInApk = false; includeInBundle = false }` para total verificabilidade no F-Droid e GitHub Releases.

### 2. Dados Armazenados Apenas no Dispositivo
Todos os seus registros permanecem exclusivamente no armazenamento local do aplicativo:
- **SQLite (`Room`):** Fontes de renda, categorias, subcategorias, lançamentos confirmados/pendentes, despesas fixas recorrentes e regras de palavras-chave aprendidas.
- **DataStore Preferences:** Moeda selecionada, ciclo do salário, limiares de alertas, Modo Privacidade, bloqueio biométrico/PIN, bloqueio de capturas de tela (`FLAG_SECURE`), perfil local e pacotes bancários monitorados.
- **Idioma no App:** Preferência local de idioma (`Sistema`, `Português (Brasil)`, `English`).

### 3. Leitura Opt-In de Notificações Bancárias
- A captura automática é **100% opcional** e depende da permissão explícita nas configurações do Android.
- **Filtro Estrito por Whitelist:** Somente notificações de pacotes financeiros selecionados por você são processadas pelo parser local; notificações de conversas, e-mails e demais apps são descartadas imediatamente.

### 4. Diagnóstico de Captura (Somente RAM)
- O diagnóstico é **desativado por padrão** (`opt-in`).
- Quando ativado, mantém até 15 eventos recentes exclusivamente em **memória RAM**, nunca gravados em disco.

### 5. Backups e Relatórios Sob Seu Controle (SAF)
- Exportações em **JSON criptografado (AES-256-GCM com PBKDF2-HMAC-SHA256)**, JSON padrão, planilha CSV (UTF-8) e relatório mensal em PDF (A4) são geradas 100% offline e salvas apenas onde você escolher pelo seletor nativo do Android.

### 6. Exclusão Total
- Você pode pausar permissões, limpar diagnósticos, substituir dados via restauração ou desinstalar o app a qualquer momento para apagar todos os registros locais.
