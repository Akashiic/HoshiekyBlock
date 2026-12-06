<p align="center">
  <img src="docs/banner.webp" alt="HoshiekyBlock" width="100%">
</p>

<p align="center">
  <b>SkyBlock para o Crucible 1.7.10</b> — um mundo de void, uma ilha para cada jogador,<br>
  e cada momento dela com título, boss bar, action bar, partículas e som.
</p>

<p align="center">
  <img alt="Minecraft 1.7.10" src="https://img.shields.io/badge/Minecraft-1.7.10-62B47A?style=for-the-badge">
  <img alt="Crucible" src="https://img.shields.io/badge/servidor-Crucible-8A5CF6?style=for-the-badge">
  <img alt="Java 21" src="https://img.shields.io/badge/Java-21-E76F00?style=for-the-badge">
  <img alt="NecroTempus" src="https://img.shields.io/badge/HUD-NecroTempus-4FB3E8?style=for-the-badge">
  <img alt="Kunftig" src="https://img.shields.io/badge/part%C3%ADculas-Kunftig-7CD957?style=for-the-badge">
</p>

---

## ✦ O que é

O **HoshiekyBlock** é um SkyBlock enxuto de propósito: poucos comandos, fáceis de lembrar, e muito capricho no que
o jogador vê e ouve. Cada jogador ganha uma ilha flutuante num mundo de void só para elas, pode chamar amigos para a
equipe e volta para casa quando quiser.

- 🌌 **Mundo de void criado sozinho**, já registrado no Multiverse-Core.
- 🏝️ **Ilha clássica** com árvore e um baú embaixo dela, com o essencial para começar.
- 🎬 **Criação com animação**: a ilha nasce bloco a bloco enquanto uma boss bar mostra cada etapa; depois, uma
  transição em preto, chegada com espiral de luz, pétalas caindo e fanfarra.
- ✉️ **Convites clicáveis**: quem é convidado recebe botões `[ ✔ ACEITAR ]` e `[ ✖ RECUSAR ]` no chat.
- 🧑‍🤝‍🧑 **Jogar junto**: cada um tem a sua ilha e pode entrar na dos amigos; visitas a outras ilhas (que o dono
  pode trancar).
- ⛏️ **Gerador de minérios**: o gerador de pedregulho às vezes faz um minério, melhor a cada nível da ilha.
- 📜 **Missões em etapas**: entregar itens dá prêmios; cada etapa terminada sobe o gerador e pode liberar crafts
  travados (bom para segurar os mods até o jogador passar pelo começo vanilla).
- 🌋 **Lava salva**: se a lava inicial vira obsidiana sem querer, um holograma avisa que um balde vazio a traz de
  volta.
- 🌀 **Teleporte com carga**: alguns segundos parado, com boss bar e espiral de portal; andar ou levar dano cancela.
- 🛡️ **Proteção automática**: só a equipe mexe na ilha. Ninguém constrói entre as ilhas.
- 💾 **Seguro**: cada ilha num arquivo, gravado em segundo plano sem nunca deixar arquivo pela metade; se o servidor
  desligar no meio de uma criação, a ilha é terminada antes de desligar.

## 🏝️ A ilha padrão

<p align="center">
  <img src="docs/ilha-padrao.png" alt="Ilha padrão" width="360">
</p>

Uma ilha redonda de grama sobre terra e pedra (com bedrock no fundo), um carvalho, flores, um pouco de areia para
o cacto e o **baú embaixo da árvore**. O jogador chega olhando para o baú.

| No baú | |
|---|---|
| 🪣 Balde de lava | 🧊 2 gelos (viram água) |
| 🍉 Fatia de melancia | 🎃 Semente de abóbora |
| 🎋 Cana-de-açúcar | 🌵 Cacto |
| 🍄 Cogumelo vermelho e marrom | 🌳 Muda de carvalho |
| 🦴 3 farinhas de osso | 🍞 3 pães |

