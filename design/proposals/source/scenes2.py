import scenes as A
from scenes import *
S=dict(A.S)
def scene(i):
    def d(f): S[i]=f; return f
    return d
def nodes(m): nt=m.node_tree; return nt,next(n for n in nt.nodes if n.type=='BSDF_PRINCIPLED'),nt.nodes.new,nt.links.new
def ice(c=(.38,.66,1),glow=(.08,.32,1),core=.42,edge=.55,h=3.,rough=.03,trans=.93):
    """Cut glass: clear, lit from inside near its foot, with bright, slightly worn edges."""
    m=mat(c,rough,0,trans=trans,ior=1.46); nt,b,N,L=nodes(m)
    tc=N('ShaderNodeTexCoord'); sp=N('ShaderNodeSeparateXYZ'); L(tc.outputs['Object'],sp.inputs[0]); r=N('ShaderNodeMapRange'); r.inputs[1].default_value=0; r.inputs[2].default_value=h; r.inputs[3].default_value=core; r.inputs[4].default_value=.02; L(sp.outputs[2],r.inputs[0])
    nz=N('ShaderNodeTexNoise'); nz.inputs['Scale'].default_value=1.4; nz.inputs['Detail'].default_value=5; L(tc.outputs['Object'],nz.inputs['Vector']); q=N('ShaderNodeMath'); q.operation='POWER'; q.inputs[1].default_value=2.2; L(nz.outputs[0],q.inputs[0]); k=N('ShaderNodeMath'); k.operation='MULTIPLY'; L(q.outputs[0],k.inputs[0]); k2=N('ShaderNodeMath'); k2.operation='MULTIPLY'; k2.inputs[1].default_value=3.4; L(k.outputs[0],k2.inputs[0]); L(r.outputs[0],k.inputs[1])
    bv=N('ShaderNodeBevel'); bv.samples=4; bv.inputs[0].default_value=.024; g=N('ShaderNodeNewGeometry'); d=N('ShaderNodeVectorMath'); d.operation='DOT_PRODUCT'; L(bv.outputs[0],d.inputs[0]); L(g.outputs['Normal'],d.inputs[1]); e=N('ShaderNodeMapRange'); e.inputs[1].default_value=.985; e.inputs[2].default_value=.90; e.inputs[3].default_value=0; e.inputs[4].default_value=edge; L(d.outputs['Value'],e.inputs[0])
    a=N('ShaderNodeVectorMath'); a.operation='SCALE'; a.inputs[0].default_value=glow; L(k2.outputs[0],a.inputs['Scale']); a2=N('ShaderNodeVectorMath'); a2.operation='SCALE'; a2.inputs[0].default_value=(.55,.80,1); zf=N('ShaderNodeMapRange'); zf.inputs[1].default_value=.02*h; zf.inputs[2].default_value=.28*h; L(sp.outputs[2],zf.inputs[0]); em_=N('ShaderNodeMath'); em_.operation='MULTIPLY'; L(e.outputs[0],em_.inputs[0]); L(zf.outputs[0],em_.inputs[1]); L(em_.outputs[0],a2.inputs['Scale']); s=N('ShaderNodeVectorMath'); s.operation='ADD'; L(a.outputs[0],s.inputs[0]); L(a2.outputs[0],s.inputs[1]); L(s.outputs[0],b.inputs['Emission Color']); b.inputs['Emission Strength'].default_value=1.; return m
def blade(loc,h,r,m,seed=0,tilt=.2,flat=.42,az=None):
    """A long splinter of glass with a slanting tip."""
    rs=random.Random(seed); n=6; R=[(r*math.cos(i*math.pi/3+.2)*rs.uniform(.75,1.15),r*math.sin(i*math.pi/3+.2)*rs.uniform(.75,1.15)*flat) for i in range(n)]
    v=[(x*.8,y*.8,-h*.12) for x,y in R]+[(x*1.12,y*1.12,h*.30) for x,y in R]+[(x*.86,y*.86,h*(.70+.13*math.cos(i*math.pi/3+seed))) for i,(x,y) in enumerate(R)]+[(r*.25*rs.uniform(-1,1),0,h)]
    f=[(k*n+i,k*n+(i+1)%n,(k+1)*n+(i+1)%n,(k+1)*n+i) for k in (0,1) for i in range(n)]+[(2*n+i,2*n+(i+1)%n,3*n) for i in range(n)]
    return mesh(v,f,m,False,loc,(rs.uniform(-tilt,tilt),rs.uniform(-tilt,tilt),rs.uniform(0,3.14) if az is None else az))
def clear_water(z=0,c=(.012,.05,.055),b=.05,sc=.7,clear=1.):
    m=mat(c,.02,0,trans=clear,ior=1.33); nt,p,N,L=nodes(m); return m
def rings_water(cx,cy,m,z=0,amp=.030,wl=1.35,x=(-90,90),y=(-8,60),n=(900,700),hole=0):
    """Still water with rings spreading from one place."""
    X,Y=np.meshgrid(np.linspace(*x,n[0]),np.linspace(*y,n[1])); d=np.hypot(X-cx,Y-cy); Z=z+amp*np.sin(d*2*math.pi/wl)*np.exp(-d*.075)*np.clip((d-hole)/1.5,0,1)+.006*(vnoise(X*1.6,Y*1.1,3)-.5)
    v=np.stack([X,Y,Z],-1).reshape(-1,3); i=np.arange(n[0]*n[1]).reshape(n[1],n[0]); return mesh(v,np.stack([i[:-1,:-1],i[:-1,1:],i[1:,1:],i[1:,:-1]],-1).reshape(-1,4),m,True)
def curtain(x0,x1,y,zb,ht,cl,ch,seed,k=1.2,folds=5.,n=1400,rows=26):
    """A curtain of northern light: rays of different heights, soft at the foot and gone at the top."""
    u=np.linspace(0,1,n); X=x0+(x1-x0)*u+6*np.sin(u*folds*6.28+seed); Y=y+16*np.sin(u*folds*5.1+seed*2)+5*np.sin(u*folds*13+seed); Z0=zb+7*np.sin(u*7.3+seed)+3*np.sin(u*17+seed*3)
    o=np.zeros(n); ray=.55*vnoise(u*120,u*0+seed,1)+.45*vnoise(u*330,u*0+seed,2); big=vnoise(u*9,u*0+seed,5); H=ht*(.55+.75*vnoise(u*46,u*0+seed,4)); w=np.arange(rows)/(rows-1.)
    v=[];col=[]
    for r in range(rows):
        t=w[r]; a=(min(1,t/.16)**1.4)*(1-t)**1.7*(.18+1.5*ray**1.8)*(.15+1.25*np.clip(big*1.5-.25,0,1)); v.append(np.stack([X+t*3,Y,Z0+H*t],-1)); c=np.array(cl)*(1-t)**.8+np.array(ch)*t**.8; col.append(np.concatenate([np.tile(c,(n,1)),(np.clip(a,0,1)*k*np.clip(np.minimum(u,1-u)/.10,0,1)**1.5)[:,None]],-1))
    v=np.concatenate(v); col=np.concatenate(col).astype(np.float32); i=np.arange(n*rows).reshape(rows,n); f=np.stack([i[:-1,:-1],i[:-1,1:],i[1:,1:],i[1:,:-1]],-1).reshape(-1,4)
    m=bpy.data.materials.new('au'); m.use_nodes=True; nt=m.node_tree; nt.nodes.clear(); N=nt.nodes.new; L=nt.links.new; O=N('ShaderNodeOutputMaterial'); ad=N('ShaderNodeAddShader'); tr=N('ShaderNodeBsdfTransparent'); e=N('ShaderNodeEmission'); at=N('ShaderNodeVertexColor'); at.layer_name='c'; L(at.outputs[0],e.inputs[0]); L(at.outputs[1],e.inputs[1]); L(tr.outputs[0],ad.inputs[0]); L(e.outputs[0],ad.inputs[1]); L(ad.outputs[0],O.inputs[0])
    ob=mesh(v,f,m,True); ca=ob.data.color_attributes.new('c','FLOAT_COLOR','POINT'); ca.data.foreach_set('color',col.ravel()); return ob
