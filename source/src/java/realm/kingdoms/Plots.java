package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.registries.ForgeRegistries;
import static net.minecraft.world.level.block.Blocks.*;
import static realm.kingdoms.Works.*;
import static realm.kingdoms.Works.Reason.*;

/** Read-only plot inspection and the two guarded points where an approved
 * project can change the world. No destructive terraforming or forced loads. */
final class Plots {
    private final Works works;
    private final Frontier f;
    private final ServerLevel w;
    BlockPos removing;
    Plots(Works works){this.works=works;f=works.f;w=works.world;}
    int owner(Draft d){
        // Allow the entire roof and approach. A grant can be non-convex or
        // contested, so checking the anchor (or just four corners) is insufficient.
        int x=d.x(),z=d.z();
        boolean controlled=f.sim.continent&&f.dominion.covers(0,x-7,z-7,x+7,z+7);
        if(f.sim.continent&&!controlled&&!f.dominion.permitted(0,x-7,z-7,x+7,z+7))return -1;
        int site=-1,nearest=Integer.MAX_VALUE;
        for(var t:f.sim.towns)if(!t.fallen()&&!t.awaitingSite()){
            int distance=Survey.dist(t.x,t.z,x,z);
            boolean nearby=distance<=74;
            if(!nearby&&(!controlled||Math.max(Math.abs(x-t.x),Math.abs(z-t.z))>Dominion.OUTPOST-7))continue;
            if(distance<43)return -1;
            if(t.occupier!=0||t.stage<1||!t.surveyed){
                if(nearby)return -1;
                continue;
            }
            if(distance<nearest){site=Justice.FRONTIER+t.id;nearest=distance;}
        }
        for(var s:f.watch.chart.sites){
            int radius=s.envelope();
            int reach=Math.max(Math.abs(x-s.x()),Math.abs(z-s.z()));
            if(s.key()==f.sim.capital(0)){
                if(site<0&&reach+7<=radius)site=0;
            }else if(s.d2(x,z)<(radius+12L)*(radius+12L)||controlled&&reach<=radius+7)return -1;
        }
        return site<0&&controlled?0:site;
    }
    boolean district(int x,int z){
        if(!f.sim.continent)return true;
        return f.dominion.owns(0,x,z)?f.dominion.covers(0,x-16,z-16,x+16,z+16)
            :f.dominion.permitted(0,x-16,z-16,x+16,z+16);
    }
    Reason campArea(int x,int z){
        if(!f.sim.continent)return f.geo.available(x,z)?OK:OUTSIDE;
        boolean controlled=f.dominion.owns(0,x,z);
        if(controlled){
            if(!f.dominion.covers(0,x-32,z-32,x+31,z+31)||!f.geo.fitsCamp(x,z))return OUTSIDE;
        }else if(!f.geo.available(x,z)||!f.dominion.camp(0,x,z))return OUTSIDE;
        var border=w.getWorldBorder();
        if(!border.isWithinBounds(new BlockPos(x-32,64,z-32))||!border.isWithinBounds(new BlockPos(x+31,64,z+31)))return OUTSIDE;
        // A camp changes the district of nearby jobs before any building
        // intersects it. Keep existing orders and 33-square permits under
        // their original seal, including workers already carrying materials.
        for(var order:works.book.orders){
            if(order.closed()||order.kind.town())continue;
            if(controlled&&Math.max(Math.abs(order.x-x),Math.abs(order.z-z))<Dominion.OUTPOST)return OCCUPIED;
            var plan=order.plan();
            if(PlotSearch.overlap(x-32,x+31,plan.min.getX(),plan.max.getX())&&
               PlotSearch.overlap(z-32,z+31,plan.min.getZ(),plan.max.getZ()))return OCCUPIED;
        }
        for(var area:works.book.districts){
            if(controlled&&Math.max(Math.abs(area.x-x),Math.abs(area.z-z))<Dominion.OUTPOST+16)return OCCUPIED;
            if(PlotSearch.overlap(x-32,x+31,area.x-16,area.x+16)&&
               PlotSearch.overlap(z-32,z+31,area.z-16,area.z+16))return OCCUPIED;
        }
        return OK;
    }
    Reason campGround(int x,int z){
        var area=campArea(x,z);
        if(area!=OK)return area;
        var at=new BlockPos(x,64,z);
        if(!Watch.loaded(w,at,36))return UNSEEN;
        if(!f.sim.continent)return OK;
        if(!f.ledger.newPlot(x,z))return f.watch.chart.growing.isEmpty()?PRIVATE:UNSEEN;
        for(int dx:new int[]{-32,31})for(int dz:new int[]{-32,31}){
            int tile=Survey.tile(x+dx,z+dz);
            if(f.ledger.reserved(tile))return PRIVATE;
            if(f.sim.rejected.contains(tile))return PARCEL_TAKEN;
        }
        return OK;
    }
    // Ask other Forge protection providers about each intersecting chunk at
    // signature time. No block writes and no loading of an absent neighbour.
    boolean permittedCamp(ServerPlayer signer,Survey.Cell cell){
        for(int cx=(cell.x()-32)>>4;cx<=(cell.x()+31)>>4;cx++)
            for(int cz=(cell.z()-32)>>4;cz<=(cell.z()+31)>>4;cz++){
                var pos=new BlockPos(Math.max(cell.x()-32,cx<<4),cell.y()+1,Math.max(cell.z()-32,cz<<4));
                if(!permitted(new Building.Part(pos,COBBLESTONE.defaultBlockState(),false),signer))return false;
            }
        return true;
    }
    BlockPos gate(BlockPos at,LivingEntity carrier){
        // A high entrance looks down through the top of the depot. Even
        // with clear footing a lid can screen the only possible approach.
        for(int dy:new int[]{0,-1,1})for(var direction:Direction.Plane.HORIZONTAL){
            var stand=at.relative(direction).above(dy);
            var feet=Provision.standingPoint(w,stand);
            if(feet!=null&&(dy!=1||Granary.visible(w,carrier,feet.add(0,carrier.getEyeHeight(),0),at)))return stand;
        }
        return null;
    }
    private static boolean road(BlockState s){
        return s.is(DIRT_PATH)||s.is(BlockTags.RAILS)||s.is(STONE_BRICKS)||s.is(COBBLESTONE)||s.is(GRAVEL);
    }
    private static Reason clear(BlockState s){
        if(!s.getFluidState().isEmpty())return Reason.WATER;
        if(s.hasBlockEntity())return PRIVATE;
        if(s.is(FARMLAND)||s.is(BlockTags.CROPS))return CROP;
        if(road(s))return ROAD;
        if(s.isAir()||s.is(GRASS)||s.is(FERN)||s.is(SNOW))return OK;
        return Masonry.filler(s)?SLOPE:PROTECTED;
    }
    private Reason support(BlockPos p){
        var b=w.getBlockState(p);
        if(!b.getFluidState().isEmpty())return Reason.WATER;
        if(b.hasBlockEntity())return PRIVATE;
        if(b.is(FARMLAND)||b.is(BlockTags.CROPS))return CROP;
        if(b.is(DIRT_PATH)||b.is(BlockTags.RAILS))return ROAD;
        if(!b.isFaceSturdy(w,p,Direction.UP))return SLOPE;
        return b.is(BlockTags.PLANKS)||b.is(STONE_BRICKS)||b.is(COBBLESTONE)||b.is(GRAVEL)||b.is(BRICKS)||
            b.is(GRASS_BLOCK)||b.is(DIRT)||b.is(COARSE_DIRT)||b.is(PODZOL)||b.is(SAND)||b.is(RED_SAND)||
            b.is(CLAY)||b.is(STONE)||b.is(ANDESITE)||b.is(GRANITE)||b.is(DIORITE)||b.is(MOSS_BLOCK)||
            b.is(MYCELIUM)||b.is(ROOTED_DIRT)||b.is(SNOW_BLOCK)?OK:GROUND;
    }
    private static boolean live(Entity v){return v instanceof LivingEntity e&&e.isAlive()&&!e.isSpectator();}
    // A supported, empty depression under an actual foundation may take
    // one dirt footing. No trench, fluid displacement or claimed fill.
    private boolean shallow(BlockPos p){
        if(w.isOutsideBuildHeight(p.below())||!w.isEmptyBlock(p)||f.ledger.claims.at(w,p))return false;
        var s=w.getBlockState(p.below());
        return (s.is(DIRT)||s.is(GRASS_BLOCK)||s.is(COARSE_DIRT)||s.is(STONE)||s.is(ANDESITE)||
            s.is(GRANITE)||s.is(DIORITE))&&!f.ledger.claims.at(w,p.below());
    }
    long footings(Building plan){
        long mask=0;
        for(var part:plan.parts){
            var p=part.pos();
            if(p.getY()==plan.min.getY()&&shallow(p.below()))mask|=plan.bit(p);
        }
        return mask;
    }
    Reason vacant(Order o){
        if(o==null||o.phase!=Phase.OPEN&&o.phase!=Phase.REMOVING||o.wood+o.stone!=0)return STALE;
        if(!Watch.loaded(w,o.plan().entry,10))return UNSEEN;
        for(var child:works.book.orders)if(child.parent==o.id&&!child.closed())return UPGRADE;
        var at=o.plan().facility.asLong();
        if(works.realm.pendingAt(at)||f.ledger.harvest.delivering(at)||f.deposits.heldReceipt(o.plan().facility)!=0)return IN_USE;
        var bay=works.realm.warehouse.find(at);
        if(bay!=null&&!bay.broken)return IN_USE;
        for(var part:o.plan().parts)if(!w.isEmptyBlock(part.pos()))return CHANGED;
        return OK;
    }
    Order collision(Draft d,Order self,Building plan){
        for(var o:works.book.orders)if(o!=self&&o.id!=d.parent()&&o.phase!=Phase.DRAFT&&!o.closed()&&plan.intersects(o.plan()))return o;
        return null;
    }
    BuildingWire.Spot score(Draft d){
        var plan=d.plan();
        int access=0,roads=0;
        for(int lateral=-1;lateral<=1;lateral++)
            if(Watch.clear(w,plan.origin.at(lateral,0,d.kind()==Kind.ROAD?5:7)))access++;
        for(int x=plan.min.getX();x<=plan.max.getX();x++)for(int z=plan.min.getZ();z<=plan.max.getZ();z++){
            if(road(w.getBlockState(new BlockPos(x,plan.min.getY()-1,z))))roads++;
        }
        return new BuildingWire.Spot(d.anchor(),d.turn(),Long.bitCount(footings(plan)),access,roads);
    }
    Check inspect(Draft d,Order self){
        var at=d.anchor();int site=owner(d);
        if(site<0)return new Check(OUTSIDE,at);
        if(site>=Justice.FRONTIER&&f.sim.contest(site-Justice.FRONTIER)!=null)return new Check(CONTEST,at);
        if(!Watch.loaded(w,at,9))return new Check(UNSEEN,at);
        var plan=d.plan();
        if(!w.getWorldBorder().isWithinBounds(plan.min)||!w.getWorldBorder().isWithinBounds(plan.max)||
            w.isOutsideBuildHeight(plan.min.below())||w.isOutsideBuildHeight(plan.max.above()))return new Check(OUTSIDE,at);
        if(f.watch.court.response.unsafe(at)||Watch.nearDragon(w,at,16))return new Check(DANGER,at);
        if(d.parent()!=0){
            var parent=works.book.find(d.parent());
            if(parent==null||parent.phase!=Phase.OPEN||parent.parent!=0||parent.tampered||parent.kind!=d.kind()||
                parent.turn!=d.turn()||!parent.draft().anchor().equals(at)||!usable(parent))return new Check(UPGRADE,at);
        }
        var clash=collision(d,self,plan);
        if(clash!=null)return new Check(OCCUPIED,clash.draft().anchor());
        // Passers-by are transient. place() still checks every affected cell.
        if(!Watch.clear(w,plan.stand))return new Check(ROUTE,plan.stand);
        if(d.parent()!=0){
            for(var part:plan.parts){
                var p=part.pos();var b=w.getBlockState(p);
                if(f.ledger.claims.at(w,p))return new Check(PRIVATE,p);
                var status=clear(b);if(status!=OK)return new Check(status,p);
                if(p.getY()==at.getY()&&support(p.below())!=OK)return new Check(GROUND,p.below());
            }
            return new Check(OK,at);
        }
        int dips=0;
        for(int x=plan.min.getX();x<=plan.max.getX();x++)for(int z=plan.min.getZ();z<=plan.max.getZ();z++){
            var foot=new BlockPos(x,at.getY(),z);
            var claim=f.ledger.claims.obstruction(w,foot,at.getY(),plan.max.getY());
            if(claim!=null)return new Check(PRIVATE,claim);
            var status=support(foot.below());
            if(status!=OK){
                // A roof overhang needs clear space, not its own foundation.
                if(status!=SLOPE||!w.isEmptyBlock(foot.below()))return new Check(status,foot.below());
                if(plan.grounded(foot)&&(!shallow(foot.below())||++dips>8||
                        self!=null&&(self.footings&plan.bit(foot))==0))return new Check(SLOPE,foot.below());
            }
            for(int y=at.getY();y<=plan.max.getY();y++){
                var cell=foot.atY(y);status=clear(w.getBlockState(cell));
                if(status!=OK)return new Check(status,cell);
            }
        }
        return new Check(OK,at);
    }
    private static boolean same(Building.Part part,BlockState state){
        if(!part.depot())return state.is(part.state().getBlock());
        var key=ForgeRegistries.BLOCKS.getKey(state.getBlock());
        return key!=null&&key.getNamespace().equals(Kingdoms.ID)&&key.getPath().equals("granary");
    }
    boolean usable(Order o){
        var plan=o.plan();
        if(!Watch.loaded(w,plan.entry,10)||o.tampered||o.cursor!=plan.parts.size())return false;
        if(!Watch.clear(w,plan.entry)||!Watch.clear(w,plan.stand))return false;
        if(o.kind!=Kind.ROAD&&!Watch.clear(w,plan.origin.at(0,1,0)))return false;
        if(o.kind==Kind.BARRACKS&&!Watch.clear(w,plan.origin.at(o.parent==0?1:-1,1,1)))return false;
        if(o.phase==Phase.OPEN&&o.kind!=Kind.ROAD){
            var part=plan.parts.get(plan.parts.size()-1);
            return same(part,w.getBlockState(part.pos()));
        }
        for(var part:plan.parts)if(!same(part,w.getBlockState(part.pos())))return false;
        return true;
    }
    // Forge protection sees the intended state before mutation. In particular,
    // a cancellation cannot leave an unregistered depot or a half-placed bed.
    BlockEvent.EntityPlaceEvent preview;
    boolean permitted(Building.Part part,LivingEntity worker){
        var pos=part.pos();var old=w.getBlockState(pos);
        var snapshot=BlockSnapshot.create(w.dimension(),w,pos);
        var event=new BlockEvent.EntityPlaceEvent(snapshot,w.getBlockState(pos.below()),worker){
            @Override public BlockState getPlacedBlock(){return part.depot()?Mint.GRANARY.get().defaultBlockState():part.state();}
        };
        var previous=preview;preview=event;
        try{return !MinecraftForge.EVENT_BUS.post(event)&&w.getBlockState(pos)==old;}
        finally{preview=previous;}
    }
    Reason place(Order o,Building.Part part,LivingEntity worker){
        var pos=part.pos();
        if(o.tampered)return CHANGED;
        if(!w.getEntities((Entity)null,new AABB(pos),Plots::live).isEmpty())return ANIMAL;
        if(f.ledger.claims.at(w,pos))return PRIVATE;
        var status=clear(w.getBlockState(pos));
        if(status!=OK)return status;
        if(pos.getY()==o.y&&support(pos.below())!=OK){
            var below=pos.below();long bit=o.plan().bit(pos);
            if((o.footings&bit)==0||!shallow(below))return GROUND;
            if(!w.getEntities((Entity)null,new AABB(below),Plots::live).isEmpty())return ANIMAL;
            var pad=new Building.Part(below,DIRT.defaultBlockState(),false);
            if(!permitted(pad,worker)||!shallow(below))return PROTECTED;
            if(!w.setBlock(below,pad.state(),Masonry.FLAGS))return CHANGED;
            o.footings&=~bit;works.change(o,OK,below);
            if(clear(w.getBlockState(pos))!=OK||f.ledger.claims.at(w,pos))return CHANGED;
        }
        if(!permitted(part,worker))return PROTECTED;
        if(part.depot()){
            if(!w.isEmptyBlock(pos)||!Provision.register(w,0,o.district(f.sim),pos))return SERVICE;
        }else if(!w.setBlock(pos,part.state(),Masonry.FLAGS))return CHANGED;
        if(o.kind==Kind.MILL&&pos.equals(o.plan().facility)&&!Provision.mill(w,0,pos)){
            w.setBlock(pos,AIR.defaultBlockState(),Masonry.FLAGS);return SERVICE;
        }
        return OK;
    }
    Check removable(Order o){
        var at=o.draft().anchor();
        if(o.tampered)return new Check(CHANGED,at);
        if(!Watch.loaded(w,at,9))return new Check(UNSEEN,at);
        for(var other:works.book.orders)if(other.parent==o.id&&!other.closed())return new Check(UPGRADE,at);
        if(!w.getEntities((Entity)null,new AABB(o.plan().min,o.plan().max.offset(1,1,1)),Plots::live).isEmpty())
            return new Check(ANIMAL,at);
        for(int i=0;i<o.cursor;i++){
            var part=o.plan().parts.get(i);var pos=part.pos();
            var b=w.getBlockState(pos);
            if(!same(part,b))return new Check(CHANGED,pos);
            if(w.getBlockEntity(pos) instanceof Container bag&&!bag.isEmpty())return new Check(IN_USE,pos);
            if(w.getPoiManager().getType(pos).isPresent()&&w.getPoiManager().getFreeTickets(pos)==0)return new Check(IN_USE,pos);
            if(pos.equals(o.plan().facility)&&(o.kind==Kind.GRANARY||o.kind==Kind.MILL)&&!Provision.retire(w,0,pos,false))
                return new Check(IN_USE,pos);
        }
        return new Check(OK,at);
    }
    Check remove(Order o){
        var check=removable(o);if(!check.ok()||o.cursor==0)return check;
        var part=o.plan().parts.get(o.cursor-1);var pos=part.pos();var state=w.getBlockState(pos);
        var signer=f.watch.court.player(o.signer);if(signer==null)return new Check(DENIED,pos);
        removing=pos;
        try{
            if(MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(w,pos,state,signer)))return new Check(PROTECTED,pos);
        }finally{removing=null;}
        if(w.getBlockState(pos)!=state)return new Check(CHANGED,pos);
        if(pos.equals(o.plan().facility)&&(o.kind==Kind.GRANARY||o.kind==Kind.MILL)&&!Provision.retire(w,0,pos,true))
            return new Check(IN_USE,pos);
        // No credit is issued for demolition. Only remove the exact inspected
        // cells. Suppress drops to avoid minting the building's display blocks.
        if(!w.setBlock(pos,AIR.defaultBlockState(),Masonry.FLAGS))return new Check(CHANGED,pos);
        o.cursor--;o.revision++;works.change(o,OK,pos);
        return check;
    }
}
