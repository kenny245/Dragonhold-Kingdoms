"""Coppice groups along the roads, leaving whole unbuilt tracts between them."""
from math import hypot
from random import Random
from marches import bark, lamp, seq, step

from .roundhouse import ring
from .streets import grade, paths, trace


def limb(p, dx, dz, h, material):
    """A stepped limb with full-face contact across every rise."""
    a=b=0
    for n,(x,z) in enumerate(trace(((0,0),(dx,dz)))):
        y=h-2+min(2,n//2)
        p.line(a,y,b,x,z,material)
        p.set(x,y-1,z,material)
        a,b=x,z
    p.post(dx,dz,y,h,material)


def bole(p,size,style,variant):
    height=4+size+(style%4)
    wood=('oak','birch','oak','dark_oak','oak')[style%5]
    leaves=wood+'_leaves persistent=true distance=1'
    material=wood+'_wood'
    p.post(0,0,1,height+1,bark(wood))
    for turn in range(4):
        dx,dz=step(size-1,(style+turn)%3-1,turn)
        h=height-(style+turn)%3
        limb(p,dx,dz,h,material)
        if size>=4:
            a,b=step(1,0,turn)
            p.post(a,b,1,2+(style+turn)%3,material)
            p.set(2*a,1,2*b,material)
        for i in seq(-size,size):
            for j in seq(-size,size):
                for dh in seq(-2,2):
                    if i*i+j*j+dh*dh*3 > size*size-1:
                        continue
                    x,z=dx+i,dz+j
                    if p.get(x,h+dh,z)=='air':
                        p.set(x,h+dh,z,leaves)
    for x in seq(-size,size):
        for z in seq(-size,size):
            d=ring(x,z)
            if d<=size:
                p.post(x,z,height+1,height+2+int(d<=size-2),leaves)
    p.post(0,0,height-1,height+1,bark(wood))
    for x in seq(-2*size,2*size):
        for z in seq(-2*size,2*size):
            d=ring(x,z)
            # Even the tips of the branches get explicit soil underneath.
            if d>size+1 and not any(p.get(x,h,z)!='air' for h in range(height-4,height+3)):
                continue
            seed=(37*x+5*z+style*3)%43
            ground='podzol' if d<=2 else 'grass_block' if seed%6 else 'moss_block'
            p.set(x,0,z,ground)
            if p.get(x,1,z)=='air' and d>=3:
                if seed<4:
                    p.set(x,1,z,'fern')
                elif seed==6:
                    p.set(x,1,z,'azure_bluet')
                elif seed==10:
                    p.set(x,1,z,'mossy_cobblestone')
    # Nursery ties at the lowest fork. No vines or naturally generated supports.
    if variant=='B' and style%3==0:
        for s in (-1,1):
            p.post(s*2,0,1,4,bark('oak'))
            p.line(s*2,4,0,0,0,bark('stripped_oak','x'))
            p.set(s*2,5,0,lamp(False))


def forest(p):
    """Try irregular groups from a limited list along streets. Drop the whole
    tree on a collision. This is independent of terrain discovery and world RNG.
    """
    rng=Random(461)
    taken={(x,z) for x,_,z in p.cells}
    groups=[
        (-41,201),(39,220),(-58,223),(25,265),(-18,262),(-27,168),(32,192),
        (-139,2),(-108,-43),(-204,-47),(-82,-66),(-120,134),(-88,109),
        (45,-118),(119,-87),(164,-159),(208,-101),(113,-180),(89,-91),
        (262,-83),(265,-27),(209,61),(175,173),(234,115),(122,144),
        (131,116),(126,46),(94,71),(148,81),(159,-9),(39,14),(43,62),
        (-8,-24),(-19,-40),(-16,116),(31,136),(21,82),(9,57),
    ]
    for name,points,width in paths():
        if name.startswith('yard_') or name.endswith('_spur'):
            continue
        for (x,z),(a,b) in zip(points,points[1:]):
            norm=hypot(x-a,z-b)
            for n in range(rng.randrange(4,20),int(norm),17 if p.variant=='A' else 25):
                offset=(rng.randint(width+14,width+39) if p.variant=='A' else rng.randint(width+8,width+24))
                offset*=rng.choice((-1,1))
                groups.append((round(x+((a-x)*n+(b-z)*offset)/norm),
                               round(z+((b-z)*n+(x-a)*offset)/norm)))
    accepted=0
    for cx,cz in groups:
        for n in range(5 if p.variant=='A' else 3):
            x=cx+(rng.randint(-24,24) if n else 0)
            z=cz+(rng.randint(-24,24) if n else 0)
            choice=rng.choice((3,4,4,5)) if p.variant=='A' else rng.choice((2,3,3,4))
            size=max(2,choice-(1 if n%2 else 0))
            side=2*size
            if max(abs(x),abs(z))+side>286 or grade(p.variant,z+side)!=grade(p.variant,z-side):
                continue
            if any((a,b) in taken for a in seq(x-side,x+side) for b in seq(z-side,z+side)):
                continue
            style=rng.randrange(36)
            taken.update((a,b) for a in seq(x-side,x+side) for b in seq(z-side,z+side))
            # Reserve a view of the hall from the ring bend. Consume the same
            # placement slot so a changed view cannot reseed distant groves.
            if abs(x-64)<=side+3 and 30<=z<=76:
                continue
            with p.here(x,grade(p.variant,z),z):
                bole(p,size,style,p.variant)
            accepted+=1
    return accepted
