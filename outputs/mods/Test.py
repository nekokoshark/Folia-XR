from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
from pathlib import Path
import threading,zipfile,re,subprocess
P=Path(__file__).resolve().parent
import sys,uuid
z=zipfile.ZipFile(sys.argv[1] if len(sys.argv)>1 else 'work/mods/integrated-unsigned.apk')
class Handler(BaseHTTPRequestHandler):
 def log_message(self,*args):pass
 def do_GET(self):
  if self.path=='/':
   b=(P/'PixiTest.html').read_bytes()
   mime='text/html'
  elif re.fullmatch(r'/assets/[\w.-]+\.js',self.path) and 'assets/public'+self.path in z.namelist():
   b=z.read('assets/public'+self.path)
   if 'createLumierePixiRuntime-' in self.path:b+=b'\nexport {xrSurface,xrSplitPixi,U,foliaXRLumiereBackdrop};'
   if 'FoliumMountHost-' in self.path:b+=b'\nexport {xrBind};'
   mime='text/javascript'
  else:self.send_error(404);return
  self.send_response(200);self.send_header('Content-Type',mime)
  self.send_header('Content-Security-Policy',"default-src 'self'; script-src 'self' 'unsafe-inline' 'unsafe-eval'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:")
  self.end_headers();self.wfile.write(b)
server=ThreadingHTTPServer(('127.0.0.1',0),Handler)
threading.Thread(target=server.serve_forever,daemon=True).start()
try:
 r=subprocess.run([r'C:\Program Files\Google\Chrome\Application\chrome.exe','--headless=new','--disable-background-networking','--disable-extensions','--no-first-run','--user-data-dir='+str((Path('work/mods')/('profile-'+uuid.uuid4().hex)).resolve()),'--virtual-time-budget=12000','--dump-dom','http://127.0.0.1:%s/'%server.server_port],capture_output=True,timeout=40)
 status=re.search(r'<pre id="status">(.*?)</pre>',r.stdout.decode(errors='replace'),re.S)
 print(status[1][:750] if status else r.stderr[-450:])
 assert status and status[1].startswith('PIXI_PASS')
finally:server.shutdown();server.server_close();z.close()
