package realm.kingdoms;

import java.util.*;

/**
 * The court's records. No Level, entity references, client, wall clock or forced chunks.
 * Each file belongs to ONE player and ONE banner. A local seal and a realm's record
 * are deliberately separate. Forwarding a seal can never sentence a player twice.
 */
public final class Justice {
    public static final int EDITION=2, FLAGS=10, FRONTIER=LandGrid.FRONTIER;
    static final int LAST_SITE=LandGrid.LAST_SITE;
    public static final int CLEAR=0, OBSERVE=1, REFUSE=2, EXPEL=3, WANTED=4;
    public static final int MINUTE=1200, COST=8, MAX_DEBT=12, PEACE_TICKS=300;
    public static int gemCost(int debt){return COST+4*Math.max(0,debt-1);}
    public static int coinCost(int debt){return gemCost(debt)*100;}
    public static final int AFTER_CASE=2*MINUTE, AFTER_PAYMENT=MINUTE;
    private static final int DECAY=MINUTE/2, EXPEL_AT=32, REFUSE_AT=18, WATCH_AT=5;
    static final long OLD=-10_000_000L;
    public int edition=EDITION;
    long sequence;
    final Map<UUID,Account> people=new HashMap<>();
    final List<Testimony> runners=new ArrayList<>();
    final List<Dispatch> letters=new ArrayList<>();

