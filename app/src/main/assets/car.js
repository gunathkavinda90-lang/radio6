(function(){
 if(window.__car||!window.AC)return;window.__car=1;
 var st={t:'',a:'',p:false},H={},last=null;
 function send(){try{AC.u(st.t||document.title||'',st.a||'',st.p)}catch(e){}}
 document.addEventListener('play',function(e){last=e.target;st.p=true;send()},true);
 document.addEventListener('pause',function(e){if(e.target===last){st.p=false;send()}},true);
 document.addEventListener('ended',function(e){if(e.target===last){st.p=false;send()}},true);
 var ms=navigator.mediaSession;
 if(ms){
  try{var sh=ms.setActionHandler.bind(ms);ms.setActionHandler=function(n,f){H[n]=f;sh(n,f)}}catch(e){}
  try{var d=Object.getOwnPropertyDescriptor(Object.getPrototypeOf(ms),'metadata'),m=ms.metadata;
   Object.defineProperty(ms,'metadata',{configurable:true,get:function(){return m},set:function(v){m=v;try{d.set.call(ms,v)}catch(e){}if(v){st.t=v.title||'';st.a=v.artist||''}send()}})}catch(e){}
 }
 window.__cmd=function(c){
  var n={play:'play',pause:'pause',next:'nexttrack',prev:'previoustrack'}[c];
  if(H[n]){try{H[n]({action:n})}catch(e){}return}
  var a=last||document.querySelector('audio,video');
  if(a&&c==='play')a.play();else if(a&&c==='pause')a.pause();
 };
})();
