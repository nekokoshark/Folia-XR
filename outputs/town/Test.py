from pathlib import Path
import sys,zipfile,re,json,threading
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
sys.path.insert(0,str(Path('work/loop/qa').resolve()))
from playwright.sync_api import sync_playwright
p=Path(__file__).parent
z=zipfile.ZipFile(sys.argv[1] if len(sys.argv)>1 else 'work/town/unsigned.apk')
class H(BaseHTTPRequestHandler):
 def log_message(self,*a):pass
 def do_GET(self):
  if self.path=='/':
   b=(p/'Test.html').read_bytes()
  elif self.path.endswith('.js') and 'assets/public'+self.path in z.namelist():
   b=z.read('assets/public'+self.path)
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
  page.goto('http://127.0.0.1:%s/'%s.server_port)
  page.wait_for_function("document.querySelector('pre').textContent!=='PENDING'",timeout=90000)
  res=page.locator('pre').text_content()
  print(res[:750]);b.close()
  assert res.startswith('TOWN_PASS konbini:')
finally:s.shutdown();s.server_close();z.close()
