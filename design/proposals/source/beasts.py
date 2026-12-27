# Repairs the twelve line drawings and gives them a body of nebula and dust. Geometry is untouched: the day stars sit on it.
import sys,os,glob,numpy as np,cv2
from PIL import Image
R='../../../app/src/main/res/drawable-nodpi/beast_%s.png'; os.makedirs('beast_hd',exist_ok=True); K=2; N=1024*K
HUE={'wolf':((.50,.66,1.),(.55,.36,.95)),'whale':((.35,.85,.95),(.22,.40,.95)),'ram':((1.,.78,.55),(.85,.40,.62)),'bull':((1.,.66,.45),(.80,.28,.42)),'lion':((1.,.84,.48),(.95,.45,.25)),'swan':((.80,.90,1.),(.48,.56,.98)),'scorpion':((1.,.52,.50),(.62,.22,.75)),'pegasus':((.86,.80,1.),(.50,.40,1.)),'eagle':((1.,.86,.62),(.45,.52,.95)),'bear':((.62,.86,1.),(.26,.46,.86)),'hound':((.68,1.,.86),(.20,.58,.72)),'dragon':((.60,1.,.80),(.18,.62,.78))}
def bez(p,n=160):
    p=np.array(p,float); t=np.linspace(0,1,n)[:,None]; m=len(p)-1
    while len(p)>1 and p.ndim==2: p=p[:,None]*np.ones((1,n,1)) if p.ndim==2 else p
    q=[p[i] for i in range(m+1)]
    while len(q)>1: q=[q[i]*(1-t)+q[i+1]*t for i in range(len(q)-1)]
    return q[0]
def stroke(L,pts,w0,w1,a=.9,fade=(.0,.25)):
    P=bez(pts); lay=np.zeros((N*2,N*2),np.float32); n=len(P)
    for i in range(n-1):
        u=i/(n-1); w=w0+(w1-w0)*u; k=min(1,(u/fade[0]) if fade[0]>0 else 1,(1-u)/fade[1] if fade[1]>0 else 1); cv2.line(lay,tuple((P[i]*N*2).astype(int)),tuple((P[i+1]*N*2).astype(int)),float(a*max(k,.0)),max(1,int(round(w*2*K))),cv2.LINE_AA)
    lay=cv2.GaussianBlur(cv2.resize(lay,(N,N),interpolation=cv2.INTER_AREA),(0,0),1.5*K); np.maximum(L,lay,out=L)
def soft(L,x0,y0,x1,y1,f=22):   # fades a rectangle out, softly
    m=np.zeros((N,N),np.float32); m[int(y0*N):int(y1*N),int(x0*N):int(x1*N)]=1; L*=1-cv2.GaussianBlur(m,(0,0),f*K)*1.0
def noise(seed,sc):
    r=np.random.RandomState(seed); o=np.zeros((N,N),np.float32); a=1
    for k in range(6): g=r.rand(int(sc*2**k)+3,int(sc*2**k)+3).astype(np.float32); o+=a*cv2.resize(g,(N,N),interpolation=cv2.INTER_CUBIC); a*=.55
    o-=o.min(); return o/o.max()
import json
CLOSE={'wolf':[(.375,.79),(.335,.72),(.30,.735),(.27,.74)],'whale':[(.22,.42)],'ram':[],'bull':[(.744,.62),(.76,.60),(.83,.62)],'lion':[(.345,.608),(.315,.588),(.298,.555),(.293,.525),(.302,.490),(.325,.455)],'swan':[(.31,.76)],'pegasus':[],'eagle':[],'bear':[],'hound':[]}
TH={}
def b0(L): return (cv2.GaussianBlur(L,(0,0),1.2*K)>.62).astype(np.uint8)
def sharp(L):   # to the larger size: smooth between the pixels, then the slope at the edges of each line made steep again
    U=cv2.resize(L,(N,N),interpolation=cv2.INTER_CUBIC); U=U+1.1*(U-cv2.GaussianBlur(U,(0,0),2.2*K)); return np.clip(U,0,1)
