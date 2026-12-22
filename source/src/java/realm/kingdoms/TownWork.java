package realm.kingdoms;

import static realm.kingdoms.Expanse.*;

/** Households on an unmaterialised frontier work a distinct leased strip.
 * Once the actual district takes over, its cooperative inherits this lease,
 * including every previously quarried unit. No chunk tickets or back pay. */
final class TownWork {
    int last,ore=240,trees=36;
    long cut,regrown,harvest,shifts;
    int day=-1,foodToday,woodToday,stoneToday,summaryWatch;
    boolean summary(int turn){return turn>0&&(summaryWatch==turn||last==turn);}
    private void resetDay(int turn){
        int today=Math.max(0,turn-1)/DAY;
        if(day==today)return;
        day=today;foodToday=woodToday=stoneToday=0;
    }
    /** Count new yield at creation, not when a previously harvested parcel reaches the shelf. */
    int room(int turn,int item){
        resetDay(turn);
        return switch(item){case 1->32-foodToday;case 2->12-woodToday;case 3->12-stoneToday;default->Integer.MAX_VALUE;};
    }
    void produced(int turn,int item,int units){
        if(units<0||units>room(turn,item))throw new IllegalStateException("Frontier production quota");
        switch(item){case 1->foodToday+=units;case 2->woodToday+=units;case 3->stoneToday+=units;default->{}}
    }
    boolean handed;
    transient boolean present;
    // Resolved per watch from the census. Never serialize a second copy.
    transient Cooperative lease;
    transient boolean unsafe;
    void bind(Cooperative market,int turn){
        lease=market;
        if(market!=null)transfer(market,turn);
    }
    boolean valid(int turn){
        return summaryWatch>=0&&summaryWatch<=turn&&day>=-1&&day<=(turn-1)/DAY&&foodToday>=0&&foodToday<=32&&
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
        if(present||handed&&lease==null||!t.claimed||t.fallen()||t.frozen||t.invalidWork()||
            t.hold!=OPEN&&t.hold!=UNLOADED&&t.hold!=CREW||m.contest(t.id)!=null||t.occupier==0&&m.rebelling())return;
        int rank=t.facilities(); // visited districts only count physically finished ranks
        if(t.surveyed&&t.stage>t.made)t.advanceTo=Math.max(t.advanceTo,t.stage);
        if(rank<2||t.residents<3||t.order<35||t.blight>0||t.scorched)return;
        // Persist the exclusive decision before anyone can load the district in this watch.
        summaryWatch=m.turn;
        if(last>=m.turn)return;
        // A blockaded route cannot sell any surplus. No production is
        // credited retroactively when the road opens.
        int x=(t.x+t.ax)/2,z=(t.z+t.az)/2;
        if(blocked.test(Survey.tile(x,z))&&blocked.test(Survey.tile(x+64,z))&&blocked.test(Survey.tile(x,z+64)))return;
        var co=handed?lease:null;
        if(co!=null)co.capacity(new Cooperative.Capacity(t.purpose==1?2:1,1,rank>=3?1:0,rank>=3?1:0),m.turn,true);
        if((m.turn+t.id)%5!=0)return;
        last=m.turn;
        // Four shifts per day. Households feed their own workers before
        // selling a surplus. A small camp can farm but cannot staff every job.
        int labour=Math.min(12,t.residents)*(t.order>=65?2:1)/2;
        if(labour<3)return;
        shifts++;
        resetDay(m.turn);
        var s=m.stores(t);
        int hands=Math.min(5,Math.max(2,labour-2));
        int shift=(m.turn+t.id)/5;
        int food=(hands*(5+Math.min(14,t.soil))+Math.floorMod(shift*7,32))/32;
        if(rank>=5&&shift%2==0)food--;  // feed the garrison locally first
        if((t.purpose==1||t.project==Development.FARM)&&shift%2==1)food++;
        if(rank==4&&labour>=7&&shift%4==0)food++;
        // The market sells only this shift's actual surplus outside the
        // district. These are operating funds, never player copper. A fief
        // keeps its proceeds and remits grain via the normal tax wagon.
        food=Math.max(0,Math.min(food,32-foodToday));
        if(co!=null)food=Math.max(0,Math.min(food,48*(t.purpose==1?2:1)-co.baked));
        int sold=0;
        if(rank>=4&&labour>=7&&food>=2&&s.treasury<42&&s.grain>=t.provision()&&
           (t.project==Development.AUTO||t.project==Development.TRADE)&&
           Math.floorMod(shift,t.project==Development.TRADE?12:24)==1&&
           s.accept(4,1,"边市售出余粮 2 · "+t.name)==1){
            food-=2;foodToday+=2;sold=2;
        }
        if(co!=null){
            // The famine check reads public stock. Partition this same batch:
            // do not confiscate existing private loaves or create a new depot.
            if(t.lord!=0&&t.surveyed&&s.grain<SURVIVAL_GRAIN&&food>0){
                int reserve=s.accept(1,Math.min(food,SURVIVAL_GRAIN-s.grain),"边镇公粮底线 "+t.name);
                food-=reserve;harvest+=reserve;foodToday+=reserve;co.baked+=reserve;
            }
            // Feed the real local bakery before shipping surplus. These
            // loaves are not also deposited in the Crown or sold as exports.
            int local=Math.min(food,Math.max(0,2*t.residents-co.bread));
            co.bread+=local;co.produced+=local;co.baked+=local+sold;
            food-=local;foodToday+=local;harvest+=local;
        }
        if(food>0){
            int n=s.accept(1,Math.min(8,food),"边镇余粮 "+t.name);
            harvest+=n;foodToday+=n;
            if(co!=null)co.baked+=n;
        }
        if(rank<3)return;
        if(co==null&&(m.turn+t.id)%DAY==0){
            int gain=Math.min(36-trees,Math.min(6,2+t.forest/3));
            trees+=gain;regrown+=gain;
        }
        int remaining=labour-hands;
        if(remaining<=0)return;
        int loggers=Math.min(3,(remaining+((m.turn+t.id)/5%2))/2);
        int miners=Math.min(3,remaining-loggers);
        int timber=co==null?trees:Math.min(co.timber,Math.max(0,co.forestRights*12-co.logged));
        int rock=co==null?ore:Math.min(co.ore,Math.max(0,co.mineRights*12-co.mined));
        timber=Math.min(timber,12-woodToday);rock=Math.min(rock,12-stoneToday);
        if(loggers>0&&timber>0){
            int n=s.accept(2,Math.min(timber,(loggers*(6+Math.min(12,t.forest))+
                (t.purpose==2?10:0)+Math.floorMod(shift*11,32))/32),"边镇采木 "+t.name);
            if(co==null){trees-=n;cut+=n;}else{co.timber-=n;co.cut+=n;co.logged+=n;}
            woodToday+=n;
        }
        if(miners>0&&rock>0){
            int n=s.accept(3,Math.min(rock,(miners*(4+Math.min(12,t.rock))+
                Math.floorMod(shift*13,36))/36),"边镇采石 "+t.name);
            if(co==null)ore-=n;else{co.ore-=n;co.extracted+=n;co.mined+=n;}
            stoneToday+=n;
        }
    }
}
