package realm.kingdoms;

import java.util.*;
import com.google.gson.Gson;
import static realm.kingdoms.Expanse.*;

public final class OutfarmChecks {
    private static final UUID WORLD=new UUID(2,42);
    static void ensure(boolean value,String why){if(!value)throw new AssertionError(why);}
    static Survey mainland()throws Exception{
        var hubs=new ArrayList<Survey.Hub>();
        try(var in=Crown.resource("northwind.tsv")){
            for(String row;(row=in.readLine())!=null;){
                if(row.startsWith("#")||row.isBlank())continue;
                int[] a=Arrays.stream(row.split("\\s+")).mapToInt(Integer::parseInt).toArray();
                hubs.add(new Survey.Hub(a[0],a[2],a[4],a[0]==0?303:a[0]>7?45:a[1]==0?60:a[1]==1?39:30,a[1]));
            }
        }
        return new Survey(Crown.NORTHWIND,Survey.northwind(),hubs);
    }
    static void sample(Survey g,int mode){
        var sim=new Expanse();
        ensure(Outfarm.appoint(sim,WORLD,g.hubs),"recognised farms");
        ensure(!Outfarm.appoint(sim,WORLD,g.hubs)&&!sim.realms[0].outfarm.commissioned(),"only once, not orange");
        if(mode==1)for(var r:sim.realms)r.outfarm.active=0;
        var ids=new HashSet<UUID>();
        for(var r:sim.realms)if(r.outfarm.commissioned())for(var member:r.outfarm.crew)ensure(ids.add(member),"unique assignment");
        ensure(ids.size()==42,"7 crews of six");
        int n=0;
        var gson=new Gson();long begin=System.nanoTime();
        for(int i=1;i<=2000;i++){
            sim.advance(g,t->mode==2,false);
            sim.validate();
            if(i%20==0){
                sim=gson.fromJson(gson.toJson(sim),Expanse.class);sim.validate();n++;
                ensure(!Outfarm.appoint(sim,WORLD,g.hubs),"no reissue");
                for(var r:sim.realms)if(r.outfarm.commissioned())for(var person:r.outfarm.crew)ensure(ids.contains(person),"ID persisted");
            }
            if(i!=400&&i!=2000)continue;
            int shipments=0,wood=0,rock=0;
            for(var r:sim.realms)if(r.outfarm.commissioned()){
                var farm=r.outfarm;
                shipments+=farm.received;wood+=farm.logs;rock+=farm.blocks;
                ensure(farm.valid(r.id,i),"conservation");
            }
            System.out.println("Village mode="+mode+" turn="+i+" towns="+sim.towns.size()+" completed="+sim.completed+
                " delivered="+shipments+"/"+wood+"/"+rock+" saves="+n+" bytes="+gson.toJson(sim).getBytes(java.nio.charset.StandardCharsets.UTF_8).length+
                " timeMs="+(System.nanoTime()-begin)/1000000);
            if(mode==0)ensure(shipments>0&&wood>0&&rock>0&&sim.completed>0,"productive crews");
            else ensure(shipments==0&&wood==0&&rock==0,"no delivery without active crews and a road");
        }
    }
    private static void bypass(Survey world){
        var sim=new Expanse();
        Outfarm.appoint(sim,WORLD,world.hubs);
        var realm=sim.realms[1];var farm=realm.outfarm;
        int direct=Survey.tile((farm.x+farm.toX)/2,(farm.z+farm.toZ)/2);
        farm.step(realm,1,n->false);
        int due=farm.arrival,j=farm.journey;
        ensure(due>1&&farm.woodAboard==4,"real wagon");
        farm.step(realm,2,n->n==direct);
        ensure(farm.arrival==due+1&&farm.detour,"bypass delay");
        farm.step(realm,3,n->true);
        ensure(farm.arrival==due+2&&farm.woodAboard==4,"both roads closed");
        var gson=new Gson();
        realm=gson.fromJson(gson.toJson(realm),Realm.class);farm=realm.outfarm;
        farm.loaded=true;
        for(int i=4;i<=due+3;i++)farm.step(realm,i,n->false);
        ensure(farm.logs==0&&farm.journey==j&&farm.woodAboard==4,"no receipt through a visible door");
        farm.loaded=false;
        farm.step(realm,due+4,n->false);
        farm.step(realm,due+4,n->false);
        ensure(farm.valid(1,due+4)&&farm.logs==4&&farm.journey==j&&farm.arrival==0,"one signed receipt");
        System.out.println("Village road: bypass +1, closure +1, restart, wait at visible receiving door, delivered once PASS");
    }
    private static void splitDelivery(Survey world){
        var sim=new Expanse();Outfarm.appoint(sim,WORLD,world.hubs);
        var r=sim.realms[1];var a=r.outfarm;
        var bay=r.warehouse.add(3,2026);
        a.step(r,1,k->false);
        int trip=a.journey;
        int wood=r.room(2),rock=r.room(3);
        ensure(r.accept(2,wood-2,"fixture")==wood-2&&r.accept(3,rock,"fixture")==rock,"store capacity");
        a.gate(true,false,bay.at);
        ensure(a.settle(r,1,bay,"early")==0,"early delivery");
        int turn=a.arrival;
        ensure(a.settle(r,turn,bay,"worker")==2&&a.woodAboard==2&&a.rockAboard==4,"accept actual units");
        ensure(a.arrival==turn&&a.settle(r,turn,bay,"again")==0&&a.valid(1,turn),"full warehouse");
        ensure(r.issue(0,5,5,"make room"),"valid space");
        a.gate(true,true,bay.at);
        ensure(a.settle(r,turn,bay,"alarm")==0&&a.settle(r,turn,null,"")==0,"unsafe both ways");
        a.gate(false,false,0);
        ensure(a.settle(r,turn,null,"")==6&&a.journey==trip&&a.arrival==0&&a.valid(1,turn),"same tail");
        System.out.println("Village load: capacity, partial, contested, unload, no second receipt PASS");
    }
    public static void main(String[] args)throws Exception{
        var g=mainland();bypass(g);splitDelivery(g);
        for(int mode=0;mode<3;mode++)sample(g,mode);
    }
}
