package realm.kingdoms;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import static realm.kingdoms.Diplomacy.*;
import static realm.kingdoms.RoyalPages.*;

/** One displayed quote and at most one unprocessed action per connected
 * player. Main-thread execution follows the court's confirmed death batch. */
final class RoyalDesk {
    private static final int LIFE=600;
    private final Frontier front;
    private final Map<UUID,Visit> visits=new HashMap<>();

    private static final class Visit {
        final ServerPlayer viewer;
        Page shown;
        Order terms;
        Action queued;
        long at;
        int reads;
        Visit(ServerPlayer viewer){this.viewer=viewer;}
    }
    RoyalDesk(Frontier front){this.front=front;}
    private boolean present(ServerPlayer p){
        return p.level()==front.world&&p.isAlive()&&!p.isRemoved()&&front.world.players().contains(p);
    }
    private Page display(Visit v,Query q,Result feedback){
        boolean owner=front.allowed(v.viewer);
        var m=front.sim;
        v.terms=q.section()==Section.TREATIES&&q.other()>0?RoyalPages.quote(m,q,null):null;
        v.queued=null;
        v.at=front.world.getGameTime();
        long token=UUID.randomUUID().getMostSignificantBits();
        v.shown=RoyalPages.issue(m,q,token,owner,feedback);
        return v.shown;
    }
    Page open(ServerPlayer p,Query q){
        if(!present(p))return null;
        Visit v=visits.get(p.getUUID());
        if(v==null||v.viewer!=p){
            v=new Visit(p);
            visits.put(p.getUUID(),v);
        }
        if(v.at!=front.world.getGameTime())v.reads=0;
        if(v.reads>=8||v.queued!=null)return null;
        v.reads++;
        return display(v,q,null);
    }
    private Visit current(ServerPlayer p,long id){
        var v=visits.get(p.getUUID());
        return v!=null&&v.viewer==p&&v.shown!=null&&v.shown.query().id()==id?v:null;
    }
    boolean queue(ServerPlayer p,RoyalWire.Signature s){
        var v=current(p,s.id());
        if(v==null||v.queued!=null||s.action()==null||s.token()!=v.shown.token()||!present(p))return false;
        v.queued=s.action();
        return true;
    }
    Page decide(ServerPlayer p){
        var v=visits.get(p.getUUID());
        if(v==null||v.viewer!=p||v.queued==null)return null;
        Action action=v.queued;
        v.queued=null;
        if(!present(p)){remove(p.getUUID());return null;}
        Result result;
        var quote=v.terms;
        if(!v.shown.owner()||!front.allowed(p)||quote==null)result=Result.READ_ONLY;
        else if(front.world.getGameTime()-v.at>=LIFE)result=Result.STALE;
        else{
            var order=new Order(quote.other(),action,quote.turn(),quote.revision(),quote.monarch(),quote.proposal());
            var m=front.sim;
            result=m.diplomacy.sign(m,order);
            if(result==Result.OK){
                front.muster.recall();
                front.changed();
            }
        }
        return display(v,v.shown.query(),result);
    }
    void step(){
        if(visits.isEmpty())return;
        long now=front.world.getGameTime();
        for(var it=visits.values().iterator();it.hasNext();){
            var v=it.next();
            if(!present(v.viewer)){it.remove();continue;}
            if(v.queued!=null)RoyalWire.send(v.viewer,decide(v.viewer));
            else if(now-v.at>=LIFE||v.shown==null&&now!=v.at)it.remove();
        }
    }
    void close(ServerPlayer p,long id){
        var v=current(p,id);
        if(v!=null){v.queued=null;v.terms=null;v.shown=null;}
    }
    void remove(UUID id){visits.remove(id);}
}
