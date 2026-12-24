# Repairs the twelve line drawings and gives them a body of nebula and dust. Geometry is untouched: the day stars sit on it.
import sys,os,glob,numpy as np,cv2
from PIL import Image
R='../../../app/src/main/res/drawable-nodpi/beast_%s.png'; os.makedirs('beast_out',exist_ok=True); N=1024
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
        u=i/(n-1); w=w0+(w1-w0)*u; k=min(1,(u/fade[0]) if fade[0]>0 else 1,(1-u)/fade[1] if fade[1]>0 else 1); cv2.line(lay,tuple((P[i]*N*2).astype(int)),tuple((P[i+1]*N*2).astype(int)),float(a*max(k,.0)),max(1,int(round(w*2))),cv2.LINE_AA)
    lay=cv2.GaussianBlur(cv2.resize(lay,(N,N),interpolation=cv2.INTER_AREA),(0,0),1.5); np.maximum(L,lay,out=L)
def soft(L,x0,y0,x1,y1,f=22):   # fades a rectangle out, softly
    m=np.zeros((N,N),np.float32); m[int(y0*N):int(y1*N),int(x0*N):int(x1*N)]=1; L*=1-cv2.GaussianBlur(m,(0,0),f)*1.0
def noise(seed,sc):
    r=np.random.RandomState(seed); o=np.zeros((N,N),np.float32); a=1
    for k in range(6): g=r.rand(int(sc*2**k)+3,int(sc*2**k)+3).astype(np.float32); o+=a*cv2.resize(g,(N,N),interpolation=cv2.INTER_CUBIC); a*=.55
    o-=o.min(); return o/o.max()
def make(n):
    L=np.asarray(Image.open(R%n).convert('RGBA'),np.float32)[...,3]/255; L=L.copy()
    REPAIR.get(n,lambda L:None)(L)
    # the baked stars: only the lines stay, the stars of the month are the user's
    disc=cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(23,23)); blob=cv2.GaussianBlur(cv2.morphologyEx(L,cv2.MORPH_OPEN,disc),(0,0),4); halo=cv2.GaussianBlur(blob,(0,0),9); line=np.clip(L*(1-np.clip(1.35*blob,0,1)),0,1)
    # the body: everything the outline closes in
    b=(L>.16).astype(np.uint8); c=n in('dragon','scorpion'); k=cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(15 if c else 37,)*2); b=cv2.morphologyEx(np.pad(b,60),cv2.MORPH_CLOSE,k); 
    cn,_=cv2.findContours(b,cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_NONE); m=np.zeros_like(b); [cv2.drawContours(m,[q],-1,1,-1) for q in cn if cv2.contourArea(q)>2600]; m=m[60:-60,60:-60]; m=m if c else cv2.morphologyEx(m,cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(17,17))); m=cv2.GaussianBlur(m.astype(np.float32),(0,0),3); m=(m>.5).astype(np.float32); body=cv2.GaussianBlur(m,(0,0),4)*m
    edge=np.clip(1-cv2.distanceTransform((m>0).astype(np.uint8),cv2.DIST_L2,5)/70,0,1)*m
    y,x=np.mgrid[0:N,0:N]/N; sd=sum(map(ord,n)); q=noise(sd,3); q2=noise(sd+9,6); A,B=map(np.array,HUE[n]); mixv=np.clip((y-.2)*.9+(q-.5)*.9,0,1)[...,None]; col=A*(1-mixv)+B*mixv
    neb=np.clip((q2*.75+q*.6-.50)*1.9,0,1)**1.4; r=np.random.RandomState(sd); dust=np.zeros((N,N),np.float32)
    for _ in range(5200):
        i,j=r.randint(0,N,2)
        if m[i,j]>0 and r.rand()<.16+.75*edge[i,j]**1.5+.3*neb[i,j]: s=r.rand()**7; cv2.circle(dust,(int(j),int(i)),1 if s<.55 else 2,float(.30+.70*s),-1,cv2.LINE_AA)
    dust=cv2.GaussianBlur(dust,(0,0),.7)*1.25; g1=cv2.GaussianBlur(line,(0,0),4); g2=cv2.GaussianBlur(line,(0,0),16)
    ns,lab,st,ce=cv2.connectedComponentsWithStats((blob>.35).astype(np.uint8)); big=np.zeros((N,N),np.float32)
    for k in range(1,ns):
        z=np.sqrt(st[k,4]); r_=float(np.clip(z*.52,9,24)); X=(x*N-ce[k][0]); Y=(y*N-ce[k][1]); big+=np.exp(-(X*X+Y*Y)/(r_*.22)**2)*1.2+np.exp(-np.abs(X)/(r_*.55)-(Y/1.5)**2)*.8+np.exp(-np.abs(Y)/(r_*.55)-(X/1.5)**2)*.8+np.exp(-np.sqrt(X*X+Y*Y)/(r_*.6))*.40
    fill=body*(.10+.30*neb+.34*edge**2.2); rgb=col*(fill+1.1*g1+.95*g2)[...,None]+(col*.35+.65)*(line*1.25+dust*body+big)[...,None]
    a=np.clip(rgb.max(-1),0,1); a=np.maximum(a,body*.42); c=np.clip(rgb/np.maximum(a,1e-3)[...,None],0,1); Image.fromarray((np.dstack([c,a])*255).astype('uint8')).save(f'beast_out/{n}.webp',quality=90,method=6)
