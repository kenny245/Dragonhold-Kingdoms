package realm.kingdoms;

import com.google.gson.Gson;
import java.util.*;

public final class ConvoyChecks {
    static final Gson JSON=new Gson();
    private static void test(boolean v){if(!v)throw new AssertionError();}
    private static void tick(Expanse m){m.turn++;m.convoys.step(m);}
    private static Expanse sample(){
        var m=new Expanse();
        int[][] posts=new int[11][];
        for(int h=1;h<=7;h++)posts[h]=new int[]{h*552-3700,(h%2==0?1:-1)*h*741};
        posts[9]=new int[]{100,807};
        for(int i=1;i<=7;i++)m.convoys.connect(i,posts);
        return m;
    }
    private static void dispute(){
        var m=sample();
        for(int i=0;i<6;i++)tick(m);
        var lane=m.convoys.route(3);
        test(lane.moving()&&lane.to==7&&m.official(3,7));
        long original=lane.id();
        var claim=new Expanse.Town();claim.builder=3;claim.occupier=7;
        m.diplomacy.resettled(m,claim);
        m.convoys.step(m);m.convoys.step(m);
        test(m.foes(3,7)&&!lane.moving()&&lane.halted==1&&lane.revoked==1&&!m.convoys.lost(3,original));
        var survey=new Survey(42,Survey.northwind(),List.of());
        m.realms[3].grain=m.realms[7].grain=12;
        test(m.diplomacy.initiative(m,survey,3,7,Diplomacy.Action.TRUCE));
        m.turn++;m.diplomacy.step(m,survey);m.convoys.step(m);
        test(!m.foes(3,7)&&m.permitted(3,7,true)&&!m.official(3,7));
        m=JSON.fromJson(JSON.toJson(m),Expanse.class);m.validate();
        lane=m.convoys.route(3);
        int due=m.turn+Diplomacy.TRUCE;
        while(m.turn<due){
            test(!lane.moving()&&lane.departures==1&&lane.revoked==1&&lane.received==0);
            m.turn++;m.diplomacy.expire(m);m.convoys.step(m);
        }
        test(m.official(3,7)&&lane.halted==0);
        for(int i=0;i<20&&!lane.moving();i++)tick(m);
        test(lane.moving()&&lane.id()!=original&&lane.departures==2&&lane.allowance==0);
        System.out.println("GOV-02 official route PASS one recall, one truce, new dispatch after expiry");
    }
    private static void founding(){
        var m=sample();
        m.found(new Expanse.Founding(3,0,0,0,1,1));
        m.realms[0].grain=30;m.realms[3].grain=140;
        for(int i=0;i<6;i++)tick(m);
        var line=m.convoys.route(3);
        long id=line.id();
        test(line.moving()&&line.sender(m)==0&&line.need==1&&Convoys.Lane.origin(id)==3);
        // The NPC now occupying the wilderness cannot revoke the crown's physical mail route.
        test(m.diplomacy.declare(m,m.diplomacy.preview(m,3))==Diplomacy.Result.OK&&m.captureCapital(3));
        test(line.id()==id&&line.moving()&&line.revoked==0);
        m=JSON.fromJson(JSON.toJson(m),Expanse.class);m.validate();
        line=m.convoys.route(Convoys.Lane.origin(id));
        test(m.diplomacy.declare(m,m.diplomacy.preview(m,7))==Diplomacy.Result.OK);
        m.convoys.step(m);
        test(!line.moving()&&line.revoked==1&&line.halted==1);
        test(m.captureCapital(7));
        for(int i=0;i<8;i++)tick(m);
        var reverse=m.convoys.route(7);
        test(reverse.moving()&&reverse.sender(m)==0&&reverse.need==1);
        test(m.convoys.lost(Convoys.Lane.origin(reverse.id()),reverse.id())&&!m.convoys.lost(7,reverse.id()));
        m.validate();
        System.out.println("CROWN mail PASS stable gate IDs, war, title transfer and one casualty");
    }
    public static void main(String[] args){
        founding();
        dispute();
        var a=sample();var b=sample();
        String finances=JSON.toJson(a.realms);
        int saves=0;
        for(int n=1;n<=20000;n++){
            tick(a);tick(b);
            if(n%37==0){
                b=JSON.fromJson(JSON.toJson(b),Expanse.class);
                b.validate();saves++;
            }
            for(var l:a.convoys.lanes)if(l.moving()){
                test(l.position(l.sent,0,true)==l.x&&l.position(l.sent,0,false)==l.z);
                test(l.position(l.due,0,true)==l.endX&&l.position(l.due,0,false)==l.endZ);
            }
            if(n%100==0){
                test(JSON.toJson(a.convoys).equals(JSON.toJson(b.convoys)));
                a.convoys.validate(n);
            }
        }
        test(finances.equals(JSON.toJson(a.realms)));
        int deliveries=a.convoys.lanes.stream().mapToInt(l->l.delivered).sum();
        test(deliveries>0);
        var edge=sample();
        for(int i=0;i<6;i++)tick(edge);
        var line=edge.convoys.route(3);
        test(line.relay&&line.moving()&&line.allowance==0&&line.departures==1);
        long first=line.id();
        for(int i=0;i<50;i++){
            edge=JSON.fromJson(JSON.toJson(edge),Expanse.class);
            edge.convoys.step(edge);line=edge.convoys.route(3);
            test(line.id()==first&&line.departures==1&&line.delivered==0);
        }
        test(edge.convoys.lost(3,first)&&!edge.convoys.lost(3,first));
        for(int i=0;i<20;i++)tick(edge);
        test(line.moving()&&line.id()!=first&&line.lost==1&&line.delivered==0);
        Convoys.advance(edge,line,false);Convoys.advance(edge,line,false);
        test(!line.moving()&&line.revoked==1&&line.allowance==0);
        for(int i=0;i<20;i++)tick(edge);
        test(line.moving());int at=line.due;
        while(edge.turn<at)tick(edge);
        test(line.delivered==1&&line.received==at);
        edge.convoys.step(edge);edge.convoys.validate(edge.turn);
        test(line.delivered==1);
        System.out.println("SIM-01 and 02 PASS: 20000 turns, "+saves+" saves, "+deliveries+
            " receipts. 50 handovers, interrupted carrier, closure, no treasury effect.");
    }
}
