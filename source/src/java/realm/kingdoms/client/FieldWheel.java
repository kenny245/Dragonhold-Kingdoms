package realm.kingdoms.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.Army.*;
import static realm.kingdoms.MilitaryWire.*;
import static realm.kingdoms.client.WarRoom.words;

/** The transparent screen owns only the pointer. A short tap cycles companies
 * without opening a menu, aiming and confirmation stay in the world. */
@Mod.EventBusSubscriber(value=Dist.CLIENT,modid=Kingdoms.ID)
public final class FieldWheel extends Screen {
    private static KeyMapping key,toggle;
    static String binding(){return key.getTranslatedKeyMessage().getString();}
    private static int held,groups=1,post=-1,radius=WATCH_RADIUS;
    private static long session;
    private static int age;
    private static boolean cycling,waiting,conflictHint;
    private static Page roster;
    private static Task aiming,sent;
    private static String destination="";
    private final boolean hold;
    private int hover=-1;
    private boolean combine;
    private static final int GOLD=0xffffcf67,TEXT=0xffffefd4,OFF=0xffe1c1a5;
    private FieldWheel(boolean hold){super(Component.literal(words("command")));this.hold=hold;}
    static void registerKeys(RegisterKeyMappingsEvent event){
        key=new KeyMapping("key.dragonkingdoms.orders",GLFW.GLFW_KEY_V,"key.categories.dragonkingdoms");
        toggle=new KeyMapping("key.dragonkingdoms.orders_toggle",GLFW.GLFW_KEY_UNKNOWN,"key.categories.dragonkingdoms");
        event.register(key);event.register(toggle);
    }
    private static boolean active(Minecraft mc){
        return mc.level!=null&&mc.level.dimension()==Level.OVERWORLD&&mc.player!=null&&mc.player.isAlive()
            &&!mc.player.isSpectator()&&mc.isWindowActive()&&Chronicle.owner&&Chronicle.current!=null;
    }
    private static void say(String text){
        var p=Minecraft.getInstance().player;
        if(p!=null)p.displayClientMessage(Component.literal(text),true);
    }
    private static void read(){
        session=WarRoom.nonce();roster=null;waiting=false;age=0;
        MilitaryWire.send(Request.view(session,true,0,-1));
    }
    static void open(int one,int mask){
        var mc=Minecraft.getInstance();
        if(!active(mc)){say(words("state.DENIED"));return;}
        post=one;groups=mask;held=0;cycling=false;aiming=null;
        mc.setScreen(new FieldWheel(false));read();
    }
    private static void cancel(){
        var mc=Minecraft.getInstance();
        if(session!=0&&mc.getConnection()!=null)MilitaryWire.close(session);
        session=0;waiting=false;cycling=false;aiming=sent=null;destination="";held=0;roster=null;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        session=0;groups=1;post=-1;conflictHint=false;cancel();
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||key==null)return;
        var mc=Minecraft.getInstance();
        boolean tap=key.consumeClick(),click=toggle.consumeClick();
        while(key.consumeClick()){}
        while(toggle.consumeClick()){}
        // A missing roster or receipt must not lock the hotkey forever.
        // A timeout only dismisses the view. Never replay an issued order.
        if(session!=0&&(roster==null||waiting)&&++age>=120){
            say(words("timeout"));
            if(mc.screen instanceof FieldWheel wheel)wheel.onClose();else cancel();
            return;
        }
        if(mc.screen instanceof FieldWheel wheel){
            if(!active(mc))wheel.onClose();
            return;
        }
        if(mc.screen!=null||!active(mc)){
            if(session!=0&&(!waiting||!active(mc)))cancel();
            return;
        }
        if(waiting)return;
        if(tap||click){
            var mapping=tap?key:toggle;
            if(!conflictHint)for(var other:mc.options.keyMappings)if(other!=mapping&&mapping.same(other)){
                conflictHint=true;say(words("conflict"));break;
            }
            if(aiming!=null){submit(aiming,true);return;}
            if(click){open(post,groups);return;}
            held=1;cycling=false;read();
        }
        if(held<=0)return;
        if(!key.isDown()){
            held=0;cycling=true;
            if(roster!=null)cycle();
        }else if(++held>=6){
            held=0;mc.setScreen(new FieldWheel(true));
        }
    }
    private static void cycle(){
        cycling=false;post=-1;
        int start=groups==0?-1:Integer.numberOfTrailingZeros(groups);
        for(int i=1;i<=GROUPS;i++){
            int at=(start+i)%GROUPS;
            int count=roster.groups().get(at).nearby();
            if(count>0){groups=1<<at;say(words("selected",words("group",at+1),count));cancel();return;}
        }
        say(words("state.OUTSIDE"));cancel();
    }
    static void receive(Page page){
        if(page.id()!=session)return;
        roster=page;
        if(waiting){
            String why=page.result()==State.READY?"":words("state."+page.result());
            // A spoken acknowledgement is not an arrival report.
            if(sent!=null&&page.heard()>0&&page.heard()==page.requested()&&page.result()==State.READY)
                why=words("answer."+sent,destination);
            say(page.requested()==0?why:words("heard",page.number(),page.heard(),page.requested(),page.name(),why));
            cancel();
        }else if(cycling)cycle();
    }
    private record Aim(int entity,BlockPos block,String title){}
    private static Aim aim(){
        var mc=Minecraft.getInstance();var p=mc.player;
        var from=p.getEyePosition();var ray=p.getViewVector(1).scale(RANGE);
        var hit=p.pick(RANGE,1,false);
        var target=ProjectileUtil.getEntityHitResult(p,from,from.add(ray),p.getBoundingBox().expandTowards(ray).inflate(1),
            e->e instanceof LivingEntity&&e.isAlive()&&!e.isSpectator()&&!e.isInvisibleTo(p),
            hit.getType()==HitResult.Type.MISS?RANGE*RANGE:from.distanceToSqr(hit.getLocation()));
        if(target!=null){
            var person=target.getEntity();
            return new Aim(person.getId(),person.blockPosition(),person.getName().getString());
        }
        if(roster!=null&&roster.members().stream().anyMatch(m->chosen(m)&&
                realm.kingdoms.WarMounts.branch(m.post(),m.role(),realm.kingdoms.WarMounts.ice())==realm.kingdoms.WarMounts.Branch.MARINE)){
            var surface=p.pick(RANGE,1,true);
            if(surface instanceof BlockHitResult water&&surface.getType()==HitResult.Type.BLOCK&&
                p.level().getFluidState(water.getBlockPos()).is(net.minecraft.tags.FluidTags.WATER))hit=surface;
        }
        if(hit instanceof BlockHitResult b&&hit.getType()==HitResult.Type.BLOCK){
            var at=b.getBlockPos().relative(b.getDirection());
            return new Aim(-1,at,at.getX()+"  "+at.getY()+"  "+at.getZ());
        }
        return new Aim(-1,null,words("wrong"));
    }
    private static boolean chosen(Member m){
        return post>=0?m.post()==post:m.group()>0&&(groups&(1<<(m.group()-1)))!=0;
    }
    private static int count(){
        if(roster==null)return 0;
        int n=0;
        for(var m:roster.members())if(chosen(m)&&m.eligibility()==State.READY)n++;
        return n;
    }
    private static void submit(Task task,boolean confirm){
        var mc=Minecraft.getInstance();
        if(!active(mc)||roster==null||waiting||task==null){cancel();mc.setScreen(null);return;}
        var where=aim();var point=where.block;
        if(task==Task.HOLD||task==Task.FOLLOW||task==Task.RELEASE)point=mc.player.blockPosition();
        if(task==Task.RETREAT&&groups!=0){
            var s=roster.groups().get(Integer.numberOfTrailingZeros(groups));
            if(s.setBase())point=BlockPos.of(s.base());
        }
        boolean person=task==Task.ATTACK||task==Task.PROTECT;
        if(!confirm&&(person||task==Task.MOVE||task==Task.ENGAGE||task==Task.FORM||task==Task.RETREAT&&point==null)){
            aiming=task;mc.setScreen(null);return;
        }
        if(point==null||person&&where.entity<0){say(words("state.INVALID"));cancel();mc.setScreen(null);return;}
        int facing=mc.player.getDirection().get2DDataValue();
        sent=task;destination=task==Task.MOVE?point.toShortString():where.title;
        waiting=true;age=0;aiming=null;mc.setScreen(null);
        MilitaryWire.send(new Request(session,roster.token(),Action.FIELD,true,0,where.entity,post,groups,task.ordinal(),
            point,facing,radius));
    }
    @SubscribeEvent public static void overlay(RenderGuiEvent.Post event){
        if(aiming==null)return;
        var mc=Minecraft.getInstance();
        if(!active(mc)||mc.screen!=null)return;
        var g=event.getGuiGraphics();var at=aim();
        int x=mc.getWindow().getGuiScaledWidth()/2,y=mc.getWindow().getGuiScaledHeight()/2;
        label(g,mc,words("task."+aiming)+"  ·  "+at.title+"  ·  "+words("radius",radius),x,y+22,260,GOLD);
        label(g,mc,words("aim"),x,y+39,280,TEXT);
    }
    @SubscribeEvent public static void marker(RenderLivingEvent.Post<?,?> event){
        if(roster==null||session==0)return;
        var mc=Minecraft.getInstance();
        if(!active(mc)||!(mc.screen instanceof FieldWheel)&&aiming==null)return;
        for(var m:roster.members())if(m.entity()==event.getEntity().getId()&&chosen(m)){
            var g=event.getPoseStack();g.pushPose();
            g.translate(0,event.getEntity().getBbHeight()+.66,0);
            g.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());g.scale(-.028f,-.028f,.028f);
            String label="◆ "+m.group()+" · "+m.post();
            mc.font.drawInBatch(label,-mc.font.width(label)/2f,0,GOLD,false,g.last().pose(),event.getMultiBufferSource(),
                Font.DisplayMode.NORMAL,0xa62c211a,event.getPackedLight());
            g.popPose();return;
        }
    }

    private static void label(GuiGraphics g,Minecraft mc,String title,int x,int y,int w,int color){
        int size=Math.min(w,mc.getWindow().getGuiScaledWidth()-8);
        float zoom=Math.min(1,(size-5f)/Math.max(1,mc.font.width(title)));
        g.fill(x-size/2,y-3,x+size/2,y+11,0xca20170f);
        var pose=g.pose();pose.pushPose();pose.translate(x,y+4,0);pose.scale(zoom,zoom,1);
        g.drawString(mc.font,title,-mc.font.width(title)/2,-4,color,true);pose.popPose();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){cancel();minecraft.setScreen(null);}
    private int cell(){return Math.min(44,(width-12)/11);}
    private int bar(){return width/2-cell()*11/2;}
    private void choose(int entry){
        if(entry==9){combine=!combine;return;}
        if(entry==8){
            int id=aim().entity;
            if(roster!=null)for(var m:roster.members())if(m.entity()==id){
                post=m.post();groups=0;return;
            }
            say(words("state.INVALID"));return;
        }
        post=-1;
        if(entry==10){groups=255;return;}
        if(entry<0||entry>=GROUPS)return;
        groups=combine||hasShiftDown()?groups^(1<<entry):1<<entry;
    }
    private static String strip(int i){
        if(i==8)return words("focus");
        if(i==9)return words("multi");
        if(i==10)return words("all");
        return (i+1)+" · "+(roster==null?"…":roster.groups().get(i).nearby());
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float dt){
        if(!active(minecraft))return;
        // Leave the survival HUD visible, including armour, food and the hotbar.
        int cx=width/2,cy=height/2-10;
        int rx=Math.min(132,width/2-40),ry=Math.min(108,height/2-61);
        for(int i=0;i<11;i++){
            boolean on=i==8?post>=0:i==9?combine:i==10?groups==255:(groups&(1<<i))!=0;
            int x=bar()+cell()*i;
            label(g,minecraft,strip(i),x+cell()/2,9,cell()-1,on?GOLD:TEXT);
            if(on)g.fill(x+1,20,x+cell()-1,22,GOLD);
        }
        String selected="#"+post;
        if(post<0){
            var names=new StringJoiner("+");
            for(int i=0;i<GROUPS;i++)if((groups&(1<<i))!=0)names.add(""+(i+1));
            selected="["+names+"]";
        }
        var caption=roster==null?words("waiting"):roster.result()==State.DENIED?words("state.DENIED"):
            words("selected",selected,count())+"   ·   "+words("radius",radius);
        label(g,minecraft,caption,cx,28,269,TEXT);
        hover=-1;
        double dx=(mouseX-cx)/(double)rx,dy=(mouseY-cy)/(double)ry;
        if(mouseY>39&&mouseY<height-66&&dx*dx+dy*dy>.16){
            double angle=Math.atan2(dx,-dy);
            hover=Math.floorMod((int)Math.round(angle*9/(2*Math.PI)),9);
        }
        // Pixel ticks leave the line of sight between orders open.
        for(int i=0;i<108;i++){
            double angle=i*2*Math.PI/108;
            int x=cx+(int)Math.round(Math.sin(angle)*rx*.77),y=cy-(int)Math.round(Math.cos(angle)*ry*.77);
            boolean edge=i%12==6,chosen=(i+6)/12%9==hover;
            int dot=edge?4:chosen?3:2;
            OakTheme.fillRect(g,x-dot/2,y-dot/2,dot,dot,edge?OakTheme.COPPER:chosen?GOLD:0xbef5dbb4);
        }
        for(int i=0;i<9;i++){
            double angle=i*2*Math.PI/9;
            int x=cx+(int)Math.round(Math.sin(angle)*rx),y=cy-(int)Math.round(Math.cos(angle)*ry);
            boolean hot=i==hover;
            if(hot)g.fill(x-32,y-9,x+32,y+9,0xc5d49d50);
            label(g,minecraft,(i+1)+" "+words("task."+Task.values()[i]),x,y-4,61,hot?GOLD:TEXT);
        }
        label(g,minecraft,words("cancel"),cx,cy-5,Math.min(118,rx),OFF);
        int target=Math.min(202,(width-16)/3);
        int help=Math.min(300,width-16-target);
        label(g,minecraft,aim().title,cx-help/2-2,height-61,target,GOLD);
        label(g,minecraft,words("send"),cx+target/2+2,height-61,help,TEXT);
    }
    private void release(){
        if(!minecraft.isWindowActive()||hover<0)onClose();
        else submit(Task.values()[hover],false);
    }
    @Override public boolean keyReleased(int code,int scan,int mods){
        if(hold&&key.matches(code,scan)){release();return true;}
        return super.keyReleased(code,scan,mods);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(hold&&key.matchesMouse(button)){release();return true;}
        return super.mouseReleased(x,y,button);
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(code>=GLFW.GLFW_KEY_1&&code<=GLFW.GLFW_KEY_9){
            int i=code-GLFW.GLFW_KEY_1;
            if(hasShiftDown()){choose(i);return true;}
            submit(Task.values()[i],false);return true;
        }
        if(code==GLFW.GLFW_KEY_TAB){
            int at=groups==0?0:Integer.numberOfTrailingZeros(groups);
            choose(Math.floorMod(at+(hasShiftDown()?-1:1),GROUPS));return true;
        }
        if(toggle.matches(code,scan)){onClose();return true;}
        return super.keyPressed(code,scan,mods);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==1){onClose();return true;}
        if(button!=0)return false;
        if(y<25&&x>=bar()&&x<bar()+11*cell()){choose((int)(x-bar())/cell());return true;}
        release();return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double amount){
        radius=Math.max(3,Math.min(24,radius+(amount>0?1:-1)));return true;
    }
}
