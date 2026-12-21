package realm.kingdoms;

import com.google.gson.Gson;
import static realm.kingdoms.Body.Effort.*;

public final class BodyChecks {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        Body b=new Body();
        b.energy=350;b.wants();
        check(b.hungry&&b.meal(1)&&!b.meal(1)&&!b.meal(1));
        b.advance(800,WALK,true);
        check(b.energy==920&&!b.hungry);
        b=new Body();b.stress=100;
        b.alert(25,350);b.alert(25,650);b.alert(25,350);b.alert(25,650);
        check(b.shock==650&&b.startled);
        b.advance(120,IDLE,true);
        check(b.shock==590&&b.stress==118);
        b.advance(20,IDLE,true);
        check(b.stress==118&&b.startled);
        b=new Body();b.stamina=210;b.fatigue=500;b.advance(200,WORK,true);
        check(b.stamina==170&&b.tired);
        b.advance(840,REST,true);
        check(b.stamina==506&&b.fatigue==552&&!b.tired);
        b=new Body();b.hurt(5,20);b.advance(200,REST,true);
        check(b.pain==160);
        var gson=new Gson();
        for(int slice:new int[]{1,20,37,740}){
            b=new Body();
            for(int i=0;i<740;i+=slice){
                b.advance(Math.min(740-i,slice),WALK,true);
                if(i==slice*2)b=gson.fromJson(gson.toJson(b),Body.class);
            }
            check(b.energy==773&&b.quarters==3&&b.ticks==0);
        }
        for(int energy:new int[]{150,800}){
            b=new Body();b.energy=energy;b.stamina=300;b.advance(400,REST,true);
            check(b.stamina==300+(energy==150?80:160));
        }
        int first=Temper.score(300,900,200,500,100,300,100);
        int second=Temper.score(950,0,0,400,0,100,0);
        check(first+3000==37500&&second-2000==34250&&!Temper.change(first,second,200));
        check(!Temper.change(10000,24000,59)&&Temper.change(10000,24000,60));
        System.out.println("BIO: five reference histories, hunger, alert, pain, rest, fractions, segmented reload and task hysteresis PASS");
    }
}
