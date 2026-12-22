# Roteiro de teste: foto depois da pesagem

Teste manual no celular da branch `feat/foto-depois`. Não usa Espresso.

O peão pesa no curral, solta o gado e, no mesmo dia, fotografa no pasto escolhendo o brinco.

## Antes de começar

- **Foto sem lado:** a base de produção precisa estar com a migration 043 e a API da
  `feat/fotos-sem-posicao` (backend) **antes** de instalar este app. Sem isso a foto é recusada (422 em
  `posicao`) e fica presa na fila. Confira em `docs/migrations.md` › 043 do backend.
- O app fala com a base de **produção**: use animais de teste, já cadastrados na base e com brinco
  fácil de achar. Três bastam (a parte 3 pede mais).
- Instale **por cima** do app atual. Depois disso não volte para a `main` nem para a
  `feat/foto-pesagem` no mesmo celular: o banco não aceita voltar de versão (23 -> 22 ou menos) e o app fecha
  ao abrir.
- Em Configurações > Avançado: "Enviar com o app fechado" **ligado** e "Enviar fotos pelos dados
  móveis" **desligado**.
- Deixe a **rotação automática do Android ligada**: a parte 4 depende dela.
- Wi-Fi roteado de outro celular conta como dados móveis.
- O servidor pode estar hibernando: o primeiro envio do dia pode demorar cerca de 1 minuto.

Se o tempo for curto, faça as partes 1, 2, 4 e 5.

## 1. Atualizar e pesar (nada muda)

| # | Faça | Esperado |
|---|---|---|
| 1.1 | Instale por cima e abra | O app abre sem pedir login, com o rebanho no lugar |
| 1.2 | Antes de pesar no dia, olhe a tela inicial | **Não** aparece "Fotografar pesados de hoje" |
| 1.3 | Pese dois animais, desfaça o último e finalize | Só o primeiro é gravado, uma vez só no site |
| 1.4 | Volte para a tela inicial | Aparece "Fotografar pesados de hoje", "0 de 1 com foto" |
| 1.5 | Pese outro animal com foto **pela Pesagem** e finalize | Funciona igual a antes, e a foto sobe |

O contador conta só as fotos tiradas **depois**. O animal do 1.5 entra na lista como sem foto.

## 2. Fotografar depois

| # | Faça | Esperado |
|---|---|---|
| 2.1 | Toque no cartão | Lista dos pesados hoje, com brinco, peso e hora certos |
| 2.2 | Toque num animal | A câmera abre com o brinco e o peso dele, **sem** botões de lado |
| 2.3 | Toque em "Voltar sem foto" | Volta para a lista, sem foto |
| 2.4 | Tire a foto | Abre a conferência, com a foto na posição certa, o brinco e o peso |
| 2.5 | Toque em "Tirar de novo" | A câmera abre de novo, no mesmo animal |
| 2.6 | Tire e toque em "Usar foto" | "Foto do brinco … guardada". A linha mostra "✓ 1 foto" e vai para o fim |
| 2.7 | Tire outra foto do mesmo animal e use | "✓ 2 fotos". As duas sobem: aqui a nova **não** substitui |
| 2.8 | Tire uma foto e use o botão Voltar do Android na conferência | A foto é descartada, e a contagem não muda |
| 2.9 | Volte para a tela inicial | O cartão conta os animais com foto, não as fotos |
| 2.10 | Feche o app e abra de novo | A lista e os "✓" continuam lá |

## 3. Busca e permissão

| # | Faça | Esperado |
|---|---|---|
| 3.1 | Com **7 ou mais** pesados no dia, digite o final de um brinco | O campo de busca só aparece a partir de 7. Mostra só os que terminam assim |
| 3.2 | Digite um final que não existe | "Nenhum brinco pesado hoje termina com …" |
| 3.3 | Em Configurações do Android, tire a permissão da câmera. Toque num animal e negue | Aparece o aviso, e o app não fecha |
| 3.4 | Toque de novo e permita | A câmera abre no animal tocado |

Não pese 7 animais só para o 3.1: deixe para um dia de pesagem de verdade.

## 4. Celular deitado (o jeito normal de fotografar o boi de lado)

| # | Faça | Esperado |
|---|---|---|
| 4.1 | Abra a câmera em pé, **deite o celular**, tire a foto e continue com ele deitado | A tela gira e a conferência **aparece**, com a foto |
| 4.2 | Ainda deitado, olhe a conferência | Dá para ver a foto inteira e os botões "Usar foto" e "Tirar de novo" |
| 4.3 | Gire para em pé e para deitado com a conferência aberta | Ela continua aberta, com a mesma foto |
| 4.4 | Toque em "Usar foto" | "✓" na linha, e a foto entra na fila |

## 5. Envio

