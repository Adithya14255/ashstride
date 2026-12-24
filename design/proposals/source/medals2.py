import sys,os,time,math,random
from kit import *
import bpy
from medals import star,circ,ngon,bez,shieldp
def bsdf(m): return next(n for n in m.node_tree.nodes if n.type=='BSDF_PRINCIPLED')
def sharp(o,deg=28):
    me=o.data; me.polygons.foreach_set('use_smooth',[True]*len(me.polygons)); me.set_sharp_from_angle(angle=math.radians(deg)); return o
def metal(c,rough=.17,coat=0.):
    m=mat(c,rough,1); b=bsdf(m); b.inputs['Coat Weight'].default_value=coat; b.inputs['Coat Roughness'].default_value=.04
    # a breath of wear, so the reflections are not perfectly even
    nt=m.node_tree; N=nt.nodes.new; tc=N('ShaderNodeTexCoord'); n=N('ShaderNodeTexNoise'); n.inputs['Scale'].default_value=9; n.inputs['Detail'].default_value=6; r=N('ShaderNodeMapRange'); r.inputs[3].default_value=rough*.72; r.inputs[4].default_value=rough*1.35; nt.links.new(tc.outputs['Object'],n.inputs['Vector']); nt.links.new(n.outputs[0],r.inputs[0]); nt.links.new(r.outputs[0],b.inputs['Roughness']); return m
def opal(rough=.15,sat=.42,val=1.,turns=1.15):
    # white metal under a thin film: the colour follows the way each face is turned, as on a soap bubble or a beetle's wing
    m=mat((1,1,1),rough,1); nt=m.node_tree; b=bsdf(m); N=nt.nodes.new; L=nt.links.new; g=N('ShaderNodeNewGeometry'); v=N('ShaderNodeVectorMath'); v.operation='DOT_PRODUCT'; v.inputs[1].default_value=(.85,-.62,.35); L(g.outputs['Normal'],v.inputs[0]); w=N('ShaderNodeVectorMath'); w.operation='DOT_PRODUCT'; w.inputs[1].default_value=(.16,.24,.1); L(g.outputs['Position'],w.inputs[0])
    a=N('ShaderNodeMath'); a.operation='ADD'; L(v.outputs['Value'],a.inputs[0]); L(w.outputs['Value'],a.inputs[1]); s=N('ShaderNodeMath'); s.operation='MULTIPLY_ADD'; s.inputs[1].default_value=turns*.5; s.inputs[2].default_value=.62; L(a.outputs[0],s.inputs[0]); f=N('ShaderNodeMath'); f.operation='FRACT'; L(s.outputs[0],f.inputs[0]); h=N('ShaderNodeCombineColor'); h.mode='HSV'; L(f.outputs[0],h.inputs[0]); h.inputs[1].default_value=sat; h.inputs[2].default_value=val; L(h.outputs[0],b.inputs['Base Color']); return m
def enamel(c,k=1.25,met=.75):
    # coloured glass over engraved metal: the colour comes from below, the polish lies on the domed top
    m=mat(c,.30,met); b=bsdf(m); nt=m.node_tree; N=nt.nodes.new; b.inputs['Coat Weight'].default_value=1; b.inputs['Coat Roughness'].default_value=.025; b.inputs['Coat IOR'].default_value=1.85
    g=N('ShaderNodeNewGeometry'); s=N('ShaderNodeVectorMath'); s.operation='MULTIPLY_ADD'; s.inputs[1].default_value=(k,k,0); s.inputs[2].default_value=(0,0,1); nt.links.new(g.outputs['Position'],s.inputs[0]); n=N('ShaderNodeVectorMath'); n.operation='NORMALIZE'; nt.links.new(s.outputs[0],n.inputs[0]); nt.links.new(n.outputs[0],b.inputs['Coat Normal']); return m
