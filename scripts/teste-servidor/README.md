# Teste num servidor de verdade

Bots que entram num Crucible 1.7.10 com o HoshiekyBlock e executam todos os comandos, e um verificador que lê os
arquivos do mundo e confere se as ilhas ficaram idênticas ao modelo.

| Arquivo | O que faz |
|---|---|
| `cenario-1.js` | Hoshi cria a ilha, convida o Amigo, Amigo aceita e vai até a ilha, é removido, cria a dele; casa com espera cancelada por movimento; proteção (Hoshi tenta quebrar a grama da ilha do Amigo). Conta partículas, sons e pacotes do NecroTempus recebidos. |
| `cenario-2.js` | (Depois do cenário 1: o Hoshi já tem ilha.) Convite recusado, convite expirado (use `convites.expiracao-segundos: 10`), aceito, `/ilha sair` com confirmação, criação e morte no void, renascendo na própria ilha. |
| `cenario-3.js` | O jogador morre enquanto a ilha é construída e renasce nela. |
| `missoes.js` | Dá itens ao Hoshi e confere a barra de progresso das missões na action bar, o aviso de missão pronta, a entrega das missões da etapa 1 e os efeitos de etapa completa (partículas, sons, fogos). Os pacotes do NecroTempus vêm em gzip. |
| `travas.js` | Com o Ex Nihilo no servidor: a porcelana (travada na etapa 2) não sai na grade do inventário e a action bar diz em que etapa abre; depois de entregar as missões da etapa 2, ela sai. |
| `dimensoes.js` | (Hoshi com a etapa 2 feita.) Monta a moldura de obsidiana na ilha, o plugin acende o portal, atravessa e a ilha do Nether é construída; enche a moldura do End com 12 olhos, o End recusa pela etapa, libera pelo `config.yml` (variável `CONFIG`), entra no End, volta pelo portal do End, vai de novo ao Nether e volta pelo portal do modelo. Começa com as dimensões não construídas (veja o topo do arquivo para zerar). |
| `gerador.js` | (Hoshi com ilha.) OP e no criativo, monta com o WorldEdit uma calha de pedregulho ao lado da ilha, quebra o bloco gerado `VEZES` vezes (padrão 100) em cada nível de `NIVEIS` (padrão `1,2,4`) e mostra quantos minérios saíram. |
| `bossbar.js` | Cria a ilha e usa `/ilha casa`, e confere que o último pacote de cada boss bar é a remoção (nenhuma barra fica presa na tela). |
| `time.js` | (Hoshi com ilha, Amigo sem; variáveis `FIFO` e `CONFIG`.) A ilha nova respeita a `distancia`; ajudante continua com a ilha dele; convite para o time avisa e pede confirmação, a ilha do Amigo vai para `dados/apagadas` e os blocos somem; no time não cria ilha nem chama gente; o dono tira do time; sair sozinho apaga a ilha; `/hb apagar` pede confirmação. |
| `progresso.js` | (Com o MirrorProgress; Amigo sem ilha; `FIFO` e `CONFIG`.) Completa uma missão, junta 20 de 64 pedregulhos, vai ao mundo principal (inventário trocado) e volta por `/ilha casa` e por `/mvtp`: a missão feita e os 20/64 continuam. |
| `nivel.js` | (Amigo com ilha; `FIFO`, `CONFIG` e `LOG`, o `out.log` do servidor.) `/ilha nivel` mostra o painel e grava os pontos, um segundo pedido cai na recarga, oito blocos de diamante sobem a ilha de nível (aviso no chat), `/ilha top` mostra a ilha e `papi parse` dá o nível, os pontos e a posição. Baixa a recarga do `niveis.yml` para 3 s e devolve no fim. |
| `desafios.js` | (Amigo com ilha, sem a etapa 1; `FIFO`, `CONFIG` e `LOG`.) Põe um desafio de teste no `desafios.yml` (id novo a cada vez), confere o painel, a entrega (itens tirados, prêmio, arquivo da ilha), a recarga, um desafio trancado, um com itens faltando, o botão no painel de missões e `%ilha_desafios%`; devolve o arquivo no fim. |
| `biomas.js` | (Amigo dono, sem a etapa 1; `FIFO`, `CONFIG` e `LOG`.) Painel, troca para Floresta (arquivo da ilha, `/hb info` mostra FOREST no centro, chunks reenviados), recarga, bioma trancado, bioma que não existe, `%ilha_bioma%`. Termina em Floresta: reinicie o servidor e rode com `DEPOIS=1` para conferir que o bioma ficou. |
| `fml.js` | O aperto de mão FML (Forge 1.7.10, protocolo 2) que um servidor Forge exige do cliente. |
| `verificar-ilhas.py` | Compara bloco a bloco (id e data) as ilhas gravadas com o modelo, e conta os itens do baú. Conhece os blocos do modelo padrão; para outros, acrescente o id em `IDS`. |
| `region.py` | Leitor mínimo de arquivos `.mca` (Anvil), sem dependências. |

## Montando o servidor de teste

1. O `server.jar` do Crucible de produção, `eula=true`, `online-mode=false`, `server-port=25599`.
2. Em `mods/`: `+unimixins`, `lwjgl3ify` (o Java 21 precisa dele), `omniconfig` (o NecroTempus precisa dele),
   `necrotempus` e `kunftig`. Em `plugins/`: `Multiverse-Core`, `Vault` e o jar do HoshiekyBlock.
3. Na primeira vez o Crucible baixa as bibliotecas. Três vêm de `github.com/juanmuscaria/maven/raw/...`; se essa URL
   for bloqueada na sua rede, baixe-as de `raw.githubusercontent.com/juanmuscaria/maven/master/` (o
   `server-1.7.10.jar` e o `KImagine` ficam em `ThermosLibs/`) e grave ao lado de cada jar um `.md5` com o hash.
   O LuckPerms de produção usa MySQL: no teste, ponha `storage-method: h2`.
4. Rode com a entrada do console num FIFO, para os cenários poderem mandar comandos:
   ```bash
   mkfifo console.fifo && (sleep infinity > console.fifo &) && java @java9args.txt -jar server.jar nogui < console.fifo
   ```
5. Deixe o mundo em paz e de dia (`difficulty 0`, `time set 1000`, `gamerule doDaylightCycle false`, e
   `difficulty: PEACEFUL` no `worlds.yml` do Multiverse): bots parados no spawn morrem para zumbis à noite, e um
   jogador morto não pode ser teleportado.

## Rodando

```bash
npm install
```

```bash
FIFO=/caminho/console.fifo node cenario-1.js cenario-1.log
```

Pare o servidor (o Minecraft só grava os chunks ao salvar) e confira as ilhas:

```bash
python3 -I verificar-ilhas.py <servidor>/world/hoshieky_ilhas/region ../../src/main/resources/modelos/padrao.yml 400,0 400,400
```

Com um mundo novo e `distancia: 400`, as ilhas seguem a espiral: a 1ª em `400,0`, a 2ª em `400,400`, a 3ª em `0,400`, a 4ª em `-400,400`. O centro de cada uma está no arquivo dela (`centro:`) e no `/hb info`.
