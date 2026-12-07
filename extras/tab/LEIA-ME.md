# Etapa da ilha embaixo do nome (TAB)

Com o TAB e o PlaceholderAPI no servidor, cada jogador mostra embaixo do nome a etapa das missões da ilha dele, só
nos mundos do SkyBlock (a ilha, o Nether e o End das ilhas). Nos outros mundos não aparece nada.

```
     Hoshi
   3 ✦ Etapa
```

No `plugins/TAB/config.yml`, troque o bloco `belowname-objective:` por este e use `/tab reload`:

```yaml
belowname-objective:
  enabled: true
  value: '%ilha_etapa%'
  title: '&b✦ Etapa'
  fancy-value: '&b%ilha_etapa%'
  fancy-value-default: NPC
  disable-condition: '%world%!=hoshieky_ilhas;%world%!=hoshieky_ilhas/dimensions/nether;%world%!=hoshieky_ilhas/dimensions/the_end'
```

Na 1.7.10 a linha embaixo do nome é sempre **um número e um texto fixo**. Para mostrar outro número, troque o `value`
e o `title`, por exemplo `%ilha_gerador%` com `&6⛏ Gerador`, `%ilha_missoes%` com `&a✔ Missões`, ou `%ilha_nivel%` com `&e★ Nível`.

Use `%world%` na `disable-condition`, não `%ilha_no_skyblock%`: o TAB confere a condição na hora da troca de mundo,
quando o valor de um placeholder ainda é o do mundo anterior (a linha aparece no mundo errado).

## Placeholders

| Placeholder | O que mostra |
|---|---|
| `%ilha_etapa%` | Número da etapa atual das missões (0 sem ilha). |
| `%ilha_etapa_nome%` | Nome da etapa atual. |
| `%ilha_etapas%` | Quantas etapas existem. |
| `%ilha_gerador%` | Nível do gerador. |
| `%ilha_nivel%` / `%ilha_pontos%` | Nível da ilha e os pontos do último cálculo (`/ilha nivel`). |
| `%ilha_bioma%` | Nome do bioma da ilha. |
| `%ilha_desafios%` | Quantos desafios a ilha já fez (somando as repetições). |
| `%ilha_posicao%` | Lugar da ilha no ranking (0 fora dele). |
| `%ilha_missoes%` / `%ilha_missoes_total%` | Missões feitas / todas as missões. |
| `%ilha_dono%` | Dono da ilha. |
| `%ilha_cargo%` | Dono, Time ou Ajudante (com cor, de `mensagens.yml`). |
| `%ilha_time%` / `%ilha_ajudantes%` | Quantos no time (com o dono) / quantos ajudantes. |
| `%ilha_trancada%` | `sim` ou `nao`. |
| `%ilha_tem_ilha%` / `%ilha_no_skyblock%` | `sim` ou `nao`. |

A ilha é a do jogador (a dele ou a do time); quem só ajuda em outras ilhas vê a primeira em que ajuda.