def jewel(c,e,rough=.08):
    m=mat([q**1.7 for q in c],rough+.12,.75,c,e*.62); b=bsdf(m); b.inputs['Coat Weight'].default_value=1; b.inputs['Coat Roughness'].default_value=.02; return m
def loft(shape,prof,m,z=0,deg=28,close=True,cap=False):
    # the outline carried along a profile of (size, height) steps
    v=[];f=[];n=None
    for r,h in prof:
        P=shape(r); n=len(P); v+=[(x,y,z+h) for x,y in P]
    K=len(prof)
    for i in range(K-1 if not close else K):
        j=(i+1)%K
        for a in range(n): b=(a+1)%n; f.append((i*n+a,i*n+b,j*n+b,j*n+a))
    if cap: f.append(tuple((K-1)*n+a for a in range(n)))
    return sharp(mesh(v,f,m),deg)
def rnd(r0,r1,h,base=0,k=9,p=.5): # a rounded band from r0 out to r1, h high
    c=(r0+r1)/2; w=(r1-r0)/2; return [(c-w*math.cos(math.pi*i/k),base+h*max(0.,math.sin(math.pi*i/k))**p) for i in range(k+1)]
def cut(n,R,r,h,m,z=0,rot=90,side=.10,bev=.010,solid=False,lip=.03,hide=.56):
    # a star cut like a stone: each point has a ridge and two faces
    P=star(n,R,r,rot); v=[(0,0,z+(h if solid else -side))]; f=[]; N=len(P)
    for x,y in P: v.append((x,y,z+lip))
    for x,y in P: v.append((x,y,z-side))
    if not solid:
        for i,(x,y) in enumerate(P): d=math.hypot(x,y); q=min(hide,d*.93)/d; v.append((x*q,y*q,z+(lip+(h-lip)*(1-q) if i%2==0 else lip*.8)))   # hollow in the middle, where the enamel sits
    for i in range(N):
        j=(i+1)%N; f.append((1+i,1+N+i,1+N+j,1+j)); f+= [(0,1+i,1+j)] if solid else [(1+2*N+i,1+i,1+j,1+2*N+j),(0,1+2*N+i,1+2*N+j)]
    o=mesh(v,f,m); q=o.modifiers.new('b','BEVEL'); q.width=bev; q.segments=3; q.limit_method='ANGLE'; q.angle_limit=math.radians(14); return o
def sparkle(R,h,m,cx=0,cy=0,z=0,w=.15,n=14,sy=1.,side=.03):
    # a four-pointed star with hollow-ground faces and a ridge along each arm
    v=[];f=[]
    for q in range(4):
        a=math.radians(90*q); ca,sa=math.cos(a),math.sin(a)
        for s in (1,-1):
            k=len(v)
            for i in range(n+1):
                t=i/n; e=(t**2+2*t*(1-t)*w,(1-t)**2+2*t*(1-t)*w); # from the notch side to the tip
                # outline half: from the diagonal to the tip on the x axis
                u=.5+.5*t; ox=u**2+2*u*(1-u)*w; oy=(1-u)**2+2*u*(1-u)*w; rx=t
                for (x,y,zz) in ((ox,oy*s,0.),(rx,0.,h*(1-t)**1.15),(ox,oy*s,-side)):
                    X=x*ca-y*sa; Y=x*sa+y*ca; v.append((cx+R*X,cy+R*Y*sy,z+zz))
            for i in range(n):
                A=k+3*i; B=A+3; F=[(A,B,B+1,A+1),(A,A+2,B+2,B)]
                f+= [tuple(reversed(g)) for g in F] if s>0 else F
    o=mesh(v,f,m); 
    import bmesh; b=bmesh.new(); b.from_mesh(o.data); bmesh.ops.remove_doubles(b,verts=b.verts,dist=1e-4); bmesh.ops.recalc_face_normals(b,faces=b.faces); b.to_mesh(o.data); b.free(); return sharp(o,16)
