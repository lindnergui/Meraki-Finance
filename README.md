# Meraki Finance

**100% offline, local-first, open-source Android budget and expense manager.**

Meraki Finance combines percentage-based envelope budgeting with automatic local parsing of bank and wallet notifications — with **zero `INTERNET` permission** in its manifest. Every ledger entry, category, keyword rule, and backup stays strictly on your device.

> **Privacy commitment:** Read [PRIVACY.md](PRIVACY.md) for the complete English & Portuguese data-handling breakdown.
>
> ## Download

[![Get it on Obtainium](https://img.shields.io/badge/Get_it_on-Obtainium-8a2be2?style=for-the-badge)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/lindnergui/Meraki-Finance)
[![GitHub Release](https://img.shields.io/badge/GitHub-Releases-181717?style=for-the-badge&logo=github)](https://github.com/lindnergui/Meraki-Finance/releases/latest)

> **Tip:** Install via **Obtainium** to receive automatic updates directly from GitHub Releases.

---

## Key Features (`v1.0.0`)

- **Bilingual Experience (EN + PT-BR):** English default UI and full Brazilian Portuguese (`pt-rBR`) localization, instant in-app language picker (`System default`, `English`, `Português (Brasil)`), and Android per-app language integration (`locales_config.xml`).
- **Flexible Percentage Budgets:** Start with **Meraki Default**, **Classic 50/30/20**, or **Reserve Focus** templates — or create, reorder, customize icons/colors, and split allocations summing to 100%.
- **Smart Salary Cycle:** Reset monthly cycles by fixed day (`1–28`), Nth weekday business day (including a 5th business day shortcut), or last business day.
- **Multi-Currency Formatting:** Full support for **BRL (`R$`)**, **USD (`$`)**, **EUR (`€`)**, and **GBP (`£`)** across screens, Glance widgets, CSV statements, and A4 PDF reports.
- **Opt-In Bilingual Notification Capture:** Local `NotificationListenerService` with strict user whitelist (Brazilian digital/traditional banks, digital wallets, Wise, Revolut, and custom packages), duplicate protection, `Pending` queue, and keyword auto-learning.
- **Cycle Pace & Native Analytics:** Track daily free pace, category pace markers, budget-vs-actual bars, donut breakdowns, 6-month history charts, upcoming installment projections (`Nx`), and recurring fixed expenses.
- **Jetpack Glance Home Widgets:** Compact balance widget (`+` quick add) and monthly budget widget, both respecting Privacy Mode (`hideValues`).
- **Offline Security & Backups:** Optional Biometric/PIN app lock, `FLAG_SECURE` screenshot blocking, volatile RAM-only capture diagnostics, password-protected **AES-256-GCM** encrypted backups (`.enc.json`), plain JSON backups, locale-aware UTF-8 CSV exports, and paginated **A4 PDF** monthly reports via Android Storage Access Framework (SAF).
- **100% FOSS / F-Droid Ready:** Zero proprietary libraries, zero trackers, `dependenciesInfo { includeInApk = false; includeInBundle = false }`, and Fastlane metadata in `en-US` and `pt-BR`.

---

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3 (`Meraki Dark`), Navigation Compose, Jetpack Glance
- **Architecture & DI:** MVVM + Clean Use Cases, Koin DI
- **Local Persistence:** Room (SQLite with exported KSP schemas), Jetpack DataStore Preferences, AppCompat per-app locales
- **Security & Cryptography:** AndroidX Biometric (`BiometricPrompt`), `FLAG_SECURE`, standard `javax.crypto` (`AES-256-GCM` + `PBKDF2WithHmacSHA256`)
- **Testing:** JUnit 4, Kotlinx Coroutines Test, Room / Domain unit tests (100% JVM-testable)

---

## Build & Verify Locally

Requirements: Android SDK and JDK 17.

```powershell
# Run JVM unit tests
.\gradlew.bat testDebugUnitTest --no-daemon

# Run Android Lint + Debug & Release APK builds
.\gradlew.bat lintDebug assembleDebug assembleRelease --no-daemon
```

> Release APK signing reads credentials from environment variables (`MERAKI_KEYSTORE_PATH`, `MERAKI_STORE_PASSWORD`, `MERAKI_KEY_ALIAS`, `MERAKI_KEY_PASSWORD`) or an optional git-ignored `keystore.properties`. Without either, builds succeed cleanly for verification without Play Services dependencies.

---

## Resumo em Português (`v1.0.0`)

O **Meraki Finance** é um gerenciador de orçamento pessoal 100% offline e de código aberto. Nenhum dado financeiro sai do celular (`AndroidManifest.xml` sem permissão `INTERNET`):

- **Bilíngue no app:** Alterne instantaneamente entre Inglês, Português (Brasil) ou idioma do sistema nos Ajustes ou no Onboarding.
- **Ciclo inteligente & multi-moeda:** Reinício por dia fixo, N-ésimo dia útil ou último dia útil em **BRL, USD, EUR ou GBP**.
- **Captura local segura:** Modal claro de transparência antes de abrir as permissões do Android, leitura estritamente por whitelist (incluindo bancos brasileiros, carteiras, Wise e Revolut), diagnóstico apenas em RAM, widgets Glance, backup criptografado **AES-256-GCM**, CSV e PDF A4.

Veja [ARCHITECTURE.md](ARCHITECTURE.md) para detalhes técnicos e [PRIVACY.md](PRIVACY.md) para a política de privacidade.

---

Distributed under the **MIT** License. See [LICENSE](LICENSE) for details.
