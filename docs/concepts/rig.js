// Concept rig. Units are game units (DU); origin is the boat at the waterline; y is up-negative.
// The launcher pivot (0,-24), 35-unit muzzle and 28-unit hit half-width are the game's real numbers.
const INK='#1c2430';let uid=0;
const P=(d,f,w=2.3)=>`<path d="${d}" fill="${f}" stroke="${INK}" stroke-width="${w}" stroke-linejoin="round" stroke-linecap="round"/>`;
const F=(d,f,o=1)=>`<path d="${d}" fill="${f}" opacity="${o}"/>`;
const L=(d,c,w,o=1)=>`<path d="${d}" fill="none" stroke="${c}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round" opacity="${o}"/>`;
const E=(x,y,a,b,f,w=2.3)=>`<ellipse cx="${x}" cy="${y}" rx="${a}" ry="${b}" fill="${f}" ${w?`stroke="${INK}" stroke-width="${w}"`:''}/>`;
const G=(t,s)=>`<g transform="${t}">${s}</g>`;
const POSES={ // lids 0 open..1 shut, tilt>0 = angry, look, pupil size, mouth, squash, lift, rotation, pop = hat/lid jump, arms up
 idle:{l:.34,r:.2,t:8,k:[.5,.1],p:.36,m:'smirk',s:1,y:0,a:0,pop:0},
 blink:{l:1,r:1,t:4,k:[.5,.1],p:.36,m:'smirk',s:.98,y:0,a:0,pop:0},
 aim:{l:.93,r:.3,t:14,k:[.75,-.45],p:.3,m:'tongue',s:.97,y:0,a:-3,pop:0},
 windup:{l:.6,r:.55,t:22,k:[.7,-.3],p:.26,m:'grit',s:.84,y:0,a:-8,pop:-2},
 fire:{l:0,r:0,t:0,k:[.2,-.5],p:.24,m:'yell',s:1.12,y:-3,a:-13,pop:13},
 hurt:{l:0,r:.62,t:-14,k:[-.6,.5],p:.16,m:'ow',s:.8,y:0,a:-17,pop:18},
 panic:{l:0,r:0,t:-18,k:[0,.75],p:.17,m:'wobble',s:1.09,y:-3,a:3,pop:6,up:.55},
 cheer:{l:.52,r:.52,t:-20,k:[.3,-.3],p:.4,m:'grin',s:1.1,y:-7,a:6,pop:11,up:1},
 defeat:{l:.55,r:.55,t:-16,k:[.1,.7],p:.32,m:'flat',s:.9,y:2,a:5,pop:0},
 sink:{l:.5,r:.5,t:0,k:[.95,0],p:.34,m:'flat',s:1,y:0,a:9,pop:0,up:.2}};
function eye(x,y,r,lid,tilt,q,skin){const id='c'+(uid++),h=r*1.12;
 return `<clipPath id="${id}"><ellipse cx="${x}" cy="${y}" rx="${r}" ry="${h}"/></clipPath>`+E(x,y,r,h,'#fff6df',0)+E(x+q.k[0]*r*.46,y+q.k[1]*r*.5,r*q.p*1.15,r*q.p*1.25,INK,0)
 +`<g clip-path="url(#${id})">${G(`rotate(${tilt} ${x} ${y})`,`<rect x="${x-r*2}" y="${y-h*2.2}" width="${r*4}" height="${h*1.2+h*2*lid}" fill="${skin}" stroke="${INK}" stroke-width="2"/>`)}</g>`+E(x,y,r,h,'none')}