def dragon(L):
    # stray marks out; every line that stopped dead at the edge of a tile runs on and thins away
    for x,y,r in [(.812,.578,.032),(.766,.722,.040),(.785,.808,.012)]: m=np.zeros((N,N),np.float32); cv2.circle(m,(int(x*N),int(y*N)),int(r*N),1,-1); L*=1-cv2.GaussianBlur(m,(0,0),3)
    for p,w in [([(.788,.533),(.815,.585),(.822,.63),(.800,.685)],8),([(.724,.541),(.752,.565),(.765,.60),(.757,.635)],6),([(.655,.556),(.69,.557),(.715,.575),(.725,.60)],5),
                ([(.652,.766),(.70,.768),(.742,.752),(.775,.715)],6.5),([(.652,.680),(.69,.668),(.722,.650),(.748,.620)],4),([(.652,.707),(.69,.710),(.725,.698),(.755,.672)],4),([(.654,.842),(.662,.812),(.680,.790),(.708,.778)],6),
                ([(.755,.846),(.815,.838),(.868,.800),(.905,.722)],7),([(.765,.858),(.830,.862),(.893,.822),(.945,.748)],6),([(.775,.887),(.845,.893),(.905,.858),(.965,.800)],7),([(.750,.900),(.820,.925),(.890,.905),(.955,.868)],6)]: stroke(L,p,w,1.5,.80,(0,.55))
def pegasus(L):
    # the far wing had lost its tips: three long feathers, drawn like those of the near wing
    for p,w in [([(.456,.190),(.425,.130),(.365,.085),(.300,.036)],7.5),([(.300,.036),(.322,.085),(.365,.130),(.412,.190)],6),([(.412,.190),(.372,.140),(.315,.115),(.262,.080)],6.5),([(.262,.080),(.285,.120),(.330,.155),(.378,.192)],5.5),([(.378,.192),(.345,.163),(.305,.148),(.268,.128)],5.5),([(.268,.128),(.290,.155),(.320,.178),(.350,.196)],5),([(.405,.172),(.375,.125),(.338,.085)],3),([(.365,.170),(.335,.140),(.298,.113)],3)]: stroke(L,p,w,w*.8,.82,(0,0))
def ram(L): soft(L,.755,.335,.86,.385,6); stroke(L,[(.735,.335),(.752,.368),(.742,.392)],2.8,1.8,.8,(.1,.2))
REPAIR={'dragon':dragon,'pegasus':pegasus,'ram':ram}
if __name__=='__main__':
    for n in sys.argv[1:] or HUE: make(n)
