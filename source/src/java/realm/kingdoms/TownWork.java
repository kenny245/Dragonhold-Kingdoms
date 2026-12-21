package realm.kingdoms;

import static realm.kingdoms.Expanse.*;

/** Households on an unmaterialised frontier work a distinct leased strip.
 * Once the actual district takes over, its cooperative inherits this lease,
 * including every previously quarried unit. No chunk tickets or back pay. */
final class TownWork {
    int last,ore=240,trees=36;
    long cut,regrown,harvest,shifts;
    int day=-1,foodToday,woodToday,stoneToday;
    boolean handed;
    transient boolean present;
    boolean valid(int turn){
        return day>=-1&&day<=(turn-1)/DAY&&foodToday>=0&&foodToday<=32&&
            woodToday>=0&&woodToday<=12&&stoneToday>=0&&stoneToday<=12&&last>=0&&last<=turn&&ore>=0&&ore<=240&&trees>=0&&trees<=36&&cut>=0&&regrown>=0&&
            cut<=3L*turn&&regrown<=6L*turn&&trees+cut==36+regrown&&harvest>=0&&harvest<=8L*turn&&
            shifts>=0&&shifts<=turn;
    }
    void transfer(Cooperative local,int turn){
        if(handed)return;
        handed=true;
        if(day>=0&&day==(turn-1)/DAY&&local.day<day){
            local.day=day;local.baked=foodToday;local.logged=woodToday;local.mined=stoneToday;
        }
        if(local.mineRights==0&&ore!=240){
            local.mineRights=1;local.ore=ore;local.extracted=240-ore;
        }
        if(local.forestRights==0&&cut>0){
            local.forestRights=1;local.timber=trees;local.cut=cut;local.restored=regrown;
        }
    }
    void step(Expanse m,Town t,java.util.function.IntPredicate blocked){
        if(handed||present||!t.claimed||!t.virgin()||t.stage<2||t.fallen()||t.expansionPaused()||
            t.residents<3||t.order<35||t.blight>0||t.scorched||m.contest(t.id)!=null||
            t.occupier==0&&m.rebelling()||last>=m.turn||(m.turn+t.id)%5!=0)return;
        // A blockaded route cannot sell any surplus. No production is
        // credited retroactively when the road opens.
        int x=(t.x+t.ax)/2,z=(t.z+t.az)/2;
        if(blocked.test(Survey.tile(x,z))&&blocked.test(Survey.tile(x+64,z))&&blocked.test(Survey.tile(x,z+64)))return;
        last=m.turn;
        // Four shifts per day. Households feed their own workers before
        // selling a surplus. A small camp can farm but cannot staff every job.
        int labour=Math.min(12,t.residents)*(t.order>=65?2:1)/2;
        if(labour<3)return;
        shifts++;
        if(day!=(m.turn-1)/DAY){
            day=(m.turn-1)/DAY;
            foodToday=woodToday=stoneToday=0;
        }
        var s=m.stores(t);
        int hands=Math.min(5,Math.max(2,labour-2));
        int shift=(m.turn+t.id)/5;
        int food=(hands*(5+Math.min(14,t.soil))+Math.floorMod(shift*7,32))/32;
        if(t.stage>=5&&shift%2==0)food--;  // feed the garrison locally first
        if((t.purpose==1||t.project==Development.FARM)&&shift%2==1)food++;
        if(t.stage==4&&labour>=7&&shift%4==0)food++;
        // The market sells only this shift's actual surplus outside the
        // district. These are operating funds, never player copper. A fief
        // keeps its proceeds and remits grain via the normal tax wagon.
        if(t.stage>=4&&labour>=7&&food>=2&&s.treasury<42&&s.grain>=t.provision()&&
           (t.project==Development.AUTO||t.project==Development.TRADE)&&
           Math.floorMod(shift,t.project==Development.TRADE?12:24)==1&&
           s.accept(4,1,"边市售出余粮 2 · "+t.name)==1){
            food-=2;foodToday+=2;
        }
        if(food>0){
            int n=s.accept(1,Math.min(8,food),"边镇余粮 "+t.name);
            harvest+=n;foodToday+=n;
        }
        if(t.stage<3)return;
        if((m.turn+t.id)%DAY==0){
            int gain=Math.min(36-trees,Math.min(6,2+t.forest/3));
            trees+=gain;regrown+=gain;
        }
        int remaining=labour-hands;
        if(remaining<=0)return;
        int loggers=Math.min(3,(remaining+((m.turn+t.id)/5%2))/2);
        int miners=Math.min(3,remaining-loggers);
        if(loggers>0&&trees>0){
            int n=s.accept(2,Math.min(trees,(loggers*(6+Math.min(12,t.forest))+
                (t.purpose==2?10:0)+Math.floorMod(shift*11,32))/32),"边镇采木 "+t.name);
            trees-=n;cut+=n;woodToday+=n;
        }
        if(miners>0&&ore>0){
            int n=s.accept(3,Math.min(ore,(miners*(4+Math.min(12,t.rock))+
                Math.floorMod(shift*13,36))/36),"边镇采石 "+t.name);
            ore-=n;stoneToday+=n;
        }
    }
}
