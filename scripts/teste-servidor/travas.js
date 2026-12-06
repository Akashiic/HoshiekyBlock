// Travas de craft das missões (missoes.yml, seção travas) num Crucible com o Ex Nihilo.
// O Hoshi precisa ter ilha e estar com a etapa 2 aberta (etapa 1 feita, por exemplo pelo missoes.js).
// A porcelana do Ex Nihilo (argila + farinha de osso, sem formato, cabe na grade 2x2 do inventário) é travada na
// etapa 2: o bot tenta fabricar, entrega as missões da etapa 2 e tenta de novo. 4 tábuas (mesa de trabalho) são o
// controle. Use ENDLESSIDS=1 num servidor com EndlessIDs (ids de item com 4 bytes).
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
const plain = j => { try { const w = c => typeof c === 'string' ? c : (c.text || '') + (c.extra || []).map(w).join(''); return w(JSON.parse(j)).replace(/§./g, ''); } catch (e) { return String(j); } };

(async () => {
  const idBytes = process.env.ENDLESSIDS === '1' ? 4 : 2;
  const customPackets = { '1.7': { play: {
    toClient: { types: {
      packet_set_slot: ['container', [{ name: 'windowId', type: 'i8' }, { name: 'slot', type: 'i16' }, { name: 'raw', type: 'restBuffer' }]],
      packet_window_items: ['container', [{ name: 'windowId', type: 'i8' }, { name: 'raw', type: 'restBuffer' }]],
    } },
    toServer: { types: { packet_window_click: ['container', [{ name: 'windowId', type: 'i8' }, { name: 'slot', type: 'i16' },
      { name: 'mouseButton', type: 'i8' }, { name: 'action', type: 'i16' }, { name: 'mode', type: 'i8' }, { name: 'raw', type: 'restBuffer' }]] } },
  } } };
  const mods = await modsExigidos('Sonda', { customPackets });
  const client = mc.createClient({ host: '127.0.0.1', port: 25599, username: NAME, version: '1.7.10', tagHost: '\0FML\0', customPackets });
  fml(client, mods);
  const slots = {};
  const bars = [];
  let pos = null;
  function readItem(buf, o) {
    const id = idBytes === 4 ? buf.readInt32BE(o) : buf.readInt16BE(o);
    let end = o + idBytes;
    if (id !== -1) { const nbt = buf.readInt16BE(end + 3); end += 5 + (nbt > 0 ? nbt : 0); }
    return [{ blockId: id, raw: buf.subarray(o, end) }, end];
  }
  client.on('set_slot', p => { if (p.windowId === 0 && p.raw) slots[p.slot] = readItem(Buffer.from(p.raw), 0)[0]; });
  client.on('window_items', p => {
    if (p.windowId !== 0 || !p.raw) return;
    const buf = Buffer.from(p.raw); let o = 2;
    for (let i = 0; i < buf.readInt16BE(0); i++) { let it; [it, o] = readItem(buf, o); slots[i] = it; }
  });
  client.on('custom_payload', p => {
    if (p.channel !== 'necrotempus:main') return;
    const d = p.data;
    for (let i = 0; i < d.length - 1; i++) if (d[i] === 0x1f && d[i + 1] === 0x8b) {
      try { const t = zlib.gunzipSync(d.subarray(i)).toString(); const m = t.match(/text.(.*)/s); if (/packetType..set/.test(t) && m) bars.push(m[1].replace(/§./g, '').replace(/[^\x20-\x7e -￿]/g, '')); } catch (e) {}
      break;
    }
  });
  client.on('chat', p => { if (process.env.DEBUG) console.log('chat: ' + plain(p.message)); });
  client.on('position', p => { pos = p; client.write('position', { x: p.x, stance: p.y + 1.62, y: p.y, z: p.z, onGround: true }); });
  client.on('kick_disconnect', p => console.log('expulso: ' + p.reason));
  client.on('error', e => console.log('erro: ' + e.message));
  setInterval(() => { if (pos) client.write('flying', { onGround: true }); }, 50);
  await new Promise(r => client.once('login', r));

  let action = 1;
  client.on('transaction', p => { if (!p.accepted) client.write('transaction', { windowId: p.windowId, action: p.action, accepted: true }); });
  const click = (slot, button, mode = 0) => client.write('window_click', { windowId: 0, slot, mouseButton: button, action: action++, mode,
    raw: (slots[slot] && slots[slot].raw) || Buffer.alloc(idBytes, 0xff) });
  const empty = it => !it || it.blockId === -1 || it.blockId === undefined;

  /** Puts one of each given item in the 2x2 grid (slots 1-4), shift-clicks the result and says whether the grid was used. */
  async function craft(items) {
    for (let s = 0; s <= 44; s++) delete slots[s];
    cmd(`clear ${NAME}`); await sleep(500);
    for (const it of items) { cmd(`give ${NAME} ${it}`); await sleep(400); }
    await sleep(1500);
    bars.length = 0;
    let grid = 1;
    for (const it of items) {
      const id = it.split(' ')[0];
      const from = Object.keys(slots).map(Number).find(s => s >= 9 && !empty(slots[s]) && !slots[s].used && slots[s].blockId === slots[s].blockId && slots[s].tag !== 'x');
      if (from === undefined) { console.log('sem item para ' + id); return null; }
      slots[from].tag = 'x';
      click(from, 0); await sleep(200);
      click(grid, 1); await sleep(200);
      click(from, 0); await sleep(200);
      grid++;
    }
    await sleep(1000);
    click(0, 0, 1); await sleep(1000);
    for (const s of [1, 2, 3, 4]) delete slots[s];
    const stone = Buffer.alloc(idBytes + 5);
    if (idBytes === 4) stone.writeInt32BE(1, 0); else stone.writeInt16BE(1, 0);
    stone.writeInt8(1, idBytes); stone.writeInt16BE(0, idBytes + 1); stone.writeInt16BE(-1, idBytes + 3);
    client.write('window_click', { windowId: 0, slot: 44, mouseButton: 0, action: action++, mode: 0, raw: stone });
    await sleep(1500);
    if ([1, 2, 3, 4].some(s => slots[s] === undefined)) return null;
    const left = [1, 2, 3, 4].filter(s => !empty(slots[s])).length;
    cmd(`clear ${NAME}`);
    return left === 0;
  }

  await sleep(4000);
  client.write('chat', { message: '/ilha casa' });
  await sleep(9000);

  check(await craft(['planks 4']) === true, 'controle: 4 tábuas viram mesa de trabalho');
  const porcelain = ['clay_ball 1', 'dye 1 15'];
  check(await craft(porcelain) === false, 'etapa 2 aberta: a porcelana do Ex Nihilo não sai');
  check(bars.some(b => /etapa/i.test(b)), `a action bar diz em que etapa ela abre (${bars.at(-1) || 'nada'})`);

  for (const [g, m] of [['wheat 32', 'trigo'], ['reeds 32', 'cana'], ['360 32', 'melancia'], ['pumpkin 8', 'abobora']]) {
    cmd(`give ${NAME} ${g}`); await sleep(2500);
    client.write('chat', { message: '/ilha missoes ' + m }); await sleep(1500);
  }
  await sleep(8000); // as recompensas e o cartão da etapa chegam primeiro
  check(await craft(porcelain) === true, 'etapa 2 terminada: a porcelana sai');

  client.end();
  const failed = results.filter(r => !r).length;
  console.log(`\n${results.length - failed}/${results.length} verificações passaram`);
  process.exit(failed ? 1 : 0);
})();
