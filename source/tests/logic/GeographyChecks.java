package realm.kingdoms;

import java.util.*;

final class GeographyChecks {
    private static void check(boolean value,String tag){
        if(!value)throw new AssertionError(tag);
    }
    private static void expedition(long seed,boolean reverse){
        var origin=new Survey.Cell(864,32,68,4,6,13,5,0,2);
        var next=new Survey.Cell(928,32,68,4,6,13,5,0,2);
        var grove=new Survey.Cell(-992,32,68,2,6,13,5,0,2);
        var forest=new Survey.Cell(-800,32,70,1,6,13,5,0,3);
        var wet=new Survey.Cell(-928,736,66,9,9,13,7,3,3);
        var dry=new Survey.Cell(2016,416,72,2,11,6,5,0,7);
        var blocked=new Survey.Cell(1696,-32,72,0,11,6,5,0,7);
        var remote=new Survey.Cell(3680,32,72,0,11,6,5,0,7);
        var cells=new ArrayList<>(List.of(origin,next,grove,forest,wet,dry,blocked,remote));
        if(reverse)Collections.reverse(cells);
        var map=new Survey(seed,cells,
            List.of(new Survey.Hub(0,0,0,303,0),new Survey.Hub(1,8400,0,303,0)));
        map.roaming=true;
        var m=new Expanse();m.continent=true;m.permit(true);
        var realm=m.realms[0];
        check(map.seek(m,0,0,k->k!=dry.key()&&k!=wet.key()).cell()==wet,"ordinary dispatch prefers nearby land");
        check(m.send(map,realm,k->k!=origin.key()),"reachable origin");
        var town=m.town(1);
        for(int i=0;i<12&&town.stage<1;i++)m.advance(map,k->false,false);
        check(town.stage==1&&m.towns.size()==1,"paid camp before inspection");
        int grain=realm.grain,wood=realm.wood,stone=realm.stone,home=realm.home;
        m.unsuitable(map,town,"protected",k->k==blocked.key());
        check(town.tile()==next.key(),"first retry remains local");
        m.unsuitable(map,town,"protected",k->k==blocked.key());
        check(town.tile()==dry.key(),"prefer dry farmland over another dense forest or wet bank");
        m.unsuitable(map,town,"protected",k->k!=grove.key()&&k!=remote.key());
        check(town.tile()==grove.key(),"a similar climate remains a valid fallback");
        m.unsuitable(map,town,"protected",k->k!=remote.key());
        check(town.awaitingSite()&&town.virgin(),"never extend supply range");
        check(realm.launches==1&&realm.home==home&&realm.grain==grain&&realm.wood==wood&&realm.stone==stone&&
            town.residents==4&&town.stage==1,"same charter, payment and migrants");
    }
    private static int mound(int x,int z,int back,int height){
        return Math.max(0,height-(int)Math.hypot(x+3912,z-(824-back)));
    }
    private static void ridge(){
        // Exercise the original footprint even though new capitals start farther out.
        var seat=new Geography.Plot(0,0,0,75,0,0,0);
        var ramp=new Geography(20261217L,seat,63,(x,z)->90+Math.max(-20,Math.min(20,(824-z)/10)));
        var knob=new Geography(20261217L,seat,63,(x,z)->80+Math.max(mound(x,z,112,9),mound(x,z,204,36)));
        check(!ramp.cliff(-3912,824,0,90)&&!knob.cliff(-3912,824,0,80),"ramp or isolated knob");
        for(int k=0;k<4;k++){
            int dx=new int[]{0,-1,0,1}[k],dz=new int[]{1,0,-1,0}[k];
            var wall=new Geography(20261217L,seat,63,(x,z)->x*dx+z*dz< -40?120:80);
            check(wall.cliff(0,0,k,80),"continuous shelf "+k);
        }
    }
    public static void main(String[] args){
        ridge();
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
            check(g.sites.size()==(height==65?31:1),"extreme "+height);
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
            var icy=new Geography.Ground(){
                public int height(int a,int b){return 60;}
                public boolean freezes(int a,int b,int y){
                    return a==x+187*dx+dz&&b==z+187*dz-dx&&y==62;
                }
            };
            check(new Geography(42,home,63,water).channel(x,z,turn),"five lanes");
            check(!new Geography(42,home,63,icy).channel(x,z,turn),"warm mouth, frozen passage at 187");
            check(!new Geography(42,home,63,bar).channel(x,z,turn),"blocked at 305");
        }
        var rng=new SplittableRandom(0x4d41494e4c414e44L);
        for(int i=0;i<100;i++){
            long seed=rng.nextLong();
            expedition(seed,false);expedition(seed,true);
            Geography.Ground terrain=(x,z)->70+Survey.noise(seed+((long)(x>>7)<<32)+(z>>7),40);
            var a=new Geography(seed,home,63,terrain);
            var b=new Geography(seed,home,63,terrain);
            check(a.sites.equals(b.sites)&&a.sites.stream().filter(s->s.type()==0).count()==11,"determinism "+seed);
            for(var p:a.sites)for(var q:a.sites)if(p.key()<q.key()){
                check(!Geography.overlap(p,q),"overlap");
                if(p.type()==0&&q.type()==0&&q.house()<=7)
                    check(Math.hypot(p.x()-q.x(),p.z()-q.z())>=5000,"capital spacing "+seed);
            }
        }
        System.out.println("GEO-05 repeated rejection, protected sites, dry fallback and supply limits PASS 100 seeds in both orders");
        System.out.println("GEO-01/02/04 synthetic PASS 100 maps, "+keys.cardinality()+" parcels, "+chunks.cardinality()+" chunks");
    }
}
