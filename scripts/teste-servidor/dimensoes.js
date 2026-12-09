// Nether e End das ilhas num Crucible de verdade. O Hoshi precisa ter ilha com a etapa 2 feita (missoes.js e
// travas.js); o próprio teste monta a moldura de obsidiana. Passos: acende o portal na ilha (o Crucible de produção,
// allowNetherPortal: false, não acende fora do mundo principal: quem acende é o plugin), atravessa e confere que a
// ilha do Nether é construída e que ele chega nela; enche a moldura do End com 12 olhos (o portal abre), tenta entrar
// com a etapa 4 aberta (recusado), libera o End pelo config.yml (dimensoes.end.etapa: 0, /hb recarregar), entra no
// End, volta pelo portal do End, vai de novo ao Nether (já construído) e volta pelo portal do modelo.
// Começa com as dimensões ainda não construídas: para repetir, pare o servidor e apague <mundo>/hoshieky_ilhas/dimensions
// (o plugin vê que os mundos são novos e esquece as partes construídas das ilhas).
// FIFO: a entrada do console; CONFIG: o config.yml do plugin.
const mc = require('minecraft-protocol');
const fml = require('./fml');
const modsExigidos = require('./mods-exigidos');
const fs = require('fs');
const zlib = require('zlib');

const NAME = 'Hoshi';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const cmd = m => fs.appendFileSync(process.env.FIFO, m + '\n');
const results = [];
const check = (ok, what) => { results.push(ok); console.log((ok ? 'OK   ' : 'FALHA') + ' ' + what); };
/** A step the next ones depend on: stop here when it fails. */
const must = (ok, what) => { check(ok, what); if (!ok) { console.log(`\n${results.filter(r => r).length}/${results.length} verificações passaram (parou aqui)`); process.exit(1); } };
const plain = j => { try { const w = c => typeof c === 'string' ? c : (c.text || '') + (c.extra || []).map(w).join(''); return w(JSON.parse(j)).replace(/§./g, ''); } catch (e) { return String(j); } };
// In 1.7 the field minecraft-protocol calls 'stance' is the feet height, and 'y' the eyes.
const islandFile = () => { const dir = require('path').join(require('path').dirname(process.env.CONFIG), 'dados', 'ilhas');
  return fs.readdirSync(dir).map(f => fs.readFileSync(require('path').join(dir, f), 'utf8')).find(t => /nome: Hoshi\n/.test(t)) || ''; };

