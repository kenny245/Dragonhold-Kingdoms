package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.Peerage.Noble;
import static realm.kingdoms.Annals.Accession;

/** The throne changes hands. The realm, its flag, accounts and campaign rolls stay put. */
public final class Succession {
    public int heir,regent,until,seal;
    public String report="";
    private static final Comparator<Noble> MERIT=Comparator
        .comparingInt((Noble n)->n.honour()*6+n.loyalty+n.trust/4)
        .thenComparingInt(n->-n.id);

    public static StatusNote ineligibleNote(Expanse m,int house,int id){
        var peers=m.realms[house].peers;
        var n=peers.find(id);
        if(n==null)return StatusNote.of(StatusNote.Code.SUCCESSION_NOT_ON_ROSTER);
        if(n.id==peers.ruler)return StatusNote.of(StatusNote.Code.SUCCESSION_ALREADY_REIGNING);
        if(n.loyalty<30)return StatusNote.of(StatusNote.Code.SUCCESSION_LOYALTY_LOW,30);
        var t=m.fief(id);
        return t!=null&&m.turn<t.defiantUntil?StatusNote.of(StatusNote.Code.SUCCESSION_OPEN_DEFIANCE):StatusNote.EMPTY;
    }
    public static String ineligible(Expanse m,int house,int id){
        return ineligibleNote(m,house,id).server();
    }
    private static List<Noble> eligible(Expanse m,Realm r){
        return r.peers.members.stream().filter(n->ineligibleNote(m,r.id,n.id).isEmpty()).toList();
    }
    void nominate(Expanse m,Realm r,int person){
        heir=person;seal++;
        m.annals[r.id].nominate(person);
        report=person==0?"已撤回继承指定":"指定"+r.peers.find(person).name()+"为继承人";
        m.note(r.id,-1,0,null,m.banner(r.id)+report);
    }
    void review(Expanse m,Realm r){
        if(heir==0)return;
        String why=ineligible(m,r.id,heir);
        if(why.isEmpty())return;
        report=Peerage.nameOf(heir)+"不再具备继承资格 · "+why;
        m.note(r.id,-1,4,null,m.banner(r.id)+report);
        heir=0;seal++;
    }
    // A majority of eligible landed voters is necessary on the first ballot.
    // An elector may support a neighbour who came to their aid.
    private static Noble ballot(Expanse m,List<Noble> pool){
        var voters=pool.stream().filter(n->m.fief(n.id)!=null).toList();
        Map<Noble,Integer> votes=new HashMap<>();
        for(var voter:voters){
            Noble chosen=null;int best=Integer.MIN_VALUE;
            for(var n:voters){
                int score=n.honour()*2+n.loyalty/10+(voter==n?2*n.ambition():voter.affinity(n.id));
                if(score>best){chosen=n;best=score;}
            }
            if(votes.merge(chosen,1,Integer::sum)>voters.size()/2)return chosen;
        }
        return null;
    }
    private void crown(Expanse m,Realm r,Noble king,Accession how){
        var peers=r.peers;
        var t=m.fief(king.id);
        if(t!=null){
            // A promoted lord relinquishes only their own seat.
            var steward=eligible(m,r).stream().filter(n->m.fief(n.id)==null).max(MERIT).orElse(null);
            if(steward==null)Manors.revert(m,t);
            else{Writ.changedOffice(m,t);t.lord=steward.id;t.seal++;}
            m.note(r.id,-1,0,t,t.name+"由"+m.governor(t)+"接管");
        }
        peers.ruler=king.id;heir=regent=until=0;seal++;
        for(var n:peers.members)if(n!=king)n.swear(king);
        var reign=m.annals[r.id].accede(king.id,m.turn,how);
        m.diplomacy.succession(m,r.id);
        report=king.name()+"即位 · "+how.text+(reign.opened()?" · 推举开朝":"");
        m.note(r.id,-1,0,null,m.banner(r.id)+report);
    }
    private void interim(Expanse m,Realm r,List<Noble> pool,String why){
        var deputy=pool.stream().max(MERIT).orElse(null);
        regent=deputy==null?0:deputy.id;
        boolean replacing=until!=0;
        if(!replacing)until=m.turn+3;
        m.annals[r.id].interim(m.turn,regent,until,replacing);
        m.diplomacy.succession(m,r.id);
        report=why+"，"+(deputy==null?"王室":deputy.name())+"摄政至第 "+until+" 轮";
        m.note(r.id,-1,4,null,m.banner(r.id)+report);
    }
    private void vacancy(Expanse m,Realm r){
        var pool=eligible(m,r);
        if(heir!=0){crown(m,r,r.peers.find(heir),Accession.DESIGNATED);return;}
        var elected=ballot(m,pool);
        if(elected!=null){crown(m,r,elected,Accession.ELECTED);return;}
        String why=pool.isEmpty()?"无合资格人选":pool.stream().noneMatch(n->m.fief(n.id)!=null)?"无领主推举":"推举未过半";
        interim(m,r,pool,why);
    }
    /** Retire every confirmed identity first. No member of the batch can
     * vote, inherit a vacant estate or accede before another death is seen. */
    static boolean deaths(Expanse m,Collection<Noble> batch){
        var houses=new TreeSet<Integer>();
        for(var n:batch.stream().sorted(Comparator.comparingInt(a->a.id)).toList()){
            int h=n.house();var peers=m.realms[h].peers;
            if(!peers.members.remove(n))continue;
            houses.add(h);
            m.annals[h].retire(n.id,m.turn);
            var t=m.fief(n.id);
            String title=m.office(n);
            if(t!=null)Manors.revert(m,t);
            if(n.id==peers.ruler){
                for(var v:peers.members)v.record(m,v.loyalty+v.trust>=100?Peerage.Deed.MOURN:Peerage.Deed.PARTING,n.id,Peerage.Source.NOTICE);
                peers.ruler=0;
            }
            if(n.id==peers.line.regent)peers.line.regent=0;
            m.note(h,-1,4,t,m.banner(h)+title+n.name()+"身故"+(t==null?"":"，王室接管"));
        }
        for(int h:houses){
            var r=m.realms[h];var line=r.peers.line;
            line.seal++;line.review(m,r);
            if(h==Crown.HOME||r.peers.ruler!=0)continue;
            if(line.until==0)line.vacancy(m,r);
            else if(line.regent==0)line.interim(m,r,eligible(m,r),"摄政席更替");
        }
        return !houses.isEmpty();
    }
    void step(Expanse m,Realm r){
        if(m.dead(r.id))return;
        review(m,r);
        var peers=r.peers;
        if(r.id!=0&&peers.ruler==0){
            if(m.turn>=until){
                var pool=eligible(m,r);
                var elected=ballot(m,pool);
                if(elected!=null)crown(m,r,elected,Accession.SECOND);
                else if(!pool.isEmpty())crown(m,r,pool.stream().max(MERIT).orElseThrow(),Accession.MERIT);
                else crown(m,r,peers.admit(),Accession.EMERGENCY);
            }
            return;
        }
        if(m.turn%DAY!=r.id)return;
        peers.fillVacancy(r.id);
        if(r.id!=0&&heir==0){
            var nominee=eligible(m,r).stream().max(MERIT).orElse(null);
            if(nominee!=null)Decree.designate(m,r.id,nominee.id).apply(m,r.id);
        }
    }
    boolean valid(Expanse m,Realm r){
        var peers=r.peers;
        if(report==null||seal<0||until<0||until>m.turn+3||heir!=0&&(peers.find(heir)==null||heir==peers.ruler))return false;
        if(m.dead(r.id))return peers.ruler==0&&peers.members.isEmpty()&&heir==0&&regent==0&&until==0;
        if(r.id==0||peers.ruler!=0)return until==0&&regent==0;
        return until>0&&heir==0&&(regent==0||peers.find(regent)!=null);
    }
}
