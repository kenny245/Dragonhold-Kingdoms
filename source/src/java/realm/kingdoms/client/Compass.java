package realm.kingdoms.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.List;
import realm.kingdoms.*;
import realm.kingdoms.StreetGuide.Stop;
import static realm.kingdoms.client.AtlasNames.*;

@Mod.EventBusSubscriber(value=Dist.CLIENT,modid=Kingdoms.ID)
public final class Compass {
    static KeyMapping key,inspect;
    // 0..32 are Gazette sites, 64..96 are client-only district bearings.
    // FrontierBook and Standing keep their original 128 + town id convention.
    private static final int DISTRICT=64,WAYPOINT=63;
    private static BlockPos waypoint;
    private static String waypointName="";
    static void point(BlockPos pos,String name){
        clear();waypoint=pos.immutable();waypointName=name;target=WAYPOINT;
    }
    static void moveKeeper(BlockPos position){if(target==WAYPOINT)waypoint=position;}
    public static int target=-1;
    static int last=-1;
    static final int GOLD=0xfff4cc79,IVORY=0xfff5e7c8;
    private static StreetMap streets;
    private static StreetMap.Route route;
    private static BlockPos cachedAim;
    private static boolean joining,nearKeeper;
    private static List<Stop> itinerary=List.of();
    private static int leg;
    private static Site local;
    private static List<Stop> gates=List.of();
    private static Stop entered;

