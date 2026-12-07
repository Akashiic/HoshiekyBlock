// Biomas da ilha. O Amigo (dono, sem a etapa 1) abre /ilha bioma, muda para Floresta (o arquivo da ilha e o bioma do
// mundo no centro mudam, e o cliente recebe os chunks de novo), a recarga recusa a próxima troca, um bioma de etapa
// futura recusa, e %ilha_bioma% dá o nome. A ilha termina em Floresta: reinicie o servidor e rode com DEPOIS=1 para
// conferir que o bioma continua depois de os chunks carregarem de novo.
// FIFO: a entrada do console; CONFIG: o config.yml do HoshiekyBlock; LOG: o out.log do servidor.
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
const FILE = path.join(DIR, 'biomas.yml');
const ownFile = () => fs.readdirSync(DATA).map(f => fs.readFileSync(path.join(DATA, f), 'utf8')).find(t => /dono:\n  uuid: \S+\n  nome: Amigo\n/.test(t));
const original = fs.readFileSync(FILE, 'utf8');
const cooldown = m => { fs.writeFileSync(FILE, original.replace(/recarga-minutos: \d+/, 'recarga-minutos: ' + m)); cmd('hb recarregar'); };
const finish = () => { fs.writeFileSync(FILE, original); cmd('hb recarregar'); console.log(`\n${results.filter(r => r).length}/${results.length} verificações passaram`); setTimeout(() => process.exit(results.every(r => r) ? 0 : 1), 1500); };
const show = t => console.log(t.split('\n').map(l => '    | ' + l).join('\n'));
/** Runs a console command and returns what the log got from it. */
async function console_(line, re) {
  const size = fs.statSync(process.env.LOG).size;
  cmd(line);
  for (let t = 0; t < 20; t++) {
    await sleep(250);
    const out = fs.readFileSync(process.env.LOG).subarray(size).toString('utf8');
    if (re.test(out)) return out;
  }
  return fs.readFileSync(process.env.LOG).subarray(size).toString('utf8');
}

(async () => {
  const mods = await modsExigidos('Sonda', {});
  const c = mc.createClient({ host: '127.0.0.1', port: 25599, username: 'Amigo', version: '1.7.10', tagHost: '\0FML\0' });
  fml(c, mods);
  c.chats = [];
  c.chunks = 0;
  c.on('chat', p => { const t = plain(p.message); c.chats.push(t); if (process.env.DEBUG) console.log('  > ' + t); });
  c.on('map_chunk', () => c.chunks++);
  c.on('map_chunk_bulk', () => c.chunks++);
  c.on('position', p => { c.pos = p; c.write('position', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, onGround: true }); });
  c.on('kick_disconnect', p => console.log('expulso: ' + p.reason));
  setInterval(() => { if (c.pos) c.write('flying', { onGround: true }); }, 50);
  const say = async (m, ms = 1500) => { c.chats.length = 0; c.write('chat', { message: m }); await sleep(ms); return c.chats.join('\n'); };
  await new Promise(r => c.once('login', r));
  await sleep(2500);
  cmd('mvtp Amigo hoshieky_ilhas');
  await sleep(1500);
  await say('/ilha casa', 5000);

  if (process.env.DEPOIS) {
    const info = await console_('hb info Amigo', /no centro: \w+/);
    check(/Bioma: Floresta \(no centro: FOREST\)/.test(info), 'depois de reiniciar, a ilha continua Floresta no mundo: ' + (info.match(/Bioma:.*/) || [''])[0]);
    cooldown(0);
    await sleep(800);
    const back = await say('/ilha bioma planicies');
    check(/agora é Planícies/.test(back), 'volta para Planícies');
    c.end();
    await sleep(500);
    return finish();
  }

  cooldown(0);
  await sleep(800);
  const before = await console_('hb info Amigo', /no centro: \w+/);
  console.log('  ' + (before.match(/Bioma:.*/) || ['?'])[0].trim());
  if (!/no centro: PLAINS/.test(before)) { await say('/ilha bioma planicies', 2500); }
  const panel = await say('/ilha bioma');
  show(panel);
  check(/BIOMA DA ILHA/.test(panel) && /Planícies\s+atual/.test(panel) && /Floresta\s+ESCOLHER/.test(panel), 'o painel mostra o bioma atual e os que dá para escolher');
  check(/Taiga\s+abre na etapa 1/.test(panel) && /Ilha de cogumelos\s+abre na etapa 4/.test(panel), 'os biomas de etapas futuras aparecem trancados');

  c.chunks = 0;
  const changed = await say('/ilha bioma floresta', 2500);
  show(changed);
  check(/agora é Floresta/.test(changed), 'mudou para Floresta');
  check(/bioma:\n  tipo: FOREST\n  mudado-em: \d+/.test(ownFile()), 'o arquivo da ilha guarda o bioma');
  const info = await console_('hb info Amigo', /no centro: \w+/);
  check(/no centro: FOREST/.test(info), 'o bioma do mundo no centro da ilha virou FOREST');
  check(c.chunks > 10, `o cliente recebeu os chunks de novo (${c.chunks} pacotes)`);

  cooldown(10);
  await sleep(800);
  const wait = await say('/ilha bioma planicies');
  check(/mudar o bioma de novo em \d+min/.test(wait), 'a recarga recusa outra troca logo em seguida');
  const locked = await say('/ilha bioma taiga');
  check(/abre depois da etapa 1/.test(locked), 'bioma de etapa futura recusa');
  const unknown = await say('/ilha bioma lua');
  check(/Não existe o bioma lua/.test(unknown), 'bioma que não existe recusa');
  const papi = await console_('papi parse Amigo [%ilha_bioma%]', /\[[^\]]*\]\s*$/m);
  check(/^\[Floresta\]$/m.test(papi), '%ilha_bioma% dá o nome do bioma');
  c.end();
  await sleep(500);
  finish();
})();
