# Meraki Finance

Aplicativo Android nativo de controle financeiro pessoal **100% offline e local-first**, desenvolvido em Kotlin e Jetpack Compose com visual dark minimalista de alto contraste (**Meraki Dark + Acid Lime**).

> **Privacidade por padrão:** nenhum dado financeiro, renda ou notificação bancária sai do seu aparelho.

---

## Principais Recursos

- **Captura automática por notificações (20+ bancos e carteiras do Brasil):** Nubank, Itaú, Inter, C6 Bank, Banco do Brasil, Bradesco, Santander, Caixa, BTG, PicPay, Mercado Pago, Google Wallet, Samsung Wallet e outros apps configurados por você. Lê notificações bancárias localmente via `NotificationListenerService`, filtra entradas/ruídos (Pix recebido, estorno, cashback, OTP) e evita duplicatas em janela de 2 minutos.
- **Auto-aprendizado de categorias:** gastos desconhecidos vão para a aba **Pendentes**; ao categorizar em um toque, você salva uma regra de palavra-chave para classificar os próximos automaticamente.
- **Orçamento baseado em renda real e Ritmo do Mês:** some múltiplas fontes de entrada (Salário, Freelance, Outros), divida em categorias somando **100%** e acompanhe o marcador visual de ritmo do ciclo (`Pace Marker`) com cálculo de gasto diário livre sugerido.
- **Widgets nativos na tela inicial (Jetpack Glance):** visualize saldo disponível, progresso por categoria, gastos pendentes e acesse `+ Novo gasto` sem abrir o app, respeitando o Modo Privacidade.
- **Alertas de limite (80% e 100%):** notificações locais discretas para categorias de gasto (`EXPENSE`), sem alertas negativos em metas de aporte (`GOAL`).
- **Análises nativas (Compose Canvas):** comparativo Meta vs. Realizado com Pace Marker, gráfico de rosca do mês, evolução dos últimos 6 ciclos, Parcelas Futuras e ranking por subcategoria e estabelecimento.
- **Backup criptografado, CSV e Relatório PDF offline:** exporte backups protegidos com senha (**AES-256-GCM** + PBKDF2-HMAC-SHA256) ou `.json` padrão, extratos mensais `.csv` (UTF-8 BOM `;`) e relatórios mensais `.pdf` A4 paginados usando apenas APIs nativas do Android.

---

## Stack Técnica

- **Linguagem:** Kotlin 2.0+ com Compose Compiler Gradle Plugin
- **Interface:** Jetpack Compose + Material 3 + Jetpack Glance (AppWidgets nativos)
- **SDK:** `minSdk = 26` (Android 8.0) · `targetSdk = 35` · `compileSdk = 35`
- **Banco de Dados:** Room (SQLite) via KSP
- **Preferências:** Jetpack DataStore (Preferences)
- **Injeção de Dependência:** Koin (`koin-android`, `koin-androidx-compose`)
- **Navegação & Serialização:** Navigation Compose + `kotlinx.serialization`

---

## Instalação via GitHub Releases

1. Acesse a seção **Releases** do repositório e baixe o arquivo `meraki-finance-vX.Y.Z.apk` (e opcionalmente o `SHA256SUMS.txt` para conferir a integridade).
2. Instale o `.apk` no aparelho Android (Android 8.0 ou superior).
3. **Importante no Android 13 ou superior (leitura de notificações):**
   - Por ser instalado fora da Play Store, o Android bloqueia por padrão permissões sensíveis como acesso às notificações.
   - Antes de ativar o leitor no app, abra **Configurações → Apps → Meraki Finance → menu `⋮` (canto superior direito) → Permitir configurações restritas**.
   - Depois disso, volte ao app (Onboarding Passo 3 ou **Ajustes → Acesso às Notificações**) e ative o **Meraki Finance**.

---

## Build Local

Pré-requisitos: **JDK 17** e **Android SDK (API 35)**.

### Testes unitários e build Debug

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

No Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

### Build Release (R8 / ProGuard)

```bash
./gradlew assembleRelease
```

Para gerar um `.apk` assinado localmente, crie um arquivo `keystore.properties` na raiz (ignorado pelo Git) com:

```properties
MERAKI_KEYSTORE_PATH=caminho/para/sua-keystore.jks
MERAKI_STORE_PASSWORD=sua_senha_keystore
MERAKI_KEY_ALIAS=seu_alias
MERAKI_KEY_PASSWORD=sua_senha_chave
```

Alternativamente, as mesmas 4 chaves podem ser fornecidas como variáveis de ambiente (`MERAKI_KEYSTORE_PATH`, `MERAKI_STORE_PASSWORD`, `MERAKI_KEY_ALIAS`, `MERAKI_KEY_PASSWORD`). Sem essas credenciais, o Gradle gera `app-release-unsigned.apk` sem falhar na sincronização.

---

## Licença

Distribuído sob a licença **MIT**. Veja [LICENSE](LICENSE) para mais detalhes.
