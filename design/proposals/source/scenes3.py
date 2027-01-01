import scenes2 as Z
from scenes2 import *
S=dict(Z.S)
def scene(i):
    def d(f): S[i]=f; return f
    return d
def paint(o,col,name='c'):
    a=o.data.color_attributes.new(name,'FLOAT_COLOR','POINT'); a.data.foreach_set('color',np.concatenate([col,np.ones((len(col),1))],1).astype(np.float32).ravel())
def flowglass(glow=1.,vein=(.72,.80,1),vs=7.,scale=.16,rough=.07):
    """Smooth poured glass: colour from the mesh, bands like blown glass, light caught in veins."""
    m=mat((0,0,0),rough); nt,b,N,L=nodes(m); at=N('ShaderNodeVertexColor'); at.layer_name='c'; g=N('ShaderNodeNewGeometry'); P=g.outputs['Position']
    def M(op,a,c=None,cl=False):
        q=N('ShaderNodeMath'); q.operation=op; q.use_clamp=cl
        for i,x in enumerate((a,c)):
            if x is None: continue
            if isinstance(x,(int,float)): q.inputs[i].default_value=x
            else: L(x,q.inputs[i])
        return q.outputs[0]
    def mr(x,a,c,d=0.,e=1.): q=N('ShaderNodeMapRange'); q.interpolation_type='SMOOTHSTEP'; q.inputs[1].default_value=a; q.inputs[2].default_value=c; q.inputs[3].default_value=d; q.inputs[4].default_value=e; L(x,q.inputs[0]); return q.outputs[0]
    def noise(s,d=3,dist=0,vec=P): q=N('ShaderNodeTexNoise'); q.inputs['Scale'].default_value=s; q.inputs['Detail'].default_value=d; q.inputs['Distortion'].default_value=dist; L(vec,q.inputs['Vector']); return q
    n1=noise(.09,3,1.2); band=M('SINE',M('MULTIPLY',n1.outputs[0],62.)); band=mr(band,-.6,1.,.25,1.)
    n2=noise(.17,2,2.2); fine=mr(M('SINE',M('MULTIPLY',n2.outputs[0],95.)),.35,1.,0.,1.); sz=N('ShaderNodeSeparateXYZ'); L(P,sz.inputs[0]); n3=noise(.12,2,.6); lay=mr(M('SINE',M('ADD',M('MULTIPLY',sz.outputs[2],7.5),M('MULTIPLY',n3.outputs[0],26.))),.80,1.,0.,1.); swirl=M('ADD',M('ADD',M('MULTIPLY',band,.45),M('MULTIPLY',fine,.25)),M('MULTIPLY',lay,1.9))
    nz=noise(.55,4); w=N('ShaderNodeVectorMath'); w.operation='MULTIPLY_ADD'; w.inputs[1].default_value=(2.2,2.2,2.2); L(nz.outputs[1],w.inputs[0]); L(P,w.inputs[2])
    v=N('ShaderNodeTexVoronoi'); v.feature='DISTANCE_TO_EDGE'; v.inputs['Scale'].default_value=scale; L(w.outputs[0],v.inputs['Vector']); core=mr(v.outputs['Distance'],.0,.0075,1.,0.); aura=mr(v.outputs['Distance'],0.,.13,1.,0.); mask=mr(noise(.10,2).outputs[0],0.43,.60)
    lw=N('ShaderNodeLayerWeight'); lw.inputs[0].default_value=.5; rim=M('POWER',lw.outputs['Facing'],3.2); inner=M('ADD',M('ADD',M('MULTIPLY',rim,3.6),.16),M('MULTIPLY',swirl,.62))
    def sc(c,f): q=N('ShaderNodeVectorMath'); q.operation='SCALE'; (L(c,q.inputs[0]) if not isinstance(c,tuple) else setattr(q.inputs[0],'default_value',c)); L(f,q.inputs['Scale']); return q.outputs[0]
    def ad(a,c): q=N('ShaderNodeVectorMath'); q.operation='ADD'; L(a,q.inputs[0]); L(c,q.inputs[1]); return q.outputs[0]
    em_=ad(ad(sc(at.outputs[0],M('MULTIPLY',inner,glow)),sc(at.outputs[0],M('MULTIPLY',M('POWER',aura,2.5),M('MULTIPLY',mask,2.2)))),sc(vein,M('MULTIPLY',core,M('MULTIPLY',mask,vs)))); L(em_,b.inputs['Emission Color']); b.inputs['Emission Strength'].default_value=1.
    L(sc(at.outputs[0],M('ADD',M('MULTIPLY',band,.12),.10)),b.inputs['Base Color']); b.inputs['Coat Weight'].default_value=.35; b.inputs['Coat Roughness'].default_value=.03; b.inputs['IOR'].default_value=1.42; return m
