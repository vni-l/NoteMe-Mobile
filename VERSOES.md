# Versões e distribuição do Vibrancy

## Numeração

| Canal | Nome apresentado | Próximas versões | Pasta local |
| --- | --- | --- | --- |
| Beta de teste | Vibrancy 0.13.8 | 0.13.9 e seguintes | Beta-teste |
| Oficial estável | Vibrancy 0.13 | 0.14, 0.15 e seguintes | Estável-oficial |

O terceiro componente numérico identifica uma build de teste. As betas históricas com terceiro componente zero, como 0.12.0 e 0.13.0, também pertencem ao canal de teste. A sequência de testes da série 0.13 passa a usar 0.13.1 para a antiga 0.13-beta.

A versão oficial pode promover o mesmo conjunto de funcionalidades aprovado na beta. O número com dois componentes identifica essa promoção. A decisão de publicar uma versão oficial cabe ao responsável pelo projeto.

## APKs locais

Todos os APKs disponíveis quando esta organização foi criada foram classificados como testes. Os arquivos históricos de três componentes conservaram seu nome e seus bytes e foram movidos para Beta-teste. O inventário nessa pasta registra os caminhos anteriores, os destinos e seus SHA-256.

A antiga 0.13-beta foi recompilada como 0.13.1 para que o nome do arquivo, os metadados Android e os Ajustes mostrem a mesma versão. O pacote e o certificado de atualização são os mesmos. O original foi preservado em Beta-teste/Histórico/NoteMe-0.13.1.apk. Esse original conserva a versão interna 0.13-beta e serve como referência histórica. A build para instalar está diretamente em Beta-teste/NoteMe-0.13.1.apk.

As cópias idênticas encontradas durante a organização foram consolidadas após verificar seu SHA-256. Cada caminho original consta no inventário.

## Gerar uma build

Defina versionName e versionCode em app/build.gradle.kts e execute o comando abaixo.

```sh
./gradlew testDebugUnitTest lintDebug packageUpdate
```

A tarefa packageUpdate valida o formato numérico e seleciona a pasta pelo número de componentes. Exemplos de saída são Beta-teste/Vibrancy-0.13.6.apk e Estável-oficial/Vibrancy-0.13.apk. Os APKs anteriores à troca de nome conservam o prefixo NoteMe. O APK intermediário do Gradle continua sendo gerado em app/build/outputs/apk/debug/app-debug.apk.

versionCode é um contador interno do Android e deve aumentar a cada atualização entregue, inclusive ao promover uma beta para oficial. Ele é independente do nome exibido. A beta 0.13.1 usa versionCode 30.

Alterar somente o nome do arquivo conserva a versão mostrada pelo Android. Para alinhar os Ajustes e os metadados ao novo número, é necessário recompilar e assinar. A numeração oficial também exige avaliar a assinatura e a configuração de distribuição. A tarefa atual gera a build de depuração do projeto.

## GitHub

As releases beta usam o identificador Pre-release do GitHub e Preview no título, por exemplo NoteMe 0.13.1 — Preview. A tag acompanha o número, como v0.13.1. As versões históricas 0.12.1 e 0.13.0 também são previews, preservando suas tags e seus arquivos publicados.

Versões oficiais usam dois componentes, como Vibrancy 0.13 e tag v0.13. A promoção é feita após aprovação. Os links de download dos previews apontam para a tag correspondente ou para a lista de releases.

O identificador Android do aplicativo é com.local.notedesk.android. Esse identificador, o certificado e o versionCode permitem atualizar uma instalação. A classificação Preview no GitHub apresenta o canal ao público.
