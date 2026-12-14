package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.Expanse.*;

final class ClaimChecks extends ClaimFixture {
    ClaimChecks(Scenario a){super(a);}
    private Claims edits(){return x.f.ledger.claims;}
    private CompoundTag stored(){return x.f.ledger.save(new CompoundTag());}
    private void clear(){
        x.expect(!edits().any(x.town.tile())&&!x.f.ledger.reserved(x.town.tile()),"restored territory released");
        x.expect(!edits().at(x.w,lamp())&&!edits().at(x.w,lane()),"torch and lane clear");
    }
    private void delayed()throws Exception{
        start(0);
        var p=new BlockPos(1264,85,1216);int key=Survey.tile(p.getX(),p.getZ());
        int chunks=x.w.getChunkSource().getLoadedChunksCount();
        x.expect(!Watch.loaded(x.w,p,0),"unobserved parcel");
        edits().note(p,Blocks.AIR.defaultBlockState(),false);
        edits().note(p,Blocks.TORCH.defaultBlockState(),true);
        edits().finish(x.w);x.saveAndReturn();edits().finish(x.w);
        x.expect(edits().any(key)&&x.w.getChunkSource().getLoadedChunksCount()==chunks,"unloaded stays protected");
        x.prepare(p.getX(),p.getZ(),1);x.pass(21);edits().finish(x.w);
        x.expect(!edits().any(key),"recheck after natural return");
        say("CP7 deferred check survived an unload and save, no forced loads");
    }
    private void boundaries()throws Exception{
        for(int count:new int[]{65535,65536}){
            start(count);light();
            x.expect(!edits().at(x.w,lane())&&edits().at(x.w,lamp())&&!edits().full(x.town.tile()),"only torch protected");
            x.saveAndReturn();x.take(lamp());clear();x.saveAndReturn();clear();
            x.expect(recorded()==count,"all pre-existing records retained");
            x.f.causeway.build(x.town);
            x.expect(x.town.lane==28&&x.town.roads==1,"road continues after removal");
            say("CP7 active edits="+count+" restored, neighbours clear, road=28");
        }
    }
    private void stack()throws Exception{
        start(65536);var lower=lamp().below(6);
        x.w.setBlock(lower,Blocks.STONE.defaultBlockState(),Masonry.FLAGS);
        var saved=x.w.getBlockState(lower);
        x.take(lower);light();
        x.expect(edits().at(x.w,lower)&&edits().at(x.w,lamp()),"two edits on one column");
        x.saveAndReturn();x.take(lamp());
        x.expect(edits().at(x.w,lower)&&!edits().at(x.w,lamp())&&
            !edits().obstructs(x.w,lamp(),Y,Y+4),"excavation still held only below");
        x.place(lower,saved);clear();
        for(int i=0;i<2000;i++){light();x.take(lamp());}
        clear();
        x.expect(stored().getList("EditsPacked",Tag.TAG_COMPOUND).isEmpty()&&recorded()==65536,"empty groups reclaimed");
        say("CP7 vertical intervals and 2000 reversible cycles, no leaked groups");
    }
    private BlockPos next(){
        var plan=Charter.plan(x.town);var task=plan.phases.get(6).get(0);
        return Charter.base(x.town).at(task.x(),task.y(),task.z());
    }
    private void hold(){
        x.town.stage=x.town.advanceTo=6;
        x.f.buildNext(x.w.getGameTime());
        x.expect(x.town.frozen&&x.town.cursor==0,"reserved first instruction");
    }
    private void chest()throws Exception{
        start(65536);var p=next();
        x.place(p,Blocks.CHEST.defaultBlockState());
        var safe=(ChestBlockEntity)x.w.getBlockEntity(p);
        safe.setItem(3,new ItemStack(Items.GOLD_INGOT,9));
        hold();x.saveAndReturn();
        x.expect(x.town.hold==PRIVATE&&x.town.delayReason().contains("玩家施工")&&
            !edits().uncertain(p)&&safe.getItem(3).getCount()==9,"actual player asset and reason");
        x.expect(!edits().at(x.w,lane()),"another corridor stays independent");
        safe.clearContent();x.take(p);x.pass(81);x.f.buildNext(x.w.getGameTime());
        x.expect(!x.town.frozen&&x.town.cursor>0,"construction resumed");
        say("CP7 actual chest and contents protected, distinct obstruction, resumed");
    }
    private void dense()throws Exception{
        start(65536);
        int before=x.w.getChunkSource().getLoadedChunksCount();
        for(int i=0;i<65536;i++){
            var p=new BlockPos(-1536+(i&63),64+(i>>12),-1536+((i>>6)&63));
            edits().note(p,Blocks.AIR.defaultBlockState(),false);
        }
        x.saveAndReturn();
        var packed=stored().getList("EditsPacked",Tag.TAG_COMPOUND);
        int cells=0;
        for(int i=0;i<packed.size();i++)cells+=BitSet.valueOf(packed.getCompound(i).getLongArray("Cells")).cardinality();
        var remote=new BlockPos(-1536,64,-1536);
        x.expect(recorded()==65536&&packed.size()==16&&cells==65536&&
            edits().at(x.w,remote)&&!edits().uncertain(remote)&&!edits().at(x.w,remote.below()),"dense records and clean boundary");
        x.expect(x.w.getChunkSource().getLoadedChunksCount()==before,"dense negative sections never loaded");
        light();x.take(lamp());clear();
        say("CP7 131072 simultaneous edits, 65536 additional cells in 16 masks, reversible torch PASS");
    }
    private void pressure()throws Exception{
        start(65536);int chunks=x.w.getChunkSource().getLoadedChunksCount();
        for(int i=0;i<Claims.GROUPS;i++){
            var p=new BlockPos(-3456+(i%64)*16,70,800+(i>>6)*16);
            edits().note(p,Blocks.AIR.defaultBlockState(),false);
            edits().note(p.east(),Blocks.AIR.defaultBlockState(),false);
        }
        var p=next();edits().note(p,Blocks.AIR.defaultBlockState(),false);
        x.expect(edits().uncertain(p)&&!edits().uncertain(p.east())&&!edits().full(x.town.tile()),"fallback scope one column");
        x.expect(x.w.getChunkSource().getLoadedChunksCount()==chunks,"no forced remote loads");
        hold();x.saveAndReturn();
        x.expect(edits().uncertain(next())&&x.town.hold==UNCERTAIN&&x.visible().town(1).delayReason().contains("保护记录不足"),"limited evidence visible");
        x.expect(stored().getList("EditsPacked",Tag.TAG_COMPOUND).size()==Claims.GROUPS,"bounded negative-coordinate sections");
        x.f.causeway.build(x.town);
        x.expect(x.town.lane==28,"unrelated road open despite unknown construction column");
        var road=lane().south();edits().note(road,Blocks.AIR.defaultBlockState(),false);
        x.f.causeway.build(x.town);
        x.expect(x.town.lane==28&&x.town.roadHold==UNCERTAIN&&x.visible().town(1).roadStatus().contains("保护记录不足"),"unverified road reported");
        say("CP7 hard pressure bounded, one uncertain column, road independent, warning on affected corridor");
    }
    private void reject(CompoundTag bad){
        try{Ledger.read(bad);}catch(RuntimeException expected){return;}
        throw new AssertionError("invalid protection accepted");
    }
    private void corrupt()throws Exception{
        start(65536);light();
        var n=stored();n.remove("EditsUnknown");reject(n);
        n=stored();n.remove("EditsPacked");reject(n);
        n=stored();n.remove("EditsPending");reject(n);
        n=stored();var list=n.getList("EditsPacked",Tag.TAG_COMPOUND);
        list.add(list.getCompound(0).copy());reject(n);
        n=stored();n.getList("EditsPacked",Tag.TAG_COMPOUND).getCompound(0).putInt("State",-1);reject(n);
        n=stored();n.getList("EditsPacked",Tag.TAG_COMPOUND).getCompound(0).putLongArray("Cells",new long[0]);reject(n);
        n=stored();n.putLongArray("EditsPending",new long[]{lane().asLong()});reject(n);
        say("CP7 missing sections, overlap, invalid palette, masks and dangling check rejected");
    }
    private void open()throws Exception{
        x.a.join();x.watch=x.a.watch;x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);
        x.m=x.f.sim;x.town=x.m.town(1);x.cRefresh();
        x.a.tableTime(13000);x.hero.moveTo(X-10,Y,Z,0,0);
    }
    private void restart(String phase)throws Exception{
        if(phase.equals("claimsLight")){start(65536);light();}
        else{
            open();
            if(phase.equals("claimsUndo")){
                x.expect(x.w.getBlockState(lamp()).is(Blocks.TORCH)&&edits().at(x.w,lamp()),"torch on disk");
                edits().note(lamp(),x.w.getBlockState(lamp()),true);
                x.w.setBlock(lamp(),Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
                // Exit before the next end-of-tick pass. Its check must survive.
            }else if(phase.equals("claimsFree")){
                x.expect(x.w.isEmptyBlock(lamp()),"torch removed before exit");
                edits().finish(x.w);clear();x.f.causeway.build(x.town);
                x.expect(x.town.lane==28,"road after deferred confirmation");
            }else if(phase.equals("claimsClosed")){
                clear();x.expect(x.town.lane==28,"freshly loaded road");
            }else{
                x.expect(edits().full(x.town.tile())&&edits().uncertain(lamp())&&edits().at(x.w,lane()),"CP6 coarse flag retained");
                x.take(lamp());x.f.causeway.build(x.town);
                x.expect(edits().full(x.town.tile())&&x.town.roadHold==UNCERTAIN&&x.town.lane==27,"old unknown space remains protected");
            }
        }
        x.expect(recorded()==65536,"unchanged exact records");
        x.f.changed();x.w.getDataStorage().save();
        say("CP7 process "+phase+" full="+edits().full(x.town.tile())+" lane="+x.town.lane+" exact="+recorded());
    }
    static void run(Scenario a,String phase)throws Exception{
        var q=new ClaimChecks(a);
        if(phase.equals("claims")||phase.equals("claimsice")){
            q.delayed();q.boundaries();q.stack();q.chest();q.dense();q.pressure();q.corrupt();
        }else q.restart(phase);
    }
}
