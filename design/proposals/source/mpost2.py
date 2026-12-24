# the finished medals: a little more contrast and colour, then down to the size the app uses
import glob,os,sys,cv2,numpy as np
from PIL import Image
os.makedirs('med2_out',exist_ok=True)
for f in glob.glob('med2f/*.png'):
    a=cv2.imread(f,cv2.IMREAD_UNCHANGED).astype(np.float32); a=a[...,[2,1,0,3]]/(65535. if a.max()>255 else 255.); c,al=a[...,:3],a[...,3:]; lock='_lock' in f
    l=c.mean(-1,keepdims=True); c=l+(c-l)*(1.0 if lock else 1.12); c=np.clip(c*(1.35 if lock else 1.06),0,1); c=c+.16*(c-.5)*(1-np.abs(2*c-1)) if not lock else c
    hi=np.clip((c.max(-1,keepdims=True)-.86)/.14,0,1)*c*al; b=cv2.GaussianBlur(hi,(0,0),a.shape[1]*.006); c=np.clip(c+b*(.35 if not lock else 0),0,1)
    p=np.concatenate([c*al,al],-1); p=cv2.resize(p,(384,384),interpolation=cv2.INTER_AREA); o=np.concatenate([p[...,:3]/np.maximum(p[...,3:],1e-4),p[...,3:]],-1)
    Image.fromarray((np.clip(o,0,1)*255+.5).astype('uint8'),'RGBA').save('med2_out/'+os.path.basename(f)[:-4]+'.webp',quality=92,method=6)
