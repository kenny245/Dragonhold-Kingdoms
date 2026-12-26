package realm.kingdoms;

import java.nio.charset.StandardCharsets;
import java.util.*;

/** The Crown index is permanent. A person can die or change office without changing that index.
 * The integrated owner lives in CourtBook. Only the seven other crowns have an NPC monarch. */
public final class Peerage {
    private static final String[] NAMES={
        "芮娜","洛安","贝尔","海伦","欧文","缇雅","德兰","艾达","温特","柯林","茉伊","费恩",
        "琳恩","希尔","伊森","安雅","维克","埃文","米拉","罗恩","蕾拉","奥兰","西尔","菲尔"
    };
    static final int STAFF=6;
    static int houseOf(int id){return id%8;}
    static boolean belongs(int id,int house){return id>=8&&houseOf(id)==house;}

    public enum Deed {
        AID("亲受救济",6,12,-4), KEPT("王室践约",5,18,-2), BROKEN("王室失信",-12,-26,4),
        PRESSURE("被迫交出存粮",-9,-8,16), NEIGHBOUR("友邻送来支援",0,0,0),
        DISMISSED("被解除领主职务",-8,-10,3), OVERRULED("王室驳回本地意见",-3,-6,2),
        UPHELD("王室支持本地意见",4,5,0),
        MOURN("悼念先王",0,0,0), PARTING("旧王身故",0,0,0), WITNESS("亲眼目击弑君",0,0,0),
        VOW("请为先王伸冤",4,0,0), RESTRAINT("闻弑君案，主张按律审理",0,0,0),
        DEFENCE("协防中酿成弑君案，主张查明原委",0,0,0);
        public final String text;
        final int loyalty,trust,fear;
        Deed(String text,int loyalty,int trust,int fear){
            this.text=text;this.loyalty=loyalty;this.trust=trust;this.fear=fear;
        }
    }
    public enum Source {
        UNKNOWN("未载"), PERSONAL("亲历"), WAYBILL("运单"), DECREE("王令"), NOTICE("王廷通报"), WRIT("司法文书");
        final String text;
        Source(String text){this.text=text;}
    }
    public enum Office {
        UNKNOWN("职务未载"), KING("君主"), REGENT("摄政"), REGENT_LORD("摄政兼领主"), LORD("领主"), CANDIDATE("候选人");
        final String text;
        Office(String text){this.text=text;}
        static Office of(Expanse m,Noble n){
            var peers=m.realms[n.house()].peers;
            if(n.id==peers.ruler)return KING;
            boolean lord=m.fief(n.id)!=null;
            if(n.id==peers.line.regent)return lord?REGENT_LORD:REGENT;
            return lord?LORD:CANDIDATE;
        }
    }
    public static final class Memory {
        int turn,peer;
        Deed deed;
        Source source;
        Office office;
        Memory(int turn,Deed deed,int peer,Source source,Office office){
            this.turn=turn;this.deed=deed;this.peer=peer;this.source=source;this.office=office;
        }
        public String describe(){
            return "第 "+turn+" 轮 · "+deed.text+(peer>0?" · "+nameOf(peer):"")+
                (source==null?" · 来源与职务未载":" · "+source.text+" · "+office.text);
        }
    }
    public enum Answer {
        ACCEPT("遵命"), PART("部分履行"), DEFER("请缓征"), REVIEW("请重议"), REFUSE("拒绝"), DEFY("公开抗命");
        public final String label;
        Answer(String label){this.label=label;}
    }
    public record Reply(Answer answer,int amount,StatusNote note){
        public Reply(Answer answer,int amount,String reason){this(answer,amount,StatusNote.legacyText(reason));}
        public String reason(){return note.server();}
    }

    static String nameOf(int id){
        int i=id/8-1;
        return NAMES[(i+id%8*7)%NAMES.length]+(i<NAMES.length?"":"·"+(1+i/NAMES.length));
    }