def pebbles(items,m,seed=0):
    """Many small stones as one object."""
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=2,radius=1); o=bpy.context.object; V=np.array([tuple(q.co) for q in o.data.vertices]); F=np.array([tuple(p.vertices) for p in o.data.polygons]); bpy.data.objects.remove(o); R=np.random.RandomState(seed); v=[];f=[]
    for k,(p,r) in enumerate(items):
        d=R.normal(size=(6,3)); d/=np.linalg.norm(d,axis=1)[:,None]; q=V.copy(); c=R.uniform(.55,.95,6)
        for j in range(6): h=q@d[j]; q=q-np.clip(h-c[j],0,9)[:,None]*d[j]
        v.append(q*r*(1,1,.75)+np.array(p)); f.append(F+k*len(V))
    return mesh(np.concatenate(v),np.concatenate(f),m)
def slab(rs,loc,size,m,rot=0,j=.03,bevel=.05): return box((loc[0]+rs.uniform(-j,j),loc[1]+rs.uniform(-j,j),loc[2]),(size[0]*rs.uniform(1-j,1+j),size[1]*rs.uniform(1-j,1+j),size[2]),m,(rs.uniform(-j,j)*.4,rs.uniform(-j,j)*.4,rot+rs.uniform(-j,j)),bevel)
def halo(p,r,c,e,le,ls=1.): ball(p,r,emis(c,e)); light((p[0],p[1]-r*1.5,p[2]),c,le,ls)
@scene(2)
def well():
    sky((.006,.009,.026),(.06,.05,.10),1.2,(.35,.2,.5),.55); rs=random.Random(3); c=(.55,12.6); st=mat((.15,.135,.13),.88,bump=1,bscale=2.4); pv=mat((.10,.09,.09),.9,bump=1,bscale=2.); terrain(lambda X,Y:(fbm(X*.12,Y*.12,6,1)-.42)*1.5*(1-np.exp(-(((X-c[0])**2+(Y-c[1])**2)/30)**2))*(1-.8*np.exp(-((X+.6)/1.6)**2)*(Y<12))-.06,mat((.10,.09,.095),.97,bump=.9,bscale=4)); em=emis((1,.42,.10),9)
    # flagstones round the well, with embers alight in the joints
    dirt=mat((.05,.042,.045),1,bump=1,bscale=3); cyl((c[0],c[1],-.02),4.45,.12,emis((1,.27,.045),1.5),n=64)
    for ring,(r0,r1,n) in enumerate(((1.75,2.55,13),(2.62,3.45,18),(3.52,4.45,23))):
        for k in range(n):
            a0=2*math.pi*(k+ring*.4)/n; a1=a0+2*math.pi/n*(.965-.01*ring); P=[(r*math.cos(a),r*math.sin(a)) for r,a in ((r0,a0),(r1,a0),(r1,(a0+a1)/2),(r1,a1),(r0,a1),(r0,(a0+a1)/2))]; h=.10+rs.uniform(-.03,.04); t=(rs.uniform(-.02,.02),rs.uniform(-.02,.02))
            gone=ring==2 and rs.random()<.22
            if gone: h=.055; t=(0,0)   # a stone long gone: only earth is left
            v=[(x+c[0],y+c[1],-.3) for x,y in P]+[(x+c[0],y+c[1],h+x*t[0]+y*t[1]) for x,y in P]; o=mesh(v,[tuple(range(6,12))]+[(i,(i+1)%6,6+(i+1)%6,6+i) for i in range(6)],dirt if gone else pv); b=o.modifiers.new('b','BEVEL'); b.width=.035; b.segments=2
    # the wall: rough courses, and glowing marks cut into the second one
    for row in range(5):
        n=15; R=1.52+(.12 if row==4 else 0)-(.02*row if row<4 else 0); hh=.30 if row<4 else .20; z=.16+row*.31-(0 if row<4 else .05)
        for k in range(n):
            a=2*math.pi*(k+row*.5)/n; L=2*math.pi*R/n; slab(rs,(c[0]+R*math.cos(a),c[1]+R*math.sin(a),z+.09),(.44 if row<4 else .66,L*.985,hh),st,a,.035,.055)
            if row==2 and k%2==0 and math.sin(a)<.2:
                q=lambda u,v:(c[0]+(R+.245)*math.cos(a)-u*math.sin(a),c[1]+(R+.245)*math.sin(a)+u*math.cos(a),z+.09+v); s=.08; tubes([(q(0,-s),q(0,s),.013,.013),(q(-s*.7,.02),q(s*.7,.02),.011,.011),(q(-s*.5,-.05),q(0,-s),.011,.011),(q(s*.5,-.05),q(0,-s),.011,.011)],em)
    # two worn posts and a beam, and a chain going down
    for s in (-1,1):
        for k in range(6): slab(rs,(c[0]+s*2.0,c[1],.35+k*.56),(.46-.02*k,.46-.02*k,.54),st,0,.03,.05)
        slab(rs,(c[0]+s*2.0,c[1],3.66),(.72,.62,.20),st,0,.02,.05)
    wd=mat((.085,.055,.035),.85,bump=.9,bscale=6); box((c[0],c[1],3.92),(5.3,.34,.36),wd,(0,.012,0),.05); cyl((c[0],c[1],3.55),.17,3.3,wd,(0,math.pi/2,0)); ir=mat((.05,.05,.055),.45,.9)
    for k in range(17): torus((c[0]+.1,c[1],3.3-k*.115),.055,.016,ir,(math.pi/2,0,(k%2)*math.pi/2))
    tubes([((c[0]+2.0,c[1]-.30,2.75),(c[0]+2.0,c[1]-.62,2.75),.02,.02)],ir); 
    spot((c[0],c[1],-.6),(c[0],c[1],8),(1,.46,.14),9000,.62,.35); light((c[0],c[1],.9),(1,.42,.12),420,.5); cyl((c[0],c[1],.1),1.25,.05,emis((1,.36,.08),2.6),n=48)
    for k in range(70): t=rs.random(); a=rs.uniform(0,6.28); r=(.15+1.25*t)*rs.random()**.5; ball((c[0]+r*math.cos(a),c[1]+r*math.sin(a),1.4+t*6.2),rs.uniform(.012,.035),emis(WARM,16),8)
    for k in range(16): x=rs.uniform(-11,12); y=rs.uniform(9,30); (rock((x,y,.05),rs.uniform(.2,.75),pv,k) if math.hypot(x-c[0],y-c[1])>5 else None)
    ridge(92,20,mat((.05,.05,.08),1),8); light((-6,30,9),(.55,.5,1),3800,3); light((-5,3,6),(.62,.68,1),2600,1.6); light((1.2,9.6,.7),(1,.45,.14),70,.3); wanderer((-2.0,9.9,.08),-.32,e=70); fog(.0165,(.75,.65,.92),13); cam((-.85,1.2,3.0),(.10,12.6,2.25),27)
