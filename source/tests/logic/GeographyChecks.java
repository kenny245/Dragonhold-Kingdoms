package realm.kingdoms;

import java.util.*;

final class GeographyChecks {
    private static void check(boolean value,String tag){
        if(!value)throw new AssertionError(tag);
    }
    public static void main(String[] args){
        var keys=new BitSet();
        for(int x=-16352;x<16384;x+=64)for(int z=-16352;z<16384;z+=64){
            int key=LandGrid.tile(x,z);
            check(LandGrid.valid(key)&&!keys.get(key)&&LandGrid.x(key)==x&&LandGrid.z(key)==z,"GEO-02 "+key);
            keys.set(key);
            if(x>=-4096&&x<4096&&z>=-4096&&z<4096)
                check(key==(x+4096)/64+(z+4096)/64*128,"legacy cell");
        }
        check(LandGrid.tile(-16385,0)<0&&LandGrid.tile(0,16384)<0&&LandGrid.tile(Integer.MAX_VALUE,0)<0,"outer edge");
        var chunks=new BitSet();
        for(int x=-1024;x<1024;x++)for(int z=-1024;z<1024;z++){
            int key=LandGrid.chunk(x,z);
            if(key<0||chunks.get(key))throw new AssertionError("chunk collision "+key);
            chunks.set(key);
        }
        check(LandGrid.chunk(-1025,0)<0&&LandGrid.chunk(0,1024)<0,"chunk edge");
        var home=new Geography.Plot(0,0,0,65,-56,0,0);
        for(var height:List.of(8,65,222)){
            var g=new Geography(42,home,63,(x,z)->height);
            check(g.sites.size()==(height==65?25:1),"extreme "+height);
            if(height==65){
                check(g.sites.stream().anyMatch(s->s.house()==7&&s.type()==0&&s.variant()==3),"iron plain");
                check(g.sites.stream().anyMatch(s->s.house()==5&&s.type()==0&&s.variant()==2),"tide dry");
            }
        }
        for(int turn=0;turn<4;turn++){
            int dx=new int[]{0,-1,0,1}[turn],dz=new int[]{1,0,-1,0}[turn];
            int x=-4552,z=3688;
            Geography.Ground water=(a,b)->60;
            Geography.Ground bar=(a,b)->a==x+305*dx+2*dz&&b==z+305*dz-2*dx?63:60;
            check(new Geography(42,home,63,water).channel(x,z,turn),"five lanes");
            check(!new Geography(42,home,63,bar).channel(x,z,turn),"blocked at 305");
        }
        var rng=new SplittableRandom(0x4d41494e4c414e44L);
        for(int i=0;i<100;i++){
            long seed=rng.nextLong();
            Geography.Ground terrain=(x,z)->70+Survey.noise(seed+((long)(x>>7)<<32)+(z>>7),40);
            var a=new Geography(seed,home,63,terrain);
            var b=new Geography(seed,home,63,terrain);
            check(a.sites.equals(b.sites)&&a.sites.stream().filter(s->s.type()==0).count()==11,"determinism "+seed);
            for(var p:a.sites)for(var q:a.sites)if(p.key()!=q.key())check(!Geography.overlap(p,q),"overlap");
        }
        System.out.println("GEO-01/02/04 synthetic PASS 100 maps, "+keys.cardinality()+" parcels, "+chunks.cardinality()+" chunks");
    }
}
