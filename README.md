# Agenda Técnica — Projeto Android (APK)

Modo selecionado: **Online (atualização automática)**
Versão inicial: **v2.1.0 (build 2)**
Pacote Android: `br.com.agendatecnica.app`

Este pacote usa **Chrome Custom Tabs / Trusted Web Activity (TWA)** apontando para https://ais-pre-vsmv2jagswqr43qparm2oy-411006051149.us-west2.run.app. Assim o **login com o Google funciona com 1 toque** usando a sessão real do Chrome, além de notificações, PWA e atualizações automáticas pelo botão dentro do app. Para esconder completamente a barra superior do Chrome (modo tela cheia TWA), copie a linha `SHA256:` exibida no log do GitHub Actions e configure as variáveis `ANDROID_SHA256_FINGERPRINTS` e `ANDROID_PACKAGE_ID` no servidor (servido automaticamente em `/.well-known/assetlinks.json`).

## Chave fixa de assinatura (para atualizar o APK por cima sem desinstalar)
No **Termux**, execute uma única vez:
```bash
pkg install openjdk-21 -y
keytool -genkey -v -keystore agenda-tecnica-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias agenda-tecnica
base64 -w 0 agenda-tecnica-release.jks > agenda-tecnica-base64.txt
```
Depois, no repositório do GitHub, vá em **Settings > Secrets and variables > Actions > New repository secret** e crie os 4 secrets abaixo:
- `KEYSTORE_BASE64`: conteúdo completo do arquivo `agenda-tecnica-base64.txt`
- `KEYSTORE_PASSWORD`: senha definida para o arquivo `.jks`
- `KEY_ALIAS`: `agenda-tecnica`
- `KEY_PASSWORD`: senha da chave (pode ser igual à do `.jks`)

> **Importante:** Nunca suba o arquivo `.jks` nem o `.txt` para o repositório público. Guarde ambos em um backup privado seguro.

## Opção 1: Gerar o .apk na nuvem (GitHub Actions — sem instalar nada no PC)
1. Crie um repositório no GitHub e envie todos os arquivos deste ZIP.
2. (Opcional recomendado) Configure os 4 secrets acima para gerar o `app-release.apk` assinado com sua chave fixa.
3. Abra a aba **Actions** do repositório.
4. Execute o workflow **Gerar APK Android** (ou aguarde o término automático após o envio).
5. Baixe o artefato **agenda-tecnica-apk-release** (ou **agenda-tecnica-apk-debug** se ainda não configurou os secrets).
6. Envie o `.apk` para o celular Android e toque para instalar.

## Opção 2: Gerar o .apk no Android Studio
1. Abra esta pasta no **Android Studio**.
2. Aguarde a sincronização do Gradle.
3. Clique em **Build > Build Bundle(s) / APK(s) > Build APK(s)** (ou **Generate Signed Bundle / APK** usando seu `.jks`).
