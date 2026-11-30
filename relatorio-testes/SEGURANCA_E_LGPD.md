# Segurança e LGPD — GestBov

**Data:** 27/11/2026 · **Escopo testado:** app Android (código e celular), API em produção `trackbov-backend.onrender.com` (**somente testes passivos**: requisições normais, sem ataque)

**Legenda:**
- ✅ testado e OK
- ⚠️ testado, com problema
- ❌ não existe
- 🔒 depende do código do backend ou de autorização para testes ativos (ver o fim do documento)

> O código do backend não está neste computador e nenhum ataque foi feito contra produção. Os itens 🔒 têm o plano de teste pronto. Os itens de LGPD não são aconselhamento jurídico: valide com um advogado.

## Testes de segurança do app (padrão OWASP MASVS)

> **Escopo definido: o app.** Os itens marcados 🔒 abaixo dependem do servidor e ficam como **responsabilidade do backend**. A lista de testes para o time do backend está no fim deste documento.

Testes feitos no emulador (Android 9) com sessão falsa e sem internet. Nenhuma requisição de ataque foi para o servidor.

| Teste | Como foi feito | Resultado |
|---|---|---|
| **APK de release** | Gerei o APK de release e li o manifesto e o código compilado | ✅ Não depurável.<br>✅ HTTP sem TLS bloqueado.<br>✅ Sem chaves nem senhas embutidas; o único endereço é o da API. |
| **Telas expostas a outros apps** | Abri as telas exportadas pelo `adb` como se fosse outro app | ⚠️ **Biblioteca de teste dentro do app de produção.** `implementation(libs.androidx.junit)` (`app/build.gradle.kts:55`) coloca 3 telas de teste **exportadas** (`InstrumentationActivityInvoker$BootstrapActivity`, `EmptyActivity`, `EmptyFloatingActivity`) e a permissão `REORDER_TASKS` no APK publicado. Consegui abrir a `EmptyActivity` de fora. A `BootstrapActivity` foi feita para abrir outra tela recebida por parâmetro, o padrão que o Google Play chama de *Intent Redirection*. **Correção:** trocar por `androidTestImplementation` (que já existe na linha 58). |
| **Intents maliciosos na tela principal** | `javascript:`, `file://` apontando para o token, `content://`, texto com `<script>`, extras com SQL e `logado=true` | ✅ Nenhum crash. Tudo ignorado e o login não foi pulado. |
| **Backup via USB (sem root)** | `adb backup` com o celular desbloqueado e extração do arquivo | ✅ **O token não sai no backup** (correção anterior confirmada).<br>⚠️ **O banco inteiro sai sem senha**: animais, histórico, fornecedores e fila offline. **Correção:** `allowBackup="false"`, ou excluir `gestbov.db` do backup (a base já é a fonte dos dados). |
| **Token adulterado salvo no aparelho** | 6 variações gravadas direto no arquivo de sessão | ✅ Vencido, com 2 partes ou lixo: o app volta ao login e apaga o token.<br>⚠️ **Token sem `exp` ou com conteúdo ilegível é aceito como sessão válida**, embora o comentário em `SessionStore.kt` diga o contrário. O risco é baixo (o servidor recusa ao ficar online), mas o app abre offline. **Correção:** tratar `exp == null` como expirado. |
| **Logout** | Saí com 1 animal pendente e li os arquivos do app | ✅ O token é apagado.<br>⚠️ **O banco da fazenda continua no celular** (animais, histórico, fila). |
| **Troca de usuário no mesmo celular** | Entrei com um usuário de outra fazenda | ✅ Ele vê 0 animais e nada da fila da fazenda anterior: o isolamento por fazenda funciona. |
| **Interceptação de rede** | Configuração de rede do APK de release | ✅ Só confia nos certificados do sistema; um certificado instalado pelo usuário (truque comum de interceptação) não é aceito.<br>ℹ️ Sem *pinning*: opcional. |
| **Ofuscação** | Nomes de classe no APK | ⚠️ `isMinifyEnabled = false`: as 115 classes do app ficam legíveis e os logs vão para produção. Ativar R8 (precisa de regras para os modelos do Gson). |
| **Senha em `toString`** | Texto do código compilado | ⚠️ `LoginRequest` é `data class`: se algum dia for logado, imprime `password=...`. Sobrescrever o `toString`. |
| **Dependências** | 130 bibliotecas consultadas na OSV.dev | ✅ 0 vulnerabilidades conhecidas. |

