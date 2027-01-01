from kit import *
import time
S={}
def scene(i):
    def d(f): S[i]=f; return f
    return d
WARM=(1,.55,.22); GOLD=(1,.74,.38); ICE=(.55,.75,1)
def ground(m,amp=.8,sc=.12,seed=1,path=True,**k):
    def fn(X,Y):
        z=(fbm(X*sc,Y*sc,6,seed)-.5)*amp*2; p=np.exp(-((X-np.sin(Y*.09)*1.8)/1.7)**2) if path else 0
        return z*(1-.92*p)-.10*p
    return terrain(fn,m,**k),fn
def ridge(y,h,m,seed,x=130,sc=.03,base=-3):
    return terrain(lambda X,Y:base+h*fbm(X*sc+seed*3,Y*sc*2,7,seed,True)*np.clip(1-abs(Y-y)/26,0,1)**.8,m,(-x,x),(y-26,y+26),(320,60),False)
@scene(1)
def gate():
    sky((.006,.009,.028),(.05,.06,.14),1.2,(.25,.22,.55),.5,(.55,.6,1),(0,1,.16),60,.8)
    st=mat((.13,.12,.13),.85,bump=.9,bscale=1.5); ground(mat((.10,.095,.10),.95,bump=.7,bscale=3),1.1)
    for s in (-1,1):
        for k in range(7): box((s*4.2+random.Random(k*s).uniform(-.12,.12),17,.6+k*1.25),(1.9,2,1.2),st,(0,0,random.Random(k).uniform(-.07,.07)),.08)
    for k in range(11):
        a=math.pi*(k+.5)/11
        if k in (3,4): continue
        box((4.2*math.cos(a),17,9.2+4.2*math.sin(a)),(1.9,1.9,1.32),st,(0,-a+math.pi/2+math.pi/2,0),.08)
    for k in range(9): rock((random.Random(k).uniform(-7,-.8),random.Random(k+50).uniform(12,17),.2),random.Random(k+9).uniform(.3,1.0),st,k)
    ridge(95,20,mat((.05,.055,.08),1),4); star=(0,60,13.5); ball(star,.45,emis((.75,.85,1),30)); light(star,(.7,.8,1),60000,1); light((0,24,7),(.6,.7,1),2500,1)
    wanderer((.4,10,0)); fog(.018,(.6,.68,1),16); cam((1.3,-1.5,1.9),(-.1,17,5.9),24)
@scene(5)
def glade():
    sky((.02,.04,.07),(.09,.17,.20),1,(.12,.35,.45),.6); light((0,30,7),(.45,.9,.95),9000,3); light((0,13,5.5),GOLD,900,1.2); light((-5,17,4),GOLD,700,1.2); light((6,19,4.5),GOLD,700,1.2)
    bark=mat((.035,.028,.025),.95,bump=1,bscale=5); ground(mat((.12,.10,.07),.98,bump=.8,bscale=4),.8); rs=random.Random(4)
    glass=mat((.7,.85,.9),.05,0,trans=.9); metal=mat((.1,.08,.05),.4,.9)
    for k in range(26):
        x=rs.uniform(-15,15); y=rs.uniform(5,42)
        if abs(x)<2.8: x+=3.6*(1 if x>0 else -1)
        tips=tree((x,y,-.2),rs.uniform(10,15),bark,k,.7,5,rs.uniform(.25,.45))
        for t in rs.sample(tips,min(5,len(tips))):
            L=rs.uniform(1.,4.5); p=Vector((t.x*.75,t.y,max(1.9,t.z-L)))
            tubes([(t,p,.012,.012)],metal,4); o=ball(p-Vector((0,0,.22)),.2,glass,16); o.scale=(1,1,1.25); cyl(p,.11,.08,metal)
            lit=rs.random()<.55
            if lit: ball(p-Vector((0,0,.24)),.10,emis(GOLD,9),12); 
            if lit and p.y<26: light(p-Vector((0,0,.24)),GOLD,80,.1)
    wanderer((.1,8.5,0),e=90); fog(.03,(.55,.75,.8),12); cam((.6,-1,1.7),(0,12,3.6),27)
@scene(13)
def overlook():
    sky((.01,.02,.06),(.10,.20,.34),1,(.2,.4,.7),.5,(.5,.8,1),(.35,1,.1),30,.7)
    gl=mat((.35,.62,.9),.08,0,trans=.75,ior=1.5); dk=mat((.10,.13,.20),.7,.0,bump=1,bscale=1.2)
    light((-3,20,7),(.5,.75,1),1500,1.5); terrain(lambda X,Y:np.where(Y<14+np.sin(X*.5)*1.5+vnoise(X*.8,X*0,3)*2,np.round((fbm(X*.25,Y*.25,5,2)-.4)*1.3/.16)*.16+fbm(X*2,Y*2,3,8)*.06,-26),dk,(-26,26),(-8,24),(260,220),False)
    w=mat((.004,.008,.015),.06,0,bump=.05,bscale=.6); box((0,150,-20),(700,360,.1),w)
    rs=random.Random(9)
    for k in range(46):
        s=1 if k%2 else -1; y=rs.uniform(3,14); x=s*rs.uniform(3.2,13); crystal((x,y,-.1),rs.uniform(.8,3.4)*(1+abs(x)*.13),rs.uniform(.16,.55),gl,k,.4)
    for k in range(9): p=((1 if k%2 else -1)*rs.uniform(4,11),rs.uniform(5,12),.5); light(p,(.35,.65,1),50,.3)
    sp=mat((.03,.04,.06),.9)
    for k in range(15):
        x=rs.uniform(-75,80); y=rs.uniform(85,170); h=rs.uniform(12,34); cyl((x,y,-20+h/2),rs.uniform(1.5,3),h,sp,r2=1.2); cyl((x,y,-20+h+3),2.2,8,sp,r2=0)
        if k%3==0: ball((x,y-3,-20+h*.8),.35,emis(GOLD,14)); 
    wanderer((.3,10.6,.1),e=80); fog(.007,(.4,.65,1),20,(-14,260),220); cam((.4,-1.5,2.2),(.1,20,.7),25)
