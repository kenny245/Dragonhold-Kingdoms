package realm.kingdoms;
import java.util.*;
import java.util.function.IntPredicate;
import static realm.kingdoms.Survey.*;

/** The economy and map have no world or chunk references. One watch = 1,200 active ticks.
 * Randomness is derived from local counters, so saving and reloading cannot reroll an outcome. */
public final class Expanse {
    public static final int OPEN=0,DRAGON=1,OBSTRUCTED=2,PRIVATE=3,ALARM=4,SIEGE=5,CREW=6,TERRAIN=7,UNLOADED=8,INVALID_WORK=9,UNCERTAIN=10;
    public static final String UNCERTAIN_REASON="保护记录不足，暂无法核实";
    public static final int PERIOD=1200, DAY=20, FIRST_EDITION=2,
        GOVERNMENT_EDITION=20, ARMY_EDITION=21, CUSTODY_EDITION=30, HANDOVER_EDITION=31, EDITION=32;
    public static final String[] RANK={"移民队","营地","农庄","工坊","村镇","关寨","城堡"};
    public static final String[] WORK={"移民抵达","设营","垦田","建工坊","筑民居","修城防","建城堡"};
    public static final String[] SEASONS={"播种季","盛夏","丰收季","霜降季"};
    public static final String[] CLIMATES={"旷野","河岸","针叶林","密林","沙地","冷原","荒原","疏林","平原","山地"};
    private static final int[] WOOD={0,20,16,24,36,42,54}, ROCK={0,7,6,13,24,41,74}, FOOD={0,15,8,9,14,16,21};
    public static final int SURVIVAL_GRAIN=6;
    static int price(int rank,int item){
        return switch(item){
            case 1->FOOD[rank];case 2->WOOD[rank];case 3->ROCK[rank];
            default->throw new IllegalArgumentException();
        };
    }
    private static final int[] DURATION={0,1,2,3,4,6,9};
    private static final String[] PREFIX={"橙湾","霜杉","星钟","穗原","青鹿","潮汐","赫日","铁石"};
    private static final String[] STEM={"榆","枫","鹿","铃","蓝","麦","澄","白","杉","鹭","月","风","松","鸣","弦","溪","雾","橡","柏","谷","石","金","林","春"};
    private static final String[][] END={{"坡","原"},{"溪","汀"},{"岗","亭"},{"森","林"},{"泉","井"},{"雪","台"},{"岩","岗"},{"野","洲"},{"田","坡"},{"岭","峰"}};
    // Site keys are geographical. The player always signs orders in the first
    // ledger slot, even when the crown chosen at birth is not Orange.
    public static final class Founding {
        public int house,egg,government,style,population,wealth;
        public Founding(){}
        public Founding(int h,int e,int g,int s,int p,int w){
            house=h;egg=e;government=g;style=s;population=p;wealth=w;
        }
        public boolean valid(){
            return house>=0&&house<8&&egg>=0&&egg<=3&&government>=0&&government<4&&
                style>=0&&style<=7&&population>=0&&population<3&&wealth>=0&&wealth<3;
        }
        public int palette(){return style==0?house:style;}
        boolean same(Founding f){
            return f!=null&&house==f.house&&egg==f.egg&&government==f.government&&
                style==f.style&&population==f.population&&wealth==f.wealth;
        }
    }
    public Founding founding;
    public int original(int h){
        if(founding==null||founding.house==0)return h;
        return h==0?founding.house:h==founding.house?0:h;
    }
    public int capital(int h){return original(h)*3;}
    // The original survey never changes. Store only the titles which have
    // changed hands. A reconquered village keeps its commissioned district.
    public final Map<Integer,Integer> titles=new TreeMap<>();
    // A quotation for a village is void even if the same army retakes it
    // before the player confirms. Keep unrelated routes usable.
    final int[] titleSeals=new int[24];
    boolean controlsHome(int h){return h>=0&&h<8&&!dead(h)&&ownerOf(capital(h))==h;}
    int holder(Hub hub){return ownerOf(capital(hub.house())+hub.type());}
    boolean controlsFarm(int h){
        var farm=realms[h].outfarm;
        return controlsHome(h)&&farm.commissioned()&&ownerOf(farm.district)==h;
    }
    public int ownerOf(int key){
        if(key>=Justice.FRONTIER){
            var t=town(key-Justice.FRONTIER);
            return t==null||t.fallen()?-1:t.occupier;
        }
        Integer awarded=titles.get(key);
        return awarded!=null?awarded:held(key)?0:original(key/3);
    }
    static boolean permanent(int key){return key==0||key>=3&&key<24;}
    boolean transfer(int key,int from,int to){
        if(!permanent(key)||to<0||to>=8||from==to||ownerOf(key)!=from||dead(to))return false;
        titles.put(key,to);titleSeals[key]++;
        Warehouse.custody(this);
        return true;
    }
    public boolean homePost(int post){
        return Army.districtPost(post)&&post/60==original(0)&&founding!=null;
    }
    void found(Founding c){found(c,0);}
    void found(Founding c,long seed){
        if(!c.valid()||founding!=null||turn!=0||!towns.isEmpty())throw new IllegalStateException("Not a new crown");
        founding=c;
        for(var pair:diplomacy.pairs)pair.relation=Crown.foes(original(pair.low),original(pair.high))?
            Diplomacy.Relation.HOSTILE:Diplomacy.Relation.NORMAL;
        for(var r:realms){
            int h=original(r.id);
            // The player already receives the selected item from Accession.
            if(c.egg>0&&r.id!=0)r.guardian=new Guardian(1+noise(seed^0x7cb537bc9a31f25dL*(h+1),3));
            r.government=r.id==0?Government.values()[c.government]:switch(h){
                case 2,5->Government.MERCHANT_REPUBLIC;
                case 1,7->Government.MILITARIST;
                case 4,6->Government.PIONEER;
                default->Government.FEUDAL;
            };
            int bonus=r.id==0?c.wealth-1:0;
            r.home=r.id==0?24+8*c.population:30+h%6;
            r.men=13+h%3;
            r.grain=80+(h==3?32:0)+bonus*20;
            r.wood=76+(h==1||h==4?22:0)+bonus*18;
            r.stone=45+(h==2||h==7?18:0)+bonus*12;
            r.treasury=42+bonus*20;
            annals[r.id]=new Annals(r,0,false);
        }
    }
    public int edition=EDITION,turn=0,remainder,cycle=0;
    public boolean charter,continent;
    public Outworks outworks=new Outworks();
    public Convoys convoys=new Convoys();
    public long clock=-1;
    public Realm[] realms=new Realm[8];
    Annals[] annals=new Annals[8];
    Diplomacy diplomacy=new Diplomacy();
    Army army=new Army();
    public List<Town> towns=new ArrayList<>();
    public List<Battle> wars=new ArrayList<>();
    public List<Journey> journeys=new ArrayList<>();
    public List<Line> log=new ArrayList<>();
    public Set<Integer> rejected=new TreeSet<>();
    public int travelled,completed,claimed,fought,taken,deserted,recovered,shipments,drakes,agreed;
    public int nextWar=1,nextJourney=1,withdrawn;
    public String lastBattle="",lastCost="",lastDelivery="";
    public int emigrants;
    // Derived from the separate personal ledger on the server every tick.
    private transient int loyalty=72;
    private transient Mandate mandate=Mandate.ELIGIBLE;
    public void govern(int level,boolean uprising){
        loyalty=clip(level,0,100);mandate=Mandate.assess(loyalty,uprising);
    }
    public Mandate mandate(){return mandate;}
    public boolean accepts(){return mandate==Mandate.ELIGIBLE;}
    public boolean rebelling(){return mandate==Mandate.REVOLT;}
    private void migration(){
        if(loyalty>=42&&!rebelling()||turn%3!=0)return;
        Realm r=realms[0];
        Town origin=null;
        for(Town t:towns)if(t.occupier==0&&t.stage>0&&t.residents>3&&(origin==null||origin.residents<t.residents))origin=t;
        if(origin!=null)origin.residents--;
        else if(r.home>12)r.home--;
        else return;
        emigrants++;
        if(emigrants==1||emigrants%3==0)note(0,-1,4,origin,"民心不安，"+(origin==null?Crown.of(original(0)).places()[0]:origin.name)+"有居民携物离乡");
    }
    public final Stewardship steward=new Stewardship();
    public Expanse(){
        for(int i=0;i<8;i++)realms[i]=new Realm(i);
        for(var realm:realms)annals[realm.id]=new Annals(realm,turn,false);
    }
    // Stamps store turn + 1. Old ledgers have no stamps or fallen posts.
    public boolean dead(int h){return h>0&&h<8&&realms[h].extinct!=0;}
    public boolean held(int site){
        if(site!=0&&(site<3||site>=24))return false;
        int h=original(site/3);
        return h>0&&h<8&&(dead(h)||site%3==0&&realms[h].capitalLost!=0);
    }
    // Tick-local observation only: an unloaded square cannot accrue a second
    // of real occupation. Offline forces still use the strategic combat model.
    transient final Set<Integer> observedSquares=new HashSet<>();
    boolean atStandard(int site){return continent&&observedSquares.contains(site);}
    boolean combatants(int a,int b){
        return a>=0&&a<8&&b>=0&&b<8&&a!=b&&foes(a,b)&&(a!=0&&b!=0||diplomacy.declared(a+b));
    }
    boolean militaryTitle(int key,int from,int to){
        if(!continent||!combatants(to,from))return false;
        if(key>=Justice.FRONTIER){
            var t=town(key-Justice.FRONTIER);
            if(t==null||t.occupier!=from||t.made<1||!t.surveyed||t.fallen()||t.invalidWork())return false;
            var battle=contest(t.id);
            if(battle!=null){
                if(battle.defender!=from||battle.attacker!=to||battle.remaining(0)==0||turn<battle.arrival)return false;
                if(battle.marchId>0){
                    var e=army.mission(battle.marchId);
                    if(e==null||e.stage!=Expedition.Stage.CONTACT||!e.goal.current(this)||e.ready()==0)return false;
                    e.claimTown(this,t);
                    afterTownLoss(from);
                    return true;
                }else{
                    battle.normalize();account(battle);
                    wars.remove(battle);realms[to].peace=turn+27;
                    realms[from].peace=turn+15;
                    aftermath(battle,t,t.name+" · "+banner(to)+" · "+StatusNote.of(StatusNote.Code.BANNER_CAPTURED).server(),battle.costLine());
                }
            }
            occupy(t,to);t.order=Math.min(t.order,42);t.paint=-2;t.progress=0;t.peace=turn+39;taken++;
            afterTownLoss(from);
            return true;
        }
        if(!permanent(key)||ownerOf(key)!=from)return false;
        var siege=army.assaulting(key);
        if(siege!=null&&siege.house==to&&siege.stage==Expedition.Stage.CONTACT&&siege.ready()>0&&siege.goal.current(this))
            siege.withdraw(this,Expedition.Result.VICTORY);
        if(key%3==0){
            int nativeHouse=original(key/3);
            if(to==0&&nativeHouse>0&&!dead(nativeHouse)){
                settleCapital(nativeHouse);
                Expedition.prune(this);
                return true;
            }
            if(nativeHouse==to&&to>0&&held(key)){
                var r=realms[to];
                r.capitalLost=r.exile=r.liberation=r.fallenPosts=0;
                titles.remove(key);titleSeals[key]++;convoys.recall(this,key);
                Warehouse.custody(this);
                milestone(r,null,Annals.Kind.RESTORE,"收复王都，王廷迁回");
                return true;
            }
            if(!transfer(key,from,to))return false;
            realms[nativeHouse].sovereigntyRevision++;realms[nativeHouse].fallenPosts=0;
            realms[nativeHouse].liberation=0;
            convoys.recall(this,key);
        }else if(!transfer(key,from,to))return false;
        taken++;
        return true;
    }
    private void afterTownLoss(int from){
        if(from>0&&realms[from].capitalLost!=0)reconcile(realms[from],false);
        Expedition.prune(this);
    }
    boolean canShelter(Town t,int h){
        return t!=null&&t.occupier==h&&t.stage>0&&t.facilities()>0&&!t.blockedCamp()&&!t.awaitingSite()&&!t.invalidWork();
    }
    boolean besiegeable(Town t){
        return t!=null&&t.occupier>0&&canShelter(t,t.occupier)&&
            (t.facilities()>=2||realms[t.occupier].capitalLost!=0);
    }
    private Town refuge(int h){
        Town best=null;
        for(var t:towns)if(canShelter(t,h)&&(best==null||t.facilities()>best.facilities()||
            t.facilities()==best.facilities()&&t.id<best.id))best=t;
        return best;
    }
    // Render on the receiving client. The historic prose remains readable
    // without requiring a language pack in offline simulation tools.
    record Bulletin(int house,StatusNote.Code code,int site,String place){}
    transient final List<Bulletin> announcements=new ArrayList<>();
    private void milestone(Realm r,Town t,Annals.Kind kind,String what){
        int h=r.id;
        annals[h].treaty(turn,0,kind,++r.sovereigntyRevision,0);
        annals[0].treaty(turn,h,kind,r.sovereigntyRevision,0);
        String text=banner(h)+what;
        note(0,h,3,t,text);
        var code=switch(kind){
            case FALL->StatusNote.Code.BANNER_FALL;
            case EXTINCTION->StatusNote.Code.BANNER_EXTINCT;
            case RESTORE->StatusNote.Code.BANNER_RESTORED;
            case EXILE->StatusNote.Code.BANNER_EXILE;
            default->throw new IllegalArgumentException("Not a change of court");
        };
        announcements.add(new Bulletin(h,code,-1,t==null?"":t.name));
    }
    // Eight possible places at the unbuilt seat, staffed from the same
    // remaining strength as the strategic defence. No second pool of men.
    int rallyPosts(int h){
        if(h<=0||h>=8||capital(h)!=0||!controlsHome(h))return 0;
        int men=realms[h].men-army.mobilized(h);
        for(var b:wars)if(b.marchId==0&&b.attacker==h)men-=b.remaining(0);
        int slots=(1<<Army.PALACE)-1;
        slots&=~realms[h].fallenPosts;
        while(slots!=0&&Integer.bitCount(slots)>men)slots^=Integer.highestOneBit(slots);
        return slots;
    }
    boolean postDown(int h,int post){
        return h>0&&h<8&&post>=0&&post/20==capital(h)&&diplomacy.declared(h)&&
            (realms[h].fallenPosts&(1<<(post%20)))!=0;
    }
    boolean losePost(int h,int post){
        if(h<=0||h>=8||post<0||post/20!=capital(h)||!controlsHome(h)||!diplomacy.declared(h)||postDown(h,post))return false;
        if(capital(h)==0){
            if(post>=Army.PALACE||realms[h].men==0)return false;
            debit(realms[h],1);
        }
        realms[h].fallenPosts|=1<<(post%20);return true;
    }
    boolean captureCapital(int h){
        if(h<=0||h>=8||held(capital(h))||ownerOf(capital(h))!=h||!diplomacy.declared(h))return false;
        settleCapital(h);
        return true;
    }
    // When the occupying power falls, a third crown has not declared war
    // on the player by implication. Restore it, or adjudicate the existing
    // war exactly as for a direct capture. No second fall for exiled courts.
    private void settleCapital(int h){
        var r=realms[h];int key=capital(h);
        titles.remove(key);titleSeals[key]++;convoys.recall(this,key);
        r.fallenPosts=r.liberation=0;
        if(!diplomacy.declared(h)){
            r.capitalLost=r.exile=0;
            milestone(r,null,Annals.Kind.RESTORE,"收复王都，王廷迁回");
        }else{
            if(r.capitalLost==0){
                r.capitalLost=turn+1;
                milestone(r,null,Annals.Kind.FALL,"王都陷落，"+banner(0)+"接管城防");
            }else r.sovereigntyRevision++;
            reconcile(r,false);
        }
        Warehouse.custody(this);
    }
    private void dissolve(Realm r){
        int h=r.id;
        r.extinct=turn+1;r.exile=r.liberation=r.fallenPosts=0;
        // Settling a third-party seat can in turn end another court.
        for(int key:List.copyOf(titles.keySet())){
            if(ownerOf(key)!=h)continue;
            int home=original(key/3);
            if(key%3==0&&home>0&&!dead(home))settleCapital(home);
            else{
                titles.put(key,0);titleSeals[key]++;
                if(key%3==0){realms[home].sovereigntyRevision++;convoys.recall(this,key);}
            }
        }
        Warehouse.custody(this);
        for(int other=0;other<8;other++)if(other!=h)standDown(h,other);
        for(var e:army.marches)if(e.house==h)e.withdraw(this,Expedition.Result.PEACE);
        for(var j:List.copyOf(journeys))if(j.house==h||j.supplier==h&&j.load<0){
            freight(j,town(j.base),"因王国覆灭撤离，注销未入库货物 "+Math.max(0,j.load-j.signed));
            journeys.remove(j);
        }
        for(var t:towns)if(t.occupier==h){
            t.clearMarch(63);
            desert(t,h,"王廷解散");
        }
        diplomacy.dissolve(this,h);
        for(var n:r.peers.members)annals[h].retire(n.id,turn);
        r.peers.members.clear();r.peers.ruler=0;
        var line=r.peers.line;line.heir=line.regent=line.until=0;line.seal++;
        line.report="王国覆灭，王位废止";
        r.men=0;
        // Keep the actual warehouse and its receipts. No mirrored victory grant.
        milestone(r,null,Annals.Kind.EXTINCTION,"灭国 · 王廷解散，原领地由"+banner(0)+"接管，居民和家产保留");
    }
    private void reconcile(Realm r,boolean war){
        int h=r.id;
        if(!diplomacy.declared(h))r.fallenPosts=0;
        if(r.capitalLost==0||dead(h))return;
        Town seat=town(r.exile);
        if(!canShelter(seat,h)){
            seat=refuge(h);
            if(seat==null){dissolve(r);return;}
            r.exile=seat.id;r.liberation=0;
            milestone(r,seat,Annals.Kind.EXILE,"迁都至"+seat.name+"，攻下其余据点可终结王廷");
        }
        // A warning and a full day to intercept. Losing the seat, signing a
        // truce, or standing guard at the palace breaks the counterattack.
        if(!war||ownerOf(capital(h))!=0||!diplomacy.declared(h)||seat.facilities()<2||contest(seat.id)!=null||
            r.defended||r.men-army.mobilized(h)<6||r.grain<12||r.treasury<6||turn+1-r.capitalLost<2*DAY){
            r.liberation=0;return;
        }
        if(++r.liberation==1){
            String s=banner(h)+"从"+seat.name+"整军，一日后反攻旧都。驻守王宫或围攻临时王都可阻止。";
            note(h,0,3,seat,s);announcements.add(new Bulletin(h,StatusNote.Code.BANNER_SORTIE,-1,seat.name));
        }
        if(r.liberation<=DAY)return;
        if(!r.issue(12,0,0,"反攻旧都"))return;
        r.spend(4,6,"反攻军饷");debit(r,3);
        r.capitalLost=r.exile=r.liberation=r.fallenPosts=0;
        titles.remove(capital(h));titleSeals[capital(h)]++;convoys.recall(this,capital(h));
        Warehouse.custody(this);
        milestone(r,seat,Annals.Kind.RESTORE,"收复王都，王廷迁回");
    }
    void reconcile(boolean war){
        for(int h=1;h<8;h++)reconcile(realms[h],war);
        if(!army.marches.isEmpty())Expedition.prune(this);
    }