### ✅ Correções aplicadas no app (27/11/2026)

| # | Correção | Como foi verificada |
|---|---|---|
| 1 | Biblioteca de teste fora da produção (`implementation(libs.androidx.junit)` removido) | APK de release sem as 3 telas de teste e sem `REORDER_TASKS`; só `MainActivity` exportada |
| 2 | Banco excluído do backup (`backup_rules.xml` e `data_extraction_rules.xml`) | Regras revisadas (o token já estava fora) |
| 3 | **Logout apaga os dados da fazenda** (animais, histórico, fornecedores, fila e caches) depois de cancelar a sincronização em andamento. Com registros não enviados, o aviso diz que eles **serão perdidos** e sugere esperar o envio | `logout_apagaDadosDaFazenda_eSincronizacaoNaoRegrava`: logout no meio de uma sincronização lenta, com 300 animais e 1 pendente; nada volta depois |
| 4 | **Token e dados do usuário cifrados** (AES-256-GCM, chave no Android Keystore). Sessões antigas em texto puro são migradas; conteúdo adulterado é descartado | `SessaoSeguraTest`: o token e o e-mail não aparecem no disco, migração, adulteração |
| 5 | **Token sem `exp`** (ou com `exp` ilegível) é tratado como expirado | 6 variações de token inválido. Conferi que os tokens reais do servidor têm `exp` |
| 6 | Minimização: telefone e foto não são mais guardados no aparelho | `telefoneEFotoNaoSaoGuardados` |
| 7 | **R8 ligado no release**: código ofuscado, logs de depuração removidos, APK de **13 MB → 2,9 MB**, abertura em ~0,8 s | Release instalado no emulador: login errado respondeu "E-mail ou senha incorretos." sem erro de classe |
| 8 | `LoginRequest.toString()` não mostra mais a senha | — |
| 9 | "Excluir animal" escondido para operador, veterinário e pecuarista (admin, gerente e cargo desconhecido continuam vendo) | — |

**Resultado:** 37 testes unitários e 47 instrumentados passando (emulador Android 9).

### ✅ Release testado no celular real com a conta em uso (27/11/2026)
Galaxy A14, Android 15, build de **release com R8**, instalado por cima da versão anterior. **Somente leitura**: nada foi cadastrado, editado, aplicado ou excluído na conta.

| Etapa | Resultado |
|---|---|
| Atualização | ✅ A sessão antiga, em texto puro, foi **migrada para o formato cifrado** e o app abriu já logado. Mostra que Keystore, Gson e a migração funcionam com o R8 |
| Tela inicial | ✅ Resumo vindo do servidor (3 animais, 1 em carência, pesagem de hoje). Abertura em 1,6 s |
| Lista de animais | ✅ Indicadores, filtros (sexo, categoria, pasto, carência, lote) e tabela |
| Ficha | ✅ Dados do servidor (fornecedor, RFID, pesos, origem) e histórico sanitário |
| Edição | ✅ Abre e fecha sem salvar; "Excluir animal" visível para o cargo da conta |
| Manejo sanitário | ✅ Estoque carregado do servidor (produto, saldo, carência) |
| Histórico | ✅ 10 registros do servidor, com o autor de cada um; os 4 filtros funcionam |
| Erros | ✅ Nenhum crash, travamento ou erro de classe renomeada pelo R8 durante toda a sessão |

Prints em `screens/release-celular/`.

**Ainda pendente no app:**
- Telas de **Política de privacidade**, **Termos de uso** e **Excluir minha conta**. Dependem dos textos (jurídico) e de uma rota no backend para excluir a conta.
### ✅ Ações que gravam, no release, com o animal de teste 9999 (autorizado pelo dono da conta)

| Ação | Resultado |
|---|---|
| Cadastrar o 9999 (só o brinco) | ✅ Subiu para o servidor na hora (sem aviso de pendência; a ficha buscou o histórico dele lá) |
| Editar (nome TESTE-SEG, raça, categoria, lote WPT) | ✅ Salvo no servidor. ⚠️ **Bug: a edição exige raça, categoria e lote, mas o cadastro não.** Um animal cadastrado só com o brinco fica com "Salvar alterações" apagado, sem explicação na tela |
| Aplicar medicamento (Trembolona, **0,001 ml**) | ✅ Registrado; o servidor calculou a carência (até 07/03/2027) e ela apareceu na ficha |
| Excluir o 9999 | ✅ Confirmação clara. Depois de fechar e reabrir o app, o rebanho veio do servidor sem o 9999 (3 animais, 1 em carência, como antes) |
| Sair | ✅ Volta ao login e continua deslogado depois de reaberto. Os arquivos do app não são acessíveis pelo cabo no release (`Permission denied`) |