def engraved(shape,R,m,z,n=48,amp=.012,dome=.0,inner=.0):
    # a field of rays cut into the metal under the enamel
    v=[(0,0,z+dome)];f=[];rings=10; P=shape(1.); M=len(P); tot=sum(math.dist(P[i],P[(i+1)%M]) for i in range(M)); 
    def at(a): # point of the outline in direction a
        d=(math.cos(a),math.sin(a)); best=1
        for i in range(M):
            x1,y1=P[i]; x2,y2=P[(i+1)%M]; det=d[0]*(y1-y2)-d[1]*(x1-x2)
            if abs(det)<1e-9: continue
            t=(x1*(y1-y2)-y1*(x1-x2))/det; u=(d[0]*y1-d[1]*x1)/det
            if t>0 and -1e-6<=u<=1+1e-6: best=t; break
        return best
    N=n*2; rad=[at(2*math.pi*(i+.013)/N) for i in range(N)]
    for r in range(1,rings+1):
        q=r/rings
        for i in range(N): a=2*math.pi*(i+.013)/N; k=min(1,q*1.5) if not inner else min(1,max(0,(q-inner)*2.6)); v.append((R*q*rad[i]*math.cos(a),R*q*rad[i]*math.sin(a),z+dome*(1-q*q)+(amp*k if i%2 else 0)))
    for i in range(N): f.append((0,1+i,1+(i+1)%N))
    for r in range(rings-1):
        for i in range(N): a=1+r*N; f.append((a+i,a+N+i,a+N+(i+1)%N,a+(i+1)%N))
    return mesh(v,f,m)
def studio(lock,warm=(1.5,1.,.62)):
    # what the metal reflects: a dark room with a large window up on the left, a tall strip on the right and a low warm band
    s=bpy.context.scene; nt=s.world.node_tree; nt.nodes.clear(); N=nt.nodes.new; L=nt.links.new; o=N('ShaderNodeOutputWorld'); bg=N('ShaderNodeBackground'); L(bg.outputs[0],o.inputs[0]); tc=N('ShaderNodeTexCoord'); sp=N('ShaderNodeSeparateXYZ'); L(tc.outputs['Generated'],sp.inputs[0])
    def M(op,a,b=None,c=None):
        m=N('ShaderNodeMath'); m.operation=op
        for i,q in enumerate((a,b,c)):
            if q is None: continue
            if isinstance(q,(int,float)): m.inputs[i].default_value=q
            else: L(q,m.inputs[i])
        return m.outputs[0]
    def ss(x,a,b): m=N('ShaderNodeMapRange'); m.interpolation_type='SMOOTHSTEP'; L(x,m.inputs[0]); m.inputs[1].default_value=a; m.inputs[2].default_value=b; return m.outputs[0]
    x,y,z=sp.outputs; cur=None
    def add(col,k):
        nonlocal cur
        c=N('ShaderNodeVectorMath'); c.operation='SCALE'; c.inputs[0].default_value=col; L(k,c.inputs['Scale'])
        if cur is None: cur=c.outputs[0]
        else: a=N('ShaderNodeVectorMath'); a.operation='ADD'; L(cur,a.inputs[0]); L(c.outputs[0],a.inputs[1]); cur=a.outputs[0]
    e=.55 if lock else 1.
    def box_(x0,x1,y0,y1,f=.05): return M('MULTIPLY',M('MULTIPLY',ss(x,x0-f,x0+f),ss(x,x1+f,x1-f)),M('MULTIPLY',ss(y,y0-f,y0+f),ss(y,y1+f,y1-f)))
    add((.26*e,.27*e,.33*e),ss(y,-1.2,.9))
    add((3.3*e,3.2*e,3.0*e),box_(-.78,-.16,.22,.80,.10))                       # the window
    add((1.5*e,1.75*e,2.3*e),box_(.52,.72,-.45,.70,.04))                    # the strip
    add(tuple(c*e for c in warm),box_(-.55,.35,-.86,-.62,.06))                   # light from below
    add((.62*e,.64*e,.72*e),M('MULTIPLY',box_(-.20,.24,-.16,.12,.14),ss(z,0.,.5))) # what lies straight ahead
    L(cur,bg.inputs[0])
