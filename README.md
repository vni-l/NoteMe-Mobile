# NoteMe-Mobile

NoteMe-Mobile é um aplicativo Android de notas locais, escrito em Kotlin com Jetpack Compose. As notas ficam no dispositivo e podem ser exportadas como Markdown ou ZIP. Este repositório contém o código do aplicativo Android.

## Instalação

Baixe o APK na [página de releases do NoteMe](https://github.com/vni-l/NoteMe-Mobile/releases/latest). O aplicativo suporta Android 8.0 ou posterior. O APK disponibilizado é uma build de depuração assinada com a chave de desenvolvimento do projeto.

## Usar o app

Na primeira abertura, avance pela seta nas três telas sobre escrita, Biblioteca e arquivos. Na etapa final, escolha o nome e, se quiser, uma foto de perfil. As dicas sobre as ações da lista e a Biblioteca aparecem uma vez após o setup inicial. A dica do menu de ferramentas aparece ao focar o conteúdo da primeira nota criada.

- Crie uma **Nova página**. As alterações são salvas automaticamente e a tela inicial destaca a página mais recente.
- Deslize abaixo da busca ou toque nos indicadores para alternar entre **Recentes** e **Biblioteca**. Na Biblioteca, use **Nova pasta**, toque numa pasta para expandi-la e segure uma nota para movê-la. Ao excluir uma pasta, suas notas voltam à lista **Sem pasta**.
- Segure uma página na tela inicial para fixar, desafixar ou apagar. A exclusão pede confirmação. Com a busca em foco e o teclado aberto, use os filtros por nome ou conteúdo.
- Digite `/` no corpo da nota. **Formatação** inclui estilos Markdown e tarefas com caixas de seleção. **Anexo** inclui fotos e prévias de outras notas. O menu usa ícones ao lado dos nomes das ações.
- Ao escolher um estilo de texto no menu, o cursor já fica entre os marcadores. Para desfazer o estilo, apague um caractere da marcação. O texto permanece.
- Toque em uma prévia vinculada para ler o conteúdo em uma janela rolável. Dois toques dentro da prévia abrem a nota completa. Use **Voltar** para retomar a nota que continha o vínculo. Toque em uma foto dentro da nota para ampliá-la em um diálogo. Toque fora da imagem ou use **Voltar** para fechar. Segure uma foto ou vínculo para remover a referência.
- Use **Ajustes → Perfil → Editar nome, foto e cor de fundo** para personalizar a tela inicial. Os ajustes de tema ficam em **Aparência**, e a importação e a exportação ficam em **Arquivos**.

## Compilar

Use JDK 21 e Android SDK Platform 37 com Build-Tools 36.0.0. Configure `JAVA_HOME` e `ANDROID_HOME` para a instalação local. O projeto inclui o Gradle Wrapper 9.3.1 e usa Android Gradle Plugin 9.1.1. O primeiro build baixa as dependências. O aplicativo suporta Android 8.0 (API 26) ou posterior.

```sh
./gradlew testDebugUnitTest lintDebug packageUpdate
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

O APK versionado para atualização fica em `app/build/outputs/updates/NoteMe-<versão>.apk`.

No Windows, use `gradlew.bat`. A instalação via ADB requer um aparelho autorizado ou um emulador. Atualizar uma instalação existente exige a mesma chave de assinatura. Exporte as notas antes de desinstalar, pois o Android remove os dados privados do app.

## Arquivos e arquitetura

Cada nota é um arquivo UTF-8 em `filesDir/notes/<uuid>.md`, com o título no primeiro cabeçalho. A data de criação é guardada localmente em `.<uuid>.created`, em ISO 8601. Para notas que precedem esse registro, a data de modificação disponível é usada como aproximação e preservada ao salvar. A lista exibe a data abreviada no fuso do dispositivo. O editor usa um mapeamento entre o Markdown e o texto exibido para ocultar os delimitadores fora do trecho em edição. Fotos usam caminhos relativos em `attachments/` e vínculos internos apontam para o ID de outra nota. Sublinhado usa a extensão `<u>…</u>`.

A Biblioteca registra pastas e vínculos por ID no índice local versionado `filesDir/library.properties`, gravado atomicamente. A exportação ZIP inclui os arquivos Markdown e as imagens referenciadas. Se o ZIP tiver notas ilegíveis ou imagens ausentes, o app informa as quantidades antes de oferecer uma cópia parcial. Em caso de conflito de revisão, o editor permite salvar o rascunho como uma nova nota. A limpeza de fotos marca os JPEGs sem referência e aguarda pelo menos sete dias para conferir os Markdown e o rascunho novamente. A organização em pastas permanece no dispositivo. A exportação de uma página gera só o Markdown. A importação atual aceita Markdown avulso UTF-8 de até 4 MiB. O app roda offline e usa o seletor nativo do Android para ler e gravar arquivos escolhidos pelo usuário.

- `NoteMeMobileScreen` e `MarkdownField` implementam os fluxos e o editor Compose. `NotePreviews` renderiza tarefas, fotos e vínculos.
- `NotesViewModel` mantém o estado e coordena as operações locais. `NoteStore` grava atomicamente e verifica revisões. `DraftStore` protege edições pendentes entre salvamentos.
- `MarkdownEditing`, `MarkdownDisplay` e `NoteEmbeds` implementam os formatos usados no editor. O realce cobre o conjunto de comandos do app.
