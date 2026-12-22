package realm.kingdoms;

import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.Peerage.Deed.*;

/** A petition exists only while its underlying local grievance is present.
 * Re-evaluate on the server, including after an on-site donation. */
public enum Petition {
    NONE("城里安稳，眼下没有急事",0), APPEAL("镇民申诉 · 征粮已影响口粮",1),
    HUNGER("缺粮，请求赈济",1), TIMBER("工程缺木，请求调拨",2), STONE("工程缺石，请求调拨",3);

    public final String text;
    public final int job;
    Petition(String text,int job){this.text=text;this.job=job;}
    public static Petition current(Expanse m,Town t){
        if(t.fallen()||t.stage<1||t.residents<=0||t.accounts.supplying()||m.turn<t.reviewAfter)return NONE;
        if(t.lord!=0&&(t.accounts.owed>0&&t.local.grain<=(t.occupier==0?t.provision():Math.min(t.provision(),12+t.people()))||
            t.rationAppeal&&t.local.grain<t.provision()))return APPEAL;
        if(m.stores(t).grain<12||t.grainDebt>0)return HUNGER;
        if(t.lord!=0&&t.stage<6&&t.waiting!=0&&!t.expansionPaused())return switch(t.local.need(t.stage+1)){
            case 1->HUNGER;case 2->TIMBER;case 3->STONE;default->NONE;
        };
        return NONE;
    }
    boolean waive(Town t){return this==APPEAL&&t.accounts.owed>0;}
    public StatusNote remedyNote(Town t){
        return waive(t)?StatusNote.of(StatusNote.Code.PETITION_WAIVE_DEBT,t.accounts.owed):StatusNote.of(StatusNote.Code.PETITION_SEND_GOODS,job,20);
    }
    public String remedy(Town t){return remedyNote(t).server();}
    void rule(Expanse m,Town t,boolean grant){
        var r=m.realms[t.occupier];var n=r.peers.find(t.lord);
        if(grant){
            if(waive(t))t.accounts.waive(m,t,false);
            else t.accounts.supply(m,t,job,20);
        }
        t.order=clip(t.order+(grant?4:-6),1,100);
        if(n!=null)n.remember(m,(this==APPEAL)==grant?OVERRULED:UPHELD,r.peers.ruler,Peerage.Source.DECREE);
        if(this==APPEAL)t.rationAppeal=false;
        t.reviewAfter=m.turn+DAY;
        if(t.occupier!=0&&this==APPEAL)return; // routine NPC business stays in its local account
        m.note(t.occupier,-1,0,t,t.name+" · "+text+(grant?"，准奏，民心 +4":"，驳回，民心 −6"));
    }
    // A later shortage is a different event, even if the last writ is unchanged.
    static void checkRations(Town t){
        if(t.rationAppeal&&(t.lord==0||t.local.grain>=t.provision()))t.rationAppeal=false;
    }
    static void helped(Expanse m,Town t){
        checkRations(t);
        var w=t.writ;
        if(w!=null&&w.state==Writ.State.PETITION&&w.action==Decree.Action.DEMAND&&
            t.local.grain>=t.provision()+w.amount)w.close(m,t,"救济已至，原请缓与征令撤回");
    }
}