@scene(19)
def wolfmoon():
    sky((.004,.006,.018),(.03,.04,.09),1.3,(.2,.2,.5),.4)
    st=mat((.10,.105,.13),.9,bump=1,bscale=1.6); sn=mat((.30,.34,.45),.7,bump=.5,bscale=3); ground(sn,.9,path=False)
    mm=mat((0,0,0),1,0,(1,.96,.88),1.); nt=mm.node_tree; n=nt.nodes.new('ShaderNodeTexNoise'); n.inputs['Scale'].default_value=.13; n.inputs['Detail'].default_value=10; r=nt.nodes.new('ShaderNodeValToRGB'); r.color_ramp.elements[0].position=.38; r.color_ramp.elements[0].color=(.16,.19,.30,1); r.color_ramp.elements[1].position=.62; r.color_ramp.elements[1].color=(.95,.90,.78,1); tc=nt.nodes.new('ShaderNodeTexCoord'); nt.links.new(tc.outputs['Object'],n.inputs[0]); nt.links.new(n.outputs[0],r.inputs[0]); b=[q for q in nt.nodes if q.type=='BSDF_PRINCIPLED'][0]; nt.links.new(r.outputs[0],b.inputs['Emission Color']); b.inputs['Emission Strength'].default_value=1.0
    ball((9,118,33),14,mm,64); sun((math.radians(-68),0,math.radians(-5)),(.7,.8,1),1.6)
    for k in range(11):
        a=2*math.pi*k/11+.2; x,y=7.2*math.cos(a),18+6.4*math.sin(a); h=random.Random(k).uniform(2.8,5)
        o=box((x,y,h/2-.3),(1.25,.75,h),st,(random.Random(k+3).uniform(-.1,.1),random.Random(k+7).uniform(-.1,.1),a+1.57),.18); 
    for k in range(9): a=k*.7; rock((1.0*math.cos(a),18+1.0*math.sin(a),.1),.26,st,k)
    [flame((dx,18+dy,.1),q) for dx,dy,q in ((0,0,.9),(-.3,-.2,.55),(.32,-.1,.6))]; light((0,17.2,1.1),WARM,1100,.4); light((9,60,30),(.7,.8,1),20000,4); ridge(92,26,mat((.05,.06,.10),1),6)
    wanderer((-2.4,15.6,0),.3,e=30); fog(.012,(.55,.65,1),14); cam((-1.2,1.0,1.9),(1.5,20,5.2),27)

def sticks(rs,c,n,L,r,m): tubes([((c[0]+rs.uniform(-L,L),c[1]+rs.uniform(-L,L),c[2]+rs.uniform(0,.1)),(c[0]+rs.uniform(-.2,.2)*L,c[1]+rs.uniform(-.2,.2)*L,c[2]+rs.uniform(.3,.6)*L),r,r*.6) for _ in range(n)],m)
def embers(rs,n,x,y,z,s=.035,c=WARM,e=14):
    m=emis(c,e)
    for _ in range(n): ball((rs.uniform(*x),rs.uniform(*y),rs.uniform(*z)),rs.uniform(.4,1)*s,m,8)
@scene(0)
def beacon():
    sky((.006,.008,.022),(.09,.055,.06),1.1,(.35,.2,.35),.45); st=mat((.11,.10,.10),.9,bump=1,bscale=2.5); ash=mat((.13,.12,.12),.98,bump=.8,bscale=5); rs=random.Random(2)
    ground(ash,.7); 
    for k in range(15): a=2*math.pi*k/15; rock((2.1*math.cos(a),14+1.9*math.sin(a),.12),rs.uniform(.36,.58),st,k)
    bk=mat((.02,.016,.014),1,bump=1); sticks(rs,(0,14,.05),16,1.2,.10,bk); em=emis((1,.22,.04),7)
    for k in range(44): rock((rs.gauss(0,.62),14+rs.gauss(0,.55),.12+rs.uniform(0,.18)),rs.uniform(.06,.17),em if k%2 else bk,k)
    [flame((dx,14+dy,.35),q) for dx,dy,q in ((0,0,1.25),(-.42,-.2,.75),(.45,-.1,.85),(.1,-.45,.55))]; light((0,13.2,1.3),WARM,900,.5); embers(rs,40,(-1.6,1.6),(12.8,15.2),(.4,5.5),.03)
    for k in range(5): x=(-9,-6.5,7.5,10,13)[k]; tubes([((x,24+k,-.3),(x+rs.uniform(-.5,.5),24+k,rs.uniform(2.5,5)),.28,.12)],bk)
    ridge(90,17,mat((.05,.045,.05),1),3); st2=(9,90,24); ball(st2,.35,emis((.8,.88,1),30)); light((0,40,14),(.6,.7,1),2600,3)
    wanderer((-2.9,12.6,0),-.5,e=34); fog(.014,(.75,.68,.75),12); cam((-.9,1.2,2.1),(.2,15,2.5),27)
@scene(2)
def well():
    sky((.006,.009,.026),(.05,.055,.11),1.2,(.3,.2,.5),.5); st=mat((.14,.13,.13),.9,bump=1,bscale=2); ground(mat((.11,.10,.10),.97,bump=.8,bscale=4),.7); wd=mat((.07,.045,.03),.9,bump=.6,bscale=5); rs=random.Random(3); c=(.6,12.5)
    for row in range(4):
        for k in range(14): a=2*math.pi*(k+row*.5)/14; box((c[0]+1.6*math.cos(a),c[1]+1.6*math.sin(a),.18+row*.33),(.44,.68,.31),st,(0,0,a),.05)
    for s in (-1,1): box((c[0]+s*1.75,c[1],1.9),(.17,.17,3.8),wd,(0,0,0),.02)
    cyl((c[0],c[1],2.9),.13,3.7,wd,(0,math.pi/2,0))
    for s in (-1,1): box((c[0],c[1]+s*.62,4.05),(4.4,1.6,.10),wd,(-s*.75,0,0),.02)
    tubes([((c[0]+.2,c[1],2.9),(c[0]+.2,c[1],1.6),.02,.02)],wd); cyl((c[0]+.2,c[1],1.42),.2,.36,wd,r2=.24)
    light((c[0],c[1],.35),(1,.45,.12),620,.4); ball((c[0],c[1],-.25),.95,emis((1,.4,.1),4)); embers(rs,26,(c[0]-.8,c[0]+.8),(c[1]-.7,c[1]+.7),(1.3,5.2),.03)
    for k in range(12): rock((rs.uniform(-9,9),rs.uniform(9,24),.05),rs.uniform(.2,.7),st,k)
    ridge(92,18,mat((.05,.05,.075),1),8); light((-6,5,7),(.6,.7,1),900,2); light((c[0],c[1]-.1,1.9),(1,.5,.16),260,.5); wanderer((-1.9,11.0,0),-.2,e=60); fog(.016,(.65,.65,.95),12); cam((-.6,2.4,2.1),(.1,13,2.2),30)