    public Diplomacy.Relation relation(int a,int b){return diplomacy.relation(a,b);}
    public boolean foes(int a,int b){return !dead(a)&&!dead(b)&&relation(a,b)==Diplomacy.Relation.HOSTILE;}
    public int revision(int a,int b){return diplomacy.revision(a,b);}
    public boolean official(int a,int b){return !dead(a)&&!dead(b)&&diplomacy.permitted(a,b,false);}
    public boolean permitted(int a,int b,boolean essentials){return !dead(a)&&!dead(b)&&diplomacy.permitted(a,b,essentials);}
    /** Physical city names stay fixed, while the ruling crown earns the milestone. */
    public boolean expanded(int city,int slot){
        if(city<0||city>=8)return false;
        int owner=ownerOf(city*3);
        if(!annals[owner].expand(turn,slot))return false;
        note(owner,-1,1,null,Crown.of(city).places()[0]+"第 "+(slot+1)+" 处扩建完工");
        return true;
    }
    /** Royal and local public stores use the same costs, capacity and units. */
    public static class Stores {
        private static final int GRAIN_CAP=350,WOOD_CAP=340,STONE_CAP=330,GOLD_CAP=550;
        // Public balances are available units. A reservation is still physically in
        // the store but is no longer spendable by another order (including meals).
        public int grain,wood,stone,treasury;
        private Map<String,int[]> reserved=new LinkedHashMap<>();
        private Map<String,Long> collection=new LinkedHashMap<>();
        private long serial;
        final Warehouse warehouse=new Warehouse();
        private List<String> receipts=new ArrayList<>();
        public long revision(){return serial;}
        public List<String> history(){return Collections.unmodifiableList(receipts);}
        void record(String reason){
            if(receipts.size()>=24)receipts.remove(0);
            receipts.add(++serial+" "+reason);
        }
        public boolean empty(){return grain==0&&wood==0&&stone==0&&treasury==0&&reserved.isEmpty()&&warehouse.inbox.isEmpty();}
        public String balance(){return "粮 "+grain+"  木 "+wood+"  石 "+stone+"  金 "+treasury;}
        public int amount(int role){
            return switch(role){case 1->grain;case 2->wood;case 3->stone;default->treasury;};
        }
        public int held(int role){
            int total=0;
            if(role>=1&&role<=3)for(int[] batch:reserved.values())total+=batch[role-1];
            return total;
        }
        public int physical(int role){return amount(role)+held(role);}
        boolean reservedRations(String ticket,int amount){
            return amount>0&&Arrays.equals(reserved.get(ticket),new int[]{amount,0,0});
        }
        private boolean enough(int food,int timber,int rock){
            return food>=0&&timber>=0&&rock>=0&&food<=grain&&timber<=wood&&rock<=stone;
        }
        /** One server-thread transaction. A failed withdrawal never mutates a slot. */
        public boolean issue(int food,int timber,int rock,String reason){
            if(!enough(food,timber,rock)||reason==null||reason.isBlank())return false;
            if((food|timber|rock)==0)return true;
            receive(1,-food);receive(2,-timber);receive(3,-rock);
            record(reason+"  粮 -"+food+" 木 -"+timber+" 石 -"+rock);
            return true;
        }
        /** Returns actual intake. The sender must keep the entire unaccepted tail. */
        public int accept(int role,int count,String reason){
            if(role<1||role>4||count<=0||reason==null||reason.isBlank())return 0;
            int accepted=Math.min(room(role),count);
            if(accepted<=0)return 0;
            receive(role,accepted);
            record(reason+"  "+"粮木石金".charAt(role-1)+" +"+accepted);
            return accepted;
        }
        // A single non-redeemable hold secures occupied royal granaries.
        // Original orders remain identifiable and can be resumed on recovery.
        private static final String OCCUPATION="custody/occupation";
        void secure(){
            var old=reserved.remove(OCCUPATION);
            if(old!=null){grain+=old[0];wood+=old[1];stone+=old[2];}
            var escrow=warehouse.exposure(this);
            for(int i=0;i<3;i++)escrow[i]=Math.min(escrow[i],amount(i+1));
            if((escrow[0]|escrow[1]|escrow[2])!=0){
                grain-=escrow[0];wood-=escrow[1];stone-=escrow[2];
                reserved.put(OCCUPATION,escrow);
            }
            serial++;
        }
        boolean blocked(String ticket){
            if(OCCUPATION.equals(ticket))return true;
            Long source=collection.get(ticket);
            if(source==null)return false;
            var bay=warehouse.find(source);
            return bay==null||bay.closed();
        }
        public boolean reserve(String ticket,int food,int timber,int rock){
            if(ticket==null||ticket.isBlank()||ticket.length()>128||OCCUPATION.equals(ticket))return false;
            int[] batch={food,timber,rock},prior=reserved.get(ticket);
            if(prior!=null)return Arrays.equals(prior,batch);
            if((food|timber|rock)==0||!enough(food,timber,rock))return false;
            grain-=food;wood-=timber;stone-=rock;
            reserved.put(ticket,batch);
            record("预留 "+ticket+"  粮 "+food+" 木 "+timber+" 石 "+rock);
            return true;
        }
        boolean canCollect(String ticket,Warehouse.Bay bay){
            return !blocked(ticket)&&stocked(bay,reserved.get(ticket),ticket);
        }
        boolean stocked(Warehouse.Bay bay,int[] need,String ticket){
            if(need==null||bay==null||bay.closed()||!warehouse.bays.contains(bay))return false;
            for(int i=1;i<=3;i++)if(need[i-1]+bound(bay.at,i,ticket)>warehouse.at(this,bay,i))return false;
            return true;
        }
        boolean boundTo(String ticket,long at){return ticket!=null&&Objects.equals(collection.get(ticket),at);}
        boolean heldSource(String ticket,java.util.function.LongPredicate locked){
            var source=collection.get(ticket);
            return source!=null&&locked.test(source);
        }
        boolean bind(String ticket,Warehouse.Bay bay){
            if(!canCollect(ticket,bay))return false;
            collection.put(ticket,bay.at);return true;
        }
        List<String> claimsAt(long pos){
            return collection.entrySet().stream().filter(e->e.getValue()==pos).limit(12).map(Map.Entry::getKey).toList();
        }
        int[] reservedBatch(String ticket){return reserved.get(ticket);}
        String reservation(String ticket){
            return reserved.containsKey(ticket)?Arrays.toString(reserved.get(ticket)):"-";
        }
        boolean pendingAt(long pos){return collection.containsValue(pos);}
        boolean collectBuilding(String ticket,long source,int wood,int stone){
            if(wood<=0||stone<=0||!ticket.startsWith("build/")||!Objects.equals(collection.get(ticket),source)||
               !Arrays.equals(reserved.get(ticket),new int[]{0,wood,stone}))return false;
            return collect(ticket,"托管代领");
        }
        public boolean collect(String ticket,String reason){
            if(reason==null||reason.isBlank()||blocked(ticket))return false;
            Long source=collection.get(ticket);
            var pledge=reserved.get(ticket);
            if(pledge==null||source==null&&!warehouse.reachable(this,pledge))return false;
            if(source!=null){
                var bay=warehouse.find(source);
                if(bay==null||!canCollect(ticket,bay))return false;
                warehouse.collected(bay,reserved.get(ticket));
                collection.remove(ticket);
            }
            int[] batch=reserved.remove(ticket);
            if(batch==null)return false;
            if(this instanceof Realm r)for(int i=0;i<3;i++)r.fiscal.post(i+1,-batch[i]);
            for(int i=1;i<=3;i++)warehouse.reconcile(this,i);
            record(reason+" "+ticket+"  粮 -"+batch[0]+" 木 -"+batch[1]+" 石 -"+batch[2]);
            return true;
        }
        int bound(long bay,int item){return bound(bay,item,null);}
        int bound(long bay,int item,String except){
            int units=0;
            for(var e:collection.entrySet())if(e.getValue()==bay&&!e.getKey().equals(except))
                units+=reserved.get(e.getKey())[item-1];
            return units;
        }
        void revoke(long bay,int item,int count,int remaining){
            // A forced local removal first displaces that depot's orders,
            // then any unsecured promises. Other bound depots keep their goods.
            int excess=bound(bay,item)-remaining;
            if(excess>0)for(String ticket:new ArrayList<>(collection.keySet())){
                if(collection.get(ticket)!=bay)continue;
                int units=reserved.get(ticket)[item-1];
                if(units==0)continue;
                release(ticket);
                if((excess-=units)<=0)break;
            }
            if(amount(item)>=count)return;
            for(String ticket:new ArrayList<>(reserved.keySet())){
                if(!collection.containsKey(ticket)&&reserved.get(ticket)[item-1]>0)release(ticket);
                if(amount(item)>=count)return;
            }
        }
        public boolean release(String ticket){
            if(OCCUPATION.equals(ticket))return false;
            int[] batch=reserved.remove(ticket);
            if(batch==null)return false;
            collection.remove(ticket);
            grain+=batch[0];wood+=batch[1];stone+=batch[2];
            if(warehouse.occupied())secure();
            record("解订 "+ticket);
            return true;
        }
        // The same bill is used by the budget, the survey and the actual departure.
        // Local upgrades never inherit a discount intended for the opening camp.
        public int costAt(int step,int item){
            int base=price(step,item);
            return step==1&&this instanceof Realm r&&r.government==Government.PIONEER?(4*base+4)/5:base;
        }
        boolean fund(int step){return need(step)==0;}
        void pay(int step){
            if(!issue(costAt(step,1),costAt(step,2),costAt(step,3),WORK[step]))throw new IllegalStateException("Unfunded plan");
        }
        void spend(int role,int quantity,String reason){
            if(role<1||role>4||quantity<0||quantity>amount(role))throw new IllegalStateException("Invalid withdrawal");
            if(quantity==0)return;
            receive(role,-quantity);record(reason+"  "+"粮木石金".charAt(role-1)+" -"+quantity);
        }
        public int need(int step){
            if(grain<costAt(step,1)+SURVIVAL_GRAIN)return 1;
            if(wood<costAt(step,2))return 2;
            if(stone<costAt(step,3))return 3;
            return 0;
        }
        int room(int role){
            return switch(role){case 1->GRAIN_CAP;case 2->WOOD_CAP;case 3->STONE_CAP;default->GOLD_CAP;}-physical(role)-warehouse.incoming(role);
        }
        void receive(int role,int amount){
            if(role<1||role>4||amount>room(role)||amount< -amount(role))throw new IllegalStateException("Invalid balance");
            switch(role){
                case 1->grain+=amount;
                case 2->wood+=amount;
                case 3->stone+=amount;
                default->treasury+=amount;
            }
            if(this instanceof Realm r)r.fiscal.post(role,amount);
            if(amount<0)warehouse.reconcile(this,role);
            // An old unbound pledge may be covering part of a seized bay.
            // Newly received stock can free that pledge for pickup, but must
            // first replace its contribution to the occupation hold.
            if(amount>0&&role<=3&&amount(role)==amount&&!reserved.isEmpty()&&warehouse.occupied())secure();
        }
        boolean valid(){
            if(warehouse==null||serial<0||receipts==null||receipts.size()>24||reserved==null||reserved.size()>1020||
                collection==null||!reserved.keySet().containsAll(collection.keySet())||collection.containsValue(null))return false;
            for(var entry:reserved.entrySet()){
                int[] batch=entry.getValue();
                if(entry.getKey()==null||entry.getKey().isBlank()||entry.getKey().length()>128||
                    batch==null||batch.length!=3||(batch[0]|batch[1]|batch[2])==0)return false;
                for(int n:batch)if(n<0||n>GRAIN_CAP)return false;
            }
            for(int job=1;job<=4;job++)if(amount(job)<0||room(job)<0)return false;
            if(!warehouse.valid(this))return false;
            var escrow=reserved.get(OCCUPATION);
            if(escrow==null&&!warehouse.occupied())return true;
            var locked=warehouse.exposure(this);
            for(int i=1;i<=3;i++){
                int held=escrow==null?0:escrow[i-1];
                if(held!=Math.min(locked[i-1],amount(i)+held)||locked[i-1]>held(i))return false;
            }
            return true;
        }
    }
    public enum Government { FEUDAL, MERCHANT_REPUBLIC, MILITARIST, PIONEER }
    /** One royal egg, never a new one on succession, conquest or a reload.
     * age counts paid husbandry days. Health belongs to the crown ledger, not
     * to the short-lived pair of entities that represents it on the field. */
    public static final class Guardian {
        public static final int HATCH=6,READY=36;
        public int kind,age,lastDay;
        public boolean lost;
        public double vitality=1,knight=1;
        private Guardian(){}
        Guardian(int kind){this.kind=kind;}
        public boolean ready(){return age==READY&&!lost;}
        boolean valid(int day){
            return kind>=1&&kind<=3&&age>=0&&age<=READY&&age<=lastDay&&lastDay<=day&&
                Double.isFinite(vitality)&&Double.isFinite(knight)&&vitality>=0&&knight>=0&&vitality<=1&&knight<=1&&
                lost==(vitality==0||knight==0)&&(age==READY||vitality==1&&knight==1);
        }
        boolean tend(Expanse m,Realm r,boolean deployed){
            int day=m.turn/DAY;
            if(lost||day<=lastDay)return false;
            // Mark even a full-health day. Withdrawing and reloading after an
            // afternoon wound must not grant a second morning's treatment.
            lastDay=day;
            if(deployed||ready()&&vitality==1&&knight==1||m.dead(r.id)||
                m.ownerOf(m.capital(r.id))!=r.id||r.treasury<12||r.men<6)return true;
            int wood=age<HATCH?1:0,grain=age<HATCH?0:2;
            if(!r.fiscal.optional(m,r,grain,wood,0)||!r.issue(grain,wood,0,wood>0?"龙巢保温":"护国龙饲养"))return true;
            if(age<READY)age++;
            else{
                vitality=Math.min(1,vitality+.05);
                knight=Math.min(1,knight+.05);
            }
            return true;
        }
    }
    public static final class Realm extends Stores {
        public Guardian guardian;
        // Missing on old saves. No change to their existing rules or commitments.
        public Government government;
        int stewardId(){return warehouse.inherited?0:id;}
        public int standingLimit(int forts){
            return government==Government.MILITARIST?Math.min(54,18+3*forts):Math.min(45,14+3*forts);
        }
        public int garrisonLimit(Town town){
            // Five local posts and up to ten visiting soldiers fit the fifteen defence seats.
            if(government==null)return Integer.MAX_VALUE;
            int extra=government==Government.FEUDAL?(town.occupier==id&&town.lord!=0?3:2):0;
            return Math.min(10,2+town.facilities()+extra);
        }
        int defenders(Town town){
            int levy=men/3;
            if(government==Government.FEUDAL)levy=Math.min(men,levy+(town.lord!=0?3:2));
            return Math.min(15,levy+town.standing());
        }
        float military(float power){return government==Government.FEUDAL?power*1.125f:power;}
        int stewardInterval(){return government==Government.PIONEER?4:5;}
        int construction(int rate){return government==Government.PIONEER?rate+(rate+2)/4:rate;}
        int freightLimit(){return government==Government.MERCHANT_REPUBLIC?24:18;}
        public int capitalLost,exile,extinct,sovereigntyRevision,liberation,fallenPosts;
        public transient boolean defended;
        public int id,men,home,launches,next,peace,trade,low;
        public int foodNet,woodNet,rockNet,forage,harvest,levy,loss,explored,nextMission,missions,received,damaged,lostCrews;
        public String delivery="";
        public Peerage peers;
        public final Outfarm outfarm=new Outfarm();
        public final Fiscal fiscal=new Fiscal();
        // Gson must run field initializers when loading a pre-1.2.1 treasury.
        private Realm(){}
        Realm(int type){
            id=type;peers=new Peerage(id);
            grain=80+(id==3?32:0);wood=76+(id==1||id==4?22:0);
            stone=45+(id==2||id==7?18:0);men=13+id%3;home=30+id%6;
            treasury=42;next=(id+1)%4;
        }
        private int lastFood=-1,lastWood,lastStone;
        void closeWatch(){
            men=clip(men,0,government==Government.MILITARIST?54:45);home=clip(home,12,48);
            if(lastFood>=0){foodNet=grain-lastFood;woodNet=wood-lastWood;rockNet=stone-lastStone;}
            else foodNet=woodNet=rockNet=0;
            lastFood=grain;lastWood=wood;lastStone=stone;
        }
    }
    /** At most one open lot per local trade. The last receipt stays until
     * that trade works again. Workers are temporary views of these lots. */
    public static final class LocalLoad {
        private static final int LEGACY_UNITS=2;
        public enum State { EMPTY, IN_TRANSIT, FULL, RECEIVED, LOST }
        public int job,source=-1,owner=-1,amount;
        int[] cargo;
        int signed,planted;
        long replant;
        UUID carrier;
        int aboard(){return cargo==null?amount-signed:Arrays.stream(cargo).sum();}
        public State state=State.EMPTY;
        private LocalLoad(){}
        LocalLoad(int job){this.job=job;}
        LocalLoad(int job,int house){
            this(job);source=owner=house;amount=LEGACY_UNITS;state=State.IN_TRANSIT;
        }
        public boolean pending(){return state==State.IN_TRANSIT||state==State.FULL;}
        public boolean needsTransfer(int crown){return pending()&&owner!=crown;}
        String goods(){return (job==1?"粮食":job==2?"木料":"石料")+" "+amount;}
        public String report(int crown){
            if(state==State.EMPTY)return "";
            String route=source==owner?flag(owner):flag(source)+" → "+flag(owner);
            String status=needsTransfer(crown)?"待移交"+flag(crown):switch(state){
                case IN_TRANSIT->"待入库";case FULL->"仓满暂存";case RECEIVED->"已入库";
                case LOST->"荒废损失";default->"";
            };
            return goods()+"  ·  "+route+"  ·  "+status;
        }
        boolean valid(int lane,Town t){
            if(job!=lane||state==null)return false;
            if(state==State.EMPTY)return source==-1&&owner==-1&&amount==0;
            if(cargo!=null){
                if(cargo.length!=Warehouse.GOODS||carrier==null||signed<0||signed>amount||amount<1||amount>128||
                    cargo[0]!=0||cargo[4]!=0)return false;
                for(int n:cargo)if(n<0||n>64)return false;
                if(planted<0||planted>1||aboard()+signed+planted!=amount||pending()&&aboard()==0||state==State.RECEIVED&&aboard()!=0)return false;
            }else if(amount!=LEGACY_UNITS)return false;
            return source>=0&&source<8&&owner>=0&&owner<8&&
                t.made>=(job==1?2:3)&&(!pending()||!t.fallen())&&(state!=State.RECEIVED||t.hauls>0);
        }
    }
    public static final class Town {
        /** Fixed when the charter leaves home. Later surveys and banners do not reissue it. */
        public final int layout;
        public int style;
        // An absent selection keeps the legacy plan and its paid build cursor.
        // Palette zero is a real choice for the displaced Dragonhold crown.
        boolean paletteAssigned;
        void palette(int id){style=id;paletteAssigned=layout==2;}
        public boolean everTaken;
        public Town(){this(0,false);} // Gson and old ledgers always start with DKF2.
        Town(int builder,boolean continent){
            this.builder=occupier=builder;
            layout=continent?latest(builder):0;
        }
        static int latest(int builder){return builder>=0&&builder<=7?2:0;}
        // An old charter retains independent planning (0). A player-pinned
        // settlement starts under direct rule (2). Limited rule (1) can
        // fund only approved basic ranks, until this allowance runs out.
        public boolean pinned;
        public int purpose,autonomy,allowance,permittedRanks,commission;
        public int nextBill(){return stage<1||stage>=6?0:WOOD[stage+1]+ROCK[stage+1];}
        public boolean permitsRank(){
            if(occupier!=0||autonomy==0||stage<1||commission==stage+1)return true;
            return autonomy==1&&stage<4&&(permittedRanks&(1<<(stage+1)))!=0&&nextBill()<=allowance;
        }
        public int lord; // 0 = administered by the Crown. Never a flag.
        public int seal;
        final TownWork work=new TownWork();
        public Stores local=new Stores();
        public Accounts accounts=new Accounts();
        public boolean rationAppeal;
        public Writ writ;
        public Service service;
        public int defiantUntil,reviewAfter,progressLocal;
        public Development focus=Development.AUTO,project=Development.AUTO;
        public String lastJob="";
        public int id,builder,occupier,x,z,y,turns,ax,az,founded,age,stage=-1,residents,order=90;
        public int soil,forest,rock,water,biome,slope,score,examined,azimuth;
        public int due,progress,waiting,peace,blight,grainDebt,relief,trauma,stalls,reroutes;
        public int stageAtFall,fallenAt,effects,ravaged=-200,firstVisit=-1;
        public String name="";
        public int revival,hold,roadHold,escortLosses,representativeLosses,households;
        UUID[] migrantIds=new UUID[6];
        float[] migrantHealth=new float[6];
        public String censusNote="";
        public LocalLoad[] loads={new LocalLoad(1),new LocalLoad(2),new LocalLoad(3)};
        // Local, persisted construction state. It is independent from simulated economic rank.
        public int made=0,cursor=0,base=-999,paint=-2,stepPct,spent,hauls,blockedAt=-1;
        public int originalX,originalZ,advanceTo=0,erosion,firstFrame,firstRound;
        public long lastNear,nextFamily;
        public int lane=27,laneY=-1000,waterCrossing,deck,roads,bridgeEnd,bridgeHeight;
        public boolean culdesac;
        public boolean surveyed,relocating,frozen,claimed,scorched;
        public long[] preserve=new long[0];
        public int frozenX,frozenY,frozenZ;
        public String reason="";
        public StatusNote.Code reasonCode;
        public int tile(){return Survey.tile(x,z);}
        // Seats 0..2 represent the households, 3..5 escort them. These six
        // field roles never replace the four households in the economy.
        int marchLosses(){return representativeLosses|(escortLosses<<3);}
        boolean marching(int seat){
            return stage==0&&!fallen()&&seat>=0&&seat<6&&(marchLosses()&(1<<seat))==0;
        }
        boolean matches(int seat,UUID id){
            return marching(seat)&&id!=null&&id.equals(migrantIds[seat]);
        }
        public int representatives(){return 3-Integer.bitCount(representativeLosses);}
        public int escorts(){return 3-Integer.bitCount(escortLosses);}
        public String company(){
            return "代表 "+representatives()+"/3  ·  护卫 "+escorts()+"/3";
        }
        public String toll(){
            return "代表阵亡 "+Integer.bitCount(representativeLosses)+" 人，护卫阵亡 "+Integer.bitCount(escortLosses)+" 人";
        }
        void clearMarch(int seats){
            for(int i=0;i<6;i++)if((seats&(1<<i))!=0){
                migrantIds[i]=null;migrantHealth[i]=0;
            }
        }
        boolean validMarch(Set<UUID> seen){
            if((representativeLosses&~7)!=0||(escortLosses&~7)!=0||stage<0&&marchLosses()!=0||
               migrantIds==null||migrantIds.length!=6||migrantHealth==null||migrantHealth.length!=6)return false;
            for(int i=0;i<6;i++){
                float hp=migrantHealth[i];
                if(migrantIds[i]==null){if(hp!=0)return false;}
                else if(!marching(i)||!Float.isFinite(hp)||hp<=0||!seen.add(migrantIds[i]))return false;
            }
            return true;
        }
        public boolean fallen(){return occupier<0;}
        public boolean invalidWork(){return hold==INVALID_WORK;}
        /** Do not finance another district while the current paid job
         * is on hold. A distant town with no observed hold can still grow. */
        boolean expansionPaused(){
            return frozen||invalidWork()||stage>made&&hold!=OPEN;
        }
        public StatusNote freezeNote(){
            if(reasonCode!=null)return reasonCode==StatusNote.Code.NONE?StatusNote.EMPTY:new StatusNote(reasonCode,0,0,0,0,"");
            return StatusNote.fromLegacyFreezeReason(reason);
        }
        public StatusNote delayNote(){
            if(invalidWork())return StatusNote.of(StatusNote.Code.DELAY_WORK_INDEX);
            if(awaitingSite())return StatusNote.of(StatusNote.Code.DELAY_AWAITING_SITE);
            if(frozen)return reason.isEmpty()?StatusNote.of(StatusNote.Code.DELAY_SUSPENDED):freezeNote();
            return switch(hold){
                case DRAGON->StatusNote.of(StatusNote.Code.DELAY_DRAGON);
                case OBSTRUCTED->StatusNote.of(StatusNote.Code.DELAY_OBSTRUCTED);
                case ALARM->StatusNote.of(StatusNote.Code.DELAY_ALARM);
                case SIEGE->StatusNote.of(StatusNote.Code.DELAY_SIEGE);
                case CREW->StatusNote.of(StatusNote.Code.DELAY_CREW);
                case UNLOADED->StatusNote.of(StatusNote.Code.DELAY_UNLOADED);
                default->StatusNote.EMPTY;
            };
        }
        public String delayReason(){
            return delayNote().server();
        }
        public StatusNote roadNote(){
            return switch(roadHold){
                case DRAGON->StatusNote.of(StatusNote.Code.ROAD_DRAGON);
                case OBSTRUCTED->StatusNote.of(StatusNote.Code.ROAD_OBSTRUCTED);
                case PRIVATE->StatusNote.of(StatusNote.Code.ROAD_PRIVATE);
                case UNCERTAIN->StatusNote.of(StatusNote.Code.ROAD_UNCERTAIN);
                case TERRAIN->StatusNote.of(StatusNote.Code.ROAD_TERRAIN);
                case UNLOADED->StatusNote.of(StatusNote.Code.ROAD_UNLOADED);
                default->StatusNote.EMPTY;
            };
        }
        public String roadStatus(){
            return roadNote().server();
        }
        /** Untouched sites advance remotely. Once surveyed, only completed
         * districts provide facilities. A blocked upgrade never unbuilds one. */
        public int facilities(){
            if(fallen()||stage<1)return 0;
            return virgin()&&!frozen&&!invalidWork()?stage:made;
        }
        boolean blockedCamp(){return frozen&&made==0;}
        public boolean virgin(){return !surveyed&&made==0&&cursor==0;}
        public boolean awaitingSite(){return frozen&&reroutes>0&&virgin()&&!invalidWork()&&stage>0;}
        public String siteMessage(){
            if(pinned)return name+"钉选原址 "+x+" / "+z+(frozen?" 受阻，等待复核："+reason:"。");
            return name+(frozen?"原址因"+reason+"不适用，暂无合适地块，原队将继续选址。":"已重新选址，目的地已更新至 "+x+" / "+z+"。");
        }
        public boolean held(int dx,int dz){
            int k=(dz+32)*64+dx+32;
            return k>=0&&k<4096&&k/64<preserve.length&&(preserve[k/64]&(1L<<(k&63)))!=0;
        }
        public void protect(int dx,int dz){
            if(dx< -32||dz< -32||dx>31||dz>31)return;
            int k=(dz+32)*64+dx+32;
            if(preserve.length<=k/64)preserve=Arrays.copyOf(preserve,k/64+1);
            preserve[k/64]|=1L<<(k&63);
        }
        public int percent(){return stage<1||stage>=6?0:clip(progress*100/(DURATION[stage+1]*10),0,99);}
        public int xNow(int now){return interpolate(ax,x,now);}
        public int zNow(int now){return interpolate(az,z,now);}
        private int interpolate(int a,int b,int now){return stage>0?b:a+(b-a)*clip(now-turns,0,Math.max(1,due-turns))/Math.max(1,due-turns);}
        public int people(){return fallen()?0:residents;}
        public int provision(){return 20+4*people();}
        int fieldLoss,garrison;
        boolean fieldControl;
        public int standing(){
            int rank=facilities();
            return rank==0?0:garrison+(fieldControl?0:Math.max(0,rank+order/25-(detached()?1:0)-fieldLoss));
        }
        public boolean detached(){return service!=null&&service.away;}
        public int zone(){
            int rank=facilities();
            return rank==0?0:96+rank*36+Math.min(60,residents*2);
        }
        public String development(){
            if(fallen())return "荒镇";
            if(awaitingSite())return "待改址 · 原址";
            if(stage<1)return label(stage);
            int rank=facilities();
            if(!surveyed&&rank>0)return "远地来报 · "+label(rank);
            String built=rank==0?"尚未设营":"已建"+label(rank);
            return rank<stage?built+" · 计划"+label(stage):built;
        }
    }
    /** Two named positions on each expedition. Absence of the local proxy is never a death. */
    public static final class Journey {
        public int id,house,role,base,fromX,fromZ,toX,toZ,start,arrival,finish,amount;
        public int lostMask,load=-1,salvaged,supplier=-1,signed;
        public boolean waiting;
        public int cargoX,cargoY,cargoZ;
        public long claimUntil;
        public float[] vitality=new float[2];
        public UUID[] people;
        public boolean back(int turn){return turn>=arrival;}
        public boolean alive(int slot){return slot>=0&&slot<2&&(lostMask&(1<<slot))==0;}
        public int survivors(){return 2-Integer.bitCount(lostMask&3);}
        public int carrying(){
            if(survivors()==0)return 0;
            int all=Math.max(0,load<0?amount:load);
            return Math.max(0,(survivors()==2||salvaged!=0?all:all/2)-signed);
        }
        public boolean loss(int slot,int turn,int x,int y,int z,long now){
            if(!alive(slot))return false;
            lostMask|=1<<slot;
            if(back(turn)&&load!=0&&survivors()>0){
                cargoX=x;cargoY=y;cargoZ=z;claimUntil=now+600;
            }else claimUntil=0;
            return true;
        }
        public boolean reclaim(int slot,int turn,long now){
            if(!alive(slot)||survivors()!=1||!back(turn)||turn>=finish||load==0||
                    claimUntil<=0||claimUntil<now||salvaged!=0)return false;
            salvaged=lostMask;claimUntil=0;return true;
        }
        public double fraction(int turn,int remainder){
            double a=turn+Math.min(1.0,remainder/(double)PERIOD);
            return Math.max(0,Math.min(1,back(turn)?(finish-a)/Math.max(1,finish-arrival):(a-start)/Math.max(1,arrival-start)));
        }
        public String mission(){return switch(role){case 1->"寻粮";case 2->"探林";case 3->"探矿";default->"商旅";};}
        public String unit(){return switch(role){case 1->"袋粮";case 2->"捆木";case 3->"车石";default->"枚金";};}
    }
    /** One finite muster for the entire campaign. The first three attacker slots form
     * the vanguard. At the gate the rear ranks may replace them, never a dead slot.
     * Old 'field' flags recorded appearances, not casualties, and are intentionally ignored. */
    public static final class Battle {
        int marchId,provisions,lastWitness=-1;
        public int id,attacker,defender,destination,x,z,start,arrival,finish,force,local,gone,foes;
        public int[] deadMask=new int[2];
        public float[] vitality=new float[32];
        public UUID[] people;
        public long[] lastAt;
        public int chargedA,chargedD,posts=-1,civilians,woodUsed=-1,stoneUsed=-1;
        public String costLine(){
            if(attacker==0&&marchId>0)return "随军粮 "+provisions;
            return "粮20 金7"+(woodUsed<0?"":(" 木"+woodUsed+" 石"+stoneUsed));
        }
        public boolean reserveCalled;
        public int march(int now,int from,int to){return from+(to-from)*clip(now-start,0,arrival-start)/Math.max(1,arrival-start);}
        public int total(int side){return side==0?force:local;}
        public int losses(int side){return side==0?gone:foes;}
        public int remaining(int side){return Math.max(0,total(side)-losses(side));}
        public int seat(int side,int slot){return (side==0?0:17)+slot;}
        public int code(int side,int slot){return 5000+Math.floorMod(id,64)*32+seat(side,slot);}
        public boolean alive(int side,int slot){
            return slot>=0&&slot<total(side)&&remaining(side)>0&&(deadMask[side]&(1<<slot))==0;
        }
        public int columns(int side){return side==0?(force>=12?5:4):3;}
        public int line(int side,boolean gate){
            if(!gate)return side==1?0:(~deadMask[0]&((1<<Math.min(force,3))-1));
            int from=side==1?Math.max(0,posts):0,mask=0,left=columns(side);
            for(int i=from;i<total(side)&&left>0;i++)if(alive(side,i)){mask|=1<<i;left--;}
            return mask;
        }
        public int rear(){return Math.max(0,remaining(0)-Integer.bitCount(line(0,true)));}
        public boolean loss(int side,int slot){
            if(!alive(side,slot))return false;
            deadMask[side]|=1<<slot;
            if(side==0)gone++;else foes++;
            vitality[seat(side,slot)]=0;
            return true;
        }
        void normalize(){
            if(people!=null&&people.length!=32||lastAt!=null&&lastAt.length!=32||force<0||force>17||local<0||local>15||deadMask==null||deadMask.length!=2||vitality==null||vitality.length!=32)
                throw new IllegalStateException("Invalid muster");
            for(int side=0;side<2;side++){
                int max=total(side);
                deadMask[side]&=(1<<max)-1;
                int n=clip(losses(side),Integer.bitCount(deadMask[side]),max);
                // Legacy saves only knew the totals. Assign their losses once, starting at the front.
                for(int i=0;Integer.bitCount(deadMask[side])<n&&i<max;i++)deadMask[side]|=1<<i;
                if(side==0){gone=n;chargedA=clip(chargedA,0,n);}
                else {foes=n;chargedD=clip(chargedD,0,n);}
            }
        }
    }
    public static final class Line {
        public int at,a,b,where,kind;public String text;
        Line(int at,int a,int b,int k,int point,String msg){this.at=at;this.a=a;this.b=b;kind=k;where=point;text=msg;}
    }
    public long authoritySeal(int site){
        var t=site<Justice.FRONTIER?null:town(site-Justice.FRONTIER);
        return ((long)realms[0].peers.line.seal<<32)|(t==null?0L:Integer.toUnsignedLong(t.seal));
    }
    public Town town(int id){
        if(id<=0||id>towns.size())return null;
        Town s=towns.get(id-1);return s.id==id?s:null;
    }
    public Town fief(int person){
        if(person>0)for(var t:towns)if(t.lord==person)return t;
        return null;
    }
    public boolean candidate(int house,int person){
        var peers=realms[house].peers;
        return peers.find(person)!=null&&person!=peers.ruler&&fief(person)==null;
    }
    public String office(Peerage.Noble n){
        if(realms[n.house()].peers.ruler==n.id)return "君主";
        Town t=fief(n.id);
        if(realms[n.house()].peers.line.regent==n.id)return t==null?"摄政":"摄政 · "+t.name+"领主";
        return t==null?"受封候选人":t.name+"领主";
    }
    public String governor(Town t){
        if(t.fallen())return "已降旗";
        if(t.stage<1)return "尚未落营";
        return t.lord==0?"王室直辖":realms[t.occupier].peers.find(t.lord).name()+"领";
    }
    public Stores stores(Town t){return t.lord==0?realms[t.occupier]:t.local;}
    public Battle contest(int id){for(Battle b:wars)if(b.destination==id)return b;return null;}
    public int count(int id){
        int n=0;for(Town t:towns)if(t.occupier==id&&t.stage>0)n++;return n;
    }
    public int people(int id){
        int n=realms[id].home;
        for(Town t:towns)if(t.occupier==id)n+=t.people();
        return n;
    }
    public static int clip(int x,int lo,int hi){return Math.max(lo,Math.min(hi,x));}
    public static String flag(int h){return h<0?"旧领":Crown.of(h).badge();}
    public String banner(int h){return flag(original(h));}
    public static int cost(int step,int which){return (which==1?FOOD:which==2?WOOD:ROCK)[step];}
    public static String label(int s){return s<0?"勘探":RANK[clip(s,0,6)];}
    private int dice(Survey s,int key,int limit){
        return noise(s.seed+0x91ab3491d1L*key+0x7357aa31L*turn,limit);
    }
    void note(int a,int b,int kind,Town place,String text){
        if(log.size()>=100)log.remove(0);
        log.add(new Line(turn,a,b,kind,place==null?0:place.id,text));
        cycle++;
    }
    public void permit(boolean on){
        if(charter==on||on&&!accepts())return;
        charter=on;
        if(on&&realms[0].launches==0)realms[0].next=turn;
        note(0,-1,0,null,banner(0)+(on?"获准派遣开拓队":"暂停新派遣，旧镇照常运作"));
    }
    /** A charter controls departures, never the existence of a settlement. */
    public boolean active(int house){
        return house>0&&house<8&&!dead(house)||house==0&&(charter||realms[0].launches>0||count(0)>0);
    }
    public boolean departures(int house){return controlsHome(house)&&(house!=0||charter&&accepts());}
    private void assign(Survey world,Town t,Survey.Discovery d,int owner){
        var c=d.cell();
        t.x=c.x();t.z=c.z();t.y=c.y();t.ax=d.startX();t.az=d.startZ();
        if(t.reroutes==0){t.originalX=t.x;t.originalZ=t.z;}
        t.soil=c.soil();t.forest=c.forest();t.rock=c.rock();t.water=c.water();
        t.slope=c.slope();t.biome=c.biome();t.score=d.score();t.examined=d.examined();
        t.azimuth=Math.abs(t.x-t.ax)>Math.abs(t.z-t.az)?(t.ax<t.x?1:3):(t.az<t.z?2:0);
        t.turns=turn;
        t.due=turn+1+Math.min(2,dist(t.x,t.z,t.ax,t.az)/530);
        int which=noise(world.seed+31L*t.id+c.key(),STEM.length);
        String candidate;
        int tries=0;
        do{
            String prefix=PREFIX[original(t.builder)],stem=STEM[(which+tries)%STEM.length],end=END[t.biome][(c.key()+tries)%2];
            candidate=prefix+stem+end;
            boolean awkward=prefix.contains(stem)||stem.equals(end)||
                (stem.equals("林")&&end.equals("森"))||(stem.equals("森")&&end.equals("林"));
            if(awkward&&tries<24){tries++;continue;}
            boolean free=true;
            for(Town u:towns)if(u.id!=t.id&&candidate.equals(u.name)){free=false;break;}
            if(free)break;
            tries++;
        }while(tries<50);
        if(t.stage<1||t.name.isEmpty())t.name=tries<50?candidate:candidate+"·"+t.id;
        t.relocating=false;t.reason="";t.reasonCode=null;
        realms[owner].explored+=t.examined;
    }
    public enum Launch {
        UNSIGNED("尚不能出发"), BLOCKED("暂停新派遣"), WAIT("等候下轮派遣"),
        SUPPLIES("王库物资不足"), PEOPLE("王都人口不足"), PREVIOUS("前队尚未立稳"),
        NO_SITE("补给范围内暂无可用新地"), READY("已具备出发条件"), SCOUTING("正在勘测，找到新地后自动出发"), FISCAL("保留民生与续建物资，暂缓自动开拓");
        public final String label;
        Launch(String value){label=value;}
    }
    private Launch preparation(Realm r){return preparation(r,false);}
    private Launch preparation(Realm r,boolean signed){
        if(!departures(r.id)&&!(signed&&r.id==0&&controlsHome(0)&&accepts()))return r.id==0&&!charter&&!signed?Launch.UNSIGNED:Launch.BLOCKED;
        if(turn<r.next)return Launch.WAIT;
        if(!r.fund(1))return Launch.SUPPLIES;
        if(r.home<18)return Launch.PEOPLE;
        for(Town t:towns)if(t.builder==r.id&&t.stage<2&&!t.fallen()&&!t.frozen&&!t.invalidWork())return Launch.PREVIOUS;
        if(!signed&&!r.fiscal.canStart(this,r))return Launch.FISCAL;
        return Launch.READY;
    }
    private record Plan(Launch status,Survey.Discovery location){}
    private Plan plan(Survey world,Realm r,IntPredicate veto){
        var status=preparation(r);
        if(status!=Launch.READY)return new Plan(status,null);
        var d=world.seek(this,r.id,0,veto);
        return new Plan(d!=null?Launch.READY:world.scouting?Launch.SCOUTING:Launch.NO_SITE,d);
    }
    Launch preview(Survey world,IntPredicate veto){return plan(world,realms[0],veto).status;}
    boolean send(Survey world,Realm r,IntPredicate veto){
        return attempt(world,r,veto)==Launch.READY;
    }
    Launch attempt(Survey world,Realm r,IntPredicate veto){
        Plan next=plan(world,r,veto);
        // A failed first charter has no departure cooldown. Keep the actual
        // reason visible and retry when land becomes available.
        if((next.status==Launch.NO_SITE||next.status==Launch.SCOUTING)&&(r.id!=0||r.launches>0))
            r.next=world.scouting?turn+1:turn+8;
        if(next.status!=Launch.READY)return next.status;
        return launch(world,r,next.location,0,0);
    }
    // A one-off royal charter is independent of the old automatic charter
    // switch. It still uses the same supply, population and distance gates.
    Launch pin(Survey world,IntPredicate veto,int x,int z,int purpose,int facing,boolean sign){
        return pin(world,veto,x,z,purpose,facing,sign,null);
    }
    Launch pin(Survey world,IntPredicate veto,int x,int z,int purpose,int facing,boolean sign,Survey.Cell local){
        if(purpose<1||purpose>3||facing<0||facing>3)return Launch.NO_SITE;
        var status=preparation(realms[0],true);
        if(status!=Launch.READY)return status;
        var found=world.exact(this,x,z,veto,local);
        if(found==null)return Launch.NO_SITE;
        return sign?launch(world,realms[0],found,purpose,facing):Launch.READY;
    }
    private Launch launch(Survey world,Realm r,Survey.Discovery d,int purpose,int facing){
        Town t=new Town(r.id,continent);t.id=towns.size()+1;
        if(founding!=null)t.palette(r.id==0?founding.palette():original(r.id));
        assign(world,t,d,r.id);
        if(purpose!=0){t.pinned=true;t.purpose=purpose;t.autonomy=2;t.azimuth=facing;}
        towns.add(t);r.launches++;
        r.next=turn+12+4*r.launches+dice(world,483+r.id,8)+(r.id==0?(loyalty>=85?-4:loyalty<55?8:0):0);
        travelled++;
        note(r.id,-1,0,t,banner(r.id)+"斥候出发，勘察"+t.name+"一带");
        return Launch.READY;
    }
    public String unsuitable(Survey world,Town t,String why,IntPredicate veto){
        if(!t.virgin()||t.invalidWork()||t.awaitingSite()||t.stage<1)return null;
        if(t.pinned){
            t.frozen=true;t.reason=why;t.reasonCode=StatusNote.fromLegacyFreezeReason(why).code();
            t.frozenX=t.x;t.frozenY=t.y;t.frozenZ=t.z;
            return t.name+"原址受阻，等待复核："+why;
        }
        rejected.add(t.tile());t.reroutes++;t.reason=why;t.reasonCode=StatusNote.fromLegacyFreezeReason(why).code();
        if(!relocate(world,t,veto)){
            t.frozen=true;
            note(t.occupier,-1,4,t,t.siteMessage());
        }
        return t.siteMessage();
    }
    /** Retain the same charter, households, paid rank and work history.
     * A failed search neither rejects another tile nor creates a new party. */
    private boolean relocate(Survey world,Town t,IntPredicate veto){
        if(t.pinned)return false;
        int main=t.fallen()?t.builder:t.occupier;
        t.relocating=true;
        var d=world.seek(this,main,t.id,veto);
        t.relocating=false;
        if(d==null)return false;
        assign(world,t,d,main);
        t.firstVisit=-1;t.frozen=false;t.hold=OPEN;t.blockedAt=-1;t.lastNear=0;
        world.ground.update(t);
        note(main,-1,0,t,t.siteMessage());
        return true;
    }
    private void retrySite(Survey geo,IntPredicate veto){
        // At most one additional search per watch. Rotate independently
        // of the launch cap, including when the former site is unloaded.
        int n=towns.size();
        for(int i=0;i<n;i++){
            var t=towns.get((turn+i)%n);
            if(t.awaitingSite()&&!dead(t.occupier)){
                relocate(geo,t,veto);
                return;
            }
        }
    }
    public void danger(Town t,String cause,int amount){
        if(t.fallen()||t.stage<1||t.ravaged+8>turn)return;
        t.ravaged=turn;t.trauma+=amount;t.scorched=true;
        drakes++;note(t.occupier,-1,4,t,t.name+"遭"+cause+"，守备受损");
    }
    boolean hasFarm(Town t){
        return town(t.id)==t&&!t.invalidWork()&&!t.fallen()&&t.made>=2&&active(t.occupier);
    }
    boolean canCollect(Town t){
        return hasFarm(t)&&contest(t.id)==null;
    }
    /** Historical two-unit waybill constructor retained for upgrade fixtures.
     * Production always calls load with the actual stacks returned by the cut. */
    LocalLoad harvested(Town t,int job){
        if(!canCollect(t)||job<1||job>3||job>1&&t.made<3||t.loads[job-1].pending())return null;
        return t.loads[job-1]=new LocalLoad(job,t.occupier);
    }
    LocalLoad load(Town t,int job,int[] actual,UUID carrier,long replant){
        if(!canCollect(t)||job<1||job>3||job>1&&t.made<3||t.loads[job-1].pending()||
                actual.length!=Warehouse.GOODS||carrier==null)return null;
        int n=Arrays.stream(actual).sum();
        if(n<1||n>128)return null;
        var lot=new LocalLoad(job,t.occupier);
        lot.cargo=actual;lot.carrier=carrier;lot.amount=n;lot.replant=replant;
        return t.loads[job-1]=lot;
    }
    private boolean handling(Town t,LocalLoad lot,int carrier){
        return canCollect(t)&&carrier==t.occupier&&lot!=null&&lot.pending()&&t.loads[lot.job-1]==lot;
    }
    boolean handover(Town t,LocalLoad lot,int carrier){
        if(!handling(t,lot,carrier)||!lot.needsTransfer(carrier))return false;
        int from=lot.owner;
        lot.owner=carrier;lot.state=LocalLoad.State.IN_TRANSIT;
        note(carrier,from,2,t,t.name+"交接"+lot.goods()+"，"+banner(from)+"移交"+banner(carrier)+"，待入库");
        return true;
    }
    boolean deposit(Town t,LocalLoad lot,int carrier,Warehouse.Bay target){
        if(!handling(t,lot,carrier)||lot.needsTransfer(carrier))return false;
        if(lot.cargo==null)return deposit(t,lot,carrier);
        var shelf=t.local.warehouse;
        if(!shelf.bays.contains(target)||target.broken||target.site!=Justice.FRONTIER+t.id)return false;
        int n=0;
        for(int i:Warehouse.BAYS)if(lot.cargo[i]>0){
            int received=shelf.put(t.local,target,i,lot.cargo[i],t.name+" 采运 "+lot.carrier);
            n+=received;lot.cargo[i]-=received;
        }
        lot.signed+=n;realms[carrier].harvest+=n;realms[carrier].forage+=n;
        if(lot.aboard()>0){lot.state=LocalLoad.State.FULL;return false;}
        lot.state=LocalLoad.State.RECEIVED;t.hauls++;
        return true;
    }
    boolean deposit(Town t,LocalLoad lot,int carrier){
        if(!handling(t,lot,carrier)||lot.needsTransfer(carrier)||lot.cargo!=null)return false;
        var r=stores(t);
        if(r.room(lot.job)<lot.amount){
            if(lot.state!=LocalLoad.State.FULL){
                lot.state=LocalLoad.State.FULL;
                note(carrier,-1,2,t,t.name+"仓位不足，暂存"+lot.goods());
            }
            return false;
        }
        r.accept(lot.job,lot.amount,t.name+" 采运");
        if(lot.job==1)Petition.checkRations(t);
        t.hauls++;realms[carrier].harvest+=lot.amount;lot.state=LocalLoad.State.RECEIVED;
        if(lot.source!=carrier)note(carrier,lot.source,2,t,t.name+"交接物资入库，"+banner(carrier)+"收下"+lot.goods());
        return true;
    }
    void occupy(Town t,int next){
        if(t.occupier==next)return;
        for(var e:army.marches)if(e.stage==Expedition.Stage.ASSEMBLY&&e.origin.kind==Expedition.Kind.TOWN&&
            e.origin.key==t.id)e.withdraw(this,Expedition.Result.CHANGED);
        army.captured.remove(t.id);t.fieldControl=false;t.garrison=t.fieldLoss=0;
        if(t.occupier>=0&&next>=0){
            annals[t.occupier].town(turn,t,Annals.Kind.LOST,next);
            annals[next].town(turn,t,Annals.Kind.WON,t.occupier);
        }
        Writ.changeFlag(this,t);
        t.accounts.recall(this,t);t.accounts.end(this,t);
        t.lord=0;t.seal++;
        if(t.occupier>=0&&next>=0&&t.occupier!=next)t.everTaken=true;
        t.occupier=next;
        Warehouse.custody(this);
        Manors.remit(this,t);
        for(var lot:t.loads)if(lot.needsTransfer(next))
            note(next,lot.owner,2,t,t.name+"易主，"+banner(lot.owner)+"的"+lot.goods()+"待移交"+banner(next));
    }
    /** No work or receipt means no increase. New households and recruits
     * still cost food. Named residents eat at the actual store, not per watch. */
    private void economy(Realm r){
        if(!active(r.id))return;
        int q=r.id,forts=0;
        for(Town t:towns)if(t.occupier==q){
            if(t.facilities()>=5)forts++;
            if(t.lord==0)Manors.remit(this,t);
        }
        if(controlsHome(q)&&(q!=0||loyalty>=42&&!rebelling())&&r.grain>60&&turn%3==q%3&&r.home<44&&
                r.issue(2,0,0,"王都安家"))r.home++;
        // Beyond the basic guard, retain one emergency relief payment.
        if((controlsHome(q)||r.exile!=0)&&r.men<r.standingLimit(forts)&&r.grain>=35&&r.treasury>(r.men<14?0:8)&&turn%2==0){
            r.issue(2,0,0,"募兵口粮");r.spend(4,1,"军饷");r.men++;r.levy++;
        }
        if(r.grain<=0){
            if(r.low++==0)note(q,-1,4,null,banner(q)+"粮仓见底，边村开始限粮");
            if(turn%3==0){r.home--;r.men--;}
        }else if(r.low>0&&r.grain>15){
            r.low=0;note(q,-1,2,null,banner(q)+"补足冬粮，恢复供给");
        }
    }
    /** Each expedition belongs to one charter. Accept a tick's confirmed
     * seats once, independently of which entity happened to die first. */
    boolean migrantDeaths(Town t,int seats){
        if(t==null||t!=town(t.id)||t.stage!=0||t.fallen()||(seats&~63)!=0)return false;
        int lost=seats&~t.marchLosses();
        if(lost==0)return false;
        t.representativeLosses|=lost&7;t.escortLosses|=lost>>3;
        t.clearMarch(lost);
        note(t.occupier,-1,4,t,t.name+"移民途中累计"+t.toll()+"，仍有 "+t.residents+" 户同行");
        return true;
    }
    private void settle(Survey geo,Town t,boolean reliefInReach,IntPredicate geoVeto){
        if(t.blockedCamp())return;
        if(t.fallen()){
            if(turn<t.fallenAt+16||turn%3!=t.id%3)return;
            int chosen=-1,best=-100000;
            for(Hub h:geo.hubs)if(h.house()<8&&h.type()==0&&active(h.house())&&controlsHome(h.house())&&(h.house()!=0||accepts())){
                Realm q=realms[h.house()];
                if(q.grain<46||q.wood<36||q.stone<26||q.home<20||!q.fiscal.optional(this,q,30,26,16))continue;
                if(q.id==0&&t.builder!=0||q.id!=0&&t.builder==0||!geo.ground.camp(q.id,t.x,t.z))continue;
                int d=dist(h.x(),h.z(),t.x,t.z);
                int score=(q.id==t.builder?300:0)-d+q.grain+q.wood;
                if(score>best){chosen=q.id;best=score;}
            }
            if(chosen<0)return;
            Realm q=realms[chosen];q.issue(30,26,16,"重建 "+t.name);q.home-=4;
            t.occupier=chosen;t.order=52;t.residents=4;t.grainDebt=0;t.blight=0;t.peace=turn+24;t.scorched=false;
            Warehouse.custody(this);
            t.paint=-2;t.revival++;recovered++;
            annals[chosen].town(turn,t,Annals.Kind.REBUILT,-1);
            note(chosen,-1,1,t,banner(chosen)+"的移民重建"+t.name);return;
        }
        int nation=t.occupier;
        if(!active(nation))return;
        if(nation==0&&rebelling()){
            t.waiting=4;
            if(t.stage<1){t.turns++;t.due++;}
            return;
        }
        if(t.stage<1){
            // The title can change between survey, payment and arrival. Keep
            // the same party, including paid cargo and losses, on a new route.
            if(turn>=t.due&&!geo.ground.camp(nation,t.x,t.z)){
                if(!t.pinned&&relocate(geo,t,geoVeto))return;
                t.waiting=4;t.due=turn+(t.pinned?1:8);return;
            }
            var q=realms[nation];
            if(turn<t.due)return;
            if(t.stage<0){
                if(!q.fund(1)||q.home<18){
                    t.due++;t.waiting=1;return;
                }
                q.pay(1);q.home-=4;t.residents=4;t.stage=0;t.turns=turn;t.waiting=0;
                t.due=turn+1+Math.min(3,dist(t.ax,t.az,t.x,t.z)/400);
                note(nation,-1,0,t,banner(nation)+"派出四户先民，前往"+t.name);
            }else{
                t.stage=1;t.founded=turn;t.peace=turn+24;t.claimed=true;
                annals[nation].town(turn,t,Annals.Kind.FOUND,-1);
                t.clearMarch(63);
                claimed++;note(nation,-1,1,t,t.name+"安营，插下"+banner(nation)+"旗，"+t.residents+" 户落户"+
                    (t.marchLosses()==0?"":"，途中"+t.toll()));
            }
            return;
        }
        var q=stores(t);
        t.age++;
        if(t.trauma>0){t.order-=t.trauma;t.trauma=0;}
        if(t.blight>0){t.blight--;t.order-=4;}
        if(q.grain<SURVIVAL_GRAIN){
            // A purchased wagon gives this one hungry camp a reason to wait
            // for its existing due date. Not a refill, immunity or countdown
            // reset; actual losses from raids, blight and severed routes remain.
            boolean hold=reliefInReach&&t.lord!=0&&t.order>0&&t.residents>0&&t.accounts.grainComing(this,t);
            t.grainDebt++;
            t.order=hold?Math.max(1,t.order-6):t.order-6;
            if(t.grainDebt%3==0&&(!hold||t.residents>1))t.residents--;
        }
        else{t.grainDebt=Math.max(0,t.grainDebt-1);if(contest(t.id)==null&&t.blight==0)t.order+=q.grain>35?2:1;}
        if(t.age>48&&dice(geo,576+t.id,420)==1){
            t.blight=7;t.order-=20;
            // One failed harvest can destroy its own local store, but the
            // shared Crown granary also holds supplies from other districts.
            int loss=t.lord==0&&count(nation)>1?Math.min(20,(q.grain+3)/4):Math.min(20,q.grain);
            q.issue(loss,0,0,"灾损 "+t.name);
            note(nation,-1,4,t,t.name+"收成不佳，开始赈济");
        }
        if(t.order<40&&q.grain>55&&q.treasury>=10&&turn%6==t.id%6){
            q.issue(14,0,0,"赈济 "+t.name);q.spend(4,8,"赈济 "+t.name);t.order+=14;t.relief++;
            if(t.relief<=1)note(nation,Crown.CHAPEL,2,t,"白羽修会为"+t.name+"送来药品");
        }
        if(t.order<=0||t.residents<=0){
            desert(t,nation,t.grainDebt>0?"粮食短缺":t.scorched?"龙袭与动乱":t.blight>0?"灾荒":"人口耗尽或民心崩溃");return;
        }
        t.order=Math.min(100,t.order);
        if(t.scorched&&t.order>=75&&t.ravaged+12<turn){
            t.scorched=false;
            annals[nation].town(turn,t,Annals.Kind.RECOVERED,-1);
        }
        int rank=t.facilities();
        if(rank>0&&(nation!=0||loyalty>=42)&&q.grain>34&&t.order>42&&t.residents<rank*2+3&&t.age%4==0){t.residents++;q.issue(2,0,0,"安家 "+t.name);}
        // A paid upgrade retains its rank and construction cursor. Do not
        // reserve another district or spend again while this one is held.
        if(t.stage>=6||t.expansionPaused()||!t.permitsRank())return;
        int k=t.stage+1;
        if(contest(t.id)!=null||t.order<25){t.waiting=4;return;}
        t.waiting=q.need(k);if(t.waiting!=0){t.stalls++;return;}
        if(!realms[nation].fiscal.improve(this,t,k)){t.waiting=5;t.stalls++;return;}
        int rate=8+t.residents/3+(t.forest>=9?1:0)+(t.rock>=8?1:0);
        if(nation==0)rate=loyalty>=85?rate+3:loyalty<30?Math.max(1,rate/3):loyalty<55?Math.max(1,rate*2/3):rate;
        // A founding brief changes work priority, never the stock balance.
        if(t.purpose==1&&k==2||t.purpose==2&&k==3||t.purpose==3&&k==5)rate+=4;
        t.progress+=realms[nation].construction(rate);
        if(t.progress>=DURATION[k]*10){
            if(t.occupier==0&&t.autonomy==1&&t.commission!=k)t.allowance-=t.nextBill();
            t.commission=0;
            q.pay(k);t.progress=0;t.stage=k;t.waiting=0;
            if(k==6)completed++;
            note(nation,-1,1,t,t.name+"筹备"+new String[]{"","","灌溉田庄","伐木场与石作坊","商铺和新民居","城门与哨楼","领主堡"}[k]);
        }
    }
    private void desert(Town t,int nation,String why){
        for(var e:army.marches)if(e.stage==Expedition.Stage.ASSEMBLY&&e.origin.kind==Expedition.Kind.TOWN&&
            e.origin.key==t.id)e.withdraw(this,Expedition.Result.CHANGED);
        army.captured.remove(t.id);t.fieldControl=false;t.garrison=t.fieldLoss=0;
        note(nation,-1,4,t,t.name+"因"+why+"降旗");
        Writ.changeFlag(this,t);
        t.accounts.recall(this,t);t.accounts.end(this,t);
        for(var lot:t.loads)if(lot.pending()){
            lot.state=LocalLoad.State.LOST;
            note(lot.owner,nation,4,t,t.name+"荒废，"+banner(lot.owner)+"损失未入库的"+lot.goods());
        }
        if(t.lord!=0||!t.local.empty()){
            note(nation,-1,4,t,t.name+"散失地方库存 · "+t.local.balance());
            t.local=new Stores();
        }
        t.stageAtFall=t.stage;t.fallenAt=turn;t.order=0;t.lord=0;t.seal++;t.occupier=-1;t.scorched=true;
        Warehouse.custody(this);
        t.residents=0;t.paint=-2;deserted++;
    }
    // The continent can sustain a single watch-day of travel and siege
    // from the closest depot. Previous layouts keep their original limit.
    private static final int MARCH=380, ASSEMBLY=2, SIEGE_DURATION=3, LOCAL_REACH=1470;
    static final int CONTINENT_REACH=MARCH*(DAY-ASSEMBLY-SIEGE_DURATION);
    private void mobilize(Survey geo,boolean enabled){
        if(!enabled||turn<32||turn%4!=0||wars.size()>=2)return;
        int reach=geo.continent?CONTINENT_REACH:LOCAL_REACH;
        int first=1+dice(geo,712,7);
        for(int k=0;k<7;k++){
            int a=1+(first+k-1)%7;
            Realm r=realms[a];
            if(!controlsHome(a))continue;
            int free=r.men-army.mobilized(a);
            // Keep the 7-point expedition, one 8-point relief and the
            // pay of a nine-soldier home guard apart.
            if(r.peace>turn||free<9||r.grain<34||r.treasury<7+8+9||
                !r.fiscal.optional(this,r,20,Math.min(12,r.wood),Math.min(8,r.stone)))continue;
            int ax=0,az=0,best=24,range=0;
            Town target=null;
            for(Town victim:towns){
                if(victim.facilities()<2||victim.occupier<0||victim.occupier==0&&!diplomacy.declared(a)||victim.peace>turn||
                   !foes(a,victim.occupier)||contested(victim.occupier)||contested(a)||army.targeted(victim.id)||
                   victim.occupier==0&&army.marches.size()>=Expedition.MAX_ACTIVE)continue;
                int closest=reach+1,sx=0,sz=0;
                for(Hub h:geo.hubs)if(h.house()==a&&holder(h)==a){
                    int d=dist(h.x(),h.z(),victim.x,victim.z);
                    if(d<closest){closest=d;sx=h.x();sz=h.z();}
                }
                for(Town origin:towns)if(origin.occupier==a&&origin.facilities()>=3){
                    int d=dist(origin.x,origin.z,victim.x,victim.z);
                    if(d<closest){closest=d;sx=origin.x;sz=origin.z;}
                }
                if(closest>reach)continue;
                int scarce=r.stone<60?victim.rock:r.grain<80?victim.soil:victim.forest;
                int value=scarce*2+victim.water+victim.facilities()*2+(1500-closest*LOCAL_REACH/reach)/42+
                    (100-victim.order)/4+dice(geo,victim.id*97+a,22);
                if(value>best){best=value;target=victim;ax=sx;az=sz;range=closest;}
            }
            if(target==null)continue;
            var b=new Battle();b.id=nextWar++;b.attacker=a;b.defender=target.occupier;b.destination=target.id;
            b.x=ax;b.z=az;b.start=turn;b.arrival=turn+ASSEMBLY+range/MARCH;b.finish=b.arrival+SIEGE_DURATION;
            b.force=Math.min(free,Math.min(17,5+free/2));r.spend(4,7,"军费 "+target.name);
            // The local roll includes the standing town watch as well as royal levies.
            b.local=realms[b.defender].defenders(target);
            b.woodUsed=Math.min(12,r.wood);b.stoneUsed=Math.min(8,r.stone);
            r.issue(20,b.woodUsed,b.stoneUsed,"远征 "+target.name);
            r.peace=turn+23+dice(geo,a+666,12);target.peace=b.finish+33;
            wars.add(b);fought++;
            if(b.defender==0)Expedition.retaliation(this,b,target);
            diplomacy.campaign(a,b.defender);
            note(a,b.defender,3,target,banner(a)+"攻"+target.name+"，支出"+b.costLine()+" · "+target.development());
            break;
        }
    }
    private boolean contested(int h){for(Battle b:wars)if(b.attacker==h||b.defender==h)return true;return false;}
    public Battle battle(int id){for(var b:wars)if(b.id==id)return b;return null;}
    public Journey journey(int id){for(var j:journeys)if(j.id==id)return j;return null;}
    /** Book each witnessed casualty once. Unobserved strategic losses are settled only at the end. */
    private void account(Battle b){
        int a=b.gone-b.chargedA,d=b.foes-b.chargedD;
        if(a>0){debit(realms[b.attacker],a);b.chargedA=b.gone;}
        if(d>0){debit(realms[b.defender],d);b.chargedD=b.foes;}
    }
    static void debit(Realm r,int count){r.men=Math.max(0,r.men-count);r.loss+=count;}
    public boolean casualty(Battle b,int side,int index){
        if(b==null||b!=battle(b.id)||side<0||side>1||!b.loss(side,index))return false;
        account(b);
        if(side==0&&turn<b.arrival&&b.line(0,false)==0&&b.remaining(0)>0){
            var t=town(b.destination);
            if(t!=null)note(b.attacker,b.defender,3,t,t.name+"前锋尽失，后队 "+b.remaining(0)+" 人");
        }
        return true;
    }
    private void aftermath(Battle b,Town t,String title,String result){
        lastBattle=title;lastCost=result;
        note(b.attacker,b.defender,3,t,title);
        note(b.attacker,b.defender,3,t,result);
    }
    private void withdraw(Battle b,Town t,String why){
        b.normalize();account(b);
        var r=realms[b.attacker];
        r.peace=turn+8;
        if(t!=null&&t.occupier==b.defender)t.peace=turn+8;
        withdrawn++;
        note(b.attacker,b.defender,3,t,banner(b.attacker)+"已耗"+b.costLine()+"，攻损"+b.gone+" 守损"+b.foes);
        aftermath(b,t,(t==null?"远征":t.name)+" · "+why+"撤军"+(t==null?"":" · "+t.development()),
            banner(b.attacker)+"归队 "+b.remaining(0)+"，军费已耗，休整 8 轮");
    }
    /** A truce settles only the two signatories' active campaigns. Costs
     * already paid and confirmed losses remain charged on the original roll. */
    void standDown(int a,int b){
        for(var e:army.marches)if(e.duty==Expedition.Duty.SIEGE&&e.underway()&&
            (e.house==a&&e.goal.owner==b||e.house==b&&e.goal.owner==a))e.withdraw(this,Expedition.Result.PEACE);
        for(var it=wars.iterator();it.hasNext();){
            var battle=it.next();
            if(battle.attacker==a&&battle.defender==b||battle.attacker==b&&battle.defender==a){
                withdraw(battle,town(battle.destination),"双边停战");
                it.remove();
            }
        }
    }
    public boolean standDown(String why){
        boolean recalled=false;
        for(var e:army.marches)if(e.underway()&&e.stage!=Expedition.Stage.HOMEBOUND){
            e.withdraw(this,Expedition.Result.PEACE);recalled=true;
        }
        if(wars.isEmpty())return recalled;
        for(var b:wars)withdraw(b,town(b.destination),why);
        wars.clear();return true;
    }
    private void resolve(Survey geo){
        for(Iterator<Battle> it=wars.iterator();it.hasNext();){
            Battle b=it.next();Town t=town(b.destination);
            if(b.marchId!=0)continue;
            b.normalize();account(b);
            if(!foes(b.attacker,b.defender)){
                withdraw(b,t,"双方停战");it.remove();continue;
            }
            if(t==null||t.blockedCamp()||t.occupier!=b.defender){
                withdraw(b,t,t==null||t.occupier!=b.defender?"目标易主":"工地封存");
                it.remove();continue;
            }
            boolean routed=b.remaining(0)==0;
            if(turn==b.arrival&&!routed)note(b.attacker,b.defender,3,t,banner(b.attacker)+"远征军抵达"+t.name);
            if(turn<b.finish&&!routed)continue;
            if(!routed&&t.made>0&&atStandard(Justice.FRONTIER+t.id)){
                // A witnessed defence is decided at the flag. Never run a
                // second casualty roll or let a poised army win on timeout.
                if(turn-b.finish<DAY)continue;
                withdraw(b,t,StatusNote.of(StatusNote.Code.BANNER_DEFENDED).server());it.remove();continue;
            }
            var a=realms[b.attacker];var d=realms[b.defender];
            int fire=routed?0:Math.max(0,b.force*5+dice(geo,b.id*511,42)-b.gone*10);
            // Keep the mobilized roster. Resolve against the facilities
            // present now, before the verdict can change ownership.
            String development=t.development();
            int shield=b.remaining(1)==0?0:Math.max(0,b.local*4+t.order/6+t.facilities()*2+dice(geo,b.id*713,36)-b.foes*10);
            fire=Math.round(a.military(fire));
            shield=Math.round(d.military(shield));
            int extraA=routed?0:Math.min(Math.min(a.men,b.remaining(0)-(fire>shield?1:0)),2+dice(geo,b.id+197,5));
            int extraD=routed?0:Math.min(Math.min(d.men,b.remaining(1)),2+dice(geo,b.id+351,5));
            debit(a,extraA);debit(d,extraD);
            int left=b.gone+extraA,right=b.foes+extraD;
            int before=t.residents,old=t.order;
            // Civilian losses witnessed on site already reduced the settlement population.
            int displacement=routed?0:Math.min(Math.max(0,before-2),1+right/4);
            t.residents-=displacement;
            a.peace=turn+27+dice(geo,b.id*7,18);d.peace=turn+15;
            // Only pressure on the defenders damages morale. A wider defensive victory
            // can never increase the bill, including across the capture threshold.
            int shock=(routed?0:9)+right+Math.min(45,Math.max(0,fire-shield)/2);
            t.order=Math.max(routed?1:0,t.order-shock);
            String summary;
            if(t.order==0||t.residents==0||fire>shield&&dice(geo,719+b.id,9)==0){
                desert(t,b.defender,"战火摧毁守备");
                summary=t.name+"战后荒废";
            }else if(fire>shield){
                occupy(t,b.attacker);t.paint=-2;t.order=Math.min(42,t.order);t.peace=turn+39;t.progress=0;
                int cargo=Math.min(Math.min(18,d.grain),Math.max(0,a.room(1)));d.issue(cargo,0,0,"失守 "+t.name);a.accept(1,cargo,"易帜 "+t.name);
                if(cargo>0)note(b.attacker,b.defender,2,t,t.name+"易主，"+banner(b.attacker)+"接收守方粮食 "+cargo);
                taken++;summary=t.name+"易帜，"+banner(b.attacker)+"进驻";
            }else{
                t.peace=turn+24;agreed++;
                if(!routed){
                    var payer=stores(t);
                    int rock=Math.min(15,payer.stone),wood=Math.min(10,payer.wood);
                    payer.issue(0,wood,rock,"修缮 "+t.name);
                    note(b.attacker,b.defender,2,t,t.name+"修缮，守方支出木 "+wood+" 石 "+rock);
                }
                summary=banner(b.defender)+"守住"+t.name+(routed?"，来军尽失":"");
            }
            aftermath(b,t,summary+" · "+development,"攻损 "+left+" 守损 "+right+" 民 "+(before+b.civilians)+"→"+t.residents+" 民心 "+old+"→"+t.order);
            it.remove();
        }
    }
    /** Scouts make a round trip. Occupied ground is never harvested. */
    void freight(Journey j,Town t,String result){
        lastDelivery=(t==null?banner(j.house):t.name)+j.mission()+"队"+result;
        realms[j.house].delivery=lastDelivery;
        note(j.house,-1,2,t,lastDelivery);
    }
    private boolean deliver(Journey j,Town t){
        Realm r=realms[j.house];
        int aboard=j.carrying();
        int paid=r.accept(j.role,aboard,"旅队 #"+j.id+" "+t.name);
        if(paid>0){
            if(j.signed==0)r.missions++;
            j.signed+=paid;r.received+=paid;
        }
        if(j.carrying()>0){
            if(!j.waiting||paid>0)freight(j,t,"入库 "+paid+j.unit()+"，仓满暂存 "+j.carrying()+j.unit());
            j.waiting=true;return false;
        }
        if(j.lostMask!=0)r.damaged++;
        String condition=j.salvaged!=0?"接回遗货":j.survivors()==1?"折损一人":aboard==0?"空返":"归来";
        freight(j,t,condition+"，入库 "+paid+j.unit());
        return true;
    }
    // The return load belongs to a second, real supplier. An old dispatch
    // without a confirmed outbound purchase cannot mint its forecast cargo.
    private void load(Journey j,IntPredicate veto){
        j.load=0;
        if(j.supplier<0||j.supplier==j.house||!controlsHome(j.supplier)||!permitted(j.house,j.supplier,j.role==1)||
            veto.test(tile((j.fromX+j.toX)/2,(j.fromZ+j.toZ)/2)))return;
        var buyer=realms[j.house];var seller=realms[j.supplier];
        int lots=Math.min(Math.min(buyer.treasury,seller.room(4)),Math.min(j.amount,
            Math.max(0,seller.amount(j.role)-floor(j.role)))/3);
        if(lots<=0)return;
        String event="旅队 #"+j.id+" "+banner(j.supplier)+" → "+banner(j.house);
        seller.spend(j.role,3*lots,event);
        buyer.spend(4,lots,event);
        seller.accept(4,lots,event);
        j.load=3*lots;
        buyer.trade++;shipments++;
    }
    private static int floor(int role){return role==1?48:role==2?32:24;}
    private void voyage(Survey geo,IntPredicate veto){
        for(var i=journeys.iterator();i.hasNext();){
            Journey j=i.next();var t=town(j.base);
            if(j.survivors()==0){
                realms[j.house].lostCrews++;freight(j,t,"全队遇难，未交货");i.remove();continue;
            }
            if(t==null||t.occupier!=j.house){
                freight(j,t,"因驻地陷落撤离，损失 "+Math.max(0,j.load-j.signed)+j.unit());i.remove();continue;
            }
            if(turn>=j.arrival&&j.load<0)load(j,veto);
            if(turn>=j.finish&&deliver(j,t))i.remove();
        }
        if(turn<21)return;
        Realm r=realms[turn%8];
        if(!departures(r.id)||r.nextMission>turn||r.grain<9||r.treasury<1||
            journeys.stream().anyMatch(j->j.house==r.id))return;
        var starts=towns.stream().filter(t->t.occupier==r.id&&t.facilities()>=3&&contest(t.id)==null).toList();
        if(starts.isEmpty())return;
        Town home=starts.get(dice(geo,r.id+57,starts.size()));
        int need=r.grain<24?1:r.wood<26?2:r.stone<18?3:0;
        if(need==0)return;
        Hub goal=null;
        int nearest=Integer.MAX_VALUE;
        for(Hub h:geo.hubs){
            if(h.type()!=0||!controlsHome(h.house())||h.house()==r.id||!permitted(r.id,h.house(),need==1)||
                realms[h.house()].amount(need)<floor(need)+3||realms[h.house()].room(4)<1||
                veto.test(tile((home.x+h.x())/2,(home.z+h.z())/2)))continue;
            int distance=dist(home.x,home.z,h.x(),h.z());
            if(distance<nearest){goal=h;nearest=distance;}
        }
        if(goal==null)return;
        Journey j=new Journey();j.id=nextJourney++;
        j.house=r.id;j.base=home.id;j.start=turn;j.fromX=home.x;j.fromZ=home.z;
        j.toX=goal.x();j.toZ=goal.z();j.supplier=goal.house();j.role=need;
        j.amount=Math.min(r.freightLimit(),3*r.treasury);j.arrival=turn+1+nearest/280;
        j.finish=turn+2*(j.arrival-turn);journeys.add(j);
        r.nextMission=j.finish+5+dice(geo,814+r.id,8);r.issue(3,0,0,"旅队 #"+j.id+" 行粮");
    }
    public void advance(Survey geo,IntPredicate veto,boolean allowWar){
        var revivals=develop(geo,veto,allowWar);
        Manors.relay(this,veto);
        Manors.council(this);
        for(var r:realms)r.peers.line.step(this,r);
        for(var t:revivals)diplomacy.resettled(this,t);
        diplomacy.step(this,geo,allowWar);
        convoys.step(this);
        outworks.step(this);
        for(var r:realms)r.fiscal.close(turn);
    }
    private boolean reliefRoad(Town t,IntPredicate veto){
        if(!t.surveyed||!t.claimed||t.fallen()||t.frozen||t.invalidWork()||!active(t.occupier)||
            t.work.unsafe||contest(t.id)!=null||t.occupier==0&&rebelling())return false;
        int x=(t.x+t.ax)/2,z=(t.z+t.az)/2;
        return !veto.test(Survey.tile(x,z))||!veto.test(Survey.tile(x+64,z))||!veto.test(Survey.tile(x,z+64));
    }
    /** The ordinary watch, also used by the fixed-government siege replay. */
    List<Town> develop(Survey geo,IntPredicate veto,boolean allowWar){
        List<Town> revivals=null;
        turn++;
        diplomacy.expire(this);
        for(var t:towns){
            var aid=t.accounts.aid;
            if(aid!=null&&aid.emergency&&aid.moving()&&!reliefRoad(t,veto))t.accounts.recall(this,t);
            t.accounts.step(this,t);
        }
        for(var t:towns){
            if(t.writ!=null)t.writ.step(this,t);
            if(t.service!=null)t.service.step(this,t);
        }
        migration();
        for(Realm r:realms){if(controlsFarm(r.id))r.outfarm.step(r,turn,veto);economy(r);}
        for(var t:towns){
            t.work.step(this,t,veto);
            if(t.lord!=0&&t.residents>0&&t.order>0&&t.local.grain<(t.made<2?12:SURVIVAL_GRAIN)&&
                !t.accounts.supplying()&&realms[t.occupier].grain>=44&&reliefRoad(t,veto))
                t.accounts.emergency(this,t);
        }
        for(var r:realms)r.fiscal.plan(this,r);
        for(Town t:towns){
            boolean fallen=t.fallen(),settled=t.stage>=1;
            settle(geo,t,t.accounts.grainComing(this,t)&&reliefRoad(t,veto),veto);
            if(fallen!=t.fallen()||settled!=(t.stage>=1))geo.ground.update(t);
            if(fallen&&!t.fallen()){
                if(revivals==null)revivals=new ArrayList<>();
                revivals.add(t);
            }
            if(t.stage>=1&&!t.fallen()&&(t.lord!=0||t.focus!=Development.AUTO))Development.work(this,t);
            Petition.checkRations(t);
        }
        Expedition.advance(this,allowWar);
        if(allowWar)resolve(geo);else standDown("停战");
        reconcile(allowWar);
        mobilize(geo,allowWar);
        // A victory or a restoration in this watch precedes every new survey.
        geo.ground.refresh();
        retrySite(geo,veto);
        // New departures retain their ordinary rotation.
        for(int i=0;i<8;i++){
            int h=(i+turn)%8;
            if(send(geo,realms[h],veto))break;
        }
        voyage(geo,veto);
        for(Realm r:realms)r.closeWatch();
        return revivals==null?List.of():revivals;
    }
    public void validate(){validate(true);}
    void validate(boolean resolveCustody){
        if(steward==null||!steward.valid(turn))throw new IllegalStateException("Invalid public works mandate");
        if(titleSeals==null||titleSeals.length!=24||Arrays.stream(titleSeals).anyMatch(n->n<0)||
            titles==null||titles.size()>22||titles.entrySet().stream().anyMatch(e->e.getKey()==null||
            !permanent(e.getKey())||e.getValue()==null||e.getValue()<0||e.getValue()>=8))
            throw new IllegalStateException("Invalid control register");
        if(founding!=null&&(!founding.valid()||edition<27||realms[0].government!=Government.values()[founding.government]))
            throw new IllegalStateException("Inconsistent founding charter");
        if(edition<FIRST_EDITION||edition>EDITION||turn<0||remainder<0||towns.size()>LandGrid.PARCELS||realms.length!=8||wars.size()>2||log.size()>100||journeys.size()>8)throw new IllegalStateException("Unexpected frontier ledger");
        for(int key:rejected)if(!LandGrid.valid(key)||!continent&&key>=LandGrid.TILES)
            throw new IllegalStateException("Invalid rejected parcel");
        Set<Integer> unique=new HashSet<>();
        Set<UUID> migrants=new HashSet<>();
        for(var battle:wars){
            if(battle.id<=0||battle.destination<=0||battle.destination>towns.size()||battle.attacker==battle.defender||
               battle.attacker<0||battle.attacker>7||battle.defender<0||battle.defender>7||battle.arrival<=battle.start||
               (battle.attacker==0||battle.defender==0)&&(edition<ARMY_EDITION||!diplomacy.declared(battle.attacker+battle.defender)
                   ||town(battle.destination)==null||town(battle.destination).occupier!=battle.defender)||
               battle.posts< -1||battle.posts>battle.local||battle.chargedA<0||battle.chargedA>battle.gone||
               battle.chargedD<0||battle.chargedD>battle.foes||
                battle.finish<battle.arrival||!unique.add(battle.id))throw new IllegalStateException("Bad campaign");
            battle.normalize();nextWar=Math.max(nextWar,battle.id+1);
        }
        unique.clear();
        for(var j:journeys)nextJourney=Math.max(nextJourney,j.id+1);
        for(var j:journeys){
            if(j.id==0)j.id=nextJourney++;
            if(j.base<=0||j.base>towns.size()||j.id<=0||j.people!=null&&j.people.length!=2||!unique.add(j.id)||
               j.house<0||j.house>7||j.role<1||j.role>4||j.amount<0||j.load< -1||
                j.arrival<=j.start||j.finish<=j.arrival||j.vitality==null||j.vitality.length!=2||
                (j.lostMask&~3)!=0||j.load>j.amount)throw new IllegalStateException("Bad caravan");
            if(j.signed<0||j.signed>Math.max(0,j.load)||j.supplier< -1||j.supplier>=8||j.supplier==j.house||j.supplier>=0&&j.role==4)
                throw new IllegalStateException("Invalid supplier");
            if(j.load<0&&turn>=j.arrival&&j.supplier<0)j.load=0;
        }
        unique.clear();
        for(Town t:towns){
            if(t.work==null||!t.work.valid(turn))throw new IllegalStateException("Invalid town lease "+t.id);
            if(t.style<0||t.style>7||t.layout<0||t.layout>(!continent||edition<19?0:edition<25?(t.builder==0?0:1):Town.latest(t.builder)))
                throw new IllegalStateException("Unknown border layout "+t.id+"/"+t.layout);
            if(t!=town(t.id)||!unique.add(t.tile())||!(continent?LandGrid.inside(t.x,t.z):Survey.inRange(t.x,t.z))||t.occupier>7||t.occupier< -1||
               t.builder<0||t.builder>7||t.stage< -1||t.stage>6||t.made<0||t.made>6||t.made>Math.max(0,t.stage)||
               t.name==null||t.censusNote==null||t.reason==null||t.biome<0||t.biome>=CLIMATES.length||
               !t.validMarch(migrants)||t.preserve.length>64||t.azimuth<0||t.azimuth>3||t.order<0||t.order>100||t.residents<0)
               throw new IllegalStateException("Bad charter "+t.id);
            if(t.purpose<0||t.purpose>3||t.pinned!=(t.purpose!=0)||t.pinned&&(t.builder!=0||t.reroutes!=0||
               t.originalX!=t.x||t.originalZ!=t.z)||t.autonomy<0||t.autonomy>2||t.allowance<0||t.allowance>1024||
               (t.permittedRanks&~28)!=0||t.commission<0||t.commission>6)
               throw new IllegalStateException("Bad building mandate "+t.id);
            if(t.hauls<0||t.loads==null||t.loads.length!=3)throw new IllegalStateException("Bad stores "+t.id);
            if(t.local==null||!t.local.valid()||t.seal<0||t.fallen()&&!t.local.empty())throw new IllegalStateException("Bad local account "+t.id);
            if(edition<9&&t.lord!=0)t.accounts.grant(turn);
            if(t.accounts==null||!t.accounts.valid(this,t))throw new IllegalStateException("Bad waybill "+t.id);
            // A waiver cleared the old balance. Before it expires only the
            // old defer action could have created debt and pushed back collection.
            var a=t.accounts;
            if(edition<15&&turn<a.exempt&&a.next>a.exempt+1&&a.owed>0){
                a.owed=0;a.notice=a.deferral();
            }
            if(t.focus==null||t.project==null||t.progressLocal<0||t.progressLocal>=3||t.lastJob==null||
               t.writ!=null&&!t.writ.valid(this,t)||t.service!=null&&!t.service.valid(this,t))
                throw new IllegalStateException("Bad local mandate "+t.id);
            for(int i=0;i<t.loads.length;i++)if(t.loads[i]==null||!t.loads[i].valid(i+1,t))
                throw new IllegalStateException("Bad local cargo "+t.id+"/"+(i+1));
        }
        int nests=0;
        for(int i=0;i<realms.length;i++){
            Realm r=realms[i];
            if(r==null||!r.valid()||r.fiscal==null||!r.fiscal.valid(turn)||r.outfarm==null||!r.outfarm.valid(original(i),turn)||r.id!=i||r.launches<0||r.launches>towns.size()||r.men<0||r.treasury<0||r.delivery==null||
                Math.min(r.grain,Math.min(r.wood,r.stone))<0)throw new IllegalStateException("Economy "+i);
            if(r.warehouse.inherited&&!dead(i))throw new IllegalStateException("Active crown cannot hold a civil estate");
            if(r.guardian!=null){
                if(i==0||founding==null||founding.egg==0||!r.guardian.valid(turn/DAY))
                    throw new IllegalStateException("Invalid royal egg "+i);
                nests++;
            }
            if(r.capitalLost<0||r.capitalLost>turn+1||r.extinct<0||r.extinct>turn+1||
                r.liberation<0||r.liberation>DAY||r.sovereigntyRevision<0||(r.fallenPosts&~0xfffff)!=0||
                i==0&&(r.capitalLost!=0||r.fallenPosts!=0)||r.capitalLost==0&&(r.exile!=0||r.extinct!=0||r.liberation!=0)||
                dead(i)&&(r.extinct<r.capitalLost||r.exile!=0||r.liberation!=0||count(i)>0)||
                r.capitalLost>0&&!dead(i)&&(r.exile<=0||town(r.exile)==null))
                throw new IllegalStateException("Invalid sovereignty "+i);
            if(edition<6)r.peers=new Peerage(i);
            if(edition<GOVERNMENT_EDITION)for(var n:r.peers.members){
                n.legacyMemories=0;
                for(var memory:n.memories)if(memory.source==null&&memory.office==null)n.legacyMemories++;
            }
            r.peers.validate(i);
            if(edition<11&&i!=0&&r.peers.ruler==0){
                var line=r.peers.line;
                line.until=turn+3;line.report="原王位空缺，王室摄政至第 "+line.until+" 轮";
            }
            if(!r.peers.line.valid(this,r))throw new IllegalStateException("Invalid succession "+i);
        }
        if(nests!=0&&nests!=7)throw new IllegalStateException("Incomplete royal egg register");
        for(var t:towns)if(t.lord!=0&&(t.fallen()||t.stage<1||realms[t.occupier].peers.find(t.lord)==null||
            t.lord==realms[t.occupier].peers.ruler||fief(t.lord)!=t))throw new IllegalStateException("Invalid fief "+t.id);
        if(lastBattle==null||lastCost==null||lastDelivery==null||log.stream().anyMatch(l->l==null||l.text==null))
            throw new IllegalStateException("Invalid report");
        convoys.validate(turn);
        outworks.validate(turn);
        if(annals==null||annals.length!=8)throw new IllegalStateException("Missing royal registers");
        for(var r:realms){
            if(edition<GOVERNMENT_EDITION)annals[r.id]=new Annals(r,turn,true);
            annals[r.id].validate(this,r);
        }
        if(edition<GOVERNMENT_EDITION)diplomacy=Diplomacy.legacy(this);
        diplomacy.validate(this);
        army.validate(this);
        if(resolveCustody)finishCustody();
        edition=EDITION;
    }
    void finishCustody(){
        for(int h=1;h<8;h++)if(!held(capital(h))&&ownerOf(capital(h))==0){
            // Development ledgers could have an active, seatless third country.
            settleCapital(h);
            Expedition.prune(this);
        }
        Warehouse.custody(this);
    }
}