    public static final class Noble {
        public int id;
        float health=20;
        public int loyalty=56,trust=52,fear=12;
        public List<Memory> memories=new ArrayList<>();
        // Old entries retain their exact serialized fields, including the absence
        // of a source and office. The prefix shrinks with the four-entry queue.
        int legacyMemories;
        private Noble(){}
        Noble(int id){this.id=id;}
        public int house(){return houseOf(id);}
        public String name(){return nameOf(id);}
        public UUID identity(){
            return UUID.nameUUIDFromBytes(("dragonkingdoms:peer/"+id).getBytes(StandardCharsets.UTF_8));
        }
        // No campaign RNG or turn counter. A recovered identity has the same disposition.
        private int trait(int key){return 1+Survey.noise(id*65537L+key,5);}
        public int ambition(){return trait(1);}
        public int mercy(){return trait(2);}
        public int greed(){return trait(3);}
        public int courage(){return trait(4);}
        public int honour(){return trait(5);}
        public String traits(){
            return "野心 "+ambition()+"  仁慈 "+mercy()+"  贪欲 "+greed()+"  勇气 "+courage()+"  荣誉 "+honour();
        }
        public String attitude(){return "忠诚 "+loyalty+"    信任 "+trust+"    畏惧 "+fear;}
        public String recall(){
            if(memories.isEmpty())return "还没怎么打过交道";
            return memories.get(memories.size()-1).describe();
        }
        void remember(int turn,Deed deed,int peer){
            add(new Memory(turn,deed,peer,Source.UNKNOWN,Office.UNKNOWN),true);
        }
        void remember(Expanse m,Deed deed,int peer,Source source){
            add(new Memory(m.turn,deed,peer,source,Office.of(m,this)),true);
        }
        void record(Expanse m,Deed deed,int peer,Source source){
            add(new Memory(m.turn,deed,peer,source,Office.of(m,this)),false);
        }
        void witness(int turn,int monarch,Office office){
            add(new Memory(turn,Deed.WITNESS,monarch,Source.PERSONAL,office),false);
        }
        private void add(Memory item,boolean personal){
            if(memories.size()==4){
                memories.remove(0);
                if(legacyMemories>0)legacyMemories--;
            }
            memories.add(item);
            if(!personal)return;
            var deed=item.deed;
            loyalty=Expanse.clip(loyalty+deed.loyalty,0,100);
            trust=Expanse.clip(trust+deed.trust,0,100);
            fear=Expanse.clip(fear+deed.fear,0,100);
        }
        void swear(Noble king){
            int bond=affinity(king.id);
            loyalty=Expanse.clip(50+honour()*3-ambition()*2+bond,0,100);
            trust=Expanse.clip(40+king.honour()*3+bond,0,100);
            fear=10+king.courage()*3-courage()*2;
        }
        int affinity(int peer){
            if(peer==0)return 0;
            int result=Survey.noise(32771L*id+peer,13)-6;
            for(var m:memories)if(m.peer==peer&&m.deed==Deed.NEIGHBOUR)result+=15;
            return result;
        }
        /** A considered reply is a quote. Only a fulfilled order moves goods. */
        public Reply answer(int demand,int stock,int reserve,int order,int neighbour,boolean insist){
            int free=Math.max(0,stock-reserve);
            int goodwill=(loyalty+trust)/2+affinity(neighbour)+(order-60)/4;
            int resolve=goodwill+honour()*3-ambition()*2-greed()*3+fear/(1+courage());
            if(insist&&resolve<28&&courage()>=3)
                return new Reply(Answer.DEFY,0,StatusNote.of(StatusNote.Code.REPLY_DEFY_LOCAL,stock,reserve));
            if(resolve<25)return new Reply(Answer.REFUSE,0,StatusNote.of(trust<40?StatusNote.Code.REPLY_NO_TRUST:StatusNote.Code.REPLY_LOW_MORALE_LOYALTY));
            if(free>=demand)
                return new Reply(Answer.ACCEPT,demand,StatusNote.of(neighbour>0&&affinity(neighbour)>0?StatusNote.Code.REPLY_HELP_NEIGHBOUR:StatusNote.Code.REPLY_SPARE_AFTER_RATIONS));
            if(stock==0)return new Reply(Answer.DEFER,0,StatusNote.of(StatusNote.Code.REPLY_GRANARY_EMPTY));
            if(insist&&stock>=demand&&resolve+fear/2>=34+mercy()*3)
                return new Reply(Answer.ACCEPT,demand,StatusNote.of(fear>trust?StatusNote.Code.REPLY_FEAR_RATIONS:StatusNote.Code.REPLY_OBEY_RATIONS));
            if(trust<40||resolve<36+mercy()*4)
                return new Reply(Answer.REVIEW,0,StatusNote.of(trust<40?StatusNote.Code.REPLY_DOUBT_PROMISE:StatusNote.Code.REPLY_PROTECT_PEOPLE,stock,reserve));
            if(free==0)return new Reply(Answer.DEFER,0,StatusNote.of(StatusNote.Code.REPLY_DEFER_STOCK,stock,reserve));
            return new Reply(Answer.PART,free,StatusNote.of(StatusNote.Code.REPLY_PARTIAL_STOCK,stock,reserve,free,demand-free));
        }
        boolean valid(){
            if(!Float.isFinite(health)||health<=0||health>20||memories.size()>4||
                loyalty<0||loyalty>100||trust<0||trust>100||fear<0||fear>100)return false;
            if(legacyMemories<0||legacyMemories>memories.size())return false;
            for(int i=0;i<memories.size();i++){
                var m=memories.get(i);
                if(m.deed==null||m.turn<0||m.peer!=0&&!belongs(m.peer,house())||
                    (i<legacyMemories)!=(m.source==null)||(i<legacyMemories)!=(m.office==null))return false;
            }
            return true;
        }
    }

