package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.Expanse.*;

/** Exercise both the CP8-Fix1 control and the candidate with real block changes. */
final class SitesAndEdits {
    private final FrontierWorld x;
    private final Survey geo;
    private final BlockPos preferred=new BlockPos(-864,96,-352);
    SitesAndEdits(Scenario a)throws Exception{
        x=new FrontierWorld(a);geo=OldWorld.geo();
        x.prepare(-864,-352,3);x.prepare(X,Z,3);
    }
    private void open(boolean fresh)throws Exception{
        if(fresh)x.w.getDataStorage().set(Ledger.KEY,new Ledger());
        x.a.join();x.watch=x.a.watch;
        x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);put(x.f,"geo",geo);
        x.m=x.f.sim;x.town=x.m.town(1);x.a.tableTime(25000);
        x.hero.moveTo(-860,90,-352,0,0);x.cRefresh();
    }
    private Town first(Expanse m){
        m.permit(true);x.expect(m.send(geo,m.realms[0],x.f.ledger::reserved),"charter");
        return m.town(1);
    }
    private void resite(boolean prior)throws Exception{
        open(true);
        var t=first(x.m);
        x.expect(t.x==-864&&t.z==-352,"default target "+t.x+"/"+t.z);
        while(t.stage<1)x.m.advance(geo,k->false,false);
        x.town=t;x.f.reserve();x.a.hero.messages.clear();
        x.f.ledger.occupied.set(0,128*128);
        var r=x.m.realms[0];int stock=r.grain+ r.wood+r.stone,home=r.home;
        x.f.works.advance(t,Charter.plan(t));
        x.expect(t.frozen&&t.virgin()&&t.x==-864&&t.z==-352&&r.launches==1&&r.home==home&&
            stock==r.grain+r.wood+r.stone,"failed relocation preserves charter and resources");
        var messages=x.a.hero.messages;
        x.expect(messages.stream().anyMatch(s->s.contains("目的地已更新"))==prior,"failure notice "+messages);
        if(!prior){
            x.expect(messages.stream().anyMatch(s->s.contains("暂无合适地块")),"visible wait");
            x.expect(x.visible().town(1).delayReason().contains("暂无合适地块")&&
                !x.watch.chart.inCharter(t.x,t.z,0)&&x.f.fieldOwner(t.x,t.z,7)==7,"old parcel outside jurisdiction");
        }
        x.f.ledger.occupied.clear();
        x.saveAndReturn();t=x.town;
        for(int i=0;i<1000&&t.frozen;i++)x.m.advance(geo,x.f.ledger::reserved,false);
        x.expect(t.frozen==prior&&t.reroutes==1,"recover without a fresh rejection");
        if(prior)x.expect(t.age==0&&x.m.realms[0].launches==4,"stuck first camp");
        else x.expect(x.m.realms[0].launches==1&&t.residents==4&&t.stage==1&&t.x!=-864&&
            !x.f.ledger.reserved(t.tile()),"same household party advanced once");
        say("Fix2 site prior="+prior+" frozen="+t.frozen+" first="+t.x+","+t.z+" orange launches="+x.m.realms[0].launches);
    }
    private BlockPos pos(int i){
        if(i==0)return preferred;
        int n=i-1;return new BlockPos(X-32+(n&63),96+(n>>12),Z-32+((n>>6)&63));
    }
    private void undo(int n){
        for(int i=0;i<n;i++){
            BlockPos p=pos(i);var old=x.w.getBlockState(p);
            if(!old.isAir())throw new AssertionError("fixture expected air at "+p);
            x.expect(x.w.setBlock(p,Blocks.GLASS.defaultBlockState(),Masonry.FLAGS),"real placement");
            Frontier.touched(x.w,p,old,false);
        }
        // Remove a complete batch before the first check. Glass avoids
        // spending the test on unrelated skylight recalculation.
        for(int i=0;i<n;i++){
            BlockPos p=pos(i);
            Frontier.touched(x.w,p,x.w.getBlockState(p),true);
            x.expect(x.w.setBlock(p,Blocks.AIR.defaultBlockState(),Masonry.FLAGS),"real removal");
        }
        x.expect(x.f.ledger.reserved(Survey.tile(-864,-352)),"waiting for actual restoration check");
    }
    private void check(int left)throws Exception{
        int chunks=x.w.getChunkSource().getLoadedChunksCount();
        for(int k=0;k<512;k++){x.a.tableTime(30000+k);x.f.ledger.claims.finish(x.w);}
        x.expect(x.w.getChunkSource().getLoadedChunksCount()==chunks,"no forced loads");
        var tag=x.f.ledger.save(new CompoundTag());
        int exact=tag.getLongArray("EditsXYZ").length;
        x.expect(tag.getLongArray("EditsPending").length==0&&exact==left,"unresolved after 512 ticks "+exact+" expected "+left);
        var t=first(new Expanse());
        x.expect((t.x==-864&&t.z==-352)==(left==0),"same first choice when empty");
        say("Fix2 verification remaining="+exact+" first="+t.x+","+t.z);
    }
    static void run(Scenario a,String phase)throws Exception{
        var q=new SitesAndEdits(a);
        boolean prior=phase.equals("priorAudit2");
        if(prior||phase.startsWith("auditSites")){
            q.resite(prior);
            q.open(true);q.undo(65540);q.check(prior?4:0);
            for(int n:new int[]{65536,65537,65540}){
                q.open(true);q.undo(n);q.x.saveAndReturn();
                q.check(prior?n-65536:0);
            }
            return;
        }
        boolean old=phase.equals("oldOrphan");
        if(old)q.resite(true);else q.open(phase.equals("editsBefore"));
        if(old){q.undo(65540);q.x.saveAndReturn();q.check(4);}
        else if(phase.equals("editsBefore"))q.undo(65540);
        else {
            q.check(0);
            if(phase.equals("orphanAfter")){
                var original=q.x.town;
                q.x.expect(original.frozen&&original.age==0&&q.x.m.realms[0].launches==4,"inherited stranded charter");
                q.x.m.advance(q.geo,q.x.f.ledger::reserved,false);
                q.x.expect(!original.frozen&&original.id==1&&q.x.m.realms[0].launches==4&&
                    original.residents==4,"retarget at the launch cap");
                say("Fix2 saved first party resumed after 1000 watches, launch count still 4");
            }
        }
        q.x.f.changed();q.x.w.getDataStorage().save();
        say("Fix2 process "+phase);
    }
}
