package realm.kingdoms.client;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import realm.kingdoms.Site;
import realm.kingdoms.ShopGuide;
import realm.kingdoms.StreetGuide;
import java.io.*;
import java.util.*;
import static realm.kingdoms.client.AtlasView.*;

/** Uses vanilla's named registry and the release data. No renderer or world. */
public final class StreetChecks {
    static int inputs,displays,journeys,pairs,convoys;
    static void check(boolean valid,String what){
        if(!valid)throw new AssertionError(what);
    }
    static void projection(){
        for(int side:new int[]{5120,21970,607,79,61}){
            var view=side<1000?AtlasView.district(new Site(3,side==607?0:side==79?1:2,-4113,70,-8193,0,1,true)):
                new AtlasView(-4113,-8193,side,side==5120?5:6);
            check(view.px(-4113)==CENTER&&view.py(-8193)==CENTER,"origin");
            while(view.canZoom(1)){
                double x=view.x(103),z=view.z(156);
                view.zoomAt(1,103,156);
                check(view.px(x)==103&&view.py(z)==156,"anchored zoom");
                for(int p=LEFT;p<END;p++){
                    check(view.px(view.x(p))==p&&view.py(view.z(p))==p,"inverse");
                    displays++;
                }
                check(view.scale()*view.ruler()<=47,"ruler");
                view.pan(-21,17);
            }
            view.pan(1e8,-1e8);
            check(view.x(LEFT)>=-4113-side*.5-1e-6&&view.z(END)<=-8193+side*.5+1e-6,"clamp");
            view.reset();
            check(view.level()==0&&view.px(-4113)==CENTER&&view.py(-8193)==CENTER,"reset");
        }
    }
    static void legacy()throws Exception{
        try(var reader=new BufferedReader(new InputStreamReader(Site.class.getResourceAsStream("northwind.tsv")))){
            for(String line;(line=reader.readLine())!=null;){
                if(line.startsWith("#")||line.isBlank())continue;
                int[] a=Arrays.stream(line.split("\\s+")).mapToInt(Integer::parseInt).toArray();
                var place=new Site(a[0],a[1],a[2],a[3],a[4],a[5]);
                check(place.waypoint().equals(place.at(0,1,place.approach())),"old gate");
                if(a[0]==0)check(StreetGuide.stops(place).isEmpty(),"no automatic orange buildings");
                else plans(a[0]+"-"+a[1]+"-L");
                inputs++;
            }
        }
    }
    static void plans(String key)throws Exception{
        var row=key.split("-");
        boolean legacy=row[2].equals("L");
        int h=Integer.parseInt(row[0]),t=Integer.parseInt(row[1]),v=legacy?0:row[2].charAt(0)-64;
        int previous=-1;
        for(int turn=0;turn<4;turn++){
            var site=new Site(h,t,-4113,65,-8193,turn,v,!legacy);
            var map=StreetMap.open(site);
            check(map!=null&&map.stops.get(0).feet().equals(site.waypoint()),key+" gate");
            check(map.gate(site.waypoint()).equals(map.stops.get(0)),key+" entry");
            check(map.waterway()==(h==5&&t==0&&!legacy&&v==1),key+" true water entrance");
            if(map.waterway()){
                check(site.at(0,-1,292).equals(map.inlet),"outer water gate");
                check(map.basin.getY()==map.inlet.getY()&&map.basin.distSqr(map.inlet)>36,
                    "inner berth on the same water level");
            }
            if(legacy){
                var frozen=new Site(h,t,site.x(),site.y(),site.z(),turn,1,false);
                check(StreetGuide.radius(frozen)==site.radius(),"CP1 keeps original footprint");
                check(StreetMap.open(frozen).stops.equals(map.stops),"CP1 keeps workstations");
                var desks=realm.kingdoms.Blueprint.forSite(site).beds;
                check(map.stops.size()==desks.size()+1,"all workstations");
                for(int i=0;i<desks.size();i++){
                    var b=desks.get(i);
                    var s=map.stops.get(i+1);
                    check(s.original()&&s.block().equals(site.at(b.jobX(),b.floor()+1,b.jobZ())),"workstation");
                    check(s.feet().equals(site.at(b.x(),b.floor()+1,b.z())),"workstation access");
                    check(!s.district().isEmpty(),"block name");
                }
            }
            int total=0;
            for(var stop:map.stops){
                var q=stop.feet();
                check(Set.of("shop","gate","relief","landmark","court","dock","delivery","extension").contains(stop.kind()),"private point");
                check(StreetMap.nearby(site,q),"in envelope");
                if(stop.counter())check(stop.block().distSqr(q)<=25,"counter outside interaction range");
                var route=map.new Route(stop);
                var way=route.from(site.waypoint());
                check(!way.approach()&&way.corners().get(0).equals(site.waypoint()),key+" origin");
                check(way.corners().get(way.corners().size()-1).equals(q),key+" end");
                var home=map.new Route(map.stops.get(0)).from(q);
                check(home.steps()==way.steps(),key+" return");
                int steps=0;
                for(int i=1;i<way.corners().size();i++){
                    var a=way.corners().get(i-1);
                    var b=way.corners().get(i);
                    int dx=Math.abs(a.getX()-b.getX()),dz=Math.abs(a.getZ()-b.getZ());
                    check((dx==0)!=(dz==0)&&Math.abs(a.getY()-b.getY())<=dx+dz,"street corners");
                    steps+=dx+dz;
                }
                check(steps==way.steps(),key+" step count");
                for(var start:map.stops){
                    var between=route.from(start.feet());
                    check(!between.approach()&&between.corners().get(0).equals(start.feet()),key+" disconnected stop");
                    check(between.corners().get(between.corners().size()-1).equals(q),key+" wrong destination");
                    check(between.steps()>=Math.abs(q.getY()-start.feet().getY()),key+" floor change");
                    pairs++;
                }
                check(route.from(q).steps()==0,key+" arrival");
                check(route.from(new BlockPos(29500000,80,-28500000)).approach(),key+" distant");
                total+=steps;
                journeys++;
            }
            if(previous>=0)check(total==previous,key+" rotation changes lengths");
            previous=total;
            var tour=StreetGuide.circuit(map.stops);
            check(tour.size()>=3&&tour.get(0).equals(tour.get(tour.size()-1)),key+" walk");
            check(tour.stream().anyMatch(StreetGuide.Stop::counter),key+" visit an actual counter");
            try{
                new StreetMap(site,map.stops,key,new DataInputStream(new ByteArrayInputStream(new byte[4])));
                throw new AssertionError("accepted bad graph");
            }catch(IOException expected){}
        }
        System.out.println(key+" four turns, one-way steps "+previous);
    }
    static void connection(Site from,Site to,Site market){
        var a=from.waypoint();
        var b=to.waypoint();
        var v=market.waypoint();
        var lane=new realm.kingdoms.Convoys.Lane();
        lane.from=from.house();lane.to=to.house();lane.relay=true;
        lane.x=a.getX();lane.z=a.getZ();lane.endX=b.getX();lane.endZ=b.getZ();
        lane.viaX=v.getX();lane.viaZ=v.getZ();
        lane.distance=(int)Math.hypot(lane.x-lane.viaX,lane.z-lane.viaZ)+
            (int)Math.hypot(lane.endX-lane.viaX,lane.endZ-lane.viaZ);
        lane.sent=7;lane.due=lane.sent+lane.duration();
        check(AtlasRoutes.matches(lane,from,to,market),"valid trade gate");
        check(!AtlasRoutes.matches(lane,to,from,market),"swapped trade gates");
        check(!AtlasRoutes.matches(lane,from,to,null),"unknown relay");
        check(lane.position(lane.sent,0,true)==lane.x&&lane.position(lane.sent,0,false)==lane.z,"departure");
        check(lane.position(lane.due,0,true)==lane.endX&&lane.position(lane.due,0,false)==lane.endZ,"arrival");
        lane.viaX++;
        check(!AtlasRoutes.matches(lane,from,to,market),"stale market gate");
        convoys++;
    }
    static void nearest(){
        var air=net.minecraft.world.level.EmptyBlockGetter.INSTANCE;
        for(var block:List.of(Blocks.DIRT_PATH,Blocks.OAK_SLAB,Blocks.STONE_STAIRS,Blocks.SANDSTONE))
            check(ShopTrail.walkableFloor(block.defaultBlockState(),air,BlockPos.ZERO),"walkable "+block);
        check(!ShopTrail.walkableFloor(Blocks.AIR.defaultBlockState(),air,BlockPos.ZERO),"no airborne detour");
        check(!ShopTrail.door(Blocks.IRON_DOOR.defaultBlockState())&&ShopTrail.door(Blocks.OAK_DOOR.defaultBlockState()),
            "closed iron doors are not walking routes");
        // Tide palace and the public market share one district. The public
        // list starts with the market but the royal workshop is much nearer.
        for(int turn=0;turn<4;turn++){
            var city=new Site(5,0,0,63,0,turn,1,true);
            var map=StreetMap.open(city);
            var start=city.at(0,10,-117);
            var closest=map.stops.get(map.nearestCounter(start,null));
            check(closest.profile().equals("royal"),"closest workshop in four rotations");
            var market=map.stops.stream().filter(p->p.profile().equals("market")).findFirst().orElseThrow();
            var prices=new ShopGuide(city.key(),List.of(
                new ShopGuide.Entry(closest.block(),closest.feet(),ShopGuide.State.RESTING,"",-1,null),
                new ShopGuide.Entry(market.block(),market.feet(),ShopGuide.State.OPEN,"fish",2,market.feet())),null);
            check(map.stops.get(map.nearestCounter(start,prices)).equals(market),"prefer awake over sleeping");
            var verified=new ShopGuide(city.key(),List.of(
                new ShopGuide.Entry(closest.block(),closest.feet(),ShopGuide.State.OPEN,"Smith",1,closest.feet(),
                    new ShopGuide.Stock(ShopGuide.StockState.OUT_OF_STOCK,0,true)),
                new ShopGuide.Entry(market.block(),market.feet(),ShopGuide.State.AWAY,"Keeper",2,market.feet(),
                    new ShopGuide.Stock(ShopGuide.StockState.IN_STOCK,ShopGuide.Category.FOOD.bit(),false))),null);
            check(map.stops.get(map.nearestCounter(start,verified)).equals(market)&&
                map.stops.get(map.nearestCounter(start,verified,ShopGuide.Category.FOOD)).equals(market)&&
                map.nearestCounter(start,verified,ShopGuide.Category.TOOLS)==-1,"route to stock, never to freight");
            check(StreetGuide.entrance(city,market)!=null,"door");
            var moved=market.feet().east(3);
            var path=map.new Route(market,moved).from(start);
            check(path.corners().get(path.corners().size()-1).equals(moved),"live destination");
        }
    }
    static void relay(){
        for(int g=1;g<=2;g++)for(int i=1;i<=3;i++){
            for(int east=0;east<4;east++)for(int west=0;west<4;west++)for(int south=0;south<4;south++){
                var grain=new Site(3,0,2264,68,-2888,east,g,true);
                var iron=new Site(7,0,-3850,64,901,west,i,true);
                var market=new Site(9,0,460,71,740,south,1,false);
                connection(grain,iron,market);
                connection(iron,grain,market);
            }
        }
    }
    public static void main(String[] args)throws Exception{
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        projection();legacy();relay();nearest();GateChecks.run(args[0]);
        for(int h=8;h<=10;h++)for(int t=1;t<=2;t++)plans(h+"-"+t+"-L");
        try(var reader=new BufferedReader(new InputStreamReader(Site.class.getResourceAsStream("cities/index.txt")))){
            for(String name;(name=reader.readLine())!=null;)plans(name);
        }
        System.out.println("Historic sites "+inputs+", projection checks "+displays+", district round trips "+journeys+", pairs "+pairs+", trade routes "+convoys);
    }
}
