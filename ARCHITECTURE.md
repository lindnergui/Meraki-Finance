# Meraki Finance — Arquitetura Oficial

> **Pacote / applicationId:** `com.meraki.financas` *(preservado desde a v0.1.0 para garantir atualizações sem perda de dados)*  
> **Documento:** Fonte única da verdade para todas as fases de desenvolvimento do aplicativo Android nativo **Meraki Finance**.

---

## 1. Visão Geral e Princípios

- **100% Offline e Local-First:** Nenhum dado financeiro ou notificação bancária sai do aparelho.
- **Performance e Estética:** Foco em performance nativa, 120fps, baixo consumo de bateria e interface dark minimalista de alto contraste.
- **Localização:**
  - Idioma da interface: Português do Brasil (`pt-BR`).
  - Moeda padrão: Real Brasileiro (`R$`, formato `pt-BR`).

---

## 2. Stack Técnica Obrigatória (Não Alterar)

| Camada / Área | Especificação Obrigatória | Observações |
| :--- | :--- | :--- |
| **Linguagem** | Kotlin (2.0+) com Compose Compiler Gradle Plugin | — |
| **UI** | Jetpack Compose + Material 3 + Jetpack Glance (Widgets) | Sem XML layouts (exceto ícones/manifest/configurações obrigatórias e providers de AppWidget) |
| **SDK** | `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35` | — |
| **Banco de Dados** | Room (SQLite) com KSP | **NÃO** usar KAPT |
| **Preferências Simples** | Jetpack DataStore (Preferences) | — |
| **Injeção de Dependência** | Koin (`koin-android`, `koin-androidx-compose`) | **NÃO** usar Hilt ou Dagger |
| **Navegação** | Navigation Compose | — |
| **Assincronismo** | Kotlin Coroutines + `StateFlow` / `Flow` | — |
| **Segurança & Splash** | `androidx.biometric`, `androidx.fragment-ktx`, `androidx.core-splashscreen` | 100% FOSS (AndroidX) |
| **Distribuição FOSS** | `dependenciesInfo { includeInApk = false; includeInBundle = false }` | Metadados F-Droid em `fastlane/metadata/android/pt-BR` |
| **Gerenciamento de Dependências** | Gradle Version Catalog (`gradle/libs.versions.toml`) | — |

---

## 3. Identidade Visual (Design Tokens — Meraki Dark)

### Paleta de Cores

| Token | Valor Hex | Uso |
| :--- | :--- | :--- |
| **Background Principal** | `#0B0C0B` | Fundo base das telas |
| **Surface / Card Primário** | `#171916` | Superfície padrão de cards e containers |
| **Surface Elevada / Card Secundário** | `#222520` | Superfícies elevadas e cards secundários |
| **Borda Sutil** | `#2A2E27` | Contornos sutis e divisores |
| **Glow Radial Superior (efeito ambiente)** | `#4A5D1E` | Opacidade ~30% suavizando para transparente |
| **Destaque Primário (Acid Lime)** | `#D9FF66` | Botões principais, abas ativas, indicadores positivos |
| **Destaque Secundário (Olive Green)** | `#8FA842` | Cards de resumo secundários, barras intermediárias |
| **Texto Primário** | `#FFFFFF` | Títulos, valores principais e textos de destaque |
| **Texto Secundário** | `#8E938B` | Rótulos, subtítulos e metadados |
| **Texto sobre Acid Lime** | `#0B0C0B` | Texto/ícones sobre botões ou badges Acid Lime |
| **Alerta Atenção** | `#F5B841` | Atingir `>= 80%` do limite em gastos (`EXPENSE`) |
| **Alerta Crítico** | `#FF5C5C` | Atingir `>= 100%` do limite em gastos (`EXPENSE`) |

### Geometria / Cantos Arredondados

- **Cards:** `24.dp`
- **Inputs:** `16.dp`
- **Botões principais:** Formato Pill (`CircleShape`)

---

