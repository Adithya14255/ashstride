# The twelve month animals: the first drawings with their fur, feathers and dust, in white. The stars that were painted into them
# are taken out (the stars of the month are the owner's days) and the line under each is drawn again along the outline of vec.py.
import sys,os,numpy as np,cv2
from PIL import Image
import vec
K=2; N=1024*K
g=lambda a,s:cv2.GaussianBlur(a,(0,0),s*K)
STAR={ # x,y,r
'wolf':[(.39,.457,.022),(.515,.427,.026),(.592,.445,.028),(.655,.585,.036),(.265,.697,.036),(.64,.347,.010),(.396,.571,.010)],
'whale':[(.47,.468,.026),(.662,.422,.028),(.715,.460,.018),(.655,.640,.020)],
'ram':[(.612,.275,.055),(.57,.455,.040),(.302,.503,.036),(.225,.668,.042),(.80,.350,.022),(.172,.518,.018)],
'bull':[(.27,.272,.024),(.115,.447,.024),(.392,.350,.036),(.42,.368,.026),(.345,.49,.044),(.39,.505,.036),(.58,.443,.032),(.655,.487,.022),(.545,.515,.030),(.50,.575,.036),(.53,.665,.036),(.81,.52,.034),(.675,.748,.024),(.846,.411,.012)],
'lion':[(.372,.418,.034),(.57,.44,.038),(.402,.578,.030),(.628,.570,.032),(.705,.322,.036),(.148,.612,.010)],
'swan':[(.50,.515,.030),(.585,.560,.030),(.475,.585,.028),(.33,.70,.052),(.622,.262,.040)],
'scorpion':[(.592,.275,.034),(.830,.322,.042),(.672,.398,.042),(.742,.437,.044),(.665,.575,.032),(.565,.655,.030)],
'pegasus':[],
'eagle':[(.472,.415,.038),(.690,.590,.040),(.375,.765,.034),(.552,.722,.024),(.570,.770,.034),(.505,.782,.016),(.812,.492,.014)],
'bear':[(.292,.450,.034),(.502,.438,.030),(.350,.570,.026),(.458,.570,.022),(.582,.585,.026),(.622,.317,.028),(.742,.360,.024),(.198,.708,.020)],
'hound':[(.31,.41,.020),(.425,.430,.017),(.532,.422,.022),(.645,.365,.030),(.752,.395,.020),(.710,.515,.024),(.550,.546,.022),(.257,.525,.014),(.257,.587,.020),(.245,.651,.010),(.292,.690,.022),(.160,.832,.014),(.387,.790,.014),(.675,.834,.014),(.732,.796,.016),(.182,.332,.010),(.790,.277,.014)],
'dragon':[(.492,.205,.034),(.395,.285,.034),(.54,.255,.022),(.682,.287,.020),(.735,.338,.018),(.715,.435,.030),(.572,.425,.028),(.420,.520,.034),(.325,.640,.044),(.588,.608,.022),(.455,.755,.036),(.588,.878,.030),(.640,.850,.026),(.782,.890,.022),(.140,.515,.018),(.842,.352,.016),(.365,.562,.012)]}
BAR={
'wolf':['.515,.425 .592,.445','.592,.445 .655,.585','.39,.457 .515,.432','.62,.31 .675,.385','.39,.465 .592,.452','.505,.43 .60,.47'],
'ram':['.302,.503 .44,.494','.44,.494 .57,.455','.45,.397 .57,.455','.57,.455 .60,.36'],
'bull':['.27,.272 .39,.345','.115,.447 .20,.490','.42,.37 .58,.443','.58,.443 .655,.487','.655,.487 .81,.52','.58,.443 .50,.575','.39,.50 .50,.555','.39,.52 .50,.575','.345,.49 .395,.35','.360,.45 .415,.36','.555,.645 .690,.762','.50,.575 .53,.665','.625,.49 .59,.60'],
'lion':['.375,.424 .57,.441','.57,.44 .628,.57','.402,.579 .628,.573'],
'swan':['.50,.515 .585,.56','.585,.56 .475,.585','.475,.585 .33,.70','.50,.515 .475,.585'],
'scorpion':['.592,.275 .672,.398','.665,.575 .565,.655','.742,.437 .83,.322','.672,.398 .742,.437','.742,.437 .665,.575'],
'eagle':['.690,.590 .590,.700'],
'bear':['.292,.450 .502,.438','.502,.438 .458,.570','.458,.576 .350,.576','.350,.570 .292,.450'],
'hound':['.31,.412 .425,.430','.425,.430 .532,.422','.532,.422 .645,.365','.645,.345 .752,.395','.645,.365 .710,.515','.550,.546 .400,.518','.550,.546 .538,.480'],
'dragon':['.140,.515 .222,.494','.365,.562 .352,.60','.395,.285 .398,.40']}
WIPE={'scorpion':[(.05,.545,.475,.875),(.475,.69,.505,.80)],'bull':[(.445,.585,.655,.79),(.15,.42,.275,.55),(.33,.31,.45,.47)],'swan':[(.20,.665,.375,.88)],'pegasus':[(.33,.855,.45,.93)]}     # the tail was only stars and sticks
FIRM={'wolf':[(.24,.70,.40,.93),(.62,.72,.80,.84)],'bull':[(.27,.30,.36,.60)]}   # where the drawing had all but faded: the clean outline as well
def mask_of(n,scale=1.):
    m=np.zeros((N,N),np.float32)
    for x,y,r in STAR[n]: cv2.circle(m,(int(x*N),int(y*N)),int(r*scale*N),1.,-1,cv2.LINE_AA)
    if scale!=1.: return np.clip(g(m,5),0,1)
    for b in BAR.get(n,[]): p=vec.P(b)*N; cv2.line(m,tuple(p[0].astype(int)),tuple(p[1].astype(int)),1.,int(.0135*N),cv2.LINE_AA)
    for x0,y0,x1,y1 in WIPE.get(n,[]): m[int(y0*N):int(y1*N),int(x0*N):int(x1*N)]=1
    return np.clip(g(m,2.6),0,1)
