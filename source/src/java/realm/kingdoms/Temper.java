package realm.kingdoms;

import java.util.UUID;
import java.util.SplittableRandom;

/** Stable preferences follow a person through every change of occupation. */
final class Temper {
    final int courage, care, duty, thrift, honour, outgoing, curiosity, restraint;
    Temper(UUID id){
        var r=new SplittableRandom(id.getMostSignificantBits()^Long.rotateLeft(id.getLeastSignificantBits(),19));
        courage=r.nextInt(1001);care=r.nextInt(1001);duty=r.nextInt(1001);thrift=r.nextInt(1001);
        honour=r.nextInt(1001);outgoing=r.nextInt(1001);curiosity=r.nextInt(1001);restraint=r.nextInt(1001);
    }
    enum Act { WALK, TALK, EAT, REST, SLEEP, WORK, HELP, COVER, DRILL, BUILD }
    static int score(int need,int duty,int care,int preference,int risk,int effort,int crowd){
        return 35*need+25*duty+15*care+10*preference-25*risk-10*effort-10*crowd;
    }
    /** Compare hundredths without rounding. Urgent threats bypass this choice. */
    static boolean change(int current,int next,long committed){
        return committed>=60&&next-2000>=current+3000+4000;
    }
    int rate(Act act,Body b,boolean shift,boolean night,boolean friend,int crowd){
        int cost=b.pain>=500?680:110;
        return switch(act){
            case HELP -> score(400,350,care,(honour+courage)/2,b.safety(0,0)/2,cost,crowd);
            case TALK -> score(b.lonely,0,friend?care:100,outgoing+Math.min(b.stress/2,300),0,60,crowd);
            case WALK -> score(330,0,0,(curiosity+outgoing)/2,0,cost/2,crowd);
            case EAT -> score(b.hungry?1000:1000-b.energy,210,0,1000-restraint/2,0,80,crowd);
            case REST -> score(b.tired?1000:1000-b.stamina,0,friend?care/2:0,restraint,0,0,crowd);
            case SLEEP -> score(b.sleepy?1000:b.fatigue,night?850:0,0,restraint,0,60,0);
            case WORK,BUILD -> score(shift?400:50,shift?600+duty*2/5:duty/4,honour/3,
                    (thrift+restraint+b.reward)/3,b.safety(0,0),cost,crowd);
            case DRILL -> score(350,duty,honour,courage,b.pain,0,0);
            case COVER -> score(b.safety(450,0),600,friend?care:0,1000-courage,0,0,crowd);
        };
    }
}
