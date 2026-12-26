package realm.kingdoms;

import java.util.*;

/** Pure siting rules. One deterministic stream per permanent site. No chunk access. */
final class Geography {
    static final int VERSION=3, REACH=12000, MIN_CAPITAL_GAP=5000, MAX_SITES=31;
    // Relative to the player's reserved seat. Irregular distances preserve the old compass.
    private static final int[][] CENTRES={
        {0,0},{-5680,-4528},{0,-7200},{5632,-4480},{7024,1600},
        {3104,6496},{-3104,6496},{-7024,1600},{-1530,-640},{460,740},{2060,1730}};
    private static final int[] RIDGE_WIDTH={0,-32,32,-64,64};
    private static final int[] TURNS={0,3,0,0,1,1,2,3,3,2,1};
    private static final int[] PRIORITY={5,7,3,1,4,2,6,9,8,10};
    private static final int[][] RIM={{0,1},{-1,0},{0,-1},{1,0},{-1,-1},{1,-1},{1,1},{-1,1}};
    interface Ground {
        int height(int x,int z);
        default boolean water(int x,int z,int surface){return height(x,z)<surface;}
        default boolean freezes(int x,int z,int surface){return false;}
    }
    record Plot(int house,int type,int x,int y,int z,int turn,int variant){
        int key(){return 3*house+type;}
        int radius(){return radiusFor(house,type);}
    }
    static int radiusFor(int h,int type){return h==0?303:h>7?45:type==0?303:type==1?39:30;}
    record Option(Plot plot,int score,int relief,int wet){}
    record Review(int key,List<Option> best,int conflicts,int unsafe){}
    final List<Plot> sites=new ArrayList<>();
    final List<Review> decisions=new ArrayList<>();
    private final long seed;
    private final Ground ground;
    private final Plot home;
    private final int sea;
    int probes;
    private int sample(int x,int z){probes++;return ground.height(x,z);}
    static int distance(int ax,int az,int bx,int bz){
        return (int)Math.hypot((long)ax-bx,(long)az-bz);
    }
    static boolean overlap(Plot a,Plot b){
        int r=a.radius()+b.radius()+32;
        return Math.abs((long)a.x-b.x)<=r&&Math.abs((long)a.z-b.z)<=r;
    }

    Geography(long seed,Plot home,int sea,Ground ground){
        this.home=home;this.seed=seed;this.ground=ground;this.sea=sea;
        sites.add(home);
        for(int h:PRIORITY)choose(h,0,home);
        for(int h=1;h<=7;h++){
            var capital=centre(h);
            if(capital!=null){
                choose(h,1,capital);
                choose(h,2,capital);
            }
        }
        // Two waypoints on each leg of the grain route. The two wolf camps
        // are off the safe route on the western and eastern outer passes.
        waystop(8,1,9,3,1,3);
        waystop(9,1,9,3,2,3);
        waystop(9,2,9,7,1,3);
        waystop(8,2,9,7,2,3);
        waystop(10,1,1,7,1,2);
        waystop(10,2,4,5,1,2);
        sites.sort(Comparator.comparingInt(Plot::key));
    }

    private Plot centre(int h){
        for(var p:sites)if(p.house==h&&p.type==0)return p;
        return null;
    }

    private void waystop(int h,int type,int from,int to,int part,int parts){
        var a=centre(from);var b=centre(to);
        if(a==null||b==null)return;
        int x=a.x+(b.x-a.x)*part/parts,z=a.z+(b.z-a.z)*part/parts;
        var random=new Random(seed^0xf7620ceab61a44dfL*(3*h+type));
        Option best=null;
        for(int i=0;i<48;i++){
            double angle=i*2.39996323+random.nextDouble()*.4;
            int u=Math.floorDiv(x+(int)(i*18*Math.cos(angle)),16)*16+8;
            int v=Math.floorDiv(z+(int)(i*18*Math.sin(angle)),16)*16+8;
            if(sites.stream().anyMatch(p->distance(u,v,p.x,p.z)<(p.house<=7&&p.type==0?1600:680)))continue;
            var choice=rate(h,type,u,v,false);
            if(choice==null)continue;
            // Prefer dry, level ground close to the line. A water-side
            // warehouse and a hill camp have different siting priorities.
            int bonus=h==9&&type==1&&choice.wet>0?550:h==10&&type==2?choice.relief*14:0;
            int score=choice.score+bonus-i*30;
            if(best==null||score>best.score)best=new Option(choice.plot,score,choice.relief,choice.wet);
            if(i>=8)break;
        }
        if(best!=null)sites.add(best.plot);
    }