def brush(n,extra=(),low=1.3):
    """The lines of vec.py with the hand of the old drawing: uneven in width and light, soft at the edge."""
    d=vec.D(); vec.A[n](d); Z=N; d.l=[q for q in d.l if q[1]>=low] if n!='dragon' else []; core=np.zeros((Z,Z),np.float32); r=np.random.RandomState(7)
    for c,w,tp in list(d.l)+[(vec.cur(p),w,tp) for p,w,tp in extra]:
        q=np.r_[0,np.cumsum(np.hypot(*np.diff(c,axis=0).T))]; m=max(int(q[-1]*Z/6),4); t=np.linspace(0,q[-1],m+1); a=np.c_[np.interp(t,q,c[:,0]),np.interp(t,q,c[:,1])]*Z; u=np.linspace(0,1,m+1)
        ta=np.clip(np.minimum(u,1-u)/(max(tp,.1)*.5),0,1)**.6; k=max(3,m//9); wob=np.interp(np.arange(m+1),np.linspace(0,m,k),r.rand(k)); wd=w*K*(1.15+1.15*wob)*(1.35 if n=='scorpion' else 1.)*(.35+.65*ta); al=(.62+.38*np.interp(np.arange(m+1),np.linspace(0,m,k),r.rand(k)))*(.45+.55*ta)*(1. if w>=1.6 else .9 if n in('swan','bull') else .62)
        lay=np.zeros((Z,Z),np.float32)
        for i in range(m): cv2.line(lay,tuple((a[i]*16).astype(int)),tuple((a[i+1]*16).astype(int)),float(al[i]),max(1,int(round(wd[i]))),cv2.LINE_AA,4)
        np.maximum(core,lay,out=core)
    return np.clip(g(core,.9)*1.05,0,1)
DIRT={'bull':[(.0,.60,.20,.90)],'scorpion':[(.0,.15,.24,.54)],'pegasus':[(.0,.0,.150,.30),(.0,.0,.163,.10),(.345,.175,.475,.192)]}
def clean(L,n):
    """Loose dirt goes: patches of haze, square dots, big dots. What hangs together with the animal, and fine dust close to it, stays."""
    for x0,y0,x1,y1 in DIRT.get(n,[]): q=np.zeros((N,N),np.float32); q[int(y0*N):int(y1*N),int(x0*N):int(x1*N)]=1; L=L*(1-g(q,2.))
    b=(g(L,.8)>.14).astype(np.uint8); cn,lab,st,_=cv2.connectedComponentsWithStats(b,8); big=np.isin(lab,[i for i in range(1,cn) if st[i,4]>330*K*K]).astype(np.uint8); el=lambda r:cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(int(2*r*K)+1,)*2)
    dot=np.isin(lab,[i for i in range(1,cn) if 26*K*K<st[i,4]<=330*K*K and max(st[i,2],st[i,3])<1.7*min(st[i,2],st[i,3])]).astype(np.uint8)
    near=cv2.dilate(big,el(20)); return L*np.clip(g(near.astype(np.float32),4),0,1)*(1-np.clip(g(cv2.dilate(dot,el(4)).astype(np.float32),1)*1.3,0,1))
