package realm.kingdoms;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
final class OldWorld {
    static Survey geo()throws Exception{
        var list=new ArrayList<Survey.Hub>();
        try(var r=Crown.resource("northwind.tsv")){
            for(String s;(s=r.readLine())!=null;){
                if(s.isBlank()||s.startsWith("#"))continue;
                int[] a=Arrays.stream(s.split("\\s+")).mapToInt(Integer::parseInt).toArray();
                int h=a[0],t=a[1];
                list.add(new Survey.Hub(h,a[2],a[4],h==0?303:h>7?45:t==0?60:t==1?39:30,t));
            }
        }
        return new Survey(Crown.NORTHWIND,Survey.northwind(),list);
    }
    static void write(ServerLevel world)throws Exception{
        var c=Census.get(world);
        c.clash("旧巡逻记录",12500);c.loss(20,9000);
        c.discover(new Site(1,0,0,80,0,0));
        var d=Ledger.get(world);
        d.occupied.set(311);d.wild.set(129003);
        var m=d.sim;var geo=geo();
        m.permit(true);m.send(geo,m.realms[0],d.occupied::get);
        for(int turn=0;turn<83;turn++)m.advance(geo,d.occupied::get,true);
        m.town(1).protect(1,1);m.town(1).cursor=37;m.town(1).made=3;
        m.validate();d.setDirty();
        world.getDataStorage().save();
        ForgeCheck.say("1.1.0 saved: "+m.towns.size()+" settlements "+m.turn+" rounds "+m.fought+" expeditions");
    }
    static void read(ServerLevel world){
        var c=Census.get(world);
        var d=Ledger.get(world);var m=d.sim;
        if(!c.bulletin().equals("旧巡逻记录")||c.count()!=1||c.time()!=12500||!c.depleted(20,18000)||c.visited()!=8||
          !d.occupied.get(311)||!d.wild.get(129003)||m.towns.isEmpty()||!m.charter||m.turn!=83||m.fought==0||
          !m.town(1).held(1,1)||m.town(1).cursor!=37||m.town(1).made!=3)throw new AssertionError("legacy data lost");
        m.validate();
        ForgeCheck.say("legacy retained: "+m.towns.size()+" settlements "+m.turn+" rounds "+m.fought+" expeditions + protected column, watch roster and cursor");
    }
}