HUES=[(9,(.006,.20,.22)),(20,(.008,.17,.34)),(31,(.030,.08,.50)),(44,(.17,.045,.52)),(60,(.42,.06,.42)),(80,(.60,.16,.30))]
def hue(y): return np.stack([np.interp(y,[q[0] for q in HUES],[q[1][k] for q in HUES]) for k in range(3)],-1)
@scene(10)
def glassfoot():
    """Hills of poured glass and one straight stair to the highest, where the lightning strikes and never stops."""
    MOON[1]=0; sky((.010,.012,.050),(.42,.16,.36),1.1,(.26,.22,.85),.9,(1.,.62,.72),(.0,1,.12),9,.9); rs=random.Random(4)
    dom=[]
    for k,(y,x,rx,h) in enumerate([(21,12.5,8.5,5.2),(33,15,10,9.),(45,18,12,13.),(58,23,14,16.5),(40,36,16,13.),(28,30,13,7.5),(62,46,18,18.)]):
        for s in (-1,1): dom.append((s*x*(1 if s>0 else 1.06)+(0 if s>0 else -.6),y+(0 if s>0 else 2.2),rx,rx*.78,h*(1 if s>0 else .94)))
    Y1=60.; prof=lambda y: 17.*np.clip((np.asarray(y,float)-9.)/(Y1-9.),0,1)**1.28
    def f(X,Y):
        k=.55; Z=np.ones_like(X,dtype=float)*np.exp(.12*k)
        for x,y,rx,ry,h in dom: d=((X-x)/rx)**2+((Y-y)/ry)**2; Z=Z+np.exp(k*(h*np.exp(-d*1.15)))-1.
        Z=np.log(Z)/k; top=17.*np.exp(-(X/13.)**2)*np.where(Y<Y1,(np.clip(prof(Y)/17.,0,1)),np.exp(-((Y-Y1)/10.)**2)); Z=np.log(np.exp(k*Z)+np.exp(k*top)-1.)/k
        w=np.exp(-(np.abs(X)/2.6)**4)*(Y<Y1+2); return Z*(1-w)+(prof(Y)-.10)*w
    t=terrain(f,flowglass(1.,vs=7.,scale=.085,rough=.045),(-85,85),(-8,84),(560,480)); V=np.array([tuple(q.co) for q in t.data.vertices]); c=hue(V[:,1]+2.5*np.sin(np.abs(V[:,0])*.13)); paint(t,c); hz=lambda x,y: float(f(np.array([float(x)]),np.array([float(y)]))[0])
    # one flight of steps, dead straight, with a lit edge on each and lamps in pairs
    st=mat((.10,.20,.36),.10,0,(.16,.42,.85),.42); ed=emis((.62,.86,1),1.9); W=1.15; y=5.6; k=0; T=.62
    while y<Y1-.4:
        z=float(prof(y)); z2=float(prof(y+T)); box((0,y+T/2,z-.2+.10),(2*W,T*1.02,.5),st,(0,0,0),.02); box((0,y+.015,z+.335),(2*W,.045,.035),ed)
        y+=T; k+=1
    for s in (-1,1): tubes([((s*(W+.10),5.6+q*1.5,float(prof(5.6+q*1.5))+.30),(s*(W+.10),7.1+q*1.5,float(prof(7.1+q*1.5))+.30),.075,.075) for q in range(36)],st,8)
    dk=A_dark(); y=8.6; g=0
    while y<Y1-1:
        for s in (-1,1): z=float(prof(y)); x=s*(W+.42); cyl((x,y,z+.62),.035,1.25,dk,n=8); ball((x,y,z+1.33),.11*(1+y*.012),emis(GOLD,11))
        if y<32: light((0,y-.4,float(prof(y))+1.5),GOLD,46,.3)
        y+=3.4+y*.05
    # the strike: a bolt from the sky to the summit, forks pointing down
    z0=17.; B=emis((.74,.80,1),22); q=random.Random(21); top=np.array([3.4,Y1,z0+37.]); end=np.array([0,Y1,z0+.1]); n=21; P=[top+(end-top)*i/n+(np.array([q.uniform(-1.25,1.25),0,q.uniform(-.35,.35)]) if 0<i<n else 0) for i in range(n+1)]; sg=[(P[i],P[i+1],.20,.19) for i in range(n)]
    for i,s,m in ((4,-1,6),(8,1,8),(11,-1,7),(14,1,6),(17,-1,3)):
        a=P[i]
        for j in range(m): b_=a+np.array([s*q.uniform(.55,1.7),0,-q.uniform(.7,1.7)]); w_=.085*(1-j/(m+1)); sg.append((a,b_,w_,w_*.85)); a=b_
    tubes(sg,B).visible_glossy=False; ball((0,Y1,z0+.2),.55,emis((.85,.90,1),20)); [setattr(light(p_,c_,e_,r_),'visible_glossy',False) for p_,c_,e_,r_ in (((0,Y1-3,z0+8),(.62,.60,1),13000,3),((0,Y1-9,z0+4),(.72,.58,1),2600,2))]
    # sparks adrift over the slopes
    for k in range(150): y=8+34*rs.random()**1.1; x=rs.choice((-1,1))*rs.uniform(2.2,4+y*.6); ball((x,y,hz(x,y)+rs.uniform(.02,1.)*rs.random()*3),rs.uniform(.006,.012)*(1+y*.04),emis(rs.choice(((.85,.95,1),(.95,.8,1),(.7,1,.95),(1,.85,.6))),rs.uniform(8,24)),8)
    for d_,c_,e_ in (((.25,-1,-.20),(1.,.60,.85),2.6),((-.75,-1,-.42),(.45,.80,1.),1.6)):
        l=bpy.data.lights.new('s','SUN'); l.color=c_; l.energy=e_; l.angle=.10; o=bpy.data.objects.new('s',l); o.visible_glossy=False; o.rotation_euler=Vector(d_).to_track_quat('-Z','Y').to_euler(); bpy.context.collection.objects.link(o)
    area((0,-6,12),(0,14,0),(.45,.75,1),120,6); wanderer((0,8.9,float(prof(8.9))+.34),e=70); fog(.0015,(.75,.65,1),34,(-14,84),90); cam((0,-2.4,3.5),(0,20,6.4),24)
