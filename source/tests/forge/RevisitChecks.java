package realm.kingdoms;

import java.util.function.Function;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.ITeleporter;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.TradeStatus.*;

/** A saved counter stays closed while its vendor is away. Exercise Forge's
 * dimension transfer with a destination on the disposable server. */
final class RevisitChecks {
    private static Villager travel(Villager who,ServerLevel to,Vec3 where)throws Exception{
        // The official compilation jar lacks this Forge overload.
        var method=Entity.class.getMethod("changeDimension",ServerLevel.class,ITeleporter.class);
        var door=new ITeleporter(){
            @Override public PortalInfo getPortalInfo(Entity e,ServerLevel to,Function<ServerLevel,PortalInfo> fallback){
                return new PortalInfo(where,Vec3.ZERO,0,0);
            }
        };
        return (Villager)method.invoke(who,to,door);
    }
    private static TradeView.Row wheat(TownTrade t){
        var page=t.market.open(t.x.host,t.pos,Counters.find(t.x.host,t.pos));
        t.x.verify(page.status()==OK,"same operating counter "+page.status());
        return page.view().rows().stream().filter(r->r.id().equals("buy_wheat")).findFirst().orElseThrow();
    }
    static void run(WorldChecks x,String phase)throws Exception{
        var shop=new TownTrade(x);
        shop.restore();shop.select(3,"market");
        var site=x.watch.chart.sites.stream().filter(s->s.house()==3&&s.type()==0).findFirst().orElseThrow();
        var plan=CityPlan.of(site);
        var counter=plan.shops.stream().filter(p->p.profile().equals("market")).findFirst().orElseThrow();
        int lease=plan.trader(counter);
        var vendor=(Villager)shop.counter.merchant();
        var id=vendor.getUUID();
        if(phase.equals("worldRevisit")){
            x.verify(shop.market.book.sequence==4&&wheat(shop).left()==0,"first stock through second city");
            var stand=counter.feet(site);
            for(var changed:java.util.List.of(stand.above(),stand,stand.below())){
                var state=x.w.getBlockState(changed);
                var damage=changed.equals(stand.below())?Blocks.AIR:Blocks.STONE;
                x.verify(x.w.setBlock(changed,damage.defaultBlockState(),2),"damaged counter approach");
                x.verify(shop.market.open(x.host,shop.pos,Counters.find(x.host,shop.pos)).status()==CLOSED,"obstruction at "+changed);
                x.w.setBlock(changed,state,2);
                x.verify(wheat(shop).left()==0&&shop.market.book.sequence==4,"original stock after repair");
            }
            var issued=shop.market.open(x.host,shop.pos,Counters.find(x.host,shop.pos)).view();
            var command=new TradeView.Request(issued.session(),issued.token(),0,1);
            var away=x.server.getLevel(Level.NETHER);
            var position=vendor.position();
            away.getChunk(0,0);
            var other=travel(vendor,away,new Vec3(5,70,5));
            CityChecks.restore(x,away,other.blockPosition(),id);
            x.verify(other.getUUID().equals(id)&&other.isAlive()&&x.w.getEntity(id)==null,"same living identity in Nether");
            var unstaffed=Counters.find(x.host,shop.pos);
            x.verify(unstaffed!=null&&unstaffed.merchant()==null&&shop.market.act(x.host,command,unstaffed).status()==CLOSED,
                "check merchant before debit");
            x.clock(12001);
            x.verify(!x.watch.book.house(x.w,site,plan.homes.get(lease),lease)&&id.equals(x.watch.book.tenant(site,lease)),
                "an absent traveller never becomes a replacement");
            var back=travel(other,x.w,position);
            CityChecks.restore(x,x.w,back.blockPosition(),id);
            shop.counter=Counters.find(x.host,shop.pos);
            x.verify(shop.counter.merchant()==back&&wheat(shop).left()==0&&shop.market.book.sequence==4,
                "one tenant, same shelf");
            x.settle(19);x.verify(wheat(shop).left()==0,"before scheduled supply");
            x.settle(21);x.verify(wheat(shop).left()==10,"two periods and full shelf");
            shop.act("buy_wheat",1,BOUGHT);
        }else x.verify(wheat(shop).left()==9&&shop.market.book.sequence==5,"same sale after reopening");
        shop.save();
        say("BLD-03 ECO-03 "+phase+" PASS merchant="+id+" receipts="+shop.market.book.sequence+" left="+wheat(shop).left()+
            " checks="+x.checked);
    }
}