## 4. Regras de Negócio (Modelo de Orçamento)

- **Renda Mensal:** O usuário define sua Renda Mensal somando múltiplas fontes de entrada (ex.: Salário, Freelance, Outros).
- **Alocação do Orçamento:** O orçamento é dividido em categorias principais cujas porcentagens devem somar **exatamente 100%**.
- **Tipos de Categoria (`CategoryType`):**
  - `EXPENSE` *(Teto de gasto)*: alerta amarelo (`#F5B841`) ao atingir **80%** e vermelho (`#FF5C5C`) ao atingir/ultrapassar **100%**.
  - `GOAL` *(Meta de aporte)*: progresso positivo, sem alerta de estouro negativo ao atingir **100%**.

### Categorias Iniciais (Seed Padrão — Editáveis pelo Usuário)

| # | Categoria | Percentual | `CategoryType` | Subitens Padrão |
| :-: | :--- | :-: | :--- | :--- |
| 1 | **Custos Fixos** | `9%` | `EXPENSE` | Aluguel, Educação, Impostos, Mantimentos Básicos, Planos de Saúde, Roupas Normais, Seguro de Vida, Transporte, Outros |
| 2 | **Conforto** | `9%` | `EXPENSE` | Diarista, Assinaturas, Mantimentos Supérfluos, Restaurantes / Lazer, Viagens, Compras, Outros |
| 3 | **Metas** | `32%` | `GOAL` | Investimentos para Metas de Vida |
| 4 | **Liberdade Financeira** | `50%` | `GOAL` | Investimentos na Liberdade Financeira |

*(Soma total: 9% + 9% + 32% + 50% = 100%)*

---

## 5. Motor de Notificações (Ecossistema Bancário Brasileiro)

### Bancos e Carteiras Suportados (`SupportedBankCatalog`)

- **Bancos Digitais:** Nubank, Banco Inter, C6 Bank, BTG Pactual, XP Investimentos, Neon, Next, Will Bank e PagBank.
- **Bancos Tradicionais:** Itaú / Itaucard / Personnalité, Banco do Brasil / Ourocard, Bradesco, Santander / Way, Caixa Econômica, Sicredi, Sicoob e Banrisul.
- **Carteiras e Pagamentos:** PicPay, Mercado Pago, Google Wallet e Samsung Wallet, além de packages adicionais configurados manualmente pelo usuário (sem permissão `QUERY_ALL_PACKAGES`).

### Fluxo de Captura e Processamento

```text
Whitelist
  └─> Filtro de transação + Regex de valor (R$) e estabelecimento
        └─> Deduplicação por hash (valor + janela de 2 minutos)
              └─> Match em KeywordRule
                    ├─ Encontrou ──> Salva como CONFIRMED e checa limites
                    └─ Não encontrou ──> Salva como PENDING e notifica o usuário para categorizar e aprender a palavra-chave
```

---

## 6. Estrutura de Pacotes

