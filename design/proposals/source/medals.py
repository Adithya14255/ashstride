import sys,os,time,math,random
from kit import *
import bpy
def poly(pts,m,z=0,ext=.03,bev=.02,holes=()):
    cu=bpy.data.curves.new('p','CURVE'); cu.dimensions='2D'; cu.fill_mode='BOTH'; cu.extrude=ext; cu.bevel_depth=bev; cu.bevel_resolution=4
    for P in (pts,*holes):
        sp=cu.splines.new('POLY'); sp.points.add(len(P)-1); sp.use_cyclic_u=True
        for i,(x,y) in enumerate(P): sp.points[i].co=(x,y,0,1)
    o=bpy.data.objects.new('p',cu); o.location=(0,0,z); bpy.context.collection.objects.link(o); cu.materials.append(m); return o
def star(n,R,r,rot=90,cx=0,cy=0,sub=1): return [(cx+(R if i%2==0 else r)*math.cos(math.radians(rot+180/n*i)),cy+(R if i%2==0 else r)*math.sin(math.radians(rot+180/n*i))) for i in range(2*n)]
def circ(R,n=96,cx=0,cy=0): return [(cx+R*math.cos(2*math.pi*i/n),cy+R*math.sin(2*math.pi*i/n)) for i in range(n)]
def ngon(n,R,rot=90,round_=.12):
    P=[(R*math.cos(math.radians(rot+360/n*i)),R*math.sin(math.radians(rot+360/n*i))) for i in range(n)]; o=[]
    for i in range(n):
        a,b,c=P[i-1],P[i],P[(i+1)%n]
        p0=[b[k]+(a[k]-b[k])*round_ for k in (0,1)]; p2=[b[k]+(c[k]-b[k])*round_ for k in (0,1)]
        for t in [j/6 for j in range(7)]: o.append(tuple((1-t)**2*p0[k]+2*t*(1-t)*b[k]+t*t*p2[k] for k in (0,1)))
    return o
def spark(R,w=.17,cx=0,cy=0,sy=1.,n=12):
    o=[]
    for q in range(4):
        a=math.radians(90+90*q)
        for i in range(n):
            t=i/n; u=(1-t)**2; v=t**2; p=(u+2*t*(1-t)*w,v+2*t*(1-t)*w); x=p[0]*math.cos(a)-p[1]*math.sin(a); y=p[0]*math.sin(a)+p[1]*math.cos(a); o.append((cx+R*x,cy+R*y*sy))
    return o
def bez(P,n=16):
    o=[]
    for k in range(0,len(P)-1,3):
        a,b,c,d=P[k:k+4]
        for i in range(n): t=i/n; o.append(tuple((1-t)**3*a[j]+3*t*(1-t)**2*b[j]+3*t*t*(1-t)*c[j]+t**3*d[j] for j in (0,1)))
    return o
def prism_mat(rough=.16):
    m=mat((.9,.9,.95),rough,1); nt=m.node_tree; b=next(n for n in nt.nodes if n.type=='BSDF_PRINCIPLED'); N=nt.nodes.new; g=N('ShaderNodeNewGeometry'); s=N('ShaderNodeSeparateXYZ'); a=N('ShaderNodeMath'); a.operation='ARCTAN2'; nt.links.new(g.outputs['Position'],s.inputs[0]); nt.links.new(s.outputs[1],a.inputs[0]); nt.links.new(s.outputs[0],a.inputs[1])
    d=N('ShaderNodeMath'); d.operation='MULTIPLY_ADD'; d.inputs[1].default_value=.159*2; d.inputs[2].default_value=.5; nt.links.new(a.outputs[0],d.inputs[0]); fr=N('ShaderNodeMath'); fr.operation='FRACT'; nt.links.new(d.outputs[0],fr.inputs[0]); h=N('ShaderNodeCombineColor'); h.mode='HSV'; nt.links.new(fr.outputs[0],h.inputs[0]); h.inputs[1].default_value=.52; h.inputs[2].default_value=1; nt.links.new(h.outputs[0],b.inputs['Base Color']); return m
