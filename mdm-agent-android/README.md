# MDM Agent - Aplicativo Android

Agente de gerenciamento de dispositivos móveis (MDM) para Android, desenvolvido em Kotlin com Jetpack Compose. Este aplicativo se comunica com o painel administrativo MDM Console para permitir o gerenciamento remoto de dispositivos corporativos.

---

## Visão Geral

O MDM Agent é o componente instalado nos dispositivos Android que permite ao administrador monitorar, controlar e aplicar políticas de segurança remotamente. O app funciona em background, enviando informações periódicas ao servidor e executando comandos recebidos.

### Funcionalidades

| Funcionalidade | Descrição |
|---|---|
| **Enrollment** | Registro automático do dispositivo no servidor MDM |
| **Check-in periódico** | Envio de status, bateria, armazenamento e RAM a cada 15 minutos |
| **Inventário de apps** | Lista todos os aplicativos instalados no dispositivo |
| **Localização GPS** | Rastreamento em background com envio ao servidor |
| **Bloqueio remoto** | Bloqueia a tela do dispositivo via Device Admin |
| **Wipe remoto** | Apaga todos os dados do dispositivo (factory reset) |
| **Alarme remoto** | Toca um alarme alto para localizar o dispositivo |
| **Políticas de senha** | Define requisitos mínimos de senha |
| **Controle de câmera** | Ativa/desativa a câmera remotamente |
| **Mensagens remotas** | Exibe notificações enviadas pelo administrador |

---

## Requisitos

- **Android 8.0 (API 26)** ou superior
- **Google Play Services** instalado (para localização)
- Conexão com internet (Wi-Fi ou dados móveis)
- Permissões de Device Administration ativadas

---

## Estrutura do Projeto

```
mdm-agent-android/
├── app/
│   ├── build.gradle.kts          # Dependências e configuração do app
│   ├── proguard-rules.pro        # Regras de ofuscação para release
│   └── src/main/
│       ├── AndroidManifest.xml   # Permissões e componentes
│       ├── java/com/mdm/agent/
│       │   ├── MDMApplication.kt         # Application class
│       │   ├── api/
│       │   │   ├── ApiClient.kt          # Configuração Retrofit
│       │   │   └── MDMApiService.kt      # Interface da API REST
│       │   ├── models/
│       │   │   └── Models.kt             # Data classes
│       │   ├── receivers/
│       │   │   ├── MDMDeviceAdminReceiver.kt  # Device Admin
│       │   │   └── BootReceiver.kt            # Auto-start no boot
│       │   ├── services/
│       │   │   ├── LocationService.kt    # GPS em background
│       │   │   └── CommandExecutor.kt    # Execução de comandos
│       │   ├── workers/
│       │   │   └── CheckInWorker.kt      # Check-in periódico
│       │   ├── utils/
│       │   │   ├── DeviceInfoCollector.kt    # Coleta de informações
│       │   │   └── PreferencesManager.kt     # Persistência local
│       │   └── ui/
│       │       ├── MainActivity.kt       # Activity principal
│       │       ├── MainViewModel.kt      # ViewModel
│       │       ├── theme/Theme.kt        # Tema Material 3
│       │       └── screens/
│       │           ├── EnrollmentScreen.kt   # Tela de registro
│       │           └── DashboardScreen.kt    # Tela principal
│       └── res/
│           ├── values/               # Strings, cores, temas
│           └── xml/                  # Device Admin policies
├── gradle/                           # Gradle wrapper
├── .github/workflows/
│   └── build-apk.yml               # CI/CD para build na nuvem
├── build.gradle.kts                 # Build raiz
├── settings.gradle.kts              # Configuração do projeto
└── gradle.properties                # Propriedades do Gradle
```

---

## Como Compilar

### Opção 1: Android Studio (Local)