```text
com.meraki.financas
├── data/
│   ├── backup/ (MerakiBackupModels, BackupCrypto, BackupManager)
│   ├── local/ (entity, dao, AppDatabase v3 + MIGRATION_1_2 + MIGRATION_2_3, schemas exportados)
│   ├── preferences/
│   ├── report/ (MonthlyPdfReportModels, MonthlyPdfReportGenerator)
│   └── repository/ (BudgetRepository, TransactionRepository, KeywordRuleRepository, RecurringExpenseRepository)
├── di/ (AppModule)
├── domain/
│   ├── diagnostics/ (NotificationDiagnosticsBuffer)
│   ├── model/ (BudgetTemplate, CategoryType, SupportedBankCatalog, AnalyticsModels, ...)
│   ├── parser/ (NotificationParser)
│   ├── usecase/ (BuildMonthlyPdfReportDataUseCase, CreateInstallmentTransactionsUseCase, GenerateDueRecurringExpensesUseCase, UpdateTransactionUseCase, SplitTransactionUseCase, SearchTransactionsUseCase, ...)
│   └── util/ (CyclePaceCalculator, InstallmentCalculator, BudgetRebalancer, CurrencyFormatter, GreetingFormatter, TextNormalizer, ...)
├── service/
└── ui/
    ├── theme/
    ├── components/ (MerakiMonogramLogo, UserAvatarBadge, MaskedAmountText, CategoryIconMapper, horizontalFadingEdge)
    ├── security/ (AppLockManager, AppLockPolicy, BiometricAuthHelper, MerakiLockScreen)
    ├── navigation/
    ├── onboarding/
    ├── dashboard/
    ├── pending/
    ├── analytics/
    ├── transactions/ (TransactionsScreen, EditTransactionSheet, SplitTransactionSheet)
    ├── widget/ (WidgetDataProvider, MerakiCompactWidget, MerakiBudgetWidget, MerakiWidgetUpdater)
    └── settings/ (SettingsScreen, ManageCategoriesScreen, CategoryEditorSheet, ManageMonitoredAppsSheet, ManageRecurringExpensesSheet, NotificationDiagnosticsSheet, BackupPasswordDialogs)
```

---

## 7. Recursos de Polimento, Privacidade e Prontidão F-Droid (`v0.2.0`)

- **Identidade Visual & Splash:** Ícone adaptativo com monograma vetorial `M` em `#D9FF66`, fundo radial `#2E3B14` -> `#0B0C0B`, camada `<monochrome>` (Android 13+), `MerakiMonogramLogo` em Canvas Compose e Splash Screen nativa (`Theme.SplashScreen`).
- **App Shortcuts:** Atalhos estáticos (`res/xml/shortcuts.xml`) para abrir diretamente o formulário manual (`open_add_transaction`) e a aba Pendentes (`navigate_to_pending`), sempre respeitando a tela de bloqueio quando ativa.
- **Personalização 100% Local:** Nome opcional (`userName`, máx. 30 caracteres), estilo de avatar (`initials`, `monogram`, `leaf`, `bolt`, `star`), saudação dinâmica por horário e **Modo Privacidade** (`hideValues`) com máscara suave (`R$ •••••`) persistidos no DataStore e retrocompatíveis com backups JSON `schemaVersion = 1`.
- **Segurança & Biometria:** Bloqueio opcional por Biometria ou PIN do aparelho (`FragmentActivity` + `BiometricPrompt`), timeout configurável em background (`0s`, `60s`, `300s`) sem falso bloqueio durante fluxos do sistema (SAF / prompt biométrico) e proteção opcional contra capturas de tela (`WindowManager.LayoutParams.FLAG_SECURE`).

---

## 8. Flexibilidade de Orçamento, Split, Extrato e Migração Room v1 → v2 (`v0.3.0`)

- **Banco de Dados (`AppDatabase` v2):** Schema exportado via KSP (`app/schemas/`) com `exportSchema = true` e migração explícita `MIGRATION_1_2` adicionando `categories.colorHex`, `transactions.splitGroupId` e índice `index_transactions_splitGroupId` (proibido `fallbackToDestructiveMigration()`).
- **Templates e CRUD de Categorias:** Modelos iniciais (`Meraki Padrão 9/9/32/50`, `50/30/20`, `55/15/30`) no Passo 2 do Onboarding e gerenciador completo em `Ajustes → Categorias e Subcategorias` (`ManageCategoriesScreen` + `CategoryEditorSheet`) com `BudgetRebalancer` garantindo soma exata de `100%`, paleta curada de 8 cores + 16 ícones, reordenação e reatribuição segura na exclusão.
- **Edição e Divisão de Gastos (`Split`):** `EditTransactionSheet` permite editar todos os campos, criar regra automática em 1 toque, excluir ou dividir o gasto em `SplitTransactionSheet` (`SplitTransactionUseCase`) mantendo `splitGroupId` compartilhado, soma exata entre partes e reavaliação de alertas por categoria.
- **Extrato Pesquisável (`TransactionsScreen`):** Acessível via `"Ver todos"` no Dashboard, com busca instantânea sem acento (`TextNormalizer`), filtros combináveis (período, categoria, origem, ordenação), resumo com `MaskedAmountText` e agrupamento diário.

