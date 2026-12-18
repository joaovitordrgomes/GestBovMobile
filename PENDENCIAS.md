# Pendências do app

Problemas achados ao planejar a foto na pesagem (18/12/2026). **Não foram corrigidos** na
`feat/foto-pesagem`: corrigir depois, em branch separada.

## 1. Data da pesagem é a de "Finalizar", não a de pesar

- **Onde:** `GestBovViewModel.registrarPesagem` (`dataMillis = System.currentTimeMillis()`).
- **O que acontece:** a lista só é gravada em "Finalizar e salvar". Sessão recuperada e finalizada no
  dia seguinte sobe com a data errada, e isso afeta o ganho por dia.
- **Ideia:** guardar o momento em `PesagemFeita` (hoje só tem a hora, em texto) e passar para
  `registrarPesagem`.

## 2. Backup dos pendentes pode não abrir em outra versão do app (a confirmar)

- **Onde:** `BackupPendentes` e `app/proguard-rules.pro`.
- **O que acontece:** o backup é um JSON feito pelo Gson com os nomes dos campos. No app publicado o R8
  embaralha esses nomes, e as regras só protegem `api.**` e `data.SessaoSalva`. Um backup gravado numa
  versão pode não ser lido por outra. O rascunho da sessão de pesagem (`PesagemFeita`, em
  `PesagemScreen.kt`) também é JSON do Gson e pode ter o mesmo problema ao atualizar o app.
- **Como confirmar:** gerar um backup no app publicado e olhar os nomes dos campos no arquivo.
- **Ideia:** `-keep` nessas classes, ou `@SerializedName` nos campos. Backup antigo, já embaralhado,
  não volta a abrir só com isso.

## 3. Aviso ao sair da pesagem diz que tudo será perdido, mas não é

- **Onde:** `PesagemScreen`, diálogo "Há pesagens sem salvar".
- **O que acontece:** o texto diz que as pesagens "serão perdidas", mas a sessão fica no banco e volta
  ao reabrir a tela.
- **Ideia:** trocar o texto, ou apagar a sessão ao escolher "Sair assim mesmo".

## 4. Sair da conta não apaga a lista de pesagem em andamento

- **Onde:** `GestBovViewModel.apagarDadosLocais` (não chama `sessaoPesagemDao().limpar()`).
- **O que acontece:** a lista não finalizada continua no celular depois de sair e aparece para o
  próximo login, com animais que podem não ser daquela fazenda.
- **Ideia:** limpar a sessão junto com as outras tabelas (e avisar antes, porque essas pesagens não
  entram na conta do "Dados ainda não enviados").
