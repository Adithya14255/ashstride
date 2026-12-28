# Lays the star paths of StarChart.kt on the lines of the new drawings and measures how far they are off.
import re,sys,numpy as np,cv2
from PIL import Image
from scipy.ndimage import gaussian_filter1d as gf
NS='wolf whale ram bull lion swan scorpion pegasus eagle bear hound dragon'.split()
def paths(f):
    t=open(f).read(); return {n:np.array([float(x) for x in re.findall(r'([\d.]+)f',re.search(r'"%s", path\((.*?)\)\)'%n,t,re.S).group(1))]).reshape(-1,2) for n in NS}
def dense(P,n=900): d=np.r_[0,np.cumsum(np.hypot(*np.diff(P,axis=0).T))]; u=np.linspace(0,d[-1],n); return np.c_[np.interp(u,d,P[:,0]),np.interp(u,d,P[:,1])]
old,cur=paths('sc_old.kt'),paths('sc_cur.kt'); G=1600; out={}
DR=np.array([float(v) for v in '.832 .352 .800 .325 .765 .285 .715 .245 .660 .215 .605 .190 .555 .178 .500 .178 .440 .192 .400 .222 .350 .292 .300 .325 .258 .372 .232 .425 .221 .490 .232 .555 .262 .605 .300 .645 .350 .672 .410 .683 .470 .672 .530 .640 .580 .598 .630 .562 .680 .543 .725 .552 .752 .585 .757 .620 .740 .655 .710 .678 .640 .692 .560 .700 .500 .707 .458 .727 .440 .772 .455 .815 .490 .850 .540 .873 .590 .883 .660 .876 .730 .886 .790 .885 .840 .866 .890 .830'.split()]).reshape(-1,2)
_b=cur['bull']; _i=np.argmin(np.hypot(*(_b-[.462,.575]).T)); _j=np.argmin(np.hypot(*(_b-[.610,.600]).T))
_leg=np.array([.470,.588,.456,.622,.460,.660,.486,.686,.530,.708,.553,.696,.540,.672,.514,.640,.506,.602,.545,.603]).reshape(-1,2); print('bull',_i,_j,len(_b))
for _c in (old,cur):
    _b=_c['bull']; _i=np.argmin(np.hypot(*(_b-[.462,.575]).T)); _j=np.argmin(np.hypot(*(_b-[.610,.600]).T)); _c['bull']=np.r_[_b[:_i+1],_leg,_b[_j:]] if _i<_j else _b
def field(n):
    a=np.asarray(Image.open(f'beast_v4/{n}.webp'))[...,3].astype(np.float32)/255; return cv2.GaussianBlur(a,(0,0),2.2)
def off(P,L):   # distance of every point to the nearest bright line
    d=cv2.distanceTransform((L<.55).astype(np.uint8),cv2.DIST_L2,5)/G; q=np.clip((P*G).astype(int),0,G-1); return d[q[:,1],q[:,0]]
def snap(P,L,r=.013):
    q=dense(P); T=np.gradient(q,axis=0); T/=np.hypot(*T.T)[:,None]+1e-9; T=gf(T,4,axis=0); Nn=np.c_[-T[:,1],T[:,0]]; s=np.linspace(-r,r,41); X=q[:,None]+Nn[:,None]*s[None,:,None]; I=np.clip((X*G).astype(int),0,G-1); V=L[I[...,1],I[...,0]]*(1-.35*np.abs(s)/r)
    # the best way along the path: bright, and without jumping from one line to another
    C=np.zeros_like(V); B=np.zeros(V.shape,int); C[0]=V[0]
    for i in range(1,len(V)):
        best=np.stack([np.r_[np.full(max(k,0),-1e9),C[i-1][max(-k,0):len(s)-max(k,0)],np.full(max(-k,0),-1e9)]-.25*abs(k) for k in (-2,-1,0,1,2)]); j=best.argmax(0); C[i]=best.max(0)+V[i]; B[i]=np.arange(len(s))-(j-2)
    k=[int(C[-1].argmax())]
    for i in range(len(V)-1,0,-1): k.append(int(np.clip(B[i][k[-1]],0,len(s)-1)))
    k=k[::-1]; Q=X[np.arange(len(X)),k]; Q[1:-1]=gf(Q,2.5,axis=0)[1:-1]; return Q
W=640; sh=np.zeros((W*3,W*4,3),np.uint8)
for i,n in enumerate(NS):
    L=field(n); c={'old':old[n],'cur':cur[n]}
    if n=='dragon': c={'new':DR}
    r={k:snap(P,L) for k,P in c.items()}; e={k:off(Q,L).mean() for k,Q in r.items()}; k=min(e,key=e.get); a=cv2.approxPolyDP((r[k]*8192).astype(np.int32)[:,None],8192*.0018,False)[:,0]/8192; out[n]=a; o=off(dense(a),L)
    gaps=[]
    for m in (28,30,31): q=dense(a,m); D=np.hypot(q[:,None,0]-q[None,:,0],q[:,None,1]-q[None,:,1])+9*np.eye(m); gaps.append(D.min())
    print('%-9s %s %d corners, mean off %.4f, worst %.4f, >.006: %.1f%%, was %s, gaps %s'%(n,k,len(a),o.mean(),o.max(),100*(o>.006).mean(),{q:round(float(off(dense(P),L).mean()),4) for q,P in c.items()},np.round(gaps,3)))
    im=np.asarray(Image.open(f'beast_v4/{n}.webp'))[...,3]; im=cv2.resize(im,(W,W),interpolation=cv2.INTER_AREA)//2; im=np.dstack([im]*3); cv2.polylines(im,[(a*W*16).astype(np.int32)[:,None]],False,(255,70,70),1,cv2.LINE_AA,4); q=dense(a,31)
    for j,(x,y) in enumerate(q): cv2.circle(im,(int(x*W),int(y*W)),4,(255,225,110),-1,cv2.LINE_AA); (j%5==4 or j==0) and cv2.putText(im,str(j+1),(int(x*W)+6,int(y*W)-5),0,.45,(255,255,255),1,cv2.LINE_AA)
    sh[(i//4)*W:(i//4+1)*W,(i%4)*W:(i%4+1)*W]=im
Image.fromarray(sh).save('paths.png'); np.save('paths.npy',out,allow_pickle=True)

if len(sys.argv)>1:
    f=sys.argv[1]; t=open(f).read()
    for n,a in out.items():
        al=np.asarray(Image.open(f'beast_v4/{n}.webp'))[...,3]; ys,xs=np.where(cv2.GaussianBlur(al,(0,0),2)>120); b=[min(np.percentile(xs,.05)/G-.012,a[:,0].min()-.006),min(np.percentile(ys,.05)/G-.012,a[:,1].min()-.006),max(np.percentile(xs,99.95)/G+.012,a[:,0].max()+.006),max(np.percentile(ys,99.95)/G+.012,a[:,1].max()+.006)]
        body=',\n        '.join(', '.join('%.3ff, %.3ff'%tuple(v) for v in a[i:i+5]) for i in range(0,len(a),5)); m=re.search(r'"%s", path\((.*?)\)\)'%n,t,re.S); t=t.replace(m.group(1),'\n        '+body+',\n    '); t=re.sub(r'"%s" to SkyFrame\([^)]*\)'%n,'"%s" to SkyFrame(%s)'%(n,', '.join('%.3ff'%v for v in b)),t)
    t=t.replace('a fine white line\n * drawing of the animal in the unit square','the animal drawn\n * in white light in the unit square'); open(f,'w').write(t)
