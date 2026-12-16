package realm.kingdoms;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.*;
import net.minecraft.util.datafix.DataFixers;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

/** Deliberately damaged registers are confined to the disposable TestTarget world.
 * Forge prints expected loader errors for invalid inputs. Assertions inspect the
 * actual file bytes after repeated storage saves and clean process exits. */
final class BookChecks {
    private static final UUID OWNER=new UUID(175,19);
    private final Scenario a;
    private final ServerLevel w;
    private final Path sandbox,dir;
    private int count;
    private boolean reopening;
    BookChecks(Scenario a)throws IOException{
        this.a=a;w=a.w;
        sandbox=Path.of(System.getProperty("check.sandbox")).toRealPath();
        dir=BookIO.directory(w).toAbsolutePath().normalize();
        if(!dir.equals(sandbox.resolve("court/data"))||!Boolean.getBoolean("java.awt.headless"))
            throw new IllegalStateException("Tests require the throwaway court world");
        Files.createDirectories(dir);
    }
    private void check(boolean ok,String name){
        count++;
        if(!ok)throw new AssertionError(name);
    }
    private static Expanse.Town town(int id,int cursor){
        var t=new Expanse.Town();t.id=id;t.x=X+64*(id-1);t.z=Z;t.y=Y-1;t.base=Y;t.surveyed=true;
        t.stage=1;t.occupier=t.builder=1;t.residents=9;t.peace=300;t.name="校验镇"+id;t.cursor=cursor;
        return t;
    }
    private static Ledger sample(){
        var ledger=new Ledger();var m=ledger.sim;
        m.turn=87;m.clock=10200;m.towns.add(town(1,0));m.towns.add(town(2,0));
        for(var r:m.realms){r.next=r.nextMission=1000;}
        m.realms[1].grain=94;m.realms[1].launches=2;
        ledger.wild.set(0,512*512);return ledger;
    }
    private static CourtBook cases(){
        var c=new CourtBook();c.ruler=OWNER;
        var capital=Scenario.capital;
        var act=new Justice.Testimony(OWNER,capital,0,0,"居民",10500).add(true,true,false,true);
        act.tell(UUID.randomUUID(),true);
        c.law.report(act,capital,true,List.of(capital,Scenario.village),e->{});
        var pending=new Justice.Testimony(OWNER,Scenario.port,905,730,"商人",10501).add(false,true,false,true);
        pending.tell(new UUID(7,28),false);
        c.law.report(pending,Scenario.port,false,List.of(Scenario.port),e->{});
        return c;
    }
    private static CompoundTag nbt(SavedData v){return v.save(new CompoundTag());}
    private static byte[] zip(CompoundTag n)throws IOException{
        var root=new CompoundTag();root.putInt("DataVersion",2975);root.put("data",n);
        var out=new ByteArrayOutputStream();
        NbtIo.writeCompressed(root,out);return out.toByteArray();
    }
    private static byte[] change(SavedData v,String field,Consumer<JsonObject> edit)throws IOException{
        return zip(edited(v,field,edit));
    }
    private static byte[] cut(byte[] data,int length){return Arrays.copyOf(data,length);}
    private static DimensionDataStorage storage(Path path){
        return new DimensionDataStorage(path.toFile(),DataFixers.getDataFixer());
    }
    private <T extends SavedData> void reject(String label,byte[] input,String key,Function<CompoundTag,T> read,Supplier<T> create)throws Exception{
        Path data=Files.createDirectories(sandbox.resolve(label));Path file=data.resolve(key+".dat");
        if(Files.exists(file))check(Arrays.equals(Files.readAllBytes(file),input),"process exit changed "+label);
        else{
            if(reopening)throw new AssertionError("Missing previous sample "+label);
            Files.write(file,input,StandardOpenOption.CREATE_NEW);
        }
        int[] calls={0};
        for(int round=0;round<3;round++){
            var db=storage(data);
            T value=BookIO.open(db,data,key,read,()->{calls[0]++;return create.get();});
            check(value==null&&calls[0]==0,label+" did not fall back");
            check(db.get(read,key)==null,label+" nothing writable in storage");
            db.save();db.save();
            check(Arrays.equals(input,Files.readAllBytes(file)),label+" original changed");
        }
    }
    private void invalidFrontier(String s,byte[] raw)throws Exception{
        reject(s,raw,Ledger.KEY,Ledger::read,Ledger::new);
    }
    private void invalidCourt(String s,byte[] raw)throws Exception{
        reject(s,raw,CourtBook.KEY,CourtBook::load,CourtBook::new);
    }
    private static CourtBook sovereign(boolean revolt){
        var court=cases();
        court.law.help(OWNER,0,new UUID(815,3),Justice.Help.DEFENCE,12100,e->{});
        var f=court.law.peek(OWNER,0);f.loyalty=36;f.revolt=revolt;
        return court;
    }
    private static JsonObject crown(JsonObject root){
        return root.getAsJsonObject("people").getAsJsonObject(OWNER.toString())
            .getAsJsonObject("houses").getAsJsonObject("0");
    }
    private void reliefClock()throws Exception{
        var court=new CourtBook();
        var seat=new Justice.Place(0,0,0,0,"龙冠堡");
        var act=new Justice.Testimony(OWNER,seat,0,0,"居民",30000)
            .add(true,true,false,true).add(true,true,false,true);
        act.tell(new UUID(71,2),true);
        court.law.report(act,seat,true,List.of(seat),e->{});
        check(court.law.pay(OWNER,0,36000,e->{})&&court.law.peek(OWNER,0).debt==1,"one instalment left");
        for(int edition:new int[]{1,2}){
            // No runners or letters. Both formats write the time of the last instalment.
            court.law.edition=edition;
            var law=CourtBook.load(nbt(court)).law;
            var file=law.peek(OWNER,0);
            check(file.debt==1&&file.quoteStamp()==36000&&file.readyAt()==37200&&
                law.relief(OWNER,0,37199)==Justice.Relief.COOLDOWN&&!law.pay(OWNER,0,37199,e->{})&&
                law.pay(OWNER,0,37200,e->{})&&file.debt==0,"restored relief clock v"+edition);
            invalidCourt("missingPaidAt"+edition,change(court,"Cases",o->crown(o).remove("paidAt")));
            invalidCourt("nullPaidAt"+edition,change(court,"Cases",o->crown(o).add("paidAt",JsonNull.INSTANCE)));
        }
        say("ECO-06 MIG-02 court v1/v2 paid 36000, blocked 37199, ready 37200, missing/null originals intact");
    }
    private static CompoundTag edited(SavedData source,String field,Consumer<JsonObject> edit){
        var tag=nbt(source);
        var tree=JsonParser.parseString(new String(tag.getByteArray(field),StandardCharsets.UTF_8)).getAsJsonObject();
        edit.accept(tree);tag.putByteArray(field,tree.toString().getBytes(StandardCharsets.UTF_8));return tag;
    }
    private static boolean dispatch(CourtBook c){
        var file=c.law.peek(OWNER,0);var m=new Expanse();
        m.govern(file.loyalty,file.revolt);m.permit(true);return m.departures(0);
    }
    private static Ledger travelling(){
        var l=sample();var t=l.sim.town(1);
        t.stage=0;t.turns=86;t.due=89;t.residents=4;t.escortLosses=1;
        return l;
    }
    private static JsonObject first(JsonObject root){return root.getAsJsonArray("towns").get(0).getAsJsonObject();}
    static void preGovernment(JsonObject root){
        root.remove("annals");root.remove("diplomacy");
        for(var entry:root.getAsJsonArray("towns")){
            var a=entry.getAsJsonObject().getAsJsonObject("accounts");
            for(String key:List.of("tax","aid"))if(a.has(key))a.getAsJsonObject(key).remove("promisedTo");
        }
        for(var r:root.getAsJsonArray("realms")){
            var peers=r.getAsJsonObject().getAsJsonObject("peers");
            if(peers==null)continue;
            for(var record:peers.getAsJsonArray("members")){
                var n=record.getAsJsonObject();n.remove("legacyMemories");
                if(n.has("memories"))for(var entry:n.getAsJsonArray("memories")){
                    var memory=entry.getAsJsonObject();memory.remove("source");memory.remove("office");
                }
            }
        }
    }
    private static void oldAccounts(JsonObject root,int edition){
        preGovernment(root);
        root.addProperty("edition",edition);
        for(var entry:root.getAsJsonArray("towns")){
            var town=entry.getAsJsonObject();
            town.remove("rationAppeal");
            var a=town.getAsJsonObject("accounts");
            a.remove("brokenPromises");a.addProperty("brokenAt",0);a.addProperty("disappointed",0);
            if(edition>=11)a.addProperty("brokenBy",0);
        }
    }
    /** Run the same malformed inputs on the pinned CP2 release and the candidate. */
    void fieldTypes(boolean previous)throws Exception{
        var legacy=edited(sample(),"History",o->{
            preGovernment(o);
            o.addProperty("edition",5);
            for(var r:o.getAsJsonArray("realms"))r.getAsJsonObject().remove("peers");
            for(var t:o.getAsJsonArray("towns"))t.getAsJsonObject().remove("lord");
        });
        var old=Ledger.read(legacy).sim;
        check(old.realms[1].peers.ruler!=0&&old.town(1).lord==0&&old.town(1).occupier==1&&
            old.realms[1].grain==94&&old.town(1).residents==9,"edition 5 retains the full royal account");
        invalidFrontier("peerMissing",change(sample(),"History",o->o.getAsJsonArray("realms").get(1).getAsJsonObject().remove("peers")));
        invalidFrontier("foreignLord",change(sample(),"History",o->first(o).addProperty("lord",16)));
        invalidFrontier("lostLocal",change(sample(),"History",o->first(o).getAsJsonObject("local").remove("grain")));
        invalidFrontier("lostAppeal",change(sample(),"History",o->first(o).remove("rationAppeal")));
        var levy=sample();
        var district=levy.sim.town(1);
        check(Manors.appoint(levy.sim,1,district,17),"former fief");
        var early=edited(levy,"History",o->{
            oldAccounts(o,12);
            var a=first(o).getAsJsonObject("accounts");
            a.addProperty("exempt",107);a.addProperty("next",128);a.addProperty("owed",10);
        });
        var corrected=Ledger.read(nbt(Ledger.read(early))).sim;
        var delayed=corrected.town(1);
        check(delayed.accounts.owed==0&&delayed.accounts.next==128&&delayed.local.grain==30&&
            Petition.current(corrected,delayed)==Petition.NONE,"old virtual debt removed, calendar intact");
        district.writ=new Writ(Decree.request(levy.sim,district,Decree.Action.DEMAND,0,50));
        district.writ.state=Writ.State.CLOSED;district.writ.reply=Peerage.Answer.ACCEPT;
        district.writ.completed=district.writ.proposed=50;
        for(int reviewed:new int[]{0,80}){
            var legacyLevy=edited(levy,"History",o->{
                oldAccounts(o,12);
                var town=first(o);
                town.addProperty("reviewAfter",reviewed);
                town.getAsJsonObject("writ").addProperty("pressured",true);
            });
            var court=Ledger.read(legacyLevy).sim;
            check((Petition.current(court,court.town(1))==Petition.APPEAL)==(reviewed==0),"old pressure and prior ruling");
        }
        var pending=edited(sample(),"History",o->{
            oldAccounts(o,12);
            var a=first(o).getAsJsonObject("accounts");
            a.addProperty("brokenAt",89);a.addProperty("disappointed",17);a.addProperty("brokenBy",9);
        });
        var migrated=Ledger.read(nbt(Ledger.read(pending))).sim;
        var receiver=migrated.realms[1].peers.find(17);
        var place=migrated.town(1);
        migrated.turn=88;place.accounts.step(migrated,place);
        check(receiver.trust==52,"old recall still in transit");
        migrated.turn=89;place.accounts.step(migrated,place);place.accounts.step(migrated,place);
        check(receiver.trust==26&&receiver.memories.size()==1,"old recall arrived once");
        var treasury=sample();var target=treasury.sim.town(1);
        target.accounts.supply(treasury.sim,target,1,20);
        invalidFrontier("falseReceipt",change(treasury,"History",o->first(o).getAsJsonObject("accounts")
            .getAsJsonObject("aid").addProperty("received",21)));
        invalidFrontier("unknownKing",change(sample(),"History",o->o.getAsJsonArray("realms").get(1).getAsJsonObject()
            .getAsJsonObject("peers").addProperty("ruler",9001)));
        invalidFrontier("foreignHeir",change(sample(),"History",o->o.getAsJsonArray("realms").get(1).getAsJsonObject()
            .getAsJsonObject("peers").getAsJsonObject("line").addProperty("heir",16)));
        invalidFrontier("regentAndKing",change(sample(),"History",o->o.getAsJsonArray("realms").get(1).getAsJsonObject()
            .getAsJsonObject("peers").getAsJsonObject("line").addProperty("regent",17)));
        var interim=edited(sample(),"History",o->{
            oldAccounts(o,10);
            var peers=o.getAsJsonArray("realms").get(1).getAsJsonObject().getAsJsonObject("peers");
            peers.addProperty("ruler",0);peers.remove("line");peers.getAsJsonArray("members").remove(0);
        });
        var previousThrone=Ledger.read(interim).sim;
        check(previousThrone.realms[1].peers.line.until==90&&previousThrone.realms[1].peers.ruler==0,
            "pre-CP6 vacancy enters a timed regency, no revived ruler");
        for(boolean flag:new boolean[]{true,false}){
            var file=CourtBook.load(nbt(sovereign(flag)));
            check(dispatch(file)==!flag,"real boolean "+flag);
        }
        for(String bad:List.of("tru","NOPE")){
            var n=edited(sovereign(true),"Cases",o->crown(o).addProperty("revolt",bad));
            if(previous)check(dispatch(CourtBook.load(n)),"CP2 allowed a malformed rebellion");
            else invalidCourt("wrongType"+bad,zip(n));
        }
        for(Number value:List.<Number>of(4294967296L,-0.5)){
            var n=edited(sample(),"History",o->first(o).addProperty("cursor",value));
            var read=Ledger.read(n);var t=read.sim.town(1);
            if(previous)check(t.cursor==0&&!t.invalidWork(),"CP2 cursor coerced to zero");
            else{
                check(t.invalidWork()&&!read.sim.town(2).invalidWork(),"bad cursor isolated "+value);
                var encoded=new String(nbt(read).getByteArray("History"),StandardCharsets.UTF_8);
                check(first(JsonParser.parseString(encoded).getAsJsonObject()).get("cursor").toString().equals(value.toString()),"retained raw cursor");
            }
        }
        var order=edited(sample(),"History",o->first(o).addProperty("order",100.5));
        var escort=edited(travelling(),"History",o->first(o).remove("escortLosses"));
        if(previous){
            check(Ledger.read(order).sim.town(1).order==100,"CP2 fractional morale");
            check(Ledger.read(escort).sim.town(1).escortLosses==0,"CP2 lost the escort death");
            say("CP2 issue 1 reproduced: string revolt granted, two cursors reset, morale truncated, escort lost");
            return;
        }
        invalidFrontier("fractionalOrder",zip(order));
        invalidFrontier("missingEscort",zip(escort));
        invalidFrontier("maskedEscort",change(travelling(),"History",o->first(o).addProperty("escortLosses",8)));
        invalidFrontier("wrappedMask",change(travelling(),"History",o->first(o).addProperty("escortLosses",4294967297L)));
        invalidFrontier("fractionalStock",change(sample(),"History",o->o.getAsJsonArray("realms").get(1).getAsJsonObject().addProperty("grain",1.5)));
        invalidFrontier("stringFlag",change(sample(),"History",o->o.addProperty("charter","true")));
        invalidFrontier("overflowClock",change(sample(),"History",o->o.add("clock",JsonParser.parseString("18446744073709551616"))));
        invalidCourt("stringLoyalty",change(sovereign(false),"Cases",o->crown(o).addProperty("loyalty","36")));
        reliefClock();
        var kept=Ledger.read(nbt(travelling())).sim.town(1);
        check(kept.escortLosses==1&&kept.residents==4,"valid escort mask retained");
        say("CP2-fix1 exact field checks PASS "+count);
        cargoFields();marchFields();royalFields();waybillFields();promiseFields();openWaybills();
    }
    private void openWaybills()throws Exception{
        for(boolean levy:new boolean[]{true,false}){
            var ledger=sample();var m=ledger.sim;var source=m.town(1);
            int units=levy?50:20;
            var action=levy?Decree.Action.DEMAND:Decree.Action.SUPPORT;
            String key=levy?"tax":"aid";
            check(Manors.appoint(m,1,source,17),"supplier");
            source.local.grain=150;
            check(Decree.request(m,source,action,levy?0:2,units).apply(m,1).isEmpty(),"issue "+key);
            m.turn++;source.writ.step(m,source);
            check(source.writ.state==Writ.State.ROAD&&source.local.grain==150-units,"dispatch "+key);
            Function<JsonObject,JsonObject> account=o->o.getAsJsonArray("towns").get(levy?0:1)
                .getAsJsonObject().getAsJsonObject("accounts");
            invalidFrontier("roadMissing"+key,change(ledger,"History",o->account.apply(o).remove(key)));
            invalidFrontier("roadAmount"+key,change(ledger,"History",o->
                account.apply(o).getAsJsonObject(key).addProperty("amount",units-1)));
            check(Manors.appoint(m,1,source,25),"governor changed after dispatch");
            if(levy)m.realms[1].grain=343;
            m=Ledger.read(nbt(ledger)).sim;
            m.turn+=2;
            var target=m.town(levy?1:2);
            target.accounts.step(m,target);
            if(levy){
                check(m.town(1).writ.completed==7&&target.accounts.tax.remaining()==43,"partial receipt");
                ledger.sim=m;
                invalidFrontier("roadWrongReceipt",change(ledger,"History",o->first(o).getAsJsonObject("writ")
                    .addProperty("completed",0)));
                m=Ledger.read(nbt(ledger)).sim;
                m.realms[1].grain-=50;target=m.town(1);
            }
            target.accounts.step(m,target);target.accounts.step(m,target);
            check(m.town(1).writ.completed==units&&!m.town(1).writ.open()&&
                (levy?m.realms[1].grain==343:target.relief==1),"one settlement "+key);
        }
        var book=sample();var t=book.sim.town(1);
        t.stage=3;t.made=2;t.cursor=2;t.hold=Expanse.OBSTRUCTED;
        check(Ledger.read(nbt(book)).sim.town(1).expansionPaused(),"blocked town kept its stop");
        invalidFrontier("roadMissingHold",change(book,"History",o->first(o).remove("hold")));
        invalidFrontier("roadNullHold",change(book,"History",o->first(o).add("hold",JsonNull.INSTANCE)));
        t.stage=1;t.made=t.cursor=0;t.hold=Expanse.OPEN;t.surveyed=false;t.frozen=true;t.reroutes=1;
        check(Ledger.read(nbt(book)).sim.town(1).awaitingSite(),"intact site request");
        for(String name:List.of("reroutes","frozen"))
            invalidFrontier("roadMissing"+name,change(book,"History",o->first(o).remove(name)));
        invalidFrontier("roadNoClock",change(book,"History",o->o.remove("clock")));
        say("MIG-02 active mandates, held work, unsited camp and frontier clock");
    }
    private void promiseFields()throws Exception{
        var book=sample();var m=book.sim;var town=m.town(1);
        check(Manors.appoint(m,1,town,17),"original governor at dispatch");
        town.accounts.supply(m,town,1,20);
        check(Manors.appoint(m,1,town,25),"new governor before first save");
        for(boolean legacy:new boolean[]{true,false}){
            var raw=legacy?edited(book,"History",o->{preGovernment(o);o.addProperty("edition",19);}):nbt(book);
            var restored=Ledger.read(nbt(Ledger.read(raw)));
            var sim=restored.sim;var t=sim.town(1);
            sim.turn=88;
            check(Decree.request(sim,t,Decree.Action.RECALL,0,0).apply(sim,1).isEmpty()&&t.accounts.aid.returned==20,
                "voluntary recall after migration");
            var replay=Ledger.read(nbt(restored)).sim;var site=replay.town(1);
            replay.turn=89;site.accounts.step(replay,site);site.accounts.step(replay,site);
            var peers=replay.realms[1].peers;
            check(peers.find(17).trust==(legacy?42:16)&&peers.find(25).trust==(legacy?26:52),
                "legacy current governor or original recipient, legacy="+legacy);
        }
        invalidFrontier("missingPromisedTo",change(book,"History",o->
            first(o).getAsJsonObject("accounts").getAsJsonObject("aid").remove("promisedTo")));
        for(String bad:List.of("null","-2","18","9001"))
            invalidFrontier("badPromisedTo"+bad,change(book,"History",o->
                first(o).getAsJsonObject("accounts").getAsJsonObject("aid").add("promisedTo",JsonParser.parseString(bad))));
        say("GOV-01 MIG-02 voluntary recall after a change of governor, old and new waybills PASS");
    }
    private void waybillFields()throws Exception{
        var book=sample();var m=book.sim;var town=m.town(1);
        check(Manors.appoint(m,1,town,17),"waybill recipient");
        town.accounts.owed=10;town.accounts.levy(m,town,10);
        town.accounts.supply(m,town,1,20);
        for(int edition:new int[]{9,10,11,Expanse.EDITION}){
            Consumer<JsonObject> format=o->{
                if(edition<Expanse.GOVERNMENT_EDITION)oldAccounts(o,edition);
                var accounts=first(o).getAsJsonObject("accounts");
                // v9 had no donor. v10 wrote zero for royal aid and tax.
                if(edition==9)for(String key:List.of("aid","tax"))accounts.getAsJsonObject(key).remove("donor");
                if(edition==10)accounts.getAsJsonObject("aid").addProperty("donor",0);
            };
            var restored=Ledger.read(nbt(Ledger.read(edited(book,"History",format)))).sim;
            var t=restored.town(1);var a=t.accounts;var lord=restored.realms[1].peers.find(17);
            int donor=edition>=11?9:0;
            check(a.tax.donor==0&&a.aid.donor==donor&&a.aid.remaining()==20&&a.tax.remaining()==10,
                "original consignments v"+edition);
            restored.turn=89;a.step(restored,t);a.step(restored,t);
            check(a.aid.received==20&&a.tax.received==10&&t.local.grain==40&&restored.realms[1].grain==54&&
                lord.memories.size()==1&&lord.memories.get(0).peer==donor&&lord.trust==(donor==9?64:52),
                "one delivery and correct trust v"+edition);
            if(edition>=10)for(String key:List.of("aid","tax")){
                invalidFrontier("missingDonor"+edition+key,change(book,"History",format.andThen(o->
                    first(o).getAsJsonObject("accounts").getAsJsonObject(key).remove("donor"))));
                invalidFrontier("nullDonor"+edition+key,change(book,"History",format.andThen(o->
                    first(o).getAsJsonObject("accounts").getAsJsonObject(key).add("donor",JsonNull.INSTANCE))));
            }
        }
        say("GOV-01 MIG-02 waybills v9/v10/v11/current, explicit zero, named donor and original files intact");
    }
    private static JsonObject pair(JsonObject root){
        return root.getAsJsonObject("diplomacy").getAsJsonArray("pairs").get(0).getAsJsonObject();
    }
    private static JsonObject firstHouse(JsonObject root){return root.getAsJsonArray("annals").get(1).getAsJsonObject();}
    private void royalFields()throws Exception{
        var book=sample();var m=book.sim;
        var king=m.realms[1].peers.find(9);
        king.remember(m,Peerage.Deed.AID,0,Peerage.Source.PERSONAL);
        var legacy=edited(book,"History",o->{preGovernment(o);o.addProperty("edition",16);});
        var read=Ledger.read(legacy);
        var title=read.sim.annals[1].latest();
        check(title.at==87&&title.how==Annals.Accession.LEGACY&&read.sim.annals[1].reigns.size()==1,"old incumbent only");
        var old=read.sim.realms[1].peers.find(9);
        check(old.legacyMemories==1&&old.memories.get(0).source==null&&old.recall().contains("未载"),"no invented office");
        String prior=BookIO.JSON.toJson(old.memories);
        var restored=Ledger.read(nbt(read)).sim;
        old=restored.realms[1].peers.find(9);
        check(BookIO.JSON.toJson(old.memories).equals(prior),"exact prior memory preserved");
        for(int n=0;n<4;n++)old.remember(restored,Peerage.Deed.AID,0,Peerage.Source.PERSONAL);
        check(old.legacyMemories==0&&old.memories.size()==4&&old.memories.get(0).office==Peerage.Office.KING,
            "new memories displace old ones without adding a fifth");
        var order=new Diplomacy.Order(1,Diplomacy.Action.OPEN,m.turn,0,9,0);
        check(m.diplomacy.sign(m,order)==Diplomacy.Result.OK&&m.expanded(1,1),"campaign record sample");
        var valid=Ledger.read(nbt(book)).sim;
        check(valid.diplomacy.pair(1,0).pending.id==1&&valid.annals[1].events.size()==1,"valid royal record");
        invalidFrontier("lostDynasty",change(book,"History",o->o.remove("annals")));
        invalidFrontier("lostDiplomacy",change(book,"History",o->o.remove("diplomacy")));
        invalidFrontier("oldEditionNewData",change(book,"History",o->o.addProperty("edition",16)));
        invalidFrontier("futureDynasty",change(book,"History",o->firstHouse(o).addProperty("version",999)));
        invalidFrontier("futurePact",change(book,"History",o->o.getAsJsonObject("diplomacy").addProperty("version",999)));
        invalidFrontier("lostRuler",change(book,"History",o->firstHouse(o).getAsJsonArray("reigns").remove(0)));
        invalidFrontier("wrongRuler",change(book,"History",o->firstHouse(o).getAsJsonArray("reigns").get(0)
            .getAsJsonObject().addProperty("who",17)));
        invalidFrontier("invalidRulerName",change(book,"History",o->firstHouse(o).getAsJsonArray("reigns").get(0)
            .getAsJsonObject().addProperty("name","§a")));
        invalidFrontier("lostTerm",change(book,"History",o->pair(o).getAsJsonObject("pending").remove("action")));
        invalidFrontier("lostOffer",change(book,"History",o->pair(o).remove("pending")));
        invalidFrontier("otherPair",change(book,"History",o->pair(o).addProperty("high",8)));
        invalidFrontier("falseSignature",change(book,"History",o->pair(o).getAsJsonObject("pending").addProperty("recipient",17)));
        invalidFrontier("missingOffice",change(book,"History",o->o.getAsJsonArray("realms").get(1).getAsJsonObject()
            .getAsJsonObject("peers").getAsJsonArray("members").get(0).getAsJsonObject().getAsJsonArray("memories")
            .get(0).getAsJsonObject().remove("office")));
        invalidFrontier("missingEvent",change(book,"History",o->firstHouse(o).getAsJsonArray("events")
            .get(0).getAsJsonObject().remove("kind")));
        invalidFrontier("eventOverflow",change(book,"History",o->{
            var events=firstHouse(o).getAsJsonArray("events");
            for(int i=0;i<Annals.EVENTS;i++)events.add(events.get(0).deepCopy());
        }));
        say("GOV-03 old edition 16 and 15 malformed royal records PASS "+count);
    }
    private static JsonObject grain(JsonObject root){
        return first(root).getAsJsonArray("loads").get(0).getAsJsonObject();
    }
    private void cargoFields()throws Exception{
        var l=sample();var t=l.sim.town(1);t.made=t.stage=2;
        l.sim.harvested(t,1);l.sim.occupy(t,2);
        for(String name:List.of("job","source","owner","amount","state"))
            invalidFrontier("missingLot"+name,change(l,"History",o->grain(o).remove(name)));
        invalidFrontier("lostLots",change(l,"History",o->first(o).remove("loads")));
        invalidFrontier("emptyLane",change(l,"History",o->first(o).getAsJsonArray("loads").remove(1)));
        invalidFrontier("badLotSize",change(l,"History",o->grain(o).addProperty("amount",3)));
        invalidFrontier("nullOwner",change(l,"History",o->grain(o).add("owner",JsonNull.INSTANCE)));
        invalidFrontier("badLotOwner",change(l,"History",o->grain(o).addProperty("owner",8)));
        invalidFrontier("badLotPhase",change(l,"History",o->grain(o).addProperty("state","REPAID")));
        invalidFrontier("spuriousPayment",change(l,"History",o->grain(o).addProperty("state","RECEIVED")));
        invalidFrontier("lotWrongVersion",change(l,"History",o->o.addProperty("edition",2)));
        check(Ledger.read(nbt(l)).sim.town(1).loads[0].needsTransfer(2),"intact load still pending");
        say("CP3 storage corruption checks PASS "+count);
    }
    private void marchFields()throws Exception{
        var l=travelling();var t=l.sim.town(1);t.representativeLosses=4;
        t.migrantIds[0]=new UUID(704,17);t.migrantHealth[0]=8.75f;
        for(String name:List.of("representativeLosses","migrantIds","migrantHealth"))
            invalidFrontier("noMarch"+name,change(l,"History",o->first(o).remove(name)));
        // Each input keeps its own directory across all server processes.
        // The assertion count changes when the on-disk sample already exists.
        var masks=Map.of("negative","-1","outside","8","fraction","2.5","overflow","4294967297",
            "null","null","boolean","true","string","\"2\"");
        for(var item:masks.entrySet()){
            String label="marchMask-"+item.getKey();
            invalidFrontier(label,change(l,"History",o->first(o).add("representativeLosses",JsonParser.parseString(item.getValue()))));
        }
        invalidFrontier("injuryNoId",change(l,"History",o->first(o).getAsJsonArray("migrantIds").set(0,JsonNull.INSTANCE)));
        invalidFrontier("shortMarch",change(l,"History",o->first(o).getAsJsonArray("migrantHealth").remove(5)));
        invalidFrontier("injuryString",change(l,"History",o->first(o).getAsJsonArray("migrantHealth").set(0,new JsonPrimitive("8.75"))));
        invalidFrontier("deadMarch",change(l,"History",o->first(o).addProperty("representativeLosses",1)));
        invalidFrontier("ghostMarch",change(l,"History",o->first(o).addProperty("stage",1)));
        invalidFrontier("wrongMarchEdition",change(l,"History",o->o.addProperty("edition",3)));
        invalidFrontier("twoSeats",change(l,"History",o->{
            var seats=first(o).getAsJsonArray("migrantIds");seats.set(1,seats.get(0));
            first(o).getAsJsonArray("migrantHealth").set(1,new JsonPrimitive(14));
        }));
        var clean=Ledger.read(nbt(l)).sim.town(1);
        check(clean.representativeLosses==4&&clean.escortLosses==1&&clean.matches(0,t.migrantIds[0])&&
            clean.migrantHealth[0]==8.75f,"known injured survivor");
        say("CP4 convoy storage checks PASS "+count);
    }
    private void faults()throws Exception{
        Path empty=Files.createDirectory(sandbox.resolve("fresh"));
        var db=storage(empty);
        var first=BookIO.open(db,empty,Ledger.KEY,Ledger::read,Ledger::new);
        check(first!=null&&first.sim.turn==0&&first.sim.towns.isEmpty(),"new world can initialize");
        first.sim=sample().sim;first.setDirty();db.save();
        var again=BookIO.open(storage(empty),empty,Ledger.KEY,Ledger::read,Ledger::new);
        check(again.sim.turn==87&&again.sim.towns.size()==2,"new and saved values distinguished");
        for(int order:new int[]{101,-1}){
            Ledger bad=sample();bad.sim.town(2).order=order;
            invalidFrontier("order"+order,zip(nbt(bad)));
        }
        var unknown=sample();unknown.sim.edition++;
        invalidFrontier("future",zip(nbt(unknown)));
        invalidFrontier("missingVersion",change(sample(),"History",o->o.remove("edition")));
        invalidFrontier("missingClock",change(sample(),"History",o->o.remove("turn")));
        invalidFrontier("missingOrders",change(sample(),"History",o->o.getAsJsonArray("towns").get(0).getAsJsonObject().remove("order")));
        invalidFrontier("role",change(sample(),"History",o->o.getAsJsonArray("realms").get(2).getAsJsonObject().addProperty("id",5)));
        var broken=nbt(sample());broken.putByteArray("History",new byte[]{123,125});
        invalidFrontier("emptyJson",zip(broken));
        broken=nbt(sample());broken.remove("EditsState");invalidFrontier("halfClaims",zip(broken));
        broken=nbt(sample());broken.remove("FirstGrowth");invalidFrontier("noProtection",zip(broken));
        var cargo=sample();var trip=new Expanse.Journey();
        trip.id=4;trip.house=1;trip.role=2;trip.base=1;trip.amount=20;trip.start=84;trip.arrival=86;trip.finish=89;
        trip.lostMask=1;trip.load=20;cargo.sim.journeys.add(trip);
        invalidFrontier("missingCrewLoss",change(cargo,"History",o->o.getAsJsonArray("journeys").get(0).getAsJsonObject().remove("lostMask")));
        invalidFrontier("inconsistentCrew",change(cargo,"History",o->o.getAsJsonArray("journeys").get(0).getAsJsonObject().addProperty("base",55)));
        var valid=zip(nbt(sample()));
        invalidFrontier("truncated",cut(valid,valid.length/2));
        invalidFrontier("emptyFile",new byte[0]);
        invalidFrontier("missingFooter",cut(valid,valid.length-1));
        invalidCourt("cutJustice",cut(zip(nbt(cases())),12));
        invalidCourt("futureJustice",change(cases(),"Cases",o->o.addProperty("edition",Justice.EDITION+1)));
        var version1=edited(cases(),"Cases",o->{
            o.addProperty("edition",1);
            for(var item:o.getAsJsonArray("runners"))item.getAsJsonObject().remove("monarch");
            for(var item:o.getAsJsonArray("letters")){
                item.getAsJsonObject().remove("monarch");item.getAsJsonObject().remove("defending");
            }
        });
        var verdicts=CourtBook.load(version1).law;
        check(verdicts.edition==Justice.EDITION&&verdicts.peek(OWNER,1).debt==1&&verdicts.waiting(OWNER,5)==1&&
            verdicts.letters.size()==1&&verdicts.letters.get(0).monarch==0,"preserve old cases without inferring regicide");
        invalidCourt("impossibleVictim",change(cases(),"Cases",o->o.getAsJsonArray("letters").get(0)
            .getAsJsonObject().addProperty("monarch",16)));
        invalidCourt("missingLaw",change(cases(),"Cases",o->o.remove("people")));
        invalidCourt("badLoyalty",change(cases(),"Cases",o->o.getAsJsonObject("people")
            .getAsJsonObject(OWNER.toString()).getAsJsonObject("houses").getAsJsonObject("1").addProperty("loyalty",101)));
        invalidCourt("emptyLaw",zip(new CompoundTag()));
        invalidCourt("missingWrit",change(cases(),"Cases",o->o.getAsJsonObject("people")
            .getAsJsonObject(OWNER.toString()).getAsJsonObject("houses").getAsJsonObject("1")
            .getAsJsonObject("seals").getAsJsonObject("3").remove("writ")));
        invalidCourt("badWitness",change(cases(),"Cases",o->o.getAsJsonArray("runners").get(0).getAsJsonObject().remove("eyes")));
        var census=nbt(new Census());census.remove("Beds");
        reject("missingBeds",zip(census),Census.KEY,Census::read,Census::new);
        reject("cutCensus",cut(zip(nbt(new Census())),10),Census.KEY,Census::read,Census::new);
        var badIndex=nbt(new Census());badIndex.putString("Residents","invalid list");
        reject("badIndex",zip(badIndex),Census.KEY,Census::read,Census::new);
        say("CP1 isolated storage, absent, malformed, future, partial and truncated inputs PASS "+count);
    }
    private Path file(String key){return dir.resolve(key+".dat");}
    private void install(String key,byte[] bytes)throws IOException{
        Files.write(file(key),bytes,StandardOpenOption.CREATE_NEW);
        Files.write(sandbox.resolve(key+".expected"),bytes,StandardOpenOption.CREATE_NEW);
    }
    private Watch activate()throws Exception{
        var atlas=Site.chart(w);
        put(atlas,"home",true);
        put(atlas,"sites",List.of(new Site(0,0,0,80,0,0)));
        Path mark=dir.resolve("dragonhold.guard");
        if(Files.notExists(mark))Files.write(mark,new byte[672*672/8],StandardOpenOption.CREATE_NEW);
        var constructor=Watch.class.getDeclaredConstructor(ServerLevel.class);
        constructor.setAccessible(true);
        var watch=constructor.newInstance(w);
        var live=Watch.class.getDeclaredField("live");live.setAccessible(true);live.set(null,watch);
        return watch;
    }
    void blocked(int pass,boolean all,boolean blockedBackup)throws Exception{
        reopening=pass>0;
        if(!all&&!blockedBackup)fieldTypes(false);
        if(pass==0){
            if(!all&&!blockedBackup)faults();
            Ledger ledger=sample();if(all)ledger.sim.town(2).order=101;
            if(blockedBackup){
                ledger.sim.town(2).cursor=-1;
                Files.createFile(dir.resolve("dragonkingdoms-recovery"));
            }
            install(Ledger.KEY,zip(nbt(ledger)));
            install(CourtBook.KEY,blockedBackup?zip(nbt(cases())):all?change(cases(),"Cases",o->o.addProperty("edition",999)):
                change(sovereign(true),"Cases",o->crown(o).addProperty("revolt","tru")));
            byte[] census=zip(nbt(new Census()));
            install(Census.KEY,all?cut(census,15):census);
        }
        var x=new FrontierWorld(a);var watch=activate();x.watch=watch;
        check(Watch.court(w)==null&&Watch.border(w)==null,"no court or default-loyalty frontier");
        check((CourtBook.get(w)==null)==!blockedBackup,"only readable judiciary remains");
        check((Ledger.get(w)==null)==(all||blockedBackup)&&(Census.get(w)==null)==all,"other lookup results");
        a.hero.messages.clear();
        for(int k=0;k<6;k++){
            a.tableTime(12000+100*k);
            x.dispatch();
            Frontier.touched(w,new BlockPos(X,Y,Z),Blocks.STONE.defaultBlockState(),true);
            w.getDataStorage().save();
        }
        check(a.hero.messages.size()==2,"one warning per player");
        String report=String.join(" ",a.hero.messages);
        check(report.contains((blockedBackup?Ledger.KEY:CourtBook.KEY)+".dat")&&report.contains("派遣")&&report.contains("暂停"),"player sees affected systems");
        if(all)check(report.contains(Ledger.KEY+".dat")&&report.contains(Census.KEY+".dat"),"all failed files identified");
        for(String key:List.of(Ledger.KEY,CourtBook.KEY,Census.KEY)){
            check(Arrays.equals(Files.readAllBytes(file(key)),Files.readAllBytes(sandbox.resolve(key+".expected"))),"original on disk "+key);
        }
        say("CP1 blocked session "+pass+" all="+all+" blockedBackup="+blockedBackup+" bytes unchanged, no default authority, one warning");
    }
    void sites(int pass)throws Exception{
        var x=new FrontierWorld(a);x.prepare(X,Z,4);x.prepare(X+64,Z,4);
        int limit=Charter.plan(town(1,0)).phases.get(1).size();
        if(pass==0){
            x.terrain();
            for(int col=35;col<=95;col++)for(int row=-31;row<=31;row++)
                w.setBlock(x.at(col,-1,row),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
            var bad=sample();
            bad.sim.town(1).cursor=-1;
            bad.sim.towns.add(town(3,limit));bad.sim.towns.add(town(4,1_000_000));
            bad.sim.town(4).frozen=true;bad.sim.town(4).reason="玩家施工";
            bad.sim.towns.add(town(5,0));bad.sim.towns.add(town(6,0));
            install(Ledger.KEY,change(bad,"History",o->{
                var towns=o.getAsJsonArray("towns");
                towns.get(4).getAsJsonObject().addProperty("cursor",4294967296L);
                towns.get(5).getAsJsonObject().addProperty("cursor",-0.5);
            }));
        }
        a.tableTime(12600+pass*120);x.hero.moveTo(X+45,Y,Z+14,0,0);
        x.watch=activate();x.f=x.watch.frontier;
        check(x.f!=null&&x.watch.court!=null,"only bad sites held");
        x.m=x.f.sim;x.town=x.m.town(1);
        var one=x.town;var two=x.m.town(2);
        int cursor=two.cursor;
        check(pass==0||cursor>0,"other town made persistent progress");
        check(one.cursor==-1&&x.m.town(3).cursor==limit&&x.m.town(4).cursor==1_000_000,"no clamping or advancing");
        for(int k:new int[]{1,3,4,5,6}){
            var t=x.m.town(k);var bp=Charter.plan(t);
            check(t.invalidWork()&&t.delayReason().contains("越界"),"job hold reason");
            check(!x.f.works.reopen(t,bp,w.getGameTime()),"not automatically resumed");
            x.f.works.advance(t,bp);
        }
        var before=x.visible();
        check(before.town(1).invalidWork()&&before.town(4).delayReason().contains("越界"),"map work status");
        var plan=Charter.plan(one);var step=plan.phases.get(1).get(0);
        var first=Charter.base(one).at(step.x(),step.y(),step.z());
        var unchanged=w.getBlockState(first);
        for(int i=0;i<2;i++)x.f.buildNext(w.getGameTime());
        check(two.cursor>cursor&&one.cursor==-1&&w.getBlockState(first)==unchanged,"healthy site advanced independently");
        a.hero.messages.clear();x.dispatch();x.dispatch();
        check(a.hero.messages.stream().anyMatch(m->m.contains(one.name)&&m.contains("工序编号越界")),"work site warning");
        x.f.changed();w.getDataStorage().save();w.getDataStorage().save();
        var persisted=NbtIo.readCompressed(file(Ledger.KEY).toFile()).getCompound("data");
        var jobs=JsonParser.parseString(new String(persisted.getByteArray("History"),StandardCharsets.UTF_8))
            .getAsJsonObject().getAsJsonArray("towns");
        check(jobs.get(4).getAsJsonObject().get("cursor").toString().equals("4294967296")
            &&jobs.get(5).getAsJsonObject().get("cursor").toString().equals("-0.5"),"raw progress survived disk save");
        Path recovery=dir.resolve("dragonkingdoms-recovery");
        try(var stream=Files.list(recovery)){
            var files=stream.toList();
            check(files.size()==1&&Arrays.equals(Files.readAllBytes(files.get(0)),Files.readAllBytes(sandbox.resolve(Ledger.KEY+".expected"))),"one byte-exact preserved input");
        }
        say("CP1 sites session "+pass+" held=-1,"+limit+",1000000,4294967296,-0.5 liveCursor="+two.cursor+" backup=1 intact");
    }
    static void verify(Scenario s,String name)throws Exception{
        var test=new BookChecks(s);
        if(name.equals("priorTypes")||name.equals("types")){test.fieldTypes(name.equals("priorTypes"));return;}
        int round=name.charAt(name.length()-1)-'0';
        if(name.startsWith("sites"))test.sites(round);
        else test.blocked(round,name.startsWith("all"),name.startsWith("noBackup"));
    }
}