function mouth(m,x,y,w){const h=w*.5;return{
 smirk:()=>L(`M${x-w*.5} ${y+1}Q${x+w*.1} ${y+4} ${x+w*.62} ${y-3}`,INK,2.5)+L(`M${x+w*.5} ${y-5}l${w*.2} 2.5`,INK,1.8),
 tongue:()=>L(`M${x-w*.45} ${y}Q${x} ${y+2} ${x+w*.45} ${y-1}`,INK,2.5)+P(`M${x+w*.12} ${y+.5}q1 7 5 5.5q3.5-1.5 1.8-6.4z`,'#ef6f7d',1.8),
 grit:()=>P(`M${x-w*.55} ${y-3}h${w*1.1}v6.5h${-w*1.1}z`,'#fff6df',2)+L(`M${x-w*.2} ${y-3}v6.5M${x+w*.18} ${y-3}v6.5`,INK,1.4),
 yell:()=>P(`M${x-w*.55} ${y-4}Q${x} ${y-7} ${x+w*.6} ${y-4}Q${x+w*.55} ${y+h*1.7} ${x} ${y+h*1.6}Q${x-w*.55} ${y+h*1.5} ${x-w*.55} ${y-4}z`,'#5e1f33')+F(`M${x-w*.3} ${y+h}q${w*.3}-${h*.7} ${w*.62} 0q-${w*.3} ${h*.6}-${w*.62} 0z`,'#ef6f7d')+F(`M${x-w*.42} ${y-4.2}q${w*.42}-2 ${w*.88} 0l-1 3h-${w*.78}z`,'#fff6df'),
 ow:()=>P(`M${x-w*.32} ${y+2}Q${x-w*.2} ${y-5} ${x+w*.2} ${y-3}Q${x+w*.45} ${y+1} ${x+w*.12} ${y+6}Q${x-w*.3} ${y+7} ${x-w*.32} ${y+2}z`,'#5e1f33'),
 wobble:()=>P(`M${x-w*.6} ${y+3}q${w*.15}-7 ${w*.3}-3t${w*.3} 0t${w*.3} 0t${w*.3} 1q-1 4-${w*.3} 3t-${w*.3} 0t-${w*.3} 0t-${w*.3}-1z`,'#fff6df',2),
 grin:()=>P(`M${x-w*.7} ${y-5}Q${x} ${y+1} ${x+w*.75} ${y-6}Q${x+w*.5} ${y+h*1.25} ${x} ${y+h*1.2}Q${x-w*.55} ${y+h*1.1} ${x-w*.7} ${y-5}z`,'#fff6df')+L(`M${x-w*.35} ${y-2.5}l1.5 ${h}M${x} ${y-1.5}v${h*1.2}M${x+w*.36} ${y-3}l-1.5 ${h*1.1}`,INK,1.3),
 flat:()=>L(`M${x-w*.4} ${y+1}h${w*.8}`,INK,2.5)}[m]()}
const face=(q,s,o)=>{const{x=0,y=-56,r1=8.5,r2=6.5,gap=8,mx=1,my=13,mw=15,brow}=o;
 return eye(x-gap,y,r1,q.l,q.t,q,s)+eye(x+gap,y-1.5,r2,q.r,-q.t*.6,q,s)
 +(brow?G(`rotate(${q.t*.9} ${x-gap} ${y-r1})`,L(`M${x-gap-r1} ${y-r1-3.5}h${r1*1.9}`,brow,4.4))+G(`rotate(${-q.t*.7} ${x+gap} ${y-r2})`,L(`M${x+gap-r2} ${y-r2-4.5}h${r2*2}`,brow,4)):'')+mouth(q.m,x+mx,y+my,mw)};
const squash=(q,s,b=-6)=>G(`translate(0 ${q.y}) rotate(${q.a} 0 ${b}) translate(0 ${b}) scale(${2-q.s} ${q.s}) translate(0 ${-b})`,s);
const pop=(q,s,x=0,y=-70)=>G(`translate(0 ${-q.pop}) rotate(${q.pop*1.1} ${x} ${y})`,s);