**Efeitos que ficaram na conta real:** o estoque de Trembolona baixou **0,001 ml**, e o histórico da fazenda pode manter registros do 9999 (entrada, aplicação, saída), conforme a base guarda movimentações de animais excluídos. Nenhum outro dado foi alterado.

## Resumo

| Área | ✅ | ⚠️ | ❌ | 🔒 |
|---|---|---|---|---|
| Testes (estresse, funções, revisão) | 3 | — | — | — |
| Segurança técnica (13 itens) | 4 | 6 | — | 3 |
| LGPD e documentos (13 itens) | 2 | 2 | 9 | — |
| Operação (5 itens) | — | 1 | 2 | 2 |

**Os 5 pontos mais urgentes:**
1. Não há **política de privacidade, termos de uso nem opção de excluir a conta**. O Google Play exige os três para apps com login.
2. O **controle de acesso por cargo não existe no app**: um "operador" vê o botão de excluir animal. Falta confirmar se o servidor bloqueia (🔒).
3. O **token e o banco ficam sem criptografia** no celular, e o logout não apaga os dados da fazenda do aparelho.
4. **Não foi possível confirmar rate limiting.** A API não devolve nenhum cabeçalho de limite (🔒).
5. **Não há plano de resposta a incidentes.** A LGPD exige comunicar a ANPD e os titulares em prazo curto.

---

## 1. Testes

| # | Item | Status | Resultado |
|---|---|---|---|
| 1 | Teste de estresse | ✅ | 10 mil animais, 20 mil eventos, 23 mil toques aleatórios (monkey), rotação, morte do processo, fila offline com 10 mil itens. Ver `RELATORIO.md` |
| 2 | Teste de funções | ✅ | Bugs encontrados e corrigidos (lista em `RELATORIO.md`), entre eles a **dose aplicada em dobro** quando a sincronização rodava duas vezes ao mesmo tempo, e o erro 409/422 da base tratado como sucesso. Suíte: 41 testes instrumentados + 37 unitários, todos passando no Android 9 e 15 |
| 29 | Testes de segurança | ✅ / 🔒 | Este documento. Próximos passos: MobSF no APK e OWASP ZAP num **ambiente de homologação** da API |
| 30 | Revisão de código | ✅ | App revisado inteiro nesta rodada. Recomendo exigir Pull Request com revisão antes de juntar na `main` |

## 2. Segurança técnica

