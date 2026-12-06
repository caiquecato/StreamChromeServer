const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm'),path=require('node:path');
const script=fs.readFileSync(path.join(__dirname,'../assets/index.html'),'utf8').match(/<script>([\s\S]*?)<\/script>/)[1];
const elements=new Map(),events=new Map();
function element(id){if(!elements.has(id))elements.set(id,{value:'',textContent:'',dataset:{},style:{setProperty(name,value){this[name]=value;}},options:[],checked:false,currentTime:0,
 setAttribute(){},removeAttribute(){},pause(){},load(){},play(){return Promise.resolve();},
 addEventListener(name,fn){if(id==='mainVideo')events.set(name,fn);},
 replaceChildren(...items){this.options=items;},add(option){this.options.push(option);}});return elements.get(id);}
let finishInspection,inspectCount=0;
const playbackBodies=[],hlsStartBodies=[];
const inspection=new Promise(resolve=>finishInspection=resolve);
const context=vm.createContext({document:{getElementById:element},window:{addEventListener(){}},console,Option:class{constructor(label,value){this.textContent=label;this.value=value;}setAttribute(){}},URLSearchParams,PlayerHelpers:require('../assets/player_helpers.js'),setTimeout,clearTimeout,
 fetch:async(url,options)=>{if(url.includes('/api/inspect')){inspectCount++;return inspection;}if(url.includes('/api/hls/start')){hlsStartBodies.push(JSON.parse(options.body));return {ok:true,json:async()=>({session_id:'hls123',playlist_url:'/api/hls/hls123/index.m3u8',start:2})};}if(url.includes('/api/hls/stop')){return {ok:true,json:async()=>({stopped:true})};}if(url.includes('/api/playback')){playbackBodies.push(JSON.parse(options.body));return {ok:true,json:async()=>({start:0})};}return {ok:true,json:async()=>({})};}});
context.document.documentElement={dataset:{}};context.document.body={dataset:{}};context.document.querySelectorAll=()=>[];
context.AppUI=require('../assets/appearance.js').createController({document:context.document,storage:null,i18n:require('../assets/i18n.js'),optionConstructor:context.Option});
vm.runInContext(script,context);
(async()=>{
 element('inputUrl').value='https://example.org/movie.mkv';
 const first=context.startPlayback(0),second=context.startPlayback(0);
 finishInspection({ok:true,json:async()=>({duration:12,filename:'Movie',audio_tracks:[{index:1,label:'Audio'}],subtitles:[]})});
 await Promise.all([first,second]);
 element('mainVideo').currentTime=3; context.updateTimelineDisplay();
 assert.equal(element('seekBarContainer').style['--progress'],'25%');
 assert.equal(element('seekBarFill').style.width,'25%');
 element('mainVideo').currentTime=0;
 assert.equal(inspectCount,1,'inspection should be shared');
 assert.equal(vm.runInContext('movieTotalDuration',context),12,'latest playback must receive inspection metadata');
 assert.equal(element('selectAudio').options.length,2);
 await context.startPlayback(5.3);
 events.get('loadedmetadata')();
 assert.equal(element('mainVideo').currentTime,5.3,'advance within the keyframe stream to the requested position');
 const previousTimeout=context.setTimeout;
 let idleCallback;
 context.setTimeout=callback=>{idleCallback=callback;return null;};
 element('controlsOverlay').classList={remove(){},add(){}};
 element('mainVideo').paused=false;element('mainVideo').ended=false;
 context.resetOverlayTimer();
 assert.equal(element('playerWrapper').dataset.cursorHidden,'false');
 idleCallback();
 assert.equal(element('playerWrapper').dataset.cursorHidden,'true');
 element('mainVideo').paused=true;context.resetOverlayTimer();
 assert.equal(element('playerWrapper').dataset.cursorHidden,'false');
 context.setTimeout=previousTimeout;
 let lastHls=null;
 context.Hls=class{
  static isSupported(){return true;}
  static Events={MANIFEST_PARSED:'manifestParsed',ERROR:'error'};
  static ErrorTypes={NETWORK_ERROR:'networkError',MEDIA_ERROR:'mediaError'};
  constructor(opts){this.options=opts;this.handlers={};this.destroyed=false;lastHls=this;}
  on(ev,fn){this.handlers[ev]=fn;}
  loadSource(src){this.source=src;}
  attachMedia(el){this.media=el;}
  destroy(){this.destroyed=true;}
 };
 await context.startPlayback(5.5);
 assert.equal(hlsStartBodies[hlsStartBodies.length-1].t,5.5);
 assert.equal(lastHls.source,'/api/hls/hls123/index.m3u8');
 assert.equal(lastHls.options.startPosition,3.5,'hls.js must start at keyframe offset without double-seek');
 assert.equal(vm.runInContext('pendingSeekWithinStream',context),0,'pendingSeekWithinStream cleared for hls.js');
 context.stopHlsStream(false);
 assert.ok(lastHls.destroyed,'stopHlsStream destroys active Hls instance');
 delete context.Hls;
 await context.startPlayback(0);
 const vmDate=vm.runInContext('Date',context),prevDateNow=vmDate.now,prevClearTimeout=context.clearTimeout;
 let fakeNow=100000,scheduled=null;
 vmDate.now=()=>fakeNow;
 context.clearTimeout=id=>{if(id===999)scheduled=null;};
 context.setTimeout=fn=>{scheduled=fn;return 999;};
 const vid=element('mainVideo');
 vid.src='blob:mock';
 vid.getAttribute=name=>(name==='src'?vid.src:'');
 vid.paused=false;vid.ended=false;vid.currentTime=4.0;
 vid.buffered={length:1,start:()=>4.5,end:()=>8.0};
 events.get('play')();
 assert.ok(scheduled,'play must arm progress heartbeat');
 fakeNow+=3600;
 scheduled();
 assert.equal(vid.currentTime,4.55,'heartbeat must jump buffered micro-gap');
 vid.buffered={length:0};
 const beforeReconnects=playbackBodies.length;
 fakeNow+=4000;
 scheduled();
 await new Promise(r=>previousTimeout(r,0));
 assert.ok(playbackBodies.length>beforeReconnects,'heartbeat must reconnect frozen stream');
 assert.equal(playbackBodies[playbackBodies.length-1].t,4.55);
 vmDate.now=prevDateNow;context.setTimeout=previousTimeout;context.clearTimeout=prevClearTimeout;
 console.log('Inspecao concorrente, sessao HLS e heartbeat anti-travamento verificados.');
})().catch(error=>{console.error(error);process.exitCode=1;});
