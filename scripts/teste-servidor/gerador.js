// Gerador de minérios num Crucible de verdade. O Hoshi precisa ter ilha (cenario-1.js). O bot, OP e no criativo, monta
// com o WorldEdit uma calha ao lado da ilha (lava numa ponta, um buraco com água na outra: o pedregulho nasce no meio),
// e quebra o bloco gerado muitas vezes em cada nível, contando o que sai. FIFO: a entrada do console.
// NIVEIS (padrão "1,2,4") e VEZES (padrão 100) mudam o que é medido.
const mc = require('minecraft-protocol');
const fml = require('./fml');
const modsExigidos = require('./mods-exigidos');
const fs = require('fs');

const NAME = 'Hoshi';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const cmd = m => fs.appendFileSync(process.env.FIFO, m + '\n');
const NOMES = { 1: 'pedra', 4: 'pedregulho', 14: 'ouro', 15: 'ferro', 16: 'carvão', 21: 'lápis', 56: 'diamante',
  73: 'redstone', 74: 'redstone', 129: 'esmeralda' };
const NIVEIS = (process.env.NIVEIS || '1,2,4').split(',').map(Number);
const VEZES = Number(process.env.VEZES || 100);

(async () => {
  const mods = await modsExigidos('Sonda', {});
  const client = mc.createClient({ host: '127.0.0.1', port: 25599, username: NAME, version: '1.7.10', tagHost: '\0FML\0' });
  fml(client, mods);
  let pos = null;
  const blocks = {};
  client.on('position', p => { pos = { x: p.x, y: p.y - 1.62, z: p.z }; client.write('position', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, onGround: true }); });
  client.on('block_change', p => { if (process.env.DEBUG && p.location.x >= 408 && p.location.x <= 416) console.log('bloco', p.location.x, p.location.y, p.location.z, p.type, p.metadata); blocks[p.location.x + ',' + p.location.y + ',' + p.location.z] = p.type; });
  client.on('multi_block_change', p => {
    // minecraft-data reads the 1.7 record with its fields shifted: rebuild it (see dimensoes.js).
    for (const r of p.records) {
      const x = r.metadata, z = (r.blockId >> 8) & 15, y = r.blockId & 255, id = (r.y << 4) | r.z;
      blocks[(p.chunkX * 16 + x) + ',' + y + ',' + (p.chunkZ * 16 + z)] = id;
    }
  });
  client.on('chat', p => { if (process.env.DEBUG) console.log('chat: ' + p.message); });
  client.on('kick_disconnect', p => console.log('expulso: ' + p.reason));
  client.on('error', e => console.log('erro: ' + e.message));
  setInterval(() => { if (pos) client.write('flying', { onGround: true }); }, 50);
  await new Promise(r => client.once('login', r));
  const waitFor = async (cond, ms) => { for (let t = 0; t < ms && !cond(); t += 50) await sleep(50); return cond(); };
  const at = (x, y, z) => blocks[x + ',' + y + ',' + z];
  const say = async m => { client.write('chat', { message: m }); await sleep(400); };
  async function moveTo(x, y, z) {
    const from = pos;
    const n = Math.max(2, Math.ceil(Math.hypot(x - from.x, z - from.z, y - from.y) / 0.25) + 1);
    for (let i = 1; i <= n; i++) {
      const h = i / n;
      const p = { x: from.x + (x - from.x) * h, y: from.y + (y - from.y) * h, z: from.z + (z - from.z) * h };
      client.write('position', { x: p.x, stance: p.y, y: p.y + 1.62, z: p.z, onGround: i === n });
      pos = p;
      await sleep(50);
    }
  }

  for (let i = 0; i < 3; i++) { cmd('mvtp ' + NAME + ' hoshieky_ilhas'); await sleep(1200); }
  cmd('op ' + NAME); cmd('gamemode 1 ' + NAME);
  await say('/ilha casa');
  await waitFor(() => pos && Math.abs(pos.x - 401.5) < 1 && Math.abs(pos.z - 1.5) < 1, 15000);

  // The trough, along x at z = 10 (floor y = 100): lava at x 410, the generator at 412, the water hole at 413,
  // water at 414. Water falling into the hole does not spread on the upper level, so it never reaches the lava source.
  const Z = 10, GEN = [412, 101, Z];
  for (const [a, b, what] of [['409,99,9', '415,100,11', 'stone'], ['409,101,9', '415,101,9', 'stone'],
    ['409,101,11', '415,101,11', 'stone'], ['409,101,10', '409,101,10', 'stone'], ['415,101,10', '415,101,10', 'stone'],
    ['410,101,10', '414,102,10', 'air'], ['413,100,10', '413,100,10', 'air']]) {
    await say('//pos1 ' + a); await say('//pos2 ' + b); await say('//set ' + what);
  }
  await moveTo(412.5, 102, 11.5); // on the wall, beside the generator
  // Flowing (not still) water and lava, so they start moving as they are set.
  for (const [p, id] of [['414,101,10', 8], ['410,101,10', 10]]) { await say('//pos1 ' + p); await say('//pos2 ' + p); await say('//set ' + id); await sleep(1000); }
  const made = v => v !== undefined && v !== 0 && v !== 10 && v !== 11 && v !== 8 && v !== 9;
  if (!await waitFor(() => made(at(...GEN)), 15000)) {
    console.log('O gerador não fez pedregulho (bloco ' + at(...GEN) + ' em ' + GEN + ')');
    process.exit(1);
  }

  for (const nivel of NIVEIS) {
    cmd('hb gerador ' + NAME + ' ' + nivel); await sleep(800);
    const count = {};
    for (let i = 0; i < VEZES; i++) {
      blocks[GEN.join(',')] = undefined;
      client.write('block_dig', { status: 0, location: { x: GEN[0], y: GEN[1], z: GEN[2] }, face: 1 });
      await waitFor(() => at(...GEN) === 0, 2000);
      if (!await waitFor(() => made(at(...GEN)), 6000)) { console.log('parou de gerar na vez ' + i); break; }
      await sleep(150); // an ore replaces the cobblestone on the next tick
      const nome = NOMES[at(...GEN)] || 'bloco ' + at(...GEN);
      count[nome] = (count[nome] || 0) + 1;
    }
    const total = Object.values(count).reduce((a, b) => a + b, 0);
    const ores = total - (count['pedregulho'] || 0) - (count['pedra'] || 0);
    console.log(`nível ${nivel}: ${ores}/${total} minérios (${(100 * ores / total).toFixed(1)}%) ` + JSON.stringify(count));
  }
  cmd('deop ' + NAME); cmd('gamemode 0 ' + NAME);
  await sleep(500);
  client.end();
  process.exit(0);
})();
