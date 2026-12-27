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
    private static BlockPos desk,door,side,held;
    static ShopGuide current(){return current;}
    static ShopGuide.Entry entry(Site site,Stop stop){
        return stop.counter()&&current!=null&&current.site()==site.key()?current.at(stop.block()):null;
    }
    static void reset(){current=ShopGuide.incoming=null;clear();}
    static void clear(){desk=door=side=held=null;remaining=0;person=-1;}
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
            if(msg.follow()!=null&&s!=null&&issue.known(s)){
                var e=msg.at(msg.follow());
                if(e!=null&&e.available()){
                    var map=StreetMap.open(s);
                    if(map!=null)for(var stop:map.stops)if(stop.block().equals(e.desk())&&stop.counter()){
                        Compass.follow(map,List.of(stop));track(e);break;
                    }
                }
            }
        }else if(++age>100)current=null;
        if((desk!=null&&mc.screen instanceof TradeScreen)||(person>=0&&--remaining<=0))Compass.clear();
    }
    private static void track(ShopGuide.Entry e){
        remaining=1200;person=e.entity();side=held=null;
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
        return tr(e.key())+(e.name().isEmpty()?"":" · "+e.name());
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
    private static boolean free(Level level,BlockPos p){
        if(!level.hasChunkAt(p))return false;
        var floor=level.getBlockState(p.below());
        if(!walkableFloor(floor,level,p.below()))return false;
        for(int y=0;y<2;y++){
            var q=p.above(y);var b=level.getBlockState(q);
            if(!b.getFluidState().isEmpty()||!b.getCollisionShape(level,q).isEmpty()&&!door(b))return false;
        }
        return true;
    }
    // The map predates live depots. At a level obstruction, guide the walker
    // along a free shoulder and past it before returning to the street.
    static BlockPos aim(Minecraft mc,BlockPos pin){
        if(desk==null)return pin;
        var p=mc.player.blockPosition();
        if(following()){
            var h=mc.level.getEntity(person);
            if(h!=null&&mc.player.distanceToSqr(h)<=12*12&&mc.player.hasLineOfSight(h))return h.blockPosition();
        }
        if(side!=null){
            if(p.equals(side)){side=held;held=null;}
            if(side!=null&&p.distSqr(side)<=25&&free(mc.level,side))return side;
            side=held=null;
        }
        if(p.getY()!=pin.getY())return pin;
        int dx=pin.getX()-p.getX(),dz=pin.getZ()-p.getZ();
        if(p.distSqr(pin)<4)return pin;
        boolean across=Math.abs(dx)>=Math.abs(dz);
        var dir=Direction.fromDelta(across?Integer.signum(dx):0,0,across?0:Integer.signum(dz));
        var obstacle=p.relative(dir);
        if(free(mc.level,obstacle)){
            // Rounding the last corner from one block off the street can
            // cut diagonally through an old crate. Stay on the open side.
            if(Math.abs(across?dz:dx)==1&&!free(mc.level,p.offset(Integer.signum(dx),0,Integer.signum(dz)))
                    &&free(mc.level,p.relative(dir,2))){
                side=p.relative(dir,2);return side;
            }
            return pin;
        }
        for(var turn:List.of(dir.getClockWise(),dir.getCounterClockWise())){
            var first=p.relative(turn);
            if(free(mc.level,first)&&free(mc.level,first.relative(dir))&&free(mc.level,first.relative(dir,2))){
                side=first;held=first.relative(dir,2);return side;
            }
        }
        return pin;
    }
}
