package realm.kingdoms;

import java.util.ArrayList;
import java.util.List;

import static realm.kingdoms.Expanse.*;

/** One assessment and two waybills per town. Money already in a wagon is in
 * neither store. Retain the last receipt until a new consignment takes its place. */
public final class Accounts {
    public int rate,next,owed,exempt;
    public Shipment tax,aid;
    private final List<BrokenPromise> brokenPromises=new ArrayList<>();
    public String notice="";
    public static final String[] GOODS={"","粮","木","石","金"};

    public static final class Shipment {
        public int house,from,to,job,amount,sent,due,received,returned,lost;
        int donor;
        boolean emergency;
        // Old waybills have no record of the governor. Zero records direct Crown rule.
        private static final int UNRECORDED=-1;
        private int promisedTo=UNRECORDED;
        private Shipment(){}
        Shipment(int h,int from,int to,int job,int amount,int turn){
            house=h;this.from=from;this.to=to;this.job=job;this.amount=amount;sent=turn;due=turn+2;
        }
        public int remaining(){return amount-received-returned-lost;}
        public boolean moving(){return remaining()>0;}
        private String endpoint(Expanse m,int town){return town==0?m.banner(house)+"王库":m.town(town).name;}
        public String route(Expanse m){
            return endpoint(m,from)+" → "+endpoint(m,to)+" · "+GOODS[job]+" "+amount;
        }
        public String progress(int turn){
            String status=moving()?(turn<due?"在途 "+(due-turn)+" 轮":"仓满暂存 "+remaining()):
                returned+lost>0?"中断":"结清";
            return "已收 "+received+" · "+status+(returned>0?" · 退回 "+returned:"")+(lost>0?" · 损失 "+lost:"");
        }
        boolean valid(Expanse m,Town t,boolean tribute){
            return house>=0&&house<8&&job>=1&&job<=4&&amount>0&&amount<=50&&sent>=0&&sent<=m.turn&&
                (!emergency||!tribute&&from==0&&job==1&&amount==20)&&
                due==sent+2&&received>=0&&received<=amount&&returned>=0&&returned<=amount&&lost>=0&&lost<=amount&&
                remaining()>=0&&(received==0||m.turn>=due)&&(returned+lost==0||!moving())&&
                (donor==0||Peerage.belongs(donor,house))&&
                (promisedTo==UNRECORDED||from==0&&(promisedTo==0||
                    Peerage.belongs(promisedTo,house)&&promisedTo<m.realms[house].peers.next))&&
                (tribute?to==0&&from==t.id&&job==1:to==t.id&&(from==0||
                    from!=to&&m.town(from)!=null&&job==1&&donor!=0)&&(!moving()||t.occupier==house));
        }
    }
    public boolean collecting(){return tax!=null&&tax.moving();}
    public boolean supplying(){return aid!=null&&aid.moving();}
    public static boolean rateAllowed(int amount){return amount==0||amount==10||amount==20||amount==50;}
    void grant(int turn){rate=10;next=turn+DAY;}
    void end(Expanse m,Town t){
        t.rationAppeal=false;
        if(owed>0)m.note(t.occupier,-1,2,t,t.name+"撤封，未起运欠粮 "+owed+" 注销");
        owed=rate=next=exempt=0;notice="";
        // Cargo already sent as tribute remains payable to the original Crown.
    }
    String deferral(){
        return "延期至第 "+next+" 轮，"+(owed==0?"当前无欠粮":"尚欠粮 "+owed);
    }
    void waive(Expanse m,Town t,boolean defer){
        if(defer){
            next=Math.max(next,m.turn)+DAY;
            notice=deferral();
        }else{
            notice="免去欠粮 "+owed+"，下一日停征";
            owed=0;exempt=m.turn+DAY;next=exempt+1;
        }
        if(t.occupier==0||defer)m.note(t.occupier,-1,2,t,t.name+" · "+notice);
    }
    void levy(Expanse m,Town t,int units){
        t.local.spend(1,units,"贡粮起运 "+t.name);owed-=units;
        tax=new Shipment(t.occupier,t.id,0,1,units,m.turn);
    }
    void supply(Expanse m,Town t,int job,int units){
        m.realms[t.occupier].spend(job,units,"援助 "+t.name);
        aid=new Shipment(t.occupier,0,t.id,job,units,m.turn);
        aid.donor=m.realms[t.occupier].peers.ruler;
        aid.promisedTo=t.lord;
        m.note(t.occupier,-1,2,t,aid.route(m)+" 起运");
    }
    void emergency(Expanse m,Town t){
        supply(m,t,1,20);
        aid.emergency=true;
    }
    boolean grainComing(Expanse m,Town t){
        return aid!=null&&aid.from==0&&aid.house==t.occupier&&aid.job==1&&aid.remaining()>=6&&m.turn<aid.due;
    }
    void support(Expanse m,Town source,Town target,int units){
        source.local.spend(1,units,"接济 "+target.name);
        aid=new Shipment(source.occupier,source.id,target.id,1,units,m.turn);
        aid.donor=source.lord;
        target.seal++;
        m.note(source.occupier,-1,2,target,aid.route(m)+" 起运");
    }
    // Only a voluntary recall before first receipt breaks a promise.
    // Notices travel to the original people, even after a change of office.
    static final class BrokenPromise {
        int lord,ruler,due;
        BrokenPromise(int lord,int ruler,int due){this.lord=lord;this.ruler=ruler;this.due=due;}
    }
    void withdraw(Expanse m,Town t){
        // The recipient was fixed at dispatch. The decision to recall belongs
        // to today's ruler, even if a predecessor originally sent the goods.
        int lord=aid.promisedTo==Shipment.UNRECORDED?t.lord:aid.promisedTo;
        if(lord!=0&&aid.received==0){
            int ruler=m.realms[t.occupier].peers.ruler,due=Math.max(m.turn+1,aid.due);
            if(brokenPromises.stream().noneMatch(p->p.lord==lord&&p.ruler==ruler&&p.due==due))
                brokenPromises.add(new BrokenPromise(lord,ruler,due));
        }
        recall(m,t);
    }
    void recall(Expanse m,Town t){
        if(!supplying())return;
        var source=m.town(aid.from);
        Stores store=source==null?m.realms[aid.house]:source.occupier==aid.house?m.stores(source):null;
        if(store!=null){
            aid.returned=Math.max(0,Math.min(store.room(aid.job),aid.remaining()));
            store.accept(aid.job,aid.returned,"撤回援助 "+t.name);
        }
        aid.lost=aid.remaining();
        Writ.receipt(m,aid);
        m.note(aid.house,-1,2,t,aid.route(m)+" · "+aid.progress(m.turn));
    }
    private void arrive(Expanse m,Town t,Shipment s){
        if(s==null||!s.moving()||m.turn<s.due)return;
        var receiver=s.to==0?m.realms[s.house]:t.local;
        // A royal district already shares its materials with the Crown.
        // Grain sent there is issued as rations directly to residents.
        boolean ration=s.to!=0&&t.lord==0&&s.job==1;
        int units=ration?s.remaining():Math.min(receiver.room(s.job),s.remaining());
        if(units<=0)return;
        boolean first=s.received==0;
        if(!ration)receiver.accept(s.job,units,s.route(m));
        s.received+=units;
        if(s.to!=0&&first){
            if(s.job==1){
                t.order=Math.min(100,t.order+Math.min(12,units/2));
                t.grainDebt=Math.max(0,t.grainDebt-units/5);t.relief++;
            }
            var peers=m.realms[t.occupier].peers;
            if(t.lord!=0)peers.learn(t.lord,m,s.from==0?Peerage.Deed.AID:Peerage.Deed.NEIGHBOUR,s.donor);
        }
        if(s.to!=0&&s.job==1)Petition.helped(m,t);
        Writ.receipt(m,s);
        if(!s.moving()&&(s.to!=0||s.house==0))m.note(s.house,-1,2,t,s.route(m)+" · "+s.progress(m.turn));
    }
    void step(Expanse m,Town t){
        for(var it=brokenPromises.iterator();it.hasNext();){
            var notice=it.next();
            if(m.turn<notice.due)continue;
            m.realms[Peerage.houseOf(notice.lord)].peers.learn(notice.lord,m,Peerage.Deed.BROKEN,notice.ruler);
            it.remove();
        }
        arrive(m,t,tax);arrive(m,t,aid);
        if(t.lord==0||m.turn<next||collecting()||t.occupier==0&&m.rebelling()||m.turn<t.defiantUntil||
           t.writ!=null&&t.writ.action==Decree.Action.DEMAND&&t.writ.deciding())return;
        if(owed==0)owed=rate;
        next=m.turn+DAY;
        if(owed==0)return;
        var reply=m.realms[t.occupier].peers.find(t.lord).answer(owed,t.local.grain,t.provision(),t.order,0,false);
        int pay=reply.amount();
        if(pay>0)levy(m,t,pay);
        notice=reply.answer().label+" · 起运 "+pay+"，欠 "+owed+" · "+reply.reason();
        if(t.occupier==0)m.note(0,-1,2,t,t.name+" · "+notice);
    }
    boolean valid(Expanse m,Town t){
        for(var p:brokenPromises)
            if(p.lord<8||p.due<=0||p.ruler!=0&&!Peerage.belongs(p.ruler,Peerage.houseOf(p.lord)))return false;
        return rateAllowed(rate)&&next>=0&&owed>=0&&owed<=50&&exempt>=0&&notice!=null&&
            (t.lord!=0||rate==0&&owed==0&&next==0&&exempt==0)&&
            (tax==null||tax.valid(m,t,true))&&(aid==null||aid.valid(m,t,false));
    }
}
