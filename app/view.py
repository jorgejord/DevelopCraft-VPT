from http.server import ThreadingHTTPServer,BaseHTTPRequestHandler
from pathlib import Path
import time, re, json, os, threading, datetime, sys
base=Path(__file__).resolve().parent
port=8765
allowed={f'localhost:{port}',f'127.0.0.1:{port}'}
lock=threading.Lock()
last=0
live=base/'live.jpg'
cache=None
def jpg():
 global cache,last
 with lock:
  t=time.time()
  if t-last>1.6:
   (base/'viewer.lease').touch()
   last=t
  if live.is_file() and t-live.stat().st_mtime<5:
   f=live
  elif cache and t-cache[0]<.7:
   return cache[1:]
  else:
   path=max((a for a in os.listdir(base/'movie') if a.endswith('.jpg') and a[:-4].isdigit()),default=None)
   if not path and not live.exists():raise FileNotFoundError()
   f=base/'movie'/path if path else live
   if live.is_file() and live.stat().st_mtime>f.stat().st_mtime:f=live
  st=f.stat().st_mtime_ns
  if cache and st==cache[1]:
   cache=(t,*cache[1:]);return cache[1:]
  data=f.read_bytes()
  if not data.endswith(b'\xff\xd9'): raise ValueError()
  cache=(t,st,data)
  return st,data
def status():
 txt=(base/'survey.txt').read_text('utf8').splitlines()
 with (base/'client.log').open('rb') as f:
  f.seek(max(0,os.fstat(f.fileno()).st_size-24000))
  log=f.read().decode('utf8','replace')
 vals={k:int(float(v)) for k,v in re.findall(r'\b(hp|food|mined|steps)=(-?\d+(?:\.\d+)?)',log)}
 items={}
 for k,n in re.findall(r'\d+=([a-z0-9_]+)\*(\d+)',txt[1]):
  items[k]=items.get(k,0)+int(n)
 vals['bag']={k:items.get(k,0) for k in ('diamond','raw_iron','raw_gold','ancient_debris','netherite_scrap','netherite_ingot')}
 vals['y']=int(txt[0].split(' ')[1].split(',')[1])
 vals['gear']=[key for key in ('helmet','chestplate','leggings','boots','pickaxe','axe','shovel','hoe','sword') if items.get('diamond_'+key,0)]
 vals['dur']=int((re.findall(r'diamond_pickaxe\*1\((\d+)\)',txt[1]) or ['0'])[0])
 vals['action']=txt[0].partition(" state ")[2].partition(" move ")[0][:34]
 vals['active']=log.rfind('Mine Started,')>log.rfind('Mine STOP ')
 vals['age']=max(0,round(time.time()-(base/'survey.txt').stat().st_mtime,1))
 return json.dumps(vals,separators=(',',':')).encode('utf8')
class App(BaseHTTPRequestHandler):
 def log_message(self,*a):pass
 def do_GET(self):
  if self.headers.get('Host','').lower() not in allowed or self.headers.get('Sec-Fetch-Site')=='cross-site' and self.headers.get('Sec-Fetch-Mode')!='navigate':
   return self.send_error(403)
  p=self.path.split('?',1)[0]
  try:
   if p=='/':data=(base/'viewer.html').read_bytes();mime='text/html; charset=utf-8'
   elif p=='/status':data=status();mime='application/json'
   elif p=='/frame.jpg':
    stamp,data=jpg();mime='image/jpeg'
    if self.headers.get('If-None-Match')==str(stamp):
     self.send_response(304);self.end_headers();return
   else:return self.send_error(404)
   self.send_response(200)
   self.send_header('Content-Type',mime)
   self.send_header('Cache-Control','no-store')
   self.send_header('Content-Length',str(len(data)))
   self.send_header('X-Frame-Options','DENY')
   self.send_header('X-Content-Type-Options','nosniff')
   self.send_header('Content-Security-Policy',"default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; img-src 'self' blob: data:; frame-ancestors 'none'; base-uri 'none'; form-action 'none'")
   if p=='/frame.jpg':
    self.send_header('ETag',str(stamp));self.send_header('X-Frame-Ms',str(stamp//1000000))
   self.end_headers()
   self.wfile.write(data)
  except (ConnectionError,BrokenPipeError):pass
  except (OSError,ValueError,IndexError):self.send_error(503)
if __name__=='__main__':
 server=ThreadingHTTPServer(('127.0.0.1',port),App)
 (base/'viewer.pid').write_text(str(os.getpid()))
 server.serve_forever()
