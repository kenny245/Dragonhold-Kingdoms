package realm.kingdoms;

import java.util.UUID;
import net.minecraft.world.item.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.entity.schedule.Schedule;
import net.minecraft.world.entity.schedule.ScheduleBuilder;
import net.minecraft.world.level.block.state.BlockState;
import static realm.kingdoms.Commerce.*;
import static realm.kingdoms.ShopSites.Part.*;

/** The building supplies its services. The actual keeper supplies their trade
 * and retains their own inventory when moving between desks. */
public final class Counters {
    public static int identify(Gazette atlas,Expanse m,BlockPos at,BlockState state){
        for(var place:atlas.chart()){
            if(place.house()==0||Math.abs(place.x()-at.getX())>place.envelope()||
                    Math.abs(place.z()-at.getZ())>place.envelope())continue;
            var plan=Blueprint.forSite(place);
            if(plan.city!=null){
                for(var mark:plan.city.shops)if(mark.phase()==0&&mark.block(place).equals(at))
                    return counterBlock(plan,mark,state)?service(mark.profile()):0;
            }else for(var home:plan.beds)
                if(place.at(home.jobX(),home.floor()+1,home.jobZ()).equals(at))
                    return Landmarks.workstation(home,state)?Goods.profession(home.job()):0;
        }
        if(m!=null)for(var t:m.towns){
            if(!t.surveyed||t.made<2||t.fallen()||Math.abs(t.x-at.getX())>30||Math.abs(t.z-at.getZ())>30)continue;
            var place=Charter.base(t);var plan=Charter.plan(t);
            var shop=plan.shop(place,at,t.made);
            if(shop!=null)return state.is(shop.state().getBlock())?service(shop.point().profile()):0;
            for(var entry:plan.homes)if(entry.rank()<=t.made){
                var home=entry.home();
                if(place.at(home.jobX(),home.floor()+1,home.jobZ()).equals(at))
                    return Landmarks.workstation(home,state)?Goods.profession(home.job()):0;
            }
        }
        return 0;
    }

    // An innkeeper works nights and rests after sunrise. Original villagers
    // keep their own schedules, jobs and MerchantOffers.
    private static final Schedule NIGHT=new ScheduleBuilder(new Schedule())
        .changeActivityAt(0,Activity.IDLE).changeActivityAt(300,Activity.REST)
        .changeActivityAt(2400,Activity.WORK).changeActivityAt(11500,Activity.IDLE)
        .changeActivityAt(12200,Activity.WORK).build();

    static int service(String kind){
        return switch(kind){
            case "market"->FARM;case "smith"->SMITH;case "inn"->INN;case "stable"->STABLE;
            case "books"->BOOKS;case "guild"->GUILD;case "gems"->JEWEL;
            case "royal"->WORKSHOP;case "exchange"->EXCHANGE;
            default->throw new IllegalArgumentException(kind);
        };
    }