    @Mod.EventBusSubscriber(value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD,modid=Kingdoms.ID)
    public static final class Setup {
        @SubscribeEvent public static void ready(RegisterKeyMappingsEvent event){
            key=new KeyMapping("key.dragonkingdoms.atlas",GLFW.GLFW_KEY_J,"key.categories.dragonkingdoms");
            event.register(key);
            inspect=new KeyMapping("key.dragonkingdoms.inspect",GLFW.GLFW_KEY_K,"key.categories.dragonkingdoms");
            event.register(inspect);
            FieldWheel.registerKeys(event);
        }
    }
    @SubscribeEvent public static void depotOrder(ScreenEvent.MouseButtonPressed.Pre event){
        if(event.getButton()!=GLFW.GLFW_MOUSE_BUTTON_RIGHT||!Screen.hasShiftDown()||
            !(event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen screen))return;
        var slot=screen.getSlotUnderMouse();
        if(slot==null||slot.index<0||slot.index>=54||slot.index%9!=8||!screen.getMenu().getCarried().isEmpty())return;
        var tag=slot.getItem().getTag();
        if(tag==null||!tag.contains("DragonholdAction")||tag.getLong("DragonholdOrder")==0)return;
        int action=tag.getInt("DragonholdAction");
        if(action<0||action>=CivicWire.DepotAct.values().length)return;
        event.setCanceled(true);
        CivicWire.request(new CivicWire.DepotRequest(screen.getMenu().containerId,
            tag.getLong("DragonholdOrder"),CivicWire.DepotAct.values()[action]));
    }
    @SubscribeEvent public static void eggTooltip(net.minecraftforge.event.entity.player.ItemTooltipEvent event){
        var care=EggCare.of(event.getItemStack().getItem());
        if(care!=null)event.getToolTip().add(care.tip().copy().withStyle(net.minecraft.ChatFormatting.AQUA));
    }
    static void clear(){
        target=-1;waypoint=null;waypointName="";
        forgetStreet();
    }
    private static void forgetStreet(){
        ShopTrail.clear();cachedAim=null;nearKeeper=joining=false;route=null;streets=null;itinerary=List.of();leg=0;
    }
    private static void reset(){
        clear();ShopTrail.reset();Planner.reset();last=-1;local=null;gates=List.of();entered=null;
        Gazette.client=null;Reputation.currentBook=null;Chronicle.resetAtlas();TradeView.incoming=null;
        Chronicle.owner=false;Chronicle.launch=Expanse.Launch.UNSIGNED;FrontierBook.reset();
    }
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event){reset();Chronicle.mail.reset();Accession.invitation=null;}
    @SubscribeEvent public static void unload(LevelEvent.Unload event){
        if(event.getLevel() instanceof ClientLevel)reset();
    }
    private static void arrivalGate(Gazette issue,BlockPos p){
        if(local!=null&&(!local.equals(issue.find(local.key()))||!StreetMap.nearby(local,p))){
            local=null;gates=List.of();entered=null;
        }
        if(local==null)for(var s:issue.chart()){
            if(s.house()==0||!issue.known(s)||!StreetMap.nearby(s,p))continue;
            local=s;
            gates=StreetGuide.gates(s);
            break;
        }
        for(var gate:gates)if(Math.abs(gate.feet().getY()-p.getY())<5&&p.distSqr(gate.feet())<=81){
            entered=gate;
            break;
        }
    }
    static Stop returnGate(StreetMap map,BlockPos p){
        var fallback=map.site.equals(local)&&entered!=null?entered:
            StreetMap.nearby(map.site,p)?map.gate(p):map.stops.get(0);
        return map.bestLandGate(p,fallback);
    }
    static StreetMap active(Site s){return streets!=null&&streets.site.equals(s)?streets:null;}
    static Stop tracked(Site s){return active(s)!=null?route.stop:null;}
    static boolean touring(){return itinerary.size()>1;}
    static void follow(StreetMap map,List<Stop> trip){
        if(trip.isEmpty())return;
        leg=0;streets=map;itinerary=trip;target=DISTRICT+map.site.key();
        route=map.new Route(trip.get(0));
        cachedAim=null;nearKeeper=joining=false;ShopTrail.selected(map.site,route.stop);
    }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||key==null)return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return;
        var open=Accession.invitation;
        if(open!=null){
            if(open.ticket()==0||mc.screen==null||mc.screen instanceof FoundingScreen){
                FoundingScreen.show(open.ticket(),open.ice(),open.mask());
                if(open.ticket()==0)Accession.invitation=null;
            }
            if(open.ticket()!=0)return;
        }
        CourtMail.update(mc);
        ShopTrail.tick(mc,Gazette.client);
        boolean overworld=mc.level.dimension()==Level.OVERWORLD;
        var issue=Gazette.client;
        if(!overworld){
            if(issue!=null||target>=0||Reputation.currentBook!=null||Chronicle.current!=null)reset();
            if(mc.screen instanceof Almanac||mc.screen instanceof FrontierBook||mc.screen instanceof Council||
               mc.screen instanceof NobleDrawer||mc.screen instanceof Standing||mc.screen instanceof TradeRoads||mc.screen instanceof YardBook)mc.setScreen(null);
        }else if(issue!=null)arrivalGate(issue,mc.player.blockPosition());
        while(inspect.consumeClick()){
            if(mc.screen==null&&overworld){
                if(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit&&
                    hit.getEntity() instanceof net.minecraft.world.entity.LivingEntity v&&mc.player.distanceToSqr(v)<=36)
                    ParleyWire.look(v.getId(),v.getUUID());
                else if(FieldOutline.walking())FieldOutline.moveToAim(mc);
            }
        }
        while(key.consumeClick()){
            if(mc.screen!=null)continue;
            if(Screen.hasAltDown()&&Chronicle.mail.connected()){
                CourtMail.shortcut(mc);continue;
            }
            if(!overworld||issue==null){
                mc.player.displayClientMessage(Component.literal(tr("pending")),true);
                continue;
            }
            if(FieldOutline.walking()){
                turn();
                if(Screen.hasShiftDown()){
                    FieldOutline.clearWalk();
                    mc.player.displayClientMessage(Component.literal(PaperScreen.word("works.walk_cancelled")),true);
                }else Planner.resumeWalk();
                continue;
            }
            openAtlas(mc);
        }
        if(streets!=null&&target!=DISTRICT+streets.site.key())forgetStreet();
        if(!overworld||target<0||issue==null)return;
        if(streets!=null&&!streets.site.equals(issue.find(streets.site.key()))){clear();return;}
        if(route!=null&&route.stop.counter()&&!touring()){
            route=ShopTrail.update(streets,route,mc);
            if(route==null){clear();return;}
        }
        if(route!=null){
            // Collision, detour state and line of sight belong to client
            // ticks. High refresh rates should not do additional world work.
            var trace=route.from(mc.player.blockPosition());
            joining=trace.approach();
            if(route.stop.entrance())streets.exits.refresh(mc.level,mc.player.tickCount,streets.stops);
            cachedAim=ShopTrail.aim(mc,trace.aim());
            nearKeeper=ShopTrail.close(mc);
            if(ShopTrail.following())return;
        }
        if(target==WAYPOINT&&ShopTrail.following()&&waypoint!=null){
            cachedAim=ShopTrail.aim(mc,waypoint);nearKeeper=ShopTrail.close(mc);return;
        }
        BlockPos goal=goal();
        if(goal==null){
            if(target<128||Chronicle.current!=null)clear();
            return;
        }
        // An expedition can still relocate before the workers confirm the site.
        if(target>=128&&!Chronicle.current.town(target-128).surveyed)return;
        double horizontal=Math.hypot(goal.getX()+.5-mc.player.getX(),goal.getZ()+.5-mc.player.getZ());
        double vertical=Math.abs(mc.player.getY()-goal.getY());
        Site site=issue.find(target);
        boolean district=site!=null&&site.districts();
        if(route!=null&&ShopTrail.blocked()&&!nearKeeper)return;
        boolean reached=target==WAYPOINT?horizontal<3&&vertical<4:route==null?horizontal<13&&vertical<(district?5:28):horizontal<=1.65&&vertical<=1.25;
        if(!reached)return;
        String message=tr("received",destination());
        if(site!=null&&site.house()!=0&&issue.known(site))
            message=tr("arrived",place(site),key.getTranslatedKeyMessage().getString());
        if(route!=null&&route.stop.counter()){
            if(!touring()&&ShopTrail.arrive(streets.site,route.stop))return;
            var p=route.stop.block();
            message=tr("check.counter",stop(streets.site,route.stop),p.getX(),p.getY(),p.getZ());
        }
        mc.player.displayClientMessage(Component.literal("§6◆ §f"+message),true);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(),1.15f,.55f));
        if(streets!=null&&++leg<itinerary.size()){
            route=streets.new Route(itinerary.get(leg));
            cachedAim=null;nearKeeper=joining=false;ShopTrail.selected(streets.site,route.stop);
        }
        else clear();
    }
    public static Site outpost(Expanse.Town t){
        var a=new Site(t.builder,0,t.x,t.base<0?t.y+1:t.base,t.z,t.azimuth);
        var p=a.at(0,0,t.made>=5?24:1);
        return new Site(0,0,p.getX(),p.getY(),p.getZ(),0);
    }
    private static BlockPos goal(){
        if(target==WAYPOINT)return waypoint;
        if(target>=128){
            var report=Chronicle.current;
            var t=report==null?null:report.town(target-128);
            return t==null?null:outpost(t).waypoint();
        }
        if(target>=DISTRICT)return route==null?null:route.destination;
        var site=Gazette.client==null?null:Gazette.client.find(target);
        return site==null?null:site.waypoint();
    }
    static String destination(){
        if(target==WAYPOINT)return waypointName;
        if(target>=128){
            var m=Chronicle.current;
            var t=m==null?null:m.town(target-128);
            return t==null?"":t.name;
        }
        if(target>=DISTRICT&&route!=null)return place(streets.site)+" / "+stop(streets.site,route.stop);
        var s=Gazette.client==null?null:Gazette.client.find(target);
        return s==null?"":place(s);
    }
    static void openAtlas(Minecraft mc){
        var issue=Gazette.client;
        if(mc.player==null||mc.level==null||mc.level.dimension()!=Level.OVERWORLD||issue==null){
            if(mc.player!=null)mc.player.displayClientMessage(Component.literal(tr("pending")),true);
            return;
        }
        turn();
        if(issue.chart().isEmpty()){
            mc.setScreen(new net.minecraft.client.gui.screens.AlertScreen(()->mc.setScreen(null),
                Component.literal(tr("unavailable")),Component.literal(restriction(issue))));
        }else{
            if(local!=null)last=local.house();
            if(Screen.hasShiftDown())mc.setScreen(new Almanac(issue,local));
            else mc.setScreen(new Regency(issue,local));
        }
    }
    static void turn(){
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN,1.18f,.55f));
    }
    static int distance(Site s){return distance(s.waypoint());}
    static int distance(BlockPos q){
        var p=Minecraft.getInstance().player;
        return p==null?0:(int)Math.round(Math.hypot(q.getX()+.5-p.getX(),q.getZ()+.5-p.getZ()));
    }
    static double angle(BlockPos q){
        var p=Minecraft.getInstance().player;
        return p==null?0:Math.toDegrees(Math.atan2(p.getX()-q.getX()-.5,q.getZ()+.5-p.getZ()));
    }
    static String direction(BlockPos point){
        return tr("direction."+Math.floorMod((int)Math.round(angle(point)/45),8));
    }
    static BlockPos bearing(){
        if(route==null||streets==null||target!=DISTRICT+streets.site.key())return goal();
        return cachedAim!=null?cachedAim:route.destination;
    }
    @SubscribeEvent public static void ribbon(RenderGuiEvent.Post event){
        CourtMail.popup(event.getGuiGraphics());
        if(target<0||Gazette.client==null)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||mc.screen!=null||mc.options.hideGui||mc.options.renderDebug||mc.level.dimension()!=Level.OVERWORLD)return;
        var pin=goal();
        if(pin==null)return;
        String caption=destination(),detail="";
        if(target>=DISTRICT&&target<128&&route!=null){
            pin=bearing();
            int dy=pin.getY()-mc.player.getBlockY();
            String rise=Math.abs(dy)<2?"":"  "+tr(dy>0?"up":"down",Math.abs(dy));
            detail=tr("compass",tr(joining?"join":"trail"),direction(pin),tr("blocks",distance(pin)))+rise;
            if(route.stop.counter()&&!touring()){
                var status=ShopTrail.title(streets.site,route.stop);
                if(!status.isEmpty())caption=stop(streets.site,route.stop)+" · "+status;
                if(nearKeeper)detail=tr("shop.interact",inspect.getTranslatedKeyMessage().getString());
            }
            if(route.stop.entrance())caption=stop(streets.site,route.stop)+" · "+tr(streets.exits.get(route.stop).key());
            if(ShopTrail.blocked()&&!nearKeeper)detail=tr("trail.blocked");
            if(touring())caption=(leg+1)+"/"+itinerary.size()+"  "+caption;
        }else if(target==WAYPOINT&&ShopTrail.following()){
            if(cachedAim!=null)pin=cachedAim;
            detail=nearKeeper?tr("shop.interact",inspect.getTranslatedKeyMessage().getString()):ShopTrail.blocked()?tr("trail.blocked"):
                tr("compass",tr("trail"),direction(pin),tr("blocks",distance(pin)));
        }else caption=tr("compass",caption,direction(pin),tr("blocks",distance(pin)));
        double diff=Mth.wrapDegrees(angle(pin)-mc.player.getYRot());
        GuiGraphics g=event.getGuiGraphics();
        int x=mc.getWindow().getGuiScaledWidth()/2,y=9;
        int wanted=Math.max(mc.font.width(caption),mc.font.width(detail));
        float scale=Math.min(1f,(2*x-32f)/Math.max(1,wanted));
        int w=Math.max(60,Math.round(wanted*scale/2)+10);
        int baseline=y+(detail.isEmpty()?11:22);
        OakTheme.hudPlaque(g,x-w-1,y-3,x+w+1,baseline+4);
        g.fill(x-w+1,baseline,x+w-1,baseline+1,0xffb57b42);
        for(int k=-4;k<=4;k++)g.fill(x+k*13,baseline,x+k*13+1,baseline+(k==0?4:2),IVORY);
        int bearing=(int)(x+Mth.clamp(diff/90,-1,1)*(w-4));
        if(!ShopTrail.blocked()||nearKeeper)for(int j=-2;j<=2;j++)g.fill(bearing-2+Math.abs(j),baseline+j,bearing+3-Math.abs(j),baseline+j+1,OakTheme.COPPER_HI);
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(scale,scale,1);
        g.drawCenteredString(mc.font,caption,0,0,IVORY);
        if(!detail.isEmpty())g.drawCenteredString(mc.font,detail,0,11,GOLD);
        g.pose().popPose();
        if(Math.abs(diff)>91)g.drawString(mc.font,diff>0?">":"<",x+(diff>0?w-6:-w+2),y,GOLD);
    }
}
