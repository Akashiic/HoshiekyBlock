# HoshiekyBlock: context for whoever works in this repository

SkyBlock Bukkit plugin for the production **Crucible 1.7.10** server (Java 21), Portuguese-facing. Scope is kept
small on purpose (the owner asked for few commands and a lot of polish): a void world, `/ilha criar | casa | equipe | missoes | desafios | nivel | top | bioma | visitar | trancar | transferir |
adicionar | remover | sair | definircasa` (`aceitar`/`recusar` are the invite's buttons), protection, and effects
(title, boss bar, action bar, particles, sound) on every action.

## Facts that are not obvious from the code

* **Bukkit API**: compiled against `libs/crucible-api-*.jar`, extracted from the production `server.jar`
  (`scripts/extract-crucible-api.sh`). Crucible backports `Player#sendTitle`, `Bukkit.createBossBar`,
  `Player#spawnParticle(Particle, ...)` and `spigot().sendMessage(ChatMessageType.ACTION_BAR, ...)`; the **NecroTempus**
  mod draws them on the client. NecroTempus registers its Bukkit side after plugins enable, so it is detected by its
  API classes, not the plugin list (`HoshiekyBlockPlugin#necroTempusPresent`).
* **NecroTempus 2.1.0 boss bars**: `BossBar#removeAll()` clears its player list before sending the removal, so the
  removal reaches nobody and bars pile up on the client (reported in game, reproduced with
  `scripts/teste-servidor/bossbar.js`). `fx/Hud` keeps its own viewer list and calls `removePlayer` for each; never
  use `removeAll`/`setVisible(false)` to hide a bar. NecroTempus also never forgets a bar's UUID, so closed bars are
  pooled and reused.
* **Kunftig** (`libs/kunftig-api-*.jar`) is built at the commit of the production mod (8349814, API 13) with
  `scripts/build-kunftig-api.sh`, so nothing newer is called. It is optional: `fx/Particles` checks the class
  exists before touching `KunftigParticleEngine`, and falls back to Crucible particles (colored dust uses the 1.7.10
  count-0 trick).
* **Java 21 bytecode is fine on production** (Expeditions already ships it). `-Xlint:all -Werror`: deprecated 1.7.10
  calls (block ids, `setTypeIdAndData`) need a local `@SuppressWarnings("deprecation")` with the reason.
* **EndlessIDs** (production: 1.7.4 with ChunkAPI, under RFB) throws `UnsupportedOperationException` ("A mod that is
  incompatible with EndlessIDs...") whenever the vanilla block array is read, and `CraftChunk#getChunkSnapshot` reads
  it: island levels retried that every tick and filled the production log. Blocks are read with `world/ChunkBlocks`
  (the section getters EndlessIDs rewrites, by reflection with Crucible's SRG names; Bukkit snapshot as fallback), and a
  chunk that fails is dropped, never retried. The biome array is forbidden too (`World#setBiome` writes it):
  `world/ChunkBiomes` writes EndlessIDs' own `ChunkBiomeHook#getBiomeShortArray` (`short[256]`, `z << 4 | x`, the
  biome id) and marks the chunk changed; reading biomes with `World#getBiome` is fine. A test server with EndlessIDs needs `-Dfml.queryResult=confirm` (ChunkAPI
  asks before converting the world; when Maven Central answers 429, put fastutil 8.5.18 in `~/.m2/repository`),
  and players crash it without the Bukkit-EndlessIDs compat plugin, so test from
  the console.
* **Distant Horizons** (production, 1.7.10 port 0.1.19) generates chunks far around players through the server's own
  chunk provider, so every one of them ran the mods' world generators below: that is how terrain and structures
  spread over the island Nether. Netherlicious replaces provider type -1 (`NetherWorldProvider`), but its own world
  generators check dimension -1 and the island worlds keep the plugin's generator, so it only changes their biomes.
* **Mods' world generators** (Forge `IWorldGenerator`) run on every new chunk of every world after the chunk
  generator (Crucible's `GameRegistry.generateWorld` iterates `worldGenerators`), so mods that only check "nether/end
  provider" built terrain and structures in the island Nether. `world/ModWorldGen` replaces each one in `GameRegistry`
  with a proxy that skips the island worlds (checked again every minute for late ones, originals put back on disable).
  Crucible's per-world `worldgen-<mod>-<Class>` switch is keyed by class name and cached for the first world only; the
  proxy asks it itself for the original class. Checked on the test server with a fake generator (glowstone in every
  new chunk: 16 of 16 in `world`, none in the island worlds; all three without the proxy).
* **Void world**: `generateBlockSections`, not `generate` (EndlessIDs; same choice as AkashicVoidGenerator). The plugin
  `loadbefore: [Multiverse-Core]` and creates the world in `onEnable`, then registers it in Multiverse one tick later.
  A bedrock block sits under the world spawn (cell 0 is never an island).
* **Placement**: every island stores its own center (`centro.x/y/z`, file format 2). A new island takes the first
  spiral cell (`IslandPlacer`, `SpiralGrid.position(N) * distancia`, cell 0 reserved) whose Chebyshev distance to every
  island, and to every island still being erased, is at least `distancia`; so changing `distancia`/`altura` (applied
  on `/hb recarregar`) moves only new islands. `raio-protecao` is global, read at startup only, and cut down with a
  warning when existing islands are too close for it. Format 1 files (no center) are converted with the old
  `dados/grade.yml` spacing/height. Index numbers are never reused (`nextIndex = max + 1`, deleted ones reserved).
* **1.7.10 chests re-orient when placed** (they face away from a solid neighbor present at that moment), so
  `CreationSequence#place` puts the model's data back after `setTypeIdAndData`. Grass under a log turns to dirt by
  itself; the default model already has dirt there.
* **Team vs helpers**: a player has at most one island of their own, owned or as a team member
  (`IslandRegistry#main`; `/ilha time add`, shared missions and generator). Helpers (`/ilha adicionar`,
  `IslandRegistry#helping`) only build and keep their own island. Joining a team gives up the player's own island:
  it passes to its first team member, or is deleted, after a warning and `/ilha aceitar confirmar`. Only the owner
  manages the team. Old format-1 members became helpers, except one with no island of their own who belonged to a
  single island: they went to that team (`promoteOldMembers`). `/ilha casa` and `/ilha sair` take an optional owner
  name and show buttons when the choice is ambiguous.
* **Deletion** (`IslandEraser`): an island left empty, given up to join a team, or removed with `/hb apagar` leaves
  the registry at once; its file goes to `dados/apagadas/` (`apagada.em`, `apagada.motivo`, `apagada.limpa`) and the
  blocks (Nether/End pieces too) are cleared a few thousand per tick, containers emptied first, never-generated
  chunks skipped. Unfinished erasures resume at startup. Players have no delete command.
* **Nether and End** (`world/Dimension`, `island/DimensionService`, `listener/PortalListener`): void worlds named
  `<island world>/dimensions/nether|the_end` (Crucible accepts the nested name; it numbers the dimensions itself,
  e.g. 7 and 8, never -1/1). An island's nether/end island is built the first time someone crosses, at the same x/z
  (`dimensoes.construidas`), from `modelos/nether.yml`/`end.yml`; each opens at a mission stage
  (`dimensoes.<d>.etapa`). Vanilla portals are cancelled in these worlds and the plugin routes players itself.
  Production has `allowNetherPortal: false`, so `PortalListener` lights the obsidian frame itself, and fills the end
  frame when the 12th eye goes in. End portal blocks remove themselves outside dimension 0 unless the static
  `BlockEndPortal.field_149948_a` is true while placing (`world/EndPortals`, reflection).
  Forge unloads a nether/end world nobody is in (`DimensionManager.shouldLoadSpawn` is false for those providers
  when `keepSpawnInMemory` is off, as on production); the old `World` then makes Crucible build an empty
  `DIM<id>` world in the main world folder. `IslandWorld#world()` loads it back by name, and worlds are compared by
  name (`IslandWorld#is`). Both dimension worlds also need to be in GriefPreventionPlus `DisabledWorlds`.
  The owner may delete a dimension world's folder (done on production after mods had filled it with terrain): a world
  whose `level.dat` did not exist at load (`IslandWorld#created`) makes every island forget that piece, so it is built
  again on the next crossing. A player who logged out in the deleted world comes back at the main world's spawn
  (Crucible: the recreated world has another UUID); one who joins over the void in an island world is sent to their
  island (`PlayerListener#rescueFromVoid`). Checked with `scripts/teste-servidor/dimensoes.js` and `vazio.js`.
* **Visits**: `Island#locked` (saved as `visitas-trancadas`) closes an island to non-team players; `VisitGuard`
  cancels moves and teleports into it, and locking sends the visitors on it to the spawn.
* **Obsidian**: 1.7.10 fires no event when lava hardens, so `ObsidianListener` remembers the lava sources next to
  each water placement/flow and looks again two ticks later. The hologram is Kunftig's (`fx/Holograms`, optional, chat
  fallback). After a scoop the client also sends "use item" with the new lava bucket, so item use is refused for
  300 ms or the lava would be poured right back.
* **Generator**: same trick as the obsidian (no hardening event): `GeneratorListener` watches the spot where lava
  flows and the flowing lava next to flowing water, and on the next tick a spot that became cobblestone/stone is
  rolled against `gerador.niveis` for the island's `generatorLevel` (saved as `gerador.nivel`). Measured on a real
  Crucible with `scripts/teste-servidor/gerador.js`: the rates match the config (the old defaults, 4% and 8% at
  levels 1-2, felt like nothing to players). Crucible's
  `Material.matchMaterial` needs the server (Cauldron API), so `GeneratorTable` tries `Material.valueOf` first.
* **Missions**: `missoes.yml` (`mission/MissionBook`) holds stages in order; missions belong to the island
  (`Island#missionsDone`, saved as `missoes.feitas`), so the whole team progresses. A finished stage sets the
  generator to its `gerador` level. `travas` locks crafts in the island world until a stage is done
  (`CraftLockListener`, PrepareItemCraftEvent plus CraftItemEvent; on Crucible the player's 2x2 grid fires it with
  no viewers, so the crafter is `getView().getPlayer()`, and mod recipes may have no Bukkit recipe; checked with
  `scripts/teste-servidor/travas.js` and the real Ex Nihilo); the default file opens the Ex Nihilo family over stages 1-4. Ex Nihilo recipe *changes* are not done here: the owner's
  MirrorProgress plugin applies per-world CraftTweaker scripts (`crafts/<grupo>/*.zs`); `extras/mirrorprogress` holds
  the owner's config that removes the Ex Nihilo family from the default group. Item ids accept Forge names
  (`modid:name` -> Crucible's `MODID_NAME` material); registry names were read from the mod jars with `javap`
  (some are camelCase, e.g. `excompressum:heavySieve`). Locks on items of an absent mod give one console line.
  `MissionTracker` shows progress in the action bar: every 10 ticks it counts the mission items of the players in
  the island world and compares with its last look (the first look is only a baseline), and announces a ready mission
  once. An event-based version (snapshot before pickup/craft, diff a tick later) showed nothing on a real Crucible
  (checked with `scripts/teste-servidor/missoes.js`); the polling one works, also with the production plugins.
* **Challenges** (`desafios.yml`, `mission/ChallengeBook`, `ChallengeService`): repeatable deliveries that open at a
  mission stage and come back daily/weekly at `reinicio` in `fuso` (default America/Sao_Paulo), or N hours after.
  They belong to the island like missions (`Island#challenges`, saved as `desafios.<id>.vezes/ultima`). Item reading
  and rewards are shared with `MissionBook`/`MissionService`. `/ilha desafios` took that alias from `missoes`.
  Checked with `scripts/teste-servidor/desafios.js`.
* **Biomes** (`biomas.yml`, `biome/`): the owner picks the biome of the island's square (`Island#biome`, saved as
  `bioma.tipo`, a Bukkit name). Biomes change only in loaded chunks (`ChunkBiomes`, see EndlessIDs), so `BiomeService#apply` paints the loaded
  ones a few per tick and `refreshChunk`s them, and `onChunkLoad` paints every chunk of an island with its own biome
  when it loads (generated or from disk; retried a tick later if the chunk is not in the world's list yet), so
  nothing depends on chunk saving. `/hb info` shows the biome stored at the center. Checked with
  `scripts/teste-servidor/biomas.js` (with a restart in between).
* **Island level** (`level/`): `niveis.yml` gives points per block (`LevelTable`, key `id*16+data`, limits per id);
  level = points / `pontos-por-nivel`. `IslandLevels` copies 16 chunk snapshots per tick (`loadChunk(x, z, false)`,
  never generating) of the island's square in the three dimensions, counts off the main thread, and subtracts the
  starting models' blocks so a new island is level 0. Saved as `nivel.pontos`/`nivel.calculado-em`; the ranking
  (`/ilha top`) sorts by points, then by who got there first. Players' requests have a per-island cooldown; the
  islands of online players are recounted every `recalcular-minutos`. Checked with `scripts/teste-servidor/nivel.js`.
  Panel rows put the name at 16px and the value right-aligned 16px from the edge (`ChatCenter.padTo`, `§r` before the
  padding so bold does not widen the spaces).
* **GriefPreventionPlus** (production) cancels every sapling placed on an island (`LimitSkyTrees`, outside claims):
  it vanishes back to the inventory. The island world must be in its `Claims.DisabledWorlds`; the plugin warns at
  startup (`warnAboutGriefPrevention`). Found by wrapping every `BlockPlaceEvent` listener and logging who cancels.
* **MirrorProgress** (the owner's per-group inventories): its default config lists only `hoshieky_ilhas`, so the
  islands' Nether/End fell in the main group and a portal swapped the player's inventory (mission items "gone";
  missions done are on the island and were never touched). `warnAboutMirrorProgress` asks its `GroupResolver` by
  reflection and warns; the fix is `"hoshieky_ilhas/*"` in its skyblock group. It also hands the inventory back
  about a second after arrival, so `MissionTracker` only takes a baseline for `SETTLE` ticks after arriving.
  Checked with `scripts/teste-servidor/progresso.js`.
* **PlaceholderAPI** (optional): `hook/IslandPlaceholders` registers `%ilha_...%` one tick after enable. TAB's
  below-name line (`extras/tab`) must be limited with `%world%` in `disable-condition`: TAB evaluates it at the world
  change with the previous world's cached PAPI values, so a PAPI-based condition shows the line in the wrong world.
* A player who is dead cannot be teleported (`teleportNow` returns false); an island finished while its owner is
  dead makes them respawn on it.

## Build and test

* `./gradlew build` (runs the JUnit tests; Maven Central sometimes answers 429: retry).
* `scripts/teste-servidor/`: node bots (with the FML handshake a Forge server needs) that run every command on a real
  Crucible, and `verificar-ilhas.py`, which compares the built islands block by block with the model. Its README
  explains the test server (libraries from raw.githubusercontent, `.md5` files, lwjgl3ify + omniconfig, peaceful).
* Bot protocol notes (minecraft-protocol, 1.7): in the serverbound `position` the field named `stance` is the feet
  and `y` the eyes; `multi_block_change` records come out shifted (see `dimensoes.js`); the server refuses clicks
  farther than 6 blocks and kicks after ~4 s without a solid block under the player.
* `scripts/render-ilha.py` draws a model as an isometric PNG (`docs/ilha-padrao.png`).
* Every player-facing text lives in `mensagens.yml`; keys missing on a server fall back to the jar's copy.
* **Old config files** (`config/ConfigUpgrade`): at startup and on `/hb recarregar`, `config.yml` and `mensagens.yml`
  are merged into the jar's copy as text (comments kept, the owner's values kept, unknown keys kept at the end of their
  section; `gerador.niveis` is taken whole). A section that is exactly an old jar default
  (`resources/padroes-antigos/`) gets the new default, and so does any value equal to the one in an earlier released
  jar (the full old files listed in `padroes-antigos/indice.txt`): **before changing `mensagens.yml` or `config.yml`,
  add the released copy there** (`mensagens/<commit>.yml`, `config/<commit>.yml`) so untouched texts follow. A file
  whose comments alone changed is rewritten too. The old file goes to `antigos/`; nothing is written if a value would read differently.
* **Version**: bump `pluginVersion` (`build.gradle.kts`) for every jar handed to the owner, so jars never share a
  name.
* **Chat layout** (`text/ChatCenter`): glyph widths measured from the 1.7.10 client (the same table as MirrorProgress's
  `ChatFont`), for the default 320px chat. `Messages#chat` breaks a message that is too wide between words, the next
  rows lined up after the prefix. `ChatLayoutTest` fails when a mission or generator text no longer fits.
