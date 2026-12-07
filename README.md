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
o jogador vê e ouve. Cada jogador ganha uma ilha flutuante num mundo de void só para elas, pode chamar amigos para o
time (jogar junto) ou como ajudantes, e volta para casa quando quiser.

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
- 🔥 **Nether e End das ilhas**: cada ilha tem um pedaço do Nether e do End, em mundos vazios (sem fortalezas,
  cidades do End, dragão nem estruturas de mods), liberados pelas missões. Um portal de obsidiana na ilha leva ao
  Nether; a ilha do Nether tem a moldura do portal do End.
- 🌋 **Lava salva**: se a lava inicial vira obsidiana sem querer, um holograma avisa que um balde vazio a traz de
  volta.
- 💬 **Chat caprichado**: painéis e cartões centralizados com as larguras reais das letras do cliente 1.7.10, e
  mensagens longas quebradas entre palavras (nunca cortadas no meio).
- 🌀 **Teleporte com carga**: alguns segundos parado, com boss bar e espiral de portal; andar ou levar dano cancela.
- 🛡️ **Proteção automática**: só o time e os ajudantes mexem na ilha. Ninguém constrói entre as ilhas.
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
| `/ilha time [lista]` | Mostra o time e os ajudantes, quem está online e se as visitas estão abertas. |
| `/ilha time add <jogador>` | Chama um jogador para o **time**: jogam juntos e o progresso é um só. Se ele tiver ilha, é avisado em vermelho que ela será apagada (ou passada ao time dela) e precisa confirmar (só o dono). |
| `/ilha time remover <jogador>` | Tira alguém do time (só o dono). |
| `/ilha missoes` | Painel da etapa atual: o progresso de cada missão, o que falta (mouse em cima) e as chances do gerador; clique numa missão para entregar. |
| `/ilha desafios` | Desafios que voltam (todo dia, toda semana): entregue itens, ganhe o prêmio; clique num desafio para entregar. |
| `/ilha nivel [jogador]` | Conta os blocos da ilha e mostra o nível, quanto falta para o próximo e os blocos que mais valem. |
| `/ilha top` | O ranking das 10 ilhas de nível mais alto; clique numa para visitar. |
| `/ilha bioma` | Escolhe o bioma da ilha (chuva, neve, cor da grama, mobs); novos biomas abrem com as missões (só o dono). |
| `/ilha visitar <jogador>` | Vai até a ilha de outro jogador só para olhar (visitantes não mexem em nada). |
| `/ilha adicionar <jogador>` | Chama um **ajudante**: ele pode construir na sua ilha e continua com a dele; o progresso não é dividido. |
| `/ilha remover <jogador>` | Tira um ajudante. |
| `/ilha transferir <jogador>` | Passa a ilha para alguém do time; o antigo dono continua no time (só o dono, pede confirmação). |
| `/ilha trancar` | Fecha ou abre a ilha para visitas; ao fechar, os visitantes vão para o spawn (só o dono). |
| `/ilha sair [dono]` | Sai de uma ilha (pede confirmação). O dono que sai passa a ilha para o time; se ele estiver sozinho, a ilha é apagada. |
| `/ilha definircasa` | Muda o ponto de chegada da ilha para onde você está (só o dono). |

`aceitar` e `recusar` existem, mas o jogador nem precisa decorar: são os botões do convite.
Atalhos: `/is`, e cada subcomando também aceita o nome em inglês (`create`, `home`, `add`, `remove`, `leave`...).

**Para a staff** — `/hoshiekyblock` (ou `/hb`): `status`, `info <jogador>`, `ir <jogador>` (visitar a ilha de
alguém), `gerador <jogador> [nível]` (ver ou mudar o nível do gerador), `apagar <jogador> confirmar` (apaga a ilha) e
`recarregar`.

**Embaixo do nome**: com o TAB e o PlaceholderAPI, os jogadores mostram a etapa da ilha embaixo do nome, só no
SkyBlock. A configuração e a lista de placeholders (`%ilha_etapa%`, `%ilha_nivel%`, `%ilha_gerador%`, `%ilha_cargo%`...) estão em
[`extras/tab`](extras/tab/LEIA-ME.md).

