// Nível da ilha e ranking. O Amigo (com ilha) pede /ilha nivel, tenta de novo dentro da recarga, coloca blocos de
// diamante, pede de novo (a ilha sobe de nível), abre /ilha top e o placeholder %ilha_nivel% é lido no console.
// FIFO: a entrada do console; CONFIG: o config.yml do HoshiekyBlock (niveis.yml fica ao lado; a recarga é baixada
// para 3 s durante o teste e volta ao fim). LOG: o out.log do servidor (para o papi parse).
const mc = require('minecraft-protocol');
const fml = require('./fml');
const modsExigidos = require('./mods-exigidos');
const fs = require('fs');
const path = require('path');

const sleep = ms => new Promise(r => setTimeout(r, ms));
const cmd = m => fs.appendFileSync(process.env.FIFO, m + '\n');
const results = [];
const check = (ok, what) => { results.push(ok); console.log((ok ? 'OK   ' : 'FALHA') + ' ' + what); };
const plain = j => { try { const w = c => typeof c === 'string' ? c : (c.text || '') + (c.extra || []).map(w).join(''); return w(JSON.parse(j)).replace(/§./g, ''); } catch (e) { return String(j); } };
const DIR = path.dirname(process.env.CONFIG);
const DATA = path.join(DIR, 'dados', 'ilhas');
const LEVELS = path.join(DIR, 'niveis.yml');
const ownFile = () => fs.readdirSync(DATA).map(f => fs.readFileSync(path.join(DATA, f), 'utf8')).find(t => /dono:\n  uuid: \S+\n  nome: Amigo\n/.test(t));
const points = () => { const m = (ownFile() || '').match(/nivel:\n  pontos: (\d+)/); return m ? Number(m[1]) : null; };
const original = fs.readFileSync(LEVELS, 'utf8');
const restore = () => { fs.writeFileSync(LEVELS, original); cmd('hb recarregar'); };
const finish = () => { restore(); console.log(`\n${results.filter(r => r).length}/${results.length} verificações passaram`); setTimeout(() => process.exit(results.every(r => r) ? 0 : 1), 1500); };

(async () => {
  fs.writeFileSync(LEVELS, original.replace(/recarga-segundos: \d+/, 'recarga-segundos: 3'));
  cmd('hb recarregar');
  const mods = await modsExigidos('Sonda', {});
  const c = mc.createClient({ host: '127.0.0.1', port: 25599, username: 'Amigo', version: '1.7.10', tagHost: '\0FML\0' });
  fml(c, mods);
  c.chats = [];
  c.on('chat', p => { const t = plain(p.message); c.chats.push(t); if (process.env.DEBUG) console.log('  > ' + t); });
  c.on('position', p => { c.pos = p; c.write('position', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, onGround: true }); });
  c.on('kick_disconnect', p => console.log('expulso: ' + p.reason));
  setInterval(() => { if (c.pos) c.write('flying', { onGround: true }); }, 50);
  const say = async (m, ms = 1500) => { c.chats.length = 0; c.write('chat', { message: m }); await sleep(ms); return c.chats.join('\n'); };
  const waitChat = async (re, ms) => { for (let t = 0; t < ms; t += 250) { if (c.chats.some(l => re.test(l))) return true; await sleep(250); } return false; };
  await new Promise(r => c.once('login', r));
  await sleep(2500);
  cmd('mvtp Amigo hoshieky_ilhas');
  await sleep(1500);
  if (!ownFile()) { await say('/ilha criar', 1000); await sleep(12000); }
  check(!!ownFile(), 'o Amigo tem ilha');
  cmd('gamemode 0 Amigo');
  await say('/ilha casa', 5000); // 3 s of warm-up

  // First calculation: the card, and the points saved in the island's file.
  c.chats.length = 0;
  c.write('chat', { message: '/ilha nivel' });
  const card = await waitChat(/Faltam/, 8000);
  const text = c.chats.join('\n');
  console.log(text.split('\n').map(l => '    | ' + l).join('\n'));
  const before = points();
  check(card && /NÍVEL DA ILHA/.test(text) && /Nível \d+/.test(text), 'o painel do nível aparece');
  check(before !== null, 'os pontos foram gravados no arquivo da ilha (' + before + ')');
  check(/RANKING/.test(text) && /RECALCULAR/.test(text), 'os botões aparecem');
  const again = await say('/ilha nivel', 1200);
  check(/recalcular .* em \d+s/i.test(again), 'dentro da recarga, mostra o último cálculo e quanto falta');

  // Diamond blocks around the player, on the ground (the position's y is the eyes): each is worth more than a level.
  cmd('clear Amigo');
  await sleep(500);
  cmd('give Amigo 57 8');
  await sleep(1500);
  const fx = Math.floor(c.pos.x), fy = Math.floor(c.pos.y - 1.62) - 1, fz = Math.floor(c.pos.z);
  for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1], [1, 1], [-1, -1], [1, -1], [-1, 1]]) {
    c.write('block_place', { location: { x: fx + dx, y: fy, z: fz + dz }, direction: 1, heldItem: { blockId: 57, itemCount: 8, itemDamage: 0 }, cursorX: 8, cursorY: 16, cursorZ: 8 });
    await sleep(300);
  }
  await sleep(3500);
  c.chats.length = 0;
  c.write('chat', { message: '/ilha nivel' });
  await waitChat(/Faltam/, 8000);
  await sleep(500);
  const after = points();
  const text2 = c.chats.join('\n');
  console.log(text2.split('\n').map(l => '    | ' + l).join('\n'));
  check(after > before, `os blocos de diamante contaram (${before} → ${after} pontos)`);
  check(/Bloco de diamante/.test(text2), 'o bloco de diamante aparece entre os que mais valem');
  check(/subiu para o nível/.test(text2), 'a ilha subiu de nível e o time foi avisado');

  // Ranking.
  const top = await say('/ilha top', 1500);
  console.log(top.split('\n').map(l => '    | ' + l).join('\n'));
  check(/RANKING DAS ILHAS/.test(top) && /Amigo/.test(top) && /Nível/.test(top), 'o ranking mostra a ilha do Amigo');

  // Placeholder.
  const log = process.env.LOG;
  if (log) {
    const size = fs.statSync(log).size;
    cmd('papi parse Amigo [%ilha_nivel%|%ilha_pontos%|%ilha_posicao%]');
    await sleep(1500);
    const out = fs.readFileSync(log).subarray(size).toString('utf8');
    const m = out.match(/\[(\d+)\|(\d+)\|(\d+)\]/);
    console.log('  papi: ' + (m ? m[0] : out.trim().split('\n').pop()));
    check(!!m && Number(m[2]) === after && Number(m[1]) === Math.floor(after / 100), 'os placeholders mostram o nível e os pontos');
  }
  c.end();
  await sleep(500);
  finish();
})();