def lights(lock,cool=False):
    had=set(bpy.data.objects)
    e=1.1 if lock else 1.; area((-2.4,3.0,2.6),(0,0,0),(1,.97,.92),120*e,.9); area((3.2,.6,1.5),(0,0,0),(.62,.74,1),46*e,1.); area((.2,-3.4,1.3),(0,0,0),((.72,.84,1) if cool else (1,.68,.48)),26*e,1.6)
    for o in bpy.data.objects:
        if o not in had: o.visible_glossy=False
    c=cam((0,-1.05,9.),(0,-.012,0),130); c.data.sensor_width=36; c.data.angle=2*math.atan(1.115/9.0)
def begin(lock,cool=False):
    reset(); s=bpy.context.scene; s.render.film_transparent=True; s.cycles.sample_clamp_indirect=6; s.cycles.sample_clamp_direct=0
    try: s.view_settings.view_transform='Khronos PBR Neutral'; s.view_settings.look='None'
    except Exception as e: print(e)
    studio(lock,(.62,.80,1.25) if cool else (1.5,1.,.62))
MET={'gold':(1.,.62,.17),'silver':(.86,.89,.95),'bronze':(.80,.37,.16),'lock':(.17,.18,.235)}
DEEP={'gold':(.62,.27,.05),'silver':(.36,.42,.55),'bronze':(.36,.13,.05),'lock':(.085,.09,.125),'prism':(.34,.32,.52)}
ENA={'gold':(.30,.055,.72),'silver':(.03,.17,.62),'bronze':(.015,.36,.29),'prism':(.12,.03,.36),'lock':(.05,.053,.075)}
GEM={'gold':(1,.93,.74),'silver':(.80,.91,1),'bronze':(1,.88,.70),'prism':(1,.93,1),'lock':(.10,.105,.13)}
def seat(shape,R,M,D,E,h=.15,w=.115,z=0.,rays=48,beads=0,bm=None):
    # rim: a rounded band, a groove, a fine inner lip and the domed enamel
    loft(shape,[(R,-.10)]+[(r,q) for r,q in reversed(rnd(R-w,R,h,0,12,.62))]+[(R-w,-.10)],M,z)
    loft(shape,[(R-w+.004,.012),(R-w-.022,.012),(R-w-.022,-.1),(R-w+.004,-.1)],D,z)
    loft(shape,[(r,q) for r,q in rnd(R-w-.052,R-w-.018,.052,.02,8,.6)]+[(R-w-.018,-.1),(R-w-.052,-.1)],M,z)
    engraved(shape,R-w-.045,E,z+.018,rays,.014,.030)
    if beads:
        for k in range(beads): a=2*math.pi*(k+.5)/beads; ball(((R+.012)*math.cos(a),(R+.012)*math.sin(a),z+.05),.030,bm or M,18)
def inset(P,d):
    # the same outline moved inwards by d on every side
    n=len(P); E=[]
    for i in range(n):
        (x1,y1),(x2,y2)=P[i],P[(i+1)%n]; L=math.hypot(x2-x1,y2-y1); nx,ny=(y2-y1)/L,-(x2-x1)/L; E.append((nx,ny,nx*x1+ny*y1+d))
    o=[]
    for i in range(n): a,b,c=E[i-1]; e,f,g=E[i]; D=a*f-b*e; o.append(((c*f-b*g)/D,(a*g-c*e)/D))
    return o