**MirrorProgress**: o grupo do SkyBlock precisa ter também `"hoshieky_ilhas/*"` (o Nether e o End das ilhas), ou o
portal da ilha troca o inventário pelo do mundo principal. O console avisa quando falta.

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
| **Ex Nihilo** e família (mods) | As travas de craft do `missoes.yml` de fábrica. Sem eles, as travas desses itens são ignoradas (uma linha no console). |

> **Nether e End:** os mundos `hoshieky_ilhas/dimensions/nether` e `hoshieky_ilhas/dimensions/the_end` também são
> criados sozinhos, dentro da pasta do mundo das ilhas, e registrados no Multiverse-Core. Para não tê-los, ponha
> `ativo: false` em `dimensoes` no `config.yml` antes de ligar o servidor.

> **GriefPreventionPlus:** desligue-o nos mundos das ilhas (`hoshieky_ilhas`, `hoshieky_ilhas/dimensions/nether` e
> `hoshieky_ilhas/dimensions/the_end` em `GriefPrevention.Claims.DisabledWorlds`, no
> `plugins/GriefPreventionData/config.yml`). Com ele ligado, a opção `LimitSkyTrees` faz as mudas sumirem e
> voltarem para o inventário. As ilhas já são protegidas por este plugin, e ele avisa no console se faltar isso.

O plugin é detectado e se adapta sozinho: no console aparece, por exemplo,
`partículas: Kunftig; HUD: NecroTempus; Java 21`.

> Vault, WorldEdit, WorldGuard e os demais plugins do servidor não são necessários e não atrapalham.
> O mundo usa `generateBlockSections`, o mesmo caminho do AkashicVoidGenerator, compatível com o EndlessIDs.

## ⚙️ Configuração

Os arquivos ficam em `plugins/HoshiekyBlock/`; depois de editar, `/hb recarregar`.

Ao trocar o jar por uma versão nova, o `config.yml` e o `mensagens.yml` antigos são atualizados sozinhos: as opções e
os textos novos entram (com as explicações), tudo o que você já tinha mudado continua igual, e o arquivo anterior fica
guardado em `antigos/`. As chances do gerador só mudam se você nunca tiver mexido nelas.

| Arquivo | O que tem |
|---|---|
| `config.yml` | Mundo, altura e distância das ilhas, limite de membros, segundos de espera, efeitos ligados. |
| `dados/apagadas/*.yml` | As ilhas apagadas (quem, quando e por quê). Os blocos não voltam. |
| `mensagens.yml` | Todo texto que o jogador vê, com cores `&`. Uma mensagem vazia não é enviada. |
| `modelos/padrao.yml` | O desenho da ilha e os itens do baú. |
| `modelos/nether.yml`, `modelos/end.yml` | As ilhas do Nether e do End. |
| `missoes.yml` | As etapas, as missões e as travas de craft. |
| `desafios.yml` | Os desafios que voltam: o que pedem, o prêmio, a recarga e a etapa que os abre. |
| `biomas.yml` | Os biomas que o dono pode escolher, a etapa que abre cada um, o custo e a recarga. |
| `niveis.yml` | Quanto vale cada bloco no nível da ilha, os limites e de quanto em quanto tempo recalcula. |
| `dados/ilhas/*.yml` | Uma ilha por arquivo (dono, centro, time, ajudantes, ponto de chegada, visitas, gerador, missões feitas, dimensões construídas). |

Os pontos principais do `config.yml`:

```yaml
ilhas:
  altura: 100          # y da superfície das ilhas
  distancia: 400       # entre o centro de uma ilha e o da vizinha
  raio-protecao: 75    # tamanho da área protegida de cada ilha
  limite-membros: 4    # time + ajudantes, além do dono
teleporte:
  espera-segundos: 3
gerador:
  niveis:              # chance (%) de cada minério no lugar do pedregulho, por nível
    1: {COAL_ORE: 8, IRON_ORE: 4}
obsidiana:
  balde-devolve-lava: true   # balde vazio na obsidiana da ilha devolve a lava
  holograma: true            # holograma explicando isso quando a lava vira obsidiana
dimensoes:
  nether: {ativo: true, modelo: nether, etapa: 2}   # etapa das missões que libera (0 = desde o começo)
  end: {ativo: true, modelo: end, etapa: 4}
```

### 🔥 Nether e End

