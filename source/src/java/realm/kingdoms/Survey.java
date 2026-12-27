package realm.kingdoms;

import java.io.*;
import java.util.*;
import java.util.function.IntPredicate;

/** A survey is a set of terrain observations, never a predetermined set of colonies. */
public final class Survey {
    public record Cell(int x,int z,int y,int slope,int soil,int forest,int rock,int water,int biome){
        int key(){return tile(x,z);}
    }
    public record Hub(int house,int x,int z,int radius,int type){}
    final List<Cell> cells=new ArrayList<>();
    boolean roaming,scouting;
    final List<Hub> hubs;
    final long seed;
    final boolean continent;
    // The server supplies its live, indexed control map. Standalone survey
    // tools have no territorial layer.
    interface Ground {
        boolean camp(int owner,int x,int z);
        default void update(Expanse.Town town){}
        default void refresh(){}
    }
    final Ground ground;
    public Survey(long salt,List<Cell> source,List<Hub> hubs) {
        this(salt,source,hubs,(owner,x,z)->true);
    }
    Survey(long salt,List<Cell> source,List<Hub> hubs,Ground ground) {
        this.ground=ground;
        this.seed=salt;this.hubs=List.copyOf(hubs);
        continent=hubs.stream().anyMatch(h->h.house>0&&h.radius>=303);
        for(Cell c:source)if(available(c.x,c.z))cells.add(c);
    }
    boolean available(int x,int z){
        if(continent){
            var seat=hubs.get(0);
            if(!LandGrid.inside(x,z)||dist(x,z,seat.x,seat.z)>Geography.REACH||
                    Math.max(Math.abs(x-seat.x),Math.abs(z-seat.z))<755)return false;
        }else if(!inRange(x,z))return false;
        for(Hub h:hubs)if(dist(x,z,h.x,h.z)<h.radius+139||
                continent&&Math.abs(x-h.x)<h.radius+96&&Math.abs(z-h.z)<h.radius+96)return false;
        return true;
    }
    static boolean inRange(int x,int z){return Math.max(Math.abs(x),Math.abs(z))>=755&&Math.hypot(x,z)<=3820;}
    static int tile(int x,int z){return LandGrid.tile(x,z);}
    static int dist(int ax,int az,int bx,int bz){return Geography.distance(ax,az,bx,bz);}
    static int noise(long seed,int n){
        long a=seed;
        a=(a^(a>>>30))*0xbf58476d1ce4e5b9L;
        a=(a^(a>>>27))*0x94d049bb133111ebL;
        return (int)Math.floorMod(a^(a>>>31),(long)n);
    }
    public static List<Cell> northwind(){
        try(var in=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(Survey.class.getResourceAsStream("surveys.bin"))))){
            if(in.readInt()!=0x44485331)throw new IOException("Survey header");
            int count=in.readInt();if(count<100||count>16384)throw new IOException("Survey length");
            var result=new ArrayList<Cell>(count);
            for(int i=0;i<count;i++){
                var c=new Cell(in.readShort(),in.readShort(),in.readUnsignedByte(),in.readUnsignedByte(),
                   in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte(),in.readUnsignedByte());
                if((c.x&63)!=32||(c.z&63)!=32)throw new IOException("Unaligned survey");
                result.add(c);
            }
            return List.copyOf(result);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    /** Origins are existing towns or a productive settlement. Fertility, rivers, construction
     * materials, the nation's current deficits, distance and rivals all influence the result. */
    public record Discovery(Cell cell,int startX,int startZ,int score,int examined){}
    Discovery exact(Expanse sim,int x,int z,IntPredicate veto){
        return exact(sim,x,z,veto,null);
    }
    // An explicit, server-surveyed grant can sit closer than an autonomous
    // colony. Its 64-square reservation must still clear every fixed plan,
    // even when that plan is a different owner's or hasn't generated yet.
    boolean fitsCamp(int x,int z){
        if(!LandGrid.inside(x-32,z-32)||!LandGrid.inside(x+31,z+31))return false;
        for(var h:hubs)if(Math.abs(x-h.x)<=h.radius+32&&Math.abs(z-h.z)<=h.radius+32)return false;
        return true;
    }
    enum Refusal { NONE, EDGE, OVERLAP, PROTECTED, UNSURVEYED, SLOPE, FAR, NEAR, RIVAL }
    record Selection(Discovery site,Refusal failure){
        Selection(Refusal refusal){this(null,refusal);}
    }
    Discovery exact(Expanse sim,int x,int z,IntPredicate veto,Cell local){
        return inspect(sim,x,z,veto,local).site;
    }
    Selection inspect(Expanse sim,int x,int z,IntPredicate veto,Cell local){
        if(local==null){
            if(!available(x,z))return new Selection(Refusal.EDGE);
        }else{
            if(!sim.continent||local.x!=x||local.z!=z||!fitsCamp(x,z))return new Selection(Refusal.EDGE);
            if(local.y<63||local.y>252||local.slope<0||local.slope>10)return new Selection(Refusal.SLOPE);
        }
        for(int dx:new int[]{-32,31})for(int dz:new int[]{-32,31}){
            int k=tile(x+dx,z+dz);
            if(k<0)return new Selection(Refusal.EDGE);
            if(veto.test(k))return new Selection(Refusal.PROTECTED);
            if(sim.rejected.contains(k))return new Selection(Refusal.OVERLAP);
        }
        if(local!=null)return seek(sim,0,0,veto,List.of(local),true);
        int wanted=tile(x,z);
        for(var c:cells)if(c.key()==wanted){
            var selected=new Cell(x,z,c.y,c.slope,c.soil,c.forest,c.rock,c.water,c.biome);
            return seek(sim,0,0,veto,List.of(selected),false);
        }
        return new Selection(Refusal.UNSURVEYED);
    }
    public Discovery seek(Expanse sim,int owner,int salt,IntPredicate veto){
        return seek(sim,owner,salt,veto,cells,false).site;
    }
    private Selection seek(Expanse sim,int owner,int salt,IntPredicate veto,List<Cell> candidates,boolean local){
        var r=sim.realms[owner];
        List<int[]> starts=new ArrayList<>();
        for(var h:hubs)if(h.house<8&&sim.holder(h)==owner&&(local||h.house==owner))
            starts.add(new int[]{h.x,h.z});
        for(var s:sim.towns)if(s.occupier==owner&&s.id!=salt&&s.facilities()>=(local?1:3))starts.add(new int[]{s.x,s.z});
        if(starts.isEmpty())return new Selection(Refusal.FAR);
        var refusal=Refusal.UNSURVEYED;
        int best=-100000,ax=0,az=0,examined=0;
        Cell target=null;
        int needFood=r.grain<86?5:2,needLog=r.wood<45?4:2,needRock=r.stone<42?5:2;
        long spin=seed+0xac613715bf1dL*(owner+1)+0x714fd2d543L*(r.launches+salt*127L);
        int preferred=noise(spin,8);
        // The preset already has a complete survey. Give Orange the same
        // distant fallback around explored land as on a generated map.
        int reach=(roaming||owner==0)&&(!scouting||cells.size()>=24)?3200:1390;
        Expanse.Town former=sim.town(salt);
        boolean repeated=continent&&roaming&&former!=null&&former.relocating&&former.reroutes>=2;
        outer:for(Cell c:candidates){
            int id=c.key();
            if(sim.rejected.contains(id)||veto.test(id))continue;
            int d=999999,ix=0,iz=0;
            for(var pt:starts){
                int delta=Math.max(Math.abs(c.x-pt[0]),Math.abs(c.z-pt[1]));
                if(delta>=d||delta>reach)continue;
                delta=dist(c.x,c.z,pt[0],pt[1]);
                if(delta<d){d=delta;ix=pt[0];iz=pt[1];}
            }
            if(!local&&d<224){refusal=Refusal.NEAR;continue;}
            if(d>reach){refusal=Refusal.FAR;continue;}
            if(!ground.camp(owner,c.x,c.z)){refusal=Refusal.EDGE;continue;}
            int rival=2500;
            for(var s:sim.towns){
                if(local&&s.tile()==id){refusal=Refusal.OVERLAP;continue outer;}
                if(s.awaitingSite()||s.id==salt&&s.relocating)continue;
                int sep=dist(s.x,s.z,c.x,c.z);
                if(local?Math.abs(s.x-c.x)<64&&Math.abs(s.z-c.z)<64:sep<237){refusal=Refusal.OVERLAP;continue outer;}
                if(s.occupier>=0&&sim.foes(s.occupier,owner))rival=Math.min(rival,sep);
            }
            for(var h:hubs)if(h.house<=7){
                int holder=sim.holder(h);
                if(holder==owner)continue;
                int delta=dist(c.x,c.z,h.x,h.z);
                if(h.type==0&&delta<370){refusal=Refusal.RIVAL;continue outer;}
                if(sim.foes(holder,owner))rival=Math.min(rival,delta);
            }
            if(owner>0&&rival<265&&r.men<12)continue;
            int heading=Math.floorMod((int)Math.round(Math.atan2(c.z-iz,c.x-ix)*4/Math.PI),8);
            int diff=Math.abs(heading-preferred);diff=Math.min(diff,8-diff);
            int bonus=switch(owner){
                case 1,4->c.forest*2;case 2,7->c.rock*2+(c.y>82?13:0);
                case 3->c.soil*2;case 5->c.water*7;case 6->c.biome==4?26:c.water*3;
                default->c.soil+c.forest;
            };
            int score=c.soil*needFood+c.rock*needRock+c.forest*needLog+Math.min(4,c.water)*5+bonus
                    -c.slope*5-diff*9-Math.abs(d-(owner==0?880:460))/12
                    +noise(spin+id*930077L,46)+(rival<810&&r.men>10?16:0);
            if(d>1390&&!repeated)score-=12000;
            // Find the nearest workable alternative when a protected tile is encountered.
            if(former!=null&&former.relocating){
                int fromOrigin=dist(c.x,c.z,former.originalX,former.originalZ);
                if(!roaming||former.reroutes<2)score-=fromOrigin*2;
                else{
                    // A second failed inspection often means an entire grove
                    // or slope is unsuitable. Prefer another part of the map
                    // without excluding the last viable site on an island.
                    int clearance=Math.min(fromOrigin,dist(c.x,c.z,former.x,former.z));
                    score-=Math.max(0,384-clearance)*2+(c.biome==former.biome?90:0);
                    // Keep the same supply limit. Once two actual sites have failed,
                    // prefer dry, open ground over another nearby bank or thicket.
                    if(repeated)score-=fromOrigin/48+40*(c.slope+6*c.water+c.forest-c.soil);
                    else score-=fromOrigin/8;
                }
            }
            examined++;
            if(score>best){best=score;target=c;ax=ix;az=iz;}
        }
        return target==null?new Selection(refusal):new Selection(new Discovery(target,ax,az,best,examined),Refusal.NONE);
    }
}
