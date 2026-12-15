package realm.kingdoms;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import realm.kingdoms.client.SurvivalWalk;

/** Harvest trial. Only the normal attack and swimming keys, no item or world writes. */
final class KelpRun {
    final Minecraft mc;
    final Path log;
    final Set<Long> avoid=new HashSet<>();
    final SurvivalWalk swim;
    BlockPos q;
    int ticks,stalled,up,previous,attempts,harvestAt,take;
    boolean swimming,success;
    String reason="";
    KelpRun(Minecraft mc,Path dir,String name,int goal){
        this.mc=mc;this.take=goal;
        log=dir.resolve(name+".txt");swim=new SurvivalWalk(dir.resolve(name+"-swim.csv"));
        if(!mc.mouseHandler.isMouseGrabbed())mc.mouseHandler.grabMouse();
    }
    boolean kelp(BlockPos p){
        if(mc.level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)==null)return false;
        var s=mc.level.getBlockState(p);
        return s.is(Blocks.KELP)||s.is(Blocks.KELP_PLANT);
    }
    boolean permitted(BlockPos at){
        for(Site s:Gazette.client.chart())if(Math.max(Math.abs(s.x()-at.getX()),Math.abs(s.z()-at.getZ()))<=s.envelope()+8)return false;
        for(var t:Chronicle.current.towns)if(Math.max(Math.abs(t.x-at.getX()),Math.abs(t.z-at.getZ()))<72)return false;
        return true;
    }
    int count(){return Shopping.amount(mc,Items.KELP);}
    void report(String what)throws Exception{
        var p=mc.player;
        String row="Kelp "+ticks+" "+what+" at "+p.position()+" air="+p.getAirSupply()+" count="+count()+" target="+q;
        Files.writeString(log,row+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);
        if(what.startsWith("gained")||ticks%500==0)Tour.log(row);
    }
    void release(){
        mc.options.keyAttack.setDown(false);mc.options.keyJump.setDown(false);
        mc.options.keyShift.setDown(false);mc.options.keyUp.setDown(false);
    }
    BlockPos choose(){
        int x=mc.player.getBlockX(),z=mc.player.getBlockZ();
        int best=10000;
        BlockPos found=null;
        for(int d=0;d<58;d++){
            if(d>best+1)break;
            for(int a=-d;a<=d;a++)for(int b=-d;b<=d;b++){
                if(Math.abs(a)<d&&Math.abs(b)<d)continue;
                var at=new BlockPos(x+a,62,z+b);
                if(avoid.contains(at.asLong())||!permitted(at))continue;
                if(mc.level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)==null)continue;
                if(!mc.level.getBlockState(at).getFluidState().is(FluidTags.WATER)||!mc.level.getBlockState(at.above()).isAir())continue;
                for(int depth=0;depth<=7;depth++)if(kelp(at.below(depth))){
                    int score=d+depth*2;
                    if(score<best){best=score;found=at.below(depth);}
                    break;
                }
            }
        }
        return found;
    }
    boolean done(boolean ok,String why)throws Exception{
        swim.stop(mc);release();success=ok;reason=why;report("stopped "+why);return true;
    }
    boolean tick()throws Exception{
        ticks++;
        var p=mc.player;
        if(!p.isAlive()||p.getAbilities().flying||!mc.mouseHandler.isMouseGrabbed())return done(false,"survival controls required");
        if(ticks>24000)return done(false,"time budget");
        int n=count();
        if(n!=previous){previous=n;report("gained");stalled=0;}
        if(ticks%100==0)report("sample");
        if(n>=take&&!p.isUnderWater())return done(true,"collected");
        if(n>=take||p.getAirSupply()<145||up>0){
            if(swimming)swim.stop(mc);swimming=false;q=null;
            release();mc.options.keyJump.setDown(true);
            if(up==0&&p.getAirSupply()<145)up=120;
            if(up>0)up--;
            return false;
        }
        if(swimming){
            var s=swim.tick(mc);
            if(s==SurvivalWalk.State.WALKING)return false;
            swimming=false;stalled=0;release();
            if(s!=SurvivalWalk.State.ARRIVED){report("skip "+swim.reason());q=null;}
            return false;
        }
        release();
        if(harvestAt>0&&ticks-harvestAt<18){mc.options.keyJump.setDown(true);return false;}
        if(q==null){
            if(ticks%4!=0){mc.options.keyJump.setDown(true);return false;}
            q=choose();
            if(q==null)return done(false,"no safe stand of kelp");
            avoid.add(q.atY(62).asLong());
            swim.start("stalk-"+(++attempts),q.atY(63),0,3);
            swimming=true;report("seek");return false;
        }
        if(++stalled>115){report("no hit");q=null;stalled=0;return false;}
        if(!kelp(q)){
            var deeper=q.below();
            if(kelp(deeper)&&p.getY()>54&&stalled<90){q=deeper;return false;}
            harvestAt=ticks;q=null;mc.options.keyJump.setDown(true);return false;
        }
        double gap=p.getEyeY()-q.getY();
        if(gap>3.8){mc.options.keyShift.setDown(true);}
        else if(gap<1.6)mc.options.keyJump.setDown(true);
        int lower=(int)Math.max(0,Math.min(3,3.9-gap));
        while(lower>0&&!kelp(q.below(lower)))lower--;
        if(Shopping.aim(mc,q.below(lower),.48)||Shopping.aim(mc,q,.48)){
            var hit=p.pick(mc.gameMode.getPickRange(),1,false);
            if(hit instanceof BlockHitResult b&&hit.getType()==HitResult.Type.BLOCK&&kelp(b.getBlockPos())&&permitted(b.getBlockPos()))
                mc.options.keyAttack.setDown(true);
        }
        return false;
    }
}