def make(n):
    L=np.asarray(Image.open(R%n).convert('RGBA'),np.float32)[...,3]/255; L=sharp(L)
    REPAIR.get(n,lambda L:None)(L)
    # the baked stars: only the lines stay, the stars of the month are the user's
    disc=cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(23*K,23*K)); blob=cv2.GaussianBlur(cv2.morphologyEx(L,cv2.MORPH_OPEN,disc),(0,0),4*K); halo=cv2.GaussianBlur(blob,(0,0),9*K); line=np.clip(L*(1-np.clip(1.35*blob,0,1)),0,1)
    # the body: everything the outline closes in
    b=np.maximum((cv2.GaussianBlur(L,(0,0),2.*K)>TH.get(n,.42)),cv2.morphologyEx(b0(L),cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(7*K,7*K)))>0).astype(np.uint8); c=n in('dragon','scorpion'); k=cv2.getStructuringElement(cv2.MORPH_ELLIPSE,((15 if c else 37)*K,)*2); b=cv2.morphologyEx(np.pad(b,60*K),cv2.MORPH_CLOSE,k); 
    cn,_=cv2.findContours(b,cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_NONE); m=np.zeros_like(b); [cv2.drawContours(m,[q],-1,1,-1) for q in cn if cv2.contourArea(q)>2600*K*K]; m=m[60*K:-60*K,60*K:-60*K]; m=m if c else cv2.morphologyEx(m,cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(17*K,17*K))); m=cv2.GaussianBlur(m.astype(np.float32),(0,0),3*K); m=(m>.5).astype(np.float32); body=cv2.GaussianBlur(m,(0,0),7*K)*m
    if n in CLOSE:   # the outline the day stars walk on closes the body where the line drawing has gaps
        w=json.load(open('outlines.json'))[n]; w=w[[q[0]>.275 and q[1]>.38 for q in w].index(True):] if n=='hound' else w; w=np.array(w+CLOSE[n]); f=np.zeros((N,N),np.float32); cv2.fillPoly(f,[(w*N).astype(np.int32)[:,None]],1.); f=cv2.morphologyEx(f,cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(9*K,9*K))); m=np.maximum(m,f); body=cv2.GaussianBlur(m,(0,0),7*K)*m
    if not os.path.exists(f'beast_hd/{n}.npz'): np.savez_compressed(f'beast_hd/{n}.npz',m=(m>0).astype(np.uint8)[::2,::2],L=(L*255).astype(np.uint8)[::2,::2])
    edge=np.clip(1-cv2.distanceTransform((m>0).astype(np.uint8),cv2.DIST_L2,5)/(70*K),0,1)*m
    y,x=np.mgrid[0:N,0:N]/N; sd=sum(map(ord,n)); q=noise(sd,3); q2=noise(sd+9,6); A,B=map(np.array,HUE[n]); mixv=np.clip((y-.2)*.9+(q-.5)*.9,0,1)[...,None]; col=A*(1-mixv)+B*mixv
    neb=np.clip((q2*.75+q*.6-.50)*1.9,0,1)**1.4; r=np.random.RandomState(sd); dust=np.zeros((N,N),np.float32)
    for _ in range(5200*K*K):
        i,j=r.randint(0,N,2)
        if m[i,j]>0 and r.rand()<.16+.75*edge[i,j]**1.5+.3*neb[i,j] and r.rand()<1.25/K**2*1.5: s=r.rand()**7; cv2.circle(dust,(int(j),int(i)),(1 if s<.35 else 2 if s<.75 else 3),float(.30+.70*s),-1,cv2.LINE_AA)
    dust=cv2.GaussianBlur(dust,(0,0),.9)*1.3; g1=cv2.GaussianBlur(line,(0,0),4*K); g2=cv2.GaussianBlur(line,(0,0),16*K)
    # every big star of the old drawing becomes a glow in the animal's own colour with a small white star in it
    dt=cv2.distanceTransform((blob>.35).astype(np.uint8),cv2.DIST_L2,5); big=np.zeros((N,N),np.float32); orb=np.zeros((N,N),np.float32)
    while dt.max()>7*K:
        v,u=np.unravel_index(dt.argmax(),dt.shape); R_=float(dt[v,u]); cv2.circle(dt,(int(u),int(v)),int(R_*1.7),0,-1); h=int(R_*5); wy,wx=slice(max(0,v-h),v+h),slice(max(0,u-h),u+h); X=(x*N-u)[wy,wx]; Y=(y*N-v)[wy,wx]; d=np.hypot(X,Y); r_=float(np.clip(R_,9*K,22*K))
        orb[wy,wx]=np.maximum(orb[wy,wx],.95*np.exp(-(d/(R_*1.15))**2)+.30*np.exp(-d/(R_*1.1))); big[wy,wx]+=np.exp(-(d/(r_*.30))**2)*1.3+np.exp(-(d/(r_*.7))**2)*.45+np.exp(-np.abs(X)/(r_*.6)-(Y/(1.5*K))**2)*.9+np.exp(-np.abs(Y)/(r_*.6)-(X/(1.5*K))**2)*.9
    fill=body*(.10+.30*neb+.34*edge**2.2); rgb=col*(fill+1.1*g1+.95*g2+orb)[...,None]+(col*.35+.65)*(line*1.25+dust*body+.8*big)[...,None]
    a=np.clip(rgb.max(-1),0,1); a=np.maximum(a,body*.42); c=np.clip(rgb/np.maximum(a,1e-3)[...,None],0,1); Image.fromarray((np.dstack([c,a])*255).astype('uint8')).resize((1600,1600),Image.LANCZOS).save(f'beast_hd/{n}.webp',quality=88,method=6)