    // Until a realm is placed, leave room around its preferred centre.
    // The final search can give up a compass bearing, never a real neighbour's gap.
    private int nearestCapital(int h,int x,int z,boolean reserve){
        int nearest=distance(x,z,home.x,home.z);
        for(int other=1;other<=7;other++)if(other!=h){
            var built=centre(other);
            if(built!=null)nearest=Math.min(nearest,distance(x,z,built.x,built.z));
            else if(reserve)nearest=Math.min(nearest,distance(x,z,
                home.x+CENTRES[other][0],home.z+CENTRES[other][1]));
        }
        return nearest;
    }

    private void choose(int h,int type,Plot seat){
        int key=h*3+type;
        boolean city=type==0&&h<=7;
        var rng=new Random(seed^0xf7620ceab61a44dfL*key);
        int ax=seat.x+(type==0?CENTRES[h][0]:0),az=seat.z+(type==0?CENTRES[h][1]:0);
        int conflicts=0,unsafe=0;
        var pass=new ArrayList<Option>();
        // First try the regional centre, then a local ring, then a wider fallback.
        // The winner depends only on sampling in this site's canonical order.
        for(int i=0;i<(city?1024:h==9?96:48);i++){
            if(city&&(i==48||i==160||i>=384)&&!pass.isEmpty())break;
            double angle=(i*2.39996323+rng.nextDouble()*.36)+TURNS[h]*Math.PI*.5;
            int reach=type==1?610+rng.nextInt(420):type==2?995+rng.nextInt(401):
                h==9?(i==0?0:i<16?224:920):i==0?0:i<12?256+rng.nextInt(520):816+rng.nextInt(1728);
            // A sea around the traditional southern market can occupy the whole
            // preferred sector. Continue around the seat, not around the sea.
            boolean local=h==9&&i>=16;
            if(local)reach=618+rng.nextInt(560);
            if(city&&i>=48){
                local=true;
                // Only when the outer search is exhausted, try gaps on
                // the inner side of the ring. Accept the first safe site.
                reach=i<384?7600+rng.nextInt(2600):MIN_CAPITAL_GAP+rng.nextInt(10200-MIN_CAPITAL_GAP);
                if(i<160)angle=Math.atan2(az-home.z,ax-home.x)+(rng.nextDouble()-.5)*.86;
            }
            int x=Math.floorDiv((local?home.x:ax)+(int)(reach*Math.cos(angle)),16)*16+8;
            int z=Math.floorDiv((local?home.z:az)+(int)(reach*Math.sin(angle)),16)*16+8;
            int d=distance(x,z,home.x,home.z);
            if(d>REACH-400||city&&d>10200||h==9&&(d<600||d>1200))continue;
            var check=new Plot(h,type,x,0,z,0,0);
            int gap=city?nearestCapital(h,x,z,i<160):Integer.MAX_VALUE;
            if(gap<MIN_CAPITAL_GAP||sites.stream().anyMatch(p->overlap(check,p))){conflicts++;continue;}
            var candidate=rate(h,type,x,z,city);
            if(candidate==null){unsafe++;continue;}
            if(gap<6000)candidate=new Option(candidate.plot,candidate.score-(6000-gap)/3,candidate.relief,candidate.wet);
            pass.add(candidate);
            if(pass.size()<(city?8:3))continue;
            if(city&&(h==5||h==7&&i<19)&&pass.stream().noneMatch(v->v.plot.variant==1))continue;
            break;
        }
        pass.sort(Comparator.comparingInt(Option::score).reversed().thenComparingInt(o->o.plot.x).thenComparingInt(o->o.plot.z));
        if(!pass.isEmpty())sites.add(pass.get(0).plot);
        decisions.add(new Review(key,List.copyOf(pass.subList(0,Math.min(pass.size(),3))),conflicts,unsafe));
    }

    // Check the five lanes from the natural shore back to the inner dock.
    // The harbour supplies its own water up to 303, but not its own climate.
    boolean channel(int x,int z,int direction){
        int dx=RIM[direction][0],dz=RIM[direction][1];
        for(int a=308;a>=2;a--)for(int b=-2;b<=2;b++){
            int u=x+a*dx+b*dz,v=z+a*dz-b*dx;
            probes++;
            if(a>303&&!ground.water(u,v,sea-1))return false;
            if(ground.freezes(u,v,sea-1))return false;
        }
        return true;
    }

