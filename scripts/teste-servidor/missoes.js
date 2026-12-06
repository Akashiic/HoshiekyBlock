// Missões: o jogador recebe itens (pelo console) e confere o progresso na action bar (pacotes do NecroTempus, em
// gzip), o aviso de missão pronta, a entrega das quatro missões da etapa 1 e os efeitos de etapa completa.
// Precisa de uma ilha já criada para o Hoshi (cenário 1) e da etapa 1 ainda aberta.
const mc = require('minecraft-protocol');
const fml = require('./fml');
const fs = require('fs');
const T0=Date.now();
const log=(...a)=>console.log(`[${((Date.now()-T0)/1000).toFixed(1)}s]`,...a);
const cmd=(m)=>fs.appendFileSync(process.env.FIFO, m+'\n');
const wait=ms=>new Promise(r=>setTimeout(r,ms));
const c = mc.createClient({ host:'127.0.0.1', port:25599, username:'Hoshi', version:'1.7.10', tagHost:'\0FML\0' });
fml(c, [['necrotempus','2.1.0']]);
c.on('chat', p=>log('CHAT', (()=>{try{const o=JSON.parse(p.message);const w=c=>typeof c=='string'?c:(c.text||'')+(c.extra||[]).map(w).join('');return w(o).replace(/§./g,'')}catch(e){return p.message}})()));
c.on('position', p=>{ c.pos=p; c.write('position_look',{x:p.x,stance:p.y-1.62,y:p.y,z:p.z,yaw:p.yaw,pitch:p.pitch,onGround:true}); });
c.on('custom_payload', p=>{ if(p.channel.startsWith('FML')) return; const d=p.data; let txt=null; const zlib=require('zlib'); for(let i=0;i<d.length-2&&!txt;i++){ if(d[i]==0x1f&&d[i+1]==0x8b){ try{txt=zlib.gunzipSync(d.slice(i)).toString('utf8');}catch(e){} } } if(d.length<400) log('PAYLOAD', p.channel, d.length, txt? txt.replace(/[^\x20-\x7e\u00a0-\uffff]/g,'.').slice(0,300) : d.slice(0,24).toString('hex')); });
const st={particles:0,sounds:{},fireworks:0}; c.on('world_particles',p=>st.particles++); c.on('named_sound_effect',p=>st.sounds[p.soundName]=(st.sounds[p.soundName]||0)+1); c.on('spawn_entity',p=>{ if(p.type==76) st.fireworks++; });
c.on('kick_disconnect', p=>log('KICK', p.reason));
c.on('error', e=>log('ERR', e.message));
(async()=>{
  await wait(4000);
  c.write('chat',{message:'/ilha casa'});
  await wait(9000);
  for (const g of ['17 8','61 1','295 8']) { cmd('give Hoshi '+g); await wait(1500); }
  await wait(2000);
  for (const m of ['madeira','pedra','fornalha','sementes']) { log('--- entregar '+m); c.write('chat',{message:'/ilha missoes '+m}); await wait(1500); }
  Object.assign(st,{particles:0,sounds:{},fireworks:0});
  await wait(5000);
  log('STATS depois da etapa', JSON.stringify(st));
  c.write('chat',{message:'/ilha missoes'}); await wait(1500);
  process.exit(0);
})();