---

## 9. Ecossistema Bancário Brasileiro, Parcelamentos, Despesas Recorrentes, Diagnóstico e Migração Room v2 → v3 (`v0.4.0`)

- **Rebrand Preserving App ID:** Toda a identidade visível foi atualizada para **Meraki Finance** (`strings.xml`, UI, Fastlane, README, CI APK `meraki-finance-*.apk` e arquivos de exportação `meraki-finance-*.json/csv`) mantendo `applicationId = "com.meraki.financas"` e package Kotlin intactos para upgrade contínuo.
- **Banco de Dados (`AppDatabase` v3):** Migração explícita `MIGRATION_2_3` adiciona 5 colunas de parcelamento/recorrência em `transactions` (`installmentGroupId`, `installmentNumber`, `installmentTotal`, `recurringExpenseId`, `recurringCycleKey`) com seus índices, e cria a tabela `recurring_expenses` (`RecurringExpenseEntity`) com FKs para `categories` e `subcategories`. Schema exportado em `app/schemas/.../3.json`. Backups `schemaVersion = 3` preservam despesas recorrentes e whitelist personalizada mantendo compatibilidade com `schemaVersion = 1..2`.
- **Catálogo Bancário & Parser (`SupportedBankCatalog` & `NotificationParser`):** Cobertura para 21 bancos e carteiras brasileiras (Bancos Digitais, Tradicionais e Carteiras), seletor com busca (`ManageMonitoredAppsSheet`) + adição manual de packages sem `QUERY_ALL_PACKAGES`, e detecção automática de parcelamento em notificações (`em 6x`, `6x de R$ 50,00`, `parcelado em 10x`) distinguindo valor total vs valor da parcela.
- **Compras Parceladas (`Nx`) & Projeção Futura:** `InstallmentCalculator` distribui centavos exatos com resto na 1ª parcela (`TOTAL_AMOUNT` / `PER_INSTALLMENT`) e `ZonedDateTime.plusMonths()` nos ciclos seguintes; `CreateInstallmentTransactionsUseCase` gera as parcelas atomicamente no Room, `EditTransactionSheet`/`CategoryDetailSheet` oferecem exclusão individual ou em cascata (`só esta parcela` vs `esta e as próximas`), e `AnalyticsScreen` exibe o card **Parcelas Futuras** para os próximos 6 ciclos.
- **Despesas Fixas Recorrentes (`GenerateDueRecurringExpensesUseCase`):** Gestão em `Ajustes → Orçamento & Renda → Despesas Fixas Recorrentes` (`ManageRecurringExpensesSheet`) com geração automática idempotente por `(recurringExpenseId, cycleKey)` verificando todas as transações (inclusive `DISMISSED`) no início de sessão (`RootViewModel`) e mudança de data (`MainActivity.onStart()`).
- **Diagnóstico Local em Memória (Opt-in):** `NotificationDiagnosticsBuffer` mantém até 15 eventos recentes exclusivamente em RAM (zero escrita em disco/SQLite, ativo apenas quando `diagnosticsCaptureEnabled = true` e para apps na whitelist) com exportação de relatório anonimizado via `NotificationDiagnosticsSheet`.

---

## 10. Widgets Nativos, Ritmo do Mês, Backup Criptografado AES-256-GCM e Relatório PDF (`v0.5.0`)

