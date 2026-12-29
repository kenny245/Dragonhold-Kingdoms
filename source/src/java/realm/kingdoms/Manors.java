package realm.kingdoms;

import static realm.kingdoms.Expanse.*;

/** A grant changes the administrator, not the country. Stores stay with the
 * land when replacing an incumbent. The Crown funds a first establishment. */
public final class Manors {
    private Manors(){}
    private static final int[] ENDOWMENT={0,30,40,19};

    /** The first grant preview and settlement both credit existing local stores. */
    public static int endowment(Town t,int job){return Math.max(0,ENDOWMENT[job]-t.local.amount(job));}
    public static boolean popular(Expanse m,Town t){
        if(t.lord==0||t.order<75)return false;
        var n=m.realms[t.occupier].peers.find(t.lord);
        return n.mercy()+n.honour()>=6;
    }
    public static StatusNote termsNote(Expanse m,Town t,int nominee){
        if(t.lord==0)return StatusNote.of(StatusNote.Code.MANOR_TERMS_ENDOW,endowment(t,1),endowment(t,2),endowment(t,3));
        boolean protest=popular(m,t);
        if(nominee==0)return protest?StatusNote.of(StatusNote.Code.MANOR_TERMS_REVERT_PROTEST,12):StatusNote.of(StatusNote.Code.MANOR_TERMS_REVERT);
        return protest?StatusNote.of(StatusNote.Code.MANOR_TERMS_KEEP_LOCAL_PROTEST,12):StatusNote.of(StatusNote.Code.MANOR_TERMS_KEEP_LOCAL);
    }
    public static String terms(Expanse m,Town t,int nominee){
        return termsNote(m,t,nominee).server();
    }
    public static StatusNote refusalNote(Expanse m,int house,Town t,int nominee){
        if(t==null||m.town(t.id)!=t||t.occupier!=house||t.stage<1)return StatusNote.of(StatusNote.Code.DECREE_SETTLED_TOWN_REQUIRED);
        if(house==0&&m.rebelling())return StatusNote.of(StatusNote.Code.MANOR_APPOINT_PAUSED_REVOLT);
        if(t.lord==nominee)return StatusNote.of(StatusNote.Code.MANOR_ALREADY_GOVERNING);
        if(nominee==0)return StatusNote.EMPTY;
        if(t.lord==0&&t.surveyed&&t.made<2)return StatusNote.of(StatusNote.Code.MANOR_BUILD_FARM_FIRST);
        if(!m.candidate(house,nominee))return StatusNote.of(StatusNote.Code.MANOR_CANDIDATE_WITHOUT_FIEF);
        if(t.lord==0)for(int job=1;job<=3;job++){
            int units=endowment(t,job);
            if(m.realms[house].amount(job)<units)return StatusNote.of(StatusNote.Code.MANOR_INSUFFICIENT_STARTUP);
            if(t.local.room(job)<units)return StatusNote.of(StatusNote.Code.MANOR_NO_SPACE);
        }
        return StatusNote.EMPTY;
    }
    public static String refusal(Expanse m,int house,Town t,int nominee){
        return refusalNote(m,house,t,nominee).server();
    }
    static boolean appoint(Expanse m,int house,Town t,int nominee){
        if(!refusalNote(m,house,t,nominee).isEmpty())return false;
        var r=m.realms[house];
        boolean protest=popular(m,t);
        var former=r.peers.find(t.lord);
        if(former==null){
            t.accounts.grant(m.turn);
            t.waiting=0;
            for(int job=1;job<=3;job++){
                int units=endowment(t,job);
                r.spend(job,units,"分封 "+t.name);t.local.accept(job,units,"王库拨款");
            }
        }else{
            former.remember(m,Peerage.Deed.DISMISSED,r.peers.ruler,Peerage.Source.DECREE);
            if(protest)t.order-=12;
        }
        if(nominee==0)revert(m,t);
        else{Writ.changedOffice(m,t);t.lord=nominee;t.seal++;}
        String who=former==null?"分封":former.name()+"卸任，";
        m.note(house,-1,1,t,t.name+" · "+who+m.governor(t)+(protest?"，领民不满，民心 −12":""));
        return true;
    }
    static void revert(Expanse m,Town t){
        Writ.changedOffice(m,t);
        t.accounts.end(m,t);
        t.lord=0;t.seal++;
        remit(m,t);
    }
    /** If the capital is full, keep the exact excess here for a later watch. */
    static void remit(Expanse m,Town t){
        if(t.local.empty())return;
        var r=m.realms[t.occupier];
        for(int job=1;job<=4;job++){
            int moved=Math.min(t.local.amount(job),Math.max(0,r.room(job)));
            if(moved>0&&!Warehouse.transfer(t.local,r,job,moved)){
                t.local.spend(job,moved,"收归直辖");r.accept(job,moved,"收归直辖 "+t.name);
            }
        }
    }
    private static Town district(Expanse m,int h){
        Town seat=null;int direct=0;
        for(var t:m.towns)if(t.occupier==h&&t.lord==0&&t.stage>0){
            direct++;
            if(t.facilities()>=3&&t.order>=60&&!t.expansionPaused()&&m.contest(t.id)==null&&
                (seat==null||seat.age<t.age))seat=t;
        }
        return seat!=null&&direct>(m.count(h)+1)/2?seat:null;
    }
    static boolean prospect(Expanse m,Realm r){
        if(r.peers.ruler==0||district(m,r.id)==null)return false;
        for(var n:r.peers.members)if(m.candidate(r.id,n.id))return true;
        return false;
    }
    // One real consignment per keep and day. The receiving account owns
    // the shipment, including delay, cancellation and acknowledgement.
    static void relay(Expanse m,java.util.function.IntPredicate blocked){
        int h=m.turn%DAY;
        if(h>=m.realms.length||h==0&&(!m.steward.running||!m.steward.covers(false)||m.rebelling()))return;
        for(var from:m.towns){
            if(from.occupier!=h||from.lord==0||from.facilities()<6||from.local.grain<from.provision()+10||
                from.order<60||from.expansionPaused()||m.contest(from.id)!=null||
                from.writ!=null&&from.writ.open()||from.accounts.owed>0)continue;
            Town target=null;int nearest=Integer.MAX_VALUE;
            for(var to:m.towns){
                if(to==from||to.occupier!=h||to.lord==0||to.stage<1||to.local.grain>=12||
                    to.accounts.supplying()||m.contest(to.id)!=null||
                    blocked.test(Survey.tile((from.x+to.x)/2,(from.z+to.z)/2)))continue;
                int distance=Survey.dist(from.x,from.z,to.x,to.z);
                if(distance<nearest){target=to;nearest=distance;}
            }
            if(target!=null)target.accounts.support(m,from,target,10);
        }
    }
    static void council(Expanse m){
        for(var t:m.towns)if(t.occupier>0&&t.lord!=0){
            var request=Petition.current(m,t);
            if(request!=Petition.NONE&&(request.waive(t)||m.realms[t.occupier].amount(request.job)>=60))
                Decree.request(m,t,Decree.Action.GRANT,request.ordinal(),0).apply(m,t.occupier);
        }
        // Leave at least half the towns directly funding the Crown when
        // making a new grant. Never evict an incumbent after a territorial loss.
        for(int h=1;h<m.realms.length;h++){
            if(m.turn%DAY!=h||m.realms[h].peers.ruler==0)continue;
            var r=m.realms[h];
            if(r.grain<90||r.wood<80||r.stone<50)continue;
            Town seat=district(m,h);
            if(seat==null||!r.fiscal.canGrant(m,r,seat))continue;
            Peerage.Noble best=null;int score=-1;
            for(var n:r.peers.members)if(m.candidate(h,n.id)){
                int fit=n.loyalty+n.honour()*3+(seat.soil<6?n.mercy():n.courage());
                if(fit>score){best=n;score=fit;}
            }
            if(best!=null)appoint(m,h,seat,best.id);
        }
    }
}
