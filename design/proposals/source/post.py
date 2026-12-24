import sys,json,numpy as np
from PIL import Image,ImageFilter
def grade(p,o,sat=1.18,bloom=.55,size=None,target=.072):
    import cv2; raw=cv2.imread(p,cv2.IMREAD_UNCHANGED)[...,2::-1]; full=raw.astype(np.float32)/(65535. if raw.dtype==np.uint16 else 255.); 
    if size: full=cv2.resize(full,size,interpolation=cv2.INTER_AREA)
    a=full; h,w,_=a.shape; lin=a**2.2; L0=np.percentile(lin.mean(-1),[50,99.0]); gain=float(np.clip(target/max(np.mean(np.clip(lin,0,.6)),1e-4),1,3.2)); lin=1-np.exp(-lin*gain*1.0) if gain>1.02 else lin; l=lin.max(-1,keepdims=True); hi=lin*np.clip((l-.45)/.5,0,1)
    def blur(x,r): return np.stack([(cv2.GaussianBlur(x[...,c].astype(np.float32),(0,0),r)) for c in range(3)],-1)
    b=blur(hi,w*.006)*.9+blur(hi,w*.02)*1.0+blur(hi,w*.06)*1.2; lin=lin+b*bloom; g=np.clip(lin,0,None)**(1/2.2); m=g.mean(-1,keepdims=True); g=m+(g-m)*sat
    y,x=np.mgrid[0:h,0:w]; v=1-.30*np.clip((((x/w-.5)/.72)**2+((y/h-.5)/.72)**2),0,1)[...,None]; g=np.clip(g*v,0,1); g=g+.05*(g-.5)*(1-np.abs(2*g-1))
    g=g+np.random.RandomState(1).normal(0,.006,(h,w,1)); Image.fromarray((np.clip(g,0,1)*255).astype('uint8')).save(o,quality=88,method=6)
if __name__=='__main__':
    for i in sys.argv[1:]: grade(f'out/{i}.png',f'out/{i}.webp')