    public int ruler;
    public Succession line=new Succession();
    int next;
    public List<Noble> members=new ArrayList<>();

    private Peerage(){}
    Peerage(int house){
        next=8+house;
        if(house!=Crown.HOME)ruler=admit().id;
        for(int i=0;i<STAFF;i++)admit();
    }
    void fillVacancy(int house){
        if(members.size()<STAFF+(house==0?0:1))admit();
    }
    Noble admit(){
        var person=new Noble(next);
        next+=8;
        members.add(person);
        return person;
    }
    public Noble find(int id){
        if(id>0)for(var n:members)if(n.id==id)return n;
        return null;
    }
    /** A late delivery may honour an earlier sovereign's promise. Keep the
     * memory without treating it as a personal favour from their successor. */
    void learn(int person,Expanse m,Deed what,int author){
        Noble n=find(person);
        if(n==null)return;
        if(author==ruler||what==Deed.NEIGHBOUR)n.remember(m,what,author,Source.WAYBILL);
        else n.record(m,what,author,Source.WAYBILL);
    }
    /** Only an actual charge or the arrival of its writ identifies a culprit.
     * No offender identifier goes into the public chronicle. */
    void news(Expanse m,Justice.Event e){
        if(e.type()==Justice.Type.WARRANT)
            m.note(e.house(),-1,4,null,Expanse.flag(e.house())+"先王"+nameOf(e.monarch())+"遇害，证词已送达，弑君案立案");
        for(var n:members){
            var t=m.fief(n.id);
            int seat=t==null?m.capital(e.house()):Justice.FRONTIER+t.id;
            if(seat!=e.key())continue;
            boolean mourns=n.memories.stream().anyMatch(v->v.peer==e.monarch()&&v.deed==Deed.MOURN);
            n.remember(m,e.defending()?Deed.DEFENCE:mourns?Deed.VOW:Deed.RESTRAINT,e.monarch(),Source.WRIT);
        }
    }
    public String sovereign(int house){
        if(house==Crown.HOME)return "龙冠国王";
        if(ruler!=0)return find(ruler).name();
        return line.regent==0?"王室摄政":find(line.regent).name()+"摄政";
    }
    void validate(int house){
        if(next<8||next%8!=house||members.size()>STAFF+1||house==0&&ruler!=0||ruler!=0&&find(ruler)==null)
            throw new IllegalStateException("Invalid throne "+house);
        Set<Integer> ids=new HashSet<>();
        for(var n:members)if(n.id<8||n.id>=next||n.house()!=house||!ids.add(n.id)||
            !n.valid())
            throw new IllegalStateException("Invalid peer "+n.id);
    }
}
