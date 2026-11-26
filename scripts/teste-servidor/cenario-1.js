// Dois jogadores de teste no Crucible 1.7.10: executam os comandos do /ilha e registram o que o servidor manda.
const mc = require('minecraft-protocol');
const fml = require('./fml');
const fs = require('fs');
const OUT = process.argv[2] || 'bot.log';
const log = (...a) => { const l = `[${((Date.now()-T0)/1000).toFixed(1)}s] ` + a.join(' '); console.log(l); fs.appendFileSync(OUT, l + '\n'); };
const T0 = Date.now();
fs.writeFileSync(OUT, '');

function plain(json) {
  try {
    const o = typeof json === 'string' ? JSON.parse(json) : json;
    const walk = (c) => typeof c === 'string' ? c : ((c.text || '') + (c.extra || []).map(walk).join(''));
    let t = walk(o);
    const clicks = [];
    const find = (c) => { if (c && typeof c === 'object') { if (c.clickEvent) clicks.push(c.clickEvent.action + ':' + c.clickEvent.value); (c.extra||[]).forEach(find); } };
    find(o);
    return t.replace(/§./g, '') + (clicks.length ? '   {' + [...new Set(clicks)].join(' | ') + '}' : '');
  } catch (e) { return String(json); }
}

function bot(name) {
  const c = mc.createClient({ host: '127.0.0.1', port: 25599, username: name, version: '1.7.10', tagHost: '\0FML\0' });
  fml(c, [['necrotempus', '2.1.0']]);
  c.stats = { particles: 0, sounds: {}, payload: {} };
  c.pos = null;
  c.on('login', () => log(name, 'entrou'));
  c.on('entity_effect', p => log(name, 'EFFECT id', p.effectId, 'dur', p.duration));
  c.on('chat', p => log(name, 'CHAT:', plain(p.message)));
  c.on('position', p => {
    c.pos = p;
    log(name, `POS x=${p.x.toFixed(2)} y=${p.y.toFixed(2)} z=${p.z.toFixed(2)} yaw=${p.yaw.toFixed(1)}`);
    c.write('position_look', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, yaw: p.yaw, pitch: p.pitch, onGround: true });
  });
  c.on('world_particles', p => { c.stats.particles++; });
  c.on('named_sound_effect', p => { c.stats.sounds[p.soundName] = (c.stats.sounds[p.soundName] || 0) + 1; });
  c.on('custom_payload', p => { c.stats.payload[p.channel] = (c.stats.payload[p.channel] || 0) + 1; });
  c.on('block_change', p => log(name, 'BLOCK_CHANGE', JSON.stringify(p.location || p), 'type', p.type));
  c.on('kick_disconnect', p => log(name, 'KICK', plain(p.reason)));
  c.on('error', e => log(name, 'ERRO', e.message));
  c.on('end', () => log(name, 'desconectou'));
  c.say = (msg) => { log(name, '>>', msg); c.write('chat', { message: msg }); };
  return c;
}

const wait = ms => new Promise(r => setTimeout(r, ms));
const cmd = (m) => fs.appendFileSync(process.env.FIFO, m + '\n');

(async () => {
  const A = bot('Hoshi');
  await wait(4000);
  A.say('/ilha');
  await wait(1500);
  A.say('/ilha casa');
  await wait(1500);
  A.say('/ilha criar');
  const B = bot('Amigo');
  await wait(8000);
  A.say('/ilha criar');
  await wait(1000);
  A.say('/ilha adicionar Ninguem');
  await wait(800);
  A.say('/ilha adicionar Amigo');
  await wait(2500);
  B.say('/ilha aceitar');
  await wait(2000);
  B.say('/ilha casa');
  await wait(5500);
  A.say('/ilha');
  await wait(1500);
  B.say('/ilha remover Hoshi');
  await wait(1000);
  A.say('/ilha remover Amigo');
  await wait(2500);
  B.say('/ilha criar');
  await wait(8000);
  B.say('/ilha adicionar Hoshi');
  await wait(1000);
  A.say('/ilha sair');
  await wait(1000);
  A.say('/ilha definircasa');
  await wait(1000);
  A.say('/ilha casa');
  await wait(1200);
  // Anda 2 blocos durante a espera: deve cancelar.
  const p = A.pos;
  A.write('position_look', { x: p.x + 2, stance: p.y - 1.62, y: p.y, z: p.z, yaw: p.yaw, pitch: p.pitch, onGround: true });
  await wait(3500);
  // Proteção: Hoshi vira OP só para ir até a ilha do Amigo, perde o OP e tenta quebrar a grama.
  cmd('op Hoshi');
  await wait(800);
  A.say('/hb ir Amigo');
  await wait(1500);
  cmd('deop Hoshi');
  await wait(800);
  const q = A.pos;
  const bx = Math.floor(q.x), by = Math.floor(q.y - 1.62) - 1, bz = Math.floor(q.z);
  log('Hoshi', `quebrando grama em ${bx},${by},${bz}`);
  A.write('block_dig', { status: 0, location: { x: bx, y: by, z: bz }, face: 1 });
  await wait(2000);
  A.write('block_dig', { status: 2, location: { x: bx, y: by, z: bz }, face: 1 });
  await wait(2000);
  cmd('hb status');
  cmd('hb info Hoshi');
  cmd('hb info Amigo');
  await wait(1500);
  for (const c of [A, B]) log(c.username, 'STATS', JSON.stringify(c.stats));
  A.end(); B.end();
  await wait(1000);
  process.exit(0);
})();
