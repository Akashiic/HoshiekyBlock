const mc = require('minecraft-protocol');
const fml = require('./fml');
const fs = require('fs');
const OUT = process.argv[2];
const T0 = Date.now();
fs.writeFileSync(OUT, '');
const log = (...a) => { const l = `[${((Date.now()-T0)/1000).toFixed(1)}s] ` + a.join(' '); fs.appendFileSync(OUT, l + '\n'); };
function plain(json) {
  try { const o = JSON.parse(json); const walk = c => typeof c === 'string' ? c : ((c.text||'') + (c.extra||[]).map(walk).join(''));
    const clicks=[]; const find=c=>{ if(c&&typeof c==='object'){ if(c.clickEvent) clicks.push(c.clickEvent.value); (c.extra||[]).forEach(find);} }; find(o);
    return walk(o).replace(/§./g,'') + (clicks.length?'   {'+[...new Set(clicks)].join(' | ')+'}':''); } catch(e) { return json; }
}
function bot(name) {
  const c = mc.createClient({ host: '127.0.0.1', port: 25599, username: name, version: '1.7.10', tagHost: '\0FML\0' });
  fml(c, [['necrotempus', '2.1.0']]);
  c.on('login', () => log(name, 'entrou'));
  c.on('chat', p => { const t = plain(p.message); if (t.trim()) log(name, 'CHAT:', t); });
  c.on('position', p => { c.pos = p; log(name, `POS x=${p.x.toFixed(2)} y=${(p.y-1.62).toFixed(2)} z=${p.z.toFixed(2)}`);
    c.write('position_look', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, yaw: p.yaw, pitch: p.pitch, onGround: true }); });
  c.on('update_health', p => log(name, 'VIDA', p.health));
  c.on('respawn', p => log(name, 'RESPAWN dim', p.dimension));
  c.on('kick_disconnect', p => log(name, 'KICK', p.reason));
  c.say = m => { log(name, '>>', m); c.write('chat', { message: m }); };
  return c;
}
const wait = ms => new Promise(r => setTimeout(r, ms));
const cmd = m => fs.appendFileSync(process.env.FIFO, m + '\n');
(async () => {
  const H = bot('Hoshi');
  await wait(2500);
  const T = bot('Quarto');
  await wait(4000);
  T.say('/ilha definircasa');
  await wait(800);
  H.say('/ilha adicionar Quarto');
  await wait(1500);
  T.say('/ilha recusar');
  await wait(1000);
  H.say('/ilha adicionar Quarto');
  await wait(11500);
  H.say('/ilha adicionar Quarto');
  await wait(1200);
  T.say('/ilha aceitar');
  await wait(1200);
  T.say('/ilha');
  await wait(1000);
  T.say('/ilha adicionar Hoshi');
  await wait(800);
  T.say('/ilha sair');
  await wait(1000);
  T.say('/ilha sair');
  await wait(1200);
  T.say('/ilha criar');
  await wait(7000);
  // Cai no void: posição abaixo de y=-64 mata o jogador; depois pede para renascer.
  const p = T.pos;
  let dead = false;
  T.on('update_health', h => { if (h.health <= 0) dead = true; });
  let y = p.y;
  for (let i = 0; i < 400 && !dead; i++) {
    y = Math.max(-75, y - 3);
    T.write('position_look', { x: p.x + 6, stance: y - 1.62, y: y, z: p.z, yaw: p.yaw, pitch: p.pitch, onGround: false });
    await wait(50);
  }
  log('Quarto', 'morreu no void:', dead);
  await wait(1000);
  T.write('client_command', { payload: 0 });
  await wait(2500);
  cmd('hb recarregar');
  await wait(1000);
  H.end(); T.end();
  await wait(800);
  process.exit(0);
})();