    /** Reverse the existing household assignment. Never substitute a nearby villager.
     * This only locates a desk. find() still verifies the building and its keeper. */
    static BlockPos assigned(Watch w,int key,LivingEntity seller){
        if(key==0){
            var job=seller.getBrain().getMemory(MemoryModuleType.JOB_SITE).orElse(null);
            return job!=null&&job.dimension()==w.world.dimension()?job.pos():null;
        }
        if(key>=Justice.FRONTIER){
            var t=w.frontier==null?null:w.frontier.sim.town(key-Justice.FRONTIER);
            if(t==null||!t.surveyed||t.made<2||t.fallen())return null;
            int slot=(ResidentIndex.slot(seller)-512)%8;
            var site=Charter.base(t);var plan=Charter.plan(t);
            if(slot<0||slot>=plan.homes.size()||plan.homes.get(slot).rank()>t.made)return null;
            for(var shop:plan.shops)if(shop.slot()==slot&&shop.point().phase()<=t.made)
                return shop.point().block(site);
            return job(site,plan.homes.get(slot).home());
        }
        for(var site:w.chart.sites)if(site.key()==key){
            var plan=Blueprint.forSite(site);
            if(plan.city!=null){
                for(var mark:plan.city.shops)if(mark.phase()==0){
                    int i=plan.city.trader(mark);
                    if(i>=0&&seller.getUUID().equals(w.book.tenant(site,i)))return mark.block(site);
                }
            }else for(int i=0;i<plan.beds.size();i++)
                if(seller.getUUID().equals(w.book.tenant(site,i)))return job(site,plan.beds.get(i));
            break;
        }
        return null;
    }
    static BlockPos job(Site site,Blueprint.Bed bed){
        return site.at(bed.jobX(),bed.floor()+1,bed.jobZ());
    }
    // A trader still needs the assigned workstation. Beds only govern housing.
    private static boolean workplace(Watch w,Site site,Blueprint.Bed home){
        var pos=job(site,home);
        return Watch.loaded(w.world,pos,0)?Landmarks.workstation(home,w.world.getBlockState(pos)):w.book.shops.known(JOB,pos);
    }
    private static boolean standReady(Watch w,BlockPos pos){
        return Watch.loaded(w.world,pos,0)?Watch.clear(w.world,pos):w.book.shops.known(STAND,pos);
    }
    // A 1.5.0 city could install its own public depot on the only
    // standing cell. Accept a free side of that same desk, never any
    // arbitrary obstruction, unregistered barrel or vanished workplace.
    static BlockPos servicePoint(Watch w,Site site,CityPlan.Point mark){
        var stand=mark.feet(site);
        if(standReady(w,stand))return stand;
        var chunk=w.world.getChunkSource().getChunkNow(stand.getX()>>4,stand.getZ()>>4);
        return chunk==null?null:depotSide(w,site,mark,chunk);
    }
    static BlockPos depotSide(Watch w,Site site,CityPlan.Point mark,net.minecraft.world.level.chunk.LevelChunk chunk){
        var stand=mark.feet(site);
        if(MarketLife.outdoor(mark)||!chunk.getBlockState(stand).is(Mint.GRANARY.get()))return null;
        var bay=Granary.at(w.frontier,stand);
        if(bay==null||bay.bay().site!=site.key())return null;
        var desk=mark.block(site);
        for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){
            var side=desk.relative(d);
            if(chunk.getPos().equals(new net.minecraft.world.level.ChunkPos(side))){
                if(Watch.clear(chunk,side))return side;
            }else if(Watch.loaded(w.world,side,0)&&Watch.clear(w.world,side))return side;
        }
        return null;
    }
    static ShopGuide.Entry describe(Watch w,Site site,CityPlan plan,CityPlan.Point mark,ServerPlayer viewer,boolean requested){
        var desk=mark.block(site);
        var safe=servicePoint(w,site,mark);
        var stand=safe!=null?safe:mark.feet(site);
        int i=plan.trader(mark);
        UUID tenant=w.book.tenant(site,i);
        var place=w.court.map.sites.get(site.key());
        var person=tenant==null?null:keeper(w,site.key(),tenant);
        ShopGuide.State state;
        if(place==null)state=ShopGuide.State.UNKNOWN;
        else if(WarAlarm.closed(w,site.key())||w.court.response.sealed(site.key()))state=ShopGuide.State.ALARM;
        else if(place.house()>0&&place.house()<8&&Watch.foes(w.world,place.house(),Crown.HOME)||
            w.court.law.grade(viewer.getUUID(),place.house(),site.key(),w.court.time())>=Justice.REFUSE)state=ShopGuide.State.RESTRICTED;
        else if(!Watch.loaded(w.world,desk,1))state=ShopGuide.State.UNKNOWN;
        else if(!intact(w,site,mark)||!workplace(w,site,plan.homes.get(i))||safe==null)state=ShopGuide.State.BLOCKED;
        else if(tenant==null)state=ShopGuide.State.VACANT;
        else if(person==null||person.isInvisibleTo(viewer)||!w.court.map.inSettlement(site.key(),person)||
            !requested&&person.distanceToSqr(viewer)>112*112)state=ShopGuide.State.UNKNOWN;
        else if(person.isSleeping())state=ShopGuide.State.RESTING;
        else if(person.isBaby()||person instanceof Human h&&h.guard()||!MarketLife.trading(w,mark,stand,person))
            state=ShopGuide.State.OFF_SHIFT;
        else if(w.court.response.frightened(person,place))state=ShopGuide.State.ALARM;
        else{
            state=desk.distToCenterSqr(person.position())<=25?ShopGuide.State.OPEN:ShopGuide.State.AWAY;
            int services=services(w,site,plan,mark,person);
            var counter=new Counter(site.key(),stall(mark),site.house(),place.house(),services,person,null,null,site.variant());
            return trading(w,viewer,counter,desk,stand,state);
        }
        return new ShopGuide.Entry(desk,stand,state,"",-1,null);
    }
    private static int services(Watch w,Site site,CityPlan plan,CityPlan.Point mark,LivingEntity owner){
        int capability=service(mark.profile());
        if(site.type()==0&&w.frontier!=null){
            var permits=w.frontier.sim.outworks;
            if(capability==FARM&&permits.finished(site.house(),1))capability|=WORKSHOP;
            if(capability==INN&&permits.finished(site.house(),2))capability|=EXCHANGE|BOOKS;
        }
        return capability|occupation(owner,plan.homes.get(plan.trader(mark)));
    }
    private static int category(Item item,MarketGoods.Product product){
        if(item.isEdible())return ShopGuide.Category.FOOD.bit();
        if(item instanceof TieredItem||item instanceof FishingRodItem||item instanceof ShearsItem||item instanceof BowItem)
            return ShopGuide.Category.TOOLS.bit();
        if(item instanceof BlockItem&&(product==null||product.group()==MarketGoods.Group.MASONRY||
            product.group()==MarketGoods.Group.TIMBER||product.slot()==Warehouse.WOOD||product.slot()==Warehouse.ROCK))
            return ShopGuide.Category.MATERIALS.bit();
        return 0;
    }
    // A published counter is not a licence to open a till. Only pre-existing
    // personal stock and an unspent retail lot can support a recommendation.
    static ShopGuide.Stock stock(Watch w,ServerPlayer viewer,Counter counter){
        var book=Commerce.existing(w.world);
        if(book==null||book.failed||!book.current(viewer)||counter==null||counter.merchant()==null||
            MarketSupply.blocked(w.court,counter.site()))return ShopGuide.Stock.UNKNOWN;
        var id=counter.merchant().getUUID();
        var shop=book.stock.traders.get(id);
        if(shop==null||shop.site!=counter.site()||shop.owner!=counter.owner()||shop.origin!=counter.origin()||
            !MarketSupply.licensed(w.court,id,shop)||MarketSupply.disputed(book,id,shop))return ShopGuide.Stock.UNKNOWN;
        var market=w.frontier==null?null:book.network.towns.get(shop.site);
        // Independent markets use the ordinary retail catalogue and never enrol in a crown's network.
        if(market==null?w.frontier!=null&&shop.owner<8&&shop.origin<8:
            market.owner!=shop.owner||market.origin!=shop.origin)return ShopGuide.Stock.UNKNOWN;
        var policy=policy(viewer,shop.owner);
        var file=w.court.law.peek(viewer.getUUID(),shop.owner);
        int standing=file==null?0:file.standing(w.court.time());
        long turn=book.observedTurn(w.world);
        int categories=0;boolean stocked=false;
        for(var bin:shop.goods.entrySet()){
            if(bin.getValue()<=0)continue;
            var product=market==null?null:MarketGoods.BY_ITEM.get(bin.getKey());
            if(product!=null&&!Delight.active(product))continue;
            var line=product==null?Goods.retail(shop.origin,bin.getKey()):Goods.get(shop.origin,product.id(true));
            if(line==null||line.kind()!=Goods.Kind.BUY||bin.getValue()<line.count()||
                !Goods.offered(line,counter.services()&shop.services,shop.site,shop.origin)||policy.permission(line)!=TradeStatus.OK||
                line.standing()>0&&line.standing()>standing)continue;
            var item=product==null?ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(line.item())):Delight.item(product);
            if(item==null||item==Items.AIR)continue;
            var shelf=book.stock.project(shop.site,counter.stall(),id,shop.origin,line,turn,false,0);
            if(book.held(shelf,counter.stall())||shelf.bin().left()<1||product!=null&&
                book.stock.allowance(shelf,counter.stall(),market.allowance(product,false),turn)<1)continue;
            stocked=true;categories|=category(item,product);
            if(categories==7)break;
        }
        var cargo=shop.crate;
        boolean incoming=cargo!=null&&cargo.buyer()==shop.owner&&!cargo.backhaul()&&cargo.units()>0&&cargo.remaining()>0&&
            cargo.waiting()==0&&(!MarketGoods.BY_ITEM.containsKey(cargo.item())||Delight.active(MarketGoods.BY_ITEM.get(cargo.item())));
        return new ShopGuide.Stock(stocked?ShopGuide.StockState.IN_STOCK:ShopGuide.StockState.OUT_OF_STOCK,categories,incoming);
    }
    private static ShopGuide.Entry trading(Watch w,ServerPlayer viewer,Counter c,BlockPos desk,BlockPos stand,ShopGuide.State state){
        var person=c.merchant();
        return new ShopGuide.Entry(desk,stand,state,person.getDisplayName().getString(96),person.getId(),
            person.blockPosition(),stock(w,viewer,c));
    }
    static ShopGuide.Entry describeLocal(Watch w,ServerPlayer viewer,int district,BlockPos desk,BlockPos stand,Counter c){
        var place=w.court.map.sites.get(district);
        var h=c==null?null:c.merchant();
        ShopGuide.State status;
        if(place==null||!Watch.loaded(w.world,desk,1))status=ShopGuide.State.UNKNOWN;
        else if(MarketSupply.blocked(w.court,district))status=ShopGuide.State.ALARM;
        else if(place.house()>0&&place.house()<8&&Watch.foes(w.world,place.house(),0)||
            w.court.law.grade(viewer.getUUID(),place.house(),district,w.court.time())>=Justice.REFUSE)status=ShopGuide.State.RESTRICTED;
        else if(c==null||!Watch.loaded(w.world,stand,1)||!Watch.clear(w.world,stand))status=ShopGuide.State.BLOCKED;
        else if(h==null)status=ShopGuide.State.VACANT;
        else if(!h.isAlive()||h.isInvisibleTo(viewer)||h.distanceToSqr(viewer)>112*112||
            !Watch.loaded(w.world,h.blockPosition(),0)||!inTown(w.court,c,desk))status=ShopGuide.State.UNKNOWN;
        else if(h.isSleeping())status=ShopGuide.State.RESTING;
        else if(h.isBaby()||h instanceof Human human&&(human.guard()||human.person==null||
            human.person.sentUntil>w.court.time()||human.person.dutyUntil>w.court.time()))status=ShopGuide.State.OFF_SHIFT;
        else if(w.court.response.frightened(h,place))status=ShopGuide.State.ALARM;
        else return trading(w,viewer,c,desk,stand,desk.distToCenterSqr(h.position())<=25?ShopGuide.State.OPEN:ShopGuide.State.AWAY);
        return new ShopGuide.Entry(desk,stand,status,"",-1,null);
    }
    private static boolean intact(Watch w,Site site,CityPlan.Point mark){
        var at=mark.block(site);
        return Watch.loaded(w.world,at,0)?counterBlock(Blueprint.forSite(site),mark,w.world.getBlockState(at)):
            w.book.shops.known(DESK,at);
    }
    static boolean inTown(Court court,Counter counter,BlockPos desk){
        var seller=counter.merchant();
        if(seller==null)return false;
        // A signed workshop can lie outside the town's 42-block legal
        // district. Only its own registered keeper gets this narrow exception.
        if(counter.site()!=0)return court.map.inSettlement(counter.site(),seller)||
            seller instanceof Human h&&h.person!=null&&h.person.current(h.ticket)&&
            h.person.site==counter.site()&&h.person.workplace>0&&h.person.station==desk.asLong()&&
            desk.distToCenterSqr(h.position())<=12*12;
        // A posted chart also works at an unbuilt seat with no legal jurisdiction.
        for(var seat:court.watch.chart.sites)if(seat.key()==0)return HomeCounter.inside(seat,seller.blockPosition());
        return false;
    }
    /** Trade follows the registered person. Public services still require
     * their actual facilities. A missing counter never disables a profession. */
    static Counter personal(Court court,LivingEntity seller){
        if(seller instanceof Human h&&h.freight!=0)return court.watch.caravans.counter(h);
        int key=court.map.residence(seller);
        if(key<0||WarAlarm.closed(court.watch,key)||seller.isBaby()||seller instanceof Villager v&&v.isTrading())return null;
        var w=court.watch;
        var place=court.map.sites.get(key);
        if(place==null&&key!=0)return null;
        var pos=assigned(w,key,seller);
        if(pos!=null&&key!=0){
            var shop=findResident(w,pos);
            if(shop!=null&&shop.site()==key&&shop.merchant()==seller)return shop;
        }
        // An outdoor stall can be closed, out of reach or not built yet.
        // Keep a valid household licence, including its workshop and seal.
        if(key>=Justice.FRONTIER&&w.frontier!=null){
            var town=w.frontier.sim.town(key-Justice.FRONTIER);
            if(town!=null&&town.layout==2&&town.surveyed&&!town.fallen()){
                var plan=Charter.plan(town);
                int slot=(ResidentIndex.slot(seller)-512)%8;
                if(slot>=0&&slot<plan.homes.size()&&plan.homes.get(slot).rank()<=town.made){
                    var home=plan.homes.get(slot).home();
                    var desk=local(w,town,Charter.base(town),home,slot,town.made>=6?WORKSHOP:0,true,null);
                    if(desk!=null&&desk.merchant()==seller)return desk;
                }
            }
        }
        int role=Scriptorium.trade(Scriptorium.profile(seller).getProfession());
        if(role==0)return null;
        if(seller instanceof Human h&&h.person!=null&&h.person.workplace>0&&w.frontier!=null){
            var works=w.frontier.buildings;
            var o=works.book.find(h.person.workplace);
            if(o!=null&&o.phase==Works.Phase.OPEN&&!o.tampered&&o.district(w.frontier.sim)==key&&o.plan().facility.asLong()==h.person.station
                    &&works.plots.usable(o))role|=o.kind==Works.Kind.SMITH?SMITH:o.kind==Works.Kind.MARKET?FARM:0;
        }
        int owner=place==null?HomeCounter.ruler(w):place.house(),origin=key==0?0:owner;
        if(key>0&&key<Justice.FRONTIER)for(var site:w.chart.sites)if(site.key()==key){origin=site.house();break;}
        if(key>=Justice.FRONTIER){
            var town=w.frontier==null?null:w.frontier.sim.town(key-Justice.FRONTIER);
            if(town==null||town.fallen()||court.stopped(town))return null;
            origin=w.frontier.sim.original(town.builder);
        }
        return new Counter(key,0,origin,owner,role,seller,null,null,0);
    }
    static Counter find(ServerPlayer p,BlockPos pos){
        return Watch.loaded(p.serverLevel(),pos,0)?findResident(p,pos):null;
    }
    static Counter findResident(ServerPlayer p,BlockPos pos){
        var court=Watch.court(p.level());
        if(court==null)return null;
        return findResident(court.watch,pos);
    }
    // The caller already knows the completed order. Re-scanning all
    // projects for every shop makes the public guide quadratic in orders.
    static Counter project(Watch watch,Works.Order o){
        var works=watch.frontier.buildings;
        if(o.phase!=Works.Phase.OPEN||o.tampered||o.kind!=Works.Kind.MARKET&&o.kind!=Works.Kind.SMITH||
            !works.plots.usable(o))return null;
        var m=watch.frontier.sim;
        int district=o.district(m);
        var place=watch.court.map.sites.get(district);
        if(place==null||place.house()!=0||works.plots.owner(o.draft())!=o.site)return null;
        var town=m.town(district-Justice.FRONTIER);
        int origin=town==null?district/3:m.original(town.builder);
        long station=o.plan().facility.asLong();
        for(var who:watch.book.people.at(district))if(who.workplace==o.id&&who.station==station&&
                watch.world.getEntity(who.id) instanceof Human h&&h.resident()&&!h.guard()&&h.isAlive()&&
                h.person==who&&who.current(h.ticket)){
            int duty=o.kind==Works.Kind.SMITH?SMITH:FARM;
            return new Counter(district,0,origin,place.house(),duty|Scriptorium.trade(h.getVillagerData().getProfession()),h,null,null,0);
        }
        return null;
    }
    static Counter findResident(Watch watch,BlockPos pos){
        if(watch.frontier!=null){
            for(var o:watch.frontier.buildings.book.orders)if(o.phase==Works.Phase.OPEN&&!o.tampered&&
                (o.kind==Works.Kind.MARKET||o.kind==Works.Kind.SMITH)&&o.plan().facility.equals(pos))
                return project(watch,o);
        }
        var site=watch.chart.atChunk(pos.getX()>>4,pos.getZ()>>4);
        if(site!=null)return fixed(watch,site,pos);
        if(watch.frontier!=null)for(var t:watch.frontier.sim.towns){
            if(!t.surveyed||t.made<2||t.fallen()||Math.abs(t.x-pos.getX())>30||Math.abs(t.z-pos.getZ())>30)continue;
            return township(watch,t,pos);
        }
        // The meeting point has no blueprint and never enters the chunk index.
        for(var seat:watch.chart.sites)if(seat.key()==0)return HomeCounter.find(watch,seat,pos);
        return null;
    }
    private static int occupation(LivingEntity seller,Blueprint.Bed home){
        return seller==null?Goods.profession(home.job()):Scriptorium.trade(Scriptorium.profile(seller).getProfession());
    }
    static Counter fixed(Watch w,Site site,BlockPos pos){
        var district=w.court.map.sites.get(site.key());
        int ruler=district==null?site.house():district.house();
        var plan=Blueprint.forSite(site);
        if(plan.city==null){
            // Keep the original stall and stock key in pre-district worlds.
            for(int i=0;i<plan.beds.size();i++){
                var bed=plan.beds.get(i);
                if(!job(site,bed).equals(pos))continue;
                if(!workplace(w,site,bed))return null;
                var member=keeper(w,site.key(),w.book.tenant(site,i));
                int services=occupation(member,bed);
                // Older capitals have no shop markers. Preserve public orders and local specialities.
                if(site.house()<8&&site.type()==0){
                    services|=switch(bed.job()){
                        case "cartographer","scribe","librarian"->GUILD|BOOKS;
                        case "cleric"->JEWEL;
                        case "toolsmith","armorer","weaponsmith"->WORKSHOP|SMITH;
                        case "farmer","fisherman","butcher"->FARM;
                        default->0;
                    };
                }
                if(site.house()==Crown.MARKET&&bed.job().equals("fisherman"))services|=FARM;
                if(site.house()==Crown.MARKET&&bed.job().equals("cartographer"))services|=JEWEL;
                if(services==0)return null;
                return new Counter(site.key(),i,site.house(),ruler,services,member,null,null,0);
            }
            return null;
        }
        for(var mark:plan.city.shops){
            if(!mark.block(site).equals(pos)||mark.phase()!=0)continue;
            if(!intact(w,site,mark))return null;
            var stand=servicePoint(w,site,mark);
            var owner=stand!=null?staff(w,site,plan.city,mark):null;
            if(owner!=null&&!MarketLife.trading(w,mark,stand,owner))owner=null;
            var guest=plan.city.first("guest");var pad=plan.city.first("paddock");
            int capability=services(w,site,plan.city,mark,owner);
            return new Counter(site.key(),stall(mark),site.house(),ruler,capability,owner,
                guest==null?null:guest.block(site),pad==null?null:pad.feet(site),site.variant());
        }
        return null;
    }

    private static int stall(CityPlan.Point mark){return (mark.district()+"/"+mark.id()).hashCode()&0x7fffffff;}
    private static LivingEntity keeper(Watch w,int site,UUID id){
        // A military shift suspends retail without vacating the household.
        // Use the same current licence as an encounter with the proprietor.
        return id!=null&&w.world.getEntity(id) instanceof LivingEntity trader&&trader.isAlive()&&
            !(trader instanceof Villager v&&v.isTrading())&&
            w.court.map.residence(trader)==site?trader:null;
    }
    // Replacing the desk returns the click to vanilla. A blocked approach or
    // absent keeper only closes a desk that is still present.
    static boolean counterBlock(Blueprint plan,CityPlan.Point point,BlockState state){
        var at=point.at();
        var column=plan.column(at.getX(),at.getZ());
        if(column==null)return false;
        for(int i=0;i<column.heights.length;i++)if(column.heights[i]==at.getY())
            return state.is(plan.palette[column.states[i]].getBlock());
        return false;
    }
    private static LivingEntity staff(Watch w,Site site,CityPlan plan,CityPlan.Point mark){
        int i=plan.trader(mark);
        if(i<0||!workplace(w,site,plan.homes.get(i)))return null;
        return keeper(w,site.key(),w.book.tenant(site,i));
    }

    /** Use the roster, including while the inn itself is unloaded. */
    static BlockPos nightDesk(Watch w,Human h){
        if(h.person==null||h.person.site<3||h.person.site>=Justice.FRONTIER)return null;
        for(var site:w.chart.sites)if(site.key()==h.person.site&&site.districts()){
            var plan=CityPlan.of(site);
            for(var mark:plan.shops)if(mark.phase()==0&&!MarketLife.outdoor(mark)&&mark.profile().equals("inn")){
                int i=plan.trader(mark);
                if(i>=0&&h.getUUID().equals(w.book.tenant(site,i)))return plan.lots.get(i).feet(site);
            }
            break;
        }
        return null;
    }
    // Only old, unconverted residents still follow the vanilla schedule.
    static void duty(Watch w,Site site){
        var plan=CityPlan.of(site);
        for(var mark:plan.shops){
            if(mark.phase()!=0)continue;
            BlockPos desk=mark.block(site);
            if(!w.nearby(desk,60)||!Watch.loaded(w.world,desk,1))continue;
            var seller=staff(w,site,plan,mark);
            if(seller instanceof Villager v)attend(w,site.key(),desk,plan.lots.get(plan.trader(mark)).feet(site),v,mark.profile().equals("inn"));
        }
    }
    private static void attend(Watch w,int key,BlockPos desk,BlockPos target,Villager seller,boolean inn){
        if(seller.isBaby()||w.court.response.unsafe(desk)||w.court.response.sealed(key)||WarAlarm.closed(w,key))return;
        var brain=seller.getBrain();
        if(inn&&brain.getSchedule()!=NIGHT){
            brain.setSchedule(NIGHT);
            brain.updateActivityFromSchedule(w.world.getDayTime(),w.world.getGameTime());
        }
        if(seller.isSleeping()||brain.isActive(Activity.REST)||brain.isActive(Activity.PANIC)||brain.isActive(Activity.RAID))return;
        double d=desk.distToCenterSqr(seller.position());
        if(d>9*9&&d<52*52&&Watch.loaded(w.world,target,2))
            brain.setMemory(MemoryModuleType.WALK_TARGET,new WalkTarget(target,.6f,1));
    }
    /** Only the assigned resident can open a completed stall. Its original
     * household's standing point is reachable from both the job and the shop. */
    static void duty(Watch w,Expanse.Town t,Site site,Charter plan){
        for(var shop:plan.shops){
            var point=shop.point();var desk=point.block(site);
            if(point.phase()>t.made||!w.nearby(desk,60)||!Watch.loaded(w.world,desk,1))continue;
            var counter=townStall(w,t,site,plan,shop,desk);
            if(counter==null||!(counter.merchant() instanceof Villager seller))continue;
            var home=plan.homes.get(shop.slot()).home();
            var target=site.at(home.x(),home.floor()+1,home.z());
            if(!Watch.loaded(w.world,target,2)||!Watch.clear(w.world,target)||
               w.court.response.unsafe(target)||w.court.response.unsafe(seller.blockPosition()))continue;
            if(seller.getBrain().isActive(Activity.WORK)&&!seller.blockPosition().equals(target))
                attend(w,counter.site(),desk,target,seller,false);
        }
    }
    private static Counter townStall(Watch w,Expanse.Town t,Site site,Charter plan,Charter.Shop shop,BlockPos pos){
        boolean intact=Watch.loaded(w.world,pos,0)?
            w.world.getBlockState(pos).is(shop.state().getBlock()):w.book.shops.known(DESK,pos);
        if(!intact)return null;
        var point=shop.point();var stand=point.feet(site);
        boolean ready=standReady(w,stand);
        int services=service(point.profile())|(t.made>=6?WORKSHOP:0);
        return local(w,t,site,plan.homes.get(shop.slot()).home(),shop.slot(),services,ready,point);
    }
    private static Counter township(Watch w,Expanse.Town t,BlockPos pos){
        var site=Charter.base(t);var plan=Charter.plan(t);
        var shop=plan.shop(site,pos,t.made);
        if(shop!=null)return townStall(w,t,site,plan,shop,pos);
        for(int i=0;i<plan.homes.size();i++){
            var entry=plan.homes.get(i);var b=entry.home();
            if(entry.rank()>t.made||!job(site,b).equals(pos))continue;
            if(!workplace(w,site,b))return null;
            int services=t.made>=6?WORKSHOP:0;
            return local(w,t,site,b,i,services,true,null);
        }
        return null;
    }
    /** A household desk and a public stall run by the same keeper draw on the same stock. */
    private static Counter local(Watch w,Expanse.Town t,Site site,Blueprint.Bed home,int slot,int services,boolean ready,CityPlan.Point stall){
        LivingEntity keeper=ready&&workplace(w,site,home)&&!w.court.stopped(t)?
                keeper(w,Justice.FRONTIER+t.id,w.book.household(t.id,slot)):null;
        if(stall!=null&&!MarketLife.trading(w,stall,stall.feet(site),keeper))keeper=null;
        if(keeper!=null&&t.layout!=0){
            var job=keeper.getBrain().getMemory(MemoryModuleType.JOB_SITE).orElse(null);
            if(job==null||job.dimension()!=w.world.dimension()||
                !job.pos().equals(site.at(home.jobX(),home.floor()+1,home.jobZ())))keeper=null;
        }
        services|=occupation(keeper,home);
        if(services==0)return null;
        return new Counter(Justice.FRONTIER+t.id,slot,w.frontier.sim.original(t.builder),t.occupier,services,keeper,null,null,t.seal);
    }

    static Policy policy(ServerPlayer player,int owner){
        var front=Watch.border(player.serverLevel());
        // Local Orange counters and the three independent houses keep their
        // existing commercial arrangements irrespective of foreign treaties.
        if(front==null||owner<=0||owner>=8)return new Policy(0,true,true,false,0);
        var m=front.sim;
        var relation=m.relation(Crown.HOME,owner);
        return new Policy(relation==Diplomacy.Relation.TRUCE?Diplomacy.TRUCE_DUTY*100:0,m.permitted(Crown.HOME,owner,true),
            m.official(Crown.HOME,owner),relation==Diplomacy.Relation.TRADE,m.revision(Crown.HOME,owner));
    }
}
