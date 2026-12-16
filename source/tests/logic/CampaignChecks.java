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
        System.out.println("index,seed,turns,towns,fought,taken,abandoned,recovered,withdrawn,max_blocks,max_watches,departures_over_1470");
        for(int index=0;index<size;index++){
            var row=rows.get(index+1).split(",",10);
            long seed=Long.parseLong(row[1]);
            Survey geo=survey(seed,row[9]);
            var m=new Expanse();m.continent=true;m.permit(true);
            int maximum=0,longest=0,far=0;
            for(int i=1;i<=watches;i++){
                m.advance(geo,k->false,true);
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
            if(m.towns.size()!=32||m.towns.stream().anyMatch(t->t.builder==0&&t.occupier>0))
                throw new AssertionError("Town count or protected charter "+seed);
            System.out.printf("%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d,%d%n",index,seed,watches,m.towns.size(),
                m.fought,m.taken,m.deserted,m.recovered,m.withdrawn,maximum,longest,far);
        }
    }
}
