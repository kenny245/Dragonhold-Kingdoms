package realm.kingdoms;
import net.minecraft.client.*;
import realm.kingdoms.client.SurvivalWalk;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.core.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;

/** Only hotbar, inventory slot clicks, look, use and attack. */
final class LampRun {
    final Minecraft mc;
    final String label;
    final Site home;
    final BlockItem lamp=(BlockItem)Mint.decoration(7,0);
    int state,ticks,held;
    boolean success;
    String reason="";
    long coins;
    BlockPos at,base;
    Direction side;
    SurvivalWalk walk;
    LampRun(Minecraft mc,String name,Site city){
        this.mc=mc;label=name;home=city;coins=Shopping.coins(mc);
    }
    void stage(int step){
        Tour.log("Lamp "+step+" base="+base+" on "+side+" spot="+at+" player="+mc.player.position()+Shopping.bag(mc));
        state=step;ticks=0;
    }
    boolean stop(String text){
        mc.options.keyAttack.setDown(false);
        reason=text;Tour.log("Lamp stop "+text+Shopping.bag(mc));return true;
    }
    boolean choose(){
        var me=mc.player;
        double best=Double.POSITIVE_INFINITY;
        for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++){
            double gap=Math.hypot(dx,dz);if(gap<1||gap>3.4)continue;
            for(int dy=-2;dy<=4;dy++){
                var b=me.blockPosition().offset(dx,dy,dz);
                var face=dy>=3?Direction.DOWN:Direction.UP;
                if(dy>0&&dy<3)continue;
                var spot=b.relative(face);
                var ground=mc.level.getBlockState(b);
                if(!ground.isFaceSturdy(mc.level,b,face)||ground.hasBlockEntity()||
                    !mc.level.getBlockState(spot).isAir()||me.getBoundingBox().intersects(new AABB(spot)))continue;
                double score=Math.abs(gap-1.5)+(face==Direction.DOWN?0:7)+.5*Math.abs(dy-(face==Direction.DOWN?3:-1));
                if(score>=best||!Shopping.aim(mc,b,.5))continue;
                var hit=Shopping.pointed(mc,b);
                if(hit==null||hit.getDirection()!=face)continue;
                best=score;side=face;base=b;at=spot;
            }
        }
        return at!=null;
    }
    boolean tick()throws Exception{
        var p=mc.player;
        int count=Shopping.amount(mc,lamp);
        if(!p.isAlive()||mc.gameMode.getPlayerMode()!=net.minecraft.world.level.GameType.SURVIVAL)return stop("not survival");
        if(++ticks>360)return stop("timeout "+state);
        if(ticks<5)return false;
        switch(state){
            case 0 -> {
                if(home.house()!=0||home.d2(p.getX(),p.getZ())>1600||count!=1)return stop("not at orange home with one lamp");
                if(p.isInWater())return stop("choose dry platform");
                if(!choose())return stop("no stable surface");
                var inv=p.getInventory();
                for(int i=0;i<inv.items.size();i++)if(inv.items.get(i).is(lamp)){
                    if(i<9)inv.selected=i;
                    else mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId,i,inv.selected,ClickType.SWAP,p);
                    break;
                }
                stage(1);
            }
            case 1 -> {
                if(!p.getMainHandItem().is(lamp))return false;
                if(!Shopping.aim(mc,base,.5))return stop("support not in reach");
                stage(2);
            }
            case 2 -> {
                var hit=Shopping.pointed(mc,base);
                if(hit==null||hit.getDirection()!=side)return stop("wrong face");
                Tour.shot(label+"-item");
                mc.gameMode.useItemOn(p,mc.level,InteractionHand.MAIN_HAND,hit);
                p.swing(InteractionHand.MAIN_HAND);
                stage(3);
            }
            case 3 -> {
                if(count!=0||!mc.level.getBlockState(at).is(lamp.getBlock()))return false;
                if(!Shopping.aim(mc,at,.3))return stop("lamp not visible");
                stage(4);
            }
            case 4 -> {
                if(ticks<26)return false;
                Tour.shot(label+"-placed");
                stage(5);
            }
            case 5 -> {
                if(!mc.level.getBlockState(at).is(lamp.getBlock())){
                    mc.options.keyAttack.setDown(false);
                    stage(6);return false;
                }
                if(!Shopping.aim(mc,at,.32)||!p.getMainHandItem().isEmpty())return stop("lost lamp aim");
                mc.options.keyAttack.setDown(true);held++;
            }
            case 6 -> {
                mc.options.keyAttack.setDown(false);
                if(count!=1&&ticks>25){
                    if(walk==null){
                        // A falling item can roll past the block it came from.
                        var items=mc.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new AABB(at).inflate(5),e->e.getItem().is(lamp));
                        if(items.size()!=1)return false;
                        var drop=items.get(0).blockPosition();
                        Tour.log("walk to the visible drop at "+drop);
                        walk=new SurvivalWalk(Tour.dir.resolve(label+"-pickup.csv"));
                        walk.start("dropped item",drop,0,2);
                    }
                    var motion=walk.tick(mc);
                    if(motion==SurvivalWalk.State.BLOCKED)return stop("missed pickup");
                    if(motion==SurvivalWalk.State.ARRIVED&&ticks%20==0)walk=null;
                }
                if(count==1){
                    if(walk!=null)walk.stop(mc);
                    stage(7);
                }
            }
            case 7 -> {
                if(ticks<26)return false;
                if(held<5||count!=1||Shopping.coins(mc)!=coins||!mc.level.getBlockState(at).isAir())return stop("recovery mismatch");
                Tour.shot(label+"-recovered");
                success=true;return stop("recovered once, held="+held);
            }
        }
        return false;
    }
}
