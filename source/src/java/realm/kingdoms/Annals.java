package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Expanse.*;

/** One register per flag. Office, stores, campaigns and active treaties are
 * never reconstructed from a historical line, even after the line is folded. */
public final class Annals {
    static final int VERSION=1, REIGNS=12, EVENTS=24, PERIODS=4, WINDOW=400;
    public enum Accession {
        PRESENT("开局在位"), LEGACY("接入时在位"), DESIGNATED("依指定继承"),
        ELECTED("封臣过半推举"), SECOND("摄政后复议通过"),
        MERIT("摄政期满，按荣誉、忠诚和资历推立"), EMERGENCY("摄政期满，由王室补举新人");
        final String text;
        Accession(String text){this.text=text;}
    }
    public enum Kind {
        REGENCY, DEPUTY, FOUND, TOWN, CASTLE, DISTRICT, WON, LOST, REBUILT, RECOVERED,
        TRADE, RENEW, END, TRUCE, EXPIRE, BREACH, WAR, FALL, EXILE, RESTORE, EXTINCTION, FRONTIER
    }

    /** Serial numbers belong to this realm. A restoration resumes the old
     * political house. We never infer a biological relationship. */
    static final class Reign {
        int dynasty,began,number,who,at,end=-1;
        String name;
        Accession how;
        Reign(int dynasty,int began,int number,int who,int at,Accession how){
            this.dynasty=dynasty;this.began=began;this.number=number;
            this.who=who;this.at=at;this.how=how;
            name=who==0?"":Peerage.nameOf(who);
        }
        boolean opened(){return number==1&&how!=Accession.LEGACY&&how!=Accession.PRESENT;}
    }
    /** Only a living, previously designated nominee can carry an explicit
     * affiliation beyond a change of house. No permanent list of descendants. */
    static final class Claim {
        int who,dynasty,began,number;
        Claim(int id,Reign r){who=id;dynasty=r.dynasty;began=r.began;number=r.number;}
    }
    static final class Event {
        int at,dynasty,site,other,who,value;
        Kind kind;
        String name;
        Event(int turn,int dynasty,Kind kind,int site,int other,int who,int value){
            this.at=turn;this.dynasty=dynasty;this.kind=kind;this.site=site;
            this.other=other;this.who=who;this.value=value;
            name=who==0?"":Peerage.nameOf(who);
        }
    }
    static final class Period {
        int first;
        long reigns,events;
        Period(int first){this.first=first;}
    }

    int version=VERSION,house,serial,districts;
    boolean legacy;
    List<Reign> reigns=new ArrayList<>();
    List<Claim> claims=new ArrayList<>();
    List<Event> events=new ArrayList<>();
    List<Period> periods=new ArrayList<>();
    long priorReigns,priorEvents;

