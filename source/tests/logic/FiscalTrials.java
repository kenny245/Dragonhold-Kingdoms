package realm.kingdoms;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.IntPredicate;
import static realm.kingdoms.Expanse.*;

/** Independent worlds using the same strategic ticks as Frontier. Never
 * simulate chunk work or credit assumed income from player buildings. */
public final class FiscalTrials {
    private static final String[] CASE={"normal","poor","rich","war","disaster","away"};
    private static final int[] END={3000,4500,6000,7500,8500,10000};
    static int kind(int index){int k=0;while(index>=END[k])k++;return k;}
    static Survey land(Survey base,long seed,int type){
        int bias=type==1?-5:type==2?5:0;
        if(bias==0)return new Survey(seed,base.cells,base.hubs);
        var cells=new ArrayList<Survey.Cell>();
        for(var c:base.cells)cells.add(new Survey.Cell(c.x(),c.z(),c.y(),c.slope(),
            grade(c.soil()+bias),grade(c.forest()+bias),grade(c.rock()+bias),c.water(),c.biome()));
        return new Survey(seed,cells,base.hubs);
    }
    static int grade(int n){return Math.max(1,Math.min(15,n));}
    static void require(boolean ok,int seed,int watch,String why){
        if(!ok)throw new AssertionError("seed="+seed+" turn="+watch+" "+why);
    }
    static String run(Survey base,int index,int watches){
        long seed=base.seed+index*41471L;
        int type=kind(index);
        var geo=land(base,seed,type);
        var sim=new Expanse();
        sim.permit(true);
        var actor=new UUID(17,seed);
        var s=sim.steward;
        if(type==5){
            s.configure(actor,true,0,1,3,31,48);
            for(int i=0;i<200;i++)s.tick(actor,true,false);
        }
        var supplies=new Provisioning(sim,geo,type==1?1:type==2?6:3);
        for(var r:sim.realms)if(type==1){
            r.wood=Math.max(45,r.wood-16);r.stone=Math.max(24,r.stone-12);
            if(r.outfarm.commissioned()){
                r.outfarm.stone=r.outfarm.initialStone/=3;r.outfarm.trees=r.outfarm.initialTrees/=2;
            }
        }
        int peak=0,estates=0,crisis=0,tight=0,bankrupt=0,deficit=0,observations=0,abundant=0;
        int longest=0,above=0,first=0,returnTurn=0,restocked=0,afterMine=-1,halfWars=0,broke=0;
        int[] dry=new int[8];
        IntPredicate open=k->false,closed=k->true;
        for(int i=1;i<=watches;i++){
            boolean outage=type==4&&i>=161&&i<=220;
            if(!outage)supplies.deliver(sim);
            if(type==4&&i==161){
                for(var r:sim.realms)r.issue(Math.max(0,r.grain-10),0,0,"灾损");
                for(var t:sim.towns)if(!t.fallen())t.blight=7;
            }
            if(type==3&&i%20==1){
                int h=1+Math.floorMod(index+i/20,7);
                if(!sim.diplomacy.declared(h))sim.diplomacy.declare(sim,sim.diplomacy.preview(sim,h));
                for(var r:sim.realms)if(r.id>0&&!sim.dead(r.id))r.peace=0;
            }
            sim.advance(geo,outage?closed:open,true);
            if(type==5&&i%DAY==1){
                boolean ok=s.fund(sim,Stewardship.Task.CROFT,true,12,5,s.lastId+1,10,10);
                if(ok){s.completed++;require(s.used<=s.budget,index,i,"delegated overspend");}
            }
            int held=0;
            for(var r:sim.realms){
                require(r.grain>=0&&r.wood>=0&&r.stone>=0&&r.treasury>=0,index,i,"debt");
                if(sim.dead(r.id))continue;
                observations++;
                if(r.id>0&&r.treasury==0)broke++;
                if(r.grain<6){bankrupt++;longest=Math.max(longest,++dry[r.id]);}else dry[r.id]=0;
                if(r.fiscal.state==Fiscal.State.CRISIS)crisis++;
                if(r.fiscal.state==Fiscal.State.TIGHT)tight++;
                if(r.fiscal.state==Fiscal.State.PROSPEROUS)abundant++;
                if(r.fiscal.net(1)<0||r.fiscal.net(2)<0||r.fiscal.net(3)<0)deficit++;
            }
            for(var t:sim.towns){
                if(t.lord!=0)held++;
                if(t.work.ore==0&&afterMine<0)afterMine=sim.towns.size();
            }
            if(type==4&&i>220&&restocked==0){
                boolean ok=true;
                for(var r:sim.realms)if(!sim.dead(r.id)&&r.grain<12)ok=false;
                if(ok)restocked=i;
            }
            peak=Math.max(held,peak);estates=held;
            if(i==watches/2)halfWars=sim.fought;
            if(i==220)above=sim.realms[0].launches;
            if(i>220&&returnTurn==0&&sim.realms[0].launches>above)returnTurn=i;
            if(first==0&&sim.towns.size()>32)first=i;
        }
        sim.validate();
        int used=0,worked=0,empty=0,castles=0,active=0;
        for(var t:sim.towns){
            if(!t.fallen()&&t.stage>0)active++;
            if(!t.fallen()&&t.stage==6)castles++;
            if(t.work.shifts>0)worked++;
            if(t.work.ore==0)empty++;
            used+=240-t.work.ore;
        }
        int fifth=0;
        for(var r:sim.realms)if(r.launches>4)fifth++;
        int emptyAtEnd=0;
        for(var r:sim.realms)if(r.id>0&&r.treasury==0)emptyAtEnd++;
        var home=sim.realms[0];
        return index+","+CASE[type]+","+sim.towns.size()+","+active+","+home.launches+","+sim.count(0)+","+
           peak+","+estates+","+sim.fought+","+sim.deserted+","+sim.recovered+","+crisis+","+tight+","+
           abundant+","+deficit+","+bankrupt+","+longest+","+observations+","+s.completed+","+first+","+
           returnTurn+","+fifth+","+used+","+empty+","+worked+","+castles+","+home.grain+","+home.wood+","+home.stone+
           ","+restocked+","+(afterMine<0?-1:sim.towns.size()-afterMine)+
           ","+(sim.fought-halfWars)+","+broke+","+home.treasury+","+emptyAtEnd;
    }
    public static void main(String[] args)throws Exception{
        int count=Integer.parseInt(args[0]),watches=Integer.parseInt(args[1]),threads=Integer.parseInt(args[2]);
        var base=OldBehaviour.survey();
        var pool=Executors.newFixedThreadPool(threads);
        System.out.println("seed,kind,towns,active,player,home,peak,estates,wars,desertions,restored,crisis,tight,prosperous,deficit,dry,longest,observed,works,expanded,resumed,fifth,ore,exhausted,worked,castles,food,wood,stone,restocked,afterMine,lateWars,emptyFunds,operating,emptyAtEnd");
        try{
            var list=new ArrayList<Future<String>>();
            for(int j=0;j<count;j++){
                int index=j*10000/count;
                list.add(pool.submit(()->run(base,index,watches)));
            }
            for(var row:list)System.out.println(row.get());
        }finally{pool.shutdownNow();}
    }
}