// ---------- B: harbour junk. One soft creature per discarded object; the object is the silhouette.
const junk={
0:{skin:'#e8743b',arm:'claw',say:'A dented kettle. Boils over at everything.',d:q=>
 P('M23-30Q33-33 32-46L38-48L37-38Q35-22 21-17z','#c98a4b')+L('M-23-38Q-36-39-35-25Q-34-12-22-15',INK,8)+L('M-23-38Q-36-39-35-25Q-34-12-22-15','#7b4a3a',3.8)
 +P('M-20-44Q-32-24-24 0H24Q32-24 20-44z','#d99a55')+F('M8-43Q20-22 12-1H23Q31-23 20-43z',INK,.17)+F('M-18-39Q-25-26-22-12l5 0Q-20-26-13-39z','#fff',.45)+L('M-6-16l5 5l6-3',INK,1.5,.6)
 +P('M-20-42Q-24-68 0-70Q24-68 20-42Q0-36-20-42z','#e8743b')+face(q,'#e8743b',{y:-56,my:11})
 +pop(q,P('M-22-67Q0-60 22-67Q19-80 0-80Q-19-80-22-67z','#d99a55')+F('M4-79Q18-78 20-67L10-65z',INK,.17)+E(0,-83,4,4,'#7b4a3a'))+(q.pop>8?L('M32-53q4-6 0-11M38-53q4-7 0-14','#fff',3,.85):'')},
1:{skin:'#bfe9df',arm:'mit',say:'A lantern somebody forgot to blow out.',d:q=>
 P('M-22-8H22L18-1H-18z','#8c4a3d')+E(0,-38,24,30,'#fdf3c4',0)+P('M-13-10Q-22-34-13-58Q-7-72 1-80Q4-70 13-60Q23-38 13-10Q6-4 0-10Q-7-4-13-10z','#bfe9df')+F('M4-70Q20-52 11-12Q5-8 3-10Q14-40 4-70z',INK,.12)
 +face(q,'#bfe9df',{x:-2,y:-53,gap:6.6,r1:7.5,r2:6,mw:11,my:11})+`<rect x="-23" y="-68" width="46" height="60" rx="15" fill="#d8fff4" opacity=".16"/>`
 +L('M-22-9V-62M22-9V-62',INK,5.5)+L('M-22-9V-62M22-9V-62','#c4604a',2.4)+L('M-17-22V-52','#fff',3,.6)
 +pop(q,P('M-26-63H26L16-76H-16z','#c4604a')+F('M4-76H16L25-64H12z',INK,.17)+L('M-10-77Q-10-88 0-88Q10-88 10-77',INK,4.5))},
2:{skin:'#f3e3cf',arm:'mit',say:'A dumpling steamer with a tenant.',d:q=>
 P('M-29-32H29L26 0H-26z','#d8b070')+F('M10-32H29L26 0H8z',INK,.14)+L('M-28-22H28M-27-11H27','#8a5f38',2.2)+P('M-31-37H31V-29H-31z','#e8c88c')
 +P('M-24-37Q-31-58-10-64Q-5-72 0-72Q6-72 10-64Q31-58 24-37z','#f3e3cf')+L('M-7-64Q-3-59 0-68Q3-59 8-64',INK,1.7)+face(q,'#f3e3cf',{y:-53,my:10,mw:17})
 +pop(q,G('rotate(-14 -20 -70)',P('M-30-68Q-4-84 24-68L22-64H-28z','#d8b070')+P('M-7-79h9v-5h-9z','#8a5f38')))},
3:{skin:'#79b85c',arm:'claw',say:'A ship’s compass that has never found north.',d:q=>
 P('M-20-5H20L25 2H-25z','#6b4a37')+E(0,-39,31,33,'#c99a45')+E(0,-39,25.5,27.5,'#79b85c')+F('M10-65Q30-44 14-15Q24-22 25.5-39Q24-60 10-65z',INK,.16)
 +G(`rotate(${q.pop*22+20} 0 -39)`,F('M0-64l3 9h-6z','#d9483b')+F('M0-14l3-9h-6z','#fff6df'))+face(q,'#79b85c',{x:-4,y:-51,gap:9,r1:9.5,r2:7,my:13,mw:15})
 +L('M-19-58Q-11-65 0-66','#fff',3,.6)+pop(q,E(0,-75,6,5,'#c99a45'),0,-75)},
4:{skin:'#46607c',arm:'fin',say:'An ice bucket. Extremely chilled.',d:q=>
 P('M-20-44Q-24-66 0-68Q24-66 20-44z','#46607c')+face(q,'#46607c',{x:-3,y:-57,my:9.5,mw:12,brow:'#e9b64c'})
 +P('M-28-40H28L20 0H-20z','#b9cfdb')+F('M9-40H28L20 0H8z',INK,.15)+L('M-26-31H26M-22-9H22','#6f8b9c',2.4)+L('M-19-29l3 15','#fff',3.4,.75)+P('M-31-44H31V-37H-31z','#d8e6ee')
 +pop(q,P('M-15-66l9-12l12 3l1 11z','#e2f7ff',2)+P('M3-65l3-9l11-1l2 10z','#c5ebfa',2))+P('M-27-50l5-8l9 2l1 7z','#e2f7ff',2)},
5:{skin:'#e6a7c0',arm:'tent',say:'A fishbowl keeping its own moon.',d:q=>
 E(0,-36,31,31,'#a8def0')+E(0,-36,28,28,'#5fb3cf',0)+F('M-27-40Q-13-45 0-40T27-41Q28-8 0-8T-27-40z','#3f93b4')
 +P('M-17-12Q-26-30-16-52Q-3-65 11-52Q24-30 15-12Q0-5-17-12z','#e6a7c0')+face(q,'#e6a7c0',{x:-4,y:-47,gap:7.5,r1:8.5,r2:6.8,my:12,mw:11})+E(18,-20,3,3,'#dff6ff',1.4)+E(23,-30,2,2,'#dff6ff',1.4)
 +L('M-22-52Q-17-60-8-62','#fff',4,.8)+P('M-19-65H19V-59H-19z','#cdeef8')+pop(q,P('M10-84A13 13 0 1 0 14-66A10 10 0 0 1 10-84z','#f7dc83')),bowl:1},
6:{skin:'#5a4b8a',arm:'tent',say:'An ink bottle. Stains on contact.',d:q=>
 P('M-27-4Q-31-34-15-42V-50H15V-42Q31-34 27-4Q0 3-27-4z','#8fb0b8')+F('M-24-6Q-26-24-20-27Q0-21 21-28Q26-24 24-6Q0 0-24-6z','#352c5c')+F('M-20-32Q-24-22-22-12l5 1Q-19-24-13-34z','#fff',.55)+P('M-14-20h27v13h-27z','#f3e3b8',1.7)+L('M-9-15h16M-9-11h10','#352c5c',1.6)
 +P('M-15-46Q-26-58-16-68Q-9-80 1-76Q17-79 18-64Q25-54 15-46Q12-38 8-46Q4-36-1-45Q-7-35-9-45Q-13-40-15-46z','#5a4b8a')+F('M5-76Q18-74 17-62Q22-52 13-47Q17-62 5-76z',INK,.2)+face(q,'#5a4b8a',{y:-61,gap:7.4,my:11,mw:13})
 +pop(q,P('M-9-79h17l-2-9h-13z','#b7794a'))},
7:{skin:'#f2c33d',arm:'fin',say:'A leaky boot. Louder than it looks.',d:q=>
 P('M-22-50H12V-26Q34-25 36-8V0H-22z','#3f7d70')+F('M2-50H12V-26Q34-25 36-8V0H8Q12-20 2-50z',INK,.17)+P('M-24 0H38V-6H-24z','#24493f')+L('M-16-40v24','#fff',3.4,.45)+P('M-25-54H15V-46H-25z','#4f9a89')
 +P('M-20-52Q-26-78-5-79Q18-79 14-52z','#f2c33d')+L('M-8-79q-1-8 5-9M-4-79q3-6 9-5',INK,2.4)+face(q,'#f2c33d',{x:-4,y:-65,my:10,mw:12})+F('M27-14q4 6 0 9q-4-3 0-9z','#8fdcf2')},
8:{skin:'#b0608f',arm:'tent',say:'A beach umbrella with opinions.',d:q=>
 L('M0-60V-4',INK,6)+P('M-19-3Q-27-24-20-46Q-2-60 16-46Q26-22 17-3Q11 5 6-3Q0 6-6-3Q-12 5-19-3z','#b0608f')+F('M8-48Q25-30 16-3Q11 2 9-1Q19-26 8-48z',INK,.18)+face(q,'#b0608f',{x:-4,y:-44,my:12,mw:12})
 +G(`translate(0 ${-q.pop*.7}) scale(1 ${1+q.pop*.012})`,P('M-36-53Q-31-84 0-85Q31-84 36-53Q28-59 21-53Q11-60 0-53Q-11-60-21-53Q-28-59-36-53z','#f3e3cf')+F('M-21-53Q-19-74 0-84Q-3-70 0-53Q-11-60-21-53zM21-53Q19-74 0-84Q31-84 36-53Q28-59 21-53z','#e0604c')+L('M-21-53Q-19-74 0-84Q19-74 21-53M0-84V-53',INK,1.8)+E(0,-87,3,3,'#f7dc83'))},
9:{skin:'#a9a49a',arm:'fin',say:'Ballast. Refuses to be thrown overboard.',d:q=>
 P('M-29-2Q-36-22-26-42Q-22-62-4-67Q14-71 22-54Q34-40 30-20Q32-6 27 0H-25z','#a9a49a')+F('M6-67Q21-66 23-52Q34-38 30-20Q32-6 27 0H10Q26-28 6-67z',INK,.17)+L('M-21-20l6 4l-2 6M16-14l5-5',INK,1.7,.6)+face(q,'#a9a49a',{x:-5,y:-48,gap:9,r1:7.5,r2:7.5,my:12,mw:15,brow:'#5f8a4a'})
 +pop(q,P('M-20-58Q-24-68-15-69Q-14-78-4-74Q3-80 9-72Q19-72 17-62Q8-68 1-64Q-8-68-20-58z','#6da257'))+P('M-27-26l4-8h5l4 8z','#f3ead2',1.8)}};

