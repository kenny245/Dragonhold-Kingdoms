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
    public static void main(String[] args){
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