@scene(7)
def saltgate():
    sky((.03,.045,.11),(.42,.25,.25),.7,(.45,.33,.55),.45,(1,.62,.42),(.0,1,.055),26,1.1); rs=random.Random(8); sa=mat(SALT,.55,bump=.7,bscale=3); sb=mat((.72,.70,.74),.35,bump=.4,bscale=6); dk=mat((.040,.032,.034),.95,bump=.9,bscale=4); bark=mat((.020,.016,.018),.95,bump=1,bscale=5)
    edge=lambda X:14.6+vnoise(X*.45,X*0,2)*1.1; terrain(lambda X,Y:(fbm(X*.15,Y*.15,6,3)-.5)*.8*(1-np.exp(-(X/2.2)**2)),dk,(-40,40),(-10,17))
    terrain(lambda X,Y:np.where(Y>edge(X),(fbm(X*.10,Y*.10,6,4)-.5)*.7*(1-np.exp(-(X/2.4)**2))+.10+.05*fbm(X*2,Y*2,3,1),-1.5),sa,(-70,70),(13.5,150),(420,420))
    for s in (-1,1):
        # a pylon built of courses of salt block, leaning inwards a little, crowned and still alight
        for k in range(13):
            z=.35+k*.66; w=1.75-.055*k; x=s*(3.55-.045*k); y=17.
            if k in (4,9): slab(rs,(x,y,z),(w+.34,w+.34,.40),sb,0,.015,.06); continue
            n=2 if k%2 else 1
            for q in range(n): slab(rs,(x+(q-.5*(n-1))*w/n,y,z),(w/n*.985,w,.655),sa,0,.022,.07)
        x=s*(3.55-.045*13); slab(rs,(x,17,9.10),(1.65,1.65,.42),sb,0,.01,.07); slab(rs,(x,17,9.42),(1.25,1.25,.28),sb,0,.01,.05)
        for a in range(4): t=a*math.pi/2+math.pi/4; tubes([((x+.42*math.cos(t),17+.42*math.sin(t),9.5),(x+.30*math.cos(t),17+.30*math.sin(t),10.5),.05,.035)],mat((.10,.07,.05),.5,.8))
        ball((x,17,9.98),.27,emis((1,.66,.34),9)); cyl((x,17,10.62),.44,.34,mat((.10,.07,.05),.5,.8),r2=.03,n=4); light((x-s*.1,16.1,10),(1,.68,.38),330,.3)
        # salt growing in cubes round its foot and up its side
        for k in range(120):
            a=rs.uniform(0,6.28); d=1.0+abs(rs.gauss(0,.65)); q=rs.uniform(.07,.30)*(1.35-.35*min(d,2)); box((s*3.55+d*math.cos(a),17+d*math.sin(a),q*.3+max(0,(1.5-d))*rs.uniform(0,1.3)),(q,q,q),sb,(rs.uniform(-.25,.25),rs.uniform(-.25,.25),rs.uniform(0,1.5)))
    for k in range(260): a=1 if k%2 else -1; x=a*rs.uniform(1.7,11); y=float(edge(np.array([x]))[0])+abs(rs.gauss(0,.9)); q=rs.uniform(.04,.20); box((x,y,.10+q*.2),(q,q,q),sb,(rs.uniform(-.3,.3),rs.uniform(-.3,.3),rs.uniform(0,1.5)))
    for k in range(18): s=-1 if k%2 else 1; tree((s*rs.uniform(5.0,13),rs.uniform(5,13.5),-.2),rs.uniform(9,14),bark,k+50,.62,5,rs.uniform(.22,.42),lean=-s*.06)
    for k in range(24): s=-1 if k%2 else 1; x=s*rs.uniform(1.9,8); y=rs.uniform(6,13.6); tubes([((x,y,-.1),(x+rs.uniform(-.2,.2),y+rs.uniform(-.2,.2),rs.uniform(.25,.8)),.018,.004) for _ in range(5)],bark)
    ridge(135,15,mat((.42,.36,.42),.95),5,170); halo((0,150,8.6),5.2,(1,.72,.46),5,0); light((0,42,5),(1,.62,.40),15000,2.5); sun((math.radians(-82),0,0),(1,.64,.44),1.6,.04); wanderer((.05,11.3,0),e=30); fog(.0085,(1,.82,.84),16); cam((.15,-.6,1.75),(0,18,4.7),25)
