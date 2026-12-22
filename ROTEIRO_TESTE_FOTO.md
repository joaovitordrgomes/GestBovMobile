# Roteiro de teste: foto na pesagem

Teste manual no celular da branch `feat/foto-pesagem`. Não usa Espresso.

## Antes de começar

- **Foto sem lado:** a base de produção precisa estar com a migration 043 e a API da
  `feat/fotos-sem-posicao` (backend) **antes** de instalar este app. Sem isso a foto é recusada (422 em
  `posicao`) e fica presa na fila. Confira em `docs/migrations.md` › 043 do backend.
- O app fala com a base de **produção**: use um animal de teste.
- Instale **por cima** do app atual. Não volte para a `main` no mesmo celular: o banco do app não
  aceita voltar de versão (21 -> 20) e o app fecha ao abrir.
- Em Configurações > Avançado: "Enviar com o app fechado" **ligado** e "Enviar fotos pelos dados
  móveis" **desligado**.
- Wi-Fi roteado de outro celular conta como dados móveis.
- O servidor pode estar hibernando: o primeiro envio do dia pode demorar cerca de 1 minuto.

## 1. Pesar sem foto (nada muda)

| # | Faça | Esperado |
|---|---|---|
| 1.1 | Pese com a balança, leia o brinco, finalize | Igual a antes. A pesagem aparece no site uma vez só |
| 1.2 | Pese digitando o peso e finalize | Igual a antes |
| 1.3 | Pese dois animais, desfaça o último e finalize | Só o primeiro é gravado |
| 1.4 | Pese parte de um estágio | "pesou X de Y" conta certo |
| 1.5 | Pese sem internet e depois ligue | Sobe sozinha, sem repetir |

## 2. Botão e câmera

| # | Faça | Esperado |
|---|---|---|
| 2.1 | Pese com a balança e leia o brinco | Aparece "Tirar foto (opcional)" com o brinco e o peso certos |
| 2.2 | Digite o peso com o brinco lido | O botão também aparece |
| 2.3 | Ligue o Modo teste (cargo dev) | O botão some |
| 2.4 | Com um animal na lista, ponha outro na balança sem ler o brinco | O botão some, e volta quando o brinco é lido e há peso |
| 2.5 | Toque no botão pela 1ª vez e **negue** a câmera | Aparece o aviso, e a pesagem segue normal |
| 2.6 | Toque de novo e permita | A câmera abre só com "Tirar foto" e "Voltar sem foto", **sem** botões de lado |
| 2.7 | Tire uma foto com o celular deitado, confira em "Ficou bom?" e toque em "Usar foto". Repita em pé | Cada foto abre a conferência antes de valer; as duas miniaturas aparecem em pé, escritas "Foto" |
| 2.8 | Tire outra e, na conferência, toque em "Tirar de novo"; depois feche a conferência (voltar do Android) | "Tirar de novo" reabre a câmera; fechar não guarda nada. Nenhuma das duas vira miniatura |
| 2.9 | Toque na miniatura e em "Descartar foto" | A foto some |
| 2.10 | Tire uma foto e use "Desfazer última pesagem" | A pesagem e a foto somem |
| 2.11 | Abra a câmera e toque em "Voltar sem foto" | Volta para a pesagem, sem foto |
| 2.12 | Abra a galeria do celular | As fotos do app não aparecem nela |

## 3. Duas fotos com internet (Wi-Fi)

| # | Faça | Esperado |
|---|---|---|
| 3.1 | Pese, tire e use duas fotos, finalize | A pesagem sobe primeiro |
| 3.2 | Espere com o app aberto | A faixa mostra as fotos e some quando subirem |
| 3.3 | Confira no servidor (parte 7) | 2 fotos, com `peso_kg` e `pesagem_id` preenchidos |

## 4. Foto sem internet, e depois com

| # | Faça | Esperado |
|---|---|---|
| 4.1 | Modo avião. Pese com foto e finalize | Grava na hora. A faixa mostra a pesagem e a foto |
| 4.2 | Desligue o modo avião, com Wi-Fi e o app aberto | A pesagem sobe, depois a foto, sem tocar em nada |
| 4.3 | Repita o 4.1 e ligue **só os dados móveis** | A pesagem sobe e a foto espera ("só no Wi-Fi") |
| 4.4 | Ligue "Enviar fotos pelos dados móveis" | A foto sobe em até 1 minuto. Desligue a opção depois |

## 5. Fechar o app com foto na fila (não pode perder)

