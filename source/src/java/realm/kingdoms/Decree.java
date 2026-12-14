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
    public String refusal(Expanse m,int house){
        if(action==Action.NOMINATE){
            var peers=m.realms[house].peers;
            if(town!=0||m.turn!=turn||peers.line.seal!=seal)return "继承名册有变";
            if(house==0?m.rebelling():peers.ruler==0)return "当前无权指定";
            if(choice==peers.line.heir)return "已是当前指定";
            return choice==0?"":Succession.ineligible(m,house,choice);
        }
        var t=m.town(town);
        if(t==null||t.occupier!=house||t.stage<1)return "限本国已落营边镇";
        if(t.seal!=seal||m.turn!=turn)return "情形有变，请重新核对";
        var r=m.realms[house];var a=t.accounts;
        if(action==Action.APPOINT)return Manors.refusal(m,house,t,choice);
        if(action==Action.AID){
            if(choice<1||choice>4||amount==0||!Accounts.rateAllowed(amount))return "无效的调拨额";
            if(t.lord==0&&choice!=1)return "直辖地材料已由王库负担";
            if(a.supplying())return "已有救济在途";
            return r.amount(choice)<amount?"王库不足":"";
        }
        if(action==Action.RECALL){
            if(!a.supplying())return "无在途救济";
            if(a.aid.from!=0)return "援粮由友邻承运";
            return r.room(a.aid.job)<a.aid.remaining()?"王库无处收回余货":"";
        }
        if(action==Action.GRANT||action==Action.DENY){
            var plea=Petition.current(m,t);
            if(plea==Petition.NONE||choice!=plea.ordinal())return "请愿已变，毋须复议";
            if(action==Action.GRANT&&!plea.waive(t)&&r.amount(plea.job)<20)return "王库不足";
            return "";
        }
        if(action!=Action.RATE&&action!=Action.WAIVE&&action!=Action.DEFER)return Writ.refusal(m,t,this);
        if(t.lord==0)return "直辖地不纳贡";
        if(t.writ!=null&&t.writ.action==Action.DEMAND&&t.writ.deciding())return "请先裁定当前征令";
        if(action==Action.WAIVE)return (m.turn<a.exempt||a.rate==0)&&a.owed==0?"已免征":"";
        if(action==Action.DEFER)return a.rate==0&&a.owed==0?"无应征粮":"";
        if(house==0&&m.rebelling())return "叛乱中，暂缓征调";
        if(!Accounts.rateAllowed(amount))return "无效的征粮额";
        return a.rate==amount?"当前定额":"";
    }
    String apply(Expanse m,int house){
        String why=refusal(m,house);
        if(!why.isEmpty())return why;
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
            case RECALL->{
                if(t.lord!=0&&a.aid.received==0){
                    a.disappointed=t.lord;a.brokenBy=m.realms[house].peers.ruler;
                    a.brokenAt=Math.max(m.turn+1,a.aid.due);
                }
                a.recall(m,t);
            }
            case DEMAND,SUPPORT,CALL,FOCUS->Writ.issue(m,t,this);
            case ALLOW->{t.writ.allow(m,t);return "";}
            case INSIST->{t.writ.answer(m,t,true);return "";}
            case GRANT,DENY->Petition.current(m,t).rule(m,t,action==Action.GRANT);
        }
        t.seal++;
        return "";
    }
}
