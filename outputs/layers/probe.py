from pathlib import Path
import sys,zipfile,re,json,threading
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
sys.path.insert(0,str(Path('work/loop/qa').resolve()))
from playwright.sync_api import sync_playwright
p=Path(__file__).parent
z=zipfile.ZipFile(sys.argv[1] if len(sys.argv)>1 else 'work/quiet/unsigned.apk')
names={k:next(x.split('/')[-1] for x in z.namelist() if '/assets/'+('VisualizerFume' if k=='Fume' else 'create'+k+'PixiRuntime')+'-' in x and x.endswith('.js')) for k in ['Sonnet','Tempera','Hanabi','Fume']}
class H(BaseHTTPRequestHandler):
 def log_message(self,*a):pass
 def do_GET(self):
  if self.path=='/':
   b=(p/'SceneTest.html').read_bytes().split(b'<script')[0]
  elif self.path.endswith('.js') and 'assets/public'+self.path in z.namelist():
   b=z.read('assets/public'+self.path)
   if 'createTemperaPixiRuntime-' in self.path:
    b=b.replace(b'useBackBuffer:!0',b'useBackBuffer:!1')
   if 'VisualizerTempera-' in self.path:b+=b'\nexport {le as program,u as defaults};'
   if 'nebbiaPrograms-' in self.path:b+=b'\nexport {te as programs};'
   if 'createMetaphorRuntime-' in self.path:b+=b'\nexport {br as develop};'
   if 'FoliumMountHost-' in self.path:b+=b'\nexport {xrBind};'
   if 'VisualizerFume-' in self.path:b+=b'\nexport {xrSurface};'
   if self.path[8:] in names.values():
    if 'Fume' in self.path:b+=b'\nexport {xrFume};'
    else:b+=b'\nexport {xrInstallScene};'
    if 'Hanabi' in self.path:
     # Expose the actual partition function with synthetic scene nodes.
     a=b.index(b'xrPartition(back,front){');c=b.index(b',events:R.map',a)
     b+=b'\nexport function testPartition(R,O,N){return ({'+b[a:c]+b'}).xrPartition;}'
  else:self.send_error(404);return
  self.send_response(200);self.send_header('Content-Type','text/html' if self.path=='/' else 'text/javascript')
  self.send_header('Content-Security-Policy',"default-src 'self'; script-src 'self' 'unsafe-inline' 'unsafe-eval'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:;media-src 'none'")
  self.end_headers();self.wfile.write(b)
class Server(ThreadingHTTPServer):request_queue_size=128
s=Server(('127.0.0.1',0),H)
threading.Thread(target=s.serve_forever,daemon=True).start()
try:
 with sync_playwright() as pw:
  b=pw.chromium.launch(executable_path=r'C:\Program Files\Google\Chrome\Application\chrome.exe',args=['--disable-background-networking','--mute-audio'])
  page=b.new_page(service_workers='block')
  page.on("pageerror",lambda e:print(str(e)[:300]))
  page.goto('http://127.0.0.1:%s/'%s.server_port)
  #page.wait_for_function("document.querySelector('pre').textContent!=='PENDING'",timeout=22000)
  print(page.evaluate((p/'Playback.js').read_text(encoding='utf8')))
  exit()
  print(page.evaluate("""async()=>{
    const g=document.createElement('canvas').getContext('webgl2');
    const compile=src=>{
      const sh=g.createShader(g.FRAGMENT_SHADER);g.shaderSource(sh,src);g.compileShader(sh);
      if(!g.getShaderParameter(sh,g.COMPILE_STATUS))throw Error(g.getShaderInfoLog(sh));
    };
    const ne=await import('/assets/NEB');
    for(const scene of ['night','aquarium'])for(const glass of ['rain','dew']){
      const p=ne.programs(scene,glass);
      for(const f of [p.main,p.mainFallback]){if(!f.includes('uXRPass'))throw Error('no pass');compile(f)}
    }
    const m=await import('/assets/MET');
    if(!m.develop.includes('uXRText'))throw Error('no text');
    compile('#version 300 es\\nprecision highp float;\\n#define varying in\\n#define texture2D texture\\nout vec4 xrOutput;\\n#define gl_FragColor xrOutput\\n'+m.develop);
    PIXELS
    return "PIXEL_PASS sky=opaque text=0/255 GLSL_PASS Nebbia=8 Metaphor=1";
  }""".replace('PIXELS',"const meta=m;"+(p/'Pixels.js').read_text()).replace('NEB',next(x.split('/')[-1] for x in z.namelist() if '/nebbiaPrograms-' in x)).replace('MET',next(x.split('/')[-1] for x in z.namelist() if '/createMetaphorRuntime-' in x))))
  res=page.locator('pre').text_content()
  print(res[:750]);b.close()
  assert res.startswith('SCENE_PASS Sonnet Tempera Hanabi Fume')
finally:s.shutdown();s.server_close();z.close()