@scene(3)
def edge():
    sky((.012,.012,.026),(.14,.07,.05),.8,(.4,.2,.2),.4); bark=mat((.022,.018,.018),.95,bump=1,bscale=4); rs=random.Random(7); ground(mat((.06,.048,.042),.98,bump=.9,bscale=4),.8)
    for k in range(34):
        s=-1 if k%2 else 1; y=rs.uniform(9,46); x=s*(rs.uniform(2.6,5)+rs.uniform(0,12)*(y/40)); r=rs.uniform(.32,.62); h=rs.uniform(13,20); tubes([((x,y,-.4),(x+.1,y,.7),r*1.8,r),((x+.1,y,.7),(x+rs.uniform(-.6,.6),y,h),r,r*.55)],bark,12)
        for _ in range(3): z=rs.uniform(5,12); a=rs.uniform(0,6.28); tubes([((x,y,z),(x+math.cos(a)*1.7,y+math.sin(a)*1.7,z+.9),r*.3,.03)],bark,6)
        if k%2==0 and y<34: 
            for j in range(5): rock((x+rs.uniform(-.9,.9),y-rs.uniform(.3,1),.05),rs.uniform(.05,.12),emis((1,.25,.05),7),j)
            light((x*.86,y-1.1,.35),(1,.32,.08),70,.2)
    embers(rs,50,(-7,7),(8,26),(.3,7),.03); light((0,30,5),(1,.45,.2),9000,3); light((0,60,6),(1,.5,.25),20000,3); wanderer((.1,8.2,0),e=70); fog(.026,(1,.72,.58),15); cam((.5,-.6,1.8),(0,14,4),26)
@scene(4)
def chapel():
    sky((.008,.010,.028),(.07,.06,.10),1.3,(.4,.25,.5),.6); st=mat((.17,.155,.15),.9,bump=1,bscale=1.6); rs=random.Random(5); ground(mat((.09,.075,.065),.97,bump=.8,bscale=4),.35)
    for k in range(4): arch((-5,11+k*4.6,0),3.5,(5,3.6,5,5)[k],math.pi/2,st,gap=((),(4,5,6,7,8),(),(3,4))[k]); arch((5,11+k*4.6,0),3.5,(5,5,3.2,5)[k],math.pi/2,st,gap=((),(4,),(0,1,2,3,4,5),())[k])
    arch((0,29,0),5.4,6.4,0,st,n=11); arch((-4.7,29,0),2.6,4.4,0,st); arch((4.7,29,0),2.6,4.4,0,st)
    for z in (2.2,4.4): tubes([((-1.3+k*1.3,29,6.4),(-1.3+k*1.3,29,10),.07,.07) for k in range(3)],st)
    box((0,24,.55),(2.4,1.1,1.1),st,(0,0,0),.08); cyl((0,24,1.18),.17,.08,mat((.2,.14,.06),.4,.9)); ball((0,24,1.42),.19,emis(GOLD,14)); light((0,23.6,1.7),GOLD,700,.2); light((0,33,8),(.6,.68,1),7000,2); light((0,14,6),(.6,.6,1),500,1.5)
    for k in range(18): rock((rs.uniform(-7,7),rs.uniform(9,27),.08),rs.uniform(.15,.55),st,k)
    wanderer((-.5,11.5,0),e=36); fog(.020,(.72,.68,.95),14); cam((.8,-.4,1.8),(0,20,4.3),25)
@scene(6)
def cabin():
    sky((.007,.012,.03),(.05,.07,.13),1.2,(.2,.3,.5),.5); wd=mat((.13,.08,.05),.9,bump=.8,bscale=4); rf=mat((.05,.045,.05),.95,bump=1,bscale=5); bark=mat((.025,.022,.022),.95,bump=1,bscale=5); rs=random.Random(6); ground(mat((.06,.055,.048),.98,bump=.8,bscale=4),.5); c=(2.4,18)
    for z in range(9): 
        for y in (-2.6,2.6): 
            if y<0 and 1<=z<=6: 
                for a,b in ((-3.3,-2.2),(-.8,1.),(2.2,3.3)) if 2<=z<=5 else ((-3.3,1.),(2.2,3.3)): cyl((c[0]+(a+b)/2,c[1]+y,.2+z*.34),.18,b-a,wd,(0,math.pi/2,0))
            else: cyl((c[0],c[1]+y,.2+z*.34),.18,6.9,wd,(0,math.pi/2,0))
        for x in (-3.2,3.2): cyl((c[0]+x,c[1],.36+z*.34),.18,5.6,wd,(math.pi/2,0,0))
    for s in (-1,1): box((c[0],c[1]+s*1.62,4.05),(7.8,4.0,.16),rf,(-s*.62,0,0),.03)
    box((c[0]+2,c[1]+.6,5.2),(.9,.9,2.6),mat((.14,.13,.13),.9,bump=1),bevel=.05); box((c[0]-1.5,c[1]-2.45,1.3),(1.35,.05,1.2),emis((1,.52,.18),5)); box((c[0]+1.6,c[1]-2.45,1.05),(1.1,.05,2.1),emis((1,.48,.16),3.2))
    for u in (-1.5,): box((c[0]+u,c[1]-2.55,1.3),(.07,.07,1.3),wd); box((c[0]+u,c[1]-2.55,1.3),(1.4,.07,.07),wd)
    light((c[0]-1.4,c[1]-3.3,1.4),(1,.5,.18),300,.4); light((c[0]+1.6,c[1]-3.3,1.2),(1,.5,.18),220,.4)
    def chair(x,y,r):
        g=lambda u,v:(x+u*math.cos(r)-v*math.sin(r),y+u*math.sin(r)+v*math.cos(r)); q=lambda u,v,z,sz:box((*g(u,v),z),sz,wd,(0,0,r),.015)
        for u in (-.26,.26):
            for v in (-.24,.24): q(u,v,.24+(v>0)*.32,(.07,.07,.5+(v>0)*.66))
        q(0,0,.5,(.62,.58,.07)); q(0,.24,1.0,(.6,.06,.12)); q(0,.24,.78,(.6,.06,.1))
    chair(-2.0,13.3,-.5); chair(-.4,13.6,.5)
    for k in range(16): x=rs.uniform(-16,16); y=rs.uniform(23,46) if abs(x-2)<8 else rs.uniform(9,42); tree((x,y,-.2),rs.uniform(11,17),bark,k+20,.55,4,rs.uniform(.25,.4))
    embers(rs,18,(c[0]+1.6,c[0]+2.6),(c[1],c[1]+1),(6.6,10.5),.035); light((-8,6,9),(.5,.65,1),1100,2); wanderer((-3.5,11.3,0),-.35,e=40); fog(.016,(.6,.7,1),12); cam((-1.4,1.2,2.0),(.3,16,2.7),27)