_dk=[None]
def A_dark(): return mat((.03,.03,.05),.5,.6)
def panes(center,rot,bound,c0,pal,m,lead,rings=(.20,.42,.64,.84,1.),secs=16,z=0,rs=None):
    """A stained window: rings of coloured glass around a star, stretched to fill the outline."""
    from mathutils import Matrix
    q_=np.array(list(bound)+[bound[0]],float); P=np.concatenate([q_[k]+(q_[k+1]-q_[k])*np.linspace(0,1,24,endpoint=False)[:,None] for k in range(len(q_)-1)])-c0; ang=np.unwrap(np.arctan2(P[:,1],P[:,0])); rad=np.hypot(P[:,0],P[:,1]); o=np.argsort(ang%(2*math.pi)); aa=(ang%(2*math.pi))[o]; rr=rad[o]; Rb=lambda t: np.interp(t%(2*math.pi),aa,rr,period=2*math.pi)
    ca,sa=math.cos(rot),math.sin(rot); W=lambda u,v,d=0: (center[0]+u*ca-d*sa*-1*-1,center[1]+u*sa+d*ca,center[2]+v); v=[];f=[];col=[];segs=[]; sub=4
    pt=lambda q,t: (c0[0]+q*Rb(t)*math.cos(t),c0[1]+q*Rb(t)*math.sin(t))
    prev=0.
    for i,q in enumerate(rings):
        n=secs if i else 8; off=(i%2)*.5
        for j in range(n):
            t0=(j+off)*2*math.pi/n+math.pi/2; t1=t0+2*math.pi/n; k=len(v); T=np.linspace(t0,t1,sub+1); cc=np.array(pal[i][j%len(pal[i])])*rs.uniform(.65,1.15)
            for t in T: v.append(W(*pt(prev,t))); v.append(W(*pt(q,t))); col+= [cc,cc*.85]
            f+=[(k+2*s,k+2*s+2,k+2*s+3,k+2*s+1) for s in range(sub)]
            for s in range(sub): segs.append((W(*pt(q,T[s])),W(*pt(q,T[s+1])),.022,.022))
            segs.append((W(*pt(prev,t0)),W(*pt(q,t0)),.020,.020))
        prev=q
    paint(mesh(v,f,m),np.array(col)); tubes(segs,lead,5)