METAL={'gold':((1.,.60,.17),.20),'silver':((.80,.84,.92),.20),'bronze':((.74,.34,.14),.26),'lock':((.055,.058,.075),.48)}
ENAM={'gold':(.13,.035,.30),'silver':(.02,.06,.20),'bronze':(.03,.13,.12),'prism':(.03,.012,.09),'lock':(.012,.013,.02)}
def medal(kind,rim,seam=False):
    reset(); s=bpy.context.scene; s.render.film_transparent=True; bpy.context.scene.view_settings.look='AgX - Medium High Contrast'
    w=s.world.node_tree; bg=next((q for q in w.nodes if q.type=='BACKGROUND'),None) or w.nodes.new('ShaderNodeBackground'); lp=w.nodes.new('ShaderNodeLightPath'); mx=w.nodes.new('ShaderNodeMix'); mx.data_type='RGBA'; mx.inputs[6].default_value=(.03,.032,.06,1); mx.inputs[7].default_value=(.40,.40,.46,1) if rim!='lock' else (.22,.23,.30,1); w.links.new(lp.outputs['Is Glossy Ray'],mx.inputs[0]); w.links.new(mx.outputs[2],bg.inputs[0])
    M=prism_mat(.24) if rim=='prism' else mat(METAL[rim][0],METAL[rim][1]+.05,1); dk=mat([c*.35 for c in (METAL[rim][0] if rim!='prism' else (.5,.45,.7))],.4,1); lock=rim=='lock'
    en=mat(ENAM[rim],.12 if not lock else .5,0); b=next(n for n in en.node_tree.nodes if n.type=='BSDF_PRINCIPLED'); b.inputs['Specular IOR Level'].default_value=.12
    glow={'gold':(1,.80,.45),'silver':(.65,.82,1),'bronze':(1,.62,.30),'prism':(1,.9,1),'lock':(0,0,0),'rk':(1,1,1)}[rim]
    if kind=='blank':
        lights(1,False); return
    # the plate behind, whose outline says what the badge is for
    if kind=='streak':
        for k in range(2): poly(star(16,1.0-.06*k,.82-.04*k,90+11.25*k),(M,dk)[k],-.10-.03*k,.02,.018)
    elif kind=='steps': poly(ngon(6,1.0,90,.16),M,-.10,.03,.03); poly(ngon(6,.93,90,.16),dk,-.05,.012,.01)
    elif kind=='vigil': poly(star(8,1.0,.76,90),M,-.10,.03,.022); poly(star(8,.92,.70,90),dk,-.06,.012,.01)
    else: poly(spark(1.0,.40),M,-.12,.03,.022); poly(star(4,.80,.62,45),dk,-.10,.012,.02); poly(spark(.92,.40),dk,-.075,.01,.01)
    R=.74 if kind!='feat' else .62
    poly(circ(R),M,-.02,.05,.03,(circ(R-.085),)); poly(circ(R-.07),en,-.04,.01,.0); poly(circ(R-.115),M,0,.006,.010,(circ(R-.135),))
    nb=44 if kind!='feat' else 36
    for k in range(nb): a=2*math.pi*k/nb; ball(((R-.005)*math.cos(a),(R-.005)*math.sin(a),.062),.020,M,10)
    # rays cut into the enamel
    ray=mat([min(1,c*2.6+.01) for c in ENAM[rim]],.4,0); next(n for n in ray.node_tree.nodes if n.type=='BSDF_PRINCIPLED').inputs['Specular IOR Level'].default_value=.1
    for k in range(32): a=2*math.pi*k/32; L=(R-.17)*(1 if k%2 else .82); tubes([((.12*math.cos(a),.12*math.sin(a),-.022),(L*math.cos(a),L*math.sin(a),-.022),.002,.010)],ray,6)
    up=.13 if kind in('streak','steps','feat') else 0
    if kind=='streak':
        # the star of the streak inside its ring of steps, as on the home screen
        C=(0,up-.01); core=en if lock else emis({'gold':(1,.42,.06),'silver':(.25,.50,1)}[rim],.9)
        o=ball((*C,.06),.215,core,48)
        poly([(C[0]+x,C[1]+y) for x,y in star(12,.335,.255,90)],M,.0,.02,.012)
        if not lock: ball((C[0]-.05,C[1]+.06,.215),.085,emis({'gold':(1,.80,.40),'silver':(.80,.92,1)}[rim],1.6),24).scale=(1,1,.3)
        t=bpy.data.objects; q=torus((*C,.10),.47,.024,M,(math.radians(68),0,math.radians(-14)))
        p=(C[0]+.33,C[1]-.085); poly(spark(.17,.17,*p),M if lock else emis((1,.95,.88),3),.42,.01,.004)
    elif kind=='steps':
        poly([(-.46,-.20+up),(-.17,.20+up),(-.06,.06+up),(.12,.40+up),(.48,-.20+up)],M,.01,.03,.018)
        poly([(.12,.40+up),(.215,.225+up),(.16,.17+up),(.11,.235+up),(.06,.18+up),(.03,.235+up)],mat((.95,.97,1),.3) if not lock else dk,.062,.004,.006); poly([(-.17,.20+up),(-.105,.115+up),(-.15,.075+up),(-.19,.11+up),(-.235,.10+up)],mat((.95,.97,1),.3) if not lock else dk,.062,.004,.006)
        rd=[(-.05+.10*math.sin(t*5.5)*(1.1-t)*1.4+.10*t,-.22+up+t*.42) for t in [i/24 for i in range(25)]]; tubes([((*rd[i],.066),(*rd[i+1],.066),.030*(1-i/26)+.004,.030*(1-(i+1)/26)+.004) for i in range(24)],en if lock else emis(glow,1.6)); 
        if not lock: poly(spark(.085,.17,.13,.50+up-.02),emis((1,.95,.85),4),.05,.006,.003)
    elif kind=='vigil':
        cr=[(.40*math.cos(a),.40*math.sin(a)) for a in [math.radians(52+256*i/50) for i in range(51)]]+[(.115+.325*math.cos(a),.0+.325*math.sin(a)) for a in [math.radians(292-224*i/50) for i in range(51)]]; cr=[(x*math.cos(.35)-y*math.sin(.35),x*math.sin(.35)+y*math.cos(.35)) for x,y in cr]
        poly(cr,M,.02,.03,.018); poly(spark(.27,.19,.13,.03),en if lock else emis(glow,2.6),.05,.02,.008)
        for a,rr in ((75,.45),(20,.46),(-32,.45)): ball((rr*math.cos(math.radians(a)),rr*math.sin(math.radians(a)),.02),.028,M,12)
    else:
        poly(spark(.40,.20,0,up),M,.02,.03,.02); poly(spark(.27,.22,0,up),en if lock else emis(glow,2.6),.075,.006,.006)
        for k in range(4): a=math.radians(45+90*k); poly(spark(.085,.17,.27*math.cos(a),.27*math.sin(a)+up),M,.02,.014,.006)
    if kind!='vigil':
        # the plaque the number is written on
        yb=-.40 if kind!='feat' else -.36; wd=.50 if kind!='feat' else .47; h=.155
        P=[(-wd,yb+h),(wd,yb+h),(wd+.09,yb),(wd,yb-h),(-wd,yb-h),(-wd-.09,yb)]; poly(P,M,.07,.03,.02); q=.82; pl=mat((.018,.012,.035) if not lock else (.01,.01,.014),.4); next(n for n in pl.node_tree.nodes if n.type=='BSDF_PRINCIPLED').inputs['Specular IOR Level'].default_value=.1; poly([(x*.955,yb+(y-yb)*q) for x,y in P],pl,.122,.002,.002)
    if seam:
        rs=random.Random(5); g=mat((1.,.60,.17),.18,1,(1,.6,.2),.25); pts=[(-.52+.13*k,.50-.115*k+rs.uniform(-.06,.06)) for k in range(9)]
        pts=[(x,y) for x,y in pts if math.hypot(x,y)<R-.05]; tubes([((*pts[i],.085),(*pts[i+1],.085),.017,.017) for i in range(len(pts)-1)],g); [ball((*p,.085),.018,g,10) for p in pts]
        for i in (2,4,5): p=pts[min(i,len(pts)-1)]; tubes([((*p,.085),(p[0]+rs.uniform(-.05,.2),p[1]+rs.uniform(.08,.2),.08),.012,.004)],g)
    lights(1 if not lock else 1.3,lock)
