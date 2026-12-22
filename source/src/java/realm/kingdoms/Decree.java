package realm.kingdoms;

import static realm.kingdoms.Expanse.*;

/** A request against the displayed watch and office. The caller supplies the
 * authenticated country. Decisions are checked again on the server thread. */
public record Decree(Action action,int town,int choice,int amount,int turn,int seal) {
    public enum Action {
        APPOINT, RATE, WAIVE, DEFER, AID, RECALL,
        DEMAND, SUPPORT, CALL, FOCUS, ALLOW, INSIST, GRANT, DENY, NOMINATE
    }

    public static Decree request(Expanse m,Town t,Action action,int choice,int amount){
        return new Decree(action,t.id,choice,amount,m.turn,t.seal);
    }
    public static Decree designate(Expanse m,int house,int person){
        return new Decree(Action.NOMINATE,0,person,0,m.turn,m.realms[house].peers.line.seal);
    }
    public StatusNote refusalNote(Expanse m,int house){
        if(action==Action.NOMINATE){
            var peers=m.realms[house].peers;
            if(town!=0||m.turn!=turn||peers.line.seal!=seal)return StatusNote.of(StatusNote.Code.DECREE_SUCCESSION_CHANGED);
            if(house==0?m.rebelling():peers.ruler==0)return StatusNote.of(StatusNote.Code.DECREE_CANNOT_NOMINATE);
            if(choice==peers.line.heir)return StatusNote.of(StatusNote.Code.DECREE_ALREADY_NOMINATED);
            return choice==0?StatusNote.EMPTY:Succession.ineligibleNote(m,house,choice);
        }
        var t=m.town(town);
        if(t==null||t.occupier!=house||t.stage<1)return StatusNote.of(StatusNote.Code.DECREE_SETTLED_TOWN_REQUIRED);
        if(t.seal!=seal||m.turn!=turn)return StatusNote.of(StatusNote.Code.DECREE_CONDITIONS_CHANGED);
        var r=m.realms[house];var a=t.accounts;
        if(action==Action.APPOINT)return Manors.refusalNote(m,house,t,choice);
        if(action==Action.AID){
            if(choice<1||choice>4||amount==0||!Accounts.rateAllowed(amount))return StatusNote.of(StatusNote.Code.DECREE_INVALID_AID_AMOUNT);
            if(t.lord==0&&choice!=1)return StatusNote.of(StatusNote.Code.DECREE_CROWN_FUNDS_DIRECT);
            if(a.supplying())return StatusNote.of(StatusNote.Code.DECREE_RELIEF_EN_ROUTE);
            return r.amount(choice)<amount?StatusNote.of(StatusNote.Code.DECREE_INSUFFICIENT_STORES):StatusNote.EMPTY;
        }
        if(action==Action.RECALL){
            if(!a.supplying())return StatusNote.of(StatusNote.Code.DECREE_NO_RELIEF_EN_ROUTE);
            if(a.aid.from!=0)return StatusNote.of(StatusNote.Code.DECREE_NEIGHBOUR_CARRYING);
            return r.room(a.aid.job)<a.aid.remaining()?StatusNote.of(StatusNote.Code.DECREE_STORES_FULL):StatusNote.EMPTY;
        }
        if(action==Action.GRANT||action==Action.DENY){
            var plea=Petition.current(m,t);
            if(plea==Petition.NONE||choice!=plea.ordinal())return StatusNote.of(StatusNote.Code.DECREE_PETITION_CHANGED);
            if(action==Action.GRANT&&!plea.waive(t)&&r.amount(plea.job)<20)return StatusNote.of(StatusNote.Code.DECREE_INSUFFICIENT_STORES);
            return StatusNote.EMPTY;
        }
        if(action!=Action.RATE&&action!=Action.WAIVE&&action!=Action.DEFER)return Writ.refusalNote(m,t,this);
        if(t.lord==0)return StatusNote.of(StatusNote.Code.DECREE_DIRECT_NO_TRIBUTE);
        if(t.writ!=null&&t.writ.action==Action.DEMAND&&t.writ.deciding())return StatusNote.of(StatusNote.Code.DECREE_RESOLVE_OPEN_LEVY);
        if(action==Action.WAIVE)return (m.turn<a.exempt||a.rate==0)&&a.owed==0?StatusNote.of(StatusNote.Code.DECREE_ALREADY_EXEMPT):StatusNote.EMPTY;
        if(action==Action.DEFER)return a.rate==0&&a.owed==0?StatusNote.of(StatusNote.Code.DECREE_NO_GRAIN_DUE):StatusNote.EMPTY;
        if(house==0&&m.rebelling())return StatusNote.of(StatusNote.Code.DECREE_LEVY_PAUSED_REVOLT);
        if(!Accounts.rateAllowed(amount))return StatusNote.of(StatusNote.Code.DECREE_INVALID_LEVY);
        return a.rate==amount?StatusNote.of(StatusNote.Code.DECREE_SAME_RATE):StatusNote.EMPTY;
    }
    public String refusal(Expanse m,int house){
        return refusalNote(m,house).server();
    }
    String apply(Expanse m,int house){
        StatusNote refusal=refusalNote(m,house);
        if(!refusal.isEmpty())return refusal.server();
        if(action==Action.NOMINATE){
            var r=m.realms[house];r.peers.line.nominate(m,r,choice);return "";
        }
        var t=m.town(town);var a=t.accounts;
        switch(action){
            case APPOINT->{Manors.appoint(m,house,t,choice);return "";}
            case RATE->{
                a.rate=amount;
                m.note(house,-1,2,t,t.name+"每期贡粮改为 "+amount+"，原欠不变");
            }
            case WAIVE,DEFER->a.waive(m,t,action==Action.DEFER);
            case AID->a.supply(m,t,choice,amount);
            case RECALL->a.withdraw(m,t);
            case DEMAND,SUPPORT,CALL,FOCUS->Writ.issue(m,t,this);
            case ALLOW->{t.writ.allow(m,t);return "";}
            case INSIST->{t.writ.answer(m,t,true);return "";}
            case GRANT,DENY->Petition.current(m,t).rule(m,t,action==Action.GRANT);
        }
        t.seal++;
        return "";
    }
}