// ---------- A: tide-pool softies. One boneless body each; the whole body is the expression.
const soft={
0:{skin:'#ef6b48',arm:'claw',big:1,say:'A fiddler crab whose claw got the growth spurt.',d:q=>
 L('M-24-10l-11 7M-22-4l-9 8M24-10l10 6',INK,6)+L('M-24-10l-11 7M-22-4l-9 8M24-10l10 6','#ef6b48',2.6)
 +L(`M-9-40L${-12+q.a*.5}-58M9-40L${11+q.a*.5}-61`,INK,8)+L(`M-9-40L${-12+q.a*.5}-58M9-40L${11+q.a*.5}-61`,'#ef6b48',4)
 +P('M-32-24Q-31-46 0-46Q31-46 32-24Q29-1 0-1Q-29-1-32-24z','#ef6b48')+F('M8-46Q31-45 32-24Q29-1 0-1Q26-16 8-46z',INK,.16)+F('M-25-32Q-20-41-6-41Q-18-36-21-27z','#fff',.5)
 +eye(-12+q.a*.5,-66,9.5,q.l,q.t,q,'#ef6b48')+eye(11+q.a*.5,-68,7.5,q.r,-q.t*.6,q,'#ef6b48')+mouth(q.m,-9,-32,20)},
1:{skin:'#c8dcf0',arm:'tent',say:'A moon jelly in a permanent bad mood.',d:q=>
 [-18,-9,0,9,18].map((x,i)=>L(`M${x}-32q${i%2?6:-6} 10 0 18t0 14`,INK,7)+L(`M${x}-32q${i%2?6:-6} 10 0 18t0 14`,'#a9c3e2',3.4)).join('')
 +P('M-33-34Q-36-80 0-81Q36-80 33-34Q26-27 20-34Q13-26 7-34Q0-26-7-34Q-14-26-20-34Q-27-27-33-34z','#c8dcf0')+F('M10-80Q35-74 33-34Q28-30 22-33Q28-62 10-80z',INK,.13)+F('M-26-54Q-24-72-8-75Q-18-66-20-52z','#fff',.8)+face(q,'#c8dcf0',{x:-4,y:-57,gap:10,r1:9.5,r2:7.5,mw:17,my:13})},
6:{skin:'#4b4f86',arm:'tent',say:'A squid with too much forehead and a plan.',d:q=>
 [-17,-6,6,17].map((x,i)=>L(`M${x*.8}-20Q${x*1.7}-10 ${x*1.5} 2`,INK,9)+L(`M${x*.8}-20Q${x*1.7}-10 ${x*1.5} 2`,'#4b4f86',4.8)).join('')
 +P('M-19-22Q-25-40-17-52L-31-62Q-15-68-9-79Q-3-90 2-90Q8-88 12-78Q18-68 32-64L18-52Q26-40 19-22Q0-13-19-22z','#4b4f86')+F('M3-90Q9-87 12-78Q18-68 32-64L18-52Q26-40 19-22Q12-18 6-18Q22-46 3-90z',INK,.2)+F('M-9-66q3-8 8-12q-1 8-4 13z','#fff',.35)+face(q,'#4b4f86',{x:-2,y:-49,gap:9,r1:10,r2:7.5,my:13,mw:12})},
4:{skin:'#e7c04b',arm:'fin',say:'A pufferfish. Inflates when contradicted.',d:q=>{const k=1+q.pop*.012;return G(`translate(0 -34) scale(${k}) translate(0 34)`,
 [...Array(12)].map((_,i)=>{const a=i*30*Math.PI/180,x=Math.cos(a),y=Math.sin(a);return P(`M${x*28-y*4} ${-36+y*28+x*4}L${x*37} ${-36+y*37}L${x*28+y*4} ${-36+y*28-x*4}z`,'#fff6df',1.8)}).join('')
 +E(0,-36,30,30,'#e7c04b')+F('M-29-28Q0-16 29-28Q24-6 0-6T-29-28z','#fff6df')+F('M10-64Q32-50 29-28Q20-8 4-6Q26-32 10-64z',INK,.15)+E(-17,-56,3,2.4,'#b98a2c',0)+E(16,-59,4,2.6,'#b98a2c',0)+E(3,-61,2.4,1.8,'#b98a2c',0)+face(q,'#e7c04b',{x:-4,y:-48,gap:11,r1:9.5,r2:8,my:12,mw:14}))}}};