def plaque(M,lock,yb,wd,h=.155):
    B=[(-wd,yb+h),(wd,yb+h),(wd+.10,yb),(wd,yb-h),(-wd,yb-h),(-wd-.10,yb)]; P=lambda d: inset(B,d)
    loft(P,[(0.,-.06),(0.,.075),(.004,.095),(.012,.108),(.022,.112),(.032,.106),(.040,.092),(.042,.070),(.042,-.06)],M,.165,40)
    q=mat((.012,.010,.028) if not lock else (.012,.012,.018),.32,0); bsdf(q).inputs['Specular IOR Level'].default_value=.12; mesh([(x,y,.238) for x,y in P(.040)],[tuple(reversed(range(6)))],q)
def medal(kind,rim,seam=False):
    lock=rim=='lock'; begin(lock,rim in('silver','prism','lock')); M=opal() if rim=='prism' else metal(MET[rim],.17 if not lock else .34); D=opal(.2,.62,.52) if rim=='prism' else metal(DEEP[rim],.24 if not lock else .4); E=enamel(ENA[rim]); 
    if lock: bsdf(E).inputs['Coat Weight'].default_value=.45
    G=jewel(GEM[rim],.55) if not lock else metal((.17,.175,.22),.3); up=.13 if kind!='vigil' else 0
    if kind=='streak':
        cut(16,.955,.755,.30,D,-.17,101.25); cut(16,1.03,.80,.33,M,-.15,90); R=.735; seat(circ,R,M,D,E,.17,.115,.02,54,36)
    elif kind=='steps':
        H=lambda r: ngon(6,r,90,.16); loft(H,[(1.02,-.16)]+[(r,q) for r,q in reversed(rnd(.865,1.02,.13,-.02,12,.62))]+[(.865,-.16)],M,-.02)
        loft(H,[(.87,-.02),(.60,.05)],D,-.02,28,False); 
        for k in range(6): a=math.radians(90+60*k); ball((.835*math.cos(a),.835*math.sin(a),.03),.042,G if not lock else M,24)
        R=.735; seat(circ,R,M,D,E,.17,.115,.05,54)
    elif kind=='vigil':
        cut(8,.98,.74,.30,D,-.16,112.5); cut(8,1.04,.62,.36,M,-.14,90); R=.735; seat(circ,R,M,D,E,.17,.115,.03,54,36)
    else:
        cut(4,.92,.42,.34,D,-.20,45,hide=.54); cut(4,1.06,.36,.40,M,-.15,90,hide=.54); R=.635; seat(circ,R,M,D,E,.17,.105,.05,48,30)
    if kind=='streak':
        # today's star with the ring of steps round it
        had=set(bpy.data.objects); cut(12,.335,.25,.10,M,.06,90,.06,.006,True); pass
        c={'gold':(1,.45,.06),'silver':(.16,.46,1),'lock':(.09,.095,.12)}[rim]; b=ball((0,0,.09),.205,jewel(c,.35) if not lock else metal(c,.28),48); b.scale=(1,1,.72)
        T=torus((0,0,.17),.455,.022,M,(math.radians(66),0,0)); T.rotation_euler=(math.radians(-64),0,math.radians(-14)); s=sparkle(.155,.10,G if not lock else M,.36,-.10,.40,.17)
        mv=[o for o in bpy.data.objects if o not in had]
        for o in mv: o.location.y+=up
    elif kind=='steps':
        rock_=metal(MET[rim],.24) if rim!='prism' else opal(.2); snow=jewel((.93,.96,1),.12,.2) if not lock else metal((.20,.21,.26),.3)
        def peak(cx,cy,w,h,seed,z0=.02,k=.55):
            # a hill cut into faces, with snow above a ragged line
            rs=random.Random(seed); A=(cx,cy+h,z0+.05); F=(cx+.03*w,cy+h*.30,z0+.17*k*2); n=7; base=[(cx-w+2*w*i/n,cy+rs.uniform(-.0,.0),z0+.05+.10*k*math.sin(math.pi*i/n)) for i in range(n+1)]
            v=[A];f=[]; mid=[(A[0]+(b[0]-A[0])*.40+rs.uniform(-.02,.02)*w*2,A[1]+(b[1]-A[1])*(.40+.10*(i%2)),z0+.05+(.10+.03*(i%2))*k*(1 if 0<i<n else .2)) for i,b in enumerate(base)]
            v+=mid+base; m=n+1
            top=[(0,1+i,2+i) for i in range(n)]; low=[(1+i,1+m+i,2+m+i,2+i) for i in range(n)]; mesh(v,low,rock_); mesh(v,top,snow)
        peak(-.21,-.20+up,.30,.40,3,.02,.6); peak(.14,-.20+up,.37,.62,8,.05,.8)
        rd=[(-.02+.12*math.sin(t*5.5)*(1.1-t)*1.3+.12*t,-.215+up+t*.36) for t in [i/28 for i in range(29)]]; tubes([((*rd[i],.20-.05*i/28),(*rd[i+1],.20-.05*(i+1)/28),.030*(1-i/30)+.004,.030*(1-(i+1)/30)+.004) for i in range(28)],G,12)
        sparkle(.10,.03,G,.14,.47+up,.16,.17) if not lock else None
    elif kind=='vigil':
        n=60; prof=[]; v=[];f=[];K=12  # the moon: a full, rounded crescent
        for i in range(n+1):
            a=math.radians(42+276*i/n); w=.175*math.sin(math.pi*i/n)**.75+.001; c=((.36-w*.55)*math.cos(a),(.36-w*.55)*math.sin(a))
            for j in range(K): b=2*math.pi*j/K; v.append((c[0]+w*math.cos(b)*math.cos(a),c[1]+w*math.cos(b)*math.sin(a),.05+w*.75*math.sin(b)))
        for i in range(n):
            for j in range(K): f.append((i*K+j,i*K+(j+1)%K,(i+1)*K+(j+1)%K,(i+1)*K+j))
        o=mesh(v,f,M,True); o.rotation_euler=(0,0,.35); o.location=(-.05,0,.03)
        sparkle(.27,.18,G,.13,.05,.09,.17); 
        for a,rr,s in ((68,.47,.055),(14,.47,.045),(-34,.46,.055)): sparkle(s*1.3,.03,G if not lock else M,rr*math.cos(math.radians(a)),rr*math.sin(math.radians(a)),.075,.2)
    else:
        cut(4,.33,.12,.05,M,.06,45,.04,.004,True).location.y+=up; sparkle(.40,.12,M,0,up,.07,.20,side=.06); sparkle(.275,.19,G,0,up,.125,.20)
    if kind!='vigil': plaque(M,lock,-.40 if kind!='feat' else -.36,.50 if kind!='feat' else .47)
    if seam:
        # where the streak was mended: a crack through rim and enamel, filled with gold
        rs=random.Random(4); g=metal((1.,.58,.13),.13)
        def zz(x,y): d=math.hypot(x,y); u=(d-(R-.0575))/.0575; return .02+(.17*max(0.,1-u*u)**.31+.004 if abs(u)<1 else .062)
        def crack(a0,r0,a1,r1,n,w):
            P=[]
            for i in range(n+1): t=i/n; rr=r0+(r1-r0)*t; a=math.radians(a0+(a1-a0)*t+(rs.uniform(-5,5) if 0<i<n else 0)); P.append((rr*math.cos(a),rr*math.sin(a)))
            Q=[(P[i][0]+(P[i+1][0]-P[i][0])*k/6,P[i][1]+(P[i+1][1]-P[i][1])*k/6) for i in range(n) for k in range(6)]+[P[-1]]; m=len(Q); W=[w*(1-.55*i/m) for i in range(m)]
            tubes([((*Q[i],zz(*Q[i])),(*Q[i+1],zz(*Q[i+1])),W[i],W[i+1]) for i in range(m-1)],g,12); [ball((*Q[i],zz(*Q[i])),W[i],g,12) for i in range(m)]; return P
        crack(152,R+.0,118,.30,5,.021); crack(141,.55,166,.36,3,.013); crack(131,.44,108,.60,3,.012); crack(24,R+.0,38,.36,4,.019); crack(30,.56,12,.44,2,.012)
    lights(lock,rim in('silver','prism','lock'))