O modelo é um arquivo de texto (`modelos/padrao.yml`) que dá para editar: veja [Modelos de ilha](#-modelos-de-ilha).

## 💬 Comandos

| Comando | O que faz |
|---|---|
| `/ilha` | Abre o painel da ilha (passe o mouse nos comandos para ver a explicação, clique para usar). |
| `/ilha criar` | Cria a sua ilha. |
| `/ilha casa [dono]` | Leva você para a sua ilha, ou para a de um amigo com o nome dele (fique parado alguns segundos). |
| `/ilha equipe [dono]` | Mostra a equipe: o dono, os membros, quem está online e se as visitas estão abertas. |
| `/ilha missoes` | Painel da etapa atual: o progresso de cada missão, o que falta (mouse em cima) e as chances do gerador; clique numa missão para entregar. |
| `/ilha visitar <jogador>` | Vai até a ilha de outro jogador só para olhar (visitantes não mexem em nada). |
| `/ilha adicionar <jogador>` | Convida um jogador online para a equipe (mesmo que ele já tenha a ilha dele). |
| `/ilha remover <jogador>` | Tira um membro da equipe (só o dono). |
| `/ilha transferir <membro>` | Passa a ilha para um membro; o antigo dono continua na equipe (só o dono, pede confirmação). |
| `/ilha trancar` | Fecha ou abre a ilha para visitas; ao fechar, os visitantes vão para o spawn (só o dono). |
| `/ilha sair [dono]` | Sai da ilha de um amigo em que você é membro (pede confirmação; a sua ilha continua sua). |
| `/ilha definircasa` | Muda o ponto de chegada da ilha para onde você está (só o dono). |

`aceitar` e `recusar` existem, mas o jogador nem precisa decorar: são os botões do convite.
Atalhos: `/is`, e cada subcomando também aceita o nome em inglês (`create`, `home`, `add`, `remove`, `leave`...).

**Para a staff** — `/hoshiekyblock` (ou `/hb`): `status`, `info <jogador>`, `ir <jogador>` (visitar a ilha de
alguém), `gerador <jogador> [nível]` (ver ou mudar o nível do gerador) e `recarregar`.

## 🔑 Permissões

| Permissão | Padrão | Para quê |
|---|---|---|
| `hoshiekyblock.ilha` | todos | Usar o `/ilha`. |
| `hoshiekyblock.espera.ignorar` | ninguém | Ir para a ilha sem os segundos de espera. |
| `hoshiekyblock.admin` | OP | Usar o `/hoshiekyblock`. |
| `hoshiekyblock.admin.protecao` | OP | Construir em qualquer lugar do mundo das ilhas. |
| `hoshiekyblock.admin.visitar` | OP | Visitar ilhas trancadas. |
| `hoshiekyblock.admin.crafts` | OP | Fabricar itens travados pelas missões. |

## 🚀 Instalação

1. Coloque o `HoshiekyBlock-x.y.z.jar` na pasta `plugins/`.
2. Ligue o servidor.

Pronto: o mundo `hoshieky_ilhas` é criado vazio e registrado no Multiverse-Core com o gerador `HoshiekyBlock`.
Nada mais é obrigatório.

| Opcional | Para quê |
|---|---|
| **NecroTempus** (mod, servidor e cliente) | Títulos, action bar e boss bar. Sem ele, os títulos vão para o chat. |
| **Kunftig** (mod) | Partículas modernas (`END_ROD`, pétalas de cerejeira...) e o holograma da obsidiana. Sem ele, as partículas do 1.7.10 e o aviso pelo chat. |
| **Multiverse-Core** | `/mv tp`, `/mvm set` e o resto no mundo das ilhas. Sem ele, o plugin carrega o mundo sozinho. |

> **GriefPreventionPlus:** desligue-o no mundo das ilhas (`hoshieky_ilhas` em `GriefPrevention.Claims.DisabledWorlds`,
> no `plugins/GriefPreventionData/config.yml`). Com ele ligado, a opção `LimitSkyTrees` faz as mudas sumirem e
> voltarem para o inventário. As ilhas já são protegidas por este plugin, e ele avisa no console se faltar isso.

O plugin é detectado e se adapta sozinho: no console aparece, por exemplo,
`partículas: Kunftig; HUD: NecroTempus; Java 21`.

> Vault, WorldEdit, WorldGuard e os demais plugins do servidor não são necessários e não atrapalham.
> O mundo usa `generateBlockSections`, o mesmo caminho do AkashicVoidGenerator, compatível com o EndlessIDs.

## ⚙️ Configuração

Os arquivos ficam em `plugins/HoshiekyBlock/`; depois de editar, `/hb recarregar`.

| Arquivo | O que tem |
|---|---|
| `config.yml` | Mundo, altura e distância das ilhas, limite de membros, segundos de espera, efeitos ligados. |
| `mensagens.yml` | Todo texto que o jogador vê, com cores `&`. Uma mensagem vazia não é enviada. |
| `modelos/padrao.yml` | O desenho da ilha e os itens do baú. |
| `dados/ilhas/*.yml` | Uma ilha por arquivo (dono, membros, ponto de chegada). |

Os pontos principais do `config.yml`:

```yaml
ilhas:
  altura: 100          # y da superfície das ilhas
  distancia: 400       # entre o centro de uma ilha e o da vizinha
  raio-protecao: 75    # tamanho da área protegida de cada ilha
  limite-membros: 4    # além do dono
teleporte:
  espera-segundos: 3
gerador:
  niveis:              # chance (%) de cada minério no lugar do pedregulho, por nível
    1: {COAL_ORE: 3, IRON_ORE: 1}
obsidiana:
  balde-devolve-lava: true   # balde vazio na obsidiana da ilha devolve a lava
  holograma: true            # holograma explicando isso quando a lava vira obsidiana
```

As missões ficam em `missoes.yml`: etapas em ordem, cada uma com missões (o que entregar e a recompensa) e o nível
do gerador ao terminar. Em `travas`, um item só pode ser fabricado no mundo das ilhas depois de uma etapa:

```yaml
etapas:
  1:
    nome: "Primeiros Passos"
    gerador: 2
    missoes:
      pedra:
        nome: "Pedreiro"
        entregar: {COBBLESTONE: 64}
        recompensa: {itens: {IRON_INGOT: 2}, xp: 20}
travas:
  "exnihilo:sifting_table": 3
```

O `missoes.yml` de fábrica abre o Ex Nihilo aos poucos: o básico de madeira na etapa 1, o cadinho na 2, o Ex Compressum
manual na 3 e a automação (Ex Astris, peneiras automáticas, bonecas) na 4. Para
que eles não existam nos mundos normais, há uma configuração pronta do MirrorProgress em
[`extras/mirrorprogress`](extras/mirrorprogress/LEIA-ME.md).

> A `distancia` e a `altura` ficam **travadas** depois que a primeira ilha existe (em `dados/grade.yml`): mudar a
> distância depois tiraria a proteção do lugar das ilhas. O console avisa se alguém tentar.

## 🧱 Modelos de ilha

Cada camada é uma fatia vista de cima, da mais funda para a mais alta; cada letra é um bloco da paleta, `.` é ar e
`@` é onde o jogador chega.

```yaml
paleta:
  'g': GRASS
  'L': LOG
  'C': CHEST:5        # baú virado para o leste
centro: { x: 5, z: 5 }
superficie: 4         # a camada que fica na altura das ilhas
bau:
  - "LAVA_BUCKET"
  - "ICE 2"
camadas:
  - |
    ...ggg...
    ..ggggg..
```

Blocos de mods: use o id numérico (ou o nome que o Crucible dá ao material). Se o modelo tiver um erro, o console diz exatamente onde
(`camada 3, linha 5, coluna 7: 'x' não está na paleta`) e o plugin usa o modelo padrão até ser corrigido.
Para ver o desenho antes de colocar no servidor:

```bash
python3 scripts/render-ilha.py plugins/HoshiekyBlock/modelos/meu-modelo.yml previa.png
```

## 🎬 Os efeitos

| Momento | O que o jogador vê e ouve |
|---|---|
| `/ilha criar` | Título *Criando sua ilha*, runas de encantamento ao redor, acorde de notas; boss bar segmentada com as etapas *Erguendo a rocha → Cobrindo de grama → Plantando a árvore*. |
| Ilha pronta | Tela escurece, chegada com explosão de faíscas, espiral dupla de luz, anel de portal, pétalas sobre a ilha, *level up* e fanfarra em arpejo. |
| `/ilha casa` | Boss bar roxa esvaziando, espiral de portal que se fecha, uma nota mais aguda a cada segundo; ao chegar, anel de portal e brilho. |
| Convite | Título *Convite de ilha*, botões no chat, notas musicais sobre a cabeça. |
| Entrou na equipe | Faíscas, coração, fanfarra; o resto da equipe ouve um aviso. |
| Removido ou saiu | Fumaça e uma linha de baixo descendo. |
| Andou por aí | *Você entrou na ilha de Fulano* na action bar. |
| Tentou mexer no que não é seu | Aviso na action bar e fumaça no bloco. |
| Gerador fez um minério | Brilho no bloco; num minério raro (diamante, esmeralda), faíscas, duas notas e aviso na action bar para a equipe perto. |
| Lava virou obsidiana | Holograma em cima da obsidiana, faíscas roxas e uma nota; com o balde vazio, a obsidiana derrete em lava e chamas. |
| Juntou um item de missão (minerando, fabricando, da fornalha, de um baú...) | Progresso na action bar: *✦ Lenhador │ ■■■■■□□□□□ 14/32 Tronco*; a cada quarto do caminho, uma nota mais aguda. |
| Juntou os itens de uma missão | Aviso no chat com botão `[entregar]`, na action bar e um som (uma vez por missão). |
| Missão completa | Acorde de notas, anel de faíscas verdes e aviso na action bar; a equipe online recebe um aviso. |
| Etapa completa | Título *Etapa completa* para a equipe toda; onda de choque dourada no chão, três fitas de luz subindo em espiral até explodirem numa esfera de faíscas, fogos de artifício em volta e uma coroa dourada girando; fanfarra, acorde e estouros; e um cartão centralizado no chat com o novo nível do gerador e os crafts liberados. |
| Craft travado | O resultado não aparece e a action bar diz em que etapa ele abre. |
| `/ilha transferir` | O novo dono recebe o título *A ilha é sua!* e uma fanfarra. |

## 🛠️ Para desenvolvedores

Gradle com Java 21 (o servidor de produção roda Java 21):

```bash
./gradlew build
```

O jar sai em `build/libs/`. O `build` roda os testes (grade em espiral, modelos, arquivos de ilha, textos...).

- **API do servidor**: `libs/crucible-api-*.jar` é a API do Bukkit tirada do `server.jar` de produção, com os
  backports do Crucible (`sendTitle`, `BossBar`, `Particle`, action bar). Para atualizar:
  `scripts/extract-crucible-api.sh <server.jar>`.
- **Kunftig**: `libs/kunftig-api-*.jar` é compilado no mesmo commit do mod de produção, para nunca chamar algo que o
  servidor não tem: `scripts/build-kunftig-api.sh <repositório Kunftig> <commit>`.
- **Teste num servidor de verdade**: `scripts/teste-servidor/` tem bots que entram num Crucible e usam todos os
  comandos, e um verificador que confere bloco a bloco as ilhas gravadas no mundo.

```
src/main/java/com/akashic/hoshiekyblock/
├── HoshiekyBlockPlugin.java   liga tudo; recarregar
├── grid/        espiral das ilhas e a grade (matemática pura, testada)
├── blueprint/   leitura e validação dos modelos de ilha
├── island/      ilhas, registro, gravação, criação animada e as ações do /ilha
├── teleport/    teleporte com carga e busca de lugar seguro
├── invite/      convites com prazo
├── fx/          títulos, boss bar, action bar, partículas (Kunftig ou Crucible) e sons
├── command/     /ilha e /hoshiekyblock
├── listener/    proteção e eventos de jogador
├── world/       mundo de void e Multiverse
└── text/        cores, centralização no chat e botões clicáveis
```

<p align="center"><sub>Feito para a Rede Akashic ✦</sub></p>
