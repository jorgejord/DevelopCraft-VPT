"""Local OpenAI VPT 1x Minecraft 26.3 inference. Receives RGB from game only."""
from pathlib import Path
import sys,os,pickle,struct,time,contextlib
here=Path(__file__).resolve().parent
os.chdir(here)
sys.path.insert(0,str(here/'VPT'))
output=sys.stdout
sys.stdout=sys.stderr
import numpy as np
import torch
import cv2
# Load only gym3 type definitions. Minecraft handles the environment and viewer.
import types,importlib.util
gym=types.ModuleType('gym3')
gym.__path__=list(importlib.util.find_spec('gym3').submodule_search_locations)
sys.modules['gym3']=gym
from gym3.types import DictType
from lib.action_mapping import CameraHierarchicalMapping
from lib.actions import ActionTransformer
from lib.policy import MinecraftAgentPolicy
from lib.torch_util import set_default_torch_device
torch.set_num_threads(5)
torch.set_num_interop_threads(1)
cv2.setNumThreads(1)
set_default_torch_device(torch.device("cpu"))

class ModelInfo(pickle.Unpickler):
    def find_class(self,module,name):
        if module=='gym3.types' and name in ('DictType','Discrete','TensorType','Real'):
            return super().find_class(module,name)
        raise ValueError('unexpected metadata')

def load():
    with open('vpt.model','rb') as f:
        args=ModelInfo(f).load()['model']['args']
    kwargs=args['net']['args']
    head=args['pi_head_opts']
    head['temperature']=float(head['temperature'])
    mapper=CameraHierarchicalMapping(n_camera_bins=11)
    transform=ActionTransformer(camera_binsize=2,camera_maxval=10,camera_mu=10,camera_quantization_scheme='mu_law')
    space=DictType(**mapper.get_action_space_update())
    policy=MinecraftAgentPolicy(action_space=space,policy_kwargs=kwargs,pi_head_kwargs=head)
    if '--dry' not in sys.argv:
        weights=Path('model1x.weights')
        if not weights.exists(): weights=Path('vpt.weights')
        assert weights.stat().st_size==284045685
        result=policy.load_state_dict(torch.load(weights,map_location='cpu',weights_only=True),strict=False)
        print('weights',result)
        if result.missing_keys: raise RuntimeError('Missing weights')
    policy.eval()
    print('VPT',sum(p.numel() for p in policy.parameters()),'parameters')
    return policy,mapper,transform

@torch.inference_mode()
def main():
    policy,mapper,transform=load()
    first=torch.tensor([False])
    state=policy.initial_state(1)
    def infer(frame):
        nonlocal state
        rgb=cv2.resize(frame,(128,128),interpolation=cv2.INTER_LINEAR)
        act,state,_=policy.act({'img':torch.from_numpy(rgb[None])},first,state,stochastic=True)
        mapped=mapper.to_factored({k:v.cpu().numpy() for k,v in act.items()})
        a=transform.policy2env(mapped)
        bits=sum((1<<i) for i,k in enumerate(('forward','back','left','right','jump')) if a[k].item())
        pitch,yaw=a['camera'].reshape(-1)
        return bits,pitch,yaw
    sample=np.zeros((360,640,3),np.uint8)
    for _ in range(3): infer(sample)
    if '--test' in sys.argv or '--dry' in sys.argv:
        t=time.monotonic()
        for i in range(24): decision=infer(sample)
        print('Test result',decision,'FPS',round(24/(time.monotonic()-t),2))
        return
    print('READY',file=output,flush=True)
    prev=-1
    source=sys.stdin.buffer
    last_viewer=0
    recording=False
    while header:=source.read(12):
        seq,w,h=struct.unpack('>III',header)
        if w*h>6000000 or w*h==0: return
        raw=source.read(w*h*3)
        if len(raw)!=w*h*3: return
        frame=np.frombuffer(raw,dtype=np.uint8).reshape(h,w,3)
        if prev!=seq:
            prev=seq
            state=policy.initial_state(1)
            index=0
            begin=time.monotonic()
            gate=here/'portal.once'
            restrict=gate.exists()
            if restrict:
                gate.unlink()
                print('Portal assist: allow only model forward and jump for up to 30s')
            film=here/'film.once'
            timelapse=film.exists()
            if timelapse:film.unlink()
            last_shot=-10
            marker=here/'record.once'
            recording=marker.exists()
            if recording:
                marker.unlink()
                folder=here/('clip-'+str(time.time_ns()))
                folder.mkdir()
                print('Recording to',folder.name)
        bits,pitch,yaw=infer(frame)
        if restrict and time.monotonic()-begin<30:
            bits &= 17
            yaw=pitch=0.0
        print(bits,float(pitch),float(yaw),file=output,flush=True)
        elapsed=time.monotonic()-begin
        # Only update the one-frame preview while a local viewer is present.
        try:
            stamp=time.time()
            if stamp-last_viewer>=.105:
                last_viewer=stamp
                if stamp-(here/'viewer.lease').stat().st_mtime<5:
                    if cv2.imwrite(str(here/'live_next.jpg'),frame[:,:,::-1],[cv2.IMWRITE_JPEG_QUALITY,86]):
                        os.replace(here/'live_next.jpg',here/'live.jpg')
        except OSError:
            pass
        if timelapse and elapsed-last_shot>=0.8 and elapsed<5400:
            last_shot=elapsed
            cv2.imwrite(str(here/'movie'/f'{time.time_ns()//1000000}.jpg'),frame[:,:,::-1],[cv2.IMWRITE_JPEG_QUALITY,84])
        if recording and elapsed<48:
            cv2.imwrite(str(folder/f'{int(elapsed*1000):07d}.jpg'),frame[:,:,::-1],[cv2.IMWRITE_JPEG_QUALITY,91])
        index+=1
        if index%100==0: print('frames',index,'fps',round(index/elapsed,1))
if __name__=='__main__': main()

