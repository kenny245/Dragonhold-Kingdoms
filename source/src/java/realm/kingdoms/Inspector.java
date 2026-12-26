package realm.kingdoms;

import java.util.*;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;
import static com.mojang.brigadier.arguments.StringArgumentType.*;
import static net.minecraft.commands.Commands.*;
import static realm.kingdoms.Warehouse.*;

/** Private server diagnostics. A query may read the current records, never
 * register a resident, open a shop, take a ticket or wake a distant chunk. */
final class Inspector {
    static final boolean ENABLED=Boolean.getBoolean("dragonkingdoms.inspect");

    static void bind(){
        var bus=MinecraftForge.EVENT_BUS;
        bus.addListener((RegisterCommandsEvent e)->register(e.getDispatcher()));
        bus.addListener((ServerStoppedEvent e)->Observation.clear());
        Observation.bind(bus);
    }
    static void register(CommandDispatcher<CommandSourceStack> dispatcher){
        var root=literal("dragonhold").requires(s->ENABLED&&s.hasPermission(2));
        var people=literal("person");
        for(String op:List.of("inspect","why","trace"))
            people.then(literal(op).then(argument("who",word()).executes(q->answer(q,op))));
        root.then(people);
        root.then(literal("interaction").then(literal("why").then(argument("who",word()).executes(q->answer(q,"interaction")))));
        root.then(literal("field").then(literal("inspect").then(argument("at",BlockPosArgument.blockPos()).executes(q->answer(q,"field")))));
        root.then(literal("stock")
            .then(literal("trace").then(argument("at",BlockPosArgument.blockPos()).executes(q->answer(q,"stock"))))
            .then(literal("ticket").then(argument("id",com.mojang.brigadier.arguments.LongArgumentType.longArg(1)).executes(q->answer(q,"ticket")))));
        root.then(literal("town").then(literal("audit").then(argument("id",integer(0,Justice.LAST_SITE)).executes(q->answer(q,"town")))));
        root.then(literal("build").then(literal("inspect").then(argument("id",integer(1)).executes(q->answer(q,"build")))));
        root.then(literal("order").then(literal("trace").then(argument("id",integer(0)).executes(q->answer(q,"order")))));
        root.then(literal("campaign").then(literal("audit").then(argument("id",integer(1)).executes(q->answer(q,"campaign")))));
        root.then(literal("treasury").then(literal("explain").executes(q->answer(q,"current"))
            .then(argument("from",integer(0)).then(argument("to",integer(0)).executes(q->answer(q,"range"))))));
        root.then(literal("simulation").then(literal("profile").executes(q->answer(q,"profile"))
            .then(literal("start").executes(q->answer(q,"start")))));
        root.then(literal("migration").then(literal("report").executes(q->answer(q,"migration"))));
        dispatcher.register(root);
    }

