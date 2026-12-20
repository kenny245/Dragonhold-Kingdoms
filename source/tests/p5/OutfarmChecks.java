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
    public static void main(String[] args)throws Exception{
        var g=mainland();
        for(int mode=0;mode<3;mode++)sample(g,mode);
    }
}
