package realm.kingdoms;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;
import static realm.kingdoms.Expanse.*;

public final class DefenceCases {
    static Survey geo;
    record Result(int owner,int order,int homes,int lossA,int lossD){}
    static Result resolve(Expanse original,int index,int plan,int made,boolean surveyed,int kills){
        var m=OldBehaviour.copy(original);var b=m.wars.get(index);var t=m.town(b.destination);
        t.stage=plan;t.made=made;t.surveyed=surveyed;t.residents=6;t.frozen=surveyed;
        b.gone=kills;
        m.advance(geo,k->false,true);
        return new Result(t.occupier,t.order,t.residents,m.realms[b.attacker].loss,m.realms[b.defender].loss);
    }
    static int levy(int paid,int built){
        var m=new Expanse();m.turn=31;
        int attacker=1;
        while(attacker<8&&!Crown.foes(attacker,7))attacker++;
        if(attacker==8)throw new AssertionError("missing opponent");
        for(var r:m.realms){r.next=r.nextMission=2000;r.peace=r.id==attacker?0:2000;}
        m.realms[7].men=10;
        var t=new Town();t.id=1;t.builder=t.occupier=7;t.name="铁石林坡";t.x=1120;t.z=800;t.y=65;
        t.order=88;t.residents=6;t.stage=paid;t.made=built;t.frozen=t.surveyed=true;t.water=8;t.forest=9;
        m.towns.add(t);
        var map=new Survey(geo.seed,List.of(),List.of(new Survey.Hub(attacker,800,800,60,0)));
        m.advance(map,k->false,true);
        if(m.wars.size()!=1)throw new AssertionError("controlled muster");
        return m.wars.get(0).local;
    }
    static BufferedReader load(String path)throws IOException{
        return new BufferedReader(new InputStreamReader(new GZIPInputStream(new FileInputStream(path)),StandardCharsets.UTF_8));
    }
    public static void main(String[] args)throws Exception{
        geo=OldBehaviour.survey();
        int plan3=levy(3,2),plan6=levy(6,2),built6=levy(6,6);
        if(plan3!=plan6||built6<=plan3)throw new AssertionError("levy "+plan3+"/"+plan6+"/"+built6);
        System.out.println("Fix3 candidate levy planned3="+plan3+" planned6="+plan6+" built6="+built6);
        int total=0,diff=0,flips=0,changed=0;
        boolean witness=false;
        try(var cases=load(args[0])){
          for(String row;(row=cases.readLine())!=null;){
            var world=OldBehaviour.json.fromJson(row,Expanse.class);
            int tick=world.turn+1;
            for(int i=0;i<world.wars.size();i++){
                var b=world.wars.get(i);if(b.finish!=tick)continue;
                var low=resolve(world,i,3,2,true,b.gone);var high=resolve(world,i,6,2,true,b.gone);
                total++;
                if(!low.equals(high))diff++;
                if(low.owner==b.attacker&&high.owner==b.defender)flips++;
                if(!low.equals(high))throw new AssertionError("unbuilt benefit at "+tick+" #"+b.id);
                int previous=-1,morale=-1;
                for(int lost=0;lost<=b.force;lost++){
                    var check=resolve(world,i,6,2,true,lost);
                    int rank=check.owner<0?0:check.owner==b.defender?2:1;
                    if(rank<previous||check.order<morale)throw new AssertionError("defence monotonicity "+tick);
                    previous=rank;morale=check.order;changed++;
                }
                if(tick==86&&b.id==8){
                    var built=resolve(world,i,6,6,true,b.gone);
                    var distant=resolve(world,i,6,0,false,b.gone);
                    witness=b.force==14&&b.local==15&&low.owner==b.attacker&&low.order==42&&
                        high.order==42&&built.owner==b.defender&&built.order==88&&built.equals(distant);
                    System.out.println("Fix3 turn=86 id=8 "+world.town(b.destination).name+" troops="+b.force+"/"+b.local+
                        " planned3="+low.order+" planned6="+high.order+" built6="+built.order+" remote="+distant.order);
                }
            }
          }
        }
        if(!witness||total!=236||flips!=0||diff!=0)throw new AssertionError("unexpected paired audit");
        System.out.println("Fix3 candidate decisions="+total+" different outcomes="+diff+" capture-to-hold="+flips+" monotonic="+changed);
        int paired=0,fiefs=0;
        try(var cases=load(args[1])){
          for(String row;(row=cases.readLine())!=null;){
            var autonomous=OldBehaviour.json.fromJson(row,Expanse.class);
            int tick=autonomous.turn+1;
            for(int i=0;i<autonomous.wars.size();i++){
                var b=autonomous.wars.get(i);if(b.finish!=tick)continue;
                var low=resolve(autonomous,i,3,2,true,b.gone);var high=resolve(autonomous,i,6,2,true,b.gone);
                if(!low.equals(high))throw new AssertionError("unbuilt benefit under local rule at "+tick);
                if(autonomous.town(b.destination).lord!=0)fiefs++;
                paired++;
            }
          }
        }
        if(fiefs==0)throw new AssertionError("never attacked a fief");
        System.out.println("P3 autonomous siege pairs="+paired+" fiefs="+fiefs+" differences=0");
        var current=OldBehaviour.create(geo,0);
        Outfarm.appoint(current,new UUID(7,42),geo.hubs);
        int actual=0;
        for(int tick=1;tick<=2000;tick++){
            for(int i=0;i<current.wars.size();i++){
                var b=current.wars.get(i);if(b.finish!=tick)continue;
                if(!resolve(current,i,3,2,true,b.gone).equals(resolve(current,i,6,2,true,b.gone)))
                    throw new AssertionError("unbuilt benefit under real supply at "+tick);
                actual++;
            }
            current.advance(geo,k->false,true);
        }
        if(actual==0)throw new AssertionError("no campaigns with staffed villages");
        System.out.println("P5 independently funded campaign pairs="+actual+" differences=0");
    }
}