def dragon(L):
    # stray marks out; every line that stopped dead at the edge of a tile runs on and thins away
    for x,y,r in [(.812,.578,.032),(.766,.722,.040),(.785,.808,.012)]: m=np.zeros((N,N),np.float32); cv2.circle(m,(int(x*N),int(y*N)),int(r*N),1,-1); L*=1-cv2.GaussianBlur(m,(0,0),3*K)
    for p,w in [([(.788,.533),(.815,.585),(.822,.63),(.800,.685)],8),([(.724,.541),(.752,.565),(.765,.60),(.757,.635)],6),([(.655,.556),(.69,.557),(.715,.575),(.725,.60)],5),
                ([(.652,.766),(.70,.768),(.742,.752),(.775,.715)],6.5),([(.652,.680),(.69,.668),(.722,.650),(.748,.620)],4),([(.652,.707),(.69,.710),(.725,.698),(.755,.672)],4),([(.654,.842),(.662,.812),(.680,.790),(.708,.778)],6),
                ([(.755,.846),(.815,.838),(.868,.800),(.905,.722)],7),([(.765,.858),(.830,.862),(.893,.822),(.945,.748)],6),([(.775,.887),(.845,.893),(.905,.858),(.965,.800)],7),([(.750,.900),(.820,.925),(.890,.905),(.955,.868)],6)]: stroke(L,p,w,1.5,.80,(0,.55))
def pegasus(L):
    # the far wing had lost its tips: three long feathers, drawn like those of the near wing
    for p,w in [([(.456,.190),(.425,.130),(.365,.085),(.300,.036)],7.5),([(.300,.036),(.322,.085),(.365,.130),(.412,.190)],6),([(.412,.190),(.372,.140),(.315,.115),(.262,.080)],6.5),([(.262,.080),(.285,.120),(.330,.155),(.378,.192)],5.5),([(.378,.192),(.345,.163),(.305,.148),(.268,.128)],5.5),([(.268,.128),(.290,.155),(.320,.178),(.350,.196)],5),([(.405,.172),(.375,.125),(.338,.085)],3),([(.365,.170),(.335,.140),(.298,.113)],3)]: stroke(L,p,w,w*.8,.82,(0,0))
def ram(L): soft(L,.755,.335,.86,.385,6); stroke(L,[(.735,.335),(.752,.368),(.742,.392)],2.8,1.8,.8,(.1,.2))
def lion(L): stroke(L,[(.352,.432),(.318,.462),(.268,.520),(.300,.610),(.372,.612)],5.,4.,.62,(.12,.12))   # the rump, which the drawing left open
REPAIR={'lion':lion,'dragon':dragon,'pegasus':pegasus,'ram':ram}
if __name__=='__main__':
    for n in sys.argv[1:] or HUE: make(n)
