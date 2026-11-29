# NoteMe Mobile

Seu espaço pessoal para escrever, organizar ideias e conectar notas no Android. O NoteMe guarda o conteúdo no aparelho, funciona offline e permite levar seus arquivos em Markdown e ZIP para outros aplicativos.

[Baixar o preview 0.13.1](https://github.com/vni-l/NoteMe-Mobile/releases/tag/v0.13.1) · [Ver versões e correções](https://github.com/vni-l/NoteMe-Mobile/releases)

## Beta, preview e versão oficial

| Canal | Exemplo | Identificação no GitHub |
| --- | --- | --- |
| Beta de teste | NoteMe 0.13.1, 0.13.2 e seguintes | Preview no título e Pre-release |
| Oficial estável | NoteMe 0.13, 0.14 e seguintes | Número com dois componentes |

O último número de uma versão com três componentes identifica a sequência de testes daquela série. Assim, 0.13.1 e 0.13.2 são betas da série 0.13. A versão oficial aprovada dessa série será 0.13. As versões históricas com final zero, como 0.13.0, também foram classificadas como preview.

Os APKs disponíveis até o momento pertencem ao canal de teste. Consulte [as versões publicadas](https://github.com/vni-l/NoteMe-Mobile/releases) para o APK e as correções de cada preview.

O nome exibido pelo Android e nos Ajustes acompanha essa numeração. O identificador do aplicativo é `com.local.notedesk.android`. O contador interno `versionCode` aumenta a cada atualização, inclusive ao promover uma beta para oficial. A 0.13.1 usa o contador 30. Atualizar exige o mesmo identificador, o mesmo certificado e um contador superior ao da versão instalada.

A [convenção completa](VERSOES.md) também descreve as pastas locais Beta-teste e Estável-oficial.

## Um editor que acompanha a escrita

Digite `/` para abrir o menu de ferramentas. Escolha **Formatação** para negrito, itálico, sublinhado, riscado, código em linha, títulos, citações, listas e tarefas. Em **Anexo**, adicione uma foto ou uma prévia de outra nota.

- **Comece a escrever dentro do estilo.** Ao escolher negrito, o editor insere os dois pares de asteriscos e posiciona o cursor entre eles. O estilo aparece enquanto você escreve.
- **Desfaça a formatação com uma exclusão.** Em `~~texto~~`, apagar um dos tis remove os quatro e conserva `texto`. A regra também cobre os delimitadores dos outros estilos reconhecidos e os prefixos de título, citação e lista.
- **Leia o texto formatado.** Os marcadores ficam ocultos fora do trecho ativo e reaparecem quando você volta a editá-lo.
- **Misture texto e anexos.** Fotos, tarefas e cartões de notas aparecem no corpo da página. Você pode continuar escrevendo abaixo deles.
- **Navegue entre ideias.** Toque num cartão para ler uma prévia rolável. Dois toques na prévia abrem a nota completa. Voltar retoma a página de origem.
- **Veja suas fotos.** Toque para ampliar em um diálogo e segure para remover a referência.
- **Acompanhe tarefas.** Marcar uma caixa risca sua descrição. A nota em destaque mostra até três tarefas pendentes.

A remoção automática de marcação atua sobre estilos reconhecidos e exclusões de um caractere com a composição do teclado encerrada. O editor realça o conjunto de formatos oferecido pelo menu.

## Organize e personalize

**Recentes** reúne as páginas pela última alteração. A nota mais recente recebe uma prévia maior, miniaturas de até três fotos e um contador para as demais. Segure uma nota para fixá-la no destaque ou apagá-la com confirmação.

Deslize abaixo da busca para abrir a **Biblioteca**. Crie pastas, expanda uma delas para consultar suas notas e segure uma página para movê-la. Excluir uma pasta devolve suas notas à lista Sem pasta. A busca permite filtrar por título ou conteúdo enquanto o campo está em edição.

No primeiro acesso, o app apresenta suas ferramentas e permite escolher nome, foto de perfil e fundo. Essas opções também ficam em **Ajustes → Perfil**. Os fundos Original, Sálvia, Areia, Névoa azul e Lavanda possuem variantes para os temas claro e escuro.

## Seus arquivos

O salvamento automático mantém um checkpoint de recuperação e grava cada página por substituição atômica, verificando a revisão antes de sobrescrever. Se houver conflito, o editor oferece salvar a edição como uma nova nota. O rodapé informa alterações pendentes, salvamento e falhas.

Cada nota tem um ID próprio. Títulos iguais podem coexistir, e mudar o título conserva a identidade da página e seus vínculos. Uma nota pode conter apenas título ou apenas corpo. Esvaziar os dois remove a página salva.

- **Exportar uma nota** gera Markdown UTF-8.
- **Exportar todas** gera um ZIP com os Markdown e suas imagens. Uma cópia parcial pede confirmação quando existem notas ilegíveis ou fotos ausentes.
- **Importar Markdown** aceita arquivos UTF-8 de até 4 MiB e cria uma nova nota.
- Para abrir fotos e vínculos em outro leitor, extraia o ZIP preservando os nomes dos arquivos e a pasta `attachments/`.

A organização da Biblioteca e as datas locais de criação ficam no dispositivo. A restauração de ZIP no Android está pendente. Sublinhado usa HTML, e tarefas e riscado dependem das extensões aceitas pelo leitor externo. Fotos removidas passam por uma carência de pelo menos sete dias e uma nova checagem de referências antes da limpeza.

## Instalar

Baixe o APK na página de releases e abra-o no Android. O app requer **Android 8.0 ou posterior**. As builds disponíveis são de depuração, assinadas com a chave de desenvolvimento usada nas atualizações anteriores.

Atualizar uma instalação exige o mesmo pacote e certificado. Exporte as notas antes de desinstalar, pois o Android remove os arquivos privados do aplicativo.

## Compilar e verificar

O projeto usa Kotlin, Jetpack Compose e Material 3. Prepare JDK 21, Android SDK Platform 37 e Build-Tools 36.0.0. Configure `JAVA_HOME` e `ANDROID_HOME`. O Gradle Wrapper 9.3.1 e o Android Gradle Plugin 9.1.1 estão definidos no projeto.

```sh
./gradlew testDebugUnitTest lintDebug packageUpdate
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

O APK de teste fica em `Beta-teste/NoteMe-<versão>.apk`. Versões oficiais usam a pasta `Estável-oficial`. Consulte [a convenção de versões](VERSOES.md) para a numeração e a organização dos arquivos. No Windows, use `gradlew.bat`. A primeira compilação baixa as dependências. A instalação via ADB requer um aparelho autorizado ou emulador.

## Estrutura do código

| Componente | Responsabilidade |
| --- | --- |
| `NoteMeMobileScreen`, `LibraryScreen`, `WorkspaceSetup`, `MobileSettings` | Telas, navegação, perfil e personalização |
| `MarkdownField`, `EditorTap`, `NotePreviews` | Teclado, seleção, comandos e blocos integrados |
| `MarkdownEditing`, `MarkdownDisplay`, `MarkdownPresentation` | Inserção e remoção dos estilos, mapeamento do cursor e apresentação |
| `EditorMarkdownParser`, `NoteEmbeds` | Análise incremental de estilos e identificação dos anexos e tarefas |
| `NotesViewModel` | Estado e coordenação das operações locais |
| `NoteStore`, `DraftStore`, `NoteLibrary` | Persistência das notas, recuperação e índice de pastas |
| `MarkdownTransfer`, `NoteArchive`, `AttachmentMaintenance` | Importação, exportação e limpeza de fotos sem referência |

Os Markdown ficam em `filesDir/notes/<uuid>.md`, com o título no primeiro cabeçalho. As datas ficam em arquivos auxiliares `.<uuid>.created`. Pastas e vínculos da Biblioteca ficam em `filesDir/library.properties`. Fotos usam caminhos relativos em `attachments/`.

Os testes unitários cobrem persistência, conflitos, recuperação, pastas, mapeamento de cursor, formatação e exportação, incluindo páginas acima de 100 mil caracteres. A fluidez do teclado e dos gestos exige avaliação em aparelho.
