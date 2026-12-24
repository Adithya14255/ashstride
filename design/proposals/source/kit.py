import bpy, math, random, numpy as np, sys
from mathutils import Vector
def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s=bpy.context.scene; s.render.engine='CYCLES'; c=s.cycles; c.device='CPU'
    c.use_denoising=True; c.denoiser='OPENIMAGEDENOISE'; c.max_bounces=6; c.volume_bounces=0; c.transmission_bounces=6; c.caustics_reflective=False; c.caustics_refractive=False
    c.sample_clamp_indirect=4; s.view_settings.view_transform='AgX'
    try: s.view_settings.look='AgX - Punchy'
    except Exception as e: print(e)
    w=bpy.data.worlds.new('w'); s.world=w; w.use_nodes=True
    return s
_m={}
def mat(color,rough=.8,metal=0,emit=None,es=0,trans=0,ior=1.45,bump=0,bscale=4,name=None,alpha=1):
    m=bpy.data.materials.new(name or 'm'); m.use_nodes=True; nt=m.node_tree; b=next(n for n in nt.nodes if n.type=='BSDF_PRINCIPLED')
    b.inputs['Base Color'].default_value=(*color,1); b.inputs['Roughness'].default_value=rough; b.inputs['Metallic'].default_value=metal
    b.inputs['Transmission Weight'].default_value=trans; b.inputs['IOR'].default_value=ior
    if emit: b.inputs['Emission Color'].default_value=(*emit,1); b.inputs['Emission Strength'].default_value=es
    if bump:
        tc=nt.nodes.new('ShaderNodeTexCoord'); n=nt.nodes.new('ShaderNodeTexNoise'); n.inputs['Scale'].default_value=bscale; n.inputs['Detail'].default_value=8
        bp=nt.nodes.new('ShaderNodeBump'); bp.inputs['Strength'].default_value=bump; bp.inputs['Distance'].default_value=.2
        nt.links.new(tc.outputs['Object'],n.inputs['Vector']); nt.links.new(n.outputs[0],bp.inputs['Height']); nt.links.new(bp.outputs[0],b.inputs['Normal'])
        r=nt.nodes.new('ShaderNodeValToRGB'); r.color_ramp.elements[0].position=.3; r.color_ramp.elements[1].position=.75
        r.color_ramp.elements[0].color=(*[x*.45 for x in color],1); r.color_ramp.elements[1].color=(*[min(1,x*1.35) for x in color],1)
        nt.links.new(n.outputs[0],r.inputs[0]); nt.links.new(r.outputs[0],b.inputs['Base Color'])
    return m
def emis(color,s): return mat((0,0,0),1,0,color,s)
def mesh(v,f,m,smooth=False,loc=(0,0,0),rot=(0,0,0),scale=(1,1,1)):
    me=bpy.data.meshes.new('o'); me.from_pydata([tuple(map(float,x)) for x in v],[],[tuple(map(int,x)) for x in f]); me.update()
    if smooth: me.polygons.foreach_set('use_smooth',[True]*len(me.polygons))
    o=bpy.data.objects.new('o',me); bpy.context.collection.objects.link(o); o.location=loc; o.rotation_euler=rot; o.scale=scale
    if m: me.materials.append(m)
    return o
def _obj(m,smooth=False,bevel=0):
    o=bpy.context.object
    if m: o.data.materials.append(m)
    if smooth: bpy.ops.object.shade_smooth()
    if bevel: b=o.modifiers.new('b','BEVEL'); b.width=bevel; b.segments=2
    return o
def box(loc,size,m,rot=(0,0,0),bevel=0):
    a,b,c=[q/2 for q in size]; v=[(-a,-b,-c),(a,-b,-c),(a,b,-c),(-a,b,-c),(-a,-b,c),(a,-b,c),(a,b,c),(-a,b,c)]; o=mesh(v,[(0,3,2,1),(4,5,6,7),(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7)],m,False,loc,rot)
    if bevel: q=o.modifiers.new('b','BEVEL'); q.width=min(bevel,min(size)*.45); q.segments=2
    return o
