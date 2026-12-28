// node docs/concepts/export.js [path-to-headless-chromium]
// Writes exports/<set>/<id>-<name>.svg (artist reference, no boat) and, with a browser, a reaction sheet PNG per captain and one mock scene per set.
const fs=require('fs'),path=require('path'),os=require('os'),{execFileSync}=require('child_process');
process.chdir(__dirname);
const R=new Function(fs.readFileSync('rig.js','utf8')+';return{captain,SETS,POSES,squash,E}')(),{captain,SETS,POSES,squash}=R;
const NAMES=['pip','boo','mochi','dizzy','puck','luna','inky','puddle','tenta','pebble'],DIR={junk:'harbour-junk',soft:'tide-pool',bird:'seabirds'};
const SHOW=[['idle',50],['aim',70],['windup',70],['fire',35],['hurt',50],['panic',50],['cheer',50],['defeat',50],['sink',50]];
const browser=process.argv[2],tmp=fs.mkdtempSync(path.join(os.tmpdir(),'wb-export-'));
const inline=s=>s.replace(/href="art\/([^"]+)"/g,(_,f)=>`href="data:image/${f.endsWith('jpg')?'jpeg':'png'};base64,${fs.readFileSync('art/'+f).toString('base64')}"`);
function shot(svg,out,w,h){if(!browser)return;const f=path.join(tmp,'p.html');fs.writeFileSync(f,`<meta charset=utf-8><body style="margin:0;background:transparent">${inline(svg)}`);
 execFileSync(browser,['--no-sandbox','--disable-gpu','--hide-scrollbars','--default-background-color=00000000',`--window-size=${w},${h}`,`--screenshot=${path.resolve(out)}`,'file://'+f],{stdio:'ignore',timeout:40000})}
for(const set in SETS){const dir='exports/'+DIR[set];fs.mkdirSync(dir,{recursive:true});
 for(const id in SETS[set]){const c=SETS[set][id],name=`${dir}/${String(id).padStart(2,'0')}-${NAMES[id]}`;
  fs.writeFileSync(name+'.svg',`<svg xmlns="http://www.w3.org/2000/svg" viewBox="-60 -110 120 120" width="960" height="960"><title>${NAMES[id]}: concept sketch, not final art</title>${squash(POSES.idle,c.d(POSES.idle))}</svg>\n`);
  let s='';const cell=(i,label,g)=>s+=`<g transform="translate(${(i%5)*150+75} ${(i/5|0)*172+122})">${g}<text y="40" text-anchor="middle" font-family="sans-serif" font-size="11" font-weight="700" fill="#17303a">${label}</text></g>`;
  SHOW.forEach(([p,a],i)=>cell(i,p,captain(set,id,p,a)));
  cell(9,'outline, 80 px tall',`<g filter="url(#k)" transform="scale(.5)">${squash(POSES.idle,c.d(POSES.idle))}</g>`);
  shot(`<svg xmlns="http://www.w3.org/2000/svg" width="1500" height="730" viewBox="0 -20 750 365"><filter id="k"><feColorMatrix values="0 0 0 0 .08 0 0 0 0 .1 0 0 0 0 .13 0 0 0 1 0"/></filter><rect y="-20" width="750" height="365" fill="#a9d9ec"/>${s}</svg>`,name+'.png',1500,730)}
 const ids=Object.keys(SETS[set]),im=(f,x,y,w,h)=>`<image href="art/${f}" x="${x}" y="${y}" width="${w}" height="${h}"/>`;
 const COL=['red','violet','gold','blue','green'],MAP=['0011  2233','001 2 2 33',' 01 2   34','  1     4 '];
 const scene=im('arena.jpg',0,0,1000,560)+[0,500].map(o=>MAP.map((r,y)=>[...r].map((c,x)=>c==' '?'':im(COL[c]+'.png',o+33+x*38+(y%2)*19,35+y*33,58,58)).join('')).join('')).join('')
  +[43,71,99,127,155,306,334,362,390,418].map(y=>im('pillar.png',489.5,y,20.5,28.5)).join('')+[0,1,2,3].map(i=>im('body.png',i*256,452,256,256)).join('')
  +`<g transform="translate(262 452)">${captain(set,ids[0],'fire',52)}</g><g transform="translate(738 452) scale(-1 1)">${captain(set,ids[1],'panic',58,{boat:1,ammo:'#4eacd7'})}</g>`+im('crest.png',0,438,512,32)+im('crest.png',512,438,512,32)
  +`<g><rect x="8" y="530" width="236" height="22" rx="6" fill="#0009"/><text x="18" y="546" font-family="sans-serif" font-size="13" font-weight="700" fill="#fff">Concept mock-up, not a screenshot</text></g>`;
 shot(`<svg xmlns="http://www.w3.org/2000/svg" width="1500" height="840" viewBox="0 0 1000 560">${scene}</svg>`,`exports/mock-scene-${DIR[set]}.png`,1500,840)}
fs.rmSync(tmp,{recursive:true});
