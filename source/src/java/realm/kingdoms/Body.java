package realm.kingdoms;

/** Game quantities in thousandths. The remainder is an outstanding debit,
 * not a bonus on the following tick. Only elapsed simulation time counts. */
final class Body {
    enum Effort { IDLE, WALK, WORK, SPRINT, REST, SLEEP, TALK }
    int energy=800, stamina=900, fatigue=120, pain, shock, stress, reward, lonely=200;
    int quarters, halves, ticks;
    long lastMeal, alarm, lastPraise;
    int intensity;
    boolean hungry, tired, sleepy, startled;
    private static int clamp(int n){return Math.min(1000,Math.max(0,n));}
    void wants(){
        if(energy<=350)hungry=true;
        if(energy>=600)hungry=false;
        if(stamina<=180)tired=true;
        if(stamina>=500)tired=false;
        if(fatigue>=780)sleepy=true;
        if(fatigue<=220)sleepy=false;
        if(shock>=600)startled=true;
        if(shock<300)startled=false;
    }
    int safety(int danger,int cover){
        return clamp((65*shock+25*stress+25*pain+100*(danger-cover))/100);
    }
    void hurt(float lost,float maximum){
        if(lost>0&&maximum>0)pain=clamp(pain+(int)(800*lost/maximum));
    }
    boolean meal(long serial){
        if(serial<=lastMeal)return false;
        lastMeal=serial;energy=clamp(energy+600);wants();return true;
    }
    void alert(long serial,int amount){
        if(serial<alarm)return;
        if(serial!=alarm){alarm=serial;intensity=0;}
        if(amount<=intensity)return;
        shock=clamp(shock+amount-intensity);intensity=amount;wants();
    }
    void pleased(long serial,int amount){
        if(serial<=lastPraise)return;
        lastPraise=serial;reward=clamp(reward+amount);
    }
    void advance(long elapsed,Effort doing,boolean safe){
        if(elapsed<=0)return;
        long steps=(elapsed+ticks)/20;
        ticks=(int)((elapsed+ticks)%20);
        // Every channel has reached a bound within this many constant steps.
        // A long absence never runs a simulation tick for each second away.
        for(long n=0;n<Math.min(steps,4500);n++)step(doing,safe);
    }
    private void step(Effort doing,boolean safe){
        boolean sleep=doing==Effort.SLEEP;
        boolean rest=doing==Effort.REST||sleep;
        int change=switch(doing){
            case WALK->-1;case WORK->-4;case SPRINT->-12;
            case REST->energy<200?4:8;case SLEEP->12;default->0;
        };
        stress=clamp(stress+(shock>=600?3:safe&&shock<250?-1:0));
        if(safe){shock=clamp(shock-10);pain=clamp(pain-(rest?4:2));}
        stamina=clamp(stamina+change);
        fatigue=clamp(fatigue+(sleep?-3:1));
        reward=clamp(reward-5);
        quarters+=sleep?1:doing==Effort.WORK?5:3;
        energy=clamp(energy-quarters/4);quarters=energy==0?0:quarters%4;
        if(doing==Effort.TALK){
            lonely=clamp(lonely-6);
            if(lonely==0)halves=0;
        }else if(!sleep){
            lonely=clamp(lonely+(++halves)/2);halves=lonely==1000?0:halves%2;
        }
        wants();
    }
}
