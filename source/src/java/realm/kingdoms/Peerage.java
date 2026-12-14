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
    private static final int STAFF=Expanse.CAP+2;

    public static final class Noble {
        public int id;
        float health=20;
        private Noble(){}
        Noble(int id){this.id=id;}
        public int house(){return id%8;}
        public String name(){
            int i=id/8-1;
            return NAMES[(i+house()*7)%NAMES.length]+(i<NAMES.length?"":"·"+(1+i/NAMES.length));
        }
        UUID identity(){
            return UUID.nameUUIDFromBytes(("dragonkingdoms:peer/"+id).getBytes(StandardCharsets.UTF_8));
        }
    }

    public int ruler;
    int next;
    public List<Noble> members=new ArrayList<>();

    private Peerage(){}
    Peerage(int house){
        next=8+house;
        if(house!=Crown.HOME)ruler=admit().id;
        for(int i=0;i<STAFF;i++)admit();
    }
    private Noble admit(){
        var person=new Noble(next);
        next+=8;
        members.add(person);
        return person;
    }
    public Noble find(int id){
        if(id>0)for(var n:members)if(n.id==id)return n;
        return null;
    }
    public String sovereign(int house){
        if(house==Crown.HOME)return "玩家君主 · 存档主人";
        return ruler==0?"王室摄政":find(ruler).name();
    }
    void validate(int house){
        if(next<8||next%8!=house||members.size()>STAFF+1||house==0&&ruler!=0||ruler!=0&&find(ruler)==null)
            throw new IllegalStateException("Invalid throne "+house);
        Set<Integer> ids=new HashSet<>();
        for(var n:members)if(n.id<8||n.id>=next||n.house()!=house||!ids.add(n.id)||
            !Float.isFinite(n.health)||n.health<=0||n.health>20)
            throw new IllegalStateException("Invalid peer "+n.id);
    }
}
