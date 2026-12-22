package realm.kingdoms;

import java.util.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameRules;
import static realm.kingdoms.Harvest.*;
import static realm.kingdoms.Warehouse.*;

/** A short shift of the same absent worker, using the same ticket and bag.
 * Each new batch must travel on a later shift or be completed in person. */
final class FarmShift {
    private final Frontier f;
    private final Harvest orders;
    private final Expanse.Stores owner;
    private final Warehouse stock;
    private final People.Person person;
    private final int house,job;
    private final long now;
    private BlockPos here;
    private int budget;
    private static final int STEP=4; // ticks per verified walking cell

    FarmShift(Frontier f,Expanse.Stores owner,People.Person person,int house,int job){
        this.f=f;this.orders=f.ledger.harvest;this.owner=owner;stock=owner.warehouse;
        this.person=person;this.house=house;this.job=job;now=f.world.getGameTime();
        here=BlockPos.of(person.position);
    }
    private FarmRoute nearest(Predicate<FarmRoute> fits){
        FarmRoute best=null;
        int distance=FarmRoute.LIMIT+1;
        for(var bay:stock.bays){
            if(bay.broken||bay.site!=person.site||BlockPos.of(bay.at).distSqr(here)>145*145||
                    f.watch.court.response.unsafe(BlockPos.of(bay.at)))continue;
            var road=orders.land.route(bay);
            if(road==null)continue;
            int length=road.from(here);
            if(length>=0&&length<distance&&length*STEP<=budget&&fits.test(road)){
                distance=length;best=road;
            }
        }
        return best;
    }
    private void travel(FarmRoute road){
        budget-=road.from(here)*STEP;here=road.door;
    }
    private void eat(){
        if(!person.body.hungry)return;
        if(person.account.joined){
            if(Cooperative.serve(f.watch.book.people,person,now))budget=Math.max(0,budget-60);
            return;
        }
        var road=nearest(r->stock.available(owner,r.bay,BREAD)>0||stock.available(owner,r.bay,CARROT)>0);
        if(road==null||budget<road.from(here)*STEP+60)return;
        int meal=stock.available(owner,road.bay,BREAD)>0?BREAD:CARROT;
        long receipt=f.watch.book.people.next();
        if(receipt<=person.body.lastMeal||stock.take(owner,road.bay,meal,1,person.name+" 领餐",false)!=1)return;
        travel(road);budget-=60;person.body.meal(receipt);
    }
    void work(Load l,Set<Long> ovens,boolean produce){
        int elapsed=(int)Math.min(Expanse.PERIOD,now-person.last);
        var body=person.body;
        body.advance(now-person.last-elapsed,Body.Effort.IDLE,true);
        person.last=now;f.watch.book.setDirty();
        int time=Math.floorMod(f.world.getDayTime()+Math.floorMod(person.id.hashCode(),1901)-950,24000);
        boolean night=time>=13200&&time<23000;
        if(night||body.sleepy||body.tired||body.pain>=500||body.startled||person.health<=9){
            body.advance(elapsed,night||body.sleepy?Body.Effort.SLEEP:Body.Effort.REST,true);
            return;
        }
        budget=elapsed;
        eat();
        int start=budget;
        if(budget>=20){
            if(l!=null&&l.amount()>0){
                if(produce&&l.step==BAKE&&job!=0&&Harvest.room(f,person.site,BREAD)>0)bake(l,ovens);
                else unload(l);
            }else if(produce&&job!=0&&(time>=1150&&time<5300||time>=6800&&time<10100)){
                if(body.energy<200)budget/=2; // hungry workers can still rescue a stalled harvest
                start=budget;
                begin(l,ovens);
            }
        }
        int effort=start-budget;
        body.advance(effort,Body.Effort.WORK,true);
        body.advance(elapsed-effort,Body.Effort.IDLE,true);
    }
    private void begin(Load l,Set<Long> ovens){
        if(l==null&&orders.carriers.size()>=8192)return;
        var road=nearest(r->mill(r,ovens)!=0||job==BREAD&&r.plots.stream().anyMatch(plot->ready(r,plot)));
        if(road==null)return;
        if(l==null){
            l=new Load();l.site=person.site;l.house=house;l.ticket=orders.next++;
            orders.carriers.put(person.id,l);
        }else l.reset();
        l.at=now;
        travel(road);
        long mill=mill(road,ovens);
        if(mill!=0){
            int wanted=Math.min(4,stock.at(owner,road.bay,WHEAT)/3)*3;
            int issued=stock.take(owner,road.bay,WHEAT,wanted,note(l)+" 领料",false);
            if(issued<3)return;
            l.step=BAKE;l.source=road.bay.at;l.station=mill;l.target=mill;l.goods[WHEAT]=issued;
            bake(l,ovens);
        }else if(job==BREAD)gather(l,road);
    }
    private String note(Load l){return "#"+l.ticket+" "+person.name;}
    private long mill(FarmRoute road,Set<Long> ovens){
        if(stock.at(owner,road.bay,WHEAT)<3||owner.room(BREAD)<1||Harvest.room(f,person.site,BREAD)<1)return 0;
        int cost=41;
        long best=0;
        for(long pos:stock.mills)if(!ovens.contains(pos)&&orders.land.door(pos)){
            int trip=road.toMill(BlockPos.of(pos));
            if(trip<cost){cost=trip;best=pos;}
        }
        return best;
    }
    private void bake(Load l,Set<Long> ovens){
        var source=stock.find(l.source);
        var mill=BlockPos.of(l.station);
        if(ovens.contains(l.station)||Watch.loaded(f.world,mill,0)||
                source!=null&&!source.broken&&Watch.loaded(f.world,BlockPos.of(l.source),0))return;
        var route=source==null?null:orders.land.route(source);
        int trip=route==null?Integer.MAX_VALUE:route.toMill(mill);
        if(trip>40||route.from(here)<0||!orders.land.door(l.station)||!stock.mills.contains(l.station)){
            // The old depot can disappear or the corridor can be sealed.
            // Return all unfinished wheat and completed loaves under the
            // original ticket. A different receiving bay must still be reached.
            l.step=UNLOAD;l.source=l.station=l.target=0;l.work=0;l.at=now;return;
        }
        if(budget<(trip+route.from(here))*STEP+20)return;
        travel(route);budget-=trip*STEP;
        ovens.add(l.station);l.at=now;
        int before=l.baked;
        while(l.goods[WHEAT]>=3&&l.goods[BREAD]<64&&Harvest.room(f,person.site,BREAD)>0){
            int cost=Math.max(1,person.workTime(2)-l.work)*20;
            if(budget<cost)break;
            budget-=cost;l.loaf(person);Harvest.produced(f,person.site,BREAD,1);
        }
        int done=l.baked-before;
        if(done>0)owner.record(note(l)+" 烘焙 · 小麦 -"+(3*done)+" 面包 +"+done);
        if(l.goods[WHEAT]<3){l.step=UNLOAD;l.target=l.source;}
    }
    private void unload(Load l){
        if(l.plant!=0&&Watch.loaded(f.world,BlockPos.of(l.plant),0))return;
        // An open destination cannot be acknowledged by an unseen worker.
        var destination=l.step==UNLOAD?stock.find(l.target):null;
        if(destination!=null&&!destination.broken&&Watch.loaded(f.world,BlockPos.of(l.target),0))return;
        if(l.step==UNLOAD&&l.cuts>0&&l.source!=0)here=BlockPos.of(l.source);
        var road=nearest(r->{
            for(int id:BAYS)if(l.goods[id]>0&&stock.room(owner,r.bay,id)>0)return true;
            return false;
        });
        if(road==null)return;
        if(l.baked>0&&l.station!=0){
            var oven=BlockPos.of(l.station);
            if(Watch.loaded(f.world,oven,0))return;
            int trip=road.toMill(oven);
            if(trip>FarmRoute.LIMIT||trip*STEP>budget)return;
            budget-=trip*STEP;
        }else travel(road);
        l.at=now;l.step=UNLOAD;l.target=road.bay.at;l.plant=0;
        orders.receive(new Granary.Address(f,owner,road.bay,house),l,person.id,null);
        if(l.amount()>0){l.source=road.bay.at;l.station=0;l.target=0;}
    }