def thin(U):   # only what is as narrow as a line; the haze round a star is wide and goes
    o=cv2.morphologyEx(U,cv2.MORPH_OPEN,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(8*K,8*K))); return np.clip((U-g(np.maximum(o,g(U,9)*.55),2))*1.5-.06,0,1)
def body(L):
    b=(g(L,2.)>.15).astype(np.uint8); k=cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(33*K,33*K)); p=60*K; b=cv2.morphologyEx(np.pad(b,p),cv2.MORPH_CLOSE,k); cs,_=cv2.findContours(b,cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_NONE); m=np.zeros_like(b); [cv2.drawContours(m,[c],-1,1,-1) for c in cs if cv2.contourArea(c)>9000*K*K]; return m[p:-p,p:-p].astype(np.float32)
def lines(n):
    L=np.asarray(Image.open(f'orig/{n}.png').convert('RGBA'),np.float32)[...,3]/255; L=np.clip(L/.82,0,1)
    U=cv2.resize(L,(N,N),interpolation=cv2.INTER_CUBIC); U=np.clip(U+1.3*(U-g(U,1.6))+.5*(U-g(U,3.5)),0,1)      # larger, and the edge of every line steep again
    if n in REPAIR: REPAIR[n](U)
    H=mask_of(n,1.95); U=U*(1-H*.9)+thin(U)*H*.9
    M=mask_of(n); F=np.zeros((N,N),np.float32); V=brush(n,(),1.6 if n not in('ram','swan','eagle','lion','bull') else 1.3)
    for x0,y0,x1,y1 in FIRM.get(n,[]): F[int(y0*N):int(y1*N),int(x0*N):int(x1*N)]=1
    U=clean(U*(1-M),n); W=brush('dragon',MORE[n]) if n in MORE else 0; return np.maximum(np.maximum(U,W),0 if n=='dragon' else V*np.clip(g(M,3)*1.6+g(F,8),0,1))
def dust(L,m,n):
    """Star dust along the lines, thick at the edge of the body and thin further in: the same hand for all twelve."""
    d=cv2.distanceTransform((g(L,1.)<.30).astype(np.uint8),cv2.DIST_L2,5)/K; r=np.random.RandomState(sum(map(ord,n))); o=np.zeros((N,N),np.float32); c=int(9.0e4); y,x=r.randint(0,N,c),r.randint(0,N,c); q=d[y,x]; p=np.where(m[y,x]>0,.85*np.exp(-q/7)+.06*np.exp(-q/38),.12*np.exp(-q/5))
    for i in np.where((r.rand(c)<p)&(q>.8))[0]: s=r.rand()**4; cv2.circle(o,(int(x[i]*16),int(y[i]*16)),int((.45+1.15*s)*K*16),float((.22+.6*s)*(.5+.5*np.exp(-q[i]/20))),-1,cv2.LINE_AA,4)
    return g(o,.45)
def finish(L,n,size=1600):
    if n in EYE: L=np.maximum(L,(lambda e:np.clip(g(e,.8)*1.2,0,1))(cv2.ellipse(np.zeros((N,N),np.float32),(int(EYE[n][0]*N),int(EYE[n][1]*N)),(int(6.5*K),int(3.6*K)),-14,0,360,1.,-1,cv2.LINE_AA)))
    thin_=n in('scorpion','dragon'); m=body(L) if not thin_ else (g(L,7)>.10).astype(np.float32)
    inner=cv2.distanceTransform((m>0).astype(np.uint8),cv2.DIST_L2,5)/(40*K); veil=g(.062*np.clip(inner*2.4,0,1)**1.5*m,3)*(0 if thin_ else 1); L=np.maximum(L,dust(L,m,n))
    halo=.25*np.clip(g(L,3.2)*1.5,0,1)+.20*np.clip(g(L,10)*1.8,0,1)+.12*np.clip(g(L,26)*2.2,0,1)
    a=1-(1-np.clip(L,0,1)*.97)*(1-np.clip(halo,0,.6))*(1-g(veil,2)); return Image.fromarray(np.dstack([np.full((N,N,3),255,np.uint8),(np.clip(a,0,1)*255+.5).astype(np.uint8)]),'RGBA').resize((size,size),Image.LANCZOS)
