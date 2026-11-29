# NoteMe para Android

NoteMe é um aplicativo Android de notas locais, escrito em Kotlin com Jetpack Compose. As notas ficam no dispositivo e podem ser exportadas como Markdown ou ZIP. Este repositório contém o código do aplicativo Android.

## Usar o app

- Crie uma **Nova página**. As alterações são salvas automaticamente e a tela inicial destaca a página mais recente.
- Segure uma página na tela inicial para fixar, desafixar ou apagar. A exclusão pede confirmação. A busca permite filtrar por nome ou conteúdo.
- Digite `/` no corpo da nota. **Formatação** inclui estilos Markdown e tarefas com caixas de seleção. **Anexo** inclui fotos e prévias de outras notas.
- Toque em uma prévia vinculada para ler o conteúdo em uma janela rolável. Dois toques dentro da prévia abrem a nota completa. Segure uma foto ou vínculo para remover a referência.
- Use **Ajustes → Nome e foto do espaço** para personalizar a tela inicial. Em **Ajustes** também é possível mudar o tema, importar Markdown avulso e exportar as páginas.

## Compilar

Use JDK 21 e Android SDK Platform 37 com Build-Tools 36.0.0. Configure `JAVA_HOME` e `ANDROID_HOME` para a instalação local. O projeto inclui o Gradle Wrapper 9.3.1 e usa Android Gradle Plugin 9.1.1. O primeiro build baixa as dependências. O aplicativo suporta Android 8.0 (API 26) ou posterior.

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

No Windows, use `gradlew.bat`. A instalação via ADB requer um aparelho autorizado ou um emulador. Atualizar uma instalação existente exige a mesma chave de assinatura. Exporte as notas antes de desinstalar, pois o Android remove os dados privados do app.

## Arquivos e arquitetura

Cada nota é um arquivo UTF-8 em `filesDir/notes/<uuid>.md`, com o título no primeiro cabeçalho. O editor usa um mapeamento entre o Markdown e o texto exibido para ocultar os delimitadores fora do trecho em edição. Fotos usam caminhos relativos em `attachments/` e vínculos internos apontam para o ID de outra nota. Sublinhado usa a extensão `<u>…</u>`.

A exportação ZIP inclui os arquivos Markdown e as imagens referenciadas. A exportação de uma página gera só o Markdown. A importação atual aceita Markdown avulso UTF-8 de até 4 MiB. O app roda offline e usa o seletor nativo do Android para ler e gravar arquivos escolhidos pelo usuário.

- `NoteDeskScreen` e `MarkdownField` implementam os fluxos e o editor Compose. `NotePreviews` renderiza tarefas, fotos e vínculos.
- `NotesViewModel` mantém o estado e coordena as operações locais. `NoteStore` grava atomicamente e verifica revisões. `DraftStore` protege edições pendentes entre salvamentos.
- `MarkdownEditing`, `MarkdownDisplay` e `NoteEmbeds` implementam os formatos usados no editor. O realce cobre o conjunto de comandos do app.
