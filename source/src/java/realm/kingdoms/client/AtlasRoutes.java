package realm.kingdoms.client;

import java.util.StringJoiner;
import net.minecraft.core.BlockPos;
import realm.kingdoms.*;
import realm.kingdoms.StreetGuide.Stop;
import static realm.kingdoms.client.AtlasInk.Line.*;
import static realm.kingdoms.client.AtlasNames.*;

/** Read-only explanations of the published sites and expedition records. */
final class AtlasRoutes {
    private AtlasRoutes(){}
    static boolean hostile(int a,int b){
        return Crown.foes(a,b);
    }
    record Rivals(String detail,int count){}
    static Rivals enemies(int house){
        StringJoiner names=new StringJoiner(" / ");
        int count=0;
        for(int i=0;i<Crown.ALL.length;i++)if(hostile(house,i)){names.add(badge(i));count++;}
        return new Rivals(tr("enemies",count==0?tr("none"):names.toString()),count);
    }
    private static int grade(Site site){
        var report=Reputation.currentBook;
        if(report!=null)for(var entry:report.rows().get(site.house()).towns())
            if(entry.key()==site.key())return entry.grade();
        return -1;
    }
    static String status(Site site,Stop point){
        if(!point.kind().equals("shop"))return district(point);
        if(grade(site)>=Justice.REFUSE)return tr("refused");
        var block=point.block();
        return tr("at.counter",block.getX(),block.getY(),block.getZ());
    }
    private static double distance(BlockPos a,BlockPos b){
        return Math.hypot((double)a.getX()-b.getX(),(double)a.getZ()-b.getZ());
    }
    // A short detour to a village or the independent market can be suggested
    // on a long walk. This promises neither a built road nor open shops.
    static Site supply(Gazette issue,Site destination,BlockPos player){
        BlockPos end=destination.waypoint();
        double direct=distance(player,end),best=direct*1.16;
        if(direct<300){
            var market=issue.find(3*Crown.MARKET);
            return destination.house()==Crown.HOME&&market!=null&&grade(market)<Justice.REFUSE&&
                !hostile(Crown.HOME,Crown.MARKET)?market:null;
        }
        Site candidate=null;
        for(var s:issue.chart()){
            if(s.key()==destination.key()||s.type()!=Site.VILLAGE&&s.house()!=Crown.MARKET||
                grade(s)>=Justice.REFUSE||hostile(Crown.HOME,s.house()))continue;
            double a=distance(player,s.waypoint()),b=distance(s.waypoint(),end);
            if(a>80&&b>80&&a<direct&&b<direct&&a+b<best){candidate=s;best=a+b;}
        }
        return candidate;
    }
    static void roads(AtlasInk ink,Gazette issue,Site selected,BlockPos player,Site supply){
        if(supply==null)ink.between(player,selected.waypoint(),UNKNOWN);
        else if(selected.house()==Crown.HOME&&distance(player,selected.waypoint())<300)
            ink.between(selected.waypoint(),supply.waypoint(),SUGGESTED);
        else{
            ink.between(player,supply.waypoint(),SUGGESTED);
            ink.between(supply.waypoint(),selected.waypoint(),SUGGESTED);
        }
        var m=Chronicle.current;
        if(m==null)return;
        for(var t:m.towns){
            if(!t.surveyed||t.made<5||t.roads<=0||t.lane<=27)continue;
            var plan=new Site(t.builder,0,t.x,t.base,t.z,t.azimuth);
            ink.between(plan.at(0,0,27),plan.at(0,0,t.lane),PAVED);
        }
    }
}