def stained(e=.55):
    m=bpy.data.materials.new('stain'); m.use_nodes=True; nt=m.node_tree; nt.nodes.clear(); N=nt.nodes.new; L=nt.links.new; O=N('ShaderNodeOutputMaterial'); at=N('ShaderNodeVertexColor'); at.layer_name='c'; g=N('ShaderNodeNewGeometry'); n=N('ShaderNodeTexNoise'); n.inputs['Scale'].default_value=2.2; n.inputs['Detail'].default_value=4; L(g.outputs['Position'],n.inputs['Vector'])
    r=N('ShaderNodeMapRange'); r.inputs[1].default_value=.3; r.inputs[2].default_value=.7; r.inputs[3].default_value=.45*e; r.inputs[4].default_value=1.5*e; L(n.outputs[0],r.inputs[0]); t=N('ShaderNodeBsdfTransparent'); L(at.outputs[0],t.inputs[0]); em_=N('ShaderNodeEmission'); L(at.outputs[0],em_.inputs[0]); L(r.outputs[0],em_.inputs[1]); a=N('ShaderNodeAddShader'); L(t.outputs[0],a.inputs[0]); L(em_.outputs[0],a.inputs[1]); L(a.outputs[0],O.inputs[0]); return m
def lancet(a,h0,n=14):
    """Outline of a pointed window: half width a, sides up to h0. From lower left round to lower right."""
    R=a*2.05; p=[(-a,0),(-a,h0*.5),(-a,h0)]; cx=-a+R; e=math.acos((R-a)/R)
    for i in range(1,n+1): t=e*i/n; p.append((cx-R*math.cos(t),h0+R*math.sin(t)))
    return p+[(-x,y) for x,y in p[-2::-1]]