Cada ilha tem um pedaço do Nether e do End, no mesmo x/z da ilha, em mundos de void próprios: sem fortaleza, cidade
do End, dragão ou estrutura de mod. A ilha de cada dimensão é construída (com a mesma animação da criação) na primeira
vez que alguém do time vai até lá.

- **Nether** (etapa 2): monte um portal de obsidiana na ilha e acenda. O Crucible de produção não acende portais fora
  do mundo principal (`allowNetherPortal: false`); nos mundos das ilhas, quem acende é o plugin. Dois segundos dentro
  do portal e o jogador atravessa. A ilha do Nether já vem com um portal aceso de volta.
- **End** (etapa 4): a ilha do Nether tem a moldura do portal do End, vazia. Com um olho do End em cada um dos 12
  blocos, o portal abre. O End tem um portal de volta para a casa da ilha. (Blazes e endermen saem das bonecas do
  Ex Nihilo, que dão as varas e as pérolas dos olhos.)
- A proteção, a equipe e as visitas valem igual nas três: quem não pode entrar na ilha não passa pelo portal dela.
  Itens e mobs não atravessam portais, e quem morre no Nether ou no End renasce na ilha.
- Quando ninguém está no Nether ou no End, o servidor descarrega esse mundo para poupar memória; o plugin o carrega de
  novo sozinho quando alguém volta.

### ⛏️ Gerador de minérios

Água e lava fazem pedregulho, como sempre; às vezes, no lugar dele, sai um minério. As chances dependem do nível do
gerador da ilha (`gerador.niveis`, níveis 1 a 4). Toda ilha começa no nível 1 e sobe ao terminar as etapas das missões;
a staff muda com `/hb gerador <jogador> [nível]`. As chances aparecem com o mouse em cima do nível, no `/ilha missoes`.

### 🔁 Desafios

Além das missões (uma vez só), a ilha tem desafios que voltam: entregar 256 pedregulhos por 4 barras de ferro todo
dia, 4 blocos de ferro por 2 diamantes toda semana... Como as missões, são da ilha: quando alguém do time faz um, ele
espera a próxima volta para o time todo. Cada desafio abre numa etapa das missões.

```yaml
reinicio: "00:00"           # hora em que os diários voltam (os semanais, na segunda)
fuso: America/Sao_Paulo
desafios:
  ferreiro:
    nome: "Ferreiro"
    etapa: 3                # abre depois da etapa 3 das missões (0 = desde o começo)
    recarga: semanal        # diario, semanal ou horas (12h)
    limite: 0               # vezes no total (0 = sem limite)
    entregar: {IRON_BLOCK: 4}
    recompensa: {itens: {DIAMOND: 2}, xp: 100}
```

### 🌿 Biomas

O dono escolhe o bioma de toda a área da ilha em `/ilha bioma`: muda a chuva e a neve, a cor da grama, das folhas e
da água, e os mobs que nascem. Planícies e Floresta desde o começo; Taiga e Pântano na etapa 1; Deserto, Selva e
Savana na 2; Floresta escura, Mesa e Taiga nevada na 3; Ilha de cogumelos (sem monstros, custa cogumelos) na 4.
A troca não trava o servidor: os pedaços carregados mudam aos poucos e os outros mudam quando carregam.

```yaml
recarga-minutos: 10
biomas:
  nevada:
    bioma: COLD_TAIGA     # nome do Bukkit
    nome: "Taiga nevada"
    descricao: "Neva! A água ao ar livre congela."
    etapa: 3
    cor: "#DCEFFF"        # das partículas da troca
    custo: {}             # itens (opcional)
```

### 🏆 Nível e ranking

O nível vem dos blocos da ilha (na área protegida, com o Nether e o End dela). Cada bloco vale os pontos do
`niveis.yml`; a cada 100 pontos (`pontos-por-nivel`), a ilha sobe um nível. A ilha que o jogador ganha ao criar não
conta: toda ilha nova começa no nível 0. Água, lava e plantas que crescem sozinhas não valem nada, e os blocos que o
gerador faz de graça (pedregulho, pedra) têm limite.

```yaml
pontos-por-nivel: 100
recarga-segundos: 60      # entre dois /ilha nivel da mesma ilha
recalcular-minutos: 20    # as ilhas de quem está online são recontadas sozinhas (0 desliga)
outros-blocos: 1          # blocos fora da lista (de mods, por exemplo)
blocos:
  DIAMOND_BLOCK: 300
  exnihilo:sifting_table: 5   # nome do mod também vale
limites:
  COBBLESTONE: 2000           # só os primeiros 2000 contam
```