    private final Watch w;
    private final Frontier f;
    private final long now;
    private final StringBuilder out=new StringBuilder();
    private Inspector(Watch w){
        this.w=w;f=w.frontier;now=w.world.getGameTime();
        line("DK "+(f==null?"session-"+Integer.toHexString(System.identityHashCode(w.world)):ref(f.ledger.workforce))+" tick="+now+
            (f==null?" frontier="+w.opening:" turn="+f.sim.turn));
    }
    private void line(String row){out.append(row).append('\n');}
    private static int answer(CommandContext<CommandSourceStack> q,String op){
        var source=q.getSource();
        var world=source.getLevel();
        var w=Watch.running(world);
        if(w==null){
            source.sendFailure(Component.literal("No active Dragonhold watch here. Use the overworld."));
            return 0;
        }
        int loaded=world.getChunkSource().getLoadedChunksCount();
        var report=new Inspector(w);
        report.read(q,op);
        report.line("loaded chunk delta="+(world.getChunkSource().getLoadedChunksCount()-loaded));
        source.sendSuccess(()->Component.literal(report.out.toString().stripTrailing()),false);
        return 1;
    }
    private void read(CommandContext<CommandSourceStack> q,String op){
        if(op.equals("migration")||w.court==null){migration();return;}
        switch(op){
            case "inspect","trace","why","interaction"->person(getString(q,"who"),op);
            case "town"->town(getInteger(q,"id"));
            case "start","profile"->line(Observation.profile(w,op.equals("start")));
            default->{
                if(f==null){line("No frontier ledger. Use /dragonhold migration report");return;}
                switch(op){
                    case "field","stock"->{
                        // getLoadedBlockPos is deliberately not used.
                        var pos=q.getArgument("at",Coordinates.class).getBlockPos(q.getSource());
                        if(worldBounds(pos)){
                            if(op.equals("field"))field(pos);else stock(pos);
                        }else line("Outside the overworld.");
                    }
                    case "ticket"->ticket(q.getArgument("id",Long.class));
                    case "build"->build(getInteger(q,"id"));
                    case "campaign"->campaign(getInteger(q,"id"));
                    case "order"->order(getInteger(q,"id"));
                    case "current"->line(Observation.funds(w,Math.max(0,f.sim.turn-1),f.sim.turn));
                    case "range"->line(Observation.funds(w,getInteger(q,"from"),getInteger(q,"to")));
                }
            }
        }
    }
    private boolean worldBounds(BlockPos p){
        return Math.abs((long)p.getX())<30000000&&Math.abs((long)p.getZ())<30000000&&!w.world.isOutsideBuildHeight(p);
    }
    static String ref(UUID id){return id==null?"-":id.toString().substring(0,8);}
    static String point(long pos){return pos==0?"-":BlockPos.of(pos).toShortString();}
    private void person(String who,String op){
        UUID id;
        try{
            if(who.length()==36)id=UUID.fromString(who);
            else if(w.world.getEntity(Integer.parseInt(who)) instanceof Human actor)id=actor.getUUID();
            else{line("No loaded human with that entity number. Use the historic UUID for an absent person.");return;}
        }catch(IllegalArgumentException invalid){line("Expected a living entity number or a canonical UUID.");return;}
        var p=w.book.people.get(id);
        if(p==null){line("No confirmed person for "+id);return;}
        var h=w.world.getEntity(id) instanceof Human living&&p==living.person&&p.current(living.ticket)?living:null;
        int count=0;
        for(var entity:w.world.getAllEntities())if(id.equals(entity.getUUID())&&entity instanceof Human)count++;
        var name=p.name.replaceAll("[\\p{Cntrl}§]"," ").strip();
        line(id+" "+name.substring(0,Math.min(64,name.length()))+" source="+p.source+" site="+p.site+" epoch="+p.epoch+" bodies="+count);
        line("owner="+(!p.living()?"dead@"+p.died:h!=null?"entity#"+h.getId():p.present?"handoff unresolved":"register")+
            " last="+p.last+" pos="+(h==null?point(p.position):h.blockPosition().toShortString())+
            " home="+point(p.home)+" station="+point(p.station)+" job="+p.workplace+" skill="+p.skill);
        if(h!=null)line("role="+(h.guard()?Human.RANK[h.duty()]+" post="+h.slot+" "+h.order.job:
            h.crew()?h.crewTitle()+" mission="+h.project:h.isBaby()?"child":h.getVillagerData().getProfession())+
            " watchUntil="+p.dutyUntil+" workUntil="+p.sentUntil);
        if(f!=null){
            var job=f.ledger.harvest.carriers.get(id);
            if(job!=null)line(waybill(id,job));
            for(var o:f.buildings.book.orders)if(o.crew.contains(id))line("building #"+o.id+" "+o.phase+" "+o.why);
        }
        if(!op.equals("inspect")){
            if(!p.living())line("Death is final. Last event numbers only.");
            else line(Observation.person(w,p,h,op));
            var events=p.memory.recent;
            for(int i=Math.max(0,events.size()-4);i<events.size();i++){
                var e=events.get(i);
                line("event #"+e.id+" @"+e.at+" "+e.kind+" "+(e.firsthand?"direct":"indirect"));
            }
        }
    }
    private void town(int site){
        int living=0,absent=0,deaths=0,unbound=0,away=0,abstractCrew=0,children=0,outside=0;
        var examples=new ArrayList<Integer>();
        for(var p:w.book.people.records()){
            if(p.site!=site)continue;
            if(!p.living()){deaths++;continue;}
            living++;
            if(p.source.startsWith("outfarm/"))abstractCrew++;
            if(!p.present)absent++;
            else if(!(w.world.getEntity(p.id) instanceof Human h)||h.person!=p||!p.current(h.ticket))unbound++;
            else if(!w.court.map.inSettlement(site,h))outside++;
            else if(examples.size()<5)examples.add(h.getId());
            if(p.adult>now)children++;
            if(p.sentUntil>now||p.dutyUntil>now)away++;
        }
        var place=w.court.map.sites.get(site);
        var t=f==null||site<=Justice.FRONTIER?null:f.sim.town(site-Justice.FRONTIER);
        line("site="+site+" house="+(place==null?"?":place.house())+" living="+living+" =local "+(living-absent-unbound-outside)+" +outside "+outside+
            " +absent "+absent+" +unresolved "+unbound+" dead="+deaths+" unverified slots="+w.book.unverifiedAt(site));
        if(site==0&&w.marked)line("Starter identities without a confirmed record="+
            w.court.map.royals.stream().filter(id->w.book.people.get(id)==null).count()+" (not confirmed deaths)");
        line("Subsets children="+children+" seconded="+away+" leased farm="+abstractCrew+" sample entity IDs="+examples);
        if(t!=null)line("Strategic residents="+t.residents+" households="+t.households+
            " migrants="+Arrays.stream(t.migrantIds).filter(Objects::nonNull).count()+" garrison="+t.garrison+", never add these rolls.");
        else if(f!=null&&place!=null&&place.house()>=0&&place.house()<8&&site==f.sim.capital(place.house()))
            line("Strategic population="+f.sim.realms[place.house()].home+" (separate household model)");
        if(f!=null&&(t!=null||site==0)){
            int posts=0,out=0;
            for(var g:f.sim.army.roll.values())if(g.town()==(t==null?0:t.id)){posts++;if(g.detached())out++;}
            line("Crown posts="+posts+" assigned="+out+" (service roster)");
        }
    }
    private void field(BlockPos at){
        var book=f.ledger.harvest;
        var b=book.fields.get(at);
        boolean loaded=Watch.loaded(w.world,at,1);
        line("field="+at.toShortString()+" loaded="+loaded+" protected="+f.ledger.claims.protectedAt(at));
        var saved=book.land.pages.get(Long.toString(ChunkPos.asLong(at.getX()>>4,at.getZ()>>4)));
        if(saved!=null&&saved.y==at.getY()){
            int n=Arrays.binarySearch(saved.squares,(at.getX()&15)|((at.getZ()&15)<<4));
            if(n>=0)line("saved column: "+LABEL[saved.crop[n]]+" age="+saved.age[n]+" season="+saved.season[n]+
                " source="+saved.before[n]+" last="+saved.since+" live="+saved.live);
        }
        if(b==null){line("No current local registration.");return;}
        boolean ready=loaded&&book.fields.available(f,b);
        line("site="+b.site+" crop="+LABEL[b.crop]+" ready="+(loaded?ready:"unknown")+
            " lastSurveyRipe="+b.ripe+" claimedBy="+ref(b.assigned)+" claimUntil="+b.until+" retry="+b.retry);
        if(!loaded)line("Unloaded local plot. Check the saved generation, not a forced block read.");
        else if(w.court.response.unsafe(at))line("An active danger report affects this location.");
        else if(b.retry>now)line("Blocked for another "+(b.retry-now)+" ticks");
        else if(b.assigned!=null&&b.until>now)line("Reserved by "+ref(b.assigned)+" for "+(b.until-now)+" more ticks");
        else if(!ready)line("No matching mature crop or usable finite material at the last check.");
        else if(b.ripe<0)line("Awaiting a local field survey.");
        else line("No active claim. Check the worker, route, job or permission.");
        if(book.empty.containsKey(at.toShortString()))line("Replant due. Seed type="+LABEL[Fields.seed(b.crop)]);
        if(b.assigned!=null){
            var load=book.carriers.get(b.assigned);
            if(load!=null)line(waybill(b.assigned,load));
        }
    }
    static String waybill(UUID who,Harvest.Load l){
        return "#"+l.ticket+" carrier="+who+" site="+l.site+" owner="+l.house+
            " cargo="+goods(l.goods)+" step="+switch(l.step){
                case Harvest.UNLOAD->"deliver";case Harvest.TAKE->"collect";case Harvest.BAKE->"bake";case Harvest.SOW->"sow";default->"gather";
            }+" from="+point(l.source)+" station="+point(l.station)+" next="+point(l.target)+" last="+l.at+
            " work="+l.work+" lastProgress="+l.lastProgress+" retry="+l.blocked;
    }
    static String goods(int[] values){
        var text=new StringJoiner(" ");
        for(int id:BAYS)if(values[id]>0)text.add(LABEL[id]+"×"+values[id]);
        return text.length()==0?"empty":text.toString();
    }
    private void ticket(long id){
        var book=f.ledger.harvest;
        for(var row:book.carriers.entrySet())if(row.getValue().ticket==id){
            line(waybill(row.getKey(),row.getValue()));return;
        }
        for(var row:book.stalls)if(row.id==id){
            line("bakery #"+id+" owner="+row.house+" site="+row.site+" keeper="+ref(row.keeper)+
                " units="+row.units+" sourceDurable="+(row.id<=book.durable));return;
        }
        line("Not in transit. Compare the receiving store's retained receipts.");
    }
    private void stock(BlockPos at){
        long held=f.deposits.heldReceipt(at);
        if(held!=0){
            line("Sealed bay="+at.toShortString()+" receipt #"+held+" in dragonkingdoms_depot.dat");
            var stores=new ArrayList<Expanse.Stores>(Arrays.asList(f.sim.realms));
            for(var town:f.sim.towns)stores.add(town.local);
            for(var store:stores){
                var b=store.warehouse.find(at.asLong());
                if(b!=null&&b.custody!=null)line("site="+b.site+" retained="+goods(b.custody)+" available=0");
            }
            return;
        }
        var a=Granary.at(f,at);
        if(a==null){line("No registered intact store at "+at.toShortString());return;}
        var owner=a.owner();var onHand=new int[GOODS];var free=new int[GOODS];
        for(int i:BAYS){onHand[i]=a.count(i);free[i]=a.store().available(owner,a.bay(),i);}
        line("bay="+at.toShortString()+" site="+a.bay().site+" owner="+a.house()+" loaded="+Watch.loaded(w.world,at,0)+
            " balance="+goods(onHand)+" free="+goods(free));
        line("Bound orders="+owner.claimsAt(at.asLong())+" held here food/wood/stone="+owner.bound(at.asLong(),BREAD)+"/"+
            owner.bound(at.asLong(),WOOD)+"/"+owner.bound(at.asLong(),ROCK)+" revision="+owner.revision()+" last depot slip="+f.ledger.transferred);
        int cargo=0;
        for(var row:f.ledger.harvest.carriers.entrySet()){
            var job=row.getValue();
            if(at.asLong()==job.source||at.asLong()==job.target){
                if(cargo++<4)line(waybill(row.getKey(),job));
            }
        }
        if(cargo>4)line("Other consignments="+(cargo-4));
        var recent=owner.history().stream().filter(s->s.contains(at.toShortString())).toList();
        for(int i=Math.max(0,recent.size()-4);i<recent.size();i++)line(recent.get(i));
    }
    private void build(int id){
        var o=f.buildings.book.find(id);
        if(o==null){line("No retained order #"+id);return;}
        var at=o.draft().anchor();
        line("#"+id+" "+o.kind+" blueprint="+o.edition+" revision="+o.revision+" site="+o.site+" at="+at.toShortString()+
            " ruler="+ref(o.signer)+" currentSeal="+(o.seal==Parley.seal(w.court,o.site))+" currentRuler="+o.signer.equals(w.court.book.ruler));
        line(o.phase+" paused="+o.paused+" why="+o.why+" obstacle="+point(o.block)+" tampered="+o.tampered+
            " crew="+o.crew.size()+"/"+o.hands+" from="+point(o.from)+" remaining wood/stone="+o.wood+"/"+o.stone);
        if(!o.kind.town()){
            var plan=o.draft().plan();
            line("cursor="+o.cursor+"/"+plan.parts.size()+" lastBlock="+(o.cursor==0?"-":plan.parts.get(o.cursor-1).pos().toShortString())+
                " lastReview="+o.at+" cleared="+(o.phase!=Works.Phase.OPEN?"not commissioned":
                    !Watch.loaded(w.world,plan.entry,10)?"unloaded":f.buildings.plots.usable(o)));
            var store=f.sim.realms[0];
            line("Reserve "+o.ticket()+" "+store.reservation(o.ticket())+" free wood/stone="+store.wood+"/"+store.stone);
        }
    }
    private void order(int post){
        var army=f.sim.army;
        var g=army.roll.get(post);
        if(g==null){line("No current crown guard at post "+post);return;}
        line("post="+post+" revision="+army.revision+" soldier="+g.person+" group="+g.group+" state="+g.state+
            " mission="+g.mission+" lastReceipt="+g.receipt+" retriesAfter="+g.retry+" trained="+g.training+" health="+g.health);
        if(g.refusal!=null)line("Last refusal="+g.refusal.task+" "+g.refusal.reason+" @"+g.refusal.time+" resolve="+g.refusal.resolve);
        var cmd=g.order;
        if(cmd==null){line("No active field order.");return;}
        line("#"+cmd.number+" issuer="+ref(cmd.issuer)+" task="+cmd.task+" issued="+cmd.issued+" to="+cmd.x+" "+cmd.y+" "+cmd.z);
        int count=0;
        for(var other:army.roll.values())if(other.order!=null&&other.order.number==cmd.number&&count++<12)
            line(ref(other.person)+" "+other.state+" last="+other.seen+" stalls="+other.stalls);
        if(count>12)line("Other recipients="+(count-12));
    }
    private void campaign(int id){
        var m=f.sim;
        var e=m.army.mission(id);
        if(e==null)for(var old:m.army.reports)if(old.id==id){e=old;break;}
        if(e==null){line("No retained expedition #"+id);return;}
        line("#"+id+" "+e.duty+" "+e.stage+" authority="+(e.personal?"personal":"delegated")+" leader="+ref(e.members.get(e.leader).person)+
            " signal="+e.order+" sent/due="+e.sent+"/"+e.due+" blocked="+e.blocked+" result="+e.result);
        line("time "+e.turn+".."+e.last+" close="+e.finished+" observed="+e.observed+
            " rations "+e.initial+"+"+e.received+" = held "+e.held+" +spent "+e.spent+" +delivered "+e.handed+
            " +lost "+e.lost+" +returned "+e.returned+" +aboard "+e.supply());
        int other=e.counter()?e.house:e.goal.owner;
        if(other>0&&other<8){
            var pair=m.diplomacy.pair(0,other);
            line("Orange vs "+other+" currentRelation="+m.relation(0,other)+" declared="+m.diplomacy.declared(other)+
                " since="+pair.since+" expiry="+pair.until+" battle="+e.battle+" live="+(m.battle(e.battle)!=null));
        }
        for(var row:e.members)line(ref(row.person)+" post="+row.post+" "+row.fate+" hp="+row.health+" confirmed="+row.confirmed);
    }
    private void migration(){
        line("opening="+w.opening+" blocked="+(w.unavailable.isEmpty()?"none":w.unavailable));
        if(w.book!=null)line("people v"+w.book.people.edition+" records="+w.book.people.count()+" unresolved="+w.book.unknown()+
            " legacyScanPending="+w.book.index.checking()+" incomplete="+w.book.unverified);
        if(w.book!=null&&w.book.unknown()){
            int n=0;
            for(int site=3;site<=Justice.FRONTIER+(f==null?0:f.sim.towns.size())&&n<6;site++){
                int unresolved=w.book.unverifiedAt(site);
                if(unresolved>0){line("Missing identity evidence at site "+site+" slots="+unresolved);n++;}
            }
        }
        if(f!=null)line("frontier v"+f.sim.edition+" production v"+f.ledger.harvest.edition+" pendingDepotChecks="+
            f.deposits.outstanding()+" hasDispute="+f.deposits.blocked());
        var trade=Commerce.existing(w.world);
        if(trade!=null)line("market v"+TradeBook.EDITION+" failed="+trade.failed+" prepared="+(trade.prepared!=null)+
            " pending="+trade.pending.size()+" frozen="+trade.frozen.size()+" disputed="+trade.disputed.size());
        line("For a conflict stop the server, preserve this whole world and audit an offline copy with tools/citizens.py. Restore matching files together.");
    }
}
