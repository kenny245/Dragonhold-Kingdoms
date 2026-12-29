package realm.kingdoms.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import realm.kingdoms.*;
import realm.kingdoms.StreetGuide.Stop;
import static realm.kingdoms.client.AtlasNames.tr;

/** Short-lived, local-only guidance. Selecting a counter never opens a trade. */
@Mod.EventBusSubscriber(value=Dist.CLIENT,modid=Kingdoms.ID)
public final class ShopTrail {
    private ShopTrail(){}
    private static ShopGuide current;
    private static int age,remaining,person=-1;
    private static boolean local;
    private static ShopGuide.Category requested;
    private static BlockPos desk,door;
    private static final NearRoad walk=new NearRoad();
    static ShopGuide current(){return current;}
    static ShopGuide.Entry entry(Site site,Stop stop){
        return stop.counter()&&current!=null&&current.site()==site.key()?current.at(stop.block()):null;
    }
    static void reset(){current=ShopGuide.incoming=null;clear();}
    static void clear(){desk=door=null;walk.clear();remaining=0;person=-1;local=false;requested=null;}
    static String shelves(Site site,Stop stop){
        var entry=entry(site,stop);
        if(entry==null||!entry.available())return "";
        var goods=new StringJoiner(" · ");
        goods.add(tr(entry.stock().key()));
        for(var c:ShopGuide.Category.values())if(entry.stock().offers(c))goods.add(tr("shop.category."+c.ordinal()));
        return "\n"+goods;
    }
    private static void point(ShopGuide.Entry e){
        Compass.point(e.location(),tr("shop.follow",e.name()));
        local=true;desk=e.desk();track(e);
    }
    static ShopGuide.Entry nearest(BlockPos from,ShopGuide.Category kind){
        if(current==null)return null;
        return current.shops().stream().filter(e->e.available()&&e.stock().offers(kind)&&e.location().distSqr(from)<=128*128)
            .min(Comparator.comparingDouble(e->e.location().distSqr(from))).orElse(null);
    }
    static void find(Minecraft mc,ShopGuide.Category category){
        var from=mc.player.blockPosition();var nearest=nearest(from,category);
        if(nearest==null){mc.player.displayClientMessage(Component.literal(tr("shop.changed")),true);return;}
        var issue=Gazette.client;var site=issue==null?null:issue.find(current.site());
        if(site!=null&&site.house()>0&&issue.known(site)){
            var map=StreetMap.open(site);
            if(map!=null){
                int i=map.nearestCounter(from,current,category);
                boolean added=map.stops.stream().noneMatch(s->s.counter()&&s.block().equals(nearest.desk()));
                if(i>=0&&!added){
                    var stop=map.stops.get(i);var seller=current.at(stop.block());
                    if(seller!=null&&seller.available()&&seller.stock().offers(category)){
                        Compass.follow(map,List.of(stop));requested=category;
                        mc.setScreen(null);return;
                    }
                }
            }
        }
        point(nearest);requested=category;mc.setScreen(null);
    }
    static void selected(Site site,Stop stop){
        clear();
        if(!stop.counter())return;
        desk=stop.block();
        door=StreetGuide.entrance(site,stop);
    }
    static void tick(Minecraft mc,Gazette issue){
        if(mc.level.dimension()!=Level.OVERWORLD){reset();return;}
        var msg=ShopGuide.incoming;
        ShopGuide.incoming=null;
        if(msg!=null){
            current=msg;age=0;
            var s=issue==null?null:issue.find(msg.site());
            if(msg.follow()!=null){
                var e=msg.at(msg.follow());
                if(e!=null&&e.available()){
                    var map=s!=null&&s.house()>0&&issue.known(s)?StreetMap.open(s):null;
                    Stop stop=map==null?null:map.stops.stream().filter(o->o.counter()&&o.block().equals(e.desk())).findFirst().orElse(null);
                    if(stop!=null){Compass.follow(map,List.of(stop));track(e);}
                    else point(e);
                }
            }
        }else if(++age>100)current=null;
        if(desk!=null&&(local||requested!=null)){
            var e=current==null?null:current.at(desk);
            if(e==null||!e.available()||local&&e.entity()!=person||requested!=null&&!e.stock().offers(requested)){
                Compass.clear();
                mc.player.displayClientMessage(Component.literal(tr("shop.changed")),true);
            }else if(local)Compass.moveKeeper(e.location());
        }
        if((desk!=null&&mc.screen instanceof TradeScreen)||(person>=0&&--remaining<=0))Compass.clear();
    }
    private static void track(ShopGuide.Entry e){
        remaining=1200;person=e.entity();walk.clear();
    }
    static boolean following(){return person>=0;}
    static boolean arrive(Site site,Stop stop){
        var e=entry(site,stop);
        if(e==null||!e.available()||e.location()==null)return false;
        track(e);
        Minecraft.getInstance().player.displayClientMessage(Component.literal(tr("shop.follow",e.name())),true);
        return true;
    }
    // Rebuild at most once a second and only after a material move.
    static StreetMap.Route update(StreetMap streets,StreetMap.Route route,Minecraft mc){
        var e=entry(streets.site,route.stop);
        if(following()&&(e==null||!e.available()||e.entity()!=person)){
            mc.player.displayClientMessage(Component.literal(tr(e==null?"shop.unknown":e.key())),true);
            return null;
        }
        if(e==null)return route;
        var target=following()?e.location():e.stand();
        if(target==null||target.equals(route.destination))return route;
        if(following()){
            if(mc.player.tickCount%20!=0&&route.destination.distSqr(target)<=16)return route;
            if(route.destination.distSqr(target)<=4&&target.distToCenterSqr(mc.player.position())>16)return route;
        }
        return streets.new Route(route.stop,target);
    }
    static String title(Site site,Stop stop){
        var e=entry(site,stop);
        if(e==null)return "";
        return tr(e.key())+(e.name().isEmpty()?"":" · "+e.name()+" · "+tr(e.stock().key()));
    }
    static BlockPos desk(){return desk;}
    static BlockPos door(){return following()?null:door;}
    static boolean close(Minecraft mc){
        var shop=desk==null||current==null?null:current.at(desk);
        if(shop==null||!shop.available())return false;
        var h=mc.level.getEntity(shop.entity());
        return h!=null&&h.isAlive()&&mc.player.distanceToSqr(h)<10.24&&mc.player.hasLineOfSight(h);
    }
    @SubscribeEvent public static void keeper(RenderNameTagEvent event){
        if(current==null)return;
        var mc=Minecraft.getInstance();
        var actor=event.getEntity();
        if(mc.player==null||mc.options.hideGui||mc.screen!=null||actor.isInvisibleTo(mc.player))return;
        boolean tracked=actor.getId()==person;
        if(actor.distanceToSqr(mc.player)>(tracked?48*48:12*12))return;
        for(var e:current.shops())if(e.available()&&e.entity()==actor.getId()){
            if(event.getResult()==net.minecraftforge.eventbus.api.Event.Result.DENY)return;
            event.setContent(Component.translatable("dragonkingdoms.atlas.shop.label",event.getOriginalContent())
                .withStyle(tracked?net.minecraft.ChatFormatting.GREEN:net.minecraft.ChatFormatting.GOLD));
            event.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
            return;
        }
    }
    static boolean walkableFloor(BlockState floor,net.minecraft.world.level.BlockGetter level,BlockPos at){
        return floor.is(Blocks.DIRT_PATH)||floor.getBlock() instanceof SlabBlock||floor.getBlock() instanceof StairBlock||
            floor.isFaceSturdy(level,at,Direction.UP);
    }
    static boolean door(BlockState state){
        return state.getBlock() instanceof DoorBlock d&&(d.isOpen(state)||d.type().canOpenByHand());
    }
    static boolean free(net.minecraft.world.level.BlockGetter level,BlockPos p){
        if(level instanceof Level live&&!GateSurvey.loaded(live,p))return false;
        var floor=level.getBlockState(p.below());
        if(!floor.getFluidState().isEmpty()||floor.getBlock() instanceof LeavesBlock||!walkableFloor(floor,level,p.below()))return false;
        for(int y=0;y<2;y++){
            var q=p.above(y);var b=level.getBlockState(q);
            if(!b.getFluidState().isEmpty()||!b.getCollisionShape(level,q).isEmpty()&&!door(b))return false;
        }
        return true;
    }
    static boolean blocked(){return walk.blocked;}
    static BlockPos aim(Minecraft mc,BlockPos pin){
        if(following()){
            var h=mc.level.getEntity(person);
            if(h!=null&&mc.player.distanceToSqr(h)<=12*12&&mc.player.hasLineOfSight(h)){
                walk.clear();return h.blockPosition();
            }
        }
        return walk.aim(mc.level,mc.player.blockPosition(),pin,mc.player.tickCount);
    }
}
