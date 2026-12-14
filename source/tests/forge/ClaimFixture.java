package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

/** Simultaneous edits in a different, unloaded parcel. No historical counter. */
class ClaimFixture {
    final FrontierWorld x;
    ClaimFixture(Scenario a){
        x=new FrontierWorld(a);x.prepare(X,Z,4);
    }
    void start(int count)throws Exception{
        x.w.getDataStorage().set(Ledger.KEY,new Ledger());
        x.base();x.terrain();
        x.town.stage=x.town.made=5;
        int chunks=x.w.getChunkSource().getLoadedChunksCount();
        for(int i=0;i<count;i++){
            var pos=new BlockPos(1792+(i&63),40+(i>>12),1600+((i>>6)&63));
            x.f.ledger.claims.note(pos,Blocks.STONE.defaultBlockState(),true);
        }
        x.expect(x.w.getChunkSource().getLoadedChunksCount()==chunks,"no forced chunks to seed claims");
        x.expect(recorded()==count,"exact live record count");
    }
    int recorded(){return x.f.ledger.save(new CompoundTag()).getLongArray("EditsXYZ").length;}
    BlockPos lamp(){return x.at(18,0,12);}
    BlockPos lane(){return x.at(0,0,28);}
    void light(){x.place(lamp(),Blocks.TORCH.defaultBlockState());}
    static void old(Scenario a,String phase)throws Exception{
        var f=new ClaimFixture(a);var x=f.x;
        if(phase.equals("claimsOld")){
            f.start(65536);f.light();x.take(f.lamp());x.f.causeway.build(x.town);
            x.expect(x.f.ledger.claims.full(x.town.tile())&&x.town.lane==27,"legacy fallback stored");
            x.f.changed();x.w.getDataStorage().save();
            say("CP7 legacy CP6 full parcel and 65536 exact records saved");
            return;
        }
        for(int n:new int[]{65535,65536}){
            f.start(n);f.light();x.take(f.lamp());
            boolean closed=n==65536;
            x.expect(x.f.ledger.claims.at(x.w,f.lamp())==closed,"legacy torch");
            x.saveAndReturn();
            x.expect(x.f.ledger.claims.at(x.w,f.lane())==closed,"unrelated position after restart");
            x.f.causeway.build(x.town);
            x.expect(x.town.lane==(closed?27:28),"legacy road");
            say("CP7 control edits="+n+" full="+x.f.ledger.claims.full(x.town.tile())+" lane="+x.town.lane);
        }
    }
}