RANK=[('wanderer',(.62,.62,.66),(.10,.11,.15)),('stargazer',(.42,.80,.40),(.02,.30,.13)),('navigator',(.24,.62,1.),(.015,.15,.50)),('voyager',(.60,.38,1.),(.15,.04,.52)),('luminary',(1.,.40,.13),(.46,.05,.02)),('starbearer',(.88,.92,1.),(.06,.18,.52)),('celestial',(1.,.62,.17),(.34,.06,.66)),('immortal',(1.,.36,.55),(.50,.012,.16))]
def feather(sgn,m,n,z,r0,L,a0,da):
    # wings of cut feathers, each with a ridge down its middle
    for k in range(n):
        a=math.radians(a0-da*k); l=L*(1-.085*k); c0=(r0*math.cos(a),r0*math.sin(a)-.02); d=(math.cos(a*.72),math.sin(a*.72)); q=(-d[1],d[0]); w=.092; N=16; v=[];f=[]
        for i in range(N+1):
            t=i/N; ww=w*(math.sin(math.pi*min(1,.18+.82*t))**.75 if t<1 else 0.)*(1.05-.35*t); bend=.10*l*t*t; px=c0[0]+d[0]*l*t+q[0]*bend; py=c0[1]+d[1]*l*t+q[1]*bend
            for s,h in ((-1,0.),(0,.052*(1-t*.8)),(1,0.),(1,-.05),(-1,-.05)): v.append((sgn*(px+q[0]*ww*s),py+q[1]*ww*s,z-.022*k+h))
        for i in range(N):
            A=5*i;B=A+5; F=[(A,B,B+1,A+1),(A+1,B+1,B+2,A+2),(A+2,B+2,B+3,A+3),(A+4,B+4,B,A)]; f+=F
        o=mesh(v,f,m); import bmesh; b=bmesh.new(); b.from_mesh(o.data); bmesh.ops.remove_doubles(b,verts=b.verts,dist=1e-4); bmesh.ops.recalc_face_normals(b,faces=b.faces); b.to_mesh(o.data); b.free(); sharp(o,18)
