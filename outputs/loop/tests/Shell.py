from pathlib import Path
import subprocess,tempfile,zipfile,threading,re,sys,json,mimetypes
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
from urllib.parse import urlsplit
scene=sys.argv[2] if len(sys.argv)>2 else "home"
assert scene in ("home","settings","queue","control","populated")
src=Path(__file__).resolve().parent
z=zipfile.ZipFile(sys.argv[1])
class H(BaseHTTPRequestHandler):
 def log_message(self,*args):pass
 def do_GET(self):
  path=urlsplit(self.path).path
  if path=='/':path='/index.html'
  name='assets/public'+path
  if not path.endswith(('.js','.html','.css','.woff','.woff2','.ttf')) or name not in z.namelist() or path in ('/registerSW.js','/sw.js'):
   self.send_error(404);return
  body=z.read(name)
  if scene=="populated" and path=="/assets/Lattice-rdWdcRuK.js":
   # Supply local metadata at the React boundary, leaving the real tile builder and DOM intact.
   marker=b"onOpenCollection:T}){let{t:E}=w(),D=K(e=>e.latticePerformanceMode)"
   assert body.count(marker)==1
   fixture=b"p=Array.from({length:36},(_,i)=>({id:String(i+1),title:'Tile '+i,name:'Tile '+i,artist:'Fixture',album:'Test',duration:180,source:'local'}));"
   body=body.replace(marker,marker.replace(b'{let',b'{'+fixture+b'let'))
  if path=='/index.html':body=body.replace(b'</body>',b'<script>'+(src/'Probe.js').read_bytes().replace(b'SCENE',scene.encode())+b'</script></body>')
  mime=mimetypes.guess_type(name)[0]
  self.send_response(200)
  self.send_header('Content-Type','text/javascript' if name.endswith('.js') else mime or 'application/octet-stream')
  self.send_header('Content-Security-Policy',"default-src 'none'; script-src 'self' 'unsafe-inline' 'unsafe-eval'; style-src 'self' 'unsafe-inline'; img-src data: blob:; font-src 'self' data:; connect-src 'self'; worker-src 'self' blob:; media-src 'none'")
  self.end_headers();self.wfile.write(body)
class Server(ThreadingHTTPServer):
 request_queue_size=128
srv=Server(('127.0.0.1',0),H)
threading.Thread(target=srv.serve_forever,daemon=True).start()
try:
 sys.path.insert(0,str(Path("work/loop/qa").resolve()))
 from playwright.sync_api import sync_playwright
 with sync_playwright() as pw:
  chrome=pw.chromium.launch(executable_path=r'C:\Program Files\Google\Chrome\Application\chrome.exe',headless=True,args=['--mute-audio','--disable-background-networking','--host-resolver-rules=MAP * ~NOTFOUND, EXCLUDE 127.0.0.1'])
  page=chrome.new_page(viewport={"width":1280,"height":800},service_workers="block")
  page.goto("http://127.0.0.1:%s/"%srv.server_port,wait_until="domcontentloaded")
  report=page.locator("#xr-report")
  print(report.text_content(timeout=24000).splitlines()[0])
  Path("work/loop/"+scene+".dom").write_text(report.text_content(),encoding="utf8")
  value=report.get_attribute('data-geometry')
  if value:
   data=list(map(int,value.split(',')))
   assert len(data)%6==0 and data[0]<0
   if scene=='populated':assert sum(v>0 for v in data[::6])>=2
   Path('work/loop/'+scene+'.csv').write_text(value)
   print('SHELL_PASS',scene,'pinned',sum(v<0 for v in data[::6]),'cards',sum(v>0 for v in data[::6]),value)
  else:print(report.text_content()[:1800]);raise RuntimeError(scene+' no geometry')
  chrome.close()
finally:
 srv.shutdown();srv.server_close();z.close()