@scene(8)
def caravan():
    sky((.05,.075,.18),(.52,.37,.40),.55,(.5,.42,.7),.4,(1,.72,.52),(-.12,1,.06),22,1.); rs=random.Random(9); sa=mat(SALT,.62,bump=.7,bscale=3); sb=mat((.74,.72,.76),.35,bump=.4,bscale=6); wd=mat((.13,.095,.075),.92,bump=1,bscale=5); ir=mat((.07,.065,.07),.5,.8)
    cv=mat((.62,.53,.47),.95,bump=.5,bscale=3); nt,b,N,L=nodes(cv); tl=N('ShaderNodeBsdfTranslucent'); tl.inputs[0].default_value=(.85,.62,.46,1); mx=N('ShaderNodeMixShader'); mx.inputs[0].default_value=.62; out=next(n for n in nt.nodes if n.type=='OUTPUT_MATERIAL'); L(b.outputs[0],mx.inputs[1]); L(tl.outputs[0],mx.inputs[2]); L(mx.outputs[0],out.inputs[0])
    W=[(3.3,12.6,.86,0.,1),(-3.5,19.5,.98,.05,2),(1.6,30,1.05,-.03,3),(-3.6,41,1.15,.02,4),(.2,51,1.55,0,5),(-4.2,66,1.6,0,6)]
    def base(X,Y): return (fbm(X*.10,Y*.10,6,1)-.5)*1.1+.03*np.sin(Y*2.2+3*fbm(X*.3,Y*.3,3,2)*4)
    def H(X,Y):
        z=base(X,Y)
        for x,y,r,_,_ in W: z=z+.60*np.exp(-(((X-x-.7)/1.9)**2+((Y-y)/2.6)**2))*(.5+fbm(X*.7,Y*.7,4,7))
        p=np.exp(-((X+.9-.02*(Y-10))/1.25)**2)*(Y<24); return z*(1-.8*p)
    terrain(H,sa,(-70,70),(-10,150),(520,420)); at=lambda x,y: float(H(np.array([float(x)]),np.array([float(y)]))[0])
    def wagon(x,y,r,tip,sd):
        q=random.Random(sd); z0=at(x,y)-.42; ca,sn=math.cos(r),math.sin(r); g=lambda u,v,z:(x+u*ca-v*sn,y+u*sn+v*ca,z0+z+u*tip+v*.03); near=sd<4
        for k in range(5): box(g(0,-.72+k*.36,1.15),(3.7,.345,.10),wd,(0,-tip,r),.015)
        for v in (-.95,.95):
            for k in range(3): box(g(0,v+.05*k*(1 if v>0 else -1),1.34+k*.25),(3.75,.06,.235),wd,(.12*(1 if v>0 else -1),-tip,r),.012)
            for u in (-1.75,-.6,.6,1.75): box(g(u,v*1.09,1.58),(.09,.07,.86),wd,(.12*(1 if v>0 else -1),-tip,r),.01)
        for u in (-1.86,1.86): box(g(u,0,1.55),(.07,1.95,.66),wd,(0,-tip,r),.012)
        n=30; m=41; vv=[];ff=[]   # canvas sagging between its hoops
        for i in range(m):
            t=i/(m-1); sag=.085*abs(math.sin(t*math.pi*5)); fl=.10*(abs(2*t-1)**6)
            for j in range(n+1): a=math.pi*j/n; R=1.10-sag+fl; vv.append(g(-1.95+3.9*t,R*math.cos(a)*1.0,1.78+(R*1.28)*math.sin(a)-.02*math.sin(j*1.9+i)))
        for i in range(m-1):
            for j in range(n):
                if sd==2 and 24<=i<31 and 6<j<15+(i%3): continue   # one torn cover
                ff.append((i*(n+1)+j,i*(n+1)+j+1,(i+1)*(n+1)+j+1,(i+1)*(n+1)+j))
        o=mesh(vv,ff,cv,True); hoop=[]
        for i in range(6):
            t=-1.95+3.9*i/5; A_=[g(t,1.11*math.cos(math.pi*j/18),1.78+1.42*math.sin(math.pi*j/18)) for j in range(19)]; hoop+=[(A_[j],A_[j+1],.032,.032) for j in range(18)]
        tubes(hoop,wd)
        for u,R in ((-1.22,.78),(1.28,.62)):
            tubes([(g(u,-1.25,R),g(u,1.25,R),.06,.06)],wd)
            for v in (-1.2,1.2):
                p=g(u,v,R); torus(p,R,.062,wd,(math.pi/2,0,r)); torus(p,R+.055,.022,ir,(math.pi/2,0,r)); ball(p,.13,wd,14); tubes([(p,(p[0]+R*math.cos(a)*ca,p[1]+R*math.cos(a)*sn,p[2]+R*math.sin(a)),.042,.03) for a in [k*math.pi/6+q.random() for k in range(12)]],wd)
        tubes([(g(1.8,0,.95),g(4.6,.05,.42),.065,.05),(g(4.1,-.8,.50),g(4.1,.9,.55),.045,.045)],wd)
        if near:
            for k in range(16): u=q.uniform(-1.8,1.8); v=q.choice((-1.12,1.12)); tubes([(g(u,v,1.26),g(u,v,1.26-q.uniform(.12,.5)),.028,.002)],sb,6)   # salt hanging from the boards
            for k in range(3): p=g(-1.3+k*.9,1.52,.42); cyl(p,.24,.62,wd,n=16)
            tubes([(g(-1.9,-1.05,2.3),g(-2.35,-1.05,2.3),.02,.02)],ir); p=g(-2.32,-1.05,2.02); box(p,(.17,.17,.26),emis((1,.66,.32),1.6 if sd==1 else .2),(0,0,r),.02); cyl((p[0],p[1],p[2]+.2),.15,.12,ir,r2=.02,n=4)
        for k in range(60 if near else 18):
            u=q.uniform(-2.3,2.3); v=q.uniform(-1.7,1.7); p=g(u,v,0); e=q.uniform(.06,.26); box((p[0],p[1],at(p[0],p[1])+e*.2),(e,e,e),sb,(q.uniform(-.3,.3),q.uniform(-.3,.3),q.uniform(0,1.5)))
    for w in W: wagon(*w)
    ridge(140,14,mat((.44,.38,.46),.95),15,170); halo((-11,150,11),4.6,(1,.76,.54),5,0); light((-3,60,6),(1,.66,.46),26000,3); light((-1,24,3.5),(1,.68,.48),900,1.2); sun((math.radians(-78),0,math.radians(4)),(1,.70,.52),2.4,.03); wanderer((-1.15,9.3,at(-1.15,9.3)-.04),0,e=22); fog(.0095,(1,.86,.88),14); cam((-.9,-.5,2.0),(.15,17,2.35),25)
@scene(10)
def glassfoot():
    MOON[1]=0; sky((.006,.013,.046),(.08,.17,.33),1.25,(.2,.42,.9),.7,(.62,.86,1),(.02,1,.36),46,1.1); rs=random.Random(11); dk=mat((.018,.026,.046),.22,.1,bump=.9,bscale=2.4); pc=lambda y: .9*np.sin((y-9)*.13)
    f=lambda X,Y:(fbm(X*.12,Y*.12,6,5)-.5)*1.5*(1-np.exp(-((X-pc(Y))/1.6)**2))+np.clip(Y-11,0,99)*.17+.0048*np.clip(Y-11,0,60)**2+.05*np.clip(np.abs(X-pc(Y))-2,0,9)+np.clip((Y-36)/30,0,1)*(9*fbm(X*.055,Y*.03,6,4,True)-3.5)
    terrain(f,dk,(-95,95),(-10,72),(620,400),smooth=False); hz=lambda x,y: float(f(np.array([x]),np.array([y]))[0]); dark=(.16,.32,.52)
    g=[ice(dark,(.08,.32,1.),q,.85,h,.02,.93) for q,h in ((.20,1.4),(.42,1.8),(.75,1.5))]; gb=ice((.20,.38,.6),(.06,.28,.95),.20,.55,8,.02,.93)
    # a field of knives: hundreds of thin splinters, in tufts, leaning away from the path
    n=0
    while n<950:
        y0=6.2+46*rs.random()**1.35; s=-1 if rs.random()<.5 else 1; x0=float(pc(y0))+s*(1.45+rs.random()**1.35*(4.5+y0*.55))
        for _ in range(rs.randint(2,5)):
            n+=1; x=x0+rs.gauss(0,.30); y=y0+rs.gauss(0,.30); d=abs(x-float(pc(y))); h=rs.uniform(.30,1.0)*(1+.13*d)*(1+(rs.random()**6)*2.6); o=blade((x,y,hz(x,y)-.05),h,.030+.050*h,rs.choice(g),n,.0,.34); o.rotation_euler=(rs.uniform(-.25,.25),s*rs.uniform(.0,.50),rs.uniform(0,3.1))
    for x,y,h,r,q in ((-7.6,13.5,9.2,.40,.12),(-6.2,15,5.4,.28,-.14),(-9.6,16,7.0,.36,.26),(8.2,13.0,8.2,.36,-.16),(9.9,15,10.4,.46,.08),(6.9,15.6,4.6,.25,.20),(-14,27,13,.7,.1),(15,30,15,.8,-.1),(-4.3,8.6,2.0,.15,-.3),(4.7,8.0,2.3,.17,.3)): blade((x,y,hz(x,y)-.4),h,r,gb,int(h*9),.0,.4).rotation_euler=(.05,q,rs.uniform(0,3))
    for k in range(70): x=rs.uniform(-62,62); y=rs.uniform(52,69); blade((x,y,hz(x,y)-.5),rs.uniform(1.5,6)*(1+(rs.random()**4)*2.2),rs.uniform(.16,.42),gb,k+400,.34)
    # light caught on the points, and a little light deep in the ice
    for k in range(150): y=6.5+40*rs.random()**1.3; x=float(pc(y))+rs.choice((-1,1))*rs.uniform(1.7,4.5+y*.5); ball((x,y,hz(x,y)+rs.uniform(.15,1.2)),rs.uniform(.008,.020)*(1+y*.05),emis((.80,.93,1),rs.uniform(8,26)),8)
    for k in range(8): y=rs.uniform(9,30); x=float(pc(y))+rs.choice((-1,1))*rs.uniform(2.2,4.5); light((x,y,hz(x,y)+.5),(.28,.60,1),150,1.)
    halo((1.6,96,43),2.3,(.82,.93,1),16,0); light((1.4,84,44),(.60,.84,1),90000,3); light((-7,2,8),(.4,.6,1),420,2); wanderer((-.30,9.6,hz(-.30,9.6)),e=60); fog(.0105,(.50,.75,1),30); cam((.1,-.9,1.7),(.25,17,4.6),25)