def boxes(items,m):
    from mathutils import Matrix,Euler
    v=[];f=[]
    for loc,size,rot in items:
        a,b,c=[q/2 for q in size]; M=Euler(rot).to_matrix(); k=len(v); L=Vector(loc)
        v+=[tuple(M@Vector(p)+L) for p in ((-a,-b,-c),(a,-b,-c),(a,b,-c),(-a,b,-c),(-a,-b,c),(a,-b,c),(a,b,c),(-a,b,c))]; f+=[tuple(k+q for q in g) for g in ((0,3,2,1),(4,5,6,7),(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7))]
    return mesh(v,f,m)
def cyl(loc,r,h,m,rot=(0,0,0),r2=None,n=24,smooth=True): bpy.ops.mesh.primitive_cone_add(vertices=n,radius1=r,radius2=r if r2 is None else r2,depth=h,location=loc,rotation=rot); return _obj(m,smooth)
def ball(loc,r,m,seg=32): bpy.ops.mesh.primitive_uv_sphere_add(radius=r,location=loc,segments=seg,ring_count=seg//2); return _obj(m,True)
def torus(loc,R,r,m,rot=(0,0,0)): bpy.ops.mesh.primitive_torus_add(major_radius=R,minor_radius=r,location=loc,rotation=rot,major_segments=64,minor_segments=16); return _obj(m,True)
def rock(loc,r,m,seed=0,squash=.7,jit=.25):
    bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=3,radius=r,location=loc); o=bpy.context.object; rs=np.random.RandomState(seed)
    d=rs.normal(size=(7,3)); d/=np.linalg.norm(d,axis=1)[:,None]; c=rs.uniform(.62,.95,7)
    for v in o.data.vertices:
        p=np.array(v.co)/r
        for k in range(7):
            q=p@d[k]
            if q>c[k]: p=p-(q-c[k])*d[k]
        v.co=Vector(p*r*(1,1,squash))
    o.rotation_euler=(0,0,rs.uniform(0,6)); return _obj(m)
def vnoise(x,y,seed=0):
    xi=np.floor(x).astype(int); yi=np.floor(y).astype(int); xf=x-xi; yf=y-yi
    def h(a,b): n=np.sin(a*127.1+b*311.7+seed*74.7)*43758.5453; return n-np.floor(n)
    u=xf**3*(xf*(xf*6-15)+10); v=yf**3*(yf*(yf*6-15)+10)
    return (h(xi,yi)*(1-u)+h(xi+1,yi)*u)*(1-v)+(h(xi,yi+1)*(1-u)+h(xi+1,yi+1)*u)*v
def fbm(x,y,o=6,seed=0,ridge=False):
    a=.5; s=np.zeros_like(x,dtype=float); f=1.
    for i in range(o):
        n=vnoise(x*f+i*17.3,y*f+i*9.1,seed)
        s+=a*((1-abs(2*n-1))**2 if ridge else n); a*=.5; f*=2.03
    return s
def terrain(fn,m,x=(-40,40),y=(-10,120),n=(260,300),smooth=True):
    X,Y=np.meshgrid(np.linspace(*x,n[0]),np.linspace(0,1,n[1])**1.7*(y[1]-y[0])+y[0]); Z=fn(X,Y)
    v=np.stack([X,Y,Z],-1).reshape(-1,3); i=np.arange(n[0]*n[1]).reshape(n[1],n[0])
    f=np.stack([i[:-1,:-1],i[:-1,1:],i[1:,1:],i[1:,:-1]],-1).reshape(-1,4); return mesh(v,f,m,smooth)
