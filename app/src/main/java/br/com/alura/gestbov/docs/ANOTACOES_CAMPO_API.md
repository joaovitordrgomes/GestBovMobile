# Anotações de campo: contrato da API para o site

O app GestBov envia as anotações para a rota abaixo, que já está no ar.
Se ela responder 404/405/501 (rota fora do ar), o app NÃO descarta nada: as anotações ficam no celular e
são reenviadas depois.

## Dois jeitos de anotação

* **Sobre um animal** (`doente`, `bicheira`, `machucado`, `magro`, `outro`): o app só salva
  com um animal ligado, então `brinco` sempre vem. `animal_id` vem quando o animal já está na
  base e só fica nulo se o animal foi excluído do app antes do envio.
* **Geral** (`cerca`, `agua`, `pasto`, `outro`): sem animal. `animal_id` e `brinco` vêm nulos
  (ou ausentes) e `observacao` é sempre preenchida (diz onde e o quê, ex.: "cerca do pasto 3").

`outro` vale nos dois jeitos. Os demais tipos são de um jeito só.

## POST /anotacoes-campo

Cabeçalhos: `Authorization: Bearer <token>` (a fazenda vem do token) e
`Idempotency-Key: <uuid>` (a MESMA chave em todo reenvio da mesma anotação).

Exemplo, anotação sobre um animal:

```json
{
  "tipo": "bicheira",
  "urgente": true,
  "observacao": "Ferida aberta na paleta esquerda",
  "animal_id": "c3f1…",
  "brinco": "1033",
  "data": "2026-12-11",
  "registrado_em": "2026-12-11T14:32:05-03:00"
}
```

Exemplo, anotação geral:

```json
{
  "tipo": "cerca",
  "urgente": false,
  "observacao": "Cerca do pasto 3 caída perto da porteira",
  "data": "2026-12-11",
  "registrado_em": "2026-12-11T11:05:40-03:00"
}
```

| Campo | Obrigatório | Observação |
|---|---|---|
| `tipo` | sim | `doente`, `bicheira`, `machucado`, `magro`, `cerca`, `agua`, `pasto` ou `outro` |
| `urgente` | sim | booleano |
| `observacao` | depende | até 500 caracteres. Obrigatória em anotação geral e em `outro` |
| `animal_id` | não | id do animal na base |
| `brinco` | não | brinco na hora da anotação. Sempre vem nas anotações sobre animal |
| `data` | sim | dia em que o peão viu (yyyy-MM-dd) |
| `registrado_em` | sim | momento exato, ISO-8601 sempre com o fuso do aparelho (ex.: `2026-12-11T08:30:00-03:00`). O dia daqui é o mesmo de `data` |

## Respostas e o que o app faz

| Resposta | O app |
|---|---|
| `201` | marca como enviada |
| `409` (traz o `id` da anotação já gravada) | marca como enviada, igual ao 201 |
| `422` (erro do dado) | NÃO reenvia igual. A anotação fica na lista do celular, em vermelho, com o motivo (`detail`), para o peão ver e apagar |
| `5xx` / timeout | reenvia depois com a MESMA `Idempotency-Key` |
| `401`, `403`, `408`, `429` | espera e tenta de novo depois (token vencido, limite de chamadas) |
| `404`, `405`, `501` | espera: significa que a rota ainda não existe |

Repetir a mesma `Idempotency-Key` nunca pode criar uma segunda linha.

**Atenção:** a validação da rota (Literal/enum/CHECK) precisa aceitar os OITO tipos. Se a base
ainda só aceitar `doente, bicheira, machucado, magro, outro`, ela devolve 422 para `cerca`,
`agua` e `pasto`. No app, a anotação recusada fica em vermelho com o botão "Tentar de novo"
(reenvia com a mesma `Idempotency-Key`).

## Tabela sugerida (adapte ao seu banco)

```sql
CREATE TABLE anotacoes_campo (
  id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  fazenda_id       uuid NOT NULL,
  animal_id        uuid NULL REFERENCES animais(id) ON DELETE SET NULL,
  brinco           text NULL,
  tipo             text NOT NULL CHECK (tipo IN
                     ('doente','bicheira','machucado','magro','cerca','agua','pasto','outro')),
  urgente          boolean NOT NULL DEFAULT false,
  observacao       text NULL,
  data             date NOT NULL,
  registrado_em    timestamptz NOT NULL,
  registrado_por   uuid NOT NULL,            -- usuário do token
  idempotency_key  text NOT NULL,
  created_at       timestamptz NOT NULL DEFAULT now(),
  UNIQUE (fazenda_id, idempotency_key),      -- garante o "não duplica"
  -- tipos de animal exigem brinco; tipos gerais não têm animal
  CHECK (tipo NOT IN ('doente','bicheira','machucado','magro') OR brinco IS NOT NULL),
  CHECK (tipo NOT IN ('cerca','agua','pasto') OR (animal_id IS NULL AND brinco IS NULL))
);
CREATE INDEX ON anotacoes_campo (fazenda_id, data DESC);
```

Se o `INSERT` bater na unicidade de `(fazenda_id, idempotency_key)`, responda `409` com o `id`
da linha que já existe.

## Leitura para o dashboard

Sugestão: `GET /anotacoes-campo?de=&ate=&tipo=&urgente=&animal_id=&limite=&cursor=`
(mesmo padrão de `/movimentacoes`). Ideias de cards: ocorrências por tipo nos últimos
7/30 dias, urgentes em destaque, problemas gerais abertos (cerca, água, pasto), animais com
mais de uma ocorrência e ocorrências por lote (juntando com `animais.lote_id`; anotações
gerais não têm lote).

O app ainda não tem "resolvida": se o site quiser marcar o tratamento, é um campo novo só do
lado da base.