    private boolean ready(FarmRoute route,FarmRoute.Plot plot){
        var row=plot.row();int i=plot.index(),kind=row.crop[i];
        if(row.age[i]<0)return stock.at(owner,route.bay,Fields.seed(kind))>0;
        return row.age[i]==Cropland.max(kind)&&stock.room(owner,route.bay,kind)>0;
    }
    private int between(FarmRoute.Plot old,FarmRoute.Plot next){
        if(old==null)return next.steps();
        int via=old.steps()+next.steps();
        if(old.row()!=next.row())return via;
        var strip=old.row();
        int a=strip.squares[old.index()],b=strip.squares[next.index()];
        int dx=(b&15)-(a&15),dz=(b>>4)-(a>>4);
        for(int n=0;n<Math.abs(dx);n++)if(!strip.clear(a+=Integer.signum(dx)))return via;
        for(int n=0;n<Math.abs(dz);n++)if(!strip.clear(a+=16*Integer.signum(dz)))return via;
        return Math.abs(dx)+Math.abs(dz);
    }
    /** Stable yield for this exact sowing. Separate seed from fruit, and
     * take one real seed back out of the bag for each successful sowing. */
    private void gather(Load l,FarmRoute route){
        if(!f.world.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))return;
        int size=route.plots.size();
        if(size==0)return;
        int start=Math.floorMod(person.id.hashCode()+orders.land.turn*37,size);
        FarmRoute.Plot prior=null;
        int planted=0;
        // Wheat has priority for the mill. A full shelf stops just its crop.
        for(int pass=0;pass<2;pass++)for(int n=0;n<size&&budget>=20&&l.cuts<12&&l.amount()<54;n++){
            var plot=route.plots.get((start+n)%size);
            var row=plot.row();int i=plot.index(),kind=row.crop[i],seed=Fields.seed(kind);
            if((kind==WHEAT)!=(pass==0)||!ready(route,plot))continue;
            var at=row.pos(i);
            if(f.watch.court.response.unsafe(at))continue;
            boolean bare=row.age[i]<0;
            int cost=between(prior,plot)*STEP+20*(bare?1:1+person.workTime(1));
            if(cost>budget)continue;
            if(bare){
                // Start a fresh trip to reseed. Never draw seeds from a
                // store after the worker has already walked into the field.
                if(prior!=null)continue;
                if(stock.take(owner,route.bay,seed,1,note(l)+" 领种",false)!=1)continue;
                l.goods[seed]++;
            }else{
                var seasonal=new Random(f.world.getSeed()^at.asLong()^0x9e3779b97f4a7c15L*row.season[i]);
                int fruit=seed==kind?2+seasonal.nextInt(3):1;
                int surplus=seed==kind?0:switch(seasonal.nextInt(8)){case 0->0;case 1->2;default->1;};
                if(stock.room(owner,route.bay,kind)<l.goods[kind]+fruit-(seed==kind?1:0)||
                        stock.room(owner,route.bay,seed)<l.goods[seed]+surplus-1)continue;
                l.goods[kind]+=fruit;l.goods[seed]+=surplus;
                row.age[i]=-1;row.season[i]++;
                l.cuts++;person.practice();
            }
            if(l.goods[seed]>0){
                l.goods[seed]--;row.age[i]=0;planted++;
                orders.empty.remove(at.toShortString());
            }else orders.empty.put(at.toShortString(),kind);
            l.source=at.asLong();prior=plot;budget-=cost;
        }
        if(prior==null)return;
        owner.record(note(l)+" 收割 "+l.cuts+" 补种 "+planted+" · "+BlockPos.of(l.source).toShortString());
        if(l.amount()==0)orders.carriers.remove(person.id);
        else{l.step=UNLOAD;l.target=route.bay.at;}
    }
}