| # | Faça | Esperado |
|---|---|---|
| 5.1 | Com Wi-Fi: pese, espere a pesagem subir e só então fotografe | A foto sobe sozinha, com `peso_kg` e `pesagem_id` |
| 5.2 | Modo avião: pese, finalize, fotografe e use a foto. Ligue o Wi-Fi | Sobe a pesagem, depois a foto, com `pesagem_id` |
| 5.3 | Modo avião: pese e finalize. Ligue o Wi-Fi, espere subir, volte ao modo avião e fotografe. Ligue o Wi-Fi | A foto sobe, com `pesagem_id` |
| 5.4 | Com **só os dados móveis**, fotografe um animal pesado | A foto espera ("só no Wi-Fi") e sobe quando o Wi-Fi volta |
| 5.5 | Modo avião: use uma foto e tire o app dos recentes. Ligue o Wi-Fi e espere uns 5 minutos | A foto sobe com o app fechado, uma vez só |

Em alguns celulares a economia de bateria atrasa o envio com o app fechado. Se demorar, abra o app:
a foto tem que subir. O "✓" da linha continua depois que a foto sobe.

## 6. Casos especiais

| # | Faça | Esperado |
|---|---|---|
| 6.1 | Pese de novo, com outro peso, um animal que já tem "✓" | Aparece uma vez só, com o peso novo e sem "✓". A foto nova vai com o peso novo |
| 6.2 | Modo avião: cadastre um animal novo, pese, finalize e fotografe pela lista. Ligue o Wi-Fi | Sobe o cadastro e depois a foto, com `peso_kg` e **sem** `pesagem_id` |
| 6.3 | Entre com um usuário veterinário | O cartão não aparece |
| 6.4 | Com foto na fila, toque em sair da conta | O aviso diz quantas fotos serão PERDIDAS. Toque em "Continuar no app" |
| 6.5 | Com tudo enviado, saia da conta e entre de novo | O cartão não aparece mais: a lista do dia é apagada ao sair |
| 6.6 | Abra o app no dia seguinte, sem pesar | O cartão sumiu. Não mude a data do celular para testar: ela vai nas pesagens |
| 6.7 | Modo avião: pese e fotografe pela lista. No site, dê baixa no animal. Ligue o Wi-Fi | A base recusa a pesagem, o animal sai da lista e a foto **não** sobe. O motivo aparece na Pesagem |

O 6.7 tira o animal do rebanho: faça por último, com um animal criado só para isso.

## 7. Conferir no servidor

Use o script da parte 7 do `ROTEIRO_TESTE_FOTO.md`, trocando só o brinco. Confira em cada foto:

- [ ] `peso_kg` é o peso da pesagem, e não outro.
- [ ] `pesagem_id` é o id da pesagem **de hoje** desse animal (vazio só no caso 6.2).
- [ ] `tirada_em` é a hora da foto, depois da pesagem. O servidor mostra em UTC: 3 horas a mais.
- [ ] `posicao` vem `null` nas fotos novas (o lado é marcado depois).
- [ ] `distancia_focal_mm` e `camera_modelo` estão preenchidos.
- [ ] A foto tirada com o celular deitado (parte 4) abre na posição certa.
- [ ] O animal da foto é o do brinco.
- [ ] Nenhuma foto repetida, e nenhuma das descartadas (2.5 e 2.8) no servidor.

## 8. Inclinação do celular

O app mede a inclinação sozinho, na hora do clique, nos dois jeitos de tirar foto. Nada muda na tela.

**Só aparece no servidor com a API nova** (branch `feat/fotos-inclinacao` do backend, com a migration
042). A API antiga aceita a foto e ignora a inclinação, sem erro. Antes disso, confira no Logcat do
Android Studio: filtre por `CameraFoto` e veja a linha "Foto tirada".

| # | Faça | Esperado |
|---|---|---|
| 8.1 | Celular em pé, câmera reta para a frente | `inclinacao` perto de 0 e `rotacao` perto de 0 |
| 8.2 | Aponte para um objeto no chão, a uns 5 metros | `inclinacao` negativa, por volta de -15 |
| 8.3 | Aponte para cima | `inclinacao` positiva |
| 8.4 | Repita o 8.2 com o celular deitado, para os dois lados | Quase os mesmos números do 8.2 |
| 8.5 | Entorte o celular um pouco no sentido horário | `rotacao` positiva |
| 8.6 | Com a API nova: use a foto e confira com o script da parte 7 | `inclinacao_graus` e `rotacao_graus` iguais aos do Logcat |

**Teste da trena, antes da coleta grande:** ponha um objeto no chão a 3, 5 e 8 metros medidos. Com o
**centro** da foto na base do objeto, tire 3 fotos de cada distância e anote a altura do celular até o
chão. A distância calculada é `altura / tangente(inclinação sem o sinal)`. Compare com a trena.

## 9. Resultado

| Parte | Passou? | Observação |
|---|---|---|
| 1. Atualizar e pesar | | |
| 2. Fotografar depois | | |
| 3. Busca e permissão | | |
| 4. Celular deitado | | |
| 5. Envio | | |
| 6. Casos especiais | | |
| 7. Servidor | | |
| 8. Inclinação | | |

Se algo falhar, anote o número do passo, o modelo do celular e o texto do aviso. No Android Studio,
o Logcat filtrado por `GestBov`, `EnvioFotos`, `CameraFoto` ou `ArquivosFoto` mostra o motivo.
