package realm.kingdoms;

import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import realm.kingdoms.client.TradeScreen;
import realm.kingdoms.client.SurvivalWalk;
import static org.lwjgl.glfw.GLFW.*;

/** A customer drives a real counter and observes displayed reports. No server mutations. */
final class Shopping {
    final Minecraft mc;
    final String product,label;
    final int batches;
    final BlockPos pos;
    final Keeper keeper=new Keeper();
    int step,elapsed,frame,index,attempts;
    long start,expected;
    boolean success,opened,receipt;
    String status="new";
    Shopping(Minecraft mc,String[] cmd,Site city){
        this.mc=mc;product=cmd[5];batches=Integer.parseInt(cmd[6]);label=cmd[1];
        if(city.districts())pos=CityPlan.of(city).shops.stream().filter(p->p.profile().equals(cmd[4])).findFirst().orElseThrow().block(city);
        else {
            var b=Blueprint.forSite(city).beds.get(Integer.parseInt(cmd[4]));
            pos=city.at(b.jobX(),b.floor()+1,b.jobZ());
        }
    }
    static long coins(Minecraft mc){
        long sum=0;
        for(var s:mc.player.getInventory().items)if(Mint.standard(s))sum+=Wallet.value(Mint.metal(s))*s.getCount();
        return sum;
    }
    static int amount(Minecraft mc,Item item){
        return mc.player.getInventory().items.stream().filter(it->it.is(item)).mapToInt(ItemStack::getCount).sum();
    }
    static String bag(Minecraft mc){
        return " coins="+coins(mc)+" oak="+amount(mc,Items.OAK_LOG)+" wheat="+amount(mc,Items.WHEAT)+
                " lights="+amount(mc,Mint.decoration(7,0))+" hp="+mc.player.getHealth()+" food="+mc.player.getFoodData().getFoodLevel();
    }
    private Object field(String name)throws Exception{
        Field value=TradeScreen.class.getDeclaredField(name);value.setAccessible(true);return value.get(mc.screen);
    }
    private void key(int k){
        var screen=mc.screen;
        if(!screen.keyPressed(k,0,0))throw new AssertionError("Unaccepted input "+k);
        screen.keyReleased(k,0,0);
    }
    static boolean aim(Minecraft mc,BlockPos pos,double h){
        Vec3 eye=mc.player.getEyePosition();
        Vec3 q=new Vec3(pos.getX()+.5,pos.getY()+h,pos.getZ()+.5).subtract(eye);
        mc.player.setYRot((float)Math.toDegrees(Math.atan2(-q.x,q.z)));
        mc.player.setXRot((float)Math.toDegrees(Math.atan2(-q.y,q.horizontalDistance())));
        return pointed(mc,pos)!=null;
    }
    static BlockHitResult pointed(Minecraft mc,BlockPos pos){
        var hit=mc.player.pick(mc.gameMode.getPickRange(),1,false);
        if(hit instanceof BlockHitResult block&&hit.getType()==HitResult.Type.BLOCK&&block.getBlockPos().equals(pos))return block;
        return null;
    }
    static void freeHand(Minecraft mc){
        if(mc.player.getMainHandItem().isEmpty())return;
        for(int i=0;i<9;i++)if(mc.player.getInventory().items.get(i).isEmpty()){
            mc.player.getInventory().selected=i;return;
        }
    }
    /** Read the same assignment as the desk hint. Move with ordinary player
     * inputs and let the client send an entity interaction for that UUID. */
    static final class Keeper {
        private final SurvivalWalk walk=new SurvivalWalk(Tour.dir.resolve("shop-approach.csv"));
        private volatile UUID id;
        private int ticks;
        private BlockPos goal;
        void stop(Minecraft mc){walk.stop(mc);}
        boolean use(Minecraft mc,BlockPos desk){
            if(ticks++%20==0){
                var server=mc.getSingleplayerServer();
                var customer=mc.player.getUUID();
                server.execute(()->{
                    var player=server.getPlayerList().getPlayer(customer);
                    var counter=player==null?null:Counters.find(player,desk);
                    id=counter==null||counter.merchant()==null?null:counter.merchant().getUUID();
                });
            }
            var expected=id;var player=mc.player;
            for(var seller:mc.level.entitiesForRendering())if(seller.getUUID().equals(expected)){
                if(player.distanceToSqr(seller)<=9&&player.hasLineOfSight(seller)){
                    stop(mc);
                    player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,seller.getEyePosition());
                    mc.gameMode.interact(player,seller,InteractionHand.MAIN_HAND);
                    player.swing(InteractionHand.MAIN_HAND);
                    return true;
                }
                var at=seller.blockPosition();
                if(!at.equals(goal)||walk.state()!=SurvivalWalk.State.WALKING){
                    stop(mc);goal=at;walk.start("keeper",at,1,1);
                }
                walk.tick(mc);
                return false;
            }
            stop(mc);
            return false;
        }
    }
    void next(int n,String word){
        Tour.log("Sale "+label+" step="+step+" "+word+" "+bag(mc));
        status=word;step=n;elapsed=0;frame=Tour.frames;
    }
    boolean stop(String word)throws Exception{
        keeper.stop(mc);
        next(99,"FAILED "+word);
        Tour.shot(label+"-failed");
        if(mc.screen!=null)mc.screen.onClose();
        return true;
    }
    private boolean accepted(TradeView v){
        return v.status()==TradeStatus.BOUGHT||v.status()==TradeStatus.SOLD;
    }
    private boolean paid(TradeView v){
        return v.wallet()==expected&&coins(mc)==expected;
    }
    boolean tick()throws Exception{
        // Read the UI before the scripted input delay. These two observations
        // never advance a step, send an order or replace the checkout assertions.
        if(step==2&&!opened&&mc.screen instanceof TradeScreen){
            Tour.mark("open");opened=true;
        }
        if(step==4&&!receipt&&mc.screen instanceof TradeScreen&&(int)field("waiting")==0){
            var view=(TradeView)field("report");
            if(accepted(view)&&paid(view)){Tour.mark("receipt");receipt=true;}
        }
        ++elapsed;
        if(elapsed>1700||attempts>66)return stop("checkout timeout "+pos.toShortString());
        if(elapsed<8||Tour.frames<=frame+2)return false;
        var player=mc.player;
        switch(step){
            case 0 -> {
                freeHand(mc);
                if(!aim(mc,pos,.6)&&!aim(mc,pos,.32)&&!aim(mc,pos,.85))return stop("not in sight "+pos.toShortString()+" at "+player.position());
                if(attempts==0)Tour.shot(label+"-desk");
                next(1,"aim "+pos.toShortString()+" "+mc.level.getBlockState(pos));
            }
            case 1 -> {
                if(!keeper.use(mc,pos))return false;
                attempts++;
                Tour.mark("use");
                next(2,"use attempt "+attempts);
            }
            case 2 -> {
                if(mc.screen==null){
                    if(elapsed>400){
                        long day=mc.level.getDayTime()%24000;
                        var level=mc.getSingleplayerServer().overworld();
                        mc.getSingleplayerServer().execute(()->{
                            var staff=Counters.find(level.players().get(0),pos);
                            var person=staff==null?null:staff.merchant();
                            Tour.log("service wait at "+day+" "+pos+" "+(person==null?"vacant":person.blockPosition()+" resting="+person.isSleeping()));
                        });
                        Tour.mark("retry");next(1,"await staff");
                    }
                    return false;
                }
                if(!(mc.screen instanceof TradeScreen))return stop("unexpected UI "+mc.screen);
                TradeView v=(TradeView)field("report");
                index=-1;
                for(int i=0;i<v.rows().size();i++)if(v.rows().get(i).id().equals(product))index=i;
                if(index<0)return stop("unlisted "+product);
                var row=v.rows().get(index);
                var item=Goods.get(v.origin(),product);
                if(row.reason()!=TradeStatus.OK||row.left()<batches)return stop(row.toString());
                Tour.mark("quote");
                start=coins(mc);expected=start+(item.bid()?1:-1)*(long)batches*row.unit();
                int tab=item.bid()?1:item.kind()==Goods.Kind.BUY?0:2;
                for(int i=0;i<4&&(int)field("tab")!=tab;i++)key(GLFW_KEY_TAB);
                var list=(List<?>)field("choices");
                int slot=list.indexOf(index);
                if(slot<0)return stop("missing row "+product);
                for(int n=0;n<list.size()&&(int)field("selected")!=slot;n++)key(GLFW_KEY_DOWN);
                key(GLFW_KEY_HOME);
                for(int n=1;n<batches;n++)key(GLFW_KEY_RIGHT);
                if((int)field("lots")!=batches)return stop("batch count");
                key(GLFW_KEY_ENTER);next(3,"quote "+product+" x"+batches+" "+row+" expected "+expected);
            }
            case 3 -> {
                if(!(mc.screen instanceof TradeScreen)||((int)field("confirm"))<=0)return stop("confirmation");
                Tour.shot(label+"-confirm");Tour.mark("confirm");key(GLFW_KEY_ENTER);next(4,"confirm");
            }
            case 4 -> {
                if(!(mc.screen instanceof TradeScreen))return stop("counter ended");
                TradeView v=(TradeView)field("report");
                if((int)field("waiting")>0)return false;
                if(!accepted(v))return stop(v.status().toString());
                if(!paid(v))return false;
                Tour.mark("verified");next(5,"verified "+v.status());
            }
            case 5 -> {
                Tour.shot(label+"-receipt");
                if(product.equals("buy_wheat")){
                    for(int i=0;i<4&&(int)field("tab")!=3;i++)key(GLFW_KEY_TAB);
                    next(6,"route quote");return false;
                }
                key(GLFW_KEY_ESCAPE);success=true;next(8,"received");return true;
            }
            case 6 -> {
                Tour.shot(label+"-routes");
                var v=(TradeView)field("report");
                Tour.log("order "+v.routes().stream().filter(p->p.house()==7).findFirst());
                key(GLFW_KEY_ESCAPE);success=true;next(8,"received");return true;
            }
        }
        return false;
    }
}