import types
_src=open('old.py').read(); _old=types.ModuleType('old'); exec(_src[:_src.index('def make(n)')].replace("os.makedirs('beast_hd',exist_ok=True)","0")+_src[_src.index('def dragon(L)'):_src.index("if __name__")],_old.__dict__)
REPAIR={k:v for k,v in _old.REPAIR.items() if k!='lion'}
b=2.6; m=1.7; MORE={'pegasus':[(q,w,.35) for q,w in (('.392,.098 .424,.138 .456,.180 .490,.212',2.3),('.330,.120 .372,.168 .425,.215',1.8),('.300,.128 .345,.172 .400,.212',1.6),('.350,.108 .392,.156 .440,.200',1.5))],'dragon':[(p,w,.6) for w,ps in ((b,['.395,.215 .440,.185 .500,.178 .555,.190 .605,.222','.330,.340 .390,.306 .455,.303 .515,.325 .556,.368 .572,.420 .560,.475','.300,.335 .350,.292 .420,.262 .500,.262 .570,.285','.243,.560 .272,.620 .325,.665 .395,.682 .460,.674','.300,.555 .326,.612 .376,.645 .440,.652 .500,.632',
'.560,.700 .490,.708 .452,.728 .440,.772 .462,.826 .520,.868 .590,.883 .660,.876 .730,.886 .800,.876','.560,.752 .500,.754 .480,.778 .496,.818 .545,.846 .605,.852 .670,.838 .740,.842','.655,.398 .692,.424 .740,.424 .790,.410','.816,.356 .846,.350 .874,.370 .890,.408 .886,.448','.790,.540 .824,.598 .818,.664 .772,.712 .700,.734 .620,.742 .556,.752','.757,.610 .752,.650 .712,.678 .640,.692 .560,.700']),
 (m,['.420,.240 .470,.214 .530,.212 .585,.240','.505,.342 .540,.382 .550,.430 .538,.478','.300,.655 .322,.705 .355,.762 .398,.822','.330,.660 .350,.705 .382,.755 .418,.800','.690,.424 .682,.452 .698,.490','.716,.430 .714,.460 .734,.492','.742,.426 .748,.450 .770,.470','.470,.735 .458,.775 .480,.822 .530,.856','.600,.232 .650,.262 .700,.300','.700,.330 .722,.322 .748,.332 .764,.350','.706,.346 .730,.352 .752,.350','.520,.236 .570,.250 .630,.290'])) for p in ps]
 +[(np.c_[.420+r*np.cos(np.linspace(0,6.3,40)),.520+r*np.sin(np.linspace(0,6.3,40))],w,0) for r,w in ((.030,2.),(.020,1.4))],
 'bear':[('.660,.330 .700,.343 .740,.352 .775,.357 .800,.360',2.1,.3)],
 'eagle':[(q,1.9,.5) for q in ('.350,.735 .340,.765 .362,.792 .385,.770 .408,.722','.385,.770 .398,.796 .420,.782 .450,.722','.500,.725 .492,.770 .512,.796 .534,.768 .548,.712','.534,.768 .548,.798 .574,.788 .590,.740 .596,.700','.560,.708 .600,.690 .640,.664 .680,.640')]}
EYE={'ram':(.702,.292),'whale':(.716,.450),'swan':(.602,.278),'pegasus':(.770,.375),'bull':(.330,.520),'bear':(.812,.436),'lion':(.788,.342),'hound':(.792,.277),'eagle':(.796,.566),'dragon':(.735,.340)}
if __name__=='__main__':
    os.makedirs('beast_v4',exist_ok=True)
    for n in sys.argv[1:]: finish(lines(n),n).save(f'beast_v4/{n}.webp',quality=92,method=4,exact=True); print(n)