| # | Item | Status | O que foi verificado |
|---|---|---|---|
| 3 | Autenticação segura | ⚠️ | ✅ Sem token, token inválido e **JWT forjado com `alg=none`**: todos recusados (401).<br>✅ Login errado responde "Email ou senha incorretos" também para e-mail inexistente, então não dá para descobrir quais e-mails têm conta.<br>✅ Senha limitada a 72 bytes.<br>⚠️ O token vale 8 h e não tem renovação.<br>⚠️ O **logout não invalida o token no servidor**.<br>⚠️ Não existe recuperação de senha (o app mostra "em breve").<br>⚠️ Sem segundo fator (MFA) para admins.<br>🔒 Bloqueio após várias tentativas e política de senha forte. |
| 4 | Controle de acesso | ⚠️ / 🔒 | ⚠️ O app recebe o `cargo` (admin, gerente, veterinário, pecuarista, operador) e **não usa**: todos veem excluir e editar.<br>🔒 Testar se o **servidor** barra um operador ao excluir, e se uma fazenda consegue ler animais de outra trocando o id na URL (IDOR). Precisa de 2 contas de teste em 2 fazendas. |
| 5 | Criptografia de dados | ⚠️ | ✅ Em trânsito: TLS 1.2/1.3.<br>⚠️ No celular, o banco (`gestbov.db`) e o token ficam **sem criptografia própria**; só a criptografia do Android protege. O token já foi tirado do backup do Google.<br>🔒 No servidor: criptografia do banco e dos backups. |
| 6 | HTTPS / TLS | ⚠️ | ✅ TLS 1.0/1.1 **recusados**, TLS 1.2/1.3 com cifras fortes (ECDHE-AES-GCM).<br>✅ Certificado válido (Google Trust Services, vence 17/02/2027).<br>✅ HTTP → HTTPS (301).<br>✅ No app, HTTP sem TLS só é liberado para `localhost`, e só no build de teste.<br>⚠️ **Falta o cabeçalho HSTS** (`Strict-Transport-Security`).<br>ℹ️ Sem *certificate pinning*: opcional, mas reduz o risco de interceptação em redes de fazenda. |
| 7 | Hashing de senhas | 🔒 | Não dá para ver pelo app. Indício bom: o limite de 72 bytes é exatamente o do **bcrypt**. Confirmar no código: bcrypt (custo ≥ 12) ou Argon2id, nunca MD5/SHA puro. |
| 8 | SQL injection | ✅ app / 🔒 API | ✅ App: todas as consultas do Room usam parâmetros; não há SQL montado com texto (procurei `rawQuery`, `execSQL` com variáveis e `@RawQuery`).<br>🔒 API: testar busca por código, filtros e `page_size` com payloads de injeção. |
| 9 | XSS / CSRF | ✅ / 🔒 | ✅ O app não usa WebView, então XSS não se aplica a ele.<br>✅ A API autentica por cabeçalho `Authorization`, não por cookie, então **CSRF não se aplica**.<br>✅ O CORS recusa origens desconhecidas.<br>🔒 **Risco real: XSS armazenado no site.** Textos livres digitados no app (observações, nome do fornecedor, nome do animal) aparecem no site. Testar com `<script>` cadastrado pela API e visto no site. |
| 10 | Rate limiting | 🔒 | Nenhum cabeçalho `RateLimit`/`Retry-After` na API. Não fiz força bruta em produção. Plano: 30 logins errados em 60 s numa conta de teste; esperado 429 a partir de ~5–10. |
| 11 | Proteção de APIs | ⚠️ | ✅ `/docs` e `/openapi.json` desligados em produção.<br>✅ Erros sem detalhes internos.<br>✅ Atrás da Cloudflare.<br>✅ `x-frame-options: DENY` e `nosniff`.<br>⚠️ Sem HSTS.<br>🔒 Limite de tamanho do corpo, `page_size` enorme (ex.: 1.000.000) e *mass assignment* (mandar `fazenda_id` ou `cargo` num PATCH). |
| 12 | Auditoria de dependências | ✅ app / 🔒 API | ✅ **130 bibliotecas do app, 0 vulnerabilidades conhecidas** na base OSV.dev. Validei a consulta com um caso sabidamente vulnerável (Gson 2.8.8 → GHSA-4jrv-ppp4-jm57, detectado).<br>🔒 Dependências do backend. |
| 26 | Logs seguros | ✅ app / 🔒 API | ✅ Nenhum log com token, senha ou e-mail.<br>⚠️ O build de release não usa R8 (`isMinifyEnabled = false`), então os `Log.w` vão para produção e o código fica fácil de ler.<br>🔒 Logs do servidor: sem senha/token, com retenção definida. |
| 31 | Privilégios administrativos | ⚠️ / 🔒 | O app não distingue o admin. Falta saber quem cria usuários, quem define o cargo e se há registro (auditoria) das ações de admin. |
| 32 | Gestão de vulnerabilidades | ⚠️ | Não há processo. Sugestão: Dependabot no GitHub, um `SECURITY.md` com contato para relatar falhas e revisão mensal das dependências. |

Também verificado no app:
- **sem segredos no código nem no histórico do git** (procurei JWT, chaves AWS e senhas em todos os commits);
- `local.properties` e `sites chaves.txt` nunca foram commitados;
- apenas a tela inicial é exportada;
- permissões mínimas (internet, estado da rede, Bluetooth);
- sem analytics, rastreamento ou localização.

## 3. LGPD e documentos

