package realm.kingdoms.client;

import java.io.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import realm.kingdoms.Site;
import realm.kingdoms.ShopGuide;
import realm.kingdoms.StreetGuide;
import realm.kingdoms.StreetGuide.Stop;

/** A bounded, local walking map. Read only while the district sheet or a
 * bearing is in use. Points and vertices use the same Site transform. */
final class StreetMap {
    final Site site;
    final GateSurvey exits;
    final List<Stop> stops;
    final String texture;
    final BlockPos inlet,basin;
    boolean waterway(){return inlet!=null&&basin!=null;}
    private BlockPos dock(String role){
        for(var p:stops)if(p.kind().equals("dock")&&p.profile().equals(role))return p.block();
        return null;
    }
    private final BlockPos[] feet;
    private final int[][] links;

    static StreetMap open(Site site){
        String name=site.house()+"-"+site.type()+"-"+(site.districts()?(char)('A'+site.variant()-1):'L');
        List<Stop> stops=StreetGuide.stops(site);
        try(var raw=Site.class.getResourceAsStream("streets/"+name+".dkr")){
            if(raw==null)throw new IOException("No walking map");
            return new StreetMap(site,stops,name,new DataInputStream(new BufferedInputStream(raw)));
        }catch(IOException bad){
            com.mojang.logging.LogUtils.getLogger().warn("District map unavailable for {}",name,bad);
            return null;
        }
    }