@scene(11)
def shard():
    sky((.009,.013,.055),(.09,.13,.30),1.2,(.38,.35,.95),.65,(.6,.75,1),(0,1,.34),30,.8); rs=random.Random(12); c=(0,21.); w=mat((.006,.012,.030),.035,0); rings_water(*c,w,0,.040,1.5,hole=1.8); dk=mat((.035,.045,.085),.4,.1,bump=1,bscale=1.6)
    big=ice((.55,.75,1),(.20,.46,1),1.5,1.7,13,.03,.8); g=ice(h=3); 
    blade((0,21,-.8),15.2,1.75,big,3,.02,.85,.25); blade((-1.35,21.3,-.6),9.2,.95,big,4,.0,.9,.9).rotation_euler=(0,-.10,.9); blade((1.45,21.2,-.6),7.4,.85,big,5,.0,.9,.3).rotation_euler=(.02,.13,.3); blade((.35,19.9,-.6),4.4,.62,big,6,0,.9,.4).rotation_euler=(.16,.05,.4)
    for k in range(46): a=rs.uniform(0,6.28); d=2.0+rs.random()**2*2.6; blade((c[0]+d*math.cos(a),c[1]+d*math.sin(a)*.8,-.2),rs.uniform(.5,2.3)*(1.5-.2*d),rs.uniform(.12,.30),g,k+5,.5)
    for k in range(30): a=rs.uniform(0,6.28); d=rs.uniform(1.2,4.2); rock((c[0]+d*math.cos(a),c[1]+d*math.sin(a)*.8,-.10),rs.uniform(.25,.6),dk,k)
    for k in range(9): slab(rs,(math.sin(k*1.7)*.28-.02,7.4+k*1.16,.02),(1.15,.86,.22),dk,rs.uniform(-.2,.2),.05,.07)   # stepping stones
    for k in range(34):
        s=-1 if k%2 else 1; y=rs.uniform(15,46); x=s*rs.uniform(7+.1*y,14+y*.55); blade((x,y,-.3),rs.uniform(1.2,5.4),rs.uniform(.16,.5),g,k+90,.4); rock((x,y,-.15),rs.uniform(.4,1.2),dk,k+9)
    light((0,18.2,2.2),(.35,.62,1),520,.6); light((0,30,9),(.5,.70,1),9500,2.); halo((0,120,38),2.0,(.82,.90,1),8,0); ridge(105,24,mat((.05,.07,.13),1),5)
    for k in range(70): a=rs.uniform(0,6.28); r=rs.uniform(1.6,4.8); ball((r*math.cos(a),21+r*math.sin(a),rs.uniform(.4,13)),rs.uniform(.010,.028),emis((.7,.88,1),10),8)
    wanderer((-.02,11.0,.12),0,e=40); fog(.0115,(.5,.66,1),22); cam((.35,-1.4,1.9),(0,20,5.5),24)
@scene(12)
def kiln():
    sky((.010,.013,.042),(.10,.085,.17),1.15,(.36,.3,.72),.55,(.5,.6,1),(-.5,1,.12),18,.35); rs=random.Random(13); c=(1.75,15.6); mo=mat((.10,.055,.035),.95,bump=.8,bscale=6); pv=mat((.085,.08,.095),.8,bump=1,bscale=2); ground(mat((.055,.056,.080),.75,bump=.9,bscale=3),.7)
    B=[mat((q*.34,q*.165,q*.105),.88,bump=.9,bscale=7) for q in (.75,1.,1.25)]; R=2.45; ball((*c,0),R-.13,mo,40); door=lambda x,z: (abs(x+.0)<.98 and z<1.05) or math.hypot(x,z-1.05)<.98
    # a dome of real bricks, course on course
    for row in range(17):
        p=row*math.pi/2/17.5; z=R*math.sin(p); r=R*math.cos(p); n=max(5,int(2*math.pi*r/.46)); L=2*math.pi*r/n
        for k in range(n):
            a=2*math.pi*(k+row*.5)/n; x,y=r*math.cos(a),r*math.sin(a)
            if y<0 and door(x+.45,z): continue
            if math.hypot(x-.5,y-.5)<.50: continue
            box((c[0]+x,c[1]+y,z+.08),(.27,L*.93,.205),rs.choice(B),(rs.uniform(-.02,.02),-p+rs.uniform(-.03,.03),a),.022)
    dx=c[0]-.45; fy=c[1]-R-.02
    for k in range(13): a=math.pi*k/12; box((dx+1.12*math.cos(a),fy+.15,1.05+1.12*math.sin(a)),(.42,.62,.27),rs.choice(B),(0,-a,0),.03)
    for s in (-1,1):
        for k in range(4): box((dx+s*1.12,fy+.15,.15+k*.25),(.44,.62,.235),rs.choice(B),(0,0,rs.uniform(-.03,.03)),.03)
    box((dx,fy-.12,.02),(2.9,1.1,.22),pv,(0,0,0),.05)
    # the fire: coals, flames and the glowing inside
    cyl((dx,fy+.95,1.0),1.0,.1,emis((1,.22,.03),2.0),(math.pi/2,0,0)); em=[emis((1,.25,.04),6),emis((1,.48,.12),11),mat((.02,.012,.01),1)]
    for k in range(60): rock((dx+rs.uniform(-.85,.85),fy+rs.uniform(.0,.75),.2+rs.uniform(0,.22)),rs.uniform(.07,.17),em[rs.choice((0,0,1,2))],k)
    for x,s in ((-.38,.60),(.05,.80),(.42,.52)): flame((dx+x,fy+.5,.28),s)
    light((dx,fy-.75,.95),(1,.44,.13),760,.4); light((-1.5,6.5,4.5),(.6,.66,1),420,1.5); light((dx,fy+.35,1.3),(1,.40,.10),200,.3)
    # chimney with a hot mouth, smoke-light and sparks
    q=(c[0]+.5,c[1]+.5)
    for row in range(10):
        w=.92-.028*row; z=2.35+row*.235
        for s in range(4): a=s*math.pi/2; o=(.5*w-.10); box((q[0]+o*math.cos(a)*(1),q[1]+o*math.sin(a),z),(.21,w*.98 if (row+s)%2 else w*.76,.215),rs.choice(B),(0,0,a),.02)
    box((q[0],q[1],4.72),(1.05,1.05,.16),pv,(0,0,0),.03); box((q[0],q[1],4.80),(.5,.5,.06),emis((1,.35,.08),6)); light((q[0],q[1],5.3),(1,.42,.12),240,.35)
    for k in range(80): t=rs.random()**.8; ball((q[0]+.25*math.sin(t*7+k)+t*rs.uniform(-.5,1.1),q[1]+rs.uniform(-.3,.3),4.9+t*5.4),rs.uniform(.012,.032),emis(WARM,16),8)
    # an old smith, sitting; across the fire an empty stool
    wd=mat((.13,.080,.048),.88,bump=.8,bscale=8); ir=mat((.07,.07,.08),.38,.95)
    def stool(x,y): cyl((x,y,.46),.34,.09,wd,n=24); [tubes([((x+.2*math.cos(a),y+.2*math.sin(a),.44),(x+.30*math.cos(a),y+.30*math.sin(a),0),.035,.03)],wd) for a in (.5,2.6,4.7)]
    stool(-1.02,12.25); kit_w((3.55,12.55,.14),.62,.80); stool(3.55,12.62)
    cyl((4.75,13.9,.40),.36,.80,wd); box((4.75,13.9,.90),(.52,.34,.20),ir,(0,0,.2),.05); box((4.75,13.9,1.07),(1.05,.36,.18),ir,(0,0,.2),.05); tubes([((4.50,13.8,1.20),(5.05,13.62,1.24),.03,.03)],wd); box((4.48,13.8,1.22),(.15,.30,.15),ir,(0,0,.2),.02)
    # finished glass on a rack, still holding the light
    for x in (-2.9,-1.35): tubes([((x-1.6,15.8,0),(x-1.6,15.8,2.25),.05,.045)],wd)
    tubes([((-4.65,15.8,2.2),(-2.8,15.8,2.2),.04,.04)],wd)
    for k,(cc) in enumerate(((1,.55,.22),(.45,.75,1),(.65,.45,1),(1,.62,.30))): x=-4.45+k*.46; z=1.62-.12*(k%2); tubes([((x,15.8,2.18),(x,15.8,z+.18),.008,.008)],ir); ball((x,15.8,z),.15,mat(cc,.04,0,cc,.9,.6),20)
    g=ice((.16,.32,.52),(.06,.26,.9),.24,.45,3.5,.02,.93)
    for k in range(70):
        x=rs.uniform(-18,18); y=rs.uniform(17,38)
        if abs(x-1)<4.5 and y<22: continue
        blade((x,y,-.3),rs.uniform(1.0,5.2)*(1+.02*y),rs.uniform(.10,.30),g,k,.32)
    light((-8,24,3),(.35,.55,1),1100,.8); light((10,25,3),(.35,.55,1),1100,.8); light((0,40,8),(.45,.55,1),6500,2.5); ridge(95,18,mat((.05,.05,.085),1),6); wanderer((-1.95,11.7,0),-.55,e=26); fog(.0125,(.72,.68,1),14); cam((-.35,3.1,1.95),(.70,15,2.25),26)