1. Instale o [Android Studio](https://developer.android.com/studio) (versão Hedgehog ou superior).
2. Clone ou copie o projeto para sua máquina.
3. Abra o projeto no Android Studio.
4. Aguarde o Gradle sincronizar as dependências.
5. Conecte um dispositivo Android ou inicie um emulador.
6. Clique em **Run** (ou pressione Shift+F10).

### Opção 2: GitHub Actions (Nuvem)

1. Crie um repositório no GitHub e faça push do código.
2. O workflow `.github/workflows/build-apk.yml` será executado automaticamente.
3. Após o build, baixe o APK na aba **Actions > Artifacts** do repositório.
4. Para build manual, vá em **Actions > Build MDM Agent APK > Run workflow**.

### Opção 3: Linha de Comando

```bash
# Debug APK
./gradlew assembleDebug

# Release APK (requer keystore configurado)
./gradlew assembleRelease

# Rodar testes
./gradlew test
```

---

## Configuração

### URL do Servidor MDM

O endereço do servidor está configurado no arquivo `app/build.gradle.kts`:

```kotlin
buildConfigField("String", "MDM_SERVER_URL", "\"https://seu-servidor.manus.space\"")
```

Altere esta URL para apontar para o seu painel MDM. O usuário também pode alterar a URL diretamente na tela de enrollment do app.

### Permissões Necessárias

O app solicita as seguintes permissões no `AndroidManifest.xml`:

| Permissão | Finalidade |
|---|---|
| `INTERNET` | Comunicação com o servidor MDM |
| `ACCESS_FINE_LOCATION` | Rastreamento GPS |
| `ACCESS_BACKGROUND_LOCATION` | Localização em background |
| `READ_PHONE_STATE` | Leitura de IMEI e número do telefone |
| `QUERY_ALL_PACKAGES` | Inventário de apps instalados |
| `RECEIVE_BOOT_COMPLETED` | Auto-iniciar após reinicialização |
| `FOREGROUND_SERVICE` | Serviço de localização em background |
| `BIND_DEVICE_ADMIN` | Bloqueio, wipe e políticas de senha |

---

## Fluxo de Comunicação

O diagrama abaixo descreve o fluxo de comunicação entre o app e o servidor:

```
┌─────────────────┐                    ┌─────────────────┐
│   MDM Agent     │                    │   MDM Console   │
│   (Android)     │                    │   (Servidor)    │
└────────┬────────┘                    └────────┬────────┘
         │                                      │
         │  POST /api/agent/enroll              │
         │ ──────────────────────────────────── >│  Registra dispositivo
         │< ──────────────────────────────────── │  Retorna token + deviceId
         │                                      │
         │  POST /api/agent/checkin (a cada 15m)│
         │ ──────────────────────────────────── >│  Atualiza status
         │< ──────────────────────────────────── │  Retorna comandos pendentes
         │                                      │
         │  POST /api/agent/command-result      │
         │ ──────────────────────────────────── >│  Reporta resultado
         │                                      │
         │  POST /api/agent/location            │
         │ ──────────────────────────────────── >│  Atualiza GPS
         │                                      │
```

### Endpoints da API do Agente

| Método | Endpoint | Descrição |
|---|---|---|
| `GET` | `/api/agent/ping` | Health check do servidor |
| `POST` | `/api/agent/enroll` | Registro do dispositivo |
| `POST` | `/api/agent/checkin` | Check-in periódico com dados do dispositivo |
| `POST` | `/api/agent/command-result` | Resultado da execução de um comando |
| `POST` | `/api/agent/location` | Atualização de localização GPS |

---

## Comandos Remotos Suportados

O app executa os seguintes comandos enviados pelo painel administrativo:

| Comando | Ação | Requer Device Admin |
|---|---|---|
| `lock` | Bloqueia a tela do dispositivo | Sim |
| `wipe` | Factory reset (apaga todos os dados) | Sim |
| `ring` | Toca alarme alto por 30 segundos | Não |
| `locate` | Ativa serviço de localização GPS | Não |
| `sync` | Força sincronização completa | Não |
| `show_message` | Exibe notificação com mensagem | Não |
| `update_inventory` | Atualiza lista de apps instalados | Não |
| `set_password_policy` | Define política de senha mínima | Sim |
| `disable_camera` | Ativa/desativa câmera do dispositivo | Sim |

---

## Tecnologias Utilizadas

| Tecnologia | Versão | Finalidade |
|---|---|---|
| Kotlin | 1.9.22 | Linguagem principal |
| Jetpack Compose | BOM 2024.01 | Interface do usuário |
| Material 3 | Latest | Design system |
| Retrofit | 2.9.0 | Comunicação HTTP |
| OkHttp | 4.12.0 | Cliente HTTP |
| WorkManager | 2.9.0 | Tarefas em background |
| DataStore | 1.0.0 | Persistência de preferências |
| Play Services Location | 21.1.0 | Serviços de localização |
| Hilt | 2.50 | Injeção de dependência |
| Coroutines | 1.7.3 | Programação assíncrona |

---

## Publicação na Play Store

Para publicar o app na Google Play Store:

1. Crie uma conta de desenvolvedor no [Google Play Console](https://play.google.com/console/) (taxa única de US$ 25).
2. Gere um keystore para assinar o APK de release.
3. Configure o keystore no `app/build.gradle.kts`.
4. Compile o APK/AAB de release.
5. Faça upload no Play Console e preencha as informações do app.

Para distribuição interna (sem Play Store), você pode instalar o APK diretamente nos dispositivos via sideload ou usando um sistema de distribuição corporativa (como Google Workspace MDM).

---

## Licença

Este projeto é proprietário e de uso interno. Todos os direitos reservados.