    StreetMap(Site site,List<Stop> stops,String name,DataInputStream in)throws IOException{
        this.site=site;exits=new GateSurvey(site);
        this.stops=stops;
        inlet=dock("inlet");
        basin=dock("basin");
        texture="streets/"+name.toLowerCase(Locale.ROOT);
        if(in.readInt()!=0x444b5231||in.readUnsignedByte()!=site.house()||
           in.readUnsignedByte()!=site.type()||in.readUnsignedByte()!=(site.districts()?site.variant():0))
            throw new IOException("District mismatch");
        int n=in.readUnsignedShort(),edges=in.readUnsignedShort();
        if(n<1||n>16384||edges>32768)throw new IOException("Invalid street count");
        feet=new BlockPos[n];
        links=new int[n][4];
        for(int i=0;i<n;i++){
            int x=in.readShort(),y=in.readShort(),z=in.readShort();
            if(Math.abs(x)>StreetGuide.radius(site)||Math.abs(z)>StreetGuide.radius(site)||y< -32||y>121)
                throw new IOException("Outside district");
            feet[i]=site.at(x,y,z);
            Arrays.fill(links[i],-1);
        }
        for(int i=0;i<edges;i++){
            int a=in.readUnsignedShort(),b=in.readUnsignedShort();
            if(a>=b||b>=n||Math.abs(feet[a].getX()-feet[b].getX())+Math.abs(feet[a].getZ()-feet[b].getZ())!=1||
               Math.abs(feet[a].getY()-feet[b].getY())>1)throw new IOException("Invalid crossing");
            connect(a,b);
            connect(b,a);
        }
        if(in.read()!=-1||stops.isEmpty()||!stops.get(0).entrance())throw new IOException("Missing district gate");
        for(var s:stops)if(vertex(s.feet())<0)throw new IOException("Missing public stop "+s.id());
    }
    private void connect(int a,int b)throws IOException{
        for(int i=0;i<4;i++)if(links[a][i]<0){links[a][i]=b;return;}
        throw new IOException("Too many directions");
    }
    private int vertex(BlockPos p){
        for(int i=0;i<feet.length;i++)if(feet[i].equals(p))return i;
        return -1;
    }
    static boolean nearby(Site s,BlockPos p){
        int r=StreetGuide.radius(s)+8;
        return Math.abs((long)p.getX()-s.x())<=r&&Math.abs((long)p.getZ()-s.z())<=r;
    }
    private static double gap(BlockPos a,BlockPos b){
        double x=(double)a.getX()-b.getX(),y=(double)a.getY()-b.getY(),z=(double)a.getZ()-b.getZ();
        return x*x+4*y*y+z*z;
    }
    Stop gate(BlockPos player){
        Stop gate=stops.get(0);
        for(var s:stops)if(s.entrance()&&gap(s.feet(),player)<gap(gate.feet(),player))gate=s;
        return gate;
    }
    Stop bestLandGate(BlockPos player,Stop fallback){
        Stop best=fallback;
        for(var gate:stops)if(gate.entrance()){
            int order=rank(gate)-rank(best);
            if(order<0||order==0&&!best.equals(fallback)&&gap(gate.feet(),player)<gap(best.feet(),player))best=gate;
        }
        return best;
    }
    private int rank(Stop gate){
        var e=exits.get(gate);
        return switch(e.front()){
            case DRY_CONFIRMED->0;
            case WATER_FRONT->e.dry()?1:3;
            case UNCONFIRMED->2;
            case BLOCKED->4;
        };
    }
    private int closest(BlockPos p){
        double best=Double.MAX_VALUE;
        int chosen=0;
        for(int i=0;i<feet.length;i++){
            double d=gap(p,feet[i]);
            if(d<best){best=d;chosen=i;}
        }
        return chosen;
    }
    // One walk from the player's nearest vertex, not one search per shop.
    int nearestCounter(BlockPos p,ShopGuide guide){return nearestCounter(p,guide,null);}
    int nearestCounter(BlockPos p,ShopGuide guide,ShopGuide.Category category){
        int[] distance=new int[feet.length],queue=new int[feet.length];
        Arrays.fill(distance,-1);
        queue[0]=closest(p);distance[queue[0]]=0;
        for(int a=0,n=1;a<n;a++){
            int at=queue[a];
            for(int b:links[at])if(b>=0&&distance[b]<0){
                distance[b]=distance[at]+1;queue[n++]=b;
            }
        }
        int chosen=-1,score=Integer.MAX_VALUE;
        for(int i=0;i<stops.size();i++){
            var stop=stops.get(i);
            if(!stop.counter())continue;
            int steps=distance[vertex(stop.feet())];
            if(steps<0)continue;
            var shop=guide==null||guide.site()!=site.key()?null:guide.at(stop.block());
            if(category!=null&&(shop==null||!shop.available()||!shop.stock().offers(category)))continue;
            int tier=shop==null||shop.state()==ShopGuide.State.UNKNOWN?2:!shop.available()?4:
                switch(shop.stock().state()){case IN_STOCK->0;case UNCONFIRMED->1;case OUT_OF_STOCK->3;};
            int value=steps+tier*feet.length;
            if(value<score){chosen=i;score=value;}
        }
        return chosen;
    }
    record Trace(List<BlockPos> corners,BlockPos aim,int steps,boolean approach){}
    final class Route {
        final Stop stop;
        private final int[] next=new int[feet.length],cost=new int[feet.length];
        private final int gate;
        private BlockPos last;
        private Trace trace;
        final BlockPos destination;
        Route(Stop stop){this(stop,stop.feet());}
        Route(Stop stop,BlockPos destination){
            this.stop=stop;this.destination=destination;
            gate=vertex(stops.get(0).feet());
            // One reverse breadth-first pass per selection. Walking a block
            // only changes the nearest street, never redoes the path search.
            Arrays.fill(next,-1);
            int end=closest(destination);
            next[end]=end;
            int[] queue=new int[feet.length];
            queue[0]=end;
            for(int i=0,count=1;i<count;i++){
                int a=queue[i];
                for(int b:links[a]){
                    if(b<0)break;
                    if(next[b]>=0)continue;
                    cost[b]=cost[a]+1;
                    next[b]=a;
                    queue[count++]=b;
                }
            }
        }
        Trace from(BlockPos player){
            if(player.equals(last))return trace;
            last=player;
            int start=gate;
            double best=Double.MAX_VALUE;
            if(nearby(site,player))for(int i=0;i<feet.length;i++){
                if(next[i]<0)continue;
                double d=gap(player,feet[i]);
                if(d<best||d==best&&cost[i]<cost[start]){
                    start=i;best=d;
                    if(d==0)break;
                }
            }
            boolean approach=best>9;
            if(next[start]<0)return trace=new Trace(List.of(stop.feet()),stop.feet(),0,true);
            var corners=new ArrayList<BlockPos>();
            corners.add(feet[start]);
            int dx=0,dz=0,end=start;
            for(int a=start;next[a]!=a;a=next[a]){
                int b=next[a],x=feet[b].getX()-feet[a].getX(),z=feet[b].getZ()-feet[a].getZ();
                if(a!=start&&(dx!=x||dz!=z))corners.add(feet[a]);
                dx=x;dz=z;end=b;
            }
            if(start!=end)corners.add(feet[end]);
            if(!feet[end].equals(destination))corners.add(destination);
            var aim=corners.get(0);
            if(!approach)for(int i=1;i<corners.size();i++){
                aim=corners.get(i);
                if(gap(player,aim)>2)break;
            }
            return trace=new Trace(List.copyOf(corners),aim,cost[start],approach);
        }
    }
}
