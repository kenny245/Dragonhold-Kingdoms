package realm.kingdoms;

import static realm.kingdoms.Expanse.*;

/** Small recurring district jobs. A directive changes the next job, never
 * the town's construction rank, the paid cursor or the current battle roll. */
public enum Development {
    AUTO("自治",0), FARM("务农",2), TRADE("通商",4), DEFENCE("防务",5);
    public final String label;
    final int rank;
    Development(String name,int rank){label=name;this.rank=rank;}
    private static Development choose(Expanse m,Town t){
        if(t.focus!=AUTO||t.lord==0)return t.focus;
        var n=m.realms[t.occupier].peers.find(t.lord);
        if(t.local.grain<t.provision()&&t.local.wood>=6)return FARM;
        if(t.order<55+n.courage()*5&&t.facilities()>=5)return DEFENCE;
        if(t.local.treasury<20+10*n.greed()&&t.local.grain>t.provision()+6&&t.facilities()>=4)return TRADE;
        return AUTO;
    }
    public String obstacle(Expanse m,Town t){
        if(this==AUTO)return "";
        if(t.facilities()<rank)return "须先建成"+Expanse.label(rank);
        if(t.expansionPaused()||m.contest(t.id)!=null||t.occupier==0&&m.rebelling())return "工地暂停";
        var s=m.stores(t);
        return switch(this){
            case FARM->s.wood<4?"需木 4":s.room(1)<harvest(t)?"粮仓不足":"";
            case TRADE->s.grain<10?"须备粮 10":s.room(4)<6?"金库不足":"";
            case DEFENCE->t.order>=100?"民心已满":s.wood<4||s.stone<4?"需木石各 4":"";
            default->"";
        };
    }
    private static int harvest(Town t){return 6+(t.soil+t.water)/4;}
    static void work(Expanse m,Town t){
        var job=choose(m,t);
        if(t.project!=job){t.project=job;t.progressLocal=0;}
        if(job==AUTO||!job.obstacle(m,t).isEmpty()||++t.progressLocal<3)return;
        var s=m.stores(t);
        switch(job){
            case FARM->{s.wood-=4;s.grain+=harvest(t);t.lastJob="木 4 换收粮 "+harvest(t);}
            case TRADE->{s.grain-=4;s.treasury+=6;t.lastJob="粮 4 换金 6";}
            case DEFENCE->{
                int gain=Math.min(8,100-t.order);
                s.wood-=4;s.stone-=4;t.order+=gain;t.lastJob="修缮木石各 4，民心 +"+gain;
            }
            default->throw new IllegalStateException();
        }
        t.progressLocal=0;
    }
}
