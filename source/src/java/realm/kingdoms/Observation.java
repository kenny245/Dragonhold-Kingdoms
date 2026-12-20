package realm.kingdoms;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.*;
import java.util.concurrent.atomic.LongAdder;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.*;
import static realm.kingdoms.Inspector.*;

/** Optional, server-thread observations. No state is saved or attached to
 * a player. Keep one person, one short timing sample and a bounded cashbook. */
final class Observation {
    private static Watch current;
    private static Trail trail;
    private static volatile Profile sample;
    private static Treasury treasury;

    static void clear(){current=null;trail=null;sample=null;treasury=null;}
    static void attach(Watch w){
        if(w!=current){clear();current=w;treasury=new Treasury();}
    }
    static void bind(IEventBus bus){
        bus.addListener(EventPriority.HIGHEST,false,TickEvent.ServerTickEvent.class,e->{
            if(e.phase==TickEvent.Phase.START&&sample!=null&&sample.open())sample.begin();
        });
        bus.addListener(EventPriority.LOWEST,false,TickEvent.ServerTickEvent.class,e->{
            if(e.phase==TickEvent.Phase.END&&current!=null)finish(current);
        });
    }
    static void finish(Watch w){
        if(Watch.running(w.world)!=w){clear();return;}
        if(sample!=null&&sample.open())sample.end(w);
        if(trail!=null&&w.world.getGameTime()<=trail.until)trail.capture(w);
        if(w.frontier!=null)treasury.capture(w);
    }
    static String person(Watch w,People.Person person,Human h,String op){
        attach(w);
        long now=w.world.getGameTime();
        if(trail==null||!trail.id.equals(person.id)){
            trail=new Trail(person.id,now);
            trail.capture(w);
        }
        var out=new StringBuilder("sample "+trail.first+".."+trail.until);
        if(h!=null)out.append("\n").append(Trail.status(h));
        if(op.equals("trace")){
            for(var row:trail.rows)out.append("\n").append(row);
            if(now>trail.until){
                trail=new Trail(person.id,now);trail.capture(w);
                out.append("\nPrevious trace ended. New trace until ").append(trail.until);
            }
        }
        if(op.equals("why")){
            out.append("\n").append(trail.choice);
            if(!trail.rows.isEmpty())out.append("\n").append(trail.rows.getLast());
        }
        if(op.equals("interaction"))out.append("\nlast conversation ").append(trail.answer).append(" privateReceipt=").append(person.handover);
        return out.toString();
    }
    static void street(Human h,long now){
        var p=sample;
        if(p!=null&&p.open())p.decisions++;
        if(trail!=null&&trail.id.equals(h.getUUID())&&now<=trail.until)trail.choice="Priority branch. See actual activity and timers above.";
    }
    static void choice(Human h,boolean shift,boolean night,boolean freight,Temper.Act selected,long now){
        if(trail==null||!trail.id.equals(h.getUUID())||now>trail.until)return;
        var scores=new EnumMap<Temper.Act,Integer>(Temper.Act.class);
        var traits=h.person.traits();var b=h.person.body;
        for(var act:Temper.Act.values())scores.put(act,traits.rate(act,b,shift,night,false,0));
        var top=scores.entrySet().stream().sorted(Map.Entry.<Temper.Act,Integer>comparingByValue().reversed()).limit(3).toList();
        // A score is not a reservation or a licence. Actual comparisons include
        // the worker's current commitment; safety, needs and assignments preempt it.
        String reason=switch(selected){
            case EAT->"meal due";case REST->"rest or injury";case SLEEP->"night or fatigue";case COVER->"danger";
            case BUILD->"signed assignment until "+h.person.sentUntil;
            default->h.isBaby()?"child, no job":freight?"unfinished public load":
                !shift?"work unavailable outside shift":"shift, includes task hysteresis";
        };
        trail.choice="@"+now+" "+h.day.action+" -> "+selected+" ("+reason+") shift="+shift+" night="+night+
            " top 3 potential scores (no friend/crowd) "+top+" walk="+scores.get(Temper.Act.WALK)+" work="+scores.get(Temper.Act.WORK);
    }
    static void reply(ParleyWire.Page page,long now){
        if(trail==null||!trail.id.equals(page.person())||now>trail.until)return;
        StringJoiner allowed=new StringJoiner("/");
        if(page.has(ParleyWire.TRADE))allowed.add("trade");
        if(page.has(ParleyWire.CIVIL))allowed.add("civilian");
        if(page.has(ParleyWire.GUARD))allowed.add("guard");
        if(page.has(ParleyWire.ORDERS))allowed.add("orders");
        if(page.has(ParleyWire.HURT))allowed.add("hurt");
        trail.answer="@"+now+" "+page.reply()+" flags="+allowed+" receipt="+page.receipt();
    }
    private static final class Trail {
        final UUID id;
        final long first,until;
        String prior="",last="",choice="Awaiting a decision. Repeat after the next reevaluation.",answer="none sampled";
        final Deque<String> rows=new ArrayDeque<>();
        int[] previous;
        Trail(UUID id,long now){this.id=id;first=now;until=now+600;}
        static String status(Human h){
            var b=h.person.body;var d=h.day;
            String owner=h.guard()?"watch "+h.order.job:h.crew()?"assigned crew":h.isSleeping()?"sleeping":
                d.meeting!=null?"reserved meeting":d.visitor!=null?"player visit":"daily routine";
            return "owner="+owner+" current="+d.action+" danger="+d.danger+" coverUntil="+d.safeAfter+" hungry/tired/sleep/startled="+
                b.hungry+"/"+b.tired+"/"+b.sleepy+"/"+b.startled+" next="+d.next+" foodRetry="+d.askAfter+
                " bedRetry="+d.sleepAfter+" pathRetry="+d.routeAt+" lastMealReceipt="+b.lastMeal+" alert="+b.alarm;
        }
        void capture(Watch w){
            var person=w.book.people.get(id);
            if(person==null)return;
            long now=w.world.getGameTime();
            var seen=person.memory.recent;
            var event=seen.isEmpty()?null:seen.get(seen.size()-1);
            var h=w.world.getEntity(id) instanceof Human live&&live.person==person&&person.current(live.ticket)?live:null;
            var job=w.frontier==null?null:w.frontier.ledger.harvest.carriers.get(id);
            String action=h==null?person.living()?"away":"dead":h.guard()?h.order.job.toString():h.day.action.toString();
            String state=action+" event="+(event==null?"-":"#"+event.id+"/"+event.kind)+
                (h==null?"":" path="+(h.getNavigation().isDone()?"end":h.getNavigation().getTargetPos())+
                    " meeting="+(h.day.meeting!=null)+" visitor="+(h.day.visitor!=null)+" seat="+h.day.spot)+
                (job==null?"":" load=#"+job.ticket+"/"+job.amount()+" -> "+point(job.target));
            if(last.equals(state))return;
            var b=person.body;
            if(rows.size()==12)rows.removeFirst();
            int[] values={b.energy,b.stamina,b.fatigue,b.pain,b.shock,b.stress};
            int[] change=values.clone();
            if(previous!=null)for(int i=0;i<change.length;i++)change[i]-=previous[i];
            rows.add("@"+now+" "+ref(id)+" epoch="+person.epoch+" "+(h==null?point(person.position):h.blockPosition().toShortString())+
                " "+prior+" -> "+state+" energy/stamina/fatigue/pain/shock/stress"+(previous==null?"=":" delta=")+Arrays.toString(change));
            previous=values;last=state;prior=action;
        }
    }