SALT=(.62,.62,.66)
@scene(7)
def saltgate():
    sky((.03,.045,.10),(.36,.24,.26),.7,(.4,.35,.6),.4,(1,.55,.4),(.3,1,.02),14,.5); sa=mat(SALT,.75,bump=.5,bscale=4); dk=mat((.05,.04,.04),.95,bump=.8,bscale=4); bark=mat((.022,.018,.02),.95,bump=1,bscale=5); rs=random.Random(8)
    terrain(lambda X,Y:(fbm(X*.15,Y*.15,6,3)-.5)*.7*(1-np.exp(-(X/2.4)**2)),dk,(-40,40),(-10,16)); terrain(lambda X,Y:(fbm(X*.09,Y*.09,6,4)-.5)*.9*(1-np.exp(-(X/2.6)**2))+.05,sa,(-60,60),(14.8,150))
    for s in (-1,1):
        cyl((s*3.7,16.5,3.6),1.05,7.4,sa,r2=.72,n=9,smooth=False); box((s*3.7,16.5,7.4),(1.9,1.9,.45),sa,(0,0,.2),.08); ball((s*3.7,16.5,8.15),.42,emis((1,.72,.45),6)); light((s*3.2,15.4,8),(1,.7,.45),160,.3)
    for k in range(16): s=-1 if k%2 else 1; tree((s*rs.uniform(3.4,13),rs.uniform(4,14),-.2),rs.uniform(9,14),bark,k+50,.6,4,rs.uniform(.22,.4))
    ridge(130,14,mat((.40,.36,.42),.95),5,170); sun((math.radians(-80),0,math.radians(-18)),(1,.62,.45),2.0,.05); wanderer((.2,10.5,0),e=26); fog(.009,(1,.82,.85),14); cam((.9,-.2,1.9),(0,18,3.6),26)
@scene(8)
def caravan():
    sky((.05,.08,.17),(.42,.36,.42),.5,(.5,.45,.7),.35,(1,.75,.6),(-.4,1,.05),10,.4); sa=mat(SALT,.75,bump=.6,bscale=4); wd=mat((.26,.21,.19),.95,bump=1,bscale=4); cv=mat((.56,.53,.55),.95,bump=.7,bscale=3); ground(sa,.9,x=(-60,60)); rs=random.Random(9)
    def wagon(x,y,r,tip=0):
        g=lambda u,v,z:(x+u*math.cos(r)-v*math.sin(r),y+u*math.sin(r)+v*math.cos(r),z+u*tip)
        box(g(0,0,1.15),(3.4,1.6,.16),wd,(0,-tip,r),.03)
        for v in (-.8,.8): box(g(0,v,1.5),(3.4,.09,.7),wd,(0,-tip,r),.02)
        n=20;vv=[];ff=[]
        for i in range(13):
            for j in range(n+1): a=math.pi*j/n; vv.append((-1.75+3.5*i/12,.92*math.cos(a)*(1+.05*(i%3==0)),1.75+(1.35+.10*(i%3==0))*math.sin(a)))
        for i in range(12):
            for j in range(n): ff.append((i*(n+1)+j,i*(n+1)+j+1,(i+1)*(n+1)+j+1,(i+1)*(n+1)+j))
        mesh(vv,ff,cv,True,(x,y,0),(0,-tip,r))
        for u in (-1.15,1.15):
            for v in (-1.0,1.0):
                p=g(u,v,.62); torus(p,.62,.07,wd,(math.pi/2,0,r)); tubes([(p,(p[0]+.6*math.cos(a)*math.cos(r),p[1]+.6*math.cos(a)*math.sin(r),p[2]+.6*math.sin(a)),.035,.03) for a in [k*math.pi/4 for k in range(8)]],wd)
        tubes([(g(1.7,0,1.1),g(4,0,.15),.06,.05)],wd)
        for k in range(5): rock(g(rs.uniform(-1.8,1.8),rs.uniform(-1.5,-.8),.0),rs.uniform(.3,.7),sa,k)
    wagon(2.4,15,-.42); wagon(-4.4,22,-.35,.06); wagon(5.2,30,-.4); wagon(-3.0,40,-.4); wagon(8,49,-.4)
    ridge(130,12,mat((.42,.40,.48),.95),15,170); sun((math.radians(-74),0,math.radians(24)),(1,.72,.55),2.4,.05); light((2.2,13.6,2.4),(1,.6,.3),30,.2); wanderer((-1.7,11,0),-.2,e=20); fog(.011,(.95,.88,1),13); cam((-.7,-.6,2.1),(.3,17,2.6),27)
@scene(9)
def mirror():
    sky((.03,.05,.16),(.40,.26,.42),1.4,(.55,.4,.9),1.0,(1,.6,.55),(.1,1,.0),16,.8,.5); m=mat((.72,.74,.82),.015,.95); box((0,150,-.05),(700,330,.1),m); sa=mat(SALT,.8,bump=.5,bscale=4); rs=random.Random(10)
    for k in range(16): rock((rs.uniform(-12,12),rs.uniform(15,60),-.03),rs.uniform(.15,.5),sa,k,.5)
    ridge(150,13,mat((.20,.16,.30),.95),7,240); cl=mat((.9,.8,.95),1)
    ball((-6,148,24),3.4,emis((1,.86,.72),7)); light((-8,60,20),(1,.75,.65),9000,3); wanderer((0,13,0),e=30); fog(.0035,(1,.8,.95),10,(-14,240),220); cam((.7,-.4,1.35),(0,14,2.6),27)
def glassmat(c=(.35,.62,.95),r=.06): return mat(c,r,0,emit=(.12,.38,1),es=.16,trans=.72,ior=1.5)
@scene(10)
def glassfoot():
    sky((.010,.018,.055),(.07,.13,.26),1.2,(.2,.4,.8),.6,(.5,.8,1),(0,1,.35),18,.5); rs=random.Random(11); dk=mat((.05,.07,.12),.35,.2,bump=.8,bscale=2); f=lambda X,Y:(fbm(X*.12,Y*.12,6,5)-.5)*1.5*(1-np.exp(-((X-.02*(Y-9)*3)/1.9)**2))+np.clip(Y-11,0,99)*.27
    terrain(f,dk,(-45,45),(-10,80),smooth=False); g=glassmat()
    for k in range(120):
        y=rs.uniform(6,46); s=-1 if k%2 else 1; x=.06*(y-9)+s*rs.uniform(2.1,5+y*.4); crystal((x,y,float(f(np.array([x]),np.array([y]))[0])-.1),rs.uniform(.7,2.6)*(1+rs.random()**5*3),rs.uniform(.12,.42),g,k,.45)
    for k in range(13): y=rs.uniform(8,34); x=rs.uniform(-6,7); light((x,y,float(f(np.array([x]),np.array([y]))[0])+.5),(.3,.65,1),95,.3)
    ball((2,78,42),.5,emis((.8,.9,1),30)); light((1,34,24),(.6,.8,1),9000,2); wanderer((-.1,9.3,0),e=60); fog(.010,(.5,.72,1),22); cam((.3,-.8,1.7),(.3,16,4.4),25)