def tubes(segs,m,n=7):
    v=[];f=[]
    for a,b,ra,rb in segs:
        a=np.array(a,float);b=np.array(b,float);d=b-a;L=np.linalg.norm(d)
        if L<1e-6: continue
        d/=L;u=np.cross(d,(0,0,1) if abs(d[2])<.9 else (1,0,0));u/=np.linalg.norm(u);w=np.cross(d,u);k=len(v)
        for p,r in ((a,ra),(b,rb)):
            for i in range(n): t=2*math.pi*i/n; v.append(p+r*(math.cos(t)*u+math.sin(t)*w))
        for i in range(n): j=(i+1)%n; f.append((k+i,k+j,k+n+j,k+n+i))
    return mesh(v,f,m,True)
def tree(loc,h,m,seed=0,spread=.55,depth=5,r=None,lean=0):
    rs=random.Random(seed); segs=[];tips=[]
    def go(p,d,L,r,k):
        q=p
        for s in range(3):
            nd=(d+Vector((rs.gauss(0,.10),rs.gauss(0,.10),rs.gauss(0,.05)))).normalized(); e=q+nd*L/3; r2=r*.86; segs.append((q,e,r,r2)); q=e;d=nd;r=r2
        if k==0: tips.append(q); return
        for i in range(2 if k<depth-1 else 3):
            az=rs.uniform(0,6.28); sp=rs.uniform(.6,1.2)*spread
            nd=(d+Vector((math.cos(az)*sp,math.sin(az)*sp,rs.uniform(-.1,.25)))).normalized(); go(q,nd,L*rs.uniform(.6,.82),r*.68,k-1)
    go(Vector(loc),Vector((lean,0,1)).normalized(),h*.42,r or h*.035,depth); tubes(segs,m); return tips
def light(loc,color,e,size=.1): l=bpy.data.lights.new('l','POINT'); l.color=color; l.energy=e; l.shadow_soft_size=size; o=bpy.data.objects.new('l',l); o.location=loc; bpy.context.collection.objects.link(o); return o
def sun(rot,color,e,angle=.02): l=bpy.data.lights.new('s','SUN'); l.color=color; l.energy=e; l.angle=angle; o=bpy.data.objects.new('s',l); o.rotation_euler=rot; bpy.context.collection.objects.link(o); return o
def spot(loc,to,color,e,ang=.6,size=.3):
    l=bpy.data.lights.new('sp','SPOT'); l.color=color; l.energy=e; l.spot_size=ang; l.spot_blend=.6; l.shadow_soft_size=size; o=bpy.data.objects.new('sp',l); o.location=loc; o.rotation_euler=(Vector(to)-Vector(loc)).to_track_quat('-Z','Y').to_euler(); bpy.context.collection.objects.link(o)
def area(loc,to,color,e,size=2):
    l=bpy.data.lights.new('a','AREA'); l.color=color; l.energy=e; l.size=size; o=bpy.data.objects.new('a',l); o.location=loc; o.rotation_euler=(Vector(to)-Vector(loc)).to_track_quat('-Z','Y').to_euler(); bpy.context.collection.objects.link(o); o.visible_camera=False
def cam(loc,to,lens=35):
    c=bpy.data.cameras.new('c'); c.lens=lens; o=bpy.data.objects.new('c',c); o.location=loc; o.rotation_euler=(Vector(to)-Vector(loc)).to_track_quat('-Z','Y').to_euler(); bpy.context.collection.objects.link(o); bpy.context.scene.camera=o; return o
