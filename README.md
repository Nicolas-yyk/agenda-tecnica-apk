# Agenda Técnica — Projeto Android (APK)

Modo selecionado: **Online (atualização automática)**
Versão inicial: **v2.1.0 (build 2)**
Pacote Android: `br.com.agendatecnica.app`

Este pacote abre em **tela cheia nativa (sem barra do navegador)** apontando para https://ais-pre-vsmv2jagswqr43qparm2oy-411006051149.us-west2.run.app, com upload de arquivos, backup JSON nativo, tela de sem conexão e atualizações automáticas pelo botão dentro do app.

## Chave fixa de assinatura (para atualizar o APK por cima sem desinstalar)
No **Termux**, execute uma única vez:
```bash
pkg install openssl-tool -y
openssl req -x509 -newkey rsa:2048 -keyout key.pem -out cert.pem -days 10000 -nodes -subj "/CN=Agenda Tecnica"
openssl pkcs12 -export -in cert.pem -inkey key.pem -out agenda-tecnica-release.jks -name agenda-tecnica
base64 -w 0 agenda-tecnica-release.jks > agenda-tecnica-base64.txt
```
Depois, no repositório do GitHub, vá em **Settings > Secrets and variables > Actions > New repository secret** e crie os 4 secrets abaixo:
- `KEYSTORE_BASE64`: conteúdo completo do arquivo `agenda-tecnica-base64.txt`
- `KEYSTORE_PASSWORD`: senha definida para o arquivo `.jks`
- `KEY_ALIAS`: `agenda-tecnica`
- `KEY_PASSWORD`: senha da chave (pode ser igual à do `.jks`)

> **Importante:** Nunca suba o arquivo `.jks` nem o `.txt` para o repositório público. Guarde ambos em um backup privado seguro.

## Opção 1: Gerar e publicar o .apk automaticamente em Releases (GitHub Actions)
1. Crie um repositório no GitHub e envie todos os arquivos deste ZIP.
2. (Recomendado) Configure os 4 secrets acima para gerar o `app-release.apk` assinado com sua chave fixa.
3. Abra a aba **Actions** do repositório e aguarde o workflow **Gerar APK Android** ficar verde.
4. O arquivo `AgendaTecnica-latest.apk` é publicado **automaticamente na aba Releases** (link direto para baixar e instalar por cima, sem precisar descompactar Artifacts).

## Opção 2: Gerar o .apk no Android Studio
1. Abra esta pasta no **Android Studio**.
2. Aguarde a sincronização do Gradle.
3. Clique em **Build > Build Bundle(s) / APK(s) > Build APK(s)** (ou **Generate Signed Bundle / APK** usando seu `.jks`).
