package realm.kingdoms;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import static realm.kingdoms.Warehouse.*;
import static realm.kingdoms.ForgeCheck.say;

/** Branches of the same real, unloaded fixture. No permanent worlds, direct
 * calls to game block APIs or artificial income during a season. */
final class FarmSeason {
    private final FarmReturn game;
    private final Frontier f;
    private final Scenario s;
    private final byte[] initial;
    private final String home,residents;
    private FarmSeason(FarmReturn x){
        game=x;f=x.f;s=x.s;
        initial=f.ledger.save(new CompoundTag()).getByteArray("Production");
        home=BookIO.JSON.toJson(x.realm);
        residents=BookIO.JSON.toJson(s.watch.book.people);
    }
    private void start(){
        f.sim.turn=0;
        s.tableTime(10500);s.w.setDayTime(3000);
        f.ledger.harvest=Harvest.read(initial);game.mark();
        f.sim.realms[1]=BookIO.JSON.fromJson(home,Expanse.Realm.class);
        s.watch.book.people=BookIO.JSON.fromJson(residents,People.class);
        s.watch.book.people.rebuild();
    }
    private void lostDepot(){
        start();
        var r=f.sim.realms[1];var h=f.ledger.harvest;var stock=r.warehouse;
        var bay=stock.find(FarmReturn.DEPOT.asLong());
        var other=stock.find(FarmReturn.SPARE.asLong());
        s.ok(stock.put(r,bay,WHEAT,12,"fixture")==12,"twelve raw before loading");
        var l=new Harvest.Load();
        l.step=Harvest.BAKE;l.site=3;l.house=1;l.ticket=h.next++;
        l.source=bay.at;l.station=l.target=FarmReturn.BENCH.asLong();
        l.goods[WHEAT]=stock.take(r,bay,WHEAT,12,"baker",false);
        h.carriers.put(FarmReturn.WORKER,l);
        s.ok(stock.destroy(r,bay)[WHEAT]==0,"already in the bag");
        game.advance();
        s.ok(l.step==Harvest.UNLOAD&&l.goods[WHEAT]==12&&l.ticket==1,"same ticket, depot lost, keep wheat");
        game.advance();
        s.ok(h.carriers.isEmpty()&&stock.at(r,other,WHEAT)==12&&r.grain==0,"reroute, no free output");
        say("P5 destroyed depot: original ticket, no loot, twelve in alternate depot PASS");
    }
    private void timeline(String branch,int turns){
        start();
        var r=f.sim.realms[1];
        var bay=r.warehouse.find(FarmReturn.DEPOT.asLong());
        s.ok(r.warehouse.put(r,bay,SEED,96,"donation")==96,"finite seed");
        var person=s.watch.book.people.get(FarmReturn.WORKER);
        if(branch.equals("enlisted"))person.dutyUntil=Long.MAX_VALUE;
        if(branch.equals("blocked")){
            var page=game.page();
            page.road[1]&=~(1L<<26);page.road[2]&=~(1L<<58);
        }
        int removed=0,meals=0,reloads=0,peak=0,maxBytes=0,success=0;
        int chunks=s.w.getChunkSource().getLoadedChunksCount();
        for(int turn=1;turn<=turns;turn++){
            s.w.setDayTime(1800L+1200L*turn);
            long ate=person.body.lastMeal;
            game.advance();
            if(person.body.lastMeal!=ate)meals++;
            if(branch.equals("theft")&&turn<=400)for(var b:r.warehouse.bays)
                removed+=r.warehouse.take(r,b,WHEAT,384,"interception",true);
            var h=f.ledger.harvest;
            var l=h.carriers.get(person.id);
            int carried=l==null?0:l.goods[WHEAT],loaves=l==null?0:l.goods[BREAD];
            int cut=Arrays.stream(game.page().season).sum();
            int wheat=0;
            for(var b:r.warehouse.bays)wheat+=r.warehouse.at(r,b,WHEAT);
            s.ok(cut==wheat+carried+removed+3*(loaves+meals+r.grain),"grain balance "+turn);
            s.ok(r.valid()&&r.history().size()<=24&&h.carriers.size()<=1,"bounded ledger");
            peak=Math.max(peak,h.carriers.size());
            success=loaves+meals+r.grain;
            if(turn==400){
                if(branch.equals("normal"))s.ok(success>0&&meals>0,"active farmer");
                else s.ok(success==0&&meals==0,"no production under sustained "+branch);
                if(branch.equals("theft"))s.ok(removed>0,"food missing because of extraction");
                else if(!branch.equals("normal"))s.ok(cut==0,"unworked crop never paid");
                say("P5 season "+branch+" turn=400 cut="+cut+" meals="+meals+" loaves="+success+" taken="+removed);
            }
            if(turn%200==0){
                var raw=BookIO.JSON.toJson(h).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                maxBytes=Math.max(maxBytes,raw.length);
                f.ledger.harvest=Harvest.read(raw);game.mark();
                r=f.sim.realms[1]=BookIO.JSON.fromJson(BookIO.JSON.toJson(r),Expanse.Realm.class);
                s.watch.book.people=BookIO.JSON.fromJson(BookIO.JSON.toJson(s.watch.book.people),People.class);
                s.watch.book.people.rebuild();
                person=s.watch.book.people.get(FarmReturn.WORKER);
                reloads++;
            }
        }
        if(branch.equals("theft"))s.ok(success>0&&meals>0,"supply resumes after interception ends");
        s.ok(chunks==s.w.getChunkSource().getLoadedChunksCount(),"no temporary chunk tickets");
        say("P5 season "+branch+" turns="+turns+" reloads="+reloads+" loaves="+success+
            " eaten="+meals+" lost wheat="+removed+" peak jobs="+peak+" maxProductionBytes="+maxBytes+" delta=0");
    }
    static void run(FarmReturn game){
        var f=game.f;var s=game.s;
        var people=s.watch.book.people;
        var book=f.ledger.harvest;
        int turn=f.sim.turn;
        long time=s.w.getGameTime(),day=s.w.getDayTime();
        try{
            var test=new FarmSeason(game);
            test.lostDepot();
            test.timeline("normal",20000);
            test.timeline("enlisted",400);
            test.timeline("blocked",400);
            test.timeline("theft",800);
        }finally{
            f.sim.realms[1]=game.realm;f.ledger.harvest=book;s.watch.book.people=people;
            f.sim.turn=turn;s.tableTime(time);s.w.setDayTime(day);
        }
    }
}
