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
    // Chart keys, gate coordinates and courier lane IDs remain geographical. Only
    // jurisdiction, diplomatic relations and trader eligibility use the current ruler.
    static int owner(int key){
        var current=Chronicle.current;
        return current==null||key/3>=Crown.CHAPEL?key/3:current.ownerOf(key);
    }
    static boolean hostile(int a,int b){
        var current=Chronicle.current;
        return current==null?Crown.foes(a,b):current.foes(a,b);
    }
    record Rivals(String detail,int count){}
    static Rivals enemies(int house){
        StringJoiner names=new StringJoiner(" / ");
        int count=0;
        for(int i=0;i<Crown.ALL.length;i++)if(hostile(house,i)){names.add(arms(i));count++;}
        return new Rivals(tr("enemies",count==0?tr("none"):names.toString()),count);
    }
    private static int grade(Site site){
        var report=Reputation.currentBook;
        if(report!=null)for(var entry:report.rows().get(owner(site.key())).towns())
            if(entry.key()==site.key())return entry.grade();
        return -1;
    }
    static String status(Site site,Stop point){
        if(!point.kind().equals("shop"))return district(point);
        if(grade(site)>=Justice.REFUSE)return tr("refused");
        var entry=ShopTrail.entry(site,point);
        if(entry!=null)return tr(entry.key())+(entry.name().isEmpty()?"":" · "+entry.name());
        var block=point.block();
        return tr("at.counter",block.getX(),block.getY(),block.getZ());
    }
    private static double distance(BlockPos a,BlockPos b){
        return Math.hypot((double)a.getX()-b.getX(),(double)a.getZ()-b.getZ());
    }
    // A short detour to a village or the independent market can be suggested
    // on a long walk. This promises neither a built road nor open shops.
    static boolean hasRelay(Convoys.Lane lane){return lane!=null&&lane.relay&&lane.halted==0;}
    static Site supply(Gazette issue,Site destination,BlockPos player,Convoys.Lane lane){
        BlockPos end=destination.waypoint();
        double direct=distance(player,end),best=direct*1.16;
        var market=issue.find(3*Crown.MARKET);
        boolean relay=hasRelay(lane);
        if(!relay&&direct<300)return owner(destination.key())==Crown.HOME&&market!=null&&
            grade(market)<Justice.REFUSE&&!hostile(Crown.HOME,Crown.MARKET)?market:null;
        // Windsalt is still the courier relay. A traveller may find a
        // nearer counter along the same leg of the grain route.
        Site candidate=relay?market:null;
        double nearest=relay?distance(player,market.waypoint()):direct;
        if(nearest<80||nearest>=direct)nearest=direct;
        for(var s:issue.chart()){
            boolean independent=s.house()==Crown.CHAPEL||s.house()==Crown.MARKET;
            if(s.key()==destination.key()||s.house()==Crown.WOLVES||
               (relay? !independent||s.type()==0 : !independent&&s.type()!=Site.VILLAGE)||
               grade(s)>=Justice.REFUSE||hostile(Crown.HOME,owner(s.key())))continue;
            double a=distance(player,s.waypoint()),b=distance(s.waypoint(),end);
            if(a<=80||b<=80||a>=nearest||b>=direct||a+b>=best)continue;
            candidate=s;
            if(relay)nearest=a;else best=a+b;
        }
        return candidate;
    }
    private static boolean sameGate(Site site,int house,int x,int z){
        if(site==null||site.house()!=house||site.type()!=Site.CAPITAL)return false;
        var p=site.waypoint();
        return p.getX()==x&&p.getZ()==z;
    }
    static boolean matches(Convoys.Lane lane,Site origin,Site end,Site via){
        return sameGate(origin,lane.from,lane.x,lane.z)&&sameGate(end,lane.to,lane.endX,lane.endZ)&&
            (!lane.relay||sameGate(via,Crown.MARKET,lane.viaX,lane.viaZ));
    }
    static boolean published(Gazette issue,Convoys.Lane lane){
        return issue!=null&&matches(lane,issue.find(lane.from*3),issue.find(lane.to*3),issue.find(Crown.MARKET*3));
    }
    static Convoys.Lane lane(Gazette issue,Site site){
        var m=Chronicle.current;
        if(m!=null&&site!=null&&site.type()==0)for(var l:m.convoys.lanes)
            if(l.from==site.house()&&published(issue,l))return l;
        return null;
    }
    static String journey(Convoys.Lane lane){
        return capital(lane.from)+(lane.relay?" → "+capital(Crown.MARKET):"")+" → "+capital(lane.to);
    }
    static String progress(Convoys.Lane lane,int now){
        if(lane.halted>0)return tr("trade.halt");
        return lane.moving()?tr("trade.remaining",Math.max(0,lane.due-now)):tr("trade.next");
    }
    static void roads(AtlasInk ink,Convoys.Lane lane,Site selected,BlockPos player,Site supply){
        if(supply==null||hasRelay(lane))ink.between(player,selected.waypoint(),UNKNOWN);
        else if(owner(selected.key())==Crown.HOME&&distance(player,selected.waypoint())<300)
            ink.between(selected.waypoint(),supply.waypoint(),SUGGESTED);
        else{
            ink.between(player,supply.waypoint(),SUGGESTED);
            ink.between(supply.waypoint(),selected.waypoint(),SUGGESTED);
        }
        var m=Chronicle.current;
        if(m==null)return;
        // Mail follows a published itinerary. Even a delivered letter does
        // not show that any of the intervening terrain has been paved.
        if(lane!=null&&lane.halted==0){
            if(lane.relay){
                ink.between(lane.x,lane.z,lane.viaX,lane.viaZ,SUGGESTED);
                ink.between(lane.viaX,lane.viaZ,lane.endX,lane.endZ,SUGGESTED);
            }else ink.between(lane.x,lane.z,lane.endX,lane.endZ,SUGGESTED);
        }
        for(var t:m.towns){
            if(!t.surveyed||t.made<5||t.roads<=0||t.lane<=27)continue;
            var plan=new Site(t.builder,0,t.x,t.base,t.z,t.azimuth);
            ink.between(plan.at(0,0,27),plan.at(0,0,t.lane),PAVED);
        }
    }
}
