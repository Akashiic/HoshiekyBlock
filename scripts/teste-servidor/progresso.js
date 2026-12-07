// Progresso das missões ao trocar de mundo, com o MirrorProgress (inventário separado por grupo de mundos).
// O Amigo cria a ilha, completa "madeira", junta 20 pedregulhos (de 64), vai ao mundo principal (lá o inventário é
// outro) e volta, por /ilha casa e por /mvtp; o painel e o arquivo da ilha têm de mostrar o mesmo antes e depois.
// FIFO: a entrada do console; CONFIG: o config.yml do HoshiekyBlock. O Amigo não pode ter ilha.
const mc = require('minecraft-protocol');
const fml = require('./fml');
const modsExigidos = require('./mods-exigidos');
const fs = require('fs');
const path = require('path');

const sleep = ms => new Promise(r => setTimeout(r, ms));
const cmd = m => fs.appendFileSync(process.env.FIFO, m + '\n');
const results = [];
const check = (ok, what) => { results.push(ok); console.log((ok ? 'OK   ' : 'FALHA') + ' ' + what); };
const finish = () => { console.log(`\n${results.filter(r => r).length}/${results.length} verificações passaram`); process.exit(results.every(r => r) ? 0 : 1); };
const plain = j => { try { const w = c => typeof c === 'string' ? c : (c.text || '') + (c.extra || []).map(w).join(''); return w(JSON.parse(j)).replace(/§./g, ''); } catch (e) { return String(j); } };
const DATA = path.join(path.dirname(process.env.CONFIG), 'dados', 'ilhas');
const ownFile = () => fs.readdirSync(DATA).map(f => fs.readFileSync(path.join(DATA, f), 'utf8')).find(t => /dono:\n  uuid: \S+\n  nome: Amigo\n/.test(t));
const done = t => ((t || '').match(/feitas:\n((?:  - .*\n)*)/) || ['', ''])[1].trim();

(async () => {
  const mods = await modsExigidos('Sonda', {});
  const c = mc.createClient({ host: '127.0.0.1', port: 25599, username: 'Amigo', version: '1.7.10', tagHost: '\0FML\0' });
  fml(c, mods);
  c.chats = [];
  c.on('chat', p => { const t = plain(p.message); c.chats.push(t); if (process.env.DEBUG) console.log('  > ' + t); });
  c.on('position', p => { c.pos = p; c.write('position', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, onGround: true }); });
  c.on('kick_disconnect', p => console.log('expulso: ' + p.reason));
  setInterval(() => { if (c.pos) c.write('flying', { onGround: true }); }, 50);
  const say = async (m, ms = 1200) => { c.chats.length = 0; c.write('chat', { message: m }); await sleep(ms); return c.chats.join('\n'); };
  await new Promise(r => c.once('login', r));
  await sleep(2500);
  cmd('mvtp Amigo hoshieky_ilhas');
  await sleep(1500);
  if (!ownFile()) { await say('/ilha criar', 1000); await sleep(12000); }
  check(!!ownFile(), 'o Amigo tem ilha');
  cmd('clear Amigo');
  await sleep(500);
  cmd('give Amigo 17 16');
  cmd('give Amigo 4 20');
  await sleep(1500);
  await say('/ilha missoes madeira');
  const before = await say('/ilha missoes');
  const pedra = t => (t.match(/Pedreiro.*/) || [''])[0];
  console.log('  antes: ' + pedra(before) + ' | feitas: ' + done(ownFile()).replace(/\n\s*/g, ' '));
  check(/20\/64/.test(pedra(before)) && /madeira/.test(done(ownFile())), 'antes: madeira feita e 20/64 pedregulhos');

  for (const [ida, volta] of [['tppos Amigo -530 4 140 0 0 world', '/ilha casa'], ['tppos Amigo -530 4 140 0 0 world', 'mvtp Amigo hoshieky_ilhas']]) {
    cmd(ida);
    let fora = '';
    for (let s = 0; s < 12 && (!fora || /20\/64/.test(pedra(fora))); s++) fora = await say('/ilha missoes', 1000);
    const p = c.pos || {};
    console.log(`  em outro mundo (${Math.round(p.x)}, ${Math.round(p.y)}, ${Math.round(p.z)}): ` + (pedra(fora) || fora.split('\n')[0]));
    check(!/20\/64/.test(pedra(fora)), 'no outro mundo o inventário é outro (o plugin de inventário trocou)');
    if (volta.startsWith('/')) { await say(volta, 500); } else { cmd(volta); }
    let after = '';
    for (let s = 1; s <= 12; s++) {
      after = await say('/ilha missoes', 1000);
      const p = c.pos || {};
      if (process.env.DEBUG) console.log(`    ${s}s (${Math.round(p.x)}, ${Math.round(p.y)}, ${Math.round(p.z)}): ` + pedra(after).replace(/\s+/g, ' '));
    }
    console.log('  depois (' + volta + '): ' + pedra(after) + ' | feitas: ' + done(ownFile()).replace(/\n\s*/g, ' '));
    check(/20\/64/.test(pedra(after)) && /madeira/.test(done(ownFile())) && /✔|feita/i.test(after.match(/Lenhador.*/)?.[0] || ''),
      'depois de ir e voltar (' + volta + '): continua igual');
  }
  c.end();
  await sleep(500);
  finish();
})();