def rank(t):
    name,col,ec=RANK[t]; begin(False,t in(0,1,2,3,5)); M=metal(col,.17); D=metal([c**1.35*.80+.02 for c in col],.20); H=metal([min(1,c*.85+.16) for c in col],.13); E=enamel(ec,1.35); G=jewel({5:(.62,.82,1),6:(1,.80,.42),7:(1,.66,.82)}.get(t,tuple(min(1,.35+c*.75) for c in col)),.6); R=.60
    shape=[lambda r:circ(r*.98),lambda r:ngon(4,r*1.16,90,.12),lambda r:ngon(5,r*1.10,90,.14),lambda r:ngon(6,r*1.08,90,.12),lambda r:ngon(8,r*1.05,67.5,.12),lambda r:shieldp(r*1.06),lambda r:star(8,r*1.20,r*.92,90),lambda r:star(12,r*1.18,r*.96,90)][t]
    if t==0: cut(24,.735,.655,.18,D,-.14,90,.05,.006,hide=.46)
    if t==1: cut(4,.93,.62,.30,D,-.20,90,hide=.46); cut(4,.70,.50,.26,H,-.18,45,hide=.44)
    if t==2: cut(5,1.0,.56,.32,D,-.18,90,hide=.46); cut(5,.76,.56,.28,H,-.19,126,hide=.44)
    if t==3: cut(6,1.0,.62,.32,D,-.17,120,hide=.46); cut(6,.86,.60,.28,H,-.20,90,hide=.46)
    if t==4: cut(8,1.03,.70,.34,D,-.17,90,hide=.46); cut(8,.88,.66,.30,H,-.20,112.5,hide=.46)
    if t>=5: [feather(s,H if t<7 else M,(4,5,6)[t-5],-.10,.48,(.52,.56,.60)[t-5],64,17) for s in (-1,1)]
    if t==5: cut(8,.90,.58,.32,D,-.24,90,hide=.46)
    if t==6: cut(16,1.03,.80,.34,D,-.24,90,hide=.46)
    if t==7: cut(24,1.0,.84,.32,D,-.26,90,hide=.46); torus((0,0,-.10),.985,.018,H)
    W=.135; q=lambda r: shape(r)
    loft(q,[(R,-.14)]+[(r,h) for r,h in reversed(rnd(R-W,R,.19,0,12,.62))]+[(R-W,-.14)],M,0,34)
    loft(q,[(R-W+.004,.02),(R-W-.024,.02),(R-W-.024,-.1),(R-W+.004,-.1)],D,0,34); loft(q,rnd(R-W-.060,R-W-.018,.075,.03,8,.6)+[(R-W-.018,-.1),(R-W-.060,-.1)],H,0,34); engraved(shape,R-W-.050,E,.022,44,.014,.03,.42)
    if t>=1:
        s=.15 if t<5 else .185; y=R*(1.16,1.16,1.10,1.08,1.0,.86,1.20,1.18)[t]*.93+.0; sparkle(s*1.18,.05,H,0,y,.16,.2,side=.05); sparkle(s*.80,.10,G,0,y,.195,.2)
    if t==0:
        for k in range(24): a=2*math.pi*k/24; ball((.530*math.cos(a),.530*math.sin(a),.165),.020,H,14)
    if t==2: [ball((.60*math.cos(a),.60*math.sin(a),.16),.034,G,18) for a in [math.radians(90+72*k) for k in range(1,5)]]
    if t==3: [ball((.585*math.cos(a),.585*math.sin(a),.16),.034,G,18) for a in [math.radians(90+60*k) for k in range(1,6)]]
    if t==4: [ball((.555*math.cos(a),.555*math.sin(a),.165),.032,G,18) for a in [math.radians(90+45*k) for k in (1,2,3,5,6,7)]]
    if t==5: [ball((x,y,.16),.034,G,18) for x,y in ((-.47,.44),(.47,.44),(0,-.60))]
    if t==6: [ball((.545*math.cos(a),.545*math.sin(a),.17),.030,G,18) for a in [math.radians(90+45*k) for k in (2,4,6)]]
    if t==7: [ball((.985*math.cos(a),.985*math.sin(a),-.07),.044,G,20) for a in [math.radians(k) for k in (200,235,270,305,340)]]
    lights(False,t in(0,1,2,3,5))
JOBS=[('streak','gold'),('streak','silver'),('steps','bronze'),*[('vigil',r) for r in('bronze','silver','gold','prism')],*[('feat',r) for r in('bronze','silver','gold','prism')],*[(k,'lock') for k in('streak','steps','vigil','feat')],*[('rank',t) for t in range(8)]]
if __name__=='__main__':
    d,q=sys.argv[1].split('@'); sz,spp=[int(q_) for q_ in q.split('x')]; os.makedirs(d,exist_ok=True)
    for i in sys.argv[2:]:
        k,r=JOBS[int(i)]; t=time.time(); rank(r) if k=='rank' else medal(k,r,k=='streak' and r=='silver'); s=bpy.context.scene; s.render.image_settings.color_mode='RGBA'; LAMP[0]=None; MOON[1]=0; render(os.path.abspath(f'{d}/{k}_{r}.png'),sz,sz,spp); print('DONE',i,k,r,round(time.time()-t,1),flush=True)