def kit_w(p,face,s):
    # the wanderer's cloak on somebody seated: shorter, wider and bent towards the fire
    n0=set(bpy.data.objects); wanderer((0,0,0),0,1.,staff=False)
    for o in list(bpy.data.objects):
        if o in n0: continue
        if len(o.data.vertices)<60 or 'Cylinder' in o.name or 'Cone' in o.name: bpy.data.objects.remove(o); continue
        for v in o.data.vertices: z=v.co.z; q=max(0,z-.45); v.co.z=z*.80; v.co.y+=q*q*.13; v.co.x*=1.10-.10*min(1,z); v.co.y*=1.12
        o.location=p; o.rotation_euler=(0,0,face); o.scale=(s*1.05,)*3
@scene(13)
def overlook():
    sky((.007,.015,.050),(.11,.22,.36),1.15,(.2,.42,.75),.6,(.65,.88,1),(.06,1,.17),50,1.0); rs=random.Random(9); dk=mat((.045,.060,.095),.45,.0,bump=1,bscale=1.4)
    edge=lambda X:12.7+1.1*np.sin(X*.42+.6)+1.3*vnoise(X*.7,X*0,3)-.012*X*X*.6
    def L_(X,Y): e=edge(X); st=np.round((fbm(X*.22,Y*.22,5,2)-.45)*1.6/.15)*.15; return np.where(Y<e,st*(1-.75*np.exp(-(X/1.8)**2))+fbm(X*2,Y*2,3,8)*.05,-24)
    terrain(L_,dk,(-26,26),(-8,20),(420,360),False); g=ice((.16,.32,.52),(.06,.26,.9),.20,.5,2.,.02,.93); gb=ice((.20,.38,.6),(.06,.28,.95),.16,.55,7,.02,.93)
    # the water below, with a road of light on it
    w=mat((.004,.010,.020),.16,0,bump=.5,bscale=.22); box((0,190,-20),(900,440,.1),w); halo((9,300,58),6.,(.86,.94,1),11,0); s=bpy.context.scene
    light((8,240,46),(.70,.88,1),2600000,.95)
    sp=mat((.018,.026,.042),.9); sd=[(-34,95,30,3.0,1),(-26,112,40,3.4,1),(-46,120,34,3.2,0),(-14,135,26,2.6,1),(2,150,33,3.0,0),(33,92,27,2.8,1),(44,108,41,3.6,0),(54,128,30,3.,1),(24,140,23,2.3,0),(-62,140,38,3.4,1),(70,150,36,3.2,1),(-4,178,30,2.6,0),(16,118,18,2.0,1)]
    for x,y,h,r,l in sd:
        spire(x,y,h,r,sp,False,-21,1.5); 
        for k in range(3): cyl((x+r*1.15*math.cos(k*2.1+.5),y+r*1.15*math.sin(k*2.1+.5),-21+h*.36),r*.34,h*.72,sp,n=8); cyl((x+r*1.15*math.cos(k*2.1+.5),y+r*1.15*math.sin(k*2.1+.5),-21+h*.72+r*.6),r*.38,r*1.2,sp,r2=.01,n=8)
        if l: [box((x+q*r*.35,y-r*.97,-21+h*z),(r*.16,.2,r*.42),emis(GOLD,10)) for q,z in ((-1,.80),(1,.80),(0,.60))]; light((x,y-r*2,-21+h*.75),GOLD,900,.4)
    for a,b in ((0,1),(5,6),(3,4)): # broken bridges between towers
        x0,y0=sd[a][:2]; x1,y1=sd[b][:2]
        for k in range(1,9):
            if k in (4,5): continue
            t=k/9; cyl((x0+(x1-x0)*t,y0+(y1-y0)*t,-17.5),.45,5,sp,n=8); box((x0+(x1-x0)*t,y0+(y1-y0)*t,-14.8),(math.hypot(x1-x0,y1-y0)/9*1.02,1.7,.6),sp,(0,0,math.atan2(y1-y0,x1-x0)))
    hz=lambda x,y: max(-.4,float(L_(np.array([x]),np.array([y]))[0]))
    for k in range(230): s=1 if k%2 else -1; x=s*(2.7+rs.random()**1.3*9.5); y=rs.uniform(3.4,11.6); d=abs(x); blade((x,y,hz(x,y)-.12),rs.uniform(.30,1.0)*(1+.16*d),rs.uniform(.045,.10)*(1+.10*d),g,k,.42)
    for x,y,h,r,q in ((-7.0,9.6,7.0,.32,1),(-8.8,10.8,9.0,.42,2),(-4.9,10.,4.4,.42,3),(7.0,9.2,6.0,.30,4),(8.9,10.6,8.2,.40,5),(5.3,10.2,3.6,.38,6),(-9.4,8,6.5,.6,7),(9.9,8.6,6,.6,8)): blade((x,y,-.4),h,r,gb,q+60,.24)
    for x,y in ((-4.5,7),(4.8,6.6),(-6.5,9),(7,8.6)): light((x,y,.9),(.35,.65,1),110,1.)
    wanderer((.15,11.2,hz(.15,11.2)),0,e=60); fog(.0021,(.45,.70,1),22,(-14,330),260); cam((-.1,-1.4,3.3),(.35,20,1.75),25)