@scene(11)
def shard():
    sky((.010,.015,.055),(.08,.12,.27),1.2,(.35,.35,.9),.6); rs=random.Random(12); dk=mat((.05,.065,.12),.3,.2,bump=.8,bscale=2); f=lambda X,Y:(fbm(X*.13,Y*.13,6,6)-.5)*1.1*(1-np.exp(-(X/2)**2)); terrain(f,dk,(-45,45),(-10,90),smooth=False)
    big=mat((.45,.65,1),.05,0,emit=(.28,.5,1),es=.28,trans=.7,ior=1.45); crystal((0,20,-.4),13.5,1.55,big,3,.03); g=glassmat()
    for k in range(60): a=rs.uniform(0,6.28); d=rs.uniform(2.4,4)+rs.random()**2*13; crystal((d*math.cos(a),20+d*math.sin(a)*.8,-.1),rs.uniform(.6,2.4)*(1.5 if d<4 else 1),rs.uniform(.13,.4),g,k+5,.45)
    for k,(z,R) in enumerate(((2.2,2.7),(4.6,3.5),(7.2,4.4),(10,5.4))): torus((0,20,z),R,.010,emis((.5,.78,1),1.7-k*.35),(.10*(k%2*2-1),.06,0))
    light((0,17.4,3),(.4,.65,1),700,.5); light((0,25,8),(.5,.65,1),2600,1.2); wanderer((-1.5,12.2,0),-.1,e=42); fog(.013,(.55,.68,1),20); cam((-.5,-.6,1.7),(0,20,5.6),25)
@scene(12)
def kiln():
    sky((.010,.013,.04),(.10,.08,.15),1.1,(.35,.3,.7),.5); rs=random.Random(13); dk=mat((.07,.075,.11),.6,bump=.9,bscale=2.5); ground(dk,.7); st=mat((.24,.16,.12),.92,bump=1,bscale=3); c=(1.7,15.5)
    o=ball((*c,0),2.6,st,48); o.scale=(1,1,1.05); cyl((c[0]+.4,c[1]+.4,3.3),.55,2.4,st,r2=.38)
    for k in range(9): a=math.pi*k/8; box((c[0]-.55+.92*math.cos(a),c[1]-2.45,.75+.92*math.sin(a)),(.36,.6,.36),mat((.18,.15,.14),.9,bump=1),(0,-a,0),.05)
    for s in (-1,1): box((c[0]-.55+s*.92,c[1]-2.45,.35),(.38,.6,.8),mat((.18,.15,.14),.9,bump=1),(0,0,0),.05)
    o=cyl((c[0]-.55,c[1]-2.52,.72),.78,.1,emis((1,.36,.08),7),(math.pi/2,0,0)); light((c[0]-.55,c[1]-3.4,.9),(1,.42,.12),620,.5); light((c[0]+.4,c[1]+.4,5.2),(1,.4,.1),160,.4); embers(rs,46,(c[0]-.4,c[0]+1.5),(c[1]-.4,c[1]+1.2),(4.6,9),.04); embers(rs,20,(c[0]-1.6,c[0]+.6),(12,13),(.2,2.4),.022)
    wd=mat((.12,.075,.045),.9); box((-1.9,13.8,.42),(1.1,.55,.13),wd,(0,0,.3),.03); [cyl((-1.9+u,13.8+v,.2),.05,.44,wd) for u in(-.4,.4) for v in(-.15,.15)]
    cyl((4.4,13.6,.42),.36,.85,wd); box((4.4,13.6,1.0),(1.15,.38,.3),mat((.12,.12,.14),.35,.9),(0,0,.15),.06); wanderer((-3.2,12.6,0),-.45,e=26)
    g=glassmat((.5,.62,.95)); 
    for k in range(46): x=rs.uniform(-15,15); y=rs.uniform(15,34); 
    for k in range(50):
        x=rs.uniform(-16,16); y=rs.uniform(9,34)
        if abs(x)<5.5 and y<20: continue
        crystal((x,y,-.2),rs.uniform(1,4.5),rs.uniform(.2,.6),g,k,.35)
    light((-8,20,3),(.35,.55,1),700,.6); light((9,21,3),(.35,.55,1),700,.6); fog(.014,(.75,.68,.95),13); cam((-.6,1.4,2.0),(.2,15,2.4),27)
def water(z=0,c=(.004,.010,.016),b=.05): return box((0,150,z-.05),(700,360,.1),mat(c,.05,0,bump=b,bscale=.7))
def spire(x,y,h,r,m,lit=False,z=0,cap=1.2,rs=random):
    cyl((x,y,z+h/2),r,h,m,r2=r*.86,n=10,smooth=False); cyl((x,y,z+h+.2),r*1.12,.5,m,n=10,smooth=False); cyl((x,y,z+h+.4+r*cap*1.3),r*1.1,r*cap*2.6,m,r2=.02,n=10,smooth=False)
    if lit: box((x,y-r*.92,z+h*.8),(r*.32,.12,r*.75),emis(GOLD,7)); light((x,y-r*1.4,z+h*.8),GOLD,60*r*r,.2)
@scene(14)
def drownstair():
    sky((.004,.012,.022),(.03,.10,.12),1,(.1,.45,.45),.5); st=mat((.12,.145,.145),.7,bump=1,bscale=1.6); water(0); 
    for k in range(17): box((0,5.0+k*.85,1.35-k*.21),(5.4-.0*k,.9,.4),st,(0,random.Random(k).uniform(-.012,.012),0),.04)
    for s in (-1,1):
        for k in range(5): h=2.9-k*.30; y=6.6+k*4.1; cyl((s*3.6,y,h/2-.5),.44,h+1.6,st,n=12,smooth=False); box((s*3.6,y,h+.38),(1.15,1.15,.3),st,(0,0,0),.05); (ball((s*3.6,y,h+.75),.13,emis((.35,1,.85),7)),light((s*3.4,y-.5,h+.95),(.3,1,.85),110,.2))
    for k in range(6): light((0,13+k*1.6,-.8-.2*k),(.1,.8,.75),120,.4)
    rs=random.Random(15); [spire(rs.uniform(-50,50),rs.uniform(52,120),rs.uniform(10,28),rs.uniform(1.8,3.2),mat((.04,.06,.07),.9),k%2==0,-2) for k in range(14)]
    light((0,44,12),(.35,.85,.9),5200,2); wanderer((.1,8.5,.78),e=42); fog(.012,(.45,.9,.92),14); cam((.8,-1.4,4.6),(0,16,1.3),25)
