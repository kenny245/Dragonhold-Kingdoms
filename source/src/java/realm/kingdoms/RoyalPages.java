package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Diplomacy.*;

/** Public projections. Only the selected realm, period and page leave the server.
 * A client cannot supply a ruler, policy revision, trade balance or signature. */
public final class RoyalPages {
    private RoyalPages(){}
    public static final int ROWS=6, ALL=-1;
    public enum Section { THRONE, TREATIES, REIGNS, EVENTS, DIGEST }
    public record Query(long id,Section section,int house,int partner,int dynasty,int page){
        public Query {
            if(id==0||section==null||Diplomacy.key(house,partner)<0||dynasty<ALL||
                page<0||page>=Annals.EVENTS/ROWS||
                section!=Section.EVENTS&&section!=Section.REIGNS&&(dynasty!=ALL||page!=0))
                throw new IllegalArgumentException("Invalid royal page");
        }
        int other(){return house==0?partner:partner==0?house:-1;}
    }
    public sealed interface Content permits Throne,Treaties,History,Digest {}
    public record Page(Query query,long token,int turn,boolean owner,Result result,Content content){}
    public record Throne(boolean legacy,int dynasty,int began,int number,int start,Annals.Accession how,
                         String holder,String former,int until,String heir,int loyalty,int voters,int eligible) implements Content {}
    public record Link(int partner,Relation relation,int until,boolean waiting,boolean incoming){}
    public record Letter(Action term,int from,int expires,Reason motive){}
    public record Treaties(List<Link> links,int revision,int since,int last,Reason reason,Letter letter,
                           List<Result> actions,List<Integer> retry) implements Content {
        public Link link(int partner){
            for(var row:links)if(row.partner==partner)return row;
            throw new IllegalArgumentException("Missing partner");
        }
    }
    public record Ruler(int dynasty,int number,int at,int end,String name,Annals.Accession how){}
    public record Milestone(int dynasty,int at,int site,int other,String name,int value,Annals.Kind kind,boolean active){}
    public record History(boolean legacy,List<Integer> dynasties,int pages,List<Ruler> rulers,List<Milestone> events) implements Content {}
    public record Interval(int first,long reigns,long events){}
    public record Digest(boolean legacy,List<Interval> periods,long olderReigns,long olderEvents) implements Content {}

    static Page issue(Expanse m,Query q,long token,boolean owner,Result result){
        var book=m.annals[q.house];
        Content content=switch(q.section){
            case THRONE->throne(m,q.house,book);
            case TREATIES->treaties(m,q,owner);
            case REIGNS,EVENTS->history(m,q,book);
            case DIGEST->new Digest(book.legacy,book.periods.stream().map(p->new Interval(p.first,p.reigns,p.events)).toList(),
                book.priorReigns,book.priorEvents);
        };
        return new Page(q,token,m.turn,owner,result,content);
    }
    private static Throne throne(Expanse m,int h,Annals book){
        var peers=m.realms[h].peers;
        var regent=peers.find(peers.line.regent);
        var heir=peers.find(peers.line.heir);
        var reign=book.latest();
        var previous=book.reigns.size()>1?book.reigns.get(book.reigns.size()-2):null;
        int eligible=0,landed=0;
        for(var n:peers.members)if(Succession.ineligible(m,h,n.id).isEmpty()){
            eligible++;
            if(m.fief(n.id)!=null)landed++;
        }
        boolean interim=h!=0&&peers.ruler==0;
        String holder=interim?(regent==null?"":regent.name()):reign.name;
        var prior=interim?reign:previous;
        return new Throne(book.legacy,book.dynasty(),reign==null?0:reign.began,reign==null?0:reign.number,
            reign==null?0:reign.at,reign==null?null:reign.how,holder,prior==null?"":prior.name,peers.line.until,
            heir==null?"":heir.name(),heir==null?0:heir.loyalty,landed,eligible);
    }
    static Order quote(Expanse m,Query q,Action action){
        var pair=m.diplomacy.pair(q.house,q.partner);
        int other=q.other();
        return new Order(other,action,m.turn,pair.revision,other<0?0:m.realms[other].peers.ruler,
            pair.pending==null?0:pair.pending.id);
    }
    private static Treaties treaties(Expanse m,Query q,boolean owner){
        var links=new ArrayList<Link>();
        for(int h=0;h<8;h++)if(h!=q.house){
            var p=m.diplomacy.pair(q.house,h);
            links.add(new Link(h,p.relation,p.until,p.pending!=null,p.pending!=null&&p.pending.to==q.house));
        }
        var p=m.diplomacy.pair(q.house,q.partner);
        var pending=p.pending;
        var letter=pending==null?null:new Letter(pending.action,pending.from,pending.expires,pending.motive);
        var results=new ArrayList<Result>();
        for(var a:Action.values())results.add(!owner||q.other()<0?Result.READ_ONLY:m.diplomacy.inspect(m,quote(m,q,a)));
        return new Treaties(List.copyOf(links),p.revision,p.since,p.last,p.reason,letter,List.copyOf(results),
            Arrays.stream(p.retry).boxed().toList());
    }
    private static boolean active(Expanse m,Query q,Annals.Event e){
        return switch(e.kind){
            case RENEW,TRADE,TRUCE,BREACH,WAR->m.revision(q.house,e.other)==e.value;
            case REGENCY,DEPUTY->{
                var line=m.realms[q.house].peers.line;
                yield line.until>m.turn&&line.until==e.value&&line.regent==e.who;
            }
            case WON->m.town(e.site).occupier==q.house;
            case DISTRICT->true;
            default->false;
        };
    }
    private static History history(Expanse m,Query q,Annals book){
        var keys=new LinkedHashSet<Integer>();
        var rulers=new ArrayList<Ruler>();
        var events=new ArrayList<Milestone>();
        int start=q.page*ROWS,count=0;
        if(q.section==Section.REIGNS){
            for(int i=book.reigns.size()-1;i>=0;i--){
                var r=book.reigns.get(i);
                keys.add(r.dynasty);
                if(q.dynasty!=ALL&&q.dynasty!=r.dynasty)continue;
                if(count++>=start&&rulers.size()<ROWS)
                    rulers.add(new Ruler(r.dynasty,r.number,r.at,r.end,r.name,r.how));
            }
        }else{
            for(int i=book.events.size()-1;i>=0;i--){
                var e=book.events.get(i);
                keys.add(e.dynasty);
                if(q.dynasty!=ALL&&q.dynasty!=e.dynasty)continue;
                if(count++>=start&&events.size()<ROWS)
                    events.add(new Milestone(e.dynasty,e.at,e.site,e.other,e.name,e.value,e.kind,active(m,q,e)));
            }
        }
        return new History(book.legacy,List.copyOf(keys),Math.max(1,(count+ROWS-1)/ROWS),List.copyOf(rulers),List.copyOf(events));
    }
}