    private Annals(){}
    Annals(Realm realm,int turn,boolean migrated){
        house=realm.id;legacy=migrated;
        if(house!=0&&realm.peers.ruler==0)return; // Existing interregnum, no invented predecessor.
        reigns.add(new Reign(++serial,turn,1,realm.peers.ruler,turn,migrated?Accession.LEGACY:Accession.PRESENT));
    }
    Reign latest(){return reigns.isEmpty()?null:reigns.get(reigns.size()-1);}
    int dynasty(){return latest()==null?0:latest().dynasty;}
    void nominate(int id){
        if(id==0||latest()==null)return;
        claims.removeIf(c->c.who==id);
        claims.add(new Claim(id,latest()));
    }
    void retire(int id,int turn){
        claims.removeIf(c->c.who==id);
        var r=latest();
        if(r!=null&&r.who==id&&r.end<0)r.end=turn;
    }
    Reign accede(int id,int turn,Accession how){
        var former=latest();
        if(former!=null&&former.end<0)throw new IllegalStateException("Occupied throne "+house);
        Claim claim=null;
        for(var c:claims)if(c.who==id)claim=c;
        if(how==Accession.DESIGNATED&&former!=null)claim=new Claim(id,former);
        var r=claim==null?new Reign(++serial,turn,1,id,turn,how):
            new Reign(claim.dynasty,claim.began,claim.number+1,id,turn,how);
        claims.removeIf(c->c.who==id);
        for(var c:claims)if(c.dynasty==r.dynasty)c.number=r.number;
        if(reigns.size()==REIGNS)fold(reigns.remove(0).at,true);
        reigns.add(r);
        return r;
    }
    void interim(int turn,int id,int until,boolean replacing){
        append(new Event(turn,dynasty(),replacing?Kind.DEPUTY:Kind.REGENCY,0,-1,id,until));
    }
    void town(int turn,Town t,Kind kind,int other){
        append(new Event(turn,dynasty(),kind,t.id,other,0,0));
    }
    boolean expand(int turn,int slot){
        if(slot<0||slot>=32||(districts&(1<<slot))!=0)return false;
        districts|=1<<slot;
        append(new Event(turn,dynasty(),Kind.DISTRICT,0,-1,0,slot));
        return true;
    }
    void treaty(int turn,int partner,Kind kind,int revision,int signer){
        append(new Event(turn,dynasty(),kind,0,partner,signer,revision));
    }
    private void append(Event event){
        if(events.size()==EVENTS)fold(events.remove(0).at,false);
        events.add(event);
    }
    /** Independent queues can overflow out of chronological order. Keep the
     * newest four nonempty 400-watch intervals and a single older total. */
    private void fold(int at,boolean reign){
        int first=at-at%WINDOW,i=0;
        while(i<periods.size()&&periods.get(i).first<first)i++;
        if(i==periods.size()||periods.get(i).first!=first)periods.add(i,new Period(first));
        var bucket=periods.get(i);
        if(reign)bucket.reigns++;else bucket.events++;
        if(periods.size()>PERIODS){
            var old=periods.remove(0);priorReigns+=old.reigns;priorEvents+=old.events;
        }
    }
    private boolean identity(Peerage peers,int id){
        return Peerage.belongs(id,house)&&id<peers.next;
    }
    private boolean label(int id,String name){
        return name!=null&&name.length()<=32&&(id==0?name.isEmpty():
            !name.isBlank()&&name.codePoints().noneMatch(c->Character.isISOControl(c)||c==167));
    }
    private boolean validEvent(Expanse m,Peerage peers,Event e){
        if(e.kind==null||e.at<0||e.at>m.turn||e.dynasty<0||e.dynasty>serial||
           !label(e.who,e.name)||e.who!=0&&!identity(peers,e.who))return false;
        boolean partner=e.other>=0&&e.other<8&&e.other!=house;
        boolean town=m.town(e.site)!=null&&e.who==0&&e.value==0;
        return switch(e.kind){
            case REGENCY,DEPUTY->house!=0&&e.site==0&&e.other==-1&&e.value>=e.at&&e.value<=e.at+3L;
            case DISTRICT->e.site==0&&e.other==-1&&e.who==0&&e.value>=0&&e.value<32&&(districts&(1<<e.value))!=0;
            case FOUND,TOWN,CASTLE,REBUILT,RECOVERED->town&&e.other==-1;
            case WON,LOST->town&&partner;
            case TRADE,RENEW,END,TRUCE,EXPIRE,BREACH->e.site==0&&partner&&e.value>0;
            case FALL,EXILE,RESTORE,EXTINCTION->e.site==0&&partner&&e.value>0&&(e.other==0||house==0)&&m.edition>=22;
            case FRONTIER->e.site==0&&partner&&e.value>0&&house>0&&e.other>0&&m.edition>=ARMY_EDITION;
            case WAR->e.site==0&&partner&&e.value>0&&(e.other==0||house==0)&&m.edition>=ARMY_EDITION;
        };
    }
    void validate(Expanse m,Realm realm){
        var peers=realm.peers;
        if(version!=VERSION||house!=realm.id||serial<0||serial>peers.next/8||reigns.size()>REIGNS||events.size()>EVENTS||
           periods.size()>PERIODS||claims.size()>peers.members.size()||priorReigns<0||priorEvents<0)
            throw new IllegalStateException("Invalid royal register "+house);
        var last=latest();
        boolean occupied=house==0||peers.ruler!=0;
        if(last==null?occupied||!legacy||serial!=0:
           occupied!=(last.end<0)||occupied&&last.who!=peers.ruler)
            throw new IllegalStateException("Royal register disagrees with throne "+house);
        var known=new HashSet<Integer>();
        int prev=0;
        for(var r:reigns){
            if(r.how==null||r.at<prev||r.at>m.turn||r.began<0||r.began>r.at||
               r.end< -1||r.end>=0&&(r.end<r.at||r.end>m.turn)||r!=last&&r.end<0||
               r.dynasty<1||r.dynasty>serial||r.number<1||r.number>peers.next/8||!label(r.who,r.name)||
               !known.add(r.who)||r.end>=0&&peers.find(r.who)!=null||
               (house==0?r.who!=0:!identity(peers,r.who)))
                throw new IllegalStateException("Invalid reign "+house);
            prev=r.end;
        }
        for(var c:claims)if(!known.add(c.who)||peers.find(c.who)==null||c.dynasty<1||c.dynasty>serial||
            c.began<0||c.began>m.turn||c.number<1||c.number>peers.next/8)throw new IllegalStateException("Invalid affiliation "+house);
        prev=0;
        for(var e:events){
            if(e.at<prev||!validEvent(m,peers,e))throw new IllegalStateException("Invalid milestone "+house);
            prev=e.at;
        }
        prev=-1;
        for(var p:periods){
            if(p.first<=prev||p.first%WINDOW!=0||p.first>m.turn||p.reigns<0||p.events<0||p.events==0&&p.reigns==0)
                throw new IllegalStateException("Invalid royal summary "+house);
            prev=p.first;
        }
    }
}
