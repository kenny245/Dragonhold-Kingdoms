package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import realm.kingdoms.Outworks.*;

/** One visitable slice at a time. Only a paid plot can write, and only in
 * previously empty space above the authored foundation. Progress is the
 * original plan's cursor, never inferred from a neighbouring settlement. */
final class YardWorks {
    private final Frontier front;
    private final Site[] capitals=new Site[8];
    private final Map<Yard,Integer> checked=new IdentityHashMap<>();
    private int next;
    YardWorks(Frontier f){
        front=f;
        for(var s:f.watch.chart.sites)if(s.districts()&&s.type()==0){
            capitals[s.house()]=s;
            var model=CityPlan.of(s);
            for(int n=1;n<=model.additions.size();n++){
                var tasks=model.additions.get(n-1);
                if(tasks.isEmpty())continue;
                String role=n==1?"industry":"service";
                var marker=model.points.stream().filter(p->p.kind().equals("extension")&&p.profile().equals(role))
                    .findFirst().orElseThrow().feet(s);
                register(s,n,marker,tasks);
            }
        }
    }
    private void register(Site site,int number,BlockPos at,List<CityPlan.Addition> tasks){
        long signature=site.key()*31L+site.variant();
        for(var item:tasks){
            signature=signature*31+item.at().asLong();
            signature=signature*31+item.state().toString().hashCode();
        }
        var book=front.sim.outworks;
        var y=book.get(site.house(),number);
        if(y==null){
            y=new Yard();y.house=site.house();y.number=number;
            y.x=at.getX();y.y=at.getY();y.z=at.getZ();y.total=tasks.size();y.signature=signature;
            book.plans.add(y);front.changed();
        }else if(!y.open()){
            if(y.signature!=signature||y.total!=tasks.size()||!at.equals(new BlockPos(y.x,y.y,y.z)))hold(y,Hold.PLAN,at);
            else if(y.hold==Hold.PLAN)hold(y,Hold.CLEAR,at);
        }
        if((front.watch.book.visited()&(1L<<site.key()))!=0&&book.visit(site.house(),front.sim.turn))front.changed();
    }

    void step(long stamp){
        var plans=front.sim.outworks.plans;
        for(int i=0;i<plans.size();i++){
            int j=(next+i)%plans.size();
            var y=plans.get(j);
            if(front.sim.held(y.house*3)||!y.ready(front.sim.turn)||y.hold==Hold.PLAN||y.hold!=Hold.CLEAR&&stamp%20!=0)continue;
            var site=capitals[y.house];
            var at=new BlockPos(y.x,y.y,y.z);
            if(site==null||!front.near(at,53)||!Watch.loaded(front.world,at,2))continue;
            next=j+1;
            var response=front.watch.court.response;
            if(response.unsafe(at)||response.sealed(site.key())||Watch.nearDragon(front.world,at,38))
                hold(y,Hold.ALARM,at);
            else build(site,y);
            return;
        }
    }

    private void hold(Yard y,Hold reason,BlockPos at){
        if(reason!=Hold.CLEAR)checked.remove(y);
        if(y.hold==reason&&y.blockedX==at.getX()&&y.blockedY==at.getY()&&y.blockedZ==at.getZ())return;
        y.hold=reason;
        y.blockedX=at.getX();y.blockedY=at.getY();y.blockedZ=at.getZ();
        front.changed();
    }

    private void build(Site site,Yard y){
        var world=front.world;
        var plan=CityPlan.of(site);
        var tasks=plan.additions.get(y.number-1);
        int inspected=checked.getOrDefault(y,y.cursor);
        boolean survey=inspected<y.total;
        int start=survey?inspected:y.cursor;
        int end=Math.min(y.total,start+(survey?96:24));
        long until=System.nanoTime()+1500000;
        for(int i=start;i<end;i++){
            var item=tasks.get(i);
            var p=item.at();
            var at=site.at(p.getX(),p.getY(),p.getZ());
            if(!Watch.loaded(world,at,1))return;
            var claim=front.ledger.claims;
            if(claim.uncertain(at)){hold(y,Hold.UNREADABLE,at);return;}
            if(at.getY()==y.y){
                var base=at.below();
                var col=plan.column(p.getX(),p.getZ());
                boolean ground=false;
                if(col!=null)for(int k=0;k<col.heights.length;k++)if(col.heights[k]==p.getY()-1)
                    ground=world.getBlockState(base).is(plan.palette[col.states[k]].getBlock());
                if(!ground||claim.at(world,base)){hold(y,Hold.LAND,base);return;}
            }
            // Check the space below a beam as well. A player's chest there
            // must stop the job even when no wall would replace the chest.
            var occupied=claim.obstruction(world,at,Math.min(y.y,at.getY()),at.getY());
            if(occupied!=null){hold(y,Hold.OCCUPIED,occupied);return;}
            var before=world.getBlockState(at);
            if(before.hasBlockEntity()||!before.isAir()&&!before.is(Blocks.SNOW)&&before!=item.state()){
                hold(y,Hold.OCCUPIED,at);return;
            }
            if(survey)checked.put(y,i+1);
            else{
                if(!world.getEntities(null,new AABB(at)).isEmpty()){
                    hold(y,Hold.PEOPLE,at);return;
                }
                if(before!=item.state()&&!world.setBlock(at,item.state(),Masonry.FLAGS)){
                    hold(y,Hold.OCCUPIED,at);return;
                }
                y.cursor++;
                front.ledger.setDirty();
            }
            if(System.nanoTime()>=until)break;
        }
        if(y.hold!=Hold.CLEAR&&checked.getOrDefault(y,0)==y.total)hold(y,Hold.CLEAR,BlockPos.ZERO);
        if(y.cursor==y.total){
            checked.remove(y);
            y.done=front.sim.turn;
            String news=site.label()+(y.number==1?"外缘工场完工，市场增设工坊货架。":"驿站完工，旅馆可兑换钱币和问路。");
            front.sim.expanded(y.house,y.number-1);
            front.announce(news);
            front.changed();
        }
    }
}
