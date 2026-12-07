// Times, ajudantes, distância e ilhas apagadas num Crucible de verdade. O Hoshi precisa ter ilha; o Amigo, nenhuma.
// Passos: o Amigo cria uma ilha (tem de ficar a `distancia` de todas, mesmo das antigas), vira ajudante do Hoshi
// (continua com a ilha dele), é chamado para o time (aviso, segundo clique), entra e a ilha dele é apagada aos
// poucos (o arquivo vai para dados/apagadas e fica limpa: true); no time não pode criar ilha nem mexer no time; o
// Hoshi tira ele do time; ele cria outra ilha e sai dela sozinho (é apagada). Por fim o /hb apagar da staff.
// FIFO: a entrada do console; CONFIG: o config.yml do plugin.
const mc = require('minecraft-protocol');
const fml = require('./fml');
const modsExigidos = require('./mods-exigidos');
const fs = require('fs');
const path = require('path');

const sleep = ms => new Promise(r => setTimeout(r, ms));
const cmd = m => fs.appendFileSync(process.env.FIFO, m + '\n');
const results = [];
const check = (ok, what) => { results.push(ok); console.log((ok ? 'OK   ' : 'FALHA') + ' ' + what); };
const must = (ok, what) => { check(ok, what); if (!ok) { finish(); } };
const finish = () => { console.log(`\n${results.filter(r => r).length}/${results.length} verificações passaram`); process.exit(results.every(r => r) ? 0 : 1); };
const plain = j => { try { const w = c => typeof c === 'string' ? c : (c.text || '') + (c.extra || []).map(w).join(''); return w(JSON.parse(j)).replace(/§./g, ''); } catch (e) { return String(j); } };

const DATA = path.join(path.dirname(process.env.CONFIG), 'dados');
const config = fs.readFileSync(process.env.CONFIG, 'utf8');
const SPACING = Number(config.match(/^  distancia: (\d+)/m)[1]);
const files = dir => { const d = path.join(DATA, dir); return fs.existsSync(d) ? fs.readdirSync(d).filter(f => f.endsWith('.yml')).map(f => ({ name: f, text: fs.readFileSync(path.join(d, f), 'utf8') })) : []; };
const ownedBy = (name, dir = 'ilhas') => files(dir).filter(f => new RegExp(`dono:\\n  uuid: \\S+\\n  nome: ${name}\\n`).test(f.text));
const center = text => { const m = text.match(/centro:\n  x: (-?\d+)\n  y: (-?\d+)\n  z: (-?\d+)/); return m ? [Number(m[1]), Number(m[3])] : null; };
const section = (text, key) => { const m = text.match(new RegExp(`\\n${key}:( \\{\\})?\\n((?:  .*\\n)*)`)); return m ? m[2] : ''; };

function bot(name, mods) {
  const c = mc.createClient({ host: '127.0.0.1', port: 25599, username: name, version: '1.7.10', tagHost: '\0FML\0' });
  fml(c, mods);
  c.chats = [];
  c.pos = null;
  c.on('chat', p => { const t = plain(p.message); c.chats.push(t); if (process.env.DEBUG) console.log(name + ': ' + t); });
  c.on('position', p => { c.pos = { x: p.x, y: p.y - 1.62, z: p.z }; c.write('position', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, onGround: true }); });
  c.on('kick_disconnect', p => console.log(name + ' expulso: ' + p.reason));
  c.on('error', e => console.log(name + ' erro: ' + e.message));
  setInterval(() => { if (c.pos) c.write('flying', { onGround: true }); }, 50);
  c.say = async m => { c.chats.length = 0; c.write('chat', { message: m }); await sleep(900); };
  c.heard = re => re.test(c.chats.join(' ').replace(/\s+/g, ' '));
  return c;
}

const waitFor = async (cond, ms) => { for (let t = 0; t < ms && !cond(); t += 100) await sleep(100); return cond(); };

