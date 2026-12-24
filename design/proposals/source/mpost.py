import sys,numpy as np,glob,os
from PIL import Image
os.makedirs('med_out',exist_ok=True)
for f in glob.glob('medf/*.png'):
    im=Image.open(f).convert('RGBA'); a=np.asarray(im,np.float32)/255; h,w,_=a.shape; y,x=np.mgrid[0:h,0:w]/h; lock='_lock' in f
    g=np.clip(1.34-.78*((x*.55+y*.75)),.55,1.4)[...,None]; band=np.exp(-((x*.8+y*.55-.42)/.07)**2)[...,None]*.16
    c=a[...,:3]; lum=c.mean(-1,keepdims=True); m=lum+(c-lum)*(1.28 if not lock else 1); m=m*g+band*lum*(0 if lock else 1.4); m=np.clip(m,0,1); m=m+.10*(m-.5)*(1-np.abs(2*m-1))*2 if not lock else np.clip(m*1.5,0,1)
    Image.fromarray((np.clip(np.concatenate([m,a[...,3:]],-1),0,1)*255).astype('uint8')).resize((384,384),Image.LANCZOS).save('med_out/'+os.path.basename(f).replace('.png','.webp'),quality=90,method=6)
