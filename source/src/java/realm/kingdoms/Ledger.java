package realm.kingdoms;

import com.google.gson.JsonElement;
import static realm.kingdoms.BookIO.JSON;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Separate from the original village census, so the 1.0 identity and POI table never needs migration. */
final class Ledger extends SavedData {
    static final String KEY="dragonkingdoms_frontier";
    // Only invalid cursor tokens need a lossless side record. Never serialize
    // the in-memory stop sentinel over what the player actually loaded.
    private final Map<Integer,JsonElement> rawCursors=new HashMap<>();
    private String original="";
    final BitSet wild=new BitSet(512*512);
    final BitSet occupied=new BitSet(128*128);
    final LandPages pages=new LandPages();
    final Claims claims=new Claims(this);
    Works.Register construction=new Works.Register();
    Expanse sim=new Expanse();
    Harvest harvest=new Harvest();
    UUID workforce=UUID.randomUUID();
    long transferred;
    // On disk loads, replay pre-upgrade player receipts against their original
    // addresses before exposing a new jurisdiction. Never save an interim view.
    int oldDepots;
    transient boolean journalUnavailable;
    private transient int sourceEdition=Expanse.EDITION;
    // Signed high-water marks per district. Only a read-back acknowledgement
    // may release the escrow in the separately committed market archive.
    final Map<Integer,Integer> improved=new TreeMap<>();
    final CompoundTag workReceipts=new CompoundTag();
    // Session-only. Each completed batch is checked against loaded chunks
    // once per restart, never rescanned for every nearby player.
    final Map<Integer,Integer> checkedWorks=new HashMap<>();
    UUID exchange;
    final Map<Integer,Long> applied=new TreeMap<>(),confirmed=new TreeMap<>();
    private long[] acknowledgements(){
        long[] pairs=new long[applied.size()*2];
        int i=0;
        for(var e:applied.entrySet()){pairs[i++]=e.getKey();pairs[i++]=e.getValue();}
        return pairs;
    }
    private void readReceipts(CompoundTag n){
        if(!n.contains("Exchange")&&!n.contains("MarketReceipts"))return;
        if(!n.hasUUID("Exchange")||!n.contains("MarketReceipts",Tag.TAG_LONG_ARRAY))
            throw new IllegalStateException("Missing market receipts");
        exchange=n.getUUID("Exchange");
        var pairs=n.getLongArray("MarketReceipts");
        if(pairs.length%2!=0||pairs.length>16384)throw new IllegalStateException("Broken market receipts");
        for(int i=0;i<pairs.length;i+=2){
            int site=Math.toIntExact(pairs[i]);long id=pairs[i+1];
            if(site<0||site>Justice.LAST_SITE||id==0||id==Long.MIN_VALUE||applied.put(site,id)!=null)
                throw new IllegalStateException("Bad market receipt");
        }
        confirmed.putAll(applied);
    }
    final Set<Long> depotHolds=new HashSet<>();
    Terrain terrain; // Optional generator journal lives outside P3 history.
    static Ledger get(ServerLevel w){
        Ledger result=BookIO.open(w,KEY,tag->{
            Ledger ledger=read(tag,Site.chart(w).sites,true);
            if(ledger.terrain!=null&&ledger.terrain.seed!=w.getSeed())throw new IllegalStateException("Mismatched terrain seed");
            if(ledger.sourceEdition<Expanse.EDITION)BookIO.retain(BookIO.directory(w).resolve(KEY+".dat"),"");
            if(ledger.sim.towns.stream().anyMatch(Expanse.Town::invalidWork)){
                ledger.original=BookIO.retain(BookIO.directory(w).resolve(KEY+".dat"),tag.getString("CursorOriginal"));
            }
            return ledger;
        },Ledger::new);
        if(result!=null){
            if(!Accession.seed(w,result))return null;
            var hubs=Site.chart(w).sites.stream().map(s->new Survey.Hub(s.house(),s.x(),s.z(),s.envelope(),s.type())).toList();
            if(Outfarm.appoint(result.sim,result.workforce,hubs))result.setDirty();
        }
        return result;
    }
    /** Required before Gson constructs a fresh object with default values.
     * New records with a missing list must not look like an older book. */
    private static void government(com.google.gson.JsonObject raw){
        var office=BookIO.object(raw.get("diplomacy"),"version","next","pairs");
        var pairs=office.getAsJsonArray("pairs");
        if(pairs.size()!=Diplomacy.COUNT)throw new IllegalStateException("Missing agreements");
        for(var pair:pairs){
            var p=BookIO.object(pair,"low","high","revision","since","until","credit",
                "clashes","last","relation","retry","reason");
            if(p.getAsJsonArray("retry").size()!=4)throw new IllegalStateException("Invalid diplomatic terms");
            if(p.has("pending"))BookIO.object(p.get("pending"),
                "id","from","to","author","recipient","revision","offered","expires","action","motive");
        }
        var books=BookIO.object(raw,"annals").getAsJsonArray("annals");
        if(books.size()!=8)throw new IllegalStateException("Incomplete royal registers");
        for(var book:books){
            var a=BookIO.object(book,"version","house","serial","districts","legacy",
                "reigns","claims","events","periods","priorReigns","priorEvents");
            if(a.getAsJsonArray("reigns").size()>Annals.REIGNS||a.getAsJsonArray("events").size()>Annals.EVENTS||
                a.getAsJsonArray("periods").size()>Annals.PERIODS||a.getAsJsonArray("claims").size()>Peerage.STAFF+1)
                throw new IllegalStateException("Oversized royal register");
            for(var r:a.getAsJsonArray("reigns")){
                var row=BookIO.object(r,"dynasty","began","number","who","at","end","name","how");
                if(!row.getAsJsonPrimitive("name").isString())throw new IllegalStateException("Invalid royal name");
            }
            for(var c:a.getAsJsonArray("claims"))BookIO.object(c,"who","dynasty","began","number");
            for(var e:a.getAsJsonArray("events")){
                var row=BookIO.object(e,"at","dynasty","site","other","who","value","kind","name");
                if(!row.getAsJsonPrimitive("name").isString())throw new IllegalStateException("Invalid event name");
            }
            for(var p:a.getAsJsonArray("periods"))BookIO.object(p,"first","reigns","events");
        }
    }
    private static void stock(com.google.gson.JsonObject store,int edition){
        var sheet=BookIO.object(store,"serial","warehouse","receipts","reserved","collection");
        var warehouse=BookIO.object(sheet.get("warehouse"),"bays","mills");
        if(edition>=Expanse.CUSTODY_EDITION){
            BookIO.object(warehouse,"inherited");
            for(var b:warehouse.getAsJsonArray("bays"))BookIO.object(b,"branch","seized");
        }
        if(edition>=26)for(var lot:BookIO.object(warehouse,"inbox").getAsJsonArray("inbox"))
            BookIO.object(lot,"id","bay","sender","kind","count");
        for(var b:warehouse.getAsJsonArray("bays"))BookIO.object(b,"at","site","bins","broken");
    }
    private static void military(com.google.gson.JsonObject raw){
        for(var p:raw.getAsJsonObject("diplomacy").getAsJsonArray("pairs"))BookIO.object(p,"declaration");
        var army=BookIO.object(raw.get("army"),"version","revision","next","roll","companies",
            "nextMarch","marches","reports","pending","cleared","captured");
        for(var event:army.getAsJsonObject("pending").entrySet())
            BookIO.object(event.getValue(),"receipt","meals","post","health");
        for(var list:List.of("marches","reports"))for(var expedition:army.getAsJsonArray(list)){
            var e=BookIO.object(expedition,"id","battle","house","turn","last","opened","finished","days","elapsed","watches",
                "x","y","z","leader","threshold","radius","opposition","initial","held","spent","handed","lost","returned",
                "received","payload","completed","contact","starved","defence","sent","due","sequence","arrival","observed",
                "absent","duty","stage","origin","goal","result","personal","station","attack","passed","homeVia","members");
            for(var point:List.of("origin","goal","via","diversion","change"))if(e.has(point))
                BookIO.object(e.get(point),"kind","key","owner","seal","x","y","z","name");
            if(e.has("order"))Expedition.Signal.valueOf(e.get("order").getAsString());
            var seats=e.getAsJsonArray("members");
            if(seats.size()>Expedition.SIZE)throw new IllegalStateException("Overfull expedition");
            for(var entry:seats)BookIO.object(entry,"person","name","post","role","group","arrows","health","fate","injured","confirmed");
        }
        var guards=army.getAsJsonObject("roll");
        if(guards.size()>Army.HOME+5*raw.getAsJsonArray("towns").size()||army.getAsJsonArray("companies").size()!=Army.GROUPS)
            throw new IllegalStateException("Invalid military register size");
        for(var c:army.getAsJsonArray("companies"))BookIO.object(c,"assembly","defence","hasAssembly","hasDefence");
        for(var row:guards.entrySet()){
            var g=BookIO.object(row.getValue(),"person","post","role","group","homeX","homeY","homeZ","x","y","z",
                "health","arrows","mission","leader","state","receipt","name","seen","restUntil","patrol");
            if(g.has("order"))BookIO.object(g.get("order"),"number","issuer","task","x","y","z","facing","radius","index","issued");
        }
    }
    static Ledger read(CompoundTag n){return read(n,null);}
    static Ledger read(CompoundTag n,List<Site> sites){return read(n,sites,false);}
    private static Ledger read(CompoundTag n,List<Site> sites,boolean opening){
        var data=new Ledger();
        data.readReceipts(n);
        if(n.contains("MarketWorks")){
            BookIO.require(n,Tag.TAG_INT_ARRAY,"MarketWorks");
            int[] batches=n.getIntArray("MarketWorks");
            for(int encoded:batches){
                int key=encoded>>>6,mask=encoded&63;
                if(key>Justice.LAST_SITE||mask==0||data.improved.put(key,mask)!=null)
                    throw new IllegalStateException("Invalid market improvement");
            }
        }
        if(n.contains("WorkReceipts")){
            BookIO.require(n,Tag.TAG_COMPOUND,"WorkReceipts");
            data.workReceipts.merge(n.getCompound("WorkReceipts"));
        }
        BookIO.require(n,Tag.TAG_BYTE_ARRAY,"History");
        if(n.contains("SupplyFormat")){
            BookIO.require(n,Tag.TAG_INT,"SupplyFormat");
            if(n.getInt("SupplyFormat")!=1||!n.hasUUID("Workforce")||!n.contains("Production",Tag.TAG_BYTE_ARRAY))
                throw new IllegalStateException("Missing or unknown production records");
        }
        if(n.contains("DepotHolds"))BookIO.require(n,Tag.TAG_LONG_ARRAY,"DepotHolds");
        if(n.contains("Transferred")||n.contains("DepotHolds")){
            BookIO.require(n,Tag.TAG_LONG,"Transferred");
            data.transferred=n.getLong("Transferred");
            for(var id:n.getLongArray("DepotHolds")){
                if(id<=0||id>data.transferred||!data.depotHolds.add(id))throw new IllegalStateException("Invalid held receipt");
            }
            if(data.transferred<0)throw new IllegalStateException("Invalid warehouse receipt number");
        }
        if(n.contains("Workforce")){
            if(!n.hasUUID("Workforce"))throw new IllegalStateException("Invalid production namespace");
            data.workforce=n.getUUID("Workforce");
        }
        if(n.contains("Production")){
            BookIO.require(n,Tag.TAG_BYTE_ARRAY,"Production");
            data.harvest=Harvest.read(n.getByteArray("Production"));
        }
        BookIO.require(n,Tag.TAG_LONG_ARRAY,"FirstGrowth","Private");
        var raw=BookIO.json(n.getByteArray("History"),Expanse.FIRST_EDITION,Expanse.EDITION,
            "turn","clock","remainder","charter","realms","towns","wars","journeys","log","rejected","nextWar");
        for(var r:raw.getAsJsonArray("realms")){
            var realm=BookIO.object(r,"id","grain","wood","stone","men","home","launches","treasury");
            if(n.contains("SupplyFormat")){
                stock(realm,raw.get("edition").getAsInt());
                var farm=BookIO.object(realm.get("outfarm"),"crew","active","district","x","z","toX","toZ","growth","planted",
                    "seeds","wheat","loaves","wood","rock","trees","stone","initialTrees","initialStone","mill","last",
                    "journey","arrival","foodAboard","woodAboard","rockAboard","due","cut","baked","eaten","received","logs","blocks");
                if(farm.has("receipt"))BookIO.object(farm.get("receipt"),"trip","turn","bread","wood","stone","bay");
            }
        }
        // The two older releases predate precise edits and per-member rosters.
        // A partial *new* record cannot safely use their migration defaults.
        int edition=raw.get("edition").getAsInt();
        if(edition>=31)BookIO.require(n,Tag.TAG_INT,"SupplyFormat");
        if(edition>=24)for(var r:raw.getAsJsonArray("realms")){
            var realm=BookIO.object(r,"fiscal");
            BookIO.object(realm.get("fiscal"),"state","since","healthy","days","head","history","today",
                "income","expense","food","timber","rock","grant");
        }
        if(edition>=23)BookIO.object(raw.get("steward"),"mode","scope","mask","budget","revision","day","used",
                "started","completed","ranks","lastId","lastX","lastZ");
        if(edition>=22)for(var r:raw.getAsJsonArray("realms"))
            BookIO.object(r,"capitalLost","exile","extinct","sovereigntyRevision","liberation","fallenPosts");
        if(n.contains("Construction"))data.construction=Works.Register.read(n);
        if(edition>=32){
            var steward=BookIO.object(raw.get("steward"),"goal","holdTurn","holdCooldown",
                "holdWood","holdStone","holdParcel","rebuild");
            if(!steward.get("rebuild").isJsonArray()||steward.getAsJsonArray("rebuild").size()>256)
                throw new IllegalStateException("Invalid rebuild permits");
            var approvals=new HashSet<Integer>();
            var list=steward.getAsJsonArray("rebuild");
            for(int i=0;i<list.size();i++){
                if(BookIO.integer(list.get(i))){
                    // Earlier development snapshots bound the approval to
                    // the original order. Never promote it to a newer seal.
                    var o=data.construction.find(list.get(i).getAsInt());
                    if(o==null||!steward.has("issuer")||!o.signer.toString().equals(steward.get("issuer").getAsString()))
                        throw new IllegalStateException("Unowned rebuild permit");
                    list.set(i,JSON.toJsonTree(new Stewardship.Rebuild(o.id,o.seal)));
                }
                var grant=BookIO.object(list.get(i),"order","seal");
                var key=grant.get("order");
                if(!BookIO.integer(key)||!approvals.add(key.getAsInt()))throw new IllegalStateException("Invalid rebuild permit");
            }
        }else if(raw.has("steward")){
            // An older writer never grants the expanded permissions.
            var prior=raw.getAsJsonObject("steward");
            for(String k:List.of("goal","holdTurn","holdCooldown","holdWood","holdStone","holdParcel","rebuild"))prior.remove(k);
        }
        if(edition>=Expanse.ARMY_EDITION)military(raw);
        if(edition>=18){
            var projects=BookIO.object(raw.get("outworks"),"plans").getAsJsonArray("plans");
            for(var yard:projects)BookIO.object(yard,"house","number","total","signature","x","y","z","seen","paid",
                    "done","cursor","hold","blockedX","blockedY","blockedZ");
        }
        if(edition>=17){
            var routes=BookIO.object(raw.get("convoys"),"lanes").getAsJsonArray("lanes");
            for(var lane:routes)BookIO.object(lane,"from","to","sent","due","distance","x","z","endX","endZ",
                "relay","viaX","viaZ","need","report","delivered","received","sourceTurn","departures","cycle",
                "allowance","revoked","lost","health","halted");
        }
        if(edition>=28)BookIO.object(raw,"titles");
        for(var r:raw.getAsJsonArray("realms")){
            var realm=r.getAsJsonObject();
            if(realm.has("guardian"))BookIO.object(realm.get("guardian"),"kind","age","lastDay","lost","vitality","knight");
        }
        if(raw.has("founding")){
            BookIO.object(raw.get("founding"),"house","egg","government","style","population","wealth");
            for(var r:raw.getAsJsonArray("realms"))BookIO.object(r,"government");
        }
        if(edition>=Expanse.GOVERNMENT_EDITION)government(raw);
        else if(raw.has("annals")||raw.has("diplomacy"))throw new IllegalStateException("Unversioned royal register");
        if(edition>=16){
            BookIO.object(raw,"continent");
            data.pages.read(n);
        }
        if(edition>=6)for(var r:raw.getAsJsonArray("realms")){
            var peers=BookIO.object(r.getAsJsonObject().get("peers"),"ruler","next","members");
            if(edition>=11)BookIO.object(peers.get("line"),"heir","regent","until","seal","report");
            for(var peer:peers.getAsJsonArray("members")){
                var person=BookIO.object(peer,"id","health");
                if(!person.getAsJsonPrimitive("health").isNumber())throw new IllegalStateException("Invalid peer health");
                if(edition>=7){
                    BookIO.object(person,"loyalty","trust","fear","memories");
                    boolean current=edition>=Expanse.GOVERNMENT_EDITION;
                    if(current)BookIO.object(person,"legacyMemories");
                    int legacy=current?JSON.fromJson(person.get("legacyMemories"),int.class):0;
                    for(var memory:person.getAsJsonArray("memories")){
                        var item=BookIO.object(memory,"turn","deed","peer");
                        if(!current)continue;
                        if(legacy-->0){
                            if(item.has("source")||item.has("office"))throw new IllegalStateException("Invalid prior memory");
                        }else BookIO.object(item,"source","office");
                    }
                }
            }
        }
        boolean roster=edition>=3||raw.has("nextJourney")||raw.has("lastDelivery")||n.contains("EditsState");
        if(roster){
            BookIO.object(raw,"nextJourney","lastDelivery");
            BookIO.require(n,Tag.TAG_INT_ARRAY,"EditsState");
        }
        int index=0;
        for(var entry:raw.getAsJsonArray("towns")){
            var t=BookIO.object(entry,"id","builder","occupier","x","y","z","stage","residents",
                "order","biome","azimuth","name","made","base","surveyed","preserve","hold","frozen","reroutes");
            if(edition>=19)BookIO.object(t,"layout");
            if(edition>=24)BookIO.object(t.get("work"),"last","ore","trees","cut","regrown","harvest","shifts",
                "day","foodToday","woodToday","stoneToday","handed");
            if(roster)BookIO.object(t,"escortLosses");
            if(edition>=6)BookIO.object(t,"lord");
            if(edition>=8){
                BookIO.object(t,"seal");
                var local=BookIO.object(t.get("local"),"grain","wood","stone","treasury");
                if(n.contains("SupplyFormat"))stock(local,edition);
            }
            if(edition>=9){
                var accounts=BookIO.object(t.get("accounts"),"rate","next","owed","exempt","notice");
                if(edition>=14){
                    BookIO.object(accounts,"brokenPromises");
                    for(var p:accounts.getAsJsonArray("brokenPromises"))BookIO.object(p,"lord","ruler","due");
                }else if(edition>=10){
                    BookIO.object(accounts,"brokenAt","disappointed");
                    if(edition>=11)BookIO.object(accounts,"brokenBy");
                    int due=JSON.fromJson(accounts.get("brokenAt"),int.class);
                    int lord=JSON.fromJson(accounts.get("disappointed"),int.class);
                    int ruler=edition>=11?JSON.fromJson(accounts.get("brokenBy"),int.class):0;
                    if(due!=0)accounts.add("brokenPromises",JSON.toJsonTree(List.of(new Accounts.BrokenPromise(lord,ruler,due))));
                }
                for(String key:List.of("tax","aid"))if(accounts.has(key)){
                    var shipment=BookIO.object(accounts.get(key),
                        "house","from","to","job","amount","sent","due","received","returned","lost");
                    // v10 introduced the donor. Zero is a valid recorded value.
                    if(edition>=10)BookIO.object(shipment,"donor");
                    if(edition>=Expanse.GOVERNMENT_EDITION)BookIO.object(shipment,"promisedTo");
                    else if(shipment.has("promisedTo"))throw new IllegalStateException("Unexpected governor on old waybill");
                }
            }
            if(edition>=10){
                BookIO.object(t,"defiantUntil","reviewAfter","progressLocal","focus","project","lastJob");
                if(edition>=13)BookIO.object(t,"rationAppeal");
                if(t.has("writ")){
                    var writ=BookIO.object(t.get("writ"),"action","choice","amount","issued","proposed","completed","state","reason","result");
                    if(edition<13)t.add("rationAppeal",BookIO.object(writ,"pressured").get("pressured"));
                }
                if(t.has("service")){
                    var duty=BookIO.object(t.get("service"),"post","role","person","health","until","away","lost");
                    if(!duty.getAsJsonPrimitive("health").isNumber())throw new IllegalStateException("Invalid guard health");
                }
            }
            if(edition>=3){
                BookIO.object(t,"loads","hauls");
                for(var load:t.getAsJsonArray("loads"))BookIO.object(load,"job","source","owner","amount","state");
            }else if(t.has("loads"))throw new IllegalStateException("Unexpected local cargo in old ledger");
            if(edition>=4){
                BookIO.object(t,"representativeLosses","migrantIds","migrantHealth");
                for(var hp:t.getAsJsonArray("migrantHealth"))
                    if(!hp.isJsonPrimitive()||!hp.getAsJsonPrimitive().isNumber())
                        throw new IllegalStateException("Non-numeric convoy health");
            }else if(t.has("representativeLosses")||t.has("migrantIds")||t.has("migrantHealth"))
                throw new IllegalStateException("Unexpected convoy in old ledger");
            if(!BookIO.integer(t.get("cursor"))){
                data.rawCursors.put(index,t.get("cursor"));
                t.addProperty("cursor",-1);
            }
            index++;
        }
        for(var b:raw.getAsJsonArray("wars")){
            BookIO.object(b,"id","attacker","defender","destination","start","arrival","finish","force","local","gone","foes");
            if(edition>=Expanse.ARMY_EDITION)BookIO.object(b,"marchId","provisions","lastWitness");
            if(roster)BookIO.object(b,"chargedA","chargedD","posts","deadMask","vitality");
        }
        for(var j:raw.getAsJsonArray("journeys")){
            BookIO.object(j,"house","role","base","start","arrival","finish","amount");
            if(roster)BookIO.object(j,"id","lostMask","load","salvaged","vitality");
        }
        data.sim=JSON.fromJson(raw,Expanse.class);
        data.sourceEdition=edition;
        // Retaining a previous writer's bytes and transferring depot assets
        // are independent. Edition 31 already completed physical handover.
        if(edition<Expanse.HANDOVER_EDITION)data.oldDepots=edition;
        data.sim.validate(data.oldDepots==0);
        for(var r:data.sim.realms)for(var bay:r.warehouse.bays)
            if(bay.disputed!=null&&(r.id!=0||!data.depotHolds.contains(bay.disputed)))
                throw new IllegalStateException("Missing protected depot receipt");
        if(sites!=null&&data.sim.continent)checkSites(sites,data.sim,edition);
        for(var t:data.sim.towns){
            for(var bay:t.local.warehouse.bays)if(bay.disputed!=null)
                throw new IllegalStateException("Protected royal stock cannot belong to a town");
            if(edition<13&&t.rationAppeal){
                // Forcing a levy reset the review date. A subsequent ruling
                // set it again, even if its cooling-off period has since passed.
                if(t.reviewAfter>0)t.rationAppeal=false;
                Petition.checkRations(t);
            }
            if(!Charter.validCursor(t))t.hold=Expanse.INVALID_WORK;
            else if(t.invalidWork())t.hold=Expanse.OPEN;
        }
        data.wild.or(BitSet.valueOf(n.getLongArray("FirstGrowth")));
        data.occupied.or(BitSet.valueOf(n.getLongArray("Private")));
        if(data.wild.length()>512*512||data.occupied.length()>128*128)throw new IllegalStateException("Invalid land bitmap");
        data.claims.read(n,edition>=5);
        if(n.contains("Terrain")||data.sim.continent){
            BookIO.require(n,Tag.TAG_COMPOUND,"Terrain");
            data.terrain=Terrain.read(n.getCompound("Terrain"));
            if(data.sim.continent!=data.terrain.wide())throw new IllegalStateException("Wrong terrain layout");
        }
        for(var grant:data.sim.steward.rebuild){
            int id=grant.order();
            var o=data.construction.find(id);
            if(o==null||!o.delegated||!o.closed())throw new IllegalStateException("Unknown retired project "+id);
        }
        if(!opening&&data.oldDepots!=0)data.handover();
        return data;
    }
    void handover(){
        if(oldDepots==0)return;
        // The shell may have been edited or queued for removal. Require
        // a signed address with the depot part still built and a live bay.
        var locations=new HashMap<Long,Integer>();
        var cancelled=new HashMap<Long,Integer>();
        for(var o:construction.orders)if(o.kind==Works.Kind.GRANARY&&o.cursor==o.plan().parts.size()){
            // Registration is the final block, just before inspection. An
            // interrupted inspection can leave a warehouse after cancellation.
            var records=switch(o.phase){
                case WORKING,OPEN,REMOVING->locations;
                case CANCELLED->cancelled;
                default->null;
            };
            if(records!=null)records.merge(o.plan().facility.asLong(),o.district(sim),(a,b)->a.equals(b)?a:-1);
        }
        var crown=sim.realms[0];var stock=crown.warehouse;
        var main=stock.primary();
        // The first principal may already be sealed. Do not demote the
        // explicit allocations of other closed field depots along with it.
        var first=stock.bays.stream().filter(b->!b.broken&&!b.branch).findFirst().orElse(null);
        boolean detached=false;
        for(var b:stock.bays)if(!b.broken){
            int site=locations.getOrDefault(b.at,cancelled.getOrDefault(b.at,-1));
            if(b.site==sim.capital(0)&&site>=Justice.FRONTIER&&sim.town(site-Justice.FRONTIER)!=null)b.site=site;
            if(b.site>=Justice.FRONTIER){
                if(b==main||b.seized&&b==first){
                    b.separate(crown);
                    detached|=b.seized;
                }else b.branch=true;
            }
        }
        var next=stock.primary();
        if(next!=null&&next!=main)for(int i=Warehouse.BREAD;i<=Warehouse.ROCK;i++)next.bins[i]=0;
        if(detached)crown.secure();
        for(int h=1;h<8;h++)sim.realms[h].warehouse.identifyLegacy(sim,sim.realms[h]);
        sim.finishCustody();
        // A live kingdom may spend its stock normally after the migration.
        // No replay evidence may survive to a later war.
        for(var r:sim.realms)for(var b:r.warehouse.bays)b.replayed=null;
        oldDepots=0;setDirty();
    }
    // A well-formed list may still have lost a complete route or an entire
    // city's pair of permits. Only the pre-feature editions may start anew.
    private static void checkSites(List<Site> sites,Expanse m,int edition){
        if(edition>=17){
            var expected=Frontier.routes(sites);
            if(expected.lanes.size()!=m.convoys.lanes.size())throw new IllegalStateException("Incomplete convoy register");
            for(var r:expected.lanes){
                var saved=m.convoys.route(r.from);
                if(saved==null||saved.x!=r.x||saved.z!=r.z||saved.endX!=r.endX||saved.endZ!=r.endZ||
                    saved.relay!=r.relay||saved.viaX!=r.viaX||saved.viaZ!=r.viaZ)
                    throw new IllegalStateException("Wrong convoy gates for "+r.from);
            }
        }
        if(edition>=18){
            int count=0;
            for(var s:sites)if(s.districts()&&s.type()==0){
                if(m.outworks.get(s.house(),1)==null)throw new IllegalStateException("Missing capital permits for "+s.house());
                count+=2;
            }
            if(count!=m.outworks.plans.size())throw new IllegalStateException("Unmapped capital permits");
        }
    }
    /** A baking receipt cannot release merchandise in the independently
     * saved market before the matching debit can be read from disk. */
    @Override public void save(java.io.File file){
        if(oldDepots!=0||journalUnavailable)return;
        super.save(file);
        boolean market=!applied.equals(confirmed);
        boolean bakery=harvest.stalls.stream().anyMatch(p->p.id>harvest.durable);
        if(!market&&!bakery)return;
        try{
            var n=net.minecraft.nbt.NbtIo.readCompressed(file).getCompound("data");
            if(market){
                if(!n.hasUUID("Exchange")||!exchange.equals(n.getUUID("Exchange"))||
                    !Arrays.equals(acknowledgements(),n.getLongArray("MarketReceipts"))){setDirty();return;}
                confirmed.putAll(applied);
            }
            if(!bakery)return;
            var saved=Harvest.read(n.getByteArray("Production"));
            for(var p:harvest.stalls)if(saved.stalls.stream().noneMatch(r->r.id==p.id&&r.site==p.site&&
                r.units==p.units&&r.keeper.equals(p.keeper)))return;
            harvest.durable=saved.durable;
        }catch(Exception bad){
            setDirty();
            com.mojang.logging.LogUtils.getLogger().warn("Bakery shipment awaiting a verified frontier save",bad);
        }
    }
    @Override public CompoundTag save(CompoundTag n){
        if(oldDepots!=0)throw new IllegalStateException("Depot handover is incomplete");
        String history;
        if(rawCursors.isEmpty())history=JSON.toJson(sim);
        else{
            var tree=JSON.toJsonTree(sim).getAsJsonObject();
            var towns=tree.getAsJsonArray("towns");
            rawCursors.forEach((i,value)->{
                var t=towns.get(i).getAsJsonObject();
                if(value==null)t.remove("cursor");else t.add("cursor",value);
            });
            history=tree.toString();
        }
        n.putByteArray("History",history.getBytes(StandardCharsets.UTF_8));
        if(!improved.isEmpty())n.putIntArray("MarketWorks",improved.entrySet().stream()
            .mapToInt(e->(e.getKey()<<6)|e.getValue()).toArray());
        if(!workReceipts.isEmpty())n.put("WorkReceipts",workReceipts.copy());
        if(exchange!=null){
            n.putUUID("Exchange",exchange);n.putLongArray("MarketReceipts",acknowledgements());
        }
        n.putInt("SupplyFormat",1);n.putUUID("Workforce",workforce);
        if(transferred!=0)n.putLong("Transferred",transferred);
        if(!depotHolds.isEmpty())n.putLongArray("DepotHolds",depotHolds.stream().mapToLong(Long::longValue).sorted().toArray());
        n.putByteArray("Production",JSON.toJson(harvest).getBytes(StandardCharsets.UTF_8));
        n.putLongArray("FirstGrowth",wild.toLongArray());
        n.putLongArray("Private",occupied.toLongArray());
        pages.save(n);
        claims.save(n);
        construction.save(n);
        if(terrain!=null)n.put("Terrain",terrain.save());
        if(!original.isEmpty())n.putString("CursorOriginal",original);
        return n;
    }
    static int chunk(int x,int z){return LandGrid.chunk(x,z);}
    void growth(int key){pages.record(wild,key);}
    boolean fresh(int cx,int cz){return pages.known(wild,cx,cz);}
    boolean reserved(int key){return key<0||occupied.get(key)||claims.any(key);}
    boolean newPlot(int x,int z){
        for(int cx=(x-32)>>4;cx<=(x+31)>>4;cx++)for(int cz=(z-32)>>4;cz<=(z+31)>>4;cz++){
            int tile=Survey.tile(cx<<4,cz<<4);
            if(tile<0||occupied.get(tile)||!fresh(cx,cz))return false;
        }
        return true;
    }
    boolean newPlot(Expanse.Town t){
        if(t.pinned)return newPlot(t.x,t.z);
        if(occupied.get(t.tile()))return false;
        for(int i=-2;i<2;i++)for(int j=-2;j<2;j++)if(!fresh((t.x>>4)+i,(t.z>>4)+j))return false;
        return true;
    }
}
