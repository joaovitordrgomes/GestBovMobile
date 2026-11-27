# Relatório de testes — GestBov (Android)

## ✅ Atualização: correções aplicadas (27/11/2026)

| # | Problema | Correção | Verificado |
|---|---|---|---|
| 1 | Testes Espresso não compilavam | Reescritos: montam cada tela sozinha com dados falsos (sem login, servidor ou `sleep`) | 9/9 passam |
| 2 | Erro da base engolido no cadastro | A tela mostra "ficou salvo só no celular: a base recusou (…)" e não sai sozinha | teste de interface passa |
| 3 | Peso absurdo aceito | `toPesoOrNull`: só dígitos com até 2 casas, máximo 2.000 kg. A dose ganhou o `toDoseOrNull` (3 casas, até 10.000) | testes unitários e de interface |
| 4 | Datas no ano 1 aceitas | Datas antes de 1900 são recusadas | idem |
| 5 | Formatador de data com erro entre threads | Um `SimpleDateFormat` por chamada | 0 erros em 40 mil conversões |
| 6 | Token no backup do Google | `gestbov_sessao.xml` excluído das regras de backup (Android ≤ 11 e 12+) | — |
| 7 | Brinco sem limite | No máximo 20 dígitos (cadastro e edição) | teste de interface |
| 9 | Senha longa ignorada sem aviso | Mostra "A senha pode ter no máximo 72 caracteres." | no emulador |
| 10 | Loop infinito possível na sincronização | Limite de 500 páginas e remoção de duplicados | compila (cenário depende da API) |
| 10 | Botão preso em "Salvando…" sem sessão | O ViewModel sempre responde à tela | compila |
| 10 | Banco v1 fechava o app | Só o v1 é recriado (`fallbackToDestructiveMigrationFrom(1)`) | compila |
| 10 | "Sair" sem confirmação | Com dados pendentes, pergunta antes ("Sair mesmo assim" / "Cancelar") | no emulador |
| **novo** | **Botões do cadastro escondidos atrás do teclado** (Android ≤ 10) | `windowSoftInputMode="adjustResize"` no manifesto | no emulador (prints 11 → 12) |

**Não alterado, de propósito:**
- `1001` × `01001` (item 8): depende de como a fazenda numera os brincos.
- Criptografia do token: precisaria de uma dependência nova (`security-crypto`). Por enquanto ele só saiu do backup.
- Lentidão da busca com 10 mil animais: fica como melhoria de desempenho futura.

**Resultado final:** 34 testes unitários e 31 instrumentados, todos passando.

---

**Data:** 27/11/2026 · **Aparelho:** emulador Pixel 3a, Android 9 (API 28) · **Build:** debug, árvore de trabalho atual (com as alterações ainda não commitadas)

## Resumo

| Bloco | Executados | Passaram | Falharam |
|---|---|---|---|
| Testes unitários (já existiam) | 8 | 8 | 0 |
| Testes unitários novos (peso, datas, concorrência) | 23 | 16 | **7** |
| Testes de interface novos (Compose, com carga pesada) | 16 | 11 | **5** |
| Testes de banco offline (`OfflineSuperlotacaoTest`, já existiam) | 5 | 5 | 0 |
| Ponta a ponta no emulador (cadastro offline, rotação, morte do processo) | 4 cenários | 4 | 0 |
| Monkey test (eventos aleatórios) | 23.000 eventos | sem crash, sem ANR | — |

**Conclusão:** o app é **estável**. Em 23 mil toques aleatórios, 20 rotações e com o processo sendo morto, ele não travou nem fechou, e não perdeu dados. Os problemas encontrados estão na **validação dos campos** (aceita valores absurdos), em **um erro que nunca aparece para o usuário** e em **segurança do token**. Também há 3 arquivos de teste que não compilam.

Nenhum dado foi gravado no servidor de produção (`trackbov-backend.onrender.com`). As telas foram testadas sozinhas, com dados falsos, e o app real rodou com uma sessão falsa e sem internet. Veja a observação no fim.

---

## Problemas encontrados (do mais grave ao menos grave)