def fog(dens,color=(.5,.6,.9),top=8,y=(-14,140),x=70,aniso=.35,falloff=True):
    m=bpy.data.materials.new('fog'); m.use_nodes=True; nt=m.node_tree; nt.nodes.clear(); o=nt.nodes.new('ShaderNodeOutputMaterial'); p=nt.nodes.new('ShaderNodeVolumePrincipled')
    p.inputs['Color'].default_value=(*color,1); p.inputs['Density'].default_value=dens; p.inputs['Anisotropy'].default_value=aniso; nt.links.new(p.outputs[0],o.inputs['Volume'])
    if falloff:
        g=nt.nodes.new('ShaderNodeNewGeometry'); s=nt.nodes.new('ShaderNodeSeparateXYZ'); mr=nt.nodes.new('ShaderNodeMapRange'); mr.inputs[1].default_value=0; mr.inputs[2].default_value=top; mr.inputs[3].default_value=dens; mr.inputs[4].default_value=0
        nt.links.new(g.outputs['Position'],s.inputs[0]); nt.links.new(s.outputs[2],mr.inputs[0]); nt.links.new(mr.outputs[0],p.inputs['Density'])
    b=box((0,(y[0]+y[1])/2,top/2-3),(2*x,y[1]-y[0],top+6),m); return b
def sky(zen,hor,stars=1.,neb=(.25,.2,.5),nebs=.35,glow=None,gdir=(0,1,.05),gpow=20,gs=1.,hw=.35):
    nt=bpy.context.scene.world.node_tree; nt.nodes.clear(); N=nt.nodes.new; L=nt.links.new
    o=N('ShaderNodeOutputWorld'); bg=N('ShaderNodeBackground'); L(bg.outputs[0],o.inputs[0]); tc=N('ShaderNodeTexCoord'); g=tc.outputs['Generated']
    sp=N('ShaderNodeSeparateXYZ'); L(g,sp.inputs[0]); r=N('ShaderNodeValToRGB'); r.color_ramp.elements[0].position=0; r.color_ramp.elements[0].color=(*hor,1); r.color_ramp.elements[1].position=hw; r.color_ramp.elements[1].color=(*zen,1); L(sp.outputs[2],r.inputs[0]); cur=r.outputs[0]
    def add(c,f=None):
        nonlocal cur
        a=N('ShaderNodeMix'); a.data_type='RGBA'; a.blend_type='ADD'; a.inputs[0].default_value=1; 
        if f is not None: L(f,a.inputs[0])
        L(cur,a.inputs[6])
        if isinstance(c,tuple): a.inputs[7].default_value=(*c,1)
        else: L(c,a.inputs[7])
        cur=a.outputs[2]
    def math_(op,a,b=None,cl=False):
        m=N('ShaderNodeMath'); m.operation=op; m.use_clamp=cl
        for i,q in enumerate((a,b)):
            if q is None: continue
            if isinstance(q,(int,float)): m.inputs[i].default_value=q
            else: L(q,m.inputs[i])
        return m.outputs[0]
    n1=N('ShaderNodeTexNoise'); n1.inputs['Scale'].default_value=2.2; n1.inputs['Detail'].default_value=9; n1.inputs['Roughness'].default_value=.62; L(g,n1.inputs['Vector'])
    vr=N('ShaderNodeVectorMath'); vr.operation='DOT_PRODUCT'; L(g,vr.inputs[0]); vr.inputs[1].default_value=Vector((.55,-.25,.62)).normalized()
    band=math_('POWER',math_('SUBTRACT',1,math_('ABSOLUTE',math_('ADD',vr.outputs['Value'],math_('MULTIPLY',math_('SUBTRACT',n1.outputs[0],.5),.5))),cl=True),5)
    nn=math_('MULTIPLY',math_('MULTIPLY',band,math_('POWER',n1.outputs[0],2.2)),nebs*4); add(neb,nn)
    if stars:
        for sc,th,st in ((90,.045,3.),(170,.05,1.2),(45,.022,9.)):
            v=N('ShaderNodeTexVoronoi'); v.inputs['Scale'].default_value=sc; L(g,v.inputs['Vector'])
            d=math_('LESS_THAN',v.outputs['Distance'],th*1.6); wn=N('ShaderNodeSeparateColor'); L(v.outputs['Color'],wn.inputs[0]); k=math_('POWER',wn.outputs[0],5)
            add((.85,.9,1),math_('MULTIPLY',math_('MULTIPLY',d,k),st*stars))
    if glow:
        vd=N('ShaderNodeVectorMath'); vd.operation='DOT_PRODUCT'; L(g,vd.inputs[0]); vd.inputs[1].default_value=Vector(gdir).normalized(); add(glow,math_('MULTIPLY',math_('POWER',math_('MAXIMUM',vd.outputs['Value'],0),gpow),gs))
    # ADD mix clamps factor at 1, so scale through repeated bg strength
    for l in nt.nodes:
        if l.type=='MIX': l.clamp_factor=False
    L(cur,bg.inputs[0])