| # | Faça | Esperado |
|---|---|---|
| 5.1 | Modo avião. Pese com foto, finalize e tire o app dos recentes. Abra de novo | A faixa ainda mostra a foto |
| 5.2 | Feche o app, ligue o Wi-Fi e espere uns 5 minutos sem abrir | Ao abrir, a faixa sumiu. A foto está no servidor |
| 5.3 | Com foto na fila e sem internet, reinicie o celular e ligue o Wi-Fi | A foto sobe, uma vez só |
| 5.4 | Tire a foto, **não** finalize, feche o app e volte à Pesagem | A lista volta, com a miniatura |

Em alguns celulares a economia de bateria atrasa o envio com o app fechado. Se demorar, abra o app:
a foto tem que subir.

## 6. Recusa, animal novo e saída da conta

| # | Faça | Esperado |
|---|---|---|
| 6.1 | Modo avião: pese com foto. No site, dê baixa no animal de teste. Ligue o Wi-Fi | A base recusa a pesagem, e a foto **não** sobe |
| 6.2 | Abra a Pesagem | "1 foto não foi aceita · ver motivo", com o motivo. "Descartar" remove |
| 6.3 | Modo avião: cadastre um animal novo, pese com foto e finalize. Ligue o Wi-Fi | O cadastro sobe e depois a foto, com `peso_kg` e **sem** `pesagem_id` |
| 6.4 | Com foto na fila, toque em sair da conta | O aviso diz quantas fotos serão PERDIDAS. Toque em "Continuar no app" |

O 6.1 tira o animal do rebanho: faça por último, com um animal criado só para isso.

## 7. Conferir no servidor

No PowerShell do PC. A senha é pedida na hora e não fica gravada. Troque só o brinco.

```powershell
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$api    = "https://trackbov-backend.onrender.com"
$brinco = "TESTE01"

# login
$cred  = Get-Credential -Message "E-mail e senha do GestBov"
$corpo = @{ email = $cred.UserName; password = $cred.GetNetworkCredential().Password } | ConvertTo-Json
$login = Invoke-RestMethod "$api/auth/login" -Method Post -ContentType "application/json" `
         -Body ([Text.Encoding]::UTF8.GetBytes($corpo)) -TimeoutSec 120
$h = @{ Authorization = "Bearer $($login.access_token)" }

# id do animal pelo brinco
$animal = @(Invoke-RestMethod "$api/animais/codigo/$brinco" -Headers $h)[0].id

# fotos do animal, da mais nova para a mais antiga
$fotos = (Invoke-RestMethod "$api/animais/$animal/fotos" -Headers $h).itens
$fotos | Format-List id, posicao, peso_kg, pesagem_id, tirada_em, recebido_em, camera_modelo, distancia_focal_mm, inclinacao_graus, rotacao_graus, largura_original, altura_original

# pesagens do animal: o id e o peso têm que bater com as fotos
$pesagens = Invoke-RestMethod "$api/animais/$animal/pesagens" -Headers $h
$pesagens | Select-Object -First 5 | Format-Table id, data, peso

# abre a foto mais nova no navegador (o link vale 1 hora)
Start-Process (Invoke-RestMethod "$api/animais/$animal/fotos/$($fotos[0].id)/url" -Headers $h).url
```

Confira em cada foto:

- [ ] `peso_kg` é o peso gravado na pesagem.
- [ ] `pesagem_id` é o id da pesagem dela (vazio só no caso 6.3).
- [ ] `posicao` vem `null` nas fotos novas (o lado é marcado depois, `PATCH`; `docs/fotos.md` do backend).
- [ ] `tirada_em` é a hora da foto, não a do envio. O servidor mostra em UTC: 3 horas a mais.
- [ ] `distancia_focal_mm` e `camera_modelo` estão preenchidos. Sem a distância focal, a estimativa de
      peso perde uma informação importante: anote o modelo do celular.
- [ ] `largura_original` x `altura_original` dá cerca de 12 milhões.
- [ ] A foto abre em pé, sem estar deitada.
- [ ] Nenhuma foto repetida.

Para apagar uma foto de teste (cargo admin, gerente, veterinário ou pecuarista):

```powershell
Invoke-RestMethod "$api/animais/$animal/fotos/ID_DA_FOTO" -Method Delete -Headers $h
```

## 8. Antes de publicar

- [ ] Repita as partes 1, 3 e 5 com o app **release**. Ele é gerado de outro jeito (R8) e pode falhar
      onde o de desenvolvimento funciona.
- [x] `versionCode` em `app/build.gradle.kts` aumentado de 2 para 3.
- [ ] Veja o `PENDENCIAS.md`: 4 problemas antigos, para corrigir em outra branch.

## Se algo falhar

Anote o número do passo, o modelo do celular e o texto do aviso. No Android Studio, o Logcat filtrado
por `EnvioFotos`, `CameraFoto` ou `ArquivosFoto` mostra o motivo.