### 1. 🔴 Os testes Espresso novos não compilam e quebram toda a suíte instrumentada
`AnimaisScreenEspressoTest.kt`, `LoginScreenEspressoTest.kt` e `TelaInicialEspressoTest.kt` (ainda não commitados) importam `androidx.ext.junit.runners.ActivityScenarioRule`, que não existe. O certo é `androidx.test.ext.junit.rules.ActivityScenarioRule`. Também falta importar `AndroidJUnit4` e `assertIsDisplayed`. Por causa disso, **nenhum** teste instrumentado roda, nem mesmo o `OfflineSuperlotacaoTest`, que está correto.
Corrigir os imports não basta:
- cada classe cria **duas** regras de Activity (`ActivityScenarioRule` + `createAndroidComposeRule`), o que abre a tela duas vezes;
- `TelaInicialEspressoTest` e `AnimaisScreenEspressoTest` supõem que já existe um usuário logado e dependem do servidor real;
- os `Thread.sleep(2500)` deixam os testes lentos e instáveis.

Para rodar a suíte, tirei os 3 arquivos temporariamente. Eles foram devolvidos sem alteração.

### 2. 🔴 Erro de validação da base é engolido no cadastro
`GestBovViewModel.cadastrarAnimais` preenche `ResultadoCadastro.erro` quando a base recusa o animal (HTTP 4xx que não é 409). Só que `CadastroAnimaisScreen.salvar()` **nunca lê** `resultado.erro`. O usuário vê "Brinco X cadastrado!" (o animal fica salvo só no aparelho) e não fica sabendo que a base recusou.
*Teste:* `cadastro_erroDaBase_apareceParaOUsuario`: a mensagem da base não aparece na tela.

### 3. 🟠 Peso de entrada aceita valores absurdos
`String.toPesoOrNull()` (`ui/Componentes.kt:88`) só exige `> 0`. Estes valores passaram pela tela de cadastro:

| Digitado | Vira |
|---|---|
| `Infinity` | ∞ kg |
| `1e308` | 1×10³⁰⁸ kg |
| `0x1p8` | 256 kg (número hexadecimal do Java) |
| `99999999` | 99.999.999 kg |

`abc`, `-5`, `0`, `NaN` e `12kg` foram recusados corretamente. O teclado numérico dificulta digitar letras, mas colar o texto funciona. **Sugestão:** aceitar só `^\d{1,4}([.,]\d{1,2})?$` e um limite realista (por exemplo, até 2.000 kg).

### 4. 🟠 Datas absurdas são aceitas
`String.toDataOrNull()` aceita `01/01/0001` e `01/01/1800`. A data de entrada só recusa datas no futuro. Para nascimento e entrada, vale aceitar só a partir de, por exemplo, 1990.

### 5. 🟠 Formatador de data não é seguro entre threads
`FORMATO_DATA` (`ui/Componentes.kt:93`) é um `SimpleDateFormat` global. Com 8 threads convertendo datas ao mesmo tempo, **24 de 40.000 conversões saíram erradas**. Hoje quase tudo roda na thread principal, então o risco é baixo. Basta usar `java.time.LocalDate`/`DateTimeFormatter` (que é seguro) ou criar um formatador por chamada.

### 6. 🟠 Token salvo sem criptografia e incluído no backup
`SessionStore` grava o JWT em `SharedPreferences` comum, como o próprio comentário do código avisa. Além disso, o manifesto tem `allowBackup="true"` e as regras `backup_rules.xml`/`data_extraction_rules.xml` estão todas comentadas. Isso faz o token e o banco irem para o backup do Google. **Sugestão:** excluir `sharedpref/gestbov_sessao.xml` do backup e usar EncryptedSharedPreferences.

### 7. 🟡 Brinco sem limite de tamanho
O campo de brinco aceitou **5.000 dígitos** e liberou o botão Cadastrar. Ele filtra só dígitos (bom), mas não limita o comprimento.

### 8. 🟡 `1001` e `01001` são considerados brincos diferentes
A checagem de duplicado compara o texto. Com zero à esquerda, o app deixa cadastrar um "novo" animal. Se na fazenda esses brincos são o mesmo animal, vale normalizar. Se são brincos diferentes, está correto.

### 9. 🟡 Senha longa colada é ignorada sem aviso
O campo de senha descarta toda a edição quando ela passa de 72 bytes (`MainActivity.kt:576`). Ao colar uma senha grande, o campo simplesmente não muda e nada explica o motivo. Vale mostrar "máximo de 72 caracteres".

