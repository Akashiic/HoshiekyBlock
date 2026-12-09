// Quem saiu do jogo num lugar que deixou de ter blocos (o dono apagou o Nether/End das ilhas, ou a ilha foi apagada)
// é levado para a ilha ao entrar, em vez de cair no vazio. Duas rodadas, com o servidor reiniciado no meio:
//   node vazio.js antes   o Hoshi vai para a ilha do Nether (tppos do Essentials) e sai do jogo;
//   (pare o servidor, apague <mundo>/hoshieky_ilhas/dimensions, ligue de novo)
//   node vazio.js depois  o Hoshi entra e deve aparecer na ilha, com a linha "entrou sobre o vazio" no log.
// O Crucible manda para o spawn do mundo principal quem estava num mundo que foi recriado (o mundo tem outro UUID):
// aí "depois" mostra só onde ele apareceu. Com VOID=1 o "antes" o deixa no vazio ao lado do spawn do mundo das
// ilhas, e o "depois" (sem reiniciar) confere o resgate.
// FIFO: a entrada do console; LOG: o log do servidor.
const mc = require('minecraft-protocol');
const fml = require('./fml');
const modsExigidos = require('./mods-exigidos');
const fs = require('fs');

const NAME = 'Hoshi';
const sleep = ms => new Promise(r => setTimeout(r, ms));
const cmd = m => fs.appendFileSync(process.env.FIFO, m + '\n');
const phase = process.argv[2];
// VOID=1: in place of the Nether island, a spot of the island world with nothing under it (next to the spawn):
// "depois" then needs no restart.
const TARGET = process.env.VOID ? { world: 'hoshieky_ilhas', x: 0, z: 0 } : { world: 'hoshieky_ilhas/dimensions/nether', x: 400, z: -2 };

(async () => {
  if (phase !== 'antes' && phase !== 'depois') {
    console.log('uso: node vazio.js antes|depois');
    process.exit(2);
  }
  const logStart = fs.statSync(process.env.LOG).size;
  const mods = await modsExigidos('Sonda', {});
  const client = mc.createClient({ host: '127.0.0.1', port: 25599, username: NAME, version: '1.7.10', tagHost: '\0FML\0' });
  fml(client, mods);
  const positions = [];
  let dim = null;
  client.on('login', p => { dim = p.dimension; });
  client.on('respawn', p => { dim = p.dimension; });
  client.on('position', p => {
    positions.push({ x: p.x, y: p.y - 1.62, z: p.z, dim });
    client.write('position', { x: p.x, stance: p.y - 1.62, y: p.y, z: p.z, onGround: true });
  });
  let kicked = null;
  client.on('kick_disconnect', p => { kicked = p.reason; });
  await sleep(6000);
  const first = positions[0];
  console.log('entrou em', first && `${first.x.toFixed(1)} ${first.y.toFixed(1)} ${first.z.toFixed(1)} (dimensão ${first.dim})`);
  if (phase === 'antes') {
    // Essentials refuses a teleport over the void: in VOID mode he goes to the spawn bedrock of the island world
    // (Multiverse) and walks off it, then quits before the server kicks him for flying.
    cmd(process.env.VOID ? `mvtp ${NAME} ${TARGET.world}` : `tppos ${NAME} ${TARGET.x} 101 ${TARGET.z} 0 0 ${TARGET.world}`);
    const there = () => positions.length && Math.abs(positions[positions.length - 1].x - (TARGET.x + 0.5)) < 1;
    for (let i = 0; i < 30 && !there(); i++) await sleep(500);
    await sleep(2000);
    if (process.env.VOID && there()) {
      const p = positions[positions.length - 1];
      for (let i = 1; i <= 16; i++) {
        p.x += 0.25;
        client.write('position', { x: p.x, stance: p.y, y: p.y + 1.62, z: p.z, onGround: false });
        await sleep(50);
      }
    }
    const last = positions[positions.length - 1];
    const ok = process.env.VOID ? last && last.x > TARGET.x + 3 : there();
    console.log((ok ? 'OK   ' : 'FALHA') + ` está em ${TARGET.world}: ${last && last.x.toFixed(1)} ${last && last.y.toFixed(1)} ${last && last.z.toFixed(1)} (dimensão ${dim})`);
    client.end();
    await sleep(1000);
    process.exit(ok ? 0 : 1);
  }
  const log = fs.readFileSync(process.env.LOG, 'utf8').slice(logStart);
  const rescued = /Hoshi entrou sobre o vazio .*levado para a ilha/.test(log);
  if (!rescued && !process.env.VOID) {
    const p = positions[0];
    const safe = p && p.dim === 0;
    console.log((safe ? 'OK   ' : 'FALHA') + ` o Crucible o pôs no mundo principal (${p && p.x.toFixed(1)} ${p && p.y.toFixed(1)} ${p && p.z.toFixed(1)}, dimensão ${p && p.dim})`);
    client.end();
    await sleep(1000);
    process.exit(safe ? 0 : 1);
  }
  const last = positions[positions.length - 1];
  console.log((rescued ? 'OK   ' : 'FALHA') + ' o log mostra que ele foi levado para a ilha');
  const onIsland = last && !kicked && positions.length >= 2;
  console.log((onIsland ? 'OK   ' : 'FALHA') + ` terminou em ${last && last.x.toFixed(1)} ${last && last.y.toFixed(1)} ${last && last.z.toFixed(1)} (dimensão ${dim})${kicked ? ', expulso: ' + kicked : ''}`);
  client.end();
  await sleep(1000);
  process.exit(rescued && onIsland ? 0 : 1);
})();
