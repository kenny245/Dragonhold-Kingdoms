package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import static realm.kingdoms.TradeNetwork.*;

/** Transient bodies borrow a paid consignment. Their UUIDs and biographies
 * outlive the visible legs. Neither military nor worker slots are allocated. */
final class Caravans {
    private final Watch w;
    private final Map<UUID,Human> present=new HashMap<>();
    Caravans(Watch w){this.w=w;}
    boolean current(Human h){return present.get(h.getUUID())==h;}
    int bodies(){return present.size();}

    private record End(BlockPos square,BlockPos gate){}
    private End endpoint(Town t){
        if(t.site>=Justice.FRONTIER&&w.frontier!=null){
            var town=w.frontier.sim.town(t.site-Justice.FRONTIER);
            if(town!=null){
                var base=Charter.base(town);
                return new End(base.at(0,1,5),base.at(0,1,Math.max(19,town.lane)));
            }
        }
        for(var s:w.chart.sites)if(s.key()==t.site){
            var gate=s.waypoint();
            if(s.house()>=1&&s.house()<=7&&s.type()!=0&&s.districts()&&s.variant()==2)
                return new End(s.at(0,1,5),gate);
            return new End(gate,gate);
        }
        var fallback=new BlockPos(t.x,0,t.z);
        return new End(fallback,fallback);
    }
    private record Road(End from,End to){
        private static double length(BlockPos a,BlockPos b){return Math.hypot(a.getX()-b.getX(),a.getZ()-b.getZ());}
        private static BlockPos between(BlockPos a,BlockPos b,double fraction,int y){
            return new BlockPos((int)Math.round(a.getX()+(b.getX()-a.getX())*fraction),y,
                (int)Math.round(a.getZ()+(b.getZ()-a.getZ())*fraction));
        }
        BlockPos at(double fraction){
            double start=length(from.square,from.gate),end=length(to.gate,to.square),road=length(from.gate,to.gate);
            double d=Math.max(0,Math.min(1,fraction))*(start+road+end);
            if(start>0&&d<start)return between(from.square,from.gate,d/start,from.square.getY());
            if(end>0&&d>=start+road)return between(to.gate,to.square,(d-start-road)/end,to.square.getY());
            return between(from.gate,to.gate,road==0?1:(d-start)/road,0);
        }
    }
    private BlockPos road(BlockPos aim){
        // Prefer paving, including a completed Causeway. An abstract leg
        // across unloaded or impassable terrain never requests a ticket.
        BlockPos best=null;
        int score=Integer.MAX_VALUE;
        for(int i=0;i<21;i++){
            int x=aim.getX()+(int)Math.round(Math.cos(2.4*i)*Math.sqrt(i));
            int z=aim.getZ()+(int)Math.round(Math.sin(2.4*i)*Math.sqrt(i));
            var at=aim.getY()==0?Frontier.ground(w.world,x,z):new BlockPos(x,aim.getY(),z);
            if(at==null||!Streets.floor(w.world,at)||w.court.response.unsafe(at))continue;
            var floor=w.world.getBlockState(at.below());
            if(floor.hasBlockEntity()||floor.is(BlockTags.LEAVES)||floor.is(BlockTags.LOGS)||
               floor.is(BlockTags.STAIRS)||floor.is(BlockTags.BEDS)||!floor.getFluidState().isEmpty()||
               w.frontier!=null&&w.frontier.ledger.claims.protectedAt(at))continue;
            boolean paved=floor.is(Blocks.DIRT_PATH)||floor.is(Blocks.GRAVEL)||floor.is(Blocks.COARSE_DIRT)||
                    floor.is(Blocks.COBBLESTONE)||floor.is(Blocks.STONE_BRICKS)||floor.is(Blocks.STONE_SLAB);
            int cost=i+(paved?0:22);
            if(cost<score){score=cost;best=at;}
            if(cost==0)break;
        }
        return best;
    }
    private boolean close(BlockPos p,int radius){
        for(var player:w.world.players()){
            double dx=player.getX()-p.getX(),dz=player.getZ()-p.getZ();
            if(dx*dx+dz*dz<=radius*radius)return true;
        }
        return false;
    }
    void pulse(){
        var book=Commerce.existing(w.world);
        if(book==null||book.failed||w.frontier==null||w.world.players().isEmpty()){
            for(var h:present.values())if(h.isAlive())h.discard();
            present.clear();return;
        }
        var nearby=new HashSet<UUID>();
        var net=book.network;
        double part=(w.frontier==null?w.world.getGameTime()%Expanse.PERIOD:w.frontier.sim.remainder)
            /(double)Expanse.PERIOD;
        int budget=MarketLife.RULES.activeCaravans();
        for(var v:net.visits.values())if(budget>0){
            double at=v.returning?1-(book.clock+part-v.until)/(v.home-v.until):1;
            if(show(book,v.trip,at,v.returning?-1:0,nearby))budget--;
        }
        for(var trip:net.wagons)if(budget>0&&trip.wait==0&&
            show(book,trip,trip.progress(book.clock,part),1,nearby))budget--;
        for(var it=present.entrySet().iterator();it.hasNext();){
            var e=it.next();var h=e.getValue();
            if(h.isAlive()&&!h.isRemoved()&&nearby.contains(e.getKey()))continue;
            if(h.isAlive()){Commerce.market(w.world).suspend(h);h.discard();}
            it.remove();
        }
    }
    private boolean show(TradeBook book,Wagon trip,double fraction,int direction,Set<UUID> nearby){
        var source=book.network.towns.get(trip.from);
        var target=book.network.towns.get(trip.to);
        var road=new Road(endpoint(source),endpoint(target));
        var pos=road.at(fraction);
        if(!close(pos,112))return false;
        var feet=road(pos);
        if(feet==null||!Watch.loaded(w.world,feet,10)||!w.nearby(feet,112)||Watch.nearDragon(w.world,feet,20))return false;
        double stride=10.0/Math.max(24,source.distance(target));
        var next=direction==0?feet:road(road.at(fraction+direction*stride));
        if(next==null)next=feet;
        boolean visible=actor(book,trip,source,true,feet,next,nearby,direction);
        var rear=road(direction==0?feet.offset(2,0,0):road.at(fraction-direction*stride*.32));
        if(rear!=null&&trip.helper>0)visible|=actor(book,trip,source,false,rear,direction==0?rear:feet,nearby,direction);
        return visible;
    }
    private boolean actor(TradeBook book,Wagon trip,Town source,boolean leader,BlockPos feet,BlockPos next,
                          Set<UUID> nearby,int direction){
        UUID id=leader?source.merchant:source.porter;
        if(id==null)return false;
        var h=present.get(id);
        if(h!=null&&(!h.isAlive()||h.isRemoved()||h.freight!=trip.id))return false;
        String name=post(source.site,leader);
        if(h==null){
            var record=w.book.people.get(id);
            if(record!=null&&(!record.living()||record.present||!name.equals(record.source))||
                record==null&&!w.book.people.vacant(name,w.world.getGameTime())||w.world.getEntity(id)!=null||
                present.size()>=MarketLife.RULES.activeCaravans()*2||!Watch.loaded(w.world,feet,10)||
                !w.nearby(feet,96)||!w.world.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                    new AABB(feet).inflate(.22)).isEmpty())return false;
            h=Human.create(w.world);if(h==null)return false;
            h.hire(trip.seller,Human.PORTER,0,feet);
            h.source=name;h.setUUID(id);h.freight=trip.id;h.caravanRole(leader);h.tradeOrigin=source.site;
            h.setHealth(leader?trip.health:trip.helper);
            h.setCustomName(Component.literal(record==null?Census.freshName(id):record.name));
            if(!w.world.addFreshEntity(h))return false;
            present.put(id,h);
        }
        if(h.person==null&&w.world.getEntity(id)==h)Life.managed(h);
        if(h.person!=null&&!h.tagged){
            h.tagged=true;h.setCustomName(Component.literal(h.person.name+" · ").append(
            Component.translatable(leader?"dragonkingdoms.market.factor":"dragonkingdoms.market.porter")));
        }
        nearby.add(id);
        float hp=h.getHealth();
        if(leader&&trip.health!=hp||!leader&&trip.helper!=hp){
            if(leader)trip.health=hp;else trip.helper=hp;
            book.stock.changed();
        }
        h.tripState=direction>0?StatusNote.Code.CARAVAN_TRAVEL:
            direction<0?StatusNote.Code.CARAVAN_RETURN:StatusNote.Code.CARAVAN_SELL;
        if(h.day.visitor==null||h.day.visitUntil<w.world.getGameTime()){
            h.day.visitor=null;
            h.work(next,"",false);
        }else{h.updated=h.tickCount;h.getNavigation().stop();}
        // Equipment is a non-dropping display of the ledger, never cargo.
        var item=leader?Items.MAP:direction<0?Items.CHEST:Delight.item(trip.product());
        if(!h.getMainHandItem().is(item)){
            var display=new ItemStack(item);
            if(!display.isEmpty())display.getOrCreateTag().putBoolean("DragonholdDisplay",true);
            h.setItemSlot(EquipmentSlot.MAINHAND,display);h.setDropChance(EquipmentSlot.MAINHAND,-1);
        }
        return true;
    }

    Commerce.Counter counter(Human h){
        var b=Commerce.existing(w.world);
        if(b==null||b.failed||!current(h)||!h.factor||h.person==null||!h.person.current(h.ticket))return null;
        var v=b.network.visits.get(h.tradeOrigin);
        if(v==null||v.returning||v.trip.id!=h.freight||b.clock>=v.until||
            v.trip.health<=0||!Delight.active(v.trip.product()))return null;
        var source=b.network.towns.get(v.trip.from);var to=b.network.towns.get(v.trip.to);
        if(!h.getUUID().equals(source.merchant)||to.owner!=v.trip.buyer||
            endpoint(to).square.distToCenterSqr(h.position())>10*10||MarketSupply.blocked(w.court,to.site))return null;
        var shop=b.stock.traders.get(source.merchant);
        if(shop==null||shop.site!=to.site||!post(source.site,true).equals(shop.post))return null;
        return new Commerce.Counter(to.site,0,source.origin,to.owner,Goods.GUILD,h,null,null,v.trip.id);
    }
    void casualty(Human h){
        if(!current(h))return;
        present.remove(h.getUUID());
        var b=Commerce.existing(w.world);
        if(b==null||b.failed)return;
        var network=b.network;var source=network.towns.get(h.tradeOrigin);
        if(source==null)return;
        var v=network.visits.get(h.tradeOrigin);
        var trip=v!=null?v.trip:network.wagons.stream().filter(x->x.id==h.freight).findFirst().orElse(null);
        if(trip==null||trip.id!=h.freight)return;
        if(h.factor){
            if(v==null)network.wreck(b.stock,trip);
            else if(!v.returning){
                if(b.prepared!=null||MarketSupply.disputed(b,h.getUUID(),b.stock.traders.get(h.getUUID()))){
                    trip.health=0;b.stock.changed();b.saveOrders();return;
                }
                network.close(b.stock,v,b.clock);
            }
            source.merchant=null;trip.health=0;
        }else{
            source.porter=null;trip.helper=0;
            if(v==null)trip.due++;
        }
        b.stock.changed();b.saveOrders();
    }
}
