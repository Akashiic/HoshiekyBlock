// Confere se as boss bars somem do cliente: conta os pacotes de boss bar do NecroTempus (canal necrotempus:main,
// discriminador 1, NBT em gzip) e olha o último pacote de cada barra, que precisa ser "remove".
// O NecroTempus manda cada atualização como "add"; só o "remove" tira a barra da tela.
//   node bossbar.js <jogador sem ilha>
const mc = require('minecraft-protocol');
const zlib = require('zlib');
const fml = require('./fml');
const c = mc.createClient({ host: '127.0.0.1', port: 25599, username: process.argv[2] || 'Barra', version: '1.7.10',
  tagHost: '\0FML\0' });
fml(c, [['necrotempus', '2.1.0']]);
const bars = {};
let seq = '';
c.on('position', p => c.write('position_look', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, yaw: p.yaw, pitch: p.pitch, onGround: true }));
c.on('custom_payload', p => {
  const d = Buffer.from(p.data);
  if (p.channel !== 'necrotempus:main' || d[0] !== 1) return;
  const nbt = zlib.gunzipSync(d.slice(3)).toString('latin1');
  const type = ((nbt.match(/(add|remove|update)/i) || ['?'])[0]).toUpperCase();
  const uuid = (nbt.match(/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/) || ['?'])[0];
  bars[uuid] = bars[uuid] || { ADD: 0, UPDATE: 0, REMOVE: 0 };
  bars[uuid][type] = (bars[uuid][type] || 0) + 1;
  bars[uuid].ultimo = type;
  seq += type[0];
});
const wait = ms => new Promise(r => setTimeout(r, ms));
c.on('login', async () => {
  await wait(1500); c.write('chat', { message: '/ilha criar' });
  await wait(9000); c.write('chat', { message: '/ilha casa' });
  await wait(6000);
  const open = Object.values(bars).filter(v => v.ultimo !== 'REMOVE').length;
  console.log('sequência (A = add/atualiza, R = remove):', seq.replace(/A{4,}/g, m => 'A×' + m.length));
  console.log(JSON.stringify(bars));
  console.log(`barras: ${Object.keys(bars).length}, ainda na tela do cliente: ${open}`);
  c.end();
  process.exit(open === 0 && Object.keys(bars).length > 0 ? 0 : 1);
});
setTimeout(() => process.exit(2), 40000);