| # | Item | Status | Situação e o que fazer |
|---|---|---|---|
| 13 | Política de privacidade | ❌ | Não existe no app nem no repositório. Obrigatória pela LGPD (art. 9º) e pelo Google Play. Precisa de link na tela de login e nas configurações. |
| 14 | Bases legais | ❌ | Não documentadas. Ponto de partida a validar: **execução de contrato** (art. 7º, V) para os dados do usuário; **legítimo interesse** (art. 7º, IX) para fornecedores pessoa física; **obrigação legal** (art. 7º, II) se houver exigência sanitária (ex.: SISBOV). |
| 15 | Minimização de dados | ⚠️ | ✅ O app coleta pouco.<br>⚠️ Guarda no celular **telefone, foto (avatar_url) e cargo** do usuário **sem usar** nenhum deles. Bastaria guardar id, nome, e-mail e fazenda. |
| 16 | Finalidades documentadas | ❌ | Escrever para que serve cada dado (ex.: e-mail = login; nome do fornecedor = origem do animal; observações = manejo). |
| 17 | Gestão de consentimento | ✅ / ❌ | ✅ Sem analytics e sem marketing, então não há o que consentir hoje.<br>❌ Não há registro de que o usuário aceitou os termos e a política (data e versão aceita). |
| 18 | Política de cookies | ✅ app | O app e a API não usam cookies (nenhum `Set-Cookie`). **O site** precisa da sua própria, se usar cookies ou analytics. |
| 19 | Direitos dos titulares | ❌ | Não há canal para acesso, correção, portabilidade e exclusão (art. 18) nem **encarregado (DPO)** indicado (art. 41). |
| 20 | Exclusão de dados | ❌ | Não há "excluir minha conta" (o **Google Play exige**). O **logout não apaga** os animais, o histórico e a fila da fazenda: ficam no celular para sempre (só não aparecem para outra fazenda). |
| 21 | Retenção de dados | ❌ | Sem política. Dados locais nunca expiram, e o app baixa até ~15 anos de histórico. Definir prazos (ex.: logs 6 meses, conta inativa X anos). |
| 22 | Contratos com operadores | ❌ | Fornecedores que tratam dados: **Render** (hospedagem), **Cloudflare** (vista nos cabeçalhos), o provedor do banco e o **Google** (backup do Android). Guardar o DPA/termos de tratamento de cada um. |
| 23 | Termo de uso | ❌ | Não existe. |
| 24 | Licença de uso | ❌ | O repositório não tem `LICENSE`. Se o GitHub for público, por padrão todos os direitos ficam reservados, mas é melhor declarar a licença. |

## 4. Operação

| # | Item | Status | Situação |
|---|---|---|---|
| 25 | Backups automatizados | ⚠️ / 🔒 | App: o Android faz backup do banco (sem o token, desde a última correção). Servidor: verificar no painel do Render ou do banco se há backup diário, retenção e **teste de restauração**. |
| 27 | Monitoramento de ameaças | 🔒 | A Cloudflare está na frente (pode ter WAF). O app não tem relatório de crashes. Verificar alertas de logins falhos, 5xx e picos de tráfego. |
| 28 | Resposta a incidentes | ❌ | Sem plano. A LGPD (art. 48) e a Resolução CD/ANPD nº 15/2024 exigem comunicar a ANPD e os titulares em **3 dias úteis** em incidente relevante. Ter o roteiro pronto: quem decide, como revogar tokens, como avisar. |
| 33 | Auditoria de conformidade | ⚠️ | Este documento serve de base. Refazer a cada versão publicada. |
| 26/31 | Logs e privilégios no servidor | 🔒 | Ver itens 26 e 31. |

---

## Testes 🔒 para o time do backend

Fora do escopo do app. Estes testes **atacam** a API de propósito. Como só existe o servidor de produção, o ideal é rodá-los numa **cópia local do backend**, com banco de teste:

| Teste | Como | Esperado |
|---|---|---|
| Rate limiting | 30 logins errados em 60 s numa conta de teste | 429 depois de poucas tentativas |
| Enumeração por tempo | Comparar o tempo do login com e-mail existente e inexistente | Tempos iguais |
| IDOR entre fazendas | Conta da fazenda A pedindo `/animais/{id}` da fazenda B | 403/404 |
| Cargo | Conta "operador" chamando `DELETE /animais/{id}` | 403 |
| Mass assignment | `PATCH /animais/{id}` com `fazenda_id` de outra fazenda | Campo ignorado ou 422 |
| SQL injection | `'`, `' OR 1=1--`, `; DROP` em `/animais/codigo/{c}`, filtros e paginação | 404/422, nunca 500 |
| XSS armazenado | Cadastrar `<img src=x onerror=alert(1)>` como observação e abrir no site | Texto escapado |
| Abuso de paginação | `page_size=1000000` | Limitado pelo servidor |
| Revisão do backend | Ler o código: hashing, autorização em cada rota, segredos, dependências | — |