// ---------- C: disreputable seabirds. The beak does the acting; the body is a sack.
const beak=(q,x,y,len,h,c,c2)=>{const g={yell:15,grin:9,ow:11,wobble:6,grit:2,tongue:3}[q.m]||0;
 return P(`M${x} ${y+h*.35}L${x+len*.86} ${y+h*.3+g}Q${x+len*.5} ${y+h+g*1.25} ${x} ${y+h}z`,c2)+(g>5?F(`M${x+3} ${y+h*.4}L${x+len*.7} ${y+h*.3+g*.8}L${x+3} ${y+h*.72}z`,'#5e1f33'):'')+P(`M${x} ${y-h*.55}Q${x+len*.7} ${y-h*.6} ${x+len} ${y+h*.35-g*.25}Q${x+len*.94} ${y+h*.75} ${x+len*.86} ${y+h*.35}L${x} ${y+h*.4}z`,c)};
const bird={
0:{skin:'#f1ead8',arm:'wing',wing:'#8d9aa6',say:'A gull. Owner of everyone’s chips.',d:q=>
 P('M-24 0Q-33-28-20-44Q-20-73-3-74Q14-74 13-50Q28-34 22 0z','#f1ead8')+F('M3-73Q14-70 13-50Q28-34 22 0H8Q22-30 3-73z',INK,.13)+P('M-6-74l-4-8l6 3l1-7l5 9','#f1ead8',2)+beak(q,7,-55,31,9,'#f0a332','#d98324')+face({...q,m:'smirk'},'#f1ead8',{x:-4,y:-60,gap:6.5,r1:7.5,r2:6,my:900})},
1:{skin:'#9fb2bf',arm:'wing',wing:'#7e93a3',say:'A shoebill. Has not blinked since Tuesday.',d:q=>
 P('M-26 0Q-32-30-20-46Q-25-80-2-81Q18-81 15-52Q29-34 24 0z','#9fb2bf')+F('M4-81Q18-78 15-52Q29-34 24 0H9Q24-34 4-81z',INK,.15)+L('M-10-80q-7-5-10-3M-7-81q-4-7-8-7',INK,2.6)+beak(q,-1,-53,34,17,'#d9b98a','#b98f5e')+face({...q,m:'smirk',l:Math.max(q.l,.3),r:Math.max(q.r,.3)},'#9fb2bf',{x:-3,y:-65,gap:8.5,r1:7.5,r2:7,my:900})},
6:{skin:'#2f3a4a',arm:'wing',wing:'#3f4d61',say:'A cormorant drying off from the last crime.',d:q=>
 P('M-24 0Q-28-26-13-38Q-17-50-14-68Q-10-84 3-83Q16-81 13-66Q8-52 12-38Q28-26 24 0z','#2f3a4a')+F('M-9-30Q0-22 10-30Q16-12 10 0H-10Q-15-14-9-30z','#5d6e85')+P('M-6-82l-9-6l5 9l-9 0l8 5','#2f3a4a',2)+beak(q,8,-66,30,7,'#e5cf7a','#c9a93f')+face({...q,m:'smirk'},'#2f3a4a',{x:-1,y:-69,gap:6.4,r1:7,r2:5.8,my:900})},
4:{skin:'#f4f0e4',arm:'wing',wing:'#27303c',say:'A puffin who peaked at the hat shop.',d:q=>
 P('M-27 0Q-36-30-24-50Q-22-74 0-75Q22-74 22-50Q35-30 27 0z','#27303c')+P('M-16-3Q-24-30-14-46Q-16-66 0-67Q16-66 15-46Q24-28 16-3z','#f4f0e4',1.8)+beak(q,3,-50,29,16,'#ee6a3c','#f2c33d')+L('M14-58l1 13M21-57l1 11','#f7dc83',2.6)+face({...q,m:'smirk'},'#f4f0e4',{x:-3,y:-59,gap:7.5,r1:7.5,r2:6,my:900})+pop(q,P('M-19-73H17l-3-5h-3v-13h-21v13h-6z','#3e6f8f')+F('M-13-82h24v4h-24z','#ee6a3c'))}};