def lights(e,lock):
    area((-2.6,2.9,1.9),(0,0,0),(1,.96,.90),95*e,1.5); area((3.0,1.2,1.3),(0,0,0),(.55,.68,1),46*e,1.6); area((.4,-3.2,1.1),(0,0,0),(1,.62,.45),30*e,2.2); area((-3.2,-1.2,.9),(0,0,0),(.75,.6,1),16*e,1.4); sun((math.radians(24),math.radians(-20),0),(1,1,1),.55*e,.25)
    c=cam((0,-.50,6),(0,0,0),50); c.data.type='ORTHO'; c.data.ortho_scale=2.16
RANK=[('wanderer',(.42,.44,.50),(.02,.024,.035)),('stargazer',(.36,.62,.34),(.012,.05,.03)),('navigator',(.22,.52,.80),(.008,.04,.10)),('voyager',(.50,.34,.88),(.04,.014,.12)),('luminary',(.90,.42,.18),(.09,.02,.008)),('starbearer',(.82,.86,.95),(.025,.05,.12)),('celestial',(1.,.62,.18),(.12,.035,.20)),('immortal',(1.,.36,.55),(.12,.006,.05))]
def shieldp(r): return [(x*r,-y*r) for x,y in [(-.9,-.80)]+bez([(-.9,-.80),(-.5,-.80),(-.2,-.92),(0,-1.02),(.2,-.92),(.5,-.80),(.9,-.80),(.92,.3),(.45,.8),(0,1.08),(-.45,.8),(-.92,.3),(-.9,-.80)])[1:]]
def wing(sgn,m,n,z=-.09,r0=.50,L=.62,a0=62,da=17):
    for k in range(n):
        a=math.radians(a0-da*k); l=L*(1-.10*k); c0=(r0*math.cos(a)*1.0,r0*math.sin(a)*1.0-.02); d=(math.cos(a*.75),math.sin(a*.75)); nrm=(-d[1],d[0]); w=.085
        P=bez([(c0[0]-nrm[0]*w,c0[1]-nrm[1]*w),(c0[0]+d[0]*l*.5-nrm[0]*w*1.3,c0[1]+d[1]*l*.5-nrm[1]*w*1.3),(c0[0]+d[0]*l*.9-nrm[0]*w*.4,c0[1]+d[1]*l*.9-nrm[1]*w*.4),(c0[0]+d[0]*l,c0[1]+d[1]*l),(c0[0]+d[0]*l*.8+nrm[0]*w*.9,c0[1]+d[1]*l*.8+nrm[1]*w*.9),(c0[0]+d[0]*l*.4+nrm[0]*w,c0[1]+d[1]*l*.4+nrm[1]*w),(c0[0]+nrm[0]*w,c0[1]+nrm[1]*w)],10)
        poly([(sgn*x,y) for x,y in P],m,z-.02*k,.014,.012)