    static void bytes(int count){var p=sample;if(p!=null&&p.open())p.bytes.add(count);}
    static String profile(Watch w,boolean start){
        attach(w);
        if(start||sample==null)sample=new Profile(w);
        var p=sample;var world=w.world;long now=world.getGameTime();
        int near=0,street=0,far=0,off=0;
        for(var person:w.book.people.records())if(person.living()){
            if(!person.present){off++;continue;}
            if(!(world.getEntity(person.id) instanceof Human h)){far++;continue;}
            double d=Double.POSITIVE_INFINITY;
            for(var user:world.players())if(!user.isSpectator()&&user.isAlive())d=Math.min(d,h.distanceToSqr(user));
            if(d<=48*48)near++;else if(d<=128*128)street++;else far++;
        }
        long oldest=0;
        if(w.frontier!=null)for(var load:w.frontier.ledger.harvest.carriers.values())
            if(load.amount()!=0)oldest=Math.max(oldest,now-load.at);
        return "live within 48/128/beyond="+near+"/"+street+"/"+far+" records offstage="+off+" oldest cargo idle ticks="+oldest+
            "\nsample "+p.ticks+"/200 decisions="+p.decisions+" peak/tick="+p.peak+" street paths="+p.paths+" denied="+p.denied+
            " chunks net="+p.chunks+" replies bytes="+p.bytes.sum()+"\nserver CPU us="+(p.cpuAvailable?p.cpu/1000:"unavailable")+
            " elapsed us="+p.elapsed/1000+" max us="+p.max/1000;
    }
    private static final class Profile {
        final ThreadMXBean bean=ManagementFactory.getThreadMXBean();
        final boolean cpuAvailable=bean.isCurrentThreadCpuTimeSupported()&&bean.isThreadCpuTimeEnabled();
        final LongAdder bytes=new LongAdder();
        final int base,initialPaths,initialDenied;
        volatile int ticks;
        int decisions,previous,peak,paths,denied,chunks;
        long began,wall,elapsed,cpu,max;
        Profile(Watch w){
            base=w.world.getChunkSource().getLoadedChunksCount();initialPaths=w.streets.paths;initialDenied=w.streets.denied;
        }
        boolean open(){return ticks<200;}
        void begin(){
            previous=decisions;began=System.nanoTime();if(cpuAvailable)wall=bean.getCurrentThreadCpuTime();
        }
        void end(Watch w){
            if(began==0)return;
            long time=System.nanoTime()-began;began=0;
            elapsed+=time;max=Math.max(max,time);if(cpuAvailable)cpu+=bean.getCurrentThreadCpuTime()-wall;
            peak=Math.max(peak,decisions-previous);ticks++;
            paths=w.streets.paths-initialPaths;denied=w.streets.denied-initialDenied;
            chunks=w.world.getChunkSource().getLoadedChunksCount()-base;
        }
    }