@scene(15)
def bellfall():
    sky((.005,.014,.028),(.04,.10,.14),1.1,(.15,.45,.55),.6,(.6,.9,1),(-.3,1,.4),20,.4); st=mat((.13,.155,.165),.8,bump=1,bscale=1.6); br=mat((.52,.34,.14),.34,.95,bump=.3,bscale=4); water(0); rs=random.Random(16); c=(1.6,21)
    box((c[0],c[1],.4),(8,8,1.2),st,bevel=.1); box((-1.6,10.5,.1),(3,16,.5),st,bevel=.05)
    for fl in range(4):
        z=1+fl*4.1; w=2.75-.28*fl
        for a in (-1,1):
            for b in (-1,1): box((c[0]+a*w,c[1]+b*w,z+1.9),(.72,.72,3.8),st,(0,0,0),.05)
        box((c[0],c[1],z+3.95),(w*2+1.2,w*2+1.2,.36),st,(0,0,0),.05)
        def bell(x,y,z,s):
            prof=[(.02,1.02),(.30,1.0),(.42,.85),(.50,.5),(.62,.2),(.80,.0),(.74,.0)]; n=28; v=[(r*s*math.cos(2*math.pi*i/n),r*s*math.sin(2*math.pi*i/n),h*s*1.15) for r,h in prof for i in range(n)]; mesh(v,[(k*n+i,k*n+(i+1)%n,(k+1)*n+(i+1)%n,(k+1)*n+i) for k in range(6) for i in range(n)],br,True,(x,y,z),(rs.uniform(-.16,.16),rs.uniform(-.2,.2),0)); ball((x,y,z-.02),.13*s,br,12); tubes([((x,y,z+1.1*s),(x,y,z+1.1*s+.9),.04,.04)],st)
        for bx,bs in ((-1.05,.95),(1.05,.8)) if fl<2 else ((0,1.35-.2*(fl-2)),): bell(c[0]+bx,c[1]-w*.4,z+1.35,bs)
        light((c[0],c[1]-w-.7,z+.8),GOLD,260,.3)
    cyl((c[0],c[1],18.6),2.6,3.6,st,r2=.05,n=4,smooth=False,rot=(0,0,math.pi/4))
    for k in range(3): torus((c[0],c[1],.02),6.8+k*2.6,.014,emis((.55,.95,1),.8-.25*k))
    [spire(rs.uniform(-55,55),rs.uniform(60,120),rs.uniform(9,24),rs.uniform(1.8,3),mat((.04,.06,.075),.9),k%3==0,-2) for k in range(13)]; light((-8,8,10),(.45,.85,1),3200,2); wanderer((-1.7,11.5,.35),-.1,e=36); fog(.010,(.5,.85,.95),16); cam((-.8,-3.6,2.5),(.6,20,7.6),23)
@scene(16)
def library():
    BK={}
    s=bpy.context.scene; sky((.005,.03,.04),(.01,.06,.07),0,(.1,.4,.4),0); wd=mat((.12,.085,.06),.85,bump=.7,bscale=4); fl=mat((.10,.14,.14),.6,bump=.7,bscale=2); rs=random.Random(17); terrain(lambda X,Y:(fbm(X*.4,Y*.4,5,4)-.5)*.16,fl,(-14,14),(-6,50)); pal=[(.32,.07,.06),(.08,.18,.22),(.30,.20,.07),(.10,.12,.26),(.22,.10,.18),(.34,.28,.18)]; ms=[mat(p,.7) for p in pal]; gm=mat((.4,.3,.12),.5,0,GOLD,.85)
    for sd in (-1,1):
        for b in range(6):
            y0=6.5+b*4.6; x0=sd*3.5
            for z in range(7): box((x0+sd*.35,y0,.1+z*1.08),(.95,4.1,.09),wd)
            for u in (-2.05,2.05): box((x0+sd*.35,y0+u,3.6),(1.0,.14,7.4),wd,bevel=.02)
            box((x0+sd*.85,y0,3.6),(.06,4.1,7.2),wd)
            for z in range(6):
                y=y0-1.9
                while y<y0+1.85:
                    t=rs.uniform(.07,.17); h=rs.uniform(.62,.92)
                    if rs.random()>.12:
                        lit=rs.random()<.05; k=0 if lit else rs.randrange(6); p=(x0+sd*.22+rs.uniform(-.05,.05),y+t/2,.16+z*1.08+h/2); a=(0 if lit else rs.uniform(-.05,.05),0,0); BK.setdefault(k,[]).append((p,(.62,t*.93,h),a))
                        # a glowing title down the spine: the sides of the book stay dark, so it never shows as a sliver between its neighbours
                        if lit: [BK.setdefault(6,[]).append(((p[0]-sd*.312,p[1],p[2]+h*q),(.012,t*.26,h*l),a)) for q,l in ((.04,.56),)]
                    y+=t+.004
    for q,it in BK.items(): boxes(it,(ms+[gm])[q])
    for k in range(9): x,y,z=rs.uniform(-2.1,2.1),rs.uniform(11,28),rs.uniform(2.3,6); a=(rs.uniform(-.5,.5),rs.uniform(-.5,.5),rs.uniform(0,6)); box((x,y,z),(.62,.9,.10),rs.choice(ms),a,.01)
    for k in range(4): spot((rs.uniform(-2,2),8+k*6.5,18),(rs.uniform(-1,1),10+k*6.5,0),(.55,1,.92),9000,.24,.2)
    light((0,38,5),(.3,.9,.85),2600,1.5); light((0,12,3.8),GOLD,120,.3); embers(rs,70,(-3,3),(6,28),(.3,7),.022,(.7,1,.95),3); wanderer((.1,9.5,0),e=60); fog(.032,(.35,.9,.85),22,(-6,60),20,falloff=False); cam((.5,.4,1.8),(0,16,3.7),23)