(async () => {
  must(ownedBy('Hoshi').length === 1, 'o Hoshi tem uma ilha');
  if (ownedBy('Amigo').length) { console.log('O Amigo já tem ilha: apague com /hb apagar Amigo confirmar e rode de novo.'); process.exit(2); }
  const mods = await modsExigidos('Sonda', {});
  const hoshi = bot('Hoshi', mods);
  await new Promise(r => hoshi.once('login', r));
  const amigo = bot('Amigo', mods);
  await new Promise(r => amigo.once('login', r));
  await sleep(2500);
  for (const n of ['Hoshi', 'Amigo']) { cmd('mvtp ' + n + ' hoshieky_ilhas'); }
  await sleep(1500);

  // 1. A new island keeps the spacing from every island, the old ones included.
  await amigo.say('/ilha criar');
  must(await waitFor(() => ownedBy('Amigo').length === 1, 20000), 'o Amigo criou uma ilha');
  const mine = center(ownedBy('Amigo')[0].text);
  const others = files('ilhas').filter(f => !/nome: Amigo\n/.test(f.text.split('time:')[0])).map(f => center(f.text));
  const gap = Math.min(...others.map(o => Math.max(Math.abs(o[0] - mine[0]), Math.abs(o[1] - mine[1]))));
  check(gap >= SPACING, `a ilha do Amigo (${mine}) fica a ${gap} blocos da mais perto (distancia ${SPACING})`);
  await sleep(9000); // let it finish building and bring him over

  // 2. A helper keeps their own island.
  await hoshi.say('/ilha adicionar Amigo');
  await amigo.say('/ilha aceitar');
  check(amigo.heard(/ajuda na ilha de Hoshi/), 'o Amigo virou ajudante do Hoshi');
  check(section(ownedBy('Hoshi')[0].text, 'ajudantes').includes('Amigo'), 'o arquivo do Hoshi lista o Amigo nos ajudantes');
  check(ownedBy('Amigo').length === 1, 'o ajudante continua com a ilha dele');

  // 3. The team invite warns and asks twice; joining deletes his island.
  await hoshi.say('/ilha time add Amigo');
  await sleep(300);
  check(amigo.heard(/SUA ILHA SERÁ APAGADA/), 'o convite para o time avisa que a ilha dele será apagada');
  await amigo.say('/ilha aceitar');
  check(amigo.heard(/APAGAR E ENTRAR/) && ownedBy('Amigo').length === 1, 'aceitar pede confirmação e nada foi apagado ainda');
  const amigoIsland = ownedBy('Amigo')[0].name;
  await amigo.say('/ilha aceitar confirmar');
  check(amigo.heard(/Agora você é do time de Hoshi/), 'o Amigo entrou no time');
  const hoshiText = ownedBy('Hoshi')[0].text;
  check(section(hoshiText, 'time').includes('Amigo') && !section(hoshiText, 'ajudantes').includes('Amigo'),
    'no arquivo do Hoshi o Amigo passou de ajudante para o time');
  check(await waitFor(() => files('apagadas').some(f => f.name === amigoIsland), 5000) && !ownedBy('Amigo').length,
    'o arquivo da ilha do Amigo foi para dados/apagadas');
  check(await waitFor(() => /limpa: true/.test((files('apagadas').find(f => f.name === amigoIsland) || {}).text || ''), 60000),
    'os blocos da ilha apagada sumiram (limpa: true)');
  const home = ownedBy('Hoshi')[0].text.match(/casa:\n  x: (-?[\d.]+)\n  y: [\d.]+\n  z: (-?[\d.]+)/);
  check(await waitFor(() => amigo.pos && Math.abs(amigo.pos.x - Number(home[1])) < 3 && Math.abs(amigo.pos.z - Number(home[2])) < 3, 5000),
    'o Amigo foi levado para a ilha do time');

  // 4. In a team: no island of his own, no managing the team.
  await amigo.say('/ilha criar');
  check(amigo.heard(/Você joga no time de Hoshi/), 'no time, /ilha criar é recusado');
  await amigo.say('/ilha time add Hoshi');
  check(amigo.heard(/Só o dono/), 'quem é do time não chama gente para o time');
  await amigo.say('/ilha time lista');
  check(amigo.heard(/Time da ilha de Hoshi/) && amigo.heard(/Amigo .*Time/), '/ilha time lista mostra o Amigo no time');

  // 5. The owner takes him out: he is left without an island.
  await hoshi.say('/ilha time remover Amigo');
  check(amigo.heard(/tirado do time de Hoshi/), 'o Hoshi tirou o Amigo do time');
  check(section(ownedBy('Hoshi')[0].text, 'time') === '', 'o time do Hoshi ficou vazio');

  // 6. He makes a new island, then leaves it alone: it is deleted.
  await amigo.say('/ilha criar');
  check(await waitFor(() => ownedBy('Amigo').length === 1, 20000), 'fora do time, o Amigo cria outra ilha');
  await sleep(9000);
  const second = ownedBy('Amigo')[0].name;
  await amigo.say('/ilha sair');
  check(amigo.heard(/SUA ILHA SERÁ APAGADA/) && ownedBy('Amigo').length === 1, 'sair sozinho da ilha avisa que ela será apagada');
  await amigo.say('/ilha sair');
  check(amigo.heard(/Sua ilha foi apagada/), 'confirmado, a ilha foi apagada');
  check(await waitFor(() => files('apagadas').some(f => f.name === second) && !ownedBy('Amigo').length, 5000), 'o arquivo foi para dados/apagadas');

  // 7. Staff: /hb apagar asks for confirmation.
  await amigo.say('/ilha criar');
  check(await waitFor(() => ownedBy('Amigo').length === 1, 20000), 'o Amigo cria a terceira ilha');
  await sleep(9000);
  const third = ownedBy('Amigo')[0].name;
  cmd('hb apagar Amigo');
  await sleep(800);
  check(ownedBy('Amigo').length === 1, 'sem confirmar, /hb apagar não apaga');
  cmd('hb apagar Amigo confirmar');
  await sleep(800);
  check(amigo.heard(/A ilha de Amigo foi apagada/) && files('apagadas').some(f => f.name === third), '/hb apagar Amigo confirmar apaga e avisa');
  await sleep(1500);
  hoshi.end(); amigo.end();
  await sleep(500);
  finish();
})();