    static String funds(Watch w,int from,int to){
        attach(w);
        if(from>to||to>w.frontier.sim.turn)return "Expected first <= last <= current turn";
        treasury.capture(w);
        var result=new StringBuilder("Retained changes since turn "+treasury.first+" (observation, not a full historical ledger)");
        for(var r:treasury.rows)if(r.turn>=from&&r.turn<=to)result.append("\n").append(r.detail);
        if(from<treasury.first||treasury.truncated&&from==treasury.first)result.append("\nEarlier movements not observed or truncated.");
        return result.toString();
    }
    private record Row(int turn,String detail){}
    private static final class Treasury {
        final Deque<Row> rows=new ArrayDeque<>();
        int first=-1;
        boolean truncated;
        long revision=-1,cash=-1,market=-1,moving,due;
        int source=-1;
        int food,wood,stone,operating;
        void add(int turn,String value){
            if(rows.size()==64){rows.removeFirst();first=rows.getFirst().turn;truncated=true;}
            rows.addLast(new Row(turn,"T"+turn+" "+value));
        }
        void capture(Watch w){
            var f=w.frontier;var r=f.sim.realms[0];int turn=f.sim.turn;
            var sales=Commerce.existing(w.world);
            if(first<0){
                first=turn;
                add(turn,"opening "+r.balance()+" #"+r.revision());
                revision=r.revision();
                food=r.grain;wood=r.wood;stone=r.stone;operating=r.treasury;
            }
            if(r.revision()==revision&&(food!=r.grain||wood!=r.wood||stone!=r.stone||operating!=r.treasury))
                add(turn,"unexplained balance change without receipt "+r.balance());
            food=r.grain;wood=r.wood;stone=r.stone;operating=r.treasury;
            if(r.revision()!=revision){
                var lines=r.history();long changed=r.revision()-revision;
                if(changed>lines.size())add(turn,"gap "+(changed-lines.size())+" receipts no longer retained");
                for(int n=(int)Math.max(0,lines.size()-changed);n<lines.size();n++)add(turn,lines.get(n));
                add(turn,"closing "+r.balance()+" held="+r.held(1)+"/"+r.held(2)+"/"+r.held(3));
                revision=r.revision();
            }
            if(sales==null||sales.failed)return;
            var guild=sales.stock.guild.offices[0];
            if(cash!=guild.cash||market!=sales.sequence||moving!=guild.moving||due!=sales.stock.duties[0]){
                long explained=0;
                for(var receipt:sales.recent)if(market>=0&&receipt.id()>market&&receipt.coffer()){
                    explained+=receipt.debit();
                    add(turn,"coffer #"+receipt.id()+" transfer="+receipt.debit());
                }
                if(cash>=0&&moving>0&&guild.source==source&&guild.received==moving&&guild.cash-cash-explained==moving){
                    explained+=guild.received;
                    add(turn,"remittance from="+guild.source+" amount="+guild.received);
                }
                add(turn,"copper="+guild.cash+" due="+sales.stock.duties[0]+" moving="+guild.moving+
                    (cash<0?"":" unexplained="+(guild.cash-cash-explained)));
                cash=guild.cash;market=sales.sequence;due=sales.stock.duties[0];moving=guild.moving;source=guild.from;
            }
        }
    }
}