@scene(17)
def lastlight():
    sky((.010,.012,.04),(.55,.20,.10),1,(.4,.2,.4),.5,(1,.42,.16),(.02,1,.03),40,1.6,.30); sn=mat((.32,.32,.40),.8,bump=.6,bscale=2); rs=random.Random(18)
    def f(X,Y): w=np.clip((np.abs(X-np.sin(Y*.05)*2)-3.6)/26,0,1); return w**1.25*(6+38*fbm(X*.045,Y*.045,8,4,True))+(fbm(X*.3,Y*.3,5,2)-.5)*.35
    terrain(f,sn,(-60,60),(-10,120),(420,420),False); ball((.6,150,7),5.2,emis((1,.36,.10),6),48); light((.6,95,6),(1,.42,.15),110000,5); 
    for k in range(6): s=-1 if k%2 else 1; y=9+k*3.6; tubes([((s*2.5,y,-.1),(s*2.5,y,1.7),.06,.05)],mat((.06,.05,.05))); 
    for k in range(9): rock((rs.uniform(-4,4),rs.uniform(9,30),0),rs.uniform(.2,.6),mat((.10,.10,.13),.9,bump=1),k)
    light((-6,2,8),(.45,.55,1),700,2); wanderer((.85,10.0,0),e=40); fog(.009,(1,.72,.65),22); cam((.7,-.8,1.8),(.1,20,4.2),27)
@scene(18)
def quiet():
    sky((.002,.003,.010),(.010,.014,.035),2.2,(.3,.3,.7),1.3); sn=mat((.20,.23,.34),.85,bump=.25,bscale=3); terrain(lambda X,Y:(fbm(X*.05,Y*.05,5,7)-.5)*1.7*(1-np.exp(-(X/4)**2)),sn,(-90,90),(-10,160)); fp=mat((.06,.07,.12),1)
    for k in range(22): o=ball(((.13 if k%2 else -.13)+.04*math.sin(k),3+k*.55,-.005),.15,fp,12); o.scale=(.75,1.45,.12)
    light((0,40,26),(.4,.5,1),2600,5); wanderer((0,15.6,0),e=120); fog(.004,(.5,.6,1),9); cam((0,-.4,2.6),(0,16,4.8),25)
@scene(20)
def stairfoot():
    sky((.05,.06,.16),(.85,.42,.20),.8,(.6,.4,.6),.5,(1,.62,.28),(0,1,.45),8,.8,.55); st=mat((.44,.35,.25),.7,bump=.8,bscale=1.5); gd=mat((.8,.52,.18),.28,1); rs=random.Random(21); ground(mat((.24,.19,.17),.95,bump=.8,bscale=3),.6)
    for k in range(64): box((0,13.4+k*.95,.16+k*.40),(8.2-.05*k,1.05,.44),st,bevel=.03)
    for s in (-1,1):
        for k in range(8): y=13+k*7.2; z=k*3.03; box((s*(5.0-.18*k),y,z+1.3),(1.4,1.4,5),st,bevel=.1); box((s*(5.0-.18*k),y,z+3.95),(1.8,1.8,.32),gd,bevel=.05); flame((s*(5.0-.18*k),y,z+4.1),.95,WARM); light((s*(4.6-.18*k),y-.8,z+4.8),(1,.62,.25),240,.4)
    ball((0,92,43),2.6,emis((1,.82,.5),12)); light((0,60,40),(1,.70,.38),52000,4); sun((math.radians(-52),0,0),(1,.68,.38),1.6,.06); [ridge(100,34,mat((.30,.20,.20),1),21,150)]
    wanderer((.1,10.6,0),e=20); fog(.0095,(1,.80,.62),34); cam((.8,-1.8,1.8),(0,20,7.6),23)
@scene(21)
def aurora():
    sky((.010,.02,.06),(.12,.10,.16),1.3,(.2,.3,.6),.4); st=mat((.20,.17,.17),.85,bump=.9,bscale=1.6); so=mat((.05,.035,.03),1,bump=1,bscale=4); rs=random.Random(22); em=[emis((1,.25,.05),9),emis((1,.45,.12),14),mat((.03,.02,.02),1)]
    ground(so,.3)
    for t in range(7):
        y=13+t*4.4; z=t*1.75; box((0,y+15,z-.4+.4),(70,30,1.75),st,bevel=.06)
        for k in range(46): x=rs.uniform(-15,15); (rock((x,y+rs.uniform(.5,2.2),z+.92),rs.uniform(.10,.30),em[rs.choice((0,0,1,2,2))],k) if abs(x)>1.4 else None)
        for x in (-9,-4.4,4.4,9): light((x,y+1.2,z+1.6),(1,.36,.1),190,.5)
        for k in range(5): box((0,y-.2-k*.36,z+.72-k*.35),(2.4,.45,.36),st,bevel=.02)
    for a,(cx,col,ph) in enumerate(((-14,(.12,1,.55),0),(8,(.18,.85,.9),1.7),(26,(.55,.3,1),3.1))):
        n=360; v=[];f=[]
        for i in range(n): u=i/(n-1); x=cx-130+260*u; y=118+7*math.sin(u*26+ph)+4*math.sin(u*61+ph); zb=24+a*5+6*math.sin(u*17+ph)+2*math.sin(u*43+ph); v+=[(x,y,zb),(x+5,y,zb+34)]
        f=[(2*i,2*i+2,2*i+3,2*i+1) for i in range(n-1)]
        m=bpy.data.materials.new('au'); m.use_nodes=True; nt=m.node_tree; nt.nodes.clear(); N=nt.nodes.new; o=N('ShaderNodeOutputMaterial'); mx=N('ShaderNodeMixShader'); tr=N('ShaderNodeBsdfTransparent'); e=N('ShaderNodeEmission'); e.inputs[0].default_value=(*col,1); e.inputs[1].default_value=1.15; g=N('ShaderNodeNewGeometry'); s=N('ShaderNodeSeparateXYZ'); mr=N('ShaderNodeMapRange'); mr.inputs[1].default_value=28+a*4; mr.inputs[2].default_value=60+a*4; mr.inputs[3].default_value=.72; mr.inputs[4].default_value=0
        nz=N('ShaderNodeTexNoise'); mp=N('ShaderNodeMapping'); mp.inputs['Scale'].default_value=(.055,0,.010); nt.links.new(g.outputs['Position'],mp.inputs[0]); nt.links.new(mp.outputs[0],nz.inputs[0]); mu=N('ShaderNodeMath'); mu.operation='MULTIPLY'; nt.links.new(g.outputs['Position'],s.inputs[0]); nt.links.new(s.outputs[2],mr.inputs[0]); nt.links.new(mr.outputs[0],mu.inputs[0]); nr=N('ShaderNodeMapRange'); nr.inputs[1].default_value=.40; nr.inputs[2].default_value=.68; nt.links.new(nz.outputs[0],nr.inputs[0]); nt.links.new(nr.outputs[0],mu.inputs[1]); nt.links.new(mu.outputs[0],mx.inputs[0]); nt.links.new(tr.outputs[0],mx.inputs[1]); nt.links.new(e.outputs[0],mx.inputs[2]); nt.links.new(mx.outputs[0],o.inputs[0]); mesh(v,f,m,True)
    embers(rs,60,(-10,10),(10,34),(1,14),.035); light((0,24,26),(.25,1,.7),16000,4); light((0,6,9),(.45,.8,1),900,2); wanderer((.1,9.2,0),e=50); fog(.007,(.75,.85,.9),20); cam((.7,-1.6,1.8),(0,20,8),23)