@scene(14)
def drownstair():
    sky((.004,.012,.022),(.03,.11,.13),1.05,(.1,.45,.48),.55,(.5,1,.95),(0,1,.16),22,.45); st=mat((.115,.145,.145),.62,bump=1,bscale=1.7); wt=mat((.10,.135,.135),.25,bump=1,bscale=1.7); gd=mat((.42,.30,.13),.35,.95,bump=.3,bscale=5); rs=random.Random(15)
    rings_water(.0,13.6,clear_water(0,(.35,.80,.80)),0,.022,1.1,(-70,70),(-6,140),(500,900),hole=2.8)
    # worn steps going down into the water and on, under it
    for k in range(-7,34):
        y=4.4+k*.82; z=1.55-k*.205; m=wt if z<.35 else st; W=5.6
        for q in range(4): slab(rs,((q-1.5)*W/4,y,z-.35),(W/4*.99,.93,.74),m,0,.010,.055)
    for s in (-1,1):
        for k in range(-3,12): slab(rs,(s*3.22,4.6+k*2.1,1.75-k*.525),(.62,2.05,1.1),st,0,.012,.06)      # the side walls
    # gates standing in the water, one behind the other
    for k in range(6):
        y=10.5+k*6.4; h=5.6; sc=1.; 
        for s in (-1,1):
            x=s*3.9; cyl((x,y,-3.5),.62,7,st,n=10,smooth=False); cyl((x,y,.35),.74,.32,st,n=10,smooth=False)
            for q in range(5): cyl((x,y,.9+q*.92),.46-.012*q,.91,st,n=10,smooth=False)
            cyl((x,y,5.55),.66,.34,st,n=10,smooth=False); cyl((x,y,5.33),.52,.12,gd,n=20)
            p=(x-s*1.02,y-.05,3.55); tubes([((x-s*.4,y,4.55),(x-s*1.02,y,4.65),.045,.03),((x-s*1.02,y,4.65),(p[0],p[1],p[2]+.3),.012,.012)],gd); ball(p,.19,emis((.40,1,.84),7)); cyl((p[0],p[1],p[2]+.24),.17,.13,gd,r2=.04,n=12); cyl((p[0],p[1],p[2]-.21),.05,.12,gd,r2=.12,n=12); light((p[0]-s*.1,p[1]-.4,p[2]),(.32,1,.84),150,.2)
        n=15
        for q in range(n):
            a=math.pi*(q+.5)/n
            if k==2 and q in (7,8,9): continue
            r=3.9; slab(rs,(r*math.cos(a),y,5.85+r*.86*math.sin(a)),(.74,.96,math.pi*r/n*1.02),st,0,.01,.05).rotation_euler=(0,-a,0)
        if k!=2: slab(rs,(0,y,5.85+3.9*.86+.12),(.62,1.12,1.0),st,0,0,.06)
    for k in range(9): light((0,9.5+k*2.3,-.25-.42*k),(.10,.95,.85),260,.4)
    for k in range(60): ball((rs.uniform(-2.6,2.6),rs.uniform(8,30),rs.uniform(-1.5,.0)),rs.uniform(.015,.04),emis((.35,1,.85),9),8)
    [spire(s*rs.uniform(12,58),rs.uniform(62,120),rs.uniform(14,34),rs.uniform(1.8,3.2),mat((.03,.05,.06),.9),k%2==0,-2,1.6) for k,s in enumerate([-1,1]*8)]
    halo((0,150,19),4.2,(.72,1,.95),7,0); light((0,58,11),(.35,.90,.88),26000,2.5); light((-5,3,8),(.4,.8,.85),700,2); wanderer((.1,8.15,.62),e=36); fog(.0105,(.45,.92,.92),16); cam((.45,-1.2,4.35),(0,17,2.5),24)
@scene(15)
def bellfall():
    sky((.005,.014,.030),(.05,.13,.17),1.15,(.15,.48,.58),.65,(.6,.95,1),(-.16,1,.36),30,.7); st=mat((.125,.150,.160),.72,bump=1,bscale=1.6); dk=mat((.07,.09,.10),.8,bump=1,bscale=1.6); br=mat((.62,.38,.14),.26,1.,bump=.35,bscale=3.5); ir=mat((.05,.055,.06),.5,.9); rs=random.Random(16); c=(1.2,23.)
    rings_water(*c,mat((.004,.012,.018),.04,0),0,.045,1.7,hole=5.4)
    for k,(r,h) in enumerate(((5.6,.34),(5.0,.68),(4.4,1.02))): cyl((*c,h-.6),r,1.2,st,n=8,smooth=False,rot=(0,0,math.pi/8))
    for k in range(13): slab(rs,(-1.75+.12*k,7.4+k*.98,.05),(2.5,.94,.55),st,.02*k,.03,.07)
    def bell(x,y,z,s,ch=.9,sd=0):
        prof=[(.02,1.04),(.20,1.03),(.33,.97),(.40,.84),(.44,.62),(.50,.38),(.60,.18),(.76,.04),(.80,-.03),(.75,-.04),(.66,.06),(.40,.55)]; n=40; v=[]; rt=(rs.uniform(-.13,.13),rs.uniform(-.17,.17),rs.uniform(0,6))
        for r,h in prof: v+=[(r*s*math.cos(2*math.pi*i/n),r*s*math.sin(2*math.pi*i/n),h*s*1.1) for i in range(n)]
        f=[(k*n+i,k*n+(i+1)%n,(k+1)*n+(i+1)%n,(k+1)*n+i) for k in range(len(prof)-1) for i in range(n) if not (i==3 and 4<=k<=10) and not (i==4 and 6<=k<=9)]   # every bell is cracked
        rt=(rt[0],rt[1],-math.pi/2-2*math.pi*3.6/n+rs.uniform(-.35,.35)); mesh(v,f,br,True,(x,y,z),rt); torus((x,y,z+.42*s),.505*s,.018*s,br); torus((x,y,z+.14*s),.66*s,.022*s,br); ball((x,y,z-.02*s),.13*s,ir,14); torus((x,y,z+1.22*s),.10*s,.03*s,br,(math.pi/2,0,0)); tubes([((x,y,z+1.28*s),(x,y,z+1.28*s+ch),.03,.03)],ir)
    z=1.0
    for fl in range(5):
        w=2.95-.36*fl; h=3.05-.24*fl; pw=.80-.07*fl
        for a in range(4):
            q=a*math.pi/2+math.pi/4; x=c[0]+w*math.sqrt(2)*math.cos(q); y=c[1]+w*math.sqrt(2)*math.sin(q)
            for k in range(5): slab(rs,(x,y,z+(k+.5)*(h+.9*w*.55)/5),(pw,pw,(h+.9*w*.55)/5*.99),st,0,.012,.05)
            cyl((x,y,z+h+w*.62+.95),.30-.03*fl,1.5,st,r2=.01,n=4,smooth=False,rot=(0,0,math.pi/4))
        for a in range(4):
            ang=a*math.pi/2; ux,uy=math.cos(ang),math.sin(ang); n=11; W=w-pw*.5   # a pointed arch in each side
            for k in range(n):
                t0=(k/n)*2-1; t1=((k+1)/n)*2-1; H=lambda t:h*.62+W*1.0*(1-abs(t)**1.8); a0,b0=(t0*W,H(t0)); a1,b1=(t1*W,H(t1)); L=math.hypot(a1-a0,b1-b0); u=(a0+a1)/2; box((c[0]+u*ux+w*uy,c[1]+u*uy-w*ux,z+(b0+b1)/2),(L*1.08,pw*.62,.30),st,(0,-math.atan2(b1-b0,a1-a0),ang),.03)
        top=z+h+w*.55; box((c[0],c[1],top+.10),(2*w+pw+.55,2*w+pw+.55,.26),st,(0,0,0),.05); box((c[0],c[1],top+.32),(2*w+pw+.15,2*w+pw+.15,.22),dk,(0,0,0),.04)
        Bs=(((-1.25,.86),(0,1.18),(1.25,.86)),((-1.0,.80),(1.0,.92)),((0,1.36),),((0,1.12),),((0,.86),))[fl]
        for bx,s in Bs: bell(c[0]+bx,c[1]-w*.30,top-.35-1.28*s-.42,s,.75)
        light((c[0],c[1]+.2,z+.9),GOLD,1250-130*fl,.3); light((c[0],c[1]-w-1.0,z+.5),(1,.72,.36),420,.25); z=top+.42
    cyl((c[0],c[1],z+2.6),1.75,5.2,dk,r2=.03,n=8,smooth=False); ball((c[0],c[1],z+5.4),.16,emis(GOLD,12)); light((c[0],c[1]-.6,z+5.4),GOLD,120,.2)
    for k in range(9):   # small bells on chains, from the ledges
        a=rs.uniform(-2.7,-.45); r=4.1-.0*k; s=rs.uniform(.20,.32); zz=4.0+k*.0; 
    for k,(x,zz) in enumerate(((-4.6,6.1),(-4.15,5.2),(4.6,6.0),(4.2,5.0),(-3.75,10.4),(3.75,10.2))): tubes([((c[0]+x*.72,c[1]-2.6+.2*k%1,zz+1.1),(c[0]+x,c[1]-2.6,zz+1.25),.05,.04)],ir); bell(c[0]+x,c[1]-2.6,zz,.42,.55)
    for s in (-1,1):
        for k in range(4): x=-1.75+.12*k*3+s*1.45; y=8.4+k*3.1; cyl((x,y,.55),.09,1.5,ir,n=8); ball((x,y,1.42),.11,emis(GOLD,9)); light((x,y-.2,1.5),GOLD,22,.15)
    [spire(s*rs.uniform(11,60),rs.uniform(62,125),rs.uniform(12,34),rs.uniform(1.8,3.2),mat((.03,.052,.066),.9),k%3==0,-2,1.6) for k,s in enumerate([-1,1]*8)]
    halo((-30,190,66),6.5,(.78,.97,1),7,0); light((-7,52,20),(.42,.88,1),30000,3); light((-9,4,10),(.45,.85,1),5200,2); wanderer((-1.35,11.3,.33),-.06,e=34); fog(.0088,(.5,.88,.96),20); cam((-1.1,-2.6,2.1),(.55,20,7.9),21.5)