def rank(t):
    name,col,ec=RANK[t]; METAL['rk']=(col,.24); ENAM['rk']=ec; medal('blank','rk'); M=mat(col,.27,1); dk=mat([c*.32 for c in col],.4,1); hi=mat([min(1,c*1.15+.12) for c in col],.2,1); R=.60
    shape=[lambda r:circ(r*.98),lambda r:ngon(4,r*1.16,90,.10),lambda r:ngon(5,r*1.10,90,.12),lambda r:ngon(6,r*1.08,90,.10),lambda r:ngon(8,r*1.05,67.5,.10),lambda r:shieldp(r*1.06),lambda r:star(8,r*1.20,r*.90,90),lambda r:star(12,r*1.18,r*.94,90)][t]
    if t>=2: poly(star([0,0,5,6,8,8,8,12][t],[0,0,.92,.95,.97,.80,1.0,1.02][t],[0,0,.50,.60,.70,.60,.78,.84][t],90 if t not in(3,) else 120),dk,-.14,.012,.014)
    if t>=5: [wing(s,hi if t<7 else M,(4,5,6)[t-5],-.11,.48,(.46,.52,.58)[t-5]) for s in (-1,1)]
    poly(shape(R),M,-.03,.05,.03); poly(shape(R*.86),dk,.054,.004,.006); poly(shape(R*.80),M,.062,.006,.010,(shape(R*.74),)); 
    en=mat(ec,.4); next(n for n in en.node_tree.nodes if n.type=='BSDF_PRINCIPLED').inputs['Specular IOR Level'].default_value=.1; poly(shape(R*.75),en,.064,.004,.0)
    ray=mat([min(1,c*2.2+.006) for c in ec],.4); 
    for k in range(24): a=2*math.pi*k/24; L=R*.60*(1 if k%2 else .84); tubes([((.10*math.cos(a),.10*math.sin(a),.069),(L*math.cos(a),L*math.sin(a),.069),.001,.007)],ray,6)
    g=emis({5:(.6,.8,1),6:(1,.75,.35),7:(1,.55,.75)}.get(t,tuple(min(1,c*1.2) for c in col)),2.2)
    if t>=1: poly(spark(.12 if t<5 else .16,.17,0,R*(1.16,1.16,1.10,1.08,1.0,.86,1.20,1.18)[t]*.93+.02),g,.10,.01,.006)
    if t==0:
        for k in range(24): a=2*math.pi*k/24; ball((R*.90*math.cos(a),R*.90*math.sin(a),.05),.018,M,10)
    if t==7: torus((0,0,-.16),.98,.014,hi); [ball((.98*math.cos(a),.98*math.sin(a),-.14),.035,g,14) for a in [math.radians(q) for q in (200,235,270,305,340)]]
JOBS=[('streak','gold'),('streak','silver'),('steps','bronze'),('steps','silver'),('steps','gold'),('steps','prism'),*[('vigil',r) for r in('bronze','silver','gold','prism')],*[('feat',r) for r in('bronze','silver','gold','prism')],*[(k,'lock') for k in('streak','steps','vigil','feat')],*[('rank',t) for t in range(8)]]
if __name__=='__main__':
    sz,spp=[int(q) for q in sys.argv[1].split('@')[-1].split('x')]; os.makedirs('med',exist_ok=True); os.makedirs('medf',exist_ok=True)
    for i in sys.argv[2:]:
        k,r=JOBS[int(i)]; t=time.time(); rank(r) if k=='rank' else medal(k,r,k=='streak' and r=='silver'); s=bpy.context.scene; s.render.image_settings.color_mode='RGBA'; LAMP[0]=None; MOON[1]=0; s.view_layers[0].use_pass_combined=True; render(os.path.abspath(f'{sys.argv[1].split("@")[0] if "@" in sys.argv[1] else "med"}/{k}_{r}.png'),sz,sz,spp); print('DONE',i,k,r,round(time.time()-t,1),flush=True)
