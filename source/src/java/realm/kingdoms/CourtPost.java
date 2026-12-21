package realm.kingdoms;

import java.util.*;
import java.util.function.IntPredicate;

/** A small, one-way feed for the sovereign. Active requests are recomputed,
 * historical news is taken only from the newly appended part of the annals. */
public final class CourtPost {
    private CourtPost(){}
    public static final int RECENT=24, MAX_OPEN=LandGrid.PARCELS*3+3, MAX_TEXT=192;
    public enum Kind {
        REVOLT, ALARM, WRIT, APPEAL, HUNGER, LOW, MUSTER, DEFIANCE, TIMBER, STONE, CRISIS,
        REPORT, WORKS, TREASURY, AUSTERITY, SHORTAGE;
        public boolean urgent(){return this!=REPORT&&this!=WORKS&&this!=TREASURY;}
        public boolean hearing(){return switch(this){
            case WRIT,APPEAL,HUNGER,TIMBER,STONE,MUSTER,DEFIANCE->true;
            default->false;
        };}
    }
    // 'stamp' identifies a dated event or the deadline of a lord's reply.
    public record Letter(Kind kind,int town,int stamp,String place,String detail){
        public Letter {place=clip(place,48);detail=clip(detail,MAX_TEXT);}
        private static String clip(String s,int limit){
            if(s==null)return "";
            if(s.length()<=limit)return s;
            int end=limit-1;
            if(Character.isHighSurrogate(s.charAt(end-1)))end--;
            return s.substring(0,end)+"…";
        }
    }
    public record Batch(int turn,List<Letter> open,List<Letter> recent){
        public Batch {
            if(turn<0||open.size()>MAX_OPEN||recent.size()>RECENT)throw new IllegalArgumentException("Invalid court mail");
            open=List.copyOf(open);recent=List.copyOf(recent);
        }
    }
    private static Letter at(Expanse.Town t,Kind kind,int stamp,String text){
        return new Letter(kind,t==null?0:t.id,stamp,t==null?"":t.name,text);
    }
    public static boolean hearing(Expanse m,Expanse.Town t){
        return t!=null&&t.occupier==0&&t.stage>=1&&(t.writ!=null&&
            (t.writ.state==Writ.State.PETITION||t.writ.state==Writ.State.MUSTER)||
            t.defiantUntil>m.turn||Petition.current(m,t)!=Petition.NONE);
    }
    static List<Letter> pending(Expanse m,IntPredicate sealed){
        var list=new ArrayList<Letter>();
        if(!m.accepts())list.add(at(null,m.rebelling()?Kind.REVOLT:Kind.LOW,0,""));
        if(sealed.test(0))list.add(at(null,Kind.ALARM,0,""));
        var fiscal=m.realms[0].fiscal;
        if(fiscal.stressed())list.add(at(null,fiscal.state==Fiscal.State.CRISIS?
            Kind.SHORTAGE:Kind.AUSTERITY,fiscal.since,""));
        for(var t:m.towns){
            if(t.occupier!=0||t.stage<1)continue;
            if(sealed.test(Justice.FRONTIER+t.id))list.add(at(t,Kind.ALARM,0,""));
            var w=t.writ;
            if(w!=null&&w.state==Writ.State.PETITION)list.add(at(t,Kind.WRIT,w.issued+5,w.reason));
            else if(w!=null&&w.state==Writ.State.MUSTER)list.add(at(t,Kind.MUSTER,w.issued,""));
            else if(t.defiantUntil>m.turn)list.add(at(t,Kind.DEFIANCE,t.defiantUntil,""));
            var petition=Petition.current(m,t);
            if(petition!=Petition.NONE)list.add(at(t,Kind.valueOf(petition.name()),t.reviewAfter,""));
        }
        list.sort(Comparator.comparing(Letter::kind).thenComparingInt(Letter::stamp));
        return list;
    }
    /** Per server and recipient. A fresh login never replays old journal entries. */
    static final class Feed {
        private List<Letter> previous;
        private int cycle,turn;
        void reset(){previous=null;}
        Batch poll(Expanse m,IntPredicate alarm){
            var live=pending(m,alarm);
            var news=new ArrayList<Letter>();
            int added=previous==null?0:Math.max(0,Math.min(m.log.size(),m.cycle-cycle));
            for(int i=m.log.size()-1;i>=m.log.size()-added&&news.size()<RECENT;i--){
                var line=m.log.get(i);
                if(line.a!=0||line.b!=-1)continue;
                var kind=switch(line.kind){
                    case 0->Kind.REPORT;case 1->Kind.WORKS;case 2->Kind.TREASURY;case 4->Kind.CRISIS;
                    default->null;
                };
                if(kind==null)continue;
                // A lord's reply also writes a journal line. Present the actionable copy.
                if(kind==Kind.REPORT&&live.stream().anyMatch(l->l.town==line.where&&
                       (l.kind==Kind.WRIT||l.kind==Kind.DEFIANCE)))continue;
                news.add(new Letter(kind,line.where,line.at,"",line.text));
            }
            cycle=m.cycle;
            if(live.equals(previous)&&news.isEmpty()&&(turn==m.turn||live.isEmpty()))return null;
            turn=m.turn;previous=List.copyOf(live);
            return new Batch(turn,live,news);
        }
    }
    public enum Mode { ALL, URGENT, OFF }
    /** Client-side state belongs to the connection, not to a dimension.
     * Collapse bursts, discard withdrawn matters, and never make a decision. */
    public static final class Inbox {
        private List<Letter> open=List.of();
        private final List<Letter> history=new ArrayList<>();
        private final LinkedHashSet<Letter> waiting=new LinkedHashSet<>();
        private Mode mode=Mode.ALL;
        public static final int DURATION=160;
        private int turn,left,extra;
        private boolean connected;
        private Letter visible;
        public int turn(){return turn;}
        public int left(){return left;}
        public int extra(){return extra;}
        public Letter visible(){return visible;}
        public boolean connected(){return connected;}
        public Mode mode(){return mode;}
        public List<Letter> open(){return open;}
        public List<Letter> history(){return List.copyOf(history);}
        public void dismiss(){left=extra=0;visible=null;waiting.clear();}
        public void reset(){dismiss();turn=0;open=List.of();history.clear();connected=false;}
        public void preference(Mode next){
            mode=Objects.requireNonNull(next);
            waiting.removeIf(l->mode==Mode.OFF||mode==Mode.URGENT&&!l.kind.urgent());
        }
        public void mode(Mode next){mode=Objects.requireNonNull(next);dismiss();}
        private void offer(Letter l){
            if(mode==Mode.ALL||mode==Mode.URGENT&&l.kind.urgent())waiting.add(l);
        }
        public void receive(Batch batch){
            connected=true;turn=batch.turn;
            for(var l:batch.open)if(!open.contains(l))offer(l);
            open=batch.open;
            history.addAll(0,batch.recent);
            if(history.size()>RECENT)history.subList(RECENT,history.size()).clear();
            for(var l:batch.recent)offer(l);
            waiting.removeIf(l->!open.contains(l)&&!history.contains(l));
            if(visible!=null&&!open.contains(visible)&&!history.contains(visible)){visible=null;left=extra=0;}
        }
        /** Advance only while the player can see the HUD. True on the first frame. */
        public boolean tick(){
            if(left>0&&--left==0){visible=null;extra=0;}
            if(waiting.isEmpty())return false;
            Letter next=waiting.stream().min(Comparator.comparing(Letter::kind)).orElseThrow();
            if(visible!=null&&(!next.kind.urgent()||visible.kind.urgent()))return false;
            visible=next;left=DURATION;extra=waiting.size()-1;waiting.clear();return true;
        }
    }
}
