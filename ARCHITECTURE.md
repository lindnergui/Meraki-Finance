# Meraki Finanças — Arquitetura Oficial

> **Pacote:** `com.meraki.financas`  
> **Documento:** Fonte única da verdade para todas as fases de desenvolvimento do aplicativo Android nativo **Meraki Finanças**.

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
| **UI** | Jetpack Compose + Material 3 | Sem XML layouts (exceto ícones/manifest/configurações obrigatórias) |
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

## 5. Motor de Notificações (Nubank e Itaú)

### Pacotes Monitorados por Padrão (Configuráveis via Whitelist)

- **Nubank:** `com.nu.production`
- **Itaú:** `com.itau`
- **Itaú Cartões:** `com.itaucard.activity`
- **Itaú Personnalité:** `com.itau.pers`
- **Google Wallet** *(opcional desativado/ativável)*: `com.google.android.apps.walletnfcrel`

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
│   ├── backup/ (MerakiBackupModels, BackupManager)
│   ├── local/ (entity, dao, AppDatabase v2 + MIGRATION_1_2, schemas exportados)
│   ├── preferences/
│   └── repository/
├── di/ (AppModule)
├── domain/
│   ├── model/ (BudgetTemplate, CategoryType, ...)
│   ├── parser/
│   ├── usecase/ (UpdateTransactionUseCase, SplitTransactionUseCase, SearchTransactionsUseCase, ...)
│   └── util/ (BudgetRebalancer, CurrencyFormatter, GreetingFormatter, TextNormalizer, ...)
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
    └── settings/ (SettingsScreen, ManageCategoriesScreen, CategoryEditorSheet, ...)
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

## 9. Regras para o Agente

1. **Consultar a Arquitetura:** Sempre consultar este arquivo antes de criar novas dependências ou telas.
2. **Modularidade:** Manter arquivos pequenos, coesos e com nomes claros.
3. **Higiene de Código:** Nunca deixar imports quebrados ou código comentado sem uso.
4. **Validação Contínua:** Validar com `./gradlew assembleDebug` ao final de cada fase.
