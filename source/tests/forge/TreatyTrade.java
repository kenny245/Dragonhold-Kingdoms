package realm.kingdoms;

import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.Diplomacy.*;
import static realm.kingdoms.RoyalPages.*;
import static realm.kingdoms.TradeStatus.*;

/** Continue the exact city-to-city grain ledger. A new sovereign keeps the
 * treaty and both shelves. An embargo cancels a quote that is still on screen. */
final class TreatyTrade {
    final WorldChecks x;
    final Expanse sim;
    final TownTrade shop;
    int request;
    TreatyTrade(WorldChecks x){this.x=x;sim=x.f.sim;shop=new TownTrade(x);}
    private long wallet(){return new Tray(x.host).total();}
    private void sign(Action action){
        var desk=x.f.royal;
        var view=desk.open(x.host,new Query(++request,Section.TREATIES,0,7,ALL,0));
        x.verify(view!=null&&view.owner(),"owner at royal desk");
        var s=new RoyalWire.Signature(view.query().id(),view.token(),action);
        x.verify(desk.queue(x.host,s)&&!desk.queue(x.host,s),"one signature");
        var reply=desk.decide(x.host);
        x.verify(reply.result()==Result.OK,action+" "+reply.result());
        desk.close(x.host,s.id());
    }
    private TradeView view(){
        var reply=shop.market.open(x.host,shop.pos,shop.counter);
        x.verify(reply.status()==OK,"counter "+reply.status());
        return reply.view();
    }
    private TradeView.Row line(TradeView v,String id){
        return v.rows().stream().filter(r->r.id().equals(id)).findFirst().orElseThrow();
    }
    private void state(Relation expected){
        var report=Chronicle.decode(Chronicle.view(sim));
        x.verify(sim.relation(0,7)==expected&&report.relation(7,0)==expected&&report.revision(0,7)==sim.revision(7,0)
            &&Watch.foes(x.w,0,7)==sim.foes(0,7),"one world relation "+expected);
        say("GOV-02 "+expected+" turn="+sim.turn+" revision="+sim.revision(0,7)+" coins="+wallet()+
            " receipts="+shop.market.book.sequence);
    }
    private void treaty()throws Exception{
        state(Relation.NORMAL);
        x.verify(wallet()==105&&shop.market.book.sequence==4,"complete freight ledger");
        shop.select(7,"royal");
        var sample=line(view(),"sample");
        x.verify(sample.unit()==45&&sample.left()==5,"sample before treaty");
        sim.realms[7].grain=12;
        sign(Action.OPEN);x.settle(1);
        state(Relation.TRADE);
        var list=sim.realms[7].peers;
        var ruler=list.find(list.ruler);
        int next=list.members.stream().filter(n->n.id!=list.ruler).findFirst().orElseThrow().id;
        x.verify(Decree.designate(sim,7,next).apply(sim,7).isEmpty(),"nomination");
        int rev=sim.revision(0,7);
        x.verify(Succession.deaths(sim,java.util.List.of(ruler))&&list.ruler==next,"one successor");
        list.fillVacancy(7);
        x.verify(sim.revision(0,7)==rev&&sim.annals[7].latest().who==next,"incumbent agreement");
        var quoted=view();var reduced=line(quoted,"sample");
        x.verify(reduced.unit()==43&&reduced.left()==5,"pact price retained");
        shop.act("sample",1,BOUGHT);
        var current=view();var row=line(current,"sample");
        var token=new TradeView.Request(current.session(),current.token(),current.rows().indexOf(row),1);
        sign(Action.EMBARGO);
        var result=shop.market.act(x.host,token,Counters.find(x.host,shop.pos));
        x.verify(result.status()==CHANGED&&wallet()==62&&shop.market.book.sequence==5,"stale treaty price refused");
        x.verify(line(view(),"sample").reason()==TradeStatus.EMBARGO,"workshop blocked");
        state(Relation.HOSTILE);
        x.verify(Counters.policy(x.host,7).permission(Goods.get(7,"split_silver"))==OK,"currency unaffected");
        sim.realms[7].grain=12;sign(Action.TRUCE);
    }
    private void truce()throws Exception{
        state(Relation.HOSTILE);
        x.verify(sim.diplomacy.pair(0,7).pending.action==Action.TRUCE&&wallet()==62,"pending across save");
        x.settle(1);state(Relation.TRUCE);
        shop.select(7,"guild");
        var offer=line(view(),"order_wheat");
        x.verify(offer.reason()==OFFICIAL&&offer.left()==0,"closed order does not refill");
        shop.select(7,"royal");var royal=line(view(),"sample");
        x.verify(royal.reason()==LUXURY&&royal.left()==4,"truce restricts luxury");
        shop.select(7,"smith");
        var tool=line(view(),"buy_iron_shovel");
        x.verify(tool.unit()==27&&tool.tax()==1&&tool.reason()==OK,"duty on a basic tool");
        shop.act("buy_iron_shovel",1,BOUGHT);
        x.verify(wallet()==35&&shop.market.book.sequence==6,"one civilian purchase");
    }
    // Continue the same player's save. The change of flag is a controlled
    // verdict on an actually dispatched town, not another city or a new game.
    private void changeFlag(boolean reopen)throws Exception{
        var file=shop.inventory.resolveSibling("handover.txt");
        if(!reopen){
            if(x.f.geo.scouting)x.sample(100000);
            Expanse.Town held=null;
            for(int n=0;n<80;n++){
                held=sim.towns.stream().filter(t->t.builder==7&&t.occupier==7&&t.stage>=1&&
                        sim.contest(t.id)==null).findFirst().orElse(null);
                if(held!=null)break;
                x.settle(1);
            }
            x.verify(held!=null,"Ironridge issued a charter");
            sim.occupy(held,3);x.f.muster.recall();x.f.workers.recall();x.watch.court.map.refresh();
            java.nio.file.Files.writeString(file,held.id+" "+held.layout+" "+held.tile()+" "+sim.turn+" "+
                sim.realms[7].peers.ruler+" "+sim.revision(0,7));
        }
        var proof=java.nio.file.Files.readString(file);
        var t=sim.town(Integer.parseInt(proof.split(" ")[0]));
        x.verify(t.builder==7&&t.occupier==3&&proof.equals(t.id+" "+t.layout+" "+t.tile()+" "+sim.turn+" "+
            sim.realms[7].peers.ruler+" "+sim.revision(0,7)),"same charter, succession and diplomatic revision");
        x.verify(sim.annals[7].events.stream().filter(e->e.at==sim.turn&&e.site==t.id&&
            e.kind==Annals.Kind.LOST&&e.other==3).count()==1&&
            sim.annals[3].events.stream().filter(e->e.at==sim.turn&&e.site==t.id&&
            e.kind==Annals.Kind.WON&&e.other==7).count()==1,"both histories retained the transfer once");
        x.verify(wallet()==35&&shop.market.book.sequence==6&&
            new Tray(x.host).amount(new net.minecraft.world.item.ItemStack(Mint.decoration(7,0)))==2,
            "flag and succession cannot replay the grain settlement");
        say("GOV-02 ECO-03 flag 7 to 3 town/layout/tile/turn/ruler/revision="+proof+
            " coins="+wallet()+" receipts="+shop.market.book.sequence);
    }
    void run(String phase)throws Exception{
        shop.restore();
        switch(phase){
            case "worldTreaty"->treaty();
            case "worldTreatyFlag","worldTreatyFlagBack"->changeFlag(phase.endsWith("Back"));
            case "worldTreatyReturn"->truce();
            case "worldTreatyEnd"->{
                state(Relation.TRUCE);
                x.verify(sim.annals[7].latest().who==sim.realms[7].peers.ruler,"same throne after two loads");
                x.settle(Diplomacy.TRUCE);state(Relation.NORMAL);
                shop.select(7,"royal");
                x.verify(line(view(),"sample").unit()==45&&wallet()==35&&shop.market.book.sequence==6,"pact expired once");
                x.verify(new Tray(x.host).amount(new net.minecraft.world.item.ItemStack(Mint.decoration(7,0)))==2,
                    "both purchased lamps kept");
            }
            default->throw new AssertionError(phase);
        }
        shop.save();
        say("GOV-02 ECO-03 "+phase+" PASS "+x.checked);
    }
}
