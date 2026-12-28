import re,numpy as np,cv2,sys
sys.path.insert(0,'.')
from vec import *
from scipy.ndimage import gaussian_filter1d as gf
p='../../../app/src/main/java/com/ashstride/app/domain/StarChart.kt'; t=open(p).read()
def dense(P,n=700): d=np.r_[0,np.cumsum(np.hypot(*np.diff(P,axis=0).T))]; u=np.linspace(0,d[-1],n); return np.c_[np.interp(u,d,P[:,0]),np.interp(u,d,P[:,1])]
for n in A:
    d=D(); A[n](d); m=re.search(r'"%s", path\((.*?)\)\)'%n,t,re.S); old=np.array([float(x) for x in re.findall(r'([\d.]+)f',m.group(1))]).reshape(-1,2)
    if n=='dragon':
        o=d.l[1][0] if np.hypot(*(d.l[1][0][300]-[.21,.45]))<np.hypot(*(d.l[0][0][300]-[.21,.45])) else d.l[0][0]; i=np.argmin(np.hypot(*(o-[.60,.235]).T)); o=o[i:]
        q=np.r_[cur('.845,.330 .812,.316 .782,.314 .752,.304 .732,.284 .706,.268 .660,.258'),o]; q=dense(q)
        q=gf(q,3,axis=0)
    else:
        q=dense(old); s=np.concatenate([dense(c,400) for c,w,_ in d.l if w>=B*.95]); r=.024
        D2=np.hypot(q[:,None,0]-s[None,:,0],q[:,None,1]-s[None,:,1]); k=D2.argmin(1); g=D2.min(1); wt=np.clip((r-g)/(r*.35),0,1)[:,None]; q=q*(1-wt)+s[k]*wt; e0,e1=q[0].copy(),q[-1].copy(); q=gf(q,2.2,axis=0); q[0],q[-1]=e0,e1
    a=cv2.approxPolyDP((q*8192).astype(np.int32)[:,None],8192*.0022,False)[:,0]/8192
    e=dense(a,31); G=np.hypot(e[:,None,0]-e[None,:,0],e[:,None,1]-e[None,:,1])+9*np.eye(31); al=np.asarray(Image.open(f'beast_v3/{n}.webp'))[...,3]; ys,xs=np.where(al>110); f=[xs.min()/1600-.008,ys.min()/1600-.008,xs.max()/1600+.008,ys.max()/1600+.008]
    f=[min(f[0],a[:,0].min()-.005),min(f[1],a[:,1].min()-.005),max(f[2],a[:,0].max()+.005),max(f[3],a[:,1].max()+.005)]
    print(n,len(old),len(a),'gap %.3f'%G.min(),np.round(f,3))
    body=',\n        '.join(', '.join('%.3ff, %.3ff'%tuple(v) for v in a[i:i+5]) for i in range(0,len(a),5))
    t=t.replace(m.group(1),'\n        '+body+',\n    '); t=re.sub(r'"%s" to SkyFrame\([^)]*\)'%n,'"%s" to SkyFrame(%s)'%(n,', '.join('%.3ff'%v for v in f)),t)
t=t.replace('(drawable `beast_<key>`, a faint glowing drawing of\n * the animal that fills the unit square)','(`assets/art/beasts/<key>.webp`, a fine white line\n * drawing of the animal in the unit square)')
open(p,'w').write(t)