    public record Place(int key,int house,int x,int z,String label) {
        public int distance(int a,int b){return (int)Math.round(Math.hypot((double)x-a,(double)z-b));}
    }
    public static final class Account {
        final Map<Integer,File> houses=new HashMap<>();
    }
    public static final class File {
        public int esteem,loss,debt,dead,violent,serial,loyalty=72,goodDeeds;
        public String felony="";
        public final List<String> history=new ArrayList<>();
        void add(String line){
            if(history.size()>=8)history.remove(0);
            history.add(line);
        }
        int consecutive,seasonCredit;
        long last=OLD,creditAt=OLD,peaceAt=OLD,riotAt,paidAt=OLD,lastDragon=OLD,nextParty;
        public boolean revolt;
        public String cause="",grace="",where="";
        public final Map<Integer,Mark> seals=new HashMap<>();
        // Small per-player cooldowns prevent repeated farming of one patient.
        final Map<UUID,Long> helped=new LinkedHashMap<>();
        public int standing(long now){
            int val=esteem-remainder(loss,last,now);
            if(debt>0)val=Math.min(val,-38-12*debt);
            return cap(val,-100,100);
        }
        public int grade(int key,long now){
            if(revolt)return WANTED;
            var m=seals.get(key);
            if(m==null)return CLEAR;
            if(m.writ>0&&debt>0)return WANTED;
            if(now<m.returnAt())return EXPEL;
            if(now<m.tradeAt())return REFUSE;
            return m.penalty(now)>=WATCH_AT?OBSERVE:CLEAR;
        }
        public int trade(int key,long now){
            if(grade(key,now)>=REFUSE)return 0;
            var m=seals.get(key);
            int bad=m==null?0:m.penalty(now);
            if(bad>=WATCH_AT)return bad>=12?24:12;
            return esteem>=50?-20:esteem>=20?-12:esteem>=10?-6:0;
        }
        public long quoteStamp(){return Math.max(last,paidAt);}
        public boolean matches(int quotedDebt,long stamp){return quotedDebt==debt&&stamp==quoteStamp();}
        public long readyAt(){return Math.max(last+AFTER_CASE,paidAt+AFTER_PAYMENT);}
        public boolean needsRelief(int h,long now){
            return debt>0||remainder(loss,last,now)>0||h==0&&(loyalty<68||revolt);
        }
    }
    public static final class Mark {
        int points, writ;
        long since,hot;
        public int penalty(long now){return remainder(points,since,now);}
        private long below(int threshold){
            return points<threshold?0L:since+MINUTE+(points-threshold+1L)*DECAY;
        }
        public long returnAt(){return Math.max(hot,below(EXPEL_AT));}
        public long tradeAt(){return Math.max(hot,below(REFUSE_AT));}
    }
    /** One completed action (including a whole sweep) witnessed at one incident. */
    public static final class Testimony {
        public long id,at;
        public UUID offender;
        public int house,gate,x,z;
        public String label="",subject="";
        public int deaths,civilians,children,hits,monarch;
        public boolean heavy,worker,defending,immediate,theft;
        // Co-witnesses ride independently. Only the first surviving messenger delivers.
        final Map<UUID,Long> eyes=new LinkedHashMap<>();
        public long eta(){long t=Long.MAX_VALUE;for(long n:eyes.values())t=Math.min(t,n);return t;}
        public int voices(){return eyes.size();}
        private Testimony(){} // Gson
        public Testimony(UUID who,Place to,int x,int z,String name,long tick){
            offender=who;house=to.house();gate=to.key();label=to.label();this.x=x;this.z=z;
            subject=name;at=tick;
        }
        public Testimony add(boolean fatal,boolean civilian,boolean child,boolean serious){
            hits++;heavy|=serious||fatal;
            if(fatal){deaths++;if(civilian)civilians++;if(child)children++;}
            return this;
        }
        public void tell(UUID id,boolean instant){
            if(instant)immediate=true;
            if(eyes.size()<24||instant&&eyes.size()<48)eyes.putIfAbsent(id,at);
        }
    }
    static final class Dispatch {
        UUID player;
        int house,key,seal,monarch;
        boolean defending;
        long due;
        Dispatch(UUID who,int h,int k,int n,long time){player=who;house=h;key=k;seal=n;due=time;}
    }
    public enum Type { WARNING, ASSAULT, WARRANT, ARRIVAL, DEFENCE, RELIEF, ULTIMATUM, INSURGENCY, RECONCILED, HIGHER, FIELD }
    public record Event(UUID who,int house,int key,Type type,String text,long caseId,int monarch,boolean defending){}
    public interface Sink { void send(Event change); }
    public record Verdict(boolean filed,boolean danger,boolean urgent,boolean felony){}
    public enum Help { CARE, DEFENCE, DRAGON }
    private static final Verdict NONE=new Verdict(false,false,false,false);
    public static int cap(int n,int a,int b){return Math.max(a,Math.min(n,b));}
    static int remainder(int value,long since,long now){
        return Math.max(0,value-(int)Math.min(110,Math.max(0,now-since-MINUTE)/DECAY));
    }
    public static boolean realm(int h){return h>=0&&h<FLAGS;}
    public static boolean isSerious(float damage,float health,float max){
        return damage>=Math.max(4f,Math.min(6f,.30f*max))||health-damage<=.25f*max;
    }
    public File peek(UUID id,int h){
        Account a=people.get(id);return a==null?null:a.houses.get(h);
    }
    private File open(UUID id,int h){
        if(!realm(h))throw new IllegalArgumentException("Invalid crest");
        return people.computeIfAbsent(id,k->new Account()).houses.computeIfAbsent(h,k->new File());
    }
    public int grade(UUID who,int h,int site,long now){
        File f=peek(who,h);return f==null?CLEAR:f.grade(site,now);
    }
    public long nextNews(UUID id,int h,int key){
        long soon=Long.MAX_VALUE;
        for(Dispatch d:letters)if(d.house==h&&d.key==key&&id.equals(d.player))soon=Math.min(soon,d.due);
        return soon;
    }
    public int waiting(UUID id,int h){
        int n=0;for(Testimony t:runners)if(t.house==h&&id.equals(t.offender))n++;
        return n;
    }
    public long firstReport(UUID who,int h){
        long eta=Long.MAX_VALUE;
        for(Testimony t:runners)if(t.house==h&&who.equals(t.offender))eta=Math.min(eta,t.eta());
        return eta;
    }
    public boolean knownCourier(UUID id){
        for(Testimony t:runners)if(t.eyes.containsKey(id))return true;
        return false;
    }
    /** Death cancels an undelivered voice. Merely streaming a unit out is NOT death. */
    public boolean silence(UUID witness){
        boolean changed=false;
        for(var it=runners.iterator();it.hasNext();){
            var t=it.next();if(t.eyes.remove(witness)!=null)changed=true;
            if(t.eyes.isEmpty())it.remove();
        }
        return changed;
    }
    public static int travel(int distance,int witnesses,boolean local){
        int head=local?90:400;
        return Math.max(local?40:260,(int)((head+Math.min(2900,distance*(local?3:2)))*10L/
                (10+Math.min(9,Math.max(0,witnesses-1)*2))));
    }
    public Verdict report(Testimony a,Place target,boolean local,Collection<Place> sites,Sink sink){
        if(a.hits<=0||a.eyes.isEmpty()||!realm(a.house)||a.id!=0||target==null||
                a.house!=target.house()||a.gate!=target.key())return NONE;
        a.id=++sequence;
        if(local&&a.immediate)return convict(a,sites,a.at,sink);
        int n=a.voices();
        long due=a.at+travel(target.distance(a.x,a.z),n,local);
        for(var e:a.eyes.entrySet())e.setValue(due);
        // Coalesce bursts of repeated attacks relayed by the very same witnesses.
        // Do not give evidence for a later murder to somebody who never saw it.
        if(runners.size()>=64){
            for(Testimony b:runners)if(b.house==a.house&&b.offender.equals(a.offender)&&b.gate==a.gate&&
                    b.theft==a.theft&&b.eyes.keySet().equals(a.eyes.keySet())&&b.deaths==0&&a.deaths==0){
                b.heavy=true;b.hits=Math.min(512,b.hits+a.hits);return NONE;
            }
        }
        if(runners.size()>=192){
            var weak=runners.stream().filter(q->q.deaths==0).findFirst().orElse(null);
            if(weak==null)return NONE;
            runners.remove(weak);
        }
        runners.add(a);
        return NONE;
    }
    /** A sentry may interview an eyewitness at the scene, never a distant scout en route. */
    public boolean interview(UUID witness,int gate,int h,long now){
        boolean changed=false;
        for(var t:runners)if(t.gate==gate&&t.house==h&&t.eyes.containsKey(witness)&&t.eta()>now){
            t.eyes.put(witness,now);changed=true;
        }
        return changed;
    }
    static Place place(Collection<Place> sites,int h,int key){
        for(Place p:sites)if(p.key()==key&&p.house()==h)return p;
        return null;
    }
    static Place nearest(Collection<Place> sites,int h,int x,int z){
        Place best=null;int n=Integer.MAX_VALUE;
        for(Place p:sites)if(p.house()==h){
            int d=p.distance(x,z);if(d<n){best=p;n=d;}
        }
        return best;
    }
    private static void emit(Sink sink,UUID player,int h,int k,Type type,String text){
        sink.send(new Event(player,h,k,type,text,0,0,false));
    }
    private static void sentence(Sink sink,Testimony a,Type type,String text){
        sink.send(new Event(a.offender,a.house,a.gate,type,text,a.id,a.monarch,a.defending));
    }
    private Verdict convict(Testimony t,Collection<Place> sites,long now,Sink sink){
        Place gate=place(sites,t.house,t.gate);
        if(gate==null){
            gate=nearest(sites,t.house,t.x,t.z);
            if(gate==null)return NONE;
            t.gate=gate.key();t.label=gate.label();
        }
        var f=open(t.offender,t.house);
        int h=t.house,k=t.gate;
        boolean king=h==0;
        boolean repeat=now-f.last<=MINUTE;
        f.consecutive=repeat?Math.min(12,f.consecutive+1):1;
        var m=f.seals.computeIfAbsent(k,q->new Mark());
        boolean first=!repeat&&f.grade(k,now)<REFUSE&&f.debt==0;
        boolean murder=t.deaths>0;
        boolean danger=murder||t.heavy||!first;
        f.loss=remainder(f.loss,f.last,now);f.last=now;f.where=t.label;
        if(!danger){
            f.cause=t.theft?"擅取公仓物资":t.defending?"协防误伤":t.hits>1?"横扫误伤":"轻伤"+t.subject;
            f.add(t.label+" · "+f.cause+" · 劝止");
            sentence(sink,t,Type.WARNING,(king?"陛下，请收手！":"卫兵警告：请收手！")+f.cause+"，首次不罚。");
            return new Verdict(true,false,false,false);
        }
        int harm=murder?Math.min(88,28*t.deaths+12*t.civilians+12*t.children):
                (t.heavy?18:10)+Math.min(10,Math.max(0,f.consecutive-2)*3);
        if(king&&!murder)harm=Math.max(6,harm-3);
        // Use the previous local memory, not distant, as-yet-undelivered charges.
        int prior=m.penalty(now);
        int old=f.loss;
        f.violent++;f.dead+=t.deaths;
        f.esteem=Math.max(0,f.esteem-(harm+1)/2);
        f.loss=cap(old+harm,0,100);
        m.points=cap(prior+harm,0,100);m.since=now;
        m.hot=now+(murder?1250:t.heavy?750:480);
        boolean felony=murder||prior<52&&m.points>=52;
        boolean severe=felony||t.heavy||f.consecutive>=3;
        String what=t.theft?"盗取公仓物资":murder?(t.monarch!=0?"弑君":t.children>0?"杀害幼童":"杀害"+t.subject)+(t.deaths>1?"等"+t.deaths+"人":""):
                (t.heavy?"重伤":"接连袭击")+t.subject;
        f.cause=what;
        f.add(t.label+" · "+what+(felony?" · 立案":" · 驱逐"));
        if(felony){
            int added=t.monarch!=0?Math.max(4,t.deaths+3):Math.max(1,t.deaths);
            f.debt=Math.min(MAX_DEBT,f.debt+added);
            f.felony=t.label+" · "+what;
            m.writ=++f.serial;
            dispatch(t,f,sites,now);
        }
        sentence(sink,t,felony?Type.WARRANT:Type.ASSAULT,what+(felony?
                "，已立重案，文书正在传递。":"，守军出面制止。")+"  J → R 查看");
        if(king)loyalty(t.offender,f,-(murder?20*t.deaths+4*t.civilians+4*t.children:Math.max(6,harm/2)),now,sink);
        return new Verdict(true,true,severe,felony);
    }
    private void dispatch(Testimony t,File f,Collection<Place> sites,long now){
        var source=place(sites,t.house,t.gate);
        if(source==null)return;
        var order=new ArrayList<Place>();
        for(var p:sites)if(p.house()==t.house&&p.key()!=t.gate&&f.grade(p.key(),now)!=WANTED)order.add(p);
        order.sort(Comparator.comparingInt((Place p)->p.distance(source.x(),source.z())).thenComparingInt(Place::key));
        long previous=now;
        for(Place p:order){
            long due=Math.max(previous+180,now+travel(p.distance(source.x(),source.z()),t.voices(),false));
            long old=nextNews(t.offender,t.house,p.key());
            if(old<=due){previous=old;continue;}
            previous=due;
            letters.removeIf(d->d.house==t.house&&d.key==p.key()&&t.offender.equals(d.player));
            var letter=new Dispatch(t.offender,t.house,p.key(),f.serial,due);
            letter.monarch=t.monarch;letter.defending=t.defending;
            letters.add(letter);
        }
    }
    /** Include a new garrison after a town grows or changes hands. No retroactive hunting. */
    public boolean forward(Collection<Place> sites,long now){
        boolean dirty=false;
        for(var e:people.entrySet())for(var q:e.getValue().houses.entrySet()){
            var f=q.getValue();if(f.debt<=0)continue;
            int h=q.getKey();
            for(var p:sites)if(p.house()==h&&f.grade(p.key(),now)!=WANTED&&nextNews(e.getKey(),h,p.key())==Long.MAX_VALUE){
                Place origin=sites.stream().filter(a->a.house()==h&&f.grade(a.key(),now)==WANTED).findFirst().orElse(null);
                int distance=origin==null?800:origin.distance(p.x(),p.z());
                letters.add(new Dispatch(e.getKey(),h,p.key(),f.serial,now+travel(distance,1,false)));dirty=true;
            }
        }
        return dirty;
    }
    public boolean advance(long now,Collection<Place> sites,Sink sink){
        boolean dirty=false;
        for(var it=runners.iterator();it.hasNext();){
            var t=it.next();
            if(t.eta()>now)continue;
            it.remove();dirty=true;
            convict(t,sites,now,sink);
        }
        for(var it=letters.iterator();it.hasNext();){
            var d=it.next();
            if(d.due>now)continue;
            it.remove();dirty=true;
            var p=place(sites,d.house,d.key);
            var f=peek(d.player,d.house);
            if(f==null||f.debt<=0||p==null||f.grade(d.key,now)==WANTED)continue;
            var m=f.seals.computeIfAbsent(d.key,k->new Mark());
            m.writ=d.seal;
            f.add(p.label()+" · 收到通缉令");
            sink.send(new Event(d.player,d.house,d.key,Type.ARRIVAL,p.label()+
                (d.monarch!=0?"收到弑君通缉文书":"收到通缉文书")+"，守军将按画像认人。",0,d.monarch,d.defending));
        }
        for(var e:people.entrySet()){
            var f=e.getValue().houses.get(0);
            if(f==null||f.revolt||f.riotAt==0||now<f.riotAt)continue;
            f.riotAt=0;
            if(f.loyalty<=12){
                f.revolt=true;
                emit(sink,e.getKey(),0,0,Type.INSURGENCY,"橙旗叛乱！禁卫倒戈，各镇停工。请在声望页赈济，并把民心恢复到 40。");
            }
            dirty=true;
        }
        return dirty;
    }
    public enum Rule { REVOLT, NEAR_REVOLT, GUARD_DEFIANCE, TEAMS_HALTED, FOLKS_LEAVING, UNREST, UNITED, STABLE }
    public static Rule ruleCode(int value,boolean rebel){
        if(rebel)return Rule.REVOLT;
        if(value<=12)return Rule.NEAR_REVOLT;
        if(value<22)return Rule.GUARD_DEFIANCE;
        if(Mandate.assess(value,false)==Mandate.LOW_MORALE)return Rule.TEAMS_HALTED;
        if(value<42)return Rule.FOLKS_LEAVING;
        if(value<55)return Rule.UNREST;
        if(value>=85)return Rule.UNITED;
        return Rule.STABLE;
    }
    public static String rule(int value,boolean rebel){
        return switch(ruleCode(value,rebel)){
            case REVOLT->"叛乱";
            case NEAR_REVOLT->"濒临叛乱";
            case GUARD_DEFIANCE->"禁卫抗命";
            case TEAMS_HALTED->"拒绝出征";
            case FOLKS_LEAVING->"居民出走";
            case UNREST->"民心不安";
            case UNITED->"万众一心";
            case STABLE->"安定";
        };
    }
    private static void loyalty(UUID who,File f,int delta,long now,Sink sink){
        String before=rule(f.loyalty,f.revolt);
        f.loyalty=cap(f.loyalty+delta,0,100);
        if(f.revolt&&f.loyalty>=40&&f.debt==0){
            f.revolt=false;f.riotAt=0;
            emit(sink,who,0,0,Type.RECONCILED,"民心回升，叛乱平息。禁卫与开拓队恢复听令。");
        }else if(!f.revolt&&f.loyalty<=12){
            if(f.riotAt==0){
                f.riotAt=now+3L*MINUTE;
                emit(sink,who,0,0,Type.ULTIMATUM,"陛下，民心濒临崩溃！三分钟内救人、护城或赈济，把民心恢复到 13 可避免叛乱。");
            }
        }else f.riotAt=0;
        String after=rule(f.loyalty,f.revolt);
        if(!before.equals(after))emit(sink,who,0,0,Type.HIGHER,"民心 "+f.loyalty+" · "+after+"。按 J → R 查看。");
    }
    public boolean help(UUID who,int h,UUID patient,Help reason,long now,Sink sink){
        if(!realm(h))return false;
        var f=open(who,h);
        if(now-f.last<400||now-f.helped.getOrDefault(patient,OLD)<3L*MINUTE)return false;
        if(now-f.creditAt>=MINUTE){f.creditAt=now;f.seasonCredit=0;}
        boolean dragon=reason==Help.DRAGON;
        if(dragon&&now-f.lastDragon<2L*MINUTE||!dragon&&f.seasonCredit>=9)return false;
        if(f.helped.size()>=24)f.helped.remove(f.helped.keySet().iterator().next());
        f.helped.put(patient,now);
        int gain=dragon?18:Math.min(9-f.seasonCredit,reason==Help.CARE?5:4);
        if(dragon)f.lastDragon=now;else f.seasonCredit+=gain;
        f.goodDeeds++;
        f.grace=dragon?"击退袭城的野龙":reason==Help.CARE?"救治伤员":"保护城镇";
        if(f.debt==0){
            int rest=Math.min(gain,remainder(f.loss,f.last,now));
            f.esteem=Math.min(100,f.esteem+gain-rest);f.loss=Math.max(0,f.loss-rest);
            for(var m:f.seals.values())m.points=Math.max(0,m.points-gain);
        }
        f.add(f.grace+(f.debt>0?" · 有功，重案未清":" · 信任 +"+gain));
        if(h==0)loyalty(who,f,dragon?16:reason==Help.CARE?6:3,now,sink);
        emit(sink,who,h,-1,Type.DEFENCE,f.grace+(f.debt==0?"，信任 +"+gain:"。善举记下了，重案仍需赔偿。"));
        return true;
    }
    public boolean stability(UUID ruler,long now,Sink sink){
        var f=peek(ruler,0);
        if(f==null||f.revolt||now-f.last<MINUTE||now-f.peaceAt<MINUTE||f.loyalty>=72||f.debt>0&&f.loyalty>=40)return false;
        f.peaceAt=now;
        loyalty(ruler,f,2,now,sink);return true;
    }
    public enum Relief { NONE, TESTIMONY, COOLDOWN, READY }
    public Relief relief(UUID who,int h,long now){
        var f=peek(who,h);
        if(f==null||!f.needsRelief(h,now))return Relief.NONE;
        if(waiting(who,h)>0)return Relief.TESTIMONY;
        return now<f.readyAt()?Relief.COOLDOWN:Relief.READY;
    }
    public boolean canPay(UUID who,int h,long now){return relief(who,h,now)==Relief.READY;}
    /** Caller atomically checks & removes the quoted amount on the server thread. */
    public boolean pay(UUID who,int h,long now,Sink sink){
        if(!canPay(who,h,now))return false;
        var f=peek(who,h);f.paidAt=now;
        f.debt=Math.max(0,f.debt-1);
        if(f.debt==0){
            letters.removeIf(d->d.house==h&&who.equals(d.player));
            f.loss=0;
            for(var m:f.seals.values()){m.writ=0;m.hot=0;m.points=0;}
            f.consecutive=0;
        }
        if(h==0)loyalty(who,f,18,now,sink);
        f.add(f.debt==0?"赔偿送达 · 重案已清":"赔偿送达 · 仍欠 "+f.debt+" 份");
        if(f.debt==0)f.felony="";
        emit(sink,who,h,-1,Type.RELIEF,f.debt>0?"赔偿送达，仍欠 "+f.debt+" 份。":
             f.revolt?"赔偿已清，仍需恢复民心。":"赔偿送达，已获赦免。旧案留档，不再追捕。");
        return true;
    }
    public void validate(){
        if(edition<1||edition>EDITION||runners.size()>192)throw new IllegalStateException("Unsupported record of justice");
        for(var a:people.values())for(var row:a.houses.entrySet()){
            var f=row.getValue();
            if(!realm(row.getKey())||f==null||f.cause==null||f.where==null||f.grace==null||f.felony==null||
                   f.history.contains(null)||f.helped.containsValue(null)||f.debt<0||f.debt>MAX_DEBT||
               f.loyalty<0||f.loyalty>100||f.seals.size()>LAST_SITE+1||f.history.size()>8||f.helped.size()>24)
                throw new IllegalStateException("Invalid court ledger");
            for(var seal:f.seals.values())if(seal==null||seal.points<0||seal.points>100||seal.writ<0)
                throw new IllegalStateException("Invalid local seal");
        }
        for(var t:runners)if(!realm(t.house)||t.offender==null||t.id<=0||t.label==null||t.subject==null||
                t.monarch!=0&&(t.deaths==0||!royal(t.monarch,t.house))||
                t.eyes.size()>48||t.eyes.isEmpty()||t.eyes.containsValue(null))
            throw new IllegalStateException("Invalid testimony");
        for(var letter:letters)if(letter.player==null||!realm(letter.house)||letter.seal<=0||
                letter.monarch!=0&&!royal(letter.monarch,letter.house))
            throw new IllegalStateException("Invalid warrant");
        edition=EDITION;
    }
    private static boolean royal(int person,int house){return house>0&&Peerage.belongs(person,house);}
}