const SETS={junk,soft,bird};

const rot=(x,y,a)=>{const r=-a*Math.PI/180;return[x*Math.cos(r)-y*Math.sin(r),-24+x*Math.sin(r)+y*Math.cos(r)]};
function limb(c,x0,y0,x1,y1,front){const mx=(x0+x1)/2+(front?-4:3),my=Math.max(y0,y1)+7,t=c.arm=='tent'?7:5.4,col=c.wing||c.skin;
 let s=L(`M${x0} ${y0}Q${mx} ${my} ${x1} ${y1}`,INK,t+4.4)+L(`M${x0} ${y0}Q${mx} ${my} ${x1} ${y1}`,col,t);const h=c.big&&front?1.75:1;
 return s+G(`translate(${x1} ${y1}) scale(${h}) rotate(${front?-12:20})`,{claw:()=>P('M-5 3Q-8-8 1-9L-1-3L4-8Q10-3 5 3Q0 7-5 3z',col,2.1),mit:()=>E(0,-1,5,4.6,col,2.1),fin:()=>P('M-6 3Q-5-7 5-7Q8-1 3 4Q-2 6-6 3z',col,2.1),tent:()=>P('M-5 3Q-7-6 1-7Q8-6 6 0Q4 4 1 1Q3-2 0-2Q-2 1 0 5Q-3 6-5 3z',col,2.1),wing:()=>P('M-6 3Q-6-6 2-7L8-5L5-2L8 0L4 2L5 5Q-2 7-6 3z',col,2.1)}[c.arm]())}
