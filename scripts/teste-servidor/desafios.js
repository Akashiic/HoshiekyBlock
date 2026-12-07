// Desafios que voltam. Põe no desafios.yml do servidor um desafio de teste (id novo a cada vez, 64 pedregulhos por um
// lingote de ferro) e confere: o painel, entregar (itens tirados, prêmio, arquivo da ilha), a recarga (o segundo
// pedido espera), um desafio trancado pela etapa, um com itens faltando, o botão no painel de missões e o
// placeholder %ilha_desafios%. O desafios.yml volta como era no fim.
// FIFO: a entrada do console; CONFIG: o config.yml do HoshiekyBlock; LOG: o out.log do servidor. Amigo com ilha e sem a
// etapa 1 completa.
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
const FILE = path.join(DIR, 'desafios.yml');
const ownFile = () => fs.readdirSync(DATA).map(f => fs.readFileSync(path.join(DATA, f), 'utf8')).find(t => /dono:\n  uuid: \S+\n  nome: Amigo\n/.test(t));
const original = fs.readFileSync(FILE, 'utf8');
const ID = 'teste' + Date.now().toString(36);
const finish = () => { fs.writeFileSync(FILE, original); cmd('hb recarregar'); console.log(`\n${results.filter(r => r).length}/${results.length} verificações passaram`); setTimeout(() => process.exit(results.every(r => r) ? 0 : 1), 1500); };
const show = t => console.log(t.split('\n').map(l => '    | ' + l).join('\n'));

(async () => {
  fs.writeFileSync(FILE, original.replace(/^desafios:\n/m, `desafios:\n  ${ID}:\n    nome: "Teste do Bot"\n    recarga: diario\n    entregar:\n      COBBLESTONE: 64\n    recompensa:\n      itens:\n        IRON_INGOT: 1\n      xp: 5\n`));
  cmd('hb recarregar');
  const mods = await modsExigidos('Sonda', {});
  const c = mc.createClient({ host: '127.0.0.1', port: 25599, username: 'Amigo', version: '1.7.10', tagHost: '\0FML\0' });
  fml(c, mods);
  c.chats = [];
  c.slots = {};
  c.on('chat', p => { const t = plain(p.message); c.chats.push(t); if (process.env.DEBUG) console.log('  > ' + t); });
  c.on('set_slot', p => { if (p.windowId === 0) c.slots[p.slot] = p.item; });
  c.on('window_items', p => { if (p.windowId === 0) p.items.forEach((it, i) => { c.slots[i] = it; }); });
  c.on('position', p => { c.pos = p; c.write('position', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, onGround: true }); });
  c.on('kick_disconnect', p => console.log('expulso: ' + p.reason));
  setInterval(() => { if (c.pos) c.write('flying', { onGround: true }); }, 50);
  const say = async (m, ms = 1500) => { c.chats.length = 0; c.write('chat', { message: m }); await sleep(ms); return c.chats.join('\n'); };
  const count = id => Object.values(c.slots).filter(it => it && it.blockId === id).reduce((n, it) => n + it.itemCount, 0);
  await new Promise(r => c.once('login', r));
  await sleep(2500);
  cmd('mvtp Amigo hoshieky_ilhas');
  await sleep(1500);
  check(!!ownFile(), 'o Amigo tem ilha');
  await say('/ilha casa', 5000);
  cmd('clear Amigo');
  await sleep(800);

  const panel = await say('/ilha desafios');
  show(panel);
  check(/DESAFIOS DA ILHA/.test(panel) && /Teste do Bot/.test(panel) && /0\/64/.test(panel), 'o painel mostra o desafio de teste e o progresso');
  check(/abre na etapa/.test(panel), 'os desafios de etapas futuras aparecem trancados');

  cmd('give Amigo 4 64');
  await sleep(1500);
  const ready = await say('/ilha desafios');
  check(/Teste do Bot.*ENTREGAR/.test(ready), 'com os itens, o desafio fica pronto para entregar');
  const done = await say('/ilha desafios ' + ID);
  show(done);
  await sleep(500);
  const file = ownFile();
  check(/Desafio Teste do Bot feito/.test(done) && /volta em/i.test(done), 'entregou, e diz quando volta');
  check(count(4) === 0 && count(265) === 1, `os pedregulhos saíram e o lingote entrou (pedregulho ${count(4)}, ferro ${count(265)})`);
  check(new RegExp(`desafios:\\n(?:.*\\n)*?  ${ID}:\\n    vezes: 1\\n    ultima: \\d+`).test(file), 'o arquivo da ilha guarda vezes e quando');

  cmd('give Amigo 4 64');
  await sleep(1500);
  const again = await say('/ilha desafios ' + ID);
  check(/já foi feito\. Volta em \d+h/.test(again) && count(4) === 64, 'o segundo pedido espera a recarga e não tira nada');
  const locked = await say('/ilha desafios colheita');
  check(/abre depois da etapa 1/.test(locked), 'desafio de etapa futura recusa');
  const lacking = await say('/ilha desafios lenhador');
  check(/ainda falta/.test(lacking) && /64x/.test(lacking), 'desafio sem os itens diz o que falta');
  const after = await say('/ilha desafios');
  check(/Teste do Bot.*volta em/.test(after), 'o painel mostra quando o desafio volta');
  const missions = await say('/ilha missoes');
  check(/\[ DESAFIOS \]/.test(missions), 'o painel de missões tem o botão dos desafios');

  if (process.env.LOG) {
    const size = fs.statSync(process.env.LOG).size;
    cmd('papi parse Amigo [%ilha_desafios%]');
    let m = null;
    for (let t = 0; t < 20 && !m; t++) { await sleep(250); m = fs.readFileSync(process.env.LOG).subarray(size).toString('utf8').match(/^\[(\d+)\]$/m); }
    const total = [...ownFile().matchAll(/    vezes: (\d+)/g)].reduce((n, x) => n + Number(x[1]), 0);
    check(!!m && Number(m[1]) === total, `%ilha_desafios% dá o total de desafios feitos (${m && m[1]} = ${total})`);
  }
  c.end();
  await sleep(500);
  finish();
})();