- **Ritmo do Mês (`CyclePaceCalculator`):** Calcula no ciclo atual `daysElapsed/totalDays`, `elapsedRatio` e ritmo diário livre sugerido em gastos (`EXPENSE`), desenhando marcador vertical branco (`2.dp`, `0.85f` alpha) sobre `BudgetProgressBar` e `BudgetVsActualChart` com alerta âmbar discreto quando o consumo supera o avanço do ciclo (`FAST_PACE`).
- **Widgets Nativos (`ui/widget/` — Jetpack Glance):** `MerakiCompactWidget` e `MerakiBudgetWidget` exibem saldo disponível, barras semânticas por categoria, atalho `+ Novo gasto` e atalho para Pendentes respeitando o **Modo Privacidade** (`hideValues`), com atualização reativa via `MerakiWidgetUpdater`.
- **Backup Criptografado 100% Local (`BackupCrypto`):** Derivação de chave via `PBKDF2WithHmacSHA256` (`150.000` iterações) e criptografia autenticada `AES-256-GCM` com salt (`16B`) e IV (`12B`) aleatórios via `SecureRandom` e envelope JSON `meraki-encrypted-v1`, mantendo restauração automática compatível com backups abertos (`v0.1.0`–`v0.4.0`).
- **Relatório Mensal em PDF Nativo (`MonthlyPdfReportGenerator`):** Gera documento A4 (`595 x 842 pt`) via `android.graphics.pdf.PdfDocument` com Resumo Executivo, Desempenho por Categoria, Top Subcategorias e Extrato paginado exportável via SAF na aba **Análises** (ciclo selecionado) e em **Ajustes**.

---

## 11. Ciclo de Salário Inteligente, Multi-Moeda e Parser Bilíngue (`v1.0.0 — Parte 1`)

- **Suporte Multi-Moeda (`SupportedCurrency` & `CurrencyFormatter`):** Enum `BRL` (`R$`, `pt-BR`), `USD` (`$`, `en-US`), `EUR` (`€`, `de-DE`) e `GBP` (`£`, `en-GB`), com helper `fromCode()` e fallback seguro para `BRL`. Persistido via `BudgetPreferences.currencyCode` e `BackupPreferencesDto.currencyCode` (default `"BRL"`, retrocompatível com backups `v0.1.0`–`v0.5.0` e sem nova migração do Room `version = 3`). Todos os cálculos e formatações permanecem estritamente em centavos `Long` sem `Double` (inclusive máscaras `"R$ •••••"`, `"$ •••••"`, `"€ •••••"`, `"£ •••••"`), propagados por toda a UI, `CurrencyInputField`, `MaskedAmountText`, notificações, Glance Widgets, PDF mensal e cabeçalho dinâmico do CSV (`Valor (BRL)`, `Valor (USD)` etc.). Seleção disponível no Passo 1 do Onboarding e em `Ajustes → Orçamento & Renda → Moeda do orçamento`.
- **Ciclo de Salário Inteligente (`BillingCycleMode` & `BillingCycleCalculator`):** Suporta `FIXED_DAY` (`1..28`), `NTH_BUSINESS_DAY` (`1..20`, segunda a sexta, com atalho `5º dia útil`) e `LAST_BUSINESS_DAY` (último dia útil seg–sex do mês), persistidos via DataStore e `BackupPreferencesDto`. `resolveCycleStartDate()` e `calculate()` determinam exatamente o ciclo vigente a partir da data real do aparelho; `BillingCyclePeriod` expõe `startDate`, `endDateInclusive` e `rangeLabelPtBr` (ex.: `05 dez – 04 jan`), `CyclePaceInfo` inclui `daysUntilNextCycle`, e `calculateForOffset()` evita pulos ou repetições ao navegar meses no modo de dias úteis.
- **Reatividade na Virada do Dia (`CurrentDateProvider`):** Singleton Koin expondo `StateFlow<LocalDate>`, atualizado no `onResume()` da `MainActivity` (`refreshIfNeeded()`). Quando o dia muda no relógio do aparelho, os fluxos reativos de Dashboard, Análises, Extrato, Ritmo do Mês, geração de Despesas Recorrentes e Glance Widgets atualizam automaticamente sem reiniciar o aplicativo.
- **Catálogo Internacional & Parser Bilíngue (`SupportedBankCatalog` & `NotificationParser`):** Expande o catálogo para 29 instituições adicionando o grupo `INTERNATIONAL` (**Wise**, **Revolut**, **PayPal**, **N26**, **Monzo**, **Chase**, **Bank of America** e **Citi**) mantendo todos os 21 bancos/carteiras brasileiros e zero `QUERY_ALL_PACKAGES`. O parser extrai valores multi-moeda (`R$`, `US$`, `$`, `USD`, `€`, `EUR`, `£`, `GBP`) tanto com vírgula quanto com ponto decimal em `Long` centavos exatos, aplica filtros de ruído e indicadores de saída bilíngues (PT + EN), extrai estabelecimentos por preposições em inglês (`at`, `to`, `with`, `on`) removendo sufixos de cartão (`using card`, `ending in`, `on your card`), e inclui presets **Wise USD** e **Revolut EUR** no Simulador.

