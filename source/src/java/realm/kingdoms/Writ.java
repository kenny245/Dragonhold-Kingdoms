package realm.kingdoms;

import static realm.kingdoms.Decree.Action.*;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.Peerage.*;
import static realm.kingdoms.Peerage.Answer.*;

/** One open mandate per town. A proposal cannot spend goods. Once on the
 * road the town's waybill is the only source of the delivered quantity. */
public final class Writ {
    public enum State {
        SENT("已发"), PETITION("待裁定"), ROAD("在途"), MUSTER("待点兵"), CLOSED("已结案");
        public final String label;
        State(String s){label=s;}
    }
    public Decree.Action action;
    public int choice,amount,issued,proposed,completed;
    public State state=State.SENT;
    public Answer reply;
    public String reason="下一轮送达",result="";
    private Writ(){}
    Writ(Decree order){
        action=order.action();choice=order.choice();amount=order.amount();issued=order.turn();
    }
    public String subject(Expanse m){
        return switch(action){
            case DEMAND->"征粮 "+amount;
            case SUPPORT->"支援"+m.town(choice).name+" "+amount+" 粮";
            case CALL->"召一岗赴王都";
            case FOCUS->Development.values()[choice].label+"优先";
            default->throw new IllegalStateException("Unknown order");
        };
    }
    public String summary(Expanse m){
        return subject(m)+" · "+state.label+(reply==null?"":" · "+reply.label);
    }
    public String progress(){
        if(state==State.PETITION)return (action==DEMAND||action==SUPPORT?"拟交 "+proposed+" · ":"")+"第 "+(issued+5)+" 轮按答复办理";
        if(state==State.ROAD)return "实收 "+completed+" / 已发 "+proposed+" · "+result;
        return result;
    }
    public boolean open(){return state!=State.CLOSED;}
    boolean deciding(){return state==State.SENT||state==State.PETITION||state==State.MUSTER;}
    private static boolean other(Expanse m,Town t,int id){
        var dest=m.town(id);
        return dest!=null&&dest!=t&&dest.occupier==t.occupier&&dest.stage>0&&!dest.accounts.supplying();
    }
    static String refusal(Expanse m,Town t,Decree d){
        var w=t.writ;
        if(d.action()==ALLOW||d.action()==INSIST){
            if(w==null||w.state!=State.PETITION)return "请愿已经失效";
            if(d.action()==ALLOW)return "";
        }else if(w!=null&&w.open())return "上一道王令尚未结案";
        if(t.occupier==0&&m.rebelling())return "叛乱中暂缓发令";
        if(m.turn<t.defiantUntil)return "领主抗命，尚需 "+(t.defiantUntil-m.turn)+" 轮";
        return switch(d.action()){
            case DEMAND->{
                if(t.lord==0||d.amount()!=50)yield "仅向封地征粮 50";
                if(t.accounts.owed>0||t.accounts.collecting())yield "请先处理原欠与在途贡赋";
                yield t.accounts.exempt>m.turn?"仍在免征期":"";
            }
            case SUPPORT->t.lord!=0&&d.amount()==20&&other(m,t,d.choice())?"":"需另一座可接收救济的本国边镇";
            case CALL->d.amount()!=0?"每次限一岗":t.service!=null?"已有服役者":t.made<1?"需先实地建成岗哨":m.contest(t.id)!=null?"围城中不得调离":"";
            case FOCUS->d.amount()==0&&d.choice()>=0&&d.choice()<Development.values().length?"":"未知发展方向";
            case INSIST->"";
            default->"无效王令";
        };
    }
    static void issue(Expanse m,Town t,Decree d){
        t.writ=new Writ(d);
        m.note(t.occupier,-1,0,t,"王令已发往"+t.name+" · "+t.writ.subject(m));
    }
    void close(Expanse m,Town t,String why){
        state=State.CLOSED;result=why;t.seal++;
        m.note(t.occupier,-1,0,t,t.name+" · "+subject(m)+" · "+why);
    }
    static void changedOffice(Expanse m,Town t){
        if(t.writ!=null&&t.writ.deciding())t.writ.close(m,t,"任免后未执行的王令撤销");
        if(t.focus==Development.AUTO){t.project=Development.AUTO;t.progressLocal=0;}
        t.defiantUntil=0;
    }
    static void changeFlag(Expanse m,Town t){
        if(t.writ!=null&&t.writ.open())t.writ.close(m,t,"原治理权结束，已起运货物按运单结算");
        t.writ=null;t.service=null;t.defiantUntil=t.reviewAfter=t.progressLocal=0;
        t.focus=t.project=Development.AUTO;
    }
    private Reply response(Expanse m,Town t,boolean insist){
        var n=m.realms[t.occupier].peers.find(t.lord);
        if(n==null)return new Reply(ACCEPT,0,"王室直辖");
        if(action==DEMAND||action==SUPPORT)
            return n.answer(amount,t.local.grain,t.provision(),t.order,action==SUPPORT?m.town(choice).lord:0,insist);
        if(n.loyalty+n.trust<55)return new Reply(insist?DEFY:REFUSE,0,"王室无信，难再听令");
        if(!insist&&action==CALL&&(t.order<40||n.courage()<3&&t.order<65))
            return new Reply(Answer.DEFER,0,"当地不稳，请准留守");
        if(!insist&&action==FOCUS&&choice>Development.FARM.ordinal()&&t.local.grain<t.provision()&&n.mercy()>=3)
            return new Reply(REVIEW,0,"存粮未足，请先务农");
        return new Reply(ACCEPT,0,"愿遵王命");
    }
    void step(Expanse m,Town t){
        if(deciding()&&t.occupier==0&&m.rebelling()){close(m,t,"因叛乱撤回");return;}
        if(state==State.MUSTER&&m.turn>=issued+DAY){close(m,t,"未到访或无可调守军，本次未出发");return;}
        if(!deciding()||state==State.MUSTER)return;
        if(action==SUPPORT&&!other(m,t,choice)){close(m,t,"受援地已变，本次未交粮");return;}
        if(state==State.SENT&&m.turn>issued)answer(m,t,false);
        else if(state==State.PETITION&&m.turn>=issued+5)allow(m,t);
    }
    void answer(Expanse m,Town t,boolean insist){
        if(t.occupier==0&&m.rebelling()){close(m,t,"因叛乱撤回");return;}
        if(action==SUPPORT&&!other(m,t,choice)){close(m,t,"受援地已有安排");return;}
        var offer=response(m,t,insist);
        reply=offer.answer();proposed=offer.amount();reason=offer.reason();
        if(reply==DEFY){
            t.defiantUntil=m.turn+DAY;
            close(m,t,"公开抗命一日 · "+reason);return;
        }
        if(reply==ACCEPT){carryOut(m,t,insist);return;}
        if(insist){close(m,t,"坚持后仍未履行 · "+reason);return;}
        state=State.PETITION;t.seal++;
        m.note(t.occupier,-1,0,t,t.name+" · "+reply.label+" · "+reason);
    }
    void allow(Expanse m,Town t){
        if(t.occupier==0&&m.rebelling()){close(m,t,"因叛乱撤回");return;}
        if(reply==PART||reply==Answer.DEFER&&action==DEMAND){
            carryOut(m,t,false);
        }else close(m,t,"采纳地方意见，本次撤回");
    }
    private void carryOut(Expanse m,Town t,boolean insist){
        if(action==CALL){
            if(m.contest(t.id)!=null){close(m,t,"战时不调岗");return;}
            state=State.MUSTER;result="前往边镇点兵，须有空闲守军";t.seal++;return;
        }
        if(action==FOCUS){
            t.focus=t.project=Development.values()[choice];t.progressLocal=0;
            close(m,t,"已改方向，完工后结算");return;
        }
        if(action==SUPPORT&&!other(m,t,choice)){close(m,t,"受援地已变");return;}
        var n=m.realms[t.occupier].peers.find(t.lord);
        int free=Math.max(0,t.local.grain-t.provision());
        if(!insist)proposed=Math.min(free,proposed);
        if(proposed>free){
            t.rationAppeal=true;
            t.order=Math.max(1,t.order-10);
            n.remember(m,Deed.PRESSURE,0,Peerage.Source.DECREE);t.reviewAfter=0;
        }
        if(action==DEMAND){
            var a=t.accounts;
            a.owed=amount;a.next=m.turn+DAY;
            if(proposed>0)a.levy(m,t,proposed);
            result=a.owed==0?"全额起运":"余 "+a.owed+" 延期一日";
            if(!insist&&a.owed>0)n.remember(m,Deed.KEPT,0,Peerage.Source.DECREE);
            a.notice=result;
        }else{
            if(proposed>0)m.town(choice).accounts.support(m,t,m.town(choice),proposed);
            result="援粮 "+proposed;
        }
        if(proposed==0){close(m,t,result);return;}
        state=State.ROAD;t.seal++;
        m.note(t.occupier,-1,2,t,t.name+" · "+subject(m)+" · 起运 "+proposed+"，"+result);
    }
    static void receipt(Expanse m,Accounts.Shipment s){
        if(s.from==0)return;
        Town t=m.town(s.from);
        var w=t.writ;
        if(w==null||w.state!=State.ROAD||s.house!=t.occupier)return;
        if(s.to==0?w.action!=DEMAND:w.action!=SUPPORT||w.choice!=s.to)return;
        w.completed=s.received;
        if(!s.moving())w.close(m,t,s.progress(m.turn)+(w.action==DEMAND?" · 余欠 "+t.accounts.owed:""));
    }
    boolean valid(Expanse m,Town t){
        if(action==null||state==null||t.fallen()||issued<0||issued>m.turn||reason==null||result==null||completed<0||
            proposed<completed||proposed>amount||state!=State.SENT&&state!=State.CLOSED&&reply==null)return false;
        if(deciding()&&(action==DEMAND||action==SUPPORT)&&t.lord==0)return false;
        // A dispatched order can only close on its own still-moving waybill.
        // The governor may have changed since dispatch.
        if(state==State.ROAD){
            var target=action==SUPPORT?m.town(choice):null;
            var load=action==DEMAND?t.accounts.tax:target==null?null:target.accounts.aid;
            if(load==null||!load.moving()||load.house!=t.occupier||load.from!=t.id||
                load.sent<issued||load.amount!=proposed||load.received!=completed)return false;
        }
        return switch(action){
            case DEMAND->amount==50;
            case SUPPORT->amount==20&&m.town(choice)!=null&&choice!=t.id;
            case CALL->amount==0||amount==1&&state==State.CLOSED;
            case FOCUS->amount==0&&choice>=0&&choice<Development.values().length;
            default->false;
        };
    }
}