### 10. 🟡 Outros riscos vistos na leitura do código (não reproduzidos)
- **Possível loop infinito na sincronização:** `buscarTodosAnimais()` só para quando uma página vem vazia ou quando atinge `total`. Se a API ignorar `page` e não mandar `total`, o laço nunca termina. Um limite de páginas resolve (`buscarMovimentacoes` já tem um).
- **Botão travado em "Salvando…":** `cadastrarAnimais` sai com `return` sem chamar `onResultado` quando não há sessão. A tela de cadastro fica esperando para sempre.
- **Banco v1 sem migração:** a alteração atual removeu `fallbackToDestructiveMigration`, e não existe `MIGRATION_1_2`. Um aparelho que ainda tenha o banco na versão 1 fecha o app ao abrir. É pouco provável, mas é um crash garantido.
- **"Sair" sem confirmação:** basta um toque, mesmo com dados aguardando envio. Os dados **não se perdem** (confirmei: voltaram ao logar de novo), mas o aviso tranquilizaria o usuário.

---

## Desempenho medido

| Cenário | Resultado |
|---|---|
| Abrir a lista com **10.000 animais** | ~0,5 s ✅ |
| Buscar um brinco entre 10.000 | ~0,5 s ✅ |
| Digitar na busca com 10.000 animais | **~90–100 ms por tecla** ⚠️ (o filtro roda na thread principal; num celular simples o atraso vai ser perceptível) |
| Abrir o histórico com **20.000 eventos** | ~0,2 s ✅ |
| 30 trocas de filtro no histórico (20 mil eventos) | ~7 s (~250 ms por troca) ⚠️ |
| Cadastrar 100 animais seguidos ("Salvar e cadastrar outro") | ~0,6 s por animal ✅ |
| Fila offline: 10.000 aplicações / 5.000 animais no banco | 8,3 s / 2,5 s ✅ |
| Abertura a frio do app | 2,7–3,4 s (o splash força 1,8 s mínimo) |
| Travadas durante o monkey | 8 vezes o app pulou 30–70 quadros (0,5–1,2 s) ⚠️ |

## O que funcionou bem ✅
- Botão Entrar desabilitado com campos vazios ou só espaços, e bloqueado durante o carregamento.
- O e-mail chega sem espaços. Senha com emoji, acento e `' OR 1=1;--` chega intacta.
- **10 cliques rápidos em Cadastrar geram 1 só envio.**
- Duplicado bloqueado com espaços ou hífen (`  1001  ` e `10-01` viram `1001`), inclusive para brincos cadastrados na mesma sessão.
- Busca com `%`, `_`, `'`, `\`, `(*[`, emoji e 2.000 caracteres: nenhum crash.
- Validação de datas impossíveis (31/02, 29/02/2025, 00/01, formato errado): recusadas.
- **Offline real:** 15 animais cadastrados pela interface sem internet, faixa "15 animais aguardando envio" correta.
- **20 rotações** com o formulário pela metade: nada se perdeu.
- **Processo morto pelo sistema** em segundo plano: ao voltar, o formulário estava preenchido.
- **Token recusado (401):** o app volta para o login com "Sua sessão expirou" e mantém os dados offline.
- Fila offline: ordem preservada, 8 gravações em paralelo sem perder registro, fazendas não se misturam.

---

## Como reproduzir

Os testes novos ficaram no projeto:
- `app/src/test/java/br/com/alura/gestbov/ParsersEstresseTest.kt` (JVM, roda em segundos)
- `app/src/androidTest/java/br/com/alura/gestbov/EstresseInterfaceTest.kt` (precisa de emulador; os tempos saem no logcat com a tag `EstresseUI`)

```powershell
.\gradlew testDebugUnitTest
```
```powershell
.\gradlew connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=br.com.alura.gestbov.EstresseInterfaceTest"
```
(o segundo comando só compila depois que os 3 testes Espresso do item 1 forem corrigidos ou retirados)

Os testes que estão falhando apontam bugs reais. Eles foram escritos para passar quando a correção entrar.

Capturas de tela do teste ponta a ponta estão em `relatorio-testes/screens/`.

## Observação sobre o servidor
Durante o monkey test, os toques aleatórios abriram a barra de notificações e **religaram os dados móveis do emulador**. Com a rede de volta, o app tentou sincronizar usando a sessão falsa de teste, e o servidor de produção respondeu **401** às requisições de leitura. Pelo código, o 401 acontece já na primeira chamada (`GET /animais`), antes de qualquer envio. Por isso **nenhum dado foi criado nem alterado na base**. No fim, o app foi desinstalado do emulador e o Wi-Fi e os dados móveis foram religados.