LAMP=[None]
def wanderer(loc,face=0,s=1.,color=(1,.62,.26),e=60,staff=True):
    c=mat((.075,.06,.095),.85,bump=.5,bscale=7); x,y,z=loc; n=48
    prof=[(.46,0,.05),(.42,.18,.02),(.36,.5,0),(.31,.85,0),(.285,1.12,0),(.29,1.27,0),(.25,1.37,0),(.13,1.44,0)]
    v=[];f=[]
    for k,(r,h,bk) in enumerate(prof):
        for i in range(n):
            t=2*math.pi*i/n; w=1+(.13*math.sin(t*7+k*.35)+.05*math.sin(t*3+1))*max(0,1-h/1.15); v.append((r*w*math.cos(t)*1.08,r*w*math.sin(t)*.72-bk*2,h+(.05*math.sin(t*5) if k==0 else 0)))
    for k in range(len(prof)-1):
        for i in range(n): j=(i+1)%n; f.append((k*n+i,k*n+j,k*n+n+j,k*n+n+i))
    mesh(v,f,c,True,loc,(0,0,face),(s,s,s))
    # hood: a soft egg drawn to a small point at the back
    hv=[];hf=[];m_=18
    for k in range(m_+1):
        p=math.pi*k/m_
        for i in range(n):
            t=2*math.pi*i/n; r=.185*math.sin(p); hh=1.56-.215*math.cos(math.pi-p)*-1; pt=max(0,(p/math.pi-.62))*0; yb=-.10*max(0,1-abs(k-5)/5)
            hv.append((r*math.cos(t),r*math.sin(t)*1.12+yb,1.57+.215*math.cos(p)))
    for k in range(m_):
        for i in range(n): j=(i+1)%n; hf.append((k*n+i,k*n+n+i,k*n+n+j,k*n+j))
    mesh(hv,hf,c,True,loc,(0,0,face),(s,s,s))
    pk=mat((.10,.06,.04),.9); o=box((x-math.sin(face)*-.0,y-.27*s,z+1.02*s),(.36*s,.2*s,.46*s),pk,(0,0,face),.07*s); o=cyl((x,y-.27*s,z+1.31*s),.085*s,.44*s,pk,(0,math.pi/2,face))
    if staff:
        dx,dy=math.cos(face)*.50*s,math.sin(face)*.50*s; wd=mat((.14,.09,.05)); tubes([((x+dx*.96,y+dy,z),(x+dx,y+dy,z+1.95*s),.022*s,.017*s),((x+dx,y+dy,z+1.95*s),(x+dx*1.28,y+dy,z+2.02*s),.016*s,.012*s)],wd)
        p=(x+dx*1.28,y+dy,z+1.80*s); tubes([((x+dx*1.28,y+dy,z+2.02*s),(p[0],p[1],p[2]+.1*s),.006*s,.006*s)],wd); ball(p,.085*s,emis(color,16)); light(p,color,e*s*s,.09); LAMP[0]=p
def crystal(loc,h,r,m,seed=0,tilt=.2):
    rs=random.Random(seed); n=6; v=[(r*math.cos(i*math.pi/3)*rs.uniform(.8,1.1),r*math.sin(i*math.pi/3)*rs.uniform(.8,1.1),-h*.1) for i in range(n)]
    v+=[(q[0]*1.12,q[1]*1.12,h*rs.uniform(.55,.78)) for q in v]; v.append((rs.uniform(-.2,.2)*r,rs.uniform(-.2,.2)*r,h)); f=[(i,(i+1)%n,n+(i+1)%n,n+i) for i in range(n)]+[(n+i,n+(i+1)%n,2*n) for i in range(n)]
    return mesh(v,f,m,False,loc,(rs.uniform(-tilt,tilt),rs.uniform(-tilt,tilt),rs.uniform(0,6)))