/** One captain in a boat. aim: degrees, 0 = toward the rival, 90 = up. */
function captain(set,id,pose,aim=57,o={}){const c=SETS[set][id],q=typeof pose=='string'?POSES[pose]:pose,kick=q.kick||(pose=='fire'?4:0),up=q.up||0,b=o.boat??0;
 const g1=rot(-6-kick,7,aim),g2=rot(13-kick,8,aim),mix=(p,u)=>[p[0]+(u[0]-p[0])*up,p[1]+(u[1]-p[1])*up];
 const h2=mix(g2,[-33,-72]),h1=mix(g1,[33,-74]),lean=(aim>62?-(aim-62)*.22:0);
 const gun=G(`translate(0 -24) rotate(${-aim})`,`<image href="art/gun.png" x="${-24-kick}" y="-20" width="64" height="40"/>`+E(6.5-kick,1.5,4.6,4.6,o.ammo||'#ed626a',1.6)+(pose=='fire'?F('M36-5l10-6l-2 6l13 1l-10 4l11 6l-14-1l1 6z','#ffd76b')+F('M37-3l8 1l6 2l-7 3l-6 0z','#fff'):''));
 return `<image href="art/bb${b}.png" x="-64" y="-48" width="128" height="80"/>`+G(`translate(${lean} -8)`,limb(c,17,-22,h1[0]-lean,h1[1]+8,0)+squash(q,c.d(q)))
 +`<image href="art/bf${b}.png" x="-64" y="-48" width="128" height="80"/>`+gun+G(`translate(${lean} 0)`,limb(c,-19,-29,h2[0]-lean,h2[1],1))}