@scene(21)
def aurora():
    sky((.006,.014,.045),(.06,.12,.17),1.3,(.18,.35,.55),.45); rs=random.Random(22); so=mat((.055,.040,.040),.95,bump=1,bscale=3); st=mat((.17,.145,.145),.85,bump=1,bscale=2); pk=mat((.055,.065,.10),1)
    # a mountainside cut into curving terraces
    cx=lambda Y:.6*np.sin(Y*.09)
    def raw(X,Y): return np.clip(Y-10.5+2.6*np.sin(X*.16+.8)+1.8*np.sin(X*.071-1.)-.034*np.abs(X-1)**1.5*np.clip((Y-12)/26,0,1.6),0,70)*.47+1.5*(fbm(X*.07,Y*.07,4,5)-.5)*np.clip((Y-10)/8,0,1)
    stp=1.45
    def H(X,Y): q=raw(X,Y)/stp; fl=np.floor(q); fr=q-fl; return (fl+np.clip((fr-.80)/.20,0,1)**1.2)*stp+.05*fbm(X*1.6,Y*1.6,3,3)+.10*np.exp(-((fr-.76)/.045)**2)
    terrain(H,so,(-46,46),(-8,62),(560,640),smooth=False); hz=lambda x,y: float(H(np.array([float(x)]),np.array([float(y)]))[0]); em=[emis((1,.20,.03),6),emis((1,.34,.07),11),emis((1,.55,.18),17),mat((.022,.014,.014),1)]; lf=[emis((1,.30,.06),3.2),emis((1,.50,.16),5.5)]
    n=0; P=[[],[],[],[]]; T=[[],[]]
    while n<1250:
        y=rs.uniform(9.5,50); x=rs.gauss(0,1)*(4+y*.42); q=float(raw(np.array([x]),np.array([y]))[0])/stp; fr=q-math.floor(q)
        if q<.05 or not .30<fr<.72 or abs(x-float(cx(y)))<1.25: continue
        n+=1; z=hz(x,y); s=rs.uniform(.06,.15)*(1+y*.022)
        if n%4: P[rs.choice((0,0,1,2,3))].append(((x,y,z+s*.3),s))
        else: T[n//4%2]+=[((x,y,z),(x+rs.uniform(-.2,.2)*(1+y*.02),y,z+rs.uniform(.18,.5)*(1+y*.02)),.012*(1+y*.03),.003) for _ in range(4)]     # plants grown from fire
    [pebbles(p,m_,k) for k,(p,m_) in enumerate(zip(P,em))]; [tubes(t,m_,4) for t,m_ in zip(T,lf)]
    for k in range(34): y=11.5+k*1.1; x=float(cx(y))+rs.choice((-1,1))*rs.uniform(1.8,3+y*.34); light((x,y,hz(x,y)+.8),(1,.38,.10),95+y*7,.35)
    z=hz(0,8.8)
    y=9.2
    while y<48:
        zz=hz(float(cx(y)),y+.35); slab(rs,(float(cx(y)),y,zz-.12),(2.0,.62,.42),st,0,.02,.04); y+=.52
    for k in range(9):
        y=11.+k*3.9
        for s in (-1,1): x=float(cx(y))+s*1.3; zz=hz(x,y); cyl((x,y,zz+.45),.13,1.1,st,n=8); ball((x,y,zz+1.12),.10*(1+k*.10),emis(GOLD,9))
    terrain(lambda X,Y:-4+(40-abs(0)*X)*np.exp(-((X-6)/34)**2)*np.clip(1-np.abs(Y-92)/34,0,1)**.8*(.62+.75*fbm(X*.035,Y*.05,7,9,True))+20*np.exp(-((X+52)/26)**2)*np.clip(1-np.abs(Y-92)/34,0,1)*(.5+fbm(X*.05,Y*.05,7,4,True)),pk,(-130,130),(58,126),(420,160),False)
    curtain(-170,130,175,44,92,(.08,1.,.42),(.40,.20,1.),1.,3.4,1.5); curtain(-120,180,215,74,104,(.08,.85,.62),(.85,.22,.90),4.,2.5,1.2); curtain(-70,200,150,50,66,(.16,1.,.36),(.15,.55,1.),7.5,2.0,1.)
    light((0,52,34),(.25,1,.72),16000,4); light((-5,3,8),(.40,.90,.85),2200,2); embers(rs,90,(-10,10),(10,34),(1,16),.034); light((.9,12.6,hz(.9,12.6)+2.0),(1,.60,.28),620,.5); light((.7,10.6,z+1.6),(1,.60,.28),260,.4); wanderer((.42,8.3,z),e=110); fog(.0060,(.72,.88,.95),20); cam((.35,-3.2,2.6),(.3,20,8.3),21.5)

if __name__=='__main__':
    import os
    os.makedirs('out',exist_ok=True); a=sys.argv[1:]; w,h,spp=[int(q) for q in a[0].split('x')]
    for i in a[1:]:
        t=time.time(); reset(); random.seed(int(i)); S[int(i)](); render(os.path.abspath(f'out/{int(i):02d}.png'),w,h,spp); print('DONE',i,round(time.time()-t,1),flush=True)
