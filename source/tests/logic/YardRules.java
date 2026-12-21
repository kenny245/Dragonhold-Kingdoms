package realm.kingdoms;

import com.google.gson.Gson;
import static realm.kingdoms.Outworks.*;

/** Budget, eligibility and duplicate guards without any Minecraft dependencies. */
public final class YardRules {
    private static void check(boolean test,String message){
        if(!test)throw new AssertionError(message);
    }
    private static Yard yard(int h,int n){
        var y=new Yard();y.house=h;y.number=n;y.total=400;y.signature=19*h+n;
        y.x=(h-4)*1500;y.y=63;y.z=n*2000;
        return y;
    }
    private static void invalid(Outworks plan,int turn){
        try{plan.validate(turn);throw new AssertionError("invalid record");}
        catch(IllegalStateException expected){}
    }
    public static void main(String[] args){
        var m=new Expanse();
        for(int h=1;h<=7;h++){
            m.outworks.plans.add(yard(h,1));m.outworks.plans.add(yard(h,2));
            var r=m.realms[h];r.wood=28;r.stone=16;
            if(h!=2)m.outworks.visit(h,0);
        }
        m.realms[3].stone=5;
        for(m.turn=0;m.turn<10;m.turn++){
            m.outworks.step(m);
            for(var y:m.outworks.plans)check(y.paid<0,"early funding");
        }
        m.outworks.step(m);
        check(m.outworks.get(3,1).paid<0&&m.realms[3].wood==28,"no partial reservations");
        m.realms[3].stone=10;m.outworks.step(m);
        check(m.outworks.get(3,1).paid<0,"preserve the stone reserve");
        m.realms[3].stone=16;m.outworks.step(m);
        for(int h=1;h<=7;h++)if(h!=2){
            check(m.outworks.get(h,1).paid==10&&m.realms[h].wood==16&&m.realms[h].stone==10,"exact debit");
            check(!m.outworks.get(h,1).ready(12)&&m.outworks.get(h,1).ready(13),"delivery time");
        }
        var first=m.outworks.get(1,1);
        first.hold=Hold.OCCUPIED;
        m.outworks.get(3,1).cursor=20;
        var codec=new Gson();
        for(;m.turn<=20000;m.turn++){
            m.outworks.step(m);
            if(m.turn%37==0){
                m.outworks=codec.fromJson(codec.toJson(m.outworks),Outworks.class);
                m.outworks.validate(m.turn);
                check(!m.outworks.visit(1,m.turn),"duplicate visit");
            }
        }
        check(m.outworks.get(1,2).paid==30&&m.realms[1].stone==6&&m.realms[1].wood==8,"other plot funded once");
        check(m.outworks.get(3,2).paid==-1&&m.outworks.get(3,1).cursor==20,"one active job");
        check(m.outworks.get(2,1).paid==-1&&m.realms[2].wood==28,"unvisited city");
        var resumed=m.outworks.get(1,1);
        check(resumed.hold==Hold.OCCUPIED&&resumed.signature==20,"same plan and hold");
        resumed.hold=Hold.CLEAR;
        resumed.done=m.turn;resumed.cursor=resumed.total;
        m.outworks.validate(m.turn);
        check(m.outworks.finished(1,1),"service available");
        resumed.cursor--;invalid(m.outworks,m.turn);
        resumed.cursor++;resumed.done=11;invalid(m.outworks,m.turn);
        resumed.done=m.turn;
        m.outworks.plans.remove(3);invalid(m.outworks,m.turn);
        m.outworks.plans.add(resumed);invalid(m.outworks,m.turn);
        System.out.println("SIM-03 permits PASS 14 projects, 20000 turns, 540 reloads, blocked peer and charge-once");
    }
}
