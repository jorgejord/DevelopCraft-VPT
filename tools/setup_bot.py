"""Install only in this extracted package. No Minecraft profile or credentials are accessed."""
import hashlib, os, sys, venv, subprocess, shutil, urllib.request
from pathlib import Path
base=Path(__file__).resolve().parent.parent
app=base/'app'
url='https://openaipublic.blob.core.windows.net/minecraft-rl/models/foundation-model-1x.weights'
weights='016a7f435aed16e03d33d9ea086baec68f9d64ce391057304273fde78975d1ee'
model='d3cf019ef5452bd5a6cc0bddcedfdf66b90f682d23db00fcb364389ab1dde294'
def check(path,expected):
    with path.open('rb') as f:
        if hashlib.file_digest(f,'sha256').hexdigest()!=expected:raise ValueError("Checksum failed: "+path.name)
def fetch():
    check(app/'vpt.model',model)
    dest=app/'model1x.weights'
    if not dest.exists():
        print('Downloading official OpenAI VPT 1x (284 MB).',flush=True)
        tmp=dest.with_suffix('.download')
        with urllib.request.urlopen(url,timeout=100) as incoming, tmp.open('wb') as out:
            if incoming.status!=200:raise ValueError('Incomplete model response')
            shutil.copyfileobj(incoming,out,1024*1024)
        check(tmp,weights)
        tmp.replace(dest)
    check(dest,weights)
def init_memory():
    seed=app/'command-seed.json'
    memory=app/'developcraft-memory.json'
    if not memory.exists():
        contents=seed.read_bytes()
        with memory.open('xb') as out:
            out.write(contents)

def main():
    if sys.version_info[:2]!=(3,12) or sys.maxsize<2**32 or os.name!='nt':
        sys.exit('Please install Windows Python 3.12 x64 with tkinter and pip.')
    import tkinter
    if ' ' in str(base):
        sys.exit('Please extract to a writable folder without spaces, e.g. D:\\Games\\DevelopCraft-VPT')
    for filename in ['WatchVPT.jar','skill/DiamondMiner.class','skill/Resource.class','VPT/lib/policy.py']:
        if not (app/filename).is_file():sys.exit('Extract the complete ZIP before setup.')
    (app/'movie').mkdir(exist_ok=True)
    fetch()
    env=app/'env'
    py=env/'Scripts/python.exe'
    if not py.exists():venv.create(env,with_pip=True)
    def run(*args):subprocess.run([str(py),*args],check=True,cwd=app)
    run('-m','pip','install','--only-binary=:all:','torch==2.8.0','numpy==1.26.4','opencv-python-headless==4.11.0.86','attrs==26.1.0')
    # Only gym3's pure Python type definitions are used. Full gym3 depends on an incompatible old NumPy.
    run('-m','pip','install','--no-deps','gym3==0.3.3')
    run('-c','import tkinter, torch, numpy, cv2, attr')
    run('play.py','--test')
    init_memory()
    (base/'JVM-argument.txt').write_text('-javaagent:'+str(app/'WatchVPT.jar'),encoding='utf8')
    print('Model OK. Add the argument from JVM-argument.txt to a separate Minecraft Java 26.3 profile.')
if __name__=='__main__':main()
