package realm.kingdoms.client;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.BlockPos;
import realm.kingdoms.Site;
import realm.kingdoms.StreetGuide;
import java.io.*;
import java.util.*;
import static realm.kingdoms.client.AtlasView.*;

/** Uses vanilla's named registry and the release data. No renderer or world. */
public final class StreetChecks {
    static int inputs,displays,journeys,pairs;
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
                check(Set.of("shop","gate","relief","landmark","court","dock","delivery").contains(stop.kind()),"private point");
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
            try{
                new StreetMap(site,map.stops,key,new DataInputStream(new ByteArrayInputStream(new byte[4])));
                throw new AssertionError("accepted bad graph");
            }catch(IOException expected){}
        }
        System.out.println(key+" four turns, one-way steps "+previous);
    }
    public static void main(String[] args)throws Exception{
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        projection();legacy();
        try(var reader=new BufferedReader(new InputStreamReader(Site.class.getResourceAsStream("cities/index.txt")))){
            for(String name;(name=reader.readLine())!=null;)plans(name);
        }
        System.out.println("Historic sites "+inputs+", projection checks "+displays+", district round trips "+journeys+", pairs "+pairs);
    }
}
