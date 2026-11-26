// Cenário 3: o jogador morre enquanto a ilha é construída e deve renascer nela.
//   FIFO=<console do servidor> node cenario-3.js saida.log
const mc = require('minecraft-protocol');
const fml = require('./fml');
const fs = require('fs');
const OUT = process.argv[2];
const T0 = Date.now();
fs.writeFileSync(OUT, '');
const log = (...a) => fs.appendFileSync(OUT, `[${((Date.now() - T0) / 1000).toFixed(1)}s] ` + a.join(' ') + '\n');
const c = mc.createClient({ host: '127.0.0.1', port: 25599, username: 'Sexto', version: '1.7.10', tagHost: '\0FML\0' });
fml(c, [['necrotempus', '2.1.0']]);
let dead = false;
c.on('position', p => { c.pos = p; log('POS', p.x.toFixed(2), (p.y - 1.62).toFixed(2), p.z.toFixed(2));
  c.write('position_look', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, yaw: p.yaw, pitch: p.pitch, onGround: true }); });
c.on('update_health', h => { log('VIDA', h.health); if (h.health <= 0) dead = true; });
c.on('respawn', p => log('RESPAWN dim', p.dimension));
c.on('chat', p => log('CHAT', JSON.stringify(JSON.parse(p.message)).replace(/\\u00a7./g, '').slice(0, 200)));
const wait = ms => new Promise(r => setTimeout(r, ms));
c.on('login', async () => {
  await wait(2000);
  c.write('chat', { message: '/ilha criar' });
  const p = c.pos;
  let y = p.y;
  for (let i = 0; i < 400 && !dead; i++) {
    y = Math.max(-75, y - 3);
    c.write('position_look', { x: p.x, stance: y - 1.62, y: y, z: p.z, yaw: p.yaw, pitch: p.pitch, onGround: false });
    await wait(50);
  }
  log('morreu antes da ilha ficar pronta:', dead);
  await wait(6000);
  c.write('client_command', { payload: 0 });
  await wait(2500);
  c.end();
  await wait(500);
  process.exit(0);
});
