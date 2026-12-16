package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import static realm.kingdoms.ForgeCheck.say;

/** Seed 42. Inspect the same columns as the saved field, port and high pass
 * from the graphical inspection, then actually tick the water beside the crop. */
final class SurfaceChecks {
    /** A lake from an adjacent chunk once stripped a workshop floor.
     * A gate visit or walking the street did not reveal the fire underneath. */
    static void workshop(WorldChecks x,String phase){
        x.verify(x.w.getSeed()==42,"forest regression seed");
        var hearth=new BlockPos(5469,64,-511);
        var site=x.watch.chart.atChunk(hearth.getX()>>4,hearth.getZ()>>4);
        x.verify(site.districts()&&site.house()==4&&site.type()==0,"forest workshop");
        if(phase.endsWith("North")||phase.endsWith("South")){
            boolean north=phase.endsWith("North");
            int cx=hearth.getX()>>4,cz=hearth.getZ()>>4;
            int first=cz+(north?-2:1),other=north?cz:cz-1;
            x.w.getChunk(cx,first);
            x.finishDecoration();
            x.verify(x.w.getChunkSource().getChunkNow(cx,other)==null,"other side not yet visited");
            say("BLD-01 "+phase+" first="+first+" other="+other+" still unloaded");
            return;
        }
        CityChecks.load(x,hearth,2);
        var plan=Blueprint.forSite(site);
        int checked=0,changed=0,lava=0,fire=0;
        for(int a=-15;a<=15;a++)for(int b=12;b<=41;b++){
            var col=plan.column(a,b);
            var origin=site.at(a,0,b);
            if(col!=null)for(int n=0;n<col.heights.length;n++){
                var want=plan.palette[col.states[n]];
                if(!want.is(net.minecraft.tags.BlockTags.LOGS)&&!want.is(net.minecraft.tags.BlockTags.PLANKS)&&
                        !want.is(Blocks.HONEYCOMB_BLOCK)&&!want.is(Blocks.ORANGE_STAINED_GLASS))continue;
                checked++;
                if(!x.w.getBlockState(origin.above(col.heights[n])).is(want.getBlock()))changed++;
            }
            for(int y=-3;y<=28;y++){
                var state=x.w.getBlockState(origin.above(y));
                if(state.is(Blocks.LAVA))lava++;
                if(state.is(Blocks.FIRE))fire++;
            }
        }
        say("BLD-01 forest workshop timbers="+checked+" lost="+changed+" lava="+lava+" fire="+fire);
        x.verify(checked>1000&&changed==0&&lava==0&&fire==0,"intact woodland shop "+hearth);
        var shallow=BoundingBox.fromCorners(hearth.offset(-15,-7,-15),hearth);
        var deep=BoundingBox.fromCorners(hearth.offset(-15,-55,-15),hearth.below(48));
        x.verify(site.usesGround(shallow,false)&&!site.usesGround(deep,false)&&site.usesGround(deep,true),
            "buried lakes remain possible and surface structures retain whole-column checks");
        say("BLD-01 woodland PASS controls="+x.checked);
    }
    static void run(WorldChecks x,boolean old){
        x.verify(x.w.getSeed()==42&&x.watch.chart.continent,"continental regression seed");
        int damage=0,protectedColumns=0;
        for(var at:new BlockPos[]{new BlockPos(6285,72,3914),new BlockPos(6333,75,3942),new BlockPos(-3455,79,2084),
                new BlockPos(-4642,78,-3303),new BlockPos(-4642,78,-3301)}){
            var site=x.watch.chart.atChunk(at.getX()>>4,at.getZ()>>4);
            x.verify(site.districts()&&(site.house()==5||site.house()==7||site.house()==1),"actual test city "+site);
            CityChecks.load(x,at,1);
            var model=Blueprint.forSite(site);
            int a=at.getX()-site.x(),b=at.getZ()-site.z();
            var col=model.column(site.dx(a,-b),-site.dz(a,-b));
            x.verify(col!=null&&col.margin==0,"planned column "+at);
            if(x.w.getBlockEntity(at)!=null)protectedColumns++;
            for(int i=0;i<col.heights.length;i++){
                var pos=at.atY(site.y()+col.heights[i]);
                var expected=model.palette[col.states[i]];
                if(!x.w.getBlockState(pos).is(expected.getBlock()))damage++;
            }
            say("BLD-01 "+site.label()+" top="+at+" actual="+x.w.getBlockState(at)+" mismatches so far="+damage);
        }
        var gallery=new BlockPos(-3530,69,2270);
        CityChecks.load(x,gallery,2);
        for(int i=0;i<4;i++)if(x.w.getBlockState(gallery.above(i)).is(Blocks.POINTED_DRIPSTONE))damage++;
        if(!x.w.getBlockState(new BlockPos(-3521,70,2279)).is(Blocks.TUFF))damage++;
        CityChecks.load(x,new BlockPos(705,62,-3685),2);
        for(int n=0;n<10;n++)for(int x0=692;x0<=720;x0++)for(int z=-3694;z<=-3674;z++)for(int y=62;y>=61;y--){
            var pos=new BlockPos(x0,y,z);
            var water=x.w.getFluidState(pos);
            if(water.is(Fluids.WATER)||water.is(Fluids.FLOWING_WATER))water.tick(x.w,pos);
        }
        int lost=0,wet=0;
        for(int z=-3688;z<=-3684;z++)for(int i=0;i<3;i++){
            if(!x.w.getBlockState(new BlockPos(711+i,61,z)).is(Blocks.WHEAT))lost++;
            if(!x.w.getFluidState(new BlockPos(700-i,61,z)).isEmpty())wet++;
        }
        say("BLD-01 original solids lost="+damage+" occupied="+protectedColumns+" missing wheat="+lost+" wet paving="+wet);
        if(!old)x.verify(damage==0&&protectedColumns==0&&lost==0&&wet==0,"no roof intrusions or flooded road/crops");
        say("BLD-01 "+(old?"observation only":"surface PASS")+" checks="+x.checked);
    }
}
