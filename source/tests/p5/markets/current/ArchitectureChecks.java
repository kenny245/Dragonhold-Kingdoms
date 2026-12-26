package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import static realm.kingdoms.ForgeCheck.ok;

/** Exercises the compiled plans and actual block registry for the starting realm. */
final class ArchitectureChecks {
    private static BlockState planned(CityPlan plan,BlockPos at){
        var col=plan.column(at.getX(),at.getZ());
        if(col!=null)for(int i=0;i<col.heights.length;i++)
            if(col.heights[i]==at.getY())return plan.palette[col.states[i]];
        return Blocks.AIR.defaultBlockState();
    }
    private static void population(Site site,CityPlan plan){
        var sim=new Expanse();
        var levels=new int[3];
        for(int tier=0;tier<3;tier++){
            sim.founding=new Expanse.Founding(site.house(),0,0,0,tier,1);
            for(var shop:plan.shops)
                ok(plan.arrived(site,plan.trader(shop),sim),"essential merchants arrive in every tier");
            for(int i=0;i<plan.homes.size();i++)if(plan.arrived(site,i,sim))levels[tier]++;
        }
        ok(levels[0]<levels[1]&&levels[1]<levels[2]&&levels[2]==plan.homes.size(),"distinct founder counts");
        sim.founding.population=0;
        sim.turn=2*Expanse.DAY;
        int wave=0;
        for(int i=0;i<plan.homes.size();i++)if(plan.arrived(site,i,sim))wave++;
        ok(wave==levels[1],"second seasonal wave");
        sim.turn=4*Expanse.DAY;
        for(int i=0;i<plan.homes.size();i++)ok(plan.arrived(site,i,sim),"all lots unlocked");
        sim.turn=0;sim.founding=null;
        for(int i=0;i<plan.homes.size();i++)ok(plan.arrived(site,i,sim),"legacy census");
    }
    static void verify(Site.Atlas chart)throws Exception{
        var index=Site.Atlas.class.getDeclaredField("byChunk");index.setAccessible(true);
        var saved=chart.sites;var old=index.get(chart);
        try{
            var original=new Site(1,0,0,76,0,1,1,true);
            var other=new Site(2,0,5040,76,0,0,1,true);
            chart.sites=List.of(original,other);
            chart.style(1,7);
            ok(chart.atChunk(0,0)==chart.sites.get(0)&&chart.atChunk(0,0).style()==7&&
                    chart.atChunk(315,0)==other&&original.style()==0,"world-local immutable style snapshot");
        }finally{chart.sites=saved;index.set(chart,old);}

        for(int h=1;h<=7;h++)for(int type=0;type<=2;type++){
            var source=new Site(h,type,160,72,160,h%4,type==0?1:2,true);
            var original=CityPlan.of(source);
            if(type==0)population(source,original);
            var snapshot=original.palette.clone();
            for(int style=1;style<=7;style++)if(style!=h){
                var styled=source.styled(style);
                var changed=Blueprint.forSite(styled);
                var plan=CityPlan.of(styled);
                ok(changed.city==plan&&changed!=Blueprint.forSite(source)&&plan!=original,"distinct palette cache");
                ok(plan.homes.equals(original.homes)&&plan.posts.equals(original.posts)&&plan.points.equals(original.points)
                        &&styled.waypoint().equals(source.waypoint()),"style cannot move households, guards or gates");
                int count=0;
                for(int i=0;i<plan.palette.length;i++){
                    var a=original.palette[i];var b=plan.palette[i];
                    if(a==b)continue;
                    count++;
                    ok(!a.hasBlockEntity()&&!b.hasBlockEntity()&&a.getFluidState()==b.getFluidState()&&
                        a.getLightEmission()==b.getLightEmission(),"safe replacement "+a+" / "+b);
                }
                ok(count>0&&Arrays.equals(original.palette,snapshot),"changed materials without touching old plans");
                for(var batch:plan.upgrades)for(var cell:batch.changes())
                    ok(planned(plan,cell.at())==cell.before()&&cell.before()!=cell.after(),"paid improvement matches styled building");
            }
        }
        var town=new Expanse.Town(0,true);
        var standard=Charter.plan(town);
        for(int i=1;i<=7;i++){
            town.style=i;
            var c=Charter.plan(town);
            ok(c!=standard&&c.homes.equals(standard.homes)&&c.posts.equals(standard.posts)&&
                c.shops.size()==4&&c.crops.size()==18&&c.logs.size()==4&&c.quarry.size()==4,"owned charter duties");
            for(int n=1;n<=6;n++)
                ok(c.phases.get(n).size()==standard.phases.get(n).size(),"identical progress units "+n);
            ok(c.phases.get(6).stream().anyMatch(t->!standard.phases.get(6).contains(t)),"new frontier materials");
        }
        town.style=0;
        ok(Charter.plan(town)==standard,"original unstyled charter");
        System.out.println("CHECK material swaps, cache isolation, paid upgrades and staged household arrivals");
    }
}
