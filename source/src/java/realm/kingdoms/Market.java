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
    private record Bill(AbstractVillager npc,MerchantMenu menu,MerchantOffers offers,int house,int site,int percent){}
    Market(Court court){this.court=court;}
    private boolean denied(ServerPlayer p,AbstractVillager v,Place at){
        // An existing emerald menu must also close if its owner returns to town.
        if(v instanceof Villager resident&&court.map.residence(resident)>=0)return true;
        if(WarAlarm.closed(court.watch,at.key())){
            p.displayClientMessage(WarAlarm.closed(),true);return true;
        }
        String reason;
        if(court.response.sealed(at.key())||court.response.frightened(v,at))reason="§e市集暂歇，居民正在避难。";
        else if(at.house()>0&&at.house()<8&&Watch.foes(court.world,at.house(),Crown.HOME))
            reason="§c两国正在交战，"+at.label()+"不接待敌国来客。";
        else if(court.law.grade(p.getUUID(),at.house(),at.key(),court.time())>=REFUSE)
            reason="§c"+at.label()+"拒绝与你交易。按 J → R 查看案由和赈济办法。";
        else return false;
        if(v.getTradingPlayer()==p)court.chat(p,reason);
        else court.hint(p,reason,40);
        return true;
    }
    void meet(PlayerInteractEvent.EntityInteract ev,ServerPlayer p,AbstractVillager v,Place place){
        if(denied(p,v,place)){
            v.setUnhappyCounter(36);
            ev.setCanceled(true);ev.setCancellationResult(InteractionResult.FAIL);
            return;
        }
        visits.put(p.getUUID(),new Visit(v,court.time()));
    }
    private int price(ServerPlayer p,Place at){
        var file=court.law.peek(p.getUUID(),at.house());
        return file==null?0:file.trade(at.key(),court.time());
    }
    /** Check the same NPC, jurisdiction and price the player saw. This
     * also runs immediately before vanilla processes a merchant click. */
    boolean current(ServerPlayer p,MerchantMenu menu){
        var b=open.get(p.getUUID());
        if(b==null||b.menu!=menu)return true; // vanilla and other merchants
        var v=b.npc;
        if(p.containerMenu!=menu||v.getTradingPlayer()!=p||!v.isAlive()||v.isRemoved()){
            if(p.containerMenu==menu)p.closeContainer();
            close(p.getUUID());return false;
        }
        var place=court.map.home(v);
        boolean same=Court.actual(p)&&p.level()==court.world&&place!=null&&
            place.house()==b.house&&place.key()==b.site&&menu.getOffers()==b.offers;
        if(same&&denied(p,v,place)){interrupt(v);return false;}
        if(!same||price(p,place)!=b.percent){
            court.chat(p,"领地或报价已经变化，请重新打开交易。");
            interrupt(v);return false;
        }
        return true;
    }
    void open(ServerPlayer p,AbstractContainerMenu menu){
        if(!(menu instanceof MerchantMenu trade))return;
        Visit visit=visits.remove(p.getUUID());
        if(visit==null||visit.npc.getTradingPlayer()!=p||trade.getOffers()!=visit.npc.getOffers())return;
        var place=court.map.home(visit.npc);
        if(place==null||!Court.actual(p)||!visit.npc.isAlive()||denied(p,visit.npc,place)){
            interrupt(visit.npc);return;
        }
        int percent=price(p,place);
        close(p.getUUID());
        var offers=trade.getOffers();
        open.put(p.getUUID(),new Bill(visit.npc,trade,offers,place.house(),place.key(),percent));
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
            if(p==null){close(id);continue;}
            current(p,b.menu);
        }
    }
}