@scene(13)
def overlook():
    """A hall of coloured glass on the last hill. Its middle window is open to the sea."""
    MOON[1]=0; sky((.008,.016,.052),(.07,.13,.26),1.15,(.22,.38,.75),.6,(.70,.88,1),(.03,1,.17),60,.7); rs=random.Random(9); R=6.6; C=(0,6.6); s=bpy.context.scene; s.cycles.transparent_max_bounces=16
    stone=mat((.115,.125,.17),.62,0,bump=.5,bscale=3); gold=mat((.95,.60,.22),.25,1); lead=mat((.02,.02,.03),.5,.6); G=stained(.40)
    # sea, moon and drowned towers
    w=mat((.004,.010,.020),.16,0,bump=.5,bscale=.22); box((0,230,-20),(900,420,.1),w); halo((9,300,54),7.,(.88,.95,1),7,0); light((14,240,60),(.70,.88,1),2600000,.95); sp=mat((.020,.030,.050),.9)
    for x,y,h,r,l in [(-7.5,80,27,2.0,1),(-12,120,38,3.,1),(-2.5,150,24,2.0,0),(6.5,96,23,1.7,1),(13,130,33,2.8,1),(4,190,28,2.4,0),(-38,150,40,3.4,0),(48,160,40,3.4,1)]:
        spire(x,y,h,r,sp,False,-21,1.5)
        for k in range(3): cyl((x+r*1.15*math.cos(k*2.1+.5),y+r*1.15*math.sin(k*2.1+.5),-21+h*.36),r*.34,h*.72,sp,n=8); cyl((x+r*1.15*math.cos(k*2.1+.5),y+r*1.15*math.sin(k*2.1+.5),-21+h*.72+r*.6),r*.38,r*1.2,sp,r2=.01,n=8)
        if l: [box((x+q*r*.35,y-r*.97,-21+h*z),(r*.16,.2,r*.42),emis(GOLD,10)) for q,z in ((-1,.80),(1,.80),(0,.60))]
    # floor: dark polished stone with gold rings and a star
    fl=mat((.050,.056,.085),.24,0,bump=.12,bscale=2.5); cyl((*C,-.15),R+1.0,.3,fl,n=72,smooth=False); box((0,-2,-.17),(18,14,.3),fl)
    for q in (2.0,2.2,4.6,4.85): torus((*C,.004),q,.028,gold)
    v=[(C[0],C[1],.008)]; f=[]
    for k in range(16): t=k*math.pi/8; q=1.85 if k%4==0 else 1.25 if k%4==2 else .55; v.append((C[0]+q*math.sin(t),C[1]+q*math.cos(t),.008))
    mesh(v,[(0,1+(k+1)%16,1+k) for k in range(16)],mat((.95,.60,.22),.55,.6,(1,.62,.22),.55))
    # seven bays
    TE=(.03,.62,.60); BL=(.05,.22,.95); VI=(.42,.12,.95); RO=(.98,.16,.42); AM=(1.,.55,.10); WH=(.95,.95,.80); GR=(.10,.75,.35)
    pals=[[[AM],[RO,AM],[VI,RO],[BL,VI],[TE,BL]],[[WH],[AM,WH],[RO,AM],[VI,RO],[BL,VI]],[[AM],[GR,AM],[TE,GR],[BL,TE],[VI,BL]]]
    a=1.36; h0=4.3; ol=lancet(a,h0); step=2*math.asin((a+.30)/R); top=max(q[1] for q in ol); sill=.55
    for i in range(-3,4):
        th=i*step; mx,my=R*math.cos(step/2)*math.sin(th)+C[0],R*math.cos(step/2)*math.cos(th)+C[1]; rot=-th; W=lambda u,z: (mx+u*math.cos(rot),my+u*math.sin(rot),z+sill)
        pts=[W(*q) for q in ol]; tubes([(pts[k],pts[k+1],.13,.13) for k in range(len(pts)-1)],stone,10); tubes([(tuple(np.array(pts[k])*1),pts[k+1],.05,.05) for k in range(0)],gold)
        box((mx,my,sill/2),(2*a+.7,.42,sill),stone,(0,0,rot),.04); box((mx,my,sill+.02),(2*a+.8,.52,.10),stone,(0,0,rot),.03)
        # wall above the arch
        n=len(ol); vv=[]; ff=[]; H=top+.75
        for (u,z) in [(-a-.30,h0)]+ol[2:-2]+[(a+.30,h0)]: vv+=[W(u,z),W(u,H)]
        for d in (-.12,.12): mesh([(x-d*math.sin(rot),y+d*math.cos(rot),z) for x,y,z in vv],[(2*k,2*k+2,2*k+3,2*k+1) for k in range(len(vv)//2-1)],stone)
        if i: panes((mx,my,sill),rot,[(q[0],q[1]) for q in ol]+[(x,0.) for x in np.linspace(a,-a,9)[1:-1]],np.array([0,3.0]),pals[(i+3)%3],G,lead,secs=16,rs=rs)
        else:
            sh=bpy.data.materials.new('shade'); sh.use_nodes=True; nt=sh.node_tree; nt.nodes.clear(); O=nt.nodes.new('ShaderNodeOutputMaterial'); t=nt.nodes.new('ShaderNodeBsdfTransparent'); lp=nt.nodes.new('ShaderNodeLightPath'); mr=nt.nodes.new('ShaderNodeMapRange'); mr.inputs[3].default_value=1.; mr.inputs[4].default_value=.02; nt.links.new(lp.outputs['Is Shadow Ray'],mr.inputs[0]); nt.links.new(mr.outputs[0],t.inputs[0]); nt.links.new(t.outputs[0],O.inputs[0]); mesh([W(*q) for q in ol],[tuple(range(len(ol)))],sh)
            for u in np.linspace(-1.1,1.1,6): cyl(W(u,.32),.035,.62,gold,n=10)
        x,y=R*math.sin(th+step/2)+C[0],R*math.cos(th+step/2)+C[1]
        for k in ([1] if i<3 else [1])+([-1] if i==-3 else []):
            x,y=R*math.sin(th+k*step/2)+C[0],R*math.cos(th+k*step/2)+C[1]; cyl((x,y,3.4),.24,6.8,stone,n=16); cyl((x,y,.35),.38,.7,stone,n=16); cyl((x,y,h0+sill),.36,.22,stone,r2=.42,n=16); torus((x,y,h0+sill-.16),.27,.035,gold); ball((x*.93,C[1]+(y-C[1])*.93,2.7),.12,emis(GOLD,14)); light((x*.88,C[1]+(y-C[1])*.88,2.7),GOLD,26,.15)
    Ht=sill+top+.75; torus((*C,Ht),R*.985,.17,stone); torus((*C,Ht+.02),R*.955,.05,gold)
    # the dome: ribs and coloured petals
    dz=3.6; prof=lambda q:(R*math.cos(q*1.36),Ht+dz*math.sin(q*1.36)/math.sin(1.36)); D=[]; DV=[]; DF=[]; DC=[]; pd=[BL,VI,RO,AM,WH]
    for i in range(-5,6):
        t=(i+.5)*step; [D.append(((C[0]+prof(k/12)[0]*math.sin(t),C[1]+prof(k/12)[0]*math.cos(t),prof(k/12)[1]),(C[0]+prof((k+1)/12)[0]*math.sin(t),C[1]+prof((k+1)/12)[0]*math.cos(t),prof((k+1)/12)[1]),.11,.11)) for k in range(12)]
        if i<5:
            for k in range(5):
                for h in range(2):
                    b=len(DV); t0=t+h*step/2; cc=np.array(pd[(k+(i+h)%2)%5])*rs.uniform(.6,1.1)
                    for q in (k/5,(k+1)/5):
                        for g in (0,1): r_,z_=prof(q); DV.append((C[0]+r_*math.sin(t0+g*step/2),C[1]+r_*math.cos(t0+g*step/2),z_)); DC.append(cc)
                    DF.append((b,b+1,b+3,b+2)); 
                    for A_,B_ in ((b+2,b+3),(b,b+2)): D.append((DV[A_],DV[B_],.025,.025))
    tubes(D,lead,8); paint(mesh(DV,DF,G),np.array(DC))
    # moonlight comes through the glass and lies on the floor in colour
    d=Vector((-.06,-1,-.40)); L_=bpy.data.lights.new('s','SUN'); L_.color=(.86,.93,1); L_.energy=24.; L_.angle=.012; o=bpy.data.objects.new('s',L_); o.rotation_euler=d.to_track_quat('-Z','Y').to_euler(); bpy.context.collection.objects.link(o)
    area((0,-4,7),(0,9,2.5),(.50,.60,1),620,5); wanderer((.0,10.6,.0),0,e=60); fog(.0011,(.60,.74,1),20,(15,330),260); cam((.0,-2.6,2.2),(.0,11,3.55),20)
if __name__=='__main__':
    a=sys.argv[1:]; w,h,spp=[int(q) for q in a[0].split('x')]
    import os,time; os.makedirs('t3',exist_ok=True)
    for i in a[1:]: t=time.time(); reset(); random.seed(int(i)); S[int(i)](); render(os.path.abspath(f't3/{int(i):02d}.png'),w,h,spp); print('DONE',i,round(time.time()-t,1),flush=True)
