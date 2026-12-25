# Agenda Técnica — Projeto Android (APK)

Modo selecionado: **Online (atualização automática)**
Versão inicial: **v2.1.0 (build 3)**
Pacote Android: `br.com.agendatecnica.app`

Este pacote abre em **tela cheia nativa (sem barra do navegador)** apontando para https://ais-pre-vsmv2jagswqr43qparm2oy-411006051149.us-west2.run.app, com **login Google nativo do Android em 1 toque** (`play-services-auth`), upload de arquivos, backup JSON nativo e atualizações automáticas pelo botão dentro do app. Para ativar o login Google nativo, cadastre o app Android (`br.com.agendatecnica.app`) com o **SHA-1** da sua chave fixa no Console do Firebase.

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