MOON=[(.55,.65,1),.9]
def arch(c,w,h,ang,m,rise=.95,n=9,gap=(),d=.95,t=.72):
    """Two solid piers and a pointed arch whose stones really touch."""
    ca,sa=math.cos(ang),math.sin(ang); rs=random.Random(int(c[0]*7+c[1]*3)); k=max(2,int(h/.75)); hh=h/k
    for s in (-1,1):
        for i in range(k): box((c[0]+s*w/2*ca,c[1]+s*w/2*sa,c[2]+hh*(i+.5)),(t*rs.uniform(1.0,1.1),d*rs.uniform(.97,1.05),hh*.985),m,(0,0,ang+rs.uniform(-.02,.02)),.04)
        box((c[0]+s*w/2*ca,c[1]+s*w/2*sa,c[2]+h),(t*1.4,d*1.25,.2),m,(0,0,ang),.04)
    P=[]
    for i in range(n+1):
        q=i/n*2-1; P.append((q*w/2,h+w*rise*(1-abs(q)**1.9)))
    for i in range(n):
        if i in gap: continue
        a,b=P[i],P[i+1]; u=(a[0]+b[0])/2; z=(a[1]+b[1])/2+.12; L=math.hypot(b[0]-a[0],b[1]-a[1]); th=math.atan2(b[1]-a[1],b[0]-a[0]); box((c[0]+u*ca,c[1]+u*sa,c[2]+z),(L*1.12,d*.92,t*.85),m,(0,-th,ang) if ang==0 else (0,-th,ang),.04)
def flame(p,s=1,c=None):
    prof=[(0,0),(.30,.10),(.40,.32),(.36,.6),(.24,1.0),(.11,1.4),(0.01,1.8)]; rs=random.Random(int(p[0]*9+p[1]))
    for k,(sc,cc,e) in enumerate(((1,(1,.20,.03),2.6),(.68,(1,.45,.08),8),(.38,(1,.8,.4),20))):
        n=18; ph=rs.uniform(0,6); v=[(r*s*sc*math.cos(2*math.pi*i/n)+.10*s*math.sin(h*3+ph)*h,-.14*k*s+r*s*sc*math.sin(2*math.pi*i/n),h*s*(sc*.55+.45)*(1 if k==0 else .8)) for r,h in prof for i in range(n)]
        mesh(v,[(a*n+i,a*n+(i+1)%n,(a+1)*n+(i+1)%n,(a+1)*n+i) for a in range(len(prof)-1) for i in range(n)],emis(cc,e),True,p)
def render(path,w=960,h=600,spp=40):
    from bpy_extras.object_utils import world_to_camera_view as wc
    import json
    if MOON[1]: sun((math.radians(-58),0,math.radians(-34)),MOON[0],MOON[1],.03)
    for l in bpy.data.objects:
        if l.type=='LIGHT' and l.data.type=='POINT' and l.data.shadow_soft_size>=.99: l.visible_glossy=False; l.visible_transmission=False
    s=bpy.context.scene; s.render.resolution_x=w; s.render.resolution_y=h; s.cycles.samples=spp; s.render.filepath=path; s.render.image_settings.file_format='PNG'; s.render.image_settings.color_depth='16'; bpy.context.view_layer.update()
    q=wc(s,s.camera,Vector(LAMP[0])) if LAMP[0] else (0,0); json.dump([round(q[0],4),round(1-q[1],4)],open(path.replace('.png','.json'),'w')); bpy.ops.render.render(write_still=True)