---

## 12. Internacionalização Completa, Idioma In-App, Transparência e Pacote F-Droid (`v1.0.0 — Parte 2`)
- **AppCompat Per-App Language (`v1.0.0` / `versionCode = 6`):**
  * `androidx.appcompat:appcompat:1.7.0` com `MainActivity : AppCompatActivity()` e tema base `Theme.AppCompat.NoActionBar`.
  * Manifesto configurado com `android:localeConfig="@xml/locales_config"` (`en`, `pt-BR`) e `AppLocalesMetadataHolderService` (`autoStoreLocales = true`), além de keep rule no ProGuard para build release R8.
  * `AppLanguage` (`SYSTEM`, `PT_BR`, `EN`) + `AppLanguageManager` + `LanguagePickerDialog` acessíveis no Onboarding (pílula no topo da etapa inicial) e em `Ajustes → Perfil & Aparência` (`Idioma / Language`), atualizando também widgets Glance (`MerakiWidgetUpdater`) e strings dinâmicas de domínio/relatórios sem reiniciar ou alterar dados salvos.
- **Internacionalização 100% (EN padrão + PT-BR):**
  * Cobertura completa via `values/strings.xml` (padrão global em Inglês) e `values-pt-rBR/strings.xml` (Português do Brasil) com paridade estrita 1:1 verificada por teste automatizado (`StringResourcesParityTest`), cobrindo telas, modais, ViewModels (`UiText`), notificações locais, bloqueio biométrico e widgets Jetpack Glance.
  * Utilitários de domínio (`GreetingFormatter`, `SupportedCurrency`, `BudgetTemplates`, `BillingCycleCalculator`, `NotificationDiagnosticsBuffer`, `MonthlyPdfReportGenerator`, `BackupManager.exportMonthlyCsv` com delimitador `,` para EN e `;` para PT-BR) parametrizados por `Locale` ativo via `AppLanguageManager.resolveActiveLocale`.
- **Transparência, Privacidade e F-Droid Metadata:**
  * Modal explícito `NotificationPermissionDisclosureDialog` exibido antes de abrir `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS` (no Onboarding, aba Pendentes e Ajustes), explicando filtragem offline por whitelist e orientando sobre "Configurações restritas" em sideload no Android 13+.
  * Documentação pública em `PRIVACY.md`, metadados Fastlane bilíngues (`fastlane/metadata/android/en-US/` e `pt-BR/` incluindo `changelogs/6.txt`) e garantia verificável de zero permissão `INTERNET`, zero `QUERY_ALL_PACKAGES` e `AppDatabase` preservado na `version = 3`.

## 13. Regras para o Agente

1. **Consultar a Arquitetura:** Sempre consultar este arquivo antes de criar novas dependências ou telas.
2. **Modularidade:** Manter arquivos pequenos, coesos e com nomes claros.
3. **Higiene de Código:** Nunca deixar imports quebrados ou código comentado sem uso.
4. **Validação Contínua:** Validar com `./gradlew assembleDebug` ao final de cada fase.