@scene(22)
def lastobs():
    sky((.03,.05,.15),(.60,.34,.30),1.3,(.5,.4,.9),.9,(1,.65,.42),(-.5,1,.02),9,.6,.42); st=mat((.38,.33,.31),.8,bump=.8,bscale=1.6); cu=mat((.62,.42,.20),.32,.95); rk=mat((.17,.14,.16),.95,bump=1,bscale=1.5); rs=random.Random(23)
    f=lambda X,Y:np.where(1,1,1)*(9*np.exp(-((X-1.5)**2+(Y-27)**2)/150.)+(fbm(X*.12,Y*.12,7,9)-.5)*2.2*(1-np.exp(-((X-(Y-9)*.08)/1.8)**2)*.9)-np.clip((np.abs(X-1.5)-13)/6,0,8)**1.3*4-np.clip((Y-33)/4,0,20)*4); terrain(f,rk,(-50,50),(-10,70),smooth=False)
    c=(1.5,27); z=8.3; cyl((*c,z+1.8),4.3,4.6,st,n=40); torus((*c,z+4.1),4.35,.2,cu); 
    n=48;v=[];ff=[]
    for i in range(17):
        p=math.pi/2*i/16
        for j in range(n): a=2*math.pi*j/n; v.append((4.25*math.cos(p)*math.cos(a),4.25*math.cos(p)*math.sin(a),4.25*math.sin(p)))
    for i in range(16):
        for j in range(n):
            a=2*math.pi*(j+.5)/n-math.radians(250)
            if abs(math.atan2(math.sin(a),math.cos(a)))<.17: continue
            ff.append((i*n+j,i*n+(j+1)%n,(i+1)*n+(j+1)%n,(i+1)*n+j))
    mesh(v,ff,cu,True,(*c,z+4.2)); d=Vector((-.36,-.95,1.25)).normalized(); q=Vector((*c,z+4.6)); tubes([(q,q+d*5.6,.42,.52)],mat((.75,.6,.35),.25,1),20); light(tuple(q+Vector((0,0,.8))),GOLD,900,.4); spot(tuple(q+d*5.7),tuple(q+d*60),(1,.86,.6),40000,.07,.1)
    for k in range(8): a=-2.7+k*.32; box((c[0]+4.3*math.cos(a),c[1]+4.3*math.sin(a),z+2.2),(.12,.6,1.3),emis((1,.6,.25),4),(0,0,a))
    for k in range(20): y=9+k*.72; x=(y-9)*.08; box((x,y,float(f(np.array([x]),np.array([y]))[0])+.02),(1.7,.6,.22),st,bevel=.03)
    [(rock((x,y,float(f(np.array([x]),np.array([y]))[0])),rs.uniform(.25,.9),rk,int(y*9)) if abs(x-(y-9)*.08)>1.6 else None) for x,y in ((rs.uniform(-9,12),rs.uniform(9,23)) for _ in range(46))]; sun((math.radians(-78),0,math.radians(30)),(1,.66,.45),3.2,.05); light((-7,14,14),(.6,.7,1),1500,2); ridge(120,16,mat((.24,.17,.24),1),23,190,base=-14); y=9.6; wanderer((.05,y,float(f(np.array([.05]),np.array([y]))[0])+.1),e=26); fog(.006,(1,.82,.85),16); cam((.6,-2.2,3.0),(.7,22,8.6),25)
@scene(23)
def firststar():
    sky((.012,.016,.075),(.20,.09,.17),1.8,(.5,.35,.95),1.0,(1,.55,.25),(0,1,.32),16,.75,.5); st=mat((.50,.42,.34),.6,bump=.7,bscale=1.6); gd=mat((.85,.58,.22),.25,1); rs=random.Random(24)
    for k in range(30): box((0,10+k*.8,-3.2+k*.19),(7.5+.0*k,.9,.34),st,bevel=.03)
    cyl((0,40,1.9),9.5,1.2,st,n=48); torus((0,40,2.5),9.2,.12,gd); C=Vector((0,41,12.5)); ball(C,2.6,emis((1,.80,.48),7),64); light(tuple(C-Vector((0,3.2,0))),(1,.80,.52),16000,1.5)
    for k,(R,rx,ry) in enumerate(((5,.35,.2),(6.4,-.45,.5),(8,1.15,-.35))): torus(tuple(C),R,.055,mat((.9,.6,.25),.25,1,(1,.7,.35),1.2),(math.pi/2+rx,ry,0))
    for s in (-1,1):
        for k in range(5): y=14+k*5.2; z=-2.2+k*1.24; cyl((s*5.4,y,z+2.4),.5,6.6,st,n=20); cyl((s*5.4,y,z+5.9),.75,.35,gd,n=20); ball((s*5.4,y,z+6.5),.32,emis(GOLD,9))
    cl=mat((.95,.80,.78),1,bump=1,bscale=1.2)
    terrain(lambda X,Y:-9+(1-np.abs(2*fbm(X*.05,Y*.06,7,3)-1))*7.5*np.clip((np.abs(X)-5)/16+np.clip((Y-50)/30,0,1),0,1)+fbm(X*.13,Y*.13,3,9)*1.3,cl,(-130,130),(6,210),(520,520)); light((-26,34,9),(1,.55,.5),9000,4); light((26,34,9),(1,.55,.5),9000,4)
    embers(rs,60,(-7,7),(12,36),(0,14),.05,(1,.8,.5),9); wanderer((.1,12.6,-2.35),e=20); fog(.0022,(1,.80,.72),30); cam((.7,.6,-.2),(0,30,7.6),23)
if __name__=='__main__':
    import os
    a=sys.argv[1:]; w,h,spp=[int(q) for q in a[0].split('x')]
    for i in a[1:]:
        t=time.time(); reset(); random.seed(int(i)); S[int(i)](); render(os.path.abspath(f'out/{int(i):02d}.png'),w,h,spp); print('DONE',i,round(time.time()-t,1),flush=True)