A contagem não trava o servidor: o plugin copia alguns pedaços do mundo por tick e conta fora da thread principal.
Quando a ilha sobe de nível, o time online vê um título e fogos. O ranking (`/ilha top`) usa o último cálculo de cada
ilha; os placeholders `%ilha_nivel%`, `%ilha_pontos%` e `%ilha_posicao%` mostram o mesmo.

### 🌋 Lava salva

Quando a lava vira obsidiana numa ilha, aparece um holograma em cima dela (ou um aviso no chat, sem o Kunftig). Um balde
vazio na obsidiana da sua ilha a derrete de volta em lava. Só vale para obsidiana solta (sem outra obsidiana a até 2
blocos), para ninguém desmontar um portal por engano.

### 📜 Missões

As missões são da ilha: a equipe toda progride junta. As missões ficam em `missoes.yml`: etapas em ordem, cada uma com missões (o que entregar e a recompensa) e o nível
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

> A `distancia` e a `altura` valem para as **ilhas novas** (com `/hb recarregar`); as que já existem ficam onde estão,
> e uma ilha nova nunca fica mais perto que a `distancia` de nenhuma. O `raio-protecao` muda só ao reiniciar, e o
> console avisa e diminui o raio se as ilhas existentes estiverem perto demais para ele.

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
| Portal aceso na ilha | Luz de portal saindo da moldura, faíscas roxas, o zumbido do portal e um *level up*. No portal do End, raios de luz e o rugido do dragão, baixinho. |
| Dentro do portal | Espiral de portal se fechando, uma nota mais aguda a cada segundo; na primeira vez, a boss bar mostra a ilha da dimensão sendo erguida. |
| Chegou pelo portal | Título com o nome da dimensão (*Nether*, *End*, *De volta*), anel de chamas no Nether, raios de luz no End. |
| Lava virou obsidiana | Holograma em cima da obsidiana, faíscas roxas e uma nota; com o balde vazio, a obsidiana derrete em lava e chamas. |
| Juntou um item de missão (minerando, fabricando, da fornalha, de um baú...) | Progresso na action bar: *✦ Lenhador │ ■■■■■□□□□□ 14/32 Tronco*; a cada quarto do caminho, uma nota mais aguda. |
| Juntou os itens de uma missão | Aviso no chat com botão `[entregar]`, na action bar e um som (uma vez por missão). |
| Missão completa | Acorde de notas, anel de faíscas verdes e aviso na action bar; a equipe online recebe um aviso. |
| Etapa completa | Título *Etapa completa* para a equipe toda; onda de choque dourada no chão, três fitas de luz subindo em espiral até explodirem numa esfera de faíscas, fogos de artifício em volta e uma coroa dourada girando; fanfarra, acorde e estouros; e um cartão centralizado no chat com o novo nível do gerador, os crafts e a dimensão liberados. |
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
  comandos (equipe, convites, morte no void, boss bars, missões, travas com o Ex Nihilo de verdade, Nether e End), e
  um verificador que confere bloco a bloco as ilhas gravadas no mundo.

```
src/main/java/com/akashic/hoshiekyblock/
├── HoshiekyBlockPlugin.java   liga tudo; recarregar
├── grid/        espiral das ilhas e a grade (matemática pura, testada)
├── blueprint/   leitura e validação dos modelos de ilha
├── island/      ilhas, registro, gravação, criação animada e as ações do /ilha
├── teleport/    teleporte com carga e busca de lugar seguro
├── invite/      convites com prazo
├── fx/          títulos, boss bar, action bar, partículas (Kunftig ou Crucible), hologramas e sons
├── generator/   tabela de minérios do gerador
├── mission/     missões, etapas, travas de craft e progresso na action bar
├── config/      leitura do config.yml e do mensagens.yml
├── command/     /ilha e /hoshiekyblock
├── listener/    proteção, visitas, portais, gerador, obsidiana, travas e eventos de jogador
├── world/       mundo de void, Nether e End das ilhas, portais e Multiverse
└── text/        cores, centralização no chat e botões clicáveis
```

<p align="center"><sub>Feito para a Rede Akashic ✦</sub></p>
