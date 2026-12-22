package realm.kingdoms;

import java.nio.file.*;
import java.util.*;
import com.google.gson.Gson;

/** Compare the same 100 recorded capital layouts. Resource observations
 * are synthetic and deliberately identical on either side of a range change. */
public final class CampaignChecks {
    private static final Gson JSON=new Gson();
    private static Survey survey(long seed,String capitals){
        var hubs=new ArrayList<Survey.Hub>();
        hubs.add(new Survey.Hub(0,0,-56,303,0));
        for(String entry:capitals.split(" ")){
            var values=entry.split("/");
            hubs.add(new Survey.Hub(hubs.size(),Integer.parseInt(values[0]),Integer.parseInt(values[1]),303,0));
        }
        if(hubs.size()!=8)throw new AssertionError("Missing real capital "+seed);
        var cells=new ArrayList<Survey.Cell>();
        var rng=new Random(seed^0x682d8454a0772b13L);
        var seen=new HashSet<Integer>();
        for(int n=0;n<96;n++)for(var center:hubs){
            double angle=rng.nextDouble()*Math.PI*2;
            int distance=600+rng.nextInt(1600);
            int x=Math.floorDiv(center.x()+(int)(distance*Math.cos(angle)),64)*64+32;
            int z=Math.floorDiv(center.z()+(int)(distance*Math.sin(angle)),64)*64+32;
            if(!seen.add(LandGrid.tile(x,z)))continue;
            cells.add(new Survey.Cell(x,z,70,rng.nextInt(10),3+rng.nextInt(10),
                3+rng.nextInt(10),3+rng.nextInt(10),rng.nextInt(5),rng.nextInt(10)));
        }
        var survey=new Survey(seed,cells,hubs);survey.roaming=true;
        return survey;
    }
    public static void main(String[] args)throws Exception{
        var rows=Files.readAllLines(Path.of(args[0]));
        int size=Integer.parseInt(args[1]),watches=Integer.parseInt(args[2]);
        System.out.println("index,seed,turns,towns,fought,taken,abandoned,recovered,withdrawn,max_blocks,max_watches,departures_over_1470,first1000,next4000,next5000,next5000b,last5000,last_campaign,longest_gap,last_capture,last_hostile,foreign_rebuilds,protected_rebuilds,renewed_after_500,peace_after_500,hostile_turns_after_500,npc_appeal_lines_after_500");
        for(int index=0;index<size;index++){
            var row=rows.get(index+1).split(",",10);
            long seed=Long.parseLong(row[1]);
            Survey geo=survey(seed,row[9]);
            var m=new Expanse();m.continent=true;m.permit(true);
            var supplies=new Provisioning(m,geo);
            // This CSV records the seven capitals only. Give each the same
            // synthetic, finite rural holding without moving survey landmarks.
            var holdings=new ArrayList<>(geo.hubs);
            for(var hub:geo.hubs)if(hub.house()>0)
                holdings.add(new Survey.Hub(hub.house(),hub.x()+(hub.x()<0?480:-480),hub.z(),39,1));
            Outfarm.appoint(m,new UUID(42,seed),holdings);
            int maximum=0,longest=0,far=0;
            int[] stages=new int[5];var revivals=new HashMap<Integer,Integer>();
            int last=0,gap=0,capture=0,hostile=0,foreign=0,protectedRebuilds=0;
            int renewed=0,peace=0,hostileTurns=0,npcSpam=0;
            var edges=new HashMap<Integer,Diplomacy.Relation>();
            for(int i=1;i<=watches;i++){
                int fought=m.fought,taken=m.taken,rebuilt=m.recovered;
                supplies.deliver(m);
                m.advance(geo,k->false,true);
                boolean hot=false;
                for(int b=2;b<=7;b++)for(int a=1;a<b;a++){
                    var r=m.relation(a,b);var old=edges.put(a*8+b,r);
                    if(i<=500)continue;
                    if(r==Diplomacy.Relation.HOSTILE){hot=true;if(old==Diplomacy.Relation.NORMAL)renewed++;}
                    if(old==Diplomacy.Relation.HOSTILE&&r==Diplomacy.Relation.TRUCE)peace++;
                }
                if(hot)hostileTurns++;
                for(var e:m.log)if(e.at==i&&i>500&&e.a>0&&(e.text.contains("镇民申诉")||e.text.contains("免去欠粮")))npcSpam++;
                if(m.fought>fought){
                    stages[i<=1000?0:i<=5000?1:i<=10000?2:i<=15000?3:4]+=m.fought-fought;
                    gap=Math.max(gap,i-last-1);last=i;
                }
                if(m.taken>taken)capture=i;
                for(int b=2;b<=7;b++)for(int a=1;a<b;a++)if(m.foes(a,b))hostile=i;
                if(m.recovered>rebuilt)for(var t:m.towns)if(revivals.getOrDefault(t.id,0)!=t.revival){
                    revivals.put(t.id,t.revival);
                    if(t.builder!=t.occupier){
                        foreign++;
                        var relation=m.relation(t.builder,t.occupier);
                        if(relation==Diplomacy.Relation.TRADE||relation==Diplomacy.Relation.TRUCE)protectedRebuilds++;
                    }
                }
                for(var b:m.wars)if(b.start==i){
                    var t=m.town(b.destination);
                    if(t.builder==0||t.occupier==0||b.attacker==0||b.defender==0)
                        throw new AssertionError("Orange territory "+seed);
                    int d=Survey.dist(b.x,b.z,t.x,t.z);
                    maximum=Math.max(maximum,d);longest=Math.max(longest,b.arrival-b.start);
                    if(d>1470)far++;
                }
                if(index<5&&(i%500==0||i==watches)){
                    var saved=JSON.toJson(m);m=JSON.fromJson(saved,Expanse.class);m.validate();
                    if(!JSON.toJson(m).equals(saved))throw new AssertionError("Changed on read "+seed+" at "+i);
                }
            }
            m.validate();
            if(m.towns.size()<32||m.towns.stream().anyMatch(t->t.builder==0&&t.occupier>0))
                throw new AssertionError("Town count or protected charter "+seed);
            System.out.printf("%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",index,seed,watches,m.towns.size(),
                m.fought,m.taken,m.deserted,m.recovered,m.withdrawn,maximum,longest,far,
                stages[0],stages[1],stages[2],stages[3],stages[4],last,Math.max(gap,watches-last),
                capture,hostile,foreign,protectedRebuilds,renewed,peace,hostileTurns,npcSpam);
        }
    }
}