    // Check a 128-block frontage across the inhabited ledge. The upper
    // shelf must continue behind the break, including between the stairs.
    boolean cliff(int x,int z,int forward,int centre){
        int dx=RIM[forward][0],dz=RIM[forward][1];
        for(int offset:RIDGE_WIDTH){
            int u=x+offset*dz,v=z-offset*dx;
            int middle=sample(u-112*dx,v-112*dz);
            if(middle<centre+5||sample(u-160*dx,v-160*dz)<centre+10)return false;
            if(offset==0){
                int lower=sample(u-48*dx,v-48*dz);
                if(lower-centre<10&&middle-lower<12)return false;
            }
        }
        return true;
    }

    private Option rate(int h,int type,int x,int z,boolean city){
        int center=sample(x,z);
        if(center<sea-1||center>175)return null;
        int reach=city?204:h>=8&&type!=0?34:type==1?28:21;
        int count=city?8:4;
        int low=center,high=center,wet=0,total=center;
        int[] edge=new int[count];
        for(int k=0;k<count;k++){
            int y=sample(x+RIM[k][0]*reach,z+RIM[k][1]*reach);
            edge[k]=y;
            if(y<sea)wet++;
            low=Math.min(low,y);high=Math.max(high,y);
            total+=y;
        }
        int relief=high-low;
        if(h>=8&&type!=0&&(low<sea-9||relief>22||wet>1))return null;
        if(low<sea-30||high>195||wet>(h==5&&city?4:city?2:1)||relief>(city?88:33))return null;
        if(city&&h!=7&&relief>(h==3?40:56))return null;
        int forward=TURNS[h],drop=-1000;
        for(int k=0;k<4;k++){
            int rise=edge[(k+2)%4]-edge[k];
            if(rise>drop){drop=rise;forward=k;}
        }
        int y=Math.max(sea,Math.round((float)total/(count+1)));
        // Only a new continental survey issues the compact B districts.
        // Continent.open reuses the exact variant already stored by 1.3.x.
        int form=h>=1&&h<=7&&type!=0?2:1;
        if(city&&h==7){
            int face=edge[forward],rear=edge[(forward+2)%4];
            boolean backed=drop>=32&&rear-center>=11&&cliff(x,z,forward,center);
            form=backed?1:drop>=11?2:3;
            y=Math.max(sea,Math.min(center,Math.max(face,center-(form==1?18:form==2?13:5))));
        }else if(city&&h==5){
            // Exterior channel runs south. A water gate needs water both just
            // outside the docks and beyond the bank. Never infer it from the seed.
            form=2;
            for(int k=0;k<4;k++)if(edge[k]<=sea-2&&
                sample(x+RIM[k][0]*268,z+RIM[k][1]*268)<=sea-2&&
                sample(x+RIM[k][0]*308,z+RIM[k][1]*308)<=sea-2&&channel(x,z,k)){
                forward=k;form=1;y=sea;break;
            }
        }else if(city){
            form=relief>16?2:1;
            if(form==1)forward=TURNS[h];
        }
        int spread=0;
        for(int height:edge)spread+=Math.abs(height-y);
        if(city){
            // An isolated peak inside the 408-block ring can otherwise be missed.
            // Probe both the central square and its approach to each district.
            int maxCut=Math.abs(center-y);
            for(int k=0;k<8;k++){
                int r=k<4?112:48;
                int inside=sample(x+r*RIM[k][0],z+r*RIM[k][1]);
                int delta=inside-y;
                if(h==7&&RIM[k][0]*RIM[forward][0]+RIM[k][1]*RIM[forward][1]<0)
                    delta-=form==1?36:form==2?27:19;
                if(inside<sea-10&&h!=5)return null;
                maxCut=Math.max(maxCut,Math.abs(delta));
                spread+=Math.abs(delta);
            }
            if(maxCut>(h==3?22:h==7?54:34))return null;
            spread/=2;
        }
        int fit=!city?100:switch(h){
            case 7->form==1?100:form==2?67:38;
            case 5->form==1?100:15;
            case 2->Math.min(100,55+(center-sea)*2);
            case 3->Math.max(0,100-relief*3);
            default->Math.max(25,100-Math.abs(12-relief)*2);
        };
        int dry=100-wet*100/count;
        int access=Math.max(0,100-Math.abs(edge[forward]-y)*3);
        int earth=Math.max(0,100-spread*4/count);
        int view=Math.min(100,15+relief*2+wet*8);
        int score=30*fit+25*dry+20*access+15*earth+10*view;
        return new Option(new Plot(h,type,x,y,z,forward,form),score,relief,wet);
    }
}
