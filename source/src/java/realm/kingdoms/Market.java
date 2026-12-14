package realm.kingdoms;

import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.trading.*;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import static realm.kingdoms.Justice.*;

/** A quote only lives for a matching menu. Village gossip, demand, uses, the
 * serialized base price and other players' offers are not edited. */
final class Market {
    private final Court court;
    private final Map<UUID,Visit> visits=new HashMap<>();
    private final Map<UUID,Bill> open=new HashMap<>();
    private record Visit(AbstractVillager npc,long at){}
    private record Bill(AbstractVillager npc,int menu,MerchantOffers offers){}
    Market(Court court){this.court=court;}
    private boolean denied(ServerPlayer p,AbstractVillager v,Place at){
        if(court.response.sealed(at.key())||court.response.frightened(v,at)){
            court.hint(p,"§e市集暂歇，居民正在避难。",40);return true;
        }
        if(court.law.grade(p.getUUID(),at.house(),at.key(),court.time())>=REFUSE){
            court.hint(p,"§c"+at.label()+"拒绝与你交易。按 J → R 查看案由和赈济办法。",55);
            return true;
        }
        return false;
    }
    void meet(PlayerInteractEvent.EntityInteract ev,ServerPlayer p,AbstractVillager v,Place place){
        if(denied(p,v,place)){
            v.setUnhappyCounter(36);
            ev.setCanceled(true);ev.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        visits.put(p.getUUID(),new Visit(v,court.time()));
    }
    void open(ServerPlayer p,AbstractContainerMenu menu){
        if(!(menu instanceof MerchantMenu trade))return;
        Visit visit=visits.remove(p.getUUID());
        if(visit==null||court.time()!=visit.at||visit.npc.getTradingPlayer()!=p||trade.getOffers()!=visit.npc.getOffers())return;
        var place=court.map.home(visit.npc);if(place==null)return;
        var f=court.law.peek(p.getUUID(),place.house());
        int percent=f==null?0:f.trade(place.key(),court.time());
        close(p.getUUID());
        var offers=trade.getOffers();
        open.put(p.getUUID(),new Bill(visit.npc,menu.containerId,offers));
        if(percent==0)return;
        boolean adjusted=false;
        for(var offer:offers)if(offer instanceof Quote quote){
            var in=offer.getBaseCostA();
            int cost=offer.getCostA().getCount();
            int price=newPrice(cost,in.getMaxStackSize(),percent);
            if(cost==price)continue;
            int base=in.getCount();
            int raw=base+Math.max(0,(int)Math.floor(base*offer.getDemand()*offer.getPriceMultiplier()));
            quote.dragonhold$quote(price,price-raw);adjusted=true;
        }
        if(adjusted)court.hint(p,percent<0?"§a商人感谢你保护居民，给出了优待价。":"§e商人对你心存戒备，报价有所提高。",30);
    }
    static int newPrice(int count,int limit,int percent){
        if(percent==0)return count;
        return Math.min(limit,Math.max(1,count+(percent>0?1:-1)*Math.max(1,Math.round(count*Math.abs(percent)/100f))));
    }
    void close(UUID id){
        var bill=open.remove(id);
        if(bill!=null)for(var o:bill.offers)if(o instanceof Quote price)price.dragonhold$quote(0,0);
    }
    void clear(){for(var id:List.copyOf(open.keySet()))close(id);visits.clear();}
    void interrupt(AbstractVillager v){
        if(v.getTradingPlayer() instanceof ServerPlayer p){
            if(p.containerMenu instanceof MerchantMenu)p.closeContainer();
            if(v.getTradingPlayer()==p)v.setTradingPlayer(null);
            close(p.getUUID());
        }
    }
    void clean(){
        visits.values().removeIf(v->v.at<court.time());
        for(var id:List.copyOf(open.keySet())){
            var p=court.player(id);var b=open.get(id);
            if(p==null||p.containerMenu.containerId!=b.menu||b.npc.getTradingPlayer()!=p||!b.npc.isAlive()){close(id);continue;}
            Place place=court.map.home(b.npc);
            if(place!=null&&denied(p,b.npc,place))interrupt(b.npc);
        }
    }
}
