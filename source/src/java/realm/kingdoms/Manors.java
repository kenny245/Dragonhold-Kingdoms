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
    public static String terms(Expanse m,Town t,int nominee){
        if(t.lord==0)return "拨粮 "+endowment(t,1)+" 木 "+endowment(t,2)+" 石 "+endowment(t,3)+"，此后地方自理";
        return (nominee==0?"余资归王库，溢出暂存本地":"沿用地方库存，不再拨款")+(popular(m,t)?"。撤换将损 12 民心":"");
    }
    public static String refusal(Expanse m,int house,Town t,int nominee){
        if(t==null||m.town(t.id)!=t||t.occupier!=house||t.stage<1)return "限本国已落营边镇";
        if(house==0&&m.rebelling())return "叛乱中，暂缓任免";
        if(t.lord==nominee)return "当前已在任";
        if(nominee==0)return "";
        if(!m.candidate(house,nominee))return "须选本国无封地的候选人";
        if(t.lord==0)for(int job=1;job<=3;job++)
            if(m.realms[house].amount(job)<endowment(t,job))return "王库不足以承担首次拨款";
        return "";
    }
    static boolean appoint(Expanse m,int house,Town t,int nominee){
        if(!refusal(m,house,t,nominee).isEmpty())return false;
        var r=m.realms[house];
        boolean protest=popular(m,t);
        var former=r.peers.find(t.lord);
        if(former==null){
            t.accounts.grant(m.turn);
            t.waiting=0;
            for(int job=1;job<=3;job++){
                int units=endowment(t,job);
                r.receive(job,-units);t.local.receive(job,units);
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
            t.local.receive(job,-moved);r.receive(job,moved);
        }
    }
    static void upkeep(Expanse m,Town t,int food,int timber,int stone,int gold,boolean drought){
        if(t.blockedCamp())return;
        var s=t.local;
        int forts=t.facilities()>=5?1:0;
        s.grain+=food-Math.max(1,t.residents/7)-forts-(drought?2:0);
        s.wood+=m.afterMaintenance(timber,forts,true);
        s.stone+=m.afterMaintenance(stone,forts,false);
        s.treasury+=gold;
        var lord=m.realms[t.occupier].peers.find(t.lord);
        // A lord can buy grain only from the proceeds of a completed market.
        if(s.grain<12+lord.mercy()*3&&s.treasury>=6&&m.turn%5==t.id%5){
            s.grain+=15;s.treasury-=6;m.shipments++;
        }
        s.trim();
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
            Town seat=null;int direct=0;
            for(var t:m.towns)if(t.occupier==h&&t.lord==0&&t.stage>0){
                direct++;
                if(t.facilities()>=3&&t.order>=60&&!t.expansionPaused()&&m.contest(t.id)==null&&
                    (seat==null||seat.age<t.age))seat=t;
            }
            if(seat==null||direct<=(m.count(h)+1)/2)continue;
            Peerage.Noble best=null;int score=-1;
            for(var n:r.peers.members)if(m.candidate(h,n.id)){
                int fit=n.loyalty+n.honour()*3+(seat.soil<6?n.mercy():n.courage());
                if(fit>score){best=n;score=fit;}
            }
            if(best!=null)appoint(m,h,seat,best.id);
        }
    }
}
