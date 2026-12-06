# Ex Nihilo e família só no SkyBlock (MirrorProgress)

Arquivos de configuração do MirrorProgress para que o Ex Nihilo, o Ex Compressum e o Ex Astris **não sejam fabricados
nem usados** nos mundos normais (grupo `padrao`), só no SkyBlock (grupo `skyblock`). Os nomes dos itens foram tirados
dos jars Ex Nihilo 1.38-52, Ex Compressum 1.2.0 e Ex Astris 1.16-36-evernife-v1.

Os crafts por grupo precisam do MirrorProgress com o commit `d79ba5d` (branch `codex/restricao-leve`).

1. Copie `crafts/padrao/exnihilo.zs` para `plugins/MirrorProgress/crafts/padrao/exnihilo.zs`.
2. Cole o conteúdo de `bloqueios-padrao.yml` dentro de `bloqueios:` no `plugins/MirrorProgress/config.yml`.
3. No `plugins/MirrorProgress/mensagens.yml`, troque `bloqueio.usar` por uma frase geral, por exemplo
   `"&cIsso não funciona neste mundo."` (a frase de fábrica fala de itens compartilhados).
4. `/mp recarregar` e veja o console: um item que o servidor não conhece aparece lá. Apague só essa linha.

No SkyBlock, o HoshiekyBlock abre esses itens aos poucos, conforme a ilha termina as etapas das missões (seção
`travas` do `missoes.yml`): o básico na etapa 1, o cadinho na 2, o Ex Compressum na 3 e a automação na 4.
