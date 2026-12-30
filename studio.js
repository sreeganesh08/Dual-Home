'use strict'
const $ = id => document.getElementById(id)
const apps = {
 Chats:['WhatsApp','#13a76d','call'], Feed:['Instagram','linear-gradient(135deg,#6734d1,#ee396b,#ffbd45)','cam'],
 Gallery:['Gallery','#d44960','✿'], Messages:['Messages','#4366df','mail'],
 Weather:['Weather','#369ce3','☀'], Phone:['Phone','#139564','call'],
 Chrome:['Chrome','#1875cb','search'], Camera:['Camera','#393b46','cam']
}
const paths={
 call:'M6 2H3Q1 2 2 6Q5 20 19 22Q22 22 22 20V16L16 14L13 17Q9 15 7 11L10 8L8 2Z',
 cam:'M6 2H18Q22 2 22 6V18Q22 22 18 22H6Q2 22 2 18V6Q2 2 6 2ZM6 4Q4 4 4 6V18Q4 20 6 20H18Q20 20 20 18V6Q20 4 18 4ZM12 6A6 6 0 1 0 12 18A6 6 0 1 0 12 6M12 8A4 4 0 1 0 12 16A4 4 0 1 0 12 8M18 5A1 1 0 1 0 18 7A1 1 0 1 0 18 5',
 mail:'M2 4H22V20H2ZM4 6V8L12 13L20 8V6L12 11Z',
 search:'M10 2A8 8 0 1 0 14.6 16.5L20 22L22 20L16.5 14.6A8 8 0 0 0 10 2M10 5A5 5 0 1 0 10 15A5 5 0 1 0 10 5'
}
const defaults=()=>({format:'dualhome-1',size:16,items:Object.keys(apps).map((id,i)=>{
 const [x,y]=[[38.5,10.3],[15.5,10.3],[38.5,57],[61.5,57],[84.5,10.3],[19,88.8],[50,88.8],[81,88.8]][i]
 return {apps:[id],x,y,dock:i>=5}
})})
let layout=defaults(), sel=0, historyStack=[], drag, preview=false, timer
const current=()=>layout.items[sel]
const label=item=>item.apps.length>1?'Folder':apps[item.apps[0]][0]
const clamp=(v,min,max)=>Math.round(Math.min(max,Math.max(min,v))*10)/10
function message(text){
 clearTimeout(timer);$('notice').textContent=text;$('notice').hidden=false
 timer=setTimeout(()=>$('notice').hidden=true,4200)
}
function remember(){
 historyStack.push(JSON.stringify([layout,sel]))
 if(historyStack.length>100)historyStack.shift()
 $('undo').disabled=false
}
function badge(ids){
 if(ids.length>1)return '<div class="badge folder">'+ids.map(id=>badge([id])).join('')+'</div>'
 const [,color,glyph]=apps[ids[0]]
 const art=paths[glyph]?'<svg viewBox="0 0 24 24"><path fill-rule="evenodd" d="'+paths[glyph]+'"/></svg>':glyph
 return '<div class="badge" style="background:'+color+'">'+art+'</div>'
}
function position(el,item){
 el.style.left=item.x+'%';el.style.top=item.y+'%'
 el.style.width=el.style.height=layout.size+'cqw'
}
function fields(){
 $('x').value=current().x;$('y').value=current().y;$('dock').checked=current().dock
 $('size').value=layout.size;$('scale').textContent=layout.size+'%'
}
function select(i){
 sel=i;fields()
 $('current').innerHTML=badge(current().apps)+label(current())
 $('merge').replaceChildren(new Option('Group with…',''))
 layout.items.forEach((item,j)=>{
  $('icons').children[j].classList.toggle('active',!preview&&i===j)
  if(i!==j&&item.apps.length+current().apps.length<=4)
   $('merge').add(new Option(item.apps.map(id=>apps[id][0]).join(' + '),j))
 })
 Array.from($('list').children).forEach(b=>b.classList.toggle('chosen',+b.dataset.index===sel))
 $('split').hidden=current().apps.length===1
}
function draw(){
 $('icons').replaceChildren();$('list').replaceChildren()
 $('ref').hidden=preview||!$('ref').hasAttribute('src')
 $('preview').textContent=preview?'← Edit':'▷ Preview'
 $('caption').textContent=preview?'Sample wallpaper • Your phone uses its own':'Drag icons to position • Arrow keys to fine-tune'
 layout.items.forEach((item,i)=>{
  const el=document.createElement('div')
  el.className='tile';el.tabIndex=preview?-1:0;el.setAttribute('role','button')
  el.setAttribute('aria-label',item.apps.map(id=>apps[id][0]).join(', '))
  el.innerHTML=badge(item.apps)+(item.dock?'':'<span>'+label(item)+'</span>')
  position(el,item);$('icons').append(el)
  el.onfocus=()=>select(i)
  el.onpointerdown=e=>{
   if(preview||e.button!==0)return
   select(i);remember();el.setPointerCapture(e.pointerId)
   drag={id:e.pointerId,x:e.clientX,y:e.clientY,left:item.x,top:item.y}
  }
  el.onpointermove=e=>{
   if(!drag||drag.id!==e.pointerId||!el.hasPointerCapture(e.pointerId))return
   const rect=$('phone').getBoundingClientRect()
   item.x=clamp(drag.left+100*(e.clientX-drag.x)/rect.width,10,90)
   item.y=clamp(drag.top+100*(e.clientY-drag.y)/rect.height,10,89)
   position(el,item);fields()
  }
  el.onlostpointercapture=()=>drag=null
  el.onkeydown=e=>{
   if(preview||!e.key.startsWith('Arrow'))return
   e.preventDefault();remember()
   const step=e.shiftKey?1:.1
   item.x=clamp(item.x+step*((e.key==='ArrowRight')-(e.key==='ArrowLeft')),10,90)
   item.y=clamp(item.y+step*((e.key==='ArrowDown')-(e.key==='ArrowUp')),10,89)
   position(el,item);fields()
  }
  item.apps.forEach(id=>{
   const b=document.createElement('button')
   b.innerHTML=badge([id])+apps[id][0];b.dataset.index=i
   b.onclick=()=>{preview=false;sel=i;draw();$('icons').children[i].focus({preventScroll:true})}
   $('list').append(b)
  })
 })
 select(sel);$('undo').disabled=!historyStack.length
}
$('undo').onclick=()=>{[layout,sel]=JSON.parse(historyStack.pop());draw()}
$('reset').onclick=()=>{remember();layout=defaults();sel=0;draw()}
$('preview').onclick=()=>{preview=!preview;draw()}
for(const k of ['x','y'])$(k).onchange=()=>{remember();current()[k]=clamp(+$(k).value,10,k==='x'?90:89);draw()}
$('size').oninput=()=>{remember();layout.size=+$('size').value;draw()}
$('dock').onchange=()=>{remember();current().dock=$('dock').checked;current().y=current().dock?88.8:70;draw()}
$('space').onclick=()=>{
 const dock=layout.items.filter(i=>i.dock).sort((a,b)=>a.x-b.x)
 if(!dock.length)return message('Choose “In dock” for at least one shortcut.')
 remember();dock.forEach((item,i)=>{item.x=clamp((i+.5)*100/dock.length,10,90);item.y=88.8});draw()
}
$('merge').onchange=e=>{
 if(!e.target.value)return
 remember();const target=layout.items[+e.target.value]
 target.apps.push(...current().apps);layout.items.splice(sel,1);sel=layout.items.indexOf(target);draw()
}
$('split').onclick=()=>{
 remember()
 for(const id of current().apps.splice(1)){
  const item={apps:[id],x:15,y:12,dock:false}
  while(layout.items.some(a=>tooClose(a,item))&&item.y<80){
   item.x+=23;if(item.x>90){item.y+=14;item.x=15}
  }
  layout.items.push(item)
 }
 draw()
}
function tooClose(a,b){
 return Math.abs(a.x-b.x)<layout.size && Math.abs(a.y-b.y)<(layout.size+(a.dock&&b.dock?0:5))/2.16
}
$('export').onclick=()=>{
 for(const [i,a] of layout.items.entries())if(layout.items.some(b=>b!==a&&tooClose(a,b))){
  preview=false;select(i);draw();return message('Move the overlapping icons apart or group them before exporting.')
 }
 const link=document.createElement('a')
 link.href=URL.createObjectURL(new Blob([JSON.stringify(layout)],{type:'application/json'}))
 link.download='DualHome-layout.json';link.click();setTimeout(()=>URL.revokeObjectURL(link.href),2000)
 message('Layout exported. Transfer the JSON to your phone.')
}
$('open').onclick=()=>$('json').click()
$('json').onchange=async e=>{
 const file=e.target.files[0];e.target.value='';if(!file)return
 try{
  if(file.size>8192)throw Error()
  const data=JSON.parse(await file.text())
  const range=(x,a,b)=>Number.isFinite(x)&&x>=a&&x<=b
  if(data.format!=='dualhome-1'||!range(data.size,12,18)||!Array.isArray(data.items))throw Error()
  const items=data.items.map(({apps,x,y,dock})=>{
   if(!Array.isArray(apps)||!range(apps.length,1,4)||apps.some(a=>typeof a!=='string')||!range(x,10,90)||!range(y,10,89)||typeof dock!=='boolean')throw Error()
   return {apps,x,y,dock}
  })
  if(JSON.stringify(items.flatMap(i=>i.apps).sort())!==JSON.stringify(Object.keys(apps).sort()))throw Error()
  remember();layout={format:data.format,size:data.size,items};sel=0;preview=false;draw()
 }catch{message('Choose a valid Dual Home layout JSON.')}
}
$('upload').onclick=()=>$('file').click()
$('file').onchange=e=>{
 const file=e.target.files[0];e.target.value='';if(!file)return
 if(!['image/png','image/jpeg','image/webp'].includes(file.type))return message('Use a PNG, JPEG or WebP screenshot.')
 const img=new Image();img.src=URL.createObjectURL(file)
 img.onerror=()=>{URL.revokeObjectURL(img.src);message('Unable to read this image.')}
 img.onload=()=>{
  const ratio=img.height/img.width
  if(ratio<1.55||ratio>2.55){URL.revokeObjectURL(img.src);return message('Use a full portrait screenshot.')}
  if($('ref').src)URL.revokeObjectURL($('ref').src)
  $('ref').src=img.src;$('phone').style.aspectRatio=1/ratio
  $('hint').textContent=img.width+' × '+img.height+' • Local reference'
  $('fade').disabled=false;$('remove').hidden=false;preview=false;draw()
 }
}
$('fade').oninput=e=>{$('opacity').textContent=e.target.value+'%';$('ref').style.opacity=e.target.value/100}
$('remove').onclick=()=>{
 URL.revokeObjectURL($('ref').src);$('ref').removeAttribute('src')
 $('phone').style.aspectRatio='';$('fade').disabled=true;$('remove').hidden=true
 $('hint').textContent='Use a full portrait screenshot. It stays in this tab.';draw()
}
draw()