(async () => {
  if (/construidas:\n\s*-/.test(islandFile())) {
    console.log('As dimensões do Hoshi já foram construídas numa rodada anterior: veja no topo do arquivo como zerar.');
    process.exit(2);
  }
  const mods = await modsExigidos('Sonda', {});
  const client = mc.createClient({ host: '127.0.0.1', port: 25599, username: NAME, version: '1.7.10', tagHost: '\0FML\0' });
  fml(client, mods);
  let pos = null;
  let dim = 0; // the dimension id Crucible sends (its own numbers, not -1/1)
  const blocks = {};
  const bars = [];
  const chats = [];
  const dims = [];
  client.on('chat', p => { const t = plain(p.message); chats.push(t); if (process.env.DEBUG) console.log('chat: ' + t); });
  client.on('position', p => { if (process.env.DEBUG) console.log('posição', p.x.toFixed(2), (p.y - 1.62).toFixed(2), p.z.toFixed(2)); pos = { x: p.x, y: p.y - 1.62, z: p.z }; client.write('position', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, onGround: true }); });
  client.on('login', p => { dim = p.dimension; }); // joining straight into the island world sends no respawn
  client.on('respawn', p => { dim = p.dimension; dims.push(p.dimension); for (const k in blocks) delete blocks[k]; });
  client.on('block_change', p => { blocks[p.location.x + ',' + p.location.y + ',' + p.location.z] = p.type; if (process.env.DEBUG) console.log('bloco', p.location.x, p.location.y, p.location.z, p.type, p.metadata); });
  client.on('multi_block_change', p => {
    // minecraft-data reads the 1.7 record (x<<28 | z<<24 | y<<16 | id<<4 | meta) with its fields shifted: rebuild it.
    for (const r of p.records) {
      const x = r.metadata, z = (r.blockId >> 8) & 15, y = r.blockId & 255, id = (r.y << 4) | r.z;
      blocks[(p.chunkX * 16 + x) + ',' + y + ',' + (p.chunkZ * 16 + z)] = id;
    }
  });
  client.on('custom_payload', p => {
    if (p.channel !== 'necrotempus:main') return;
    const d = p.data;
    for (let i = 0; i < d.length - 1; i++) if (d[i] === 0x1f && d[i + 1] === 0x8b) {
      try { const t = zlib.gunzipSync(d.subarray(i)).toString(); const m = t.match(/text.(.*)/s); if (m) bars.push(m[1].replace(/§./g, '').replace(/[^\x20-\x7e -￿]/g, '')); } catch (e) {}
      break;
    }
  });
  client.on('kick_disconnect', p => console.log('expulso: ' + p.reason));
  client.on('error', e => console.log('erro: ' + e.message));
  setInterval(() => { if (pos) client.write('flying', { onGround: true }); }, 50);
  await new Promise(r => client.once('login', r));

  const off = { 0: [0, -1, 0], 1: [0, 1, 0], 2: [0, 0, -1], 3: [0, 0, 1], 4: [-1, 0, 0], 5: [1, 0, 0] };
  const place = (x, y, z, dir) => client.write('block_place', { location: { x, y, z }, direction: dir, heldItem: { blockId: -1 }, cursorX: 8, cursorY: 8, cursorZ: 8 });
  const at = (x, y, z) => blocks[x + ',' + y + ',' + z];
  /** Places the held block against (x, y, z), retrying until the server shows it (some get refused when sent fast). */
  async function put(x, y, z, dir, type) {
    const o = off[dir];
    for (let i = 0; i < 4 && at(x + o[0], y + o[1], z + o[2]) !== type; i++) { place(x, y, z, dir); await sleep(700); }
  }
  /** Walks there in short steps (a long jump, or a block up without leaving the ground, is sent back). */
  async function moveTo(x, y, z) {
    const from = pos;
    const n = Math.max(2, Math.ceil(Math.hypot(x - from.x, z - from.z) / 0.25) + 1);
    const up = Math.max(from.y, y) + (y > from.y ? 0.6 : 0);
    for (let i = 1; i <= n; i++) {
      const py = i === n ? y : (y > from.y ? up : from.y);
      const h = Math.min(1, i / (n - 1)); // the last step only changes the height
      const p = { x: from.x + (x - from.x) * h, y: py, z: from.z + (z - from.z) * h };
      client.write('position', { x: p.x, stance: p.y, y: p.y + 1.62, z: p.z, onGround: i === n });
      pos = p;
      await sleep(50);
    }
  }
  const waitFor = async (cond, ms) => { for (let t = 0; t < ms && !cond(); t += 250) await sleep(250); return cond(); };

  // The spawn of the main world may be in the air (and Essentials sends new players there a moment after joining):
  // start on solid ground, the bedrock under the island world's spawn.
  for (let i = 0; i < 3; i++) { cmd('mvtp ' + NAME + ' hoshieky_ilhas'); await sleep(1200); }
  cmd('gamemode 0 ' + NAME);
  client.write('chat', { message: '/ilha casa' });
  await waitFor(() => pos && Math.abs(pos.x - 401.5) < 1 && Math.abs(pos.z - 1.5) < 1, 15000);
  cmd('clear ' + NAME); await sleep(500);
  cmd('give ' + NAME + ' 49 14'); await sleep(400);
  cmd('give ' + NAME + ' 259 1'); await sleep(400);
  cmd('give ' + NAME + ' 381 12'); await sleep(1500);

  // The frame: obsidian 4 wide, 5 tall, along x at z = 0, from x = 401 to 404 (clear of the tree).
  const z0 = 0;
  const xs = [401, 402, 403, 404];
  client.write('held_item_slot', { slotId: 0 });
  await sleep(300);
  for (const x of xs) await put(x, 100, z0, 1, 49);
  for (let y = 102; y <= 105; y++) { await put(401, y - 1, z0, 1, 49); await put(404, y - 1, z0, 1, 49); }
  await put(401, 105, z0, 5, 49); await put(402, 105, z0, 5, 49);
  // A portal left lit by an earlier run goes out when its frame breaks: break the top and put it back.
  cmd('gamemode 1 ' + NAME); await sleep(500);
  client.write('block_dig', { status: 0, location: { x: 402, y: 105, z: z0 }, face: 0 });
  await waitFor(() => at(402, 105, z0) === 0 && at(402, 102, z0) === 0, 3000);
  await put(401, 105, z0, 5, 49);
  cmd('gamemode 0 ' + NAME); await sleep(500);
  client.write('held_item_slot', { slotId: 1 });
  await sleep(300);
  place(402, 101, z0, 1);
  const lit = await waitFor(() => [402, 403].every(x => [102, 103, 104].every(y => at(x, y, z0) === 90)), 5000);
  check(lit, 'o plugin acende o portal de obsidiana na ilha (6 blocos de portal)');

  // Through it: two seconds inside, then the nether island is built and Hoshi lands on it.
  bars.length = 0;
  await moveTo(402.5, 102, z0 + 0.5);
  const home = dim;
  const builtBefore = /construidas:\n\s*- nether/.test(islandFile());
  const inNether = await waitFor(() => dim !== home, 20000);
  const nether = dim;
  must(inNether, `atravessou para o Nether (dimensão ${dim})`);
  if (!builtBefore) check(bars.some(b => /Nether/.test(b)), 'a boss bar mostrou a construção do Nether');
  await waitFor(() => pos && Math.abs(pos.z + 1.5) < 1, 20000); // the island is built first
  check(pos && Math.abs(pos.x - 400.5) < 2 && Math.abs(pos.z + 1.5) < 2 && Math.abs(pos.y - 101) < 1,
    `chegou no @ da ilha do Nether (${pos && [pos.x, pos.y, pos.z].map(v => v.toFixed(1))})`);
  await sleep(3500);

  // The end ring: 12 eyes; the plugin opens the portal.
  const ring = [];
  for (const d of [-1, 0, 1]) ring.push([400 + d, 1], [400 + d, 5], [398, 3 + d], [402, 3 + d]);
  await moveTo(403.5, 101, -1.5); // beside the ring: every frame within reach (6 blocks)
  await moveTo(403.5, 101, 3.5);
  client.write('held_item_slot', { slotId: 2 });
  await sleep(300);
  for (const [x, z] of ring) { place(x, 101, z, 1); await sleep(450); }
  const opened = await waitFor(() => at(400, 101, 3) === 119, 5000);
  must(opened, 'com 12 olhos o plugin abre o portal do End na ilha do Nether');

  // The end opens at stage 4: refused.
  bars.length = 0; chats.length = 0;
  await moveTo(400.5, 101.8125, 1.5); // up on the frame, then down into the opening
  await moveTo(400.5, 101, 3.5);
  await sleep(2500);
  check(dim === nether && [...bars, ...chats].some(b => /End/.test(b) && /etapa/i.test(b)),
    `com a etapa 4 aberta o End recusa (${[...bars, ...chats].find(b => /etapa/i.test(b)) || 'nada'})`);
  await moveTo(400.5, 101.8125, 1.5);
  await moveTo(400.5, 101, -1.5);

  const configPath = process.env.CONFIG;
  const original = fs.readFileSync(configPath, 'utf8');
  fs.writeFileSync(configPath, original.replace(/(\n  end:\n(?:    .*\n)*?    etapa: )\d+/, '$10'));
  cmd('hb recarregar');
  await sleep(4000);
  await moveTo(400.5, 101.8125, 1.5);
  await moveTo(400.5, 101, 3.5);
  const inEnd = await waitFor(() => dim !== nether, 20000);
  const end = dim;
  must(inEnd, `liberado no config.yml, o portal leva ao End (dimensão ${dim})`);
  fs.writeFileSync(configPath, original);
  cmd('hb recarregar');
  // The End island is built first (a few seconds); the arrival is the first position near its @.
  await waitFor(() => pos && Math.abs(pos.z - 5.5) < 1, 20000);
  check(pos && Math.abs(pos.x - 400.5) < 2 && Math.abs(pos.z - 5.5) < 2, `chegou no @ da ilha do End (${pos && [pos.x, pos.y, pos.z].map(v => v.toFixed(1))})`);
  await sleep(3500);

  await moveTo(400.5, 100, 0.5); // into the end portal of the model
  const backHome = await waitFor(() => dim === home, 10000);
  await waitFor(() => pos && Math.abs(pos.x - 401.5) < 1 && Math.abs(pos.z - 1.5) < 1, 10000);
  must(backHome && Math.abs(pos.x - 401.5) < 1 && Math.abs(pos.z - 1.5) < 1,
    `o portal do End leva de volta para a casa da ilha (${dim === home ? 'ilha' : 'dimensão ' + dim}, ${[pos.x, pos.y, pos.z].map(v => v.toFixed(1))})`);
  await sleep(3500);

  // Again to the nether (already built: no wait), and back by the model's portal.
  await moveTo(402.5, 102, z0 + 0.5);
  const again = await waitFor(() => dim === nether, 8000);
  must(again, 'o portal da ilha leva de novo ao Nether, sem construir outra vez');
  await sleep(3500);
  await moveTo(399.5, 102, -4.5);
  const viaModel = await waitFor(() => dim === home, 8000);
  check(viaModel, 'o portal do modelo do Nether leva de volta para a ilha');
  const names = { [home]: 'ilha', [nether]: 'Nether', [end]: 'End' };
  const trip = dims.slice(dims.indexOf(nether)); // before it: the trip to the island at the start
  check(JSON.stringify(trip) === JSON.stringify([nether, end, home, nether, home]) && new Set([home, nether, end]).size === 3,
    'dimensões visitadas: ' + trip.map(d => names[d] || d).join(' → '));
  check(/construidas:\n\s*- nether\n\s*- end/.test(islandFile()), 'o arquivo da ilha grava o Nether e o End construídos');

  client.end();
  const failed = results.filter(r => !r).length;
  console.log(`\n${results.length - failed}/${results.length} verificações passaram`);
  process.exit(failed ? 1 : 0);
})();
