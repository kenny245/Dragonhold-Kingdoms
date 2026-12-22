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
        if(t.local.grain<t.provision())return FARM;
        if(t.order<55+n.courage()*5&&t.facilities()>=5)return DEFENCE;
        if(t.local.treasury<20+10*n.greed()&&t.local.grain>t.provision()+6&&t.facilities()>=4)return TRADE;
        return AUTO;
    }
    public StatusNote obstacleNote(Expanse m,Town t){
        if(this==AUTO)return StatusNote.EMPTY;
        if(t.facilities()<rank)return StatusNote.of(StatusNote.Code.DEV_NEEDS_RANK,rank);
        if(t.expansionPaused()||m.contest(t.id)!=null||t.occupier==0&&m.rebelling())return StatusNote.of(StatusNote.Code.DEV_WORK_HALTED);
        var s=m.stores(t);
        return switch(this){
            case FARM->s.room(1)<1?StatusNote.of(StatusNote.Code.DEV_GRANARY_FULL):StatusNote.EMPTY;
            case TRADE->s.grain<10?StatusNote.of(StatusNote.Code.DEV_NEEDS_GRAIN,10):s.room(4)<6?StatusNote.of(StatusNote.Code.DEV_TREASURY_FULL):StatusNote.EMPTY;
            case DEFENCE->t.order>=100?StatusNote.of(StatusNote.Code.DEV_MORALE_MAX):s.wood<4||s.stone<4?StatusNote.of(StatusNote.Code.DEV_NEEDS_WOOD_STONE,4):StatusNote.EMPTY;
            default->StatusNote.EMPTY;
        };
    }
    public String obstacle(Expanse m,Town t){
        return obstacleNote(m,t).server();
    }
    static void work(Expanse m,Town t){
        var job=choose(m,t);
        if(t.project!=job){t.project=job;t.progressLocal=0;}
        if(job==AUTO||!job.obstacleNote(m,t).isEmpty()||++t.progressLocal<3)return;
        var s=m.stores(t);
        switch(job){
            case FARM->t.lastJob="优先采收，按入仓计粮";
            case TRADE->t.lastJob="优先供市，按实收结算";
            case DEFENCE->{
                int gain=Math.min(8,100-t.order);
                s.issue(0,4,4,"驻防修缮 "+t.name);t.order+=gain;t.lastJob="修缮木石各 4，民心 +"+gain;
            }
            default->throw new IllegalStateException();
        }
        t.progressLocal=0;
    }
}
