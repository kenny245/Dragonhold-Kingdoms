package realm.kingdoms.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.ParleyWire.*;

/** Keep the actual world visible, including departures and interruptions. */
public final class Conversation extends PaperScreen {
    private Page page;
    private Act waiting;
    private int age,slot,count=1,section,textPage;
    private boolean leaving;
    private final LivingEntity person;
    private Regency back;
    private static String talk(String key,Object... args){return word("talk."+key,args);}
    private Conversation(Page page,LivingEntity person){
        super(talk("title"));this.page=page;this.person=person;
        slot=Minecraft.getInstance().player.getInventory().selected;
    }
    public static void receive(Page page){
        var mc=Minecraft.getInstance();
        if(mc.player==null||!mc.player.isAlive()||mc.level==null||mc.level.dimension()!=Level.OVERWORLD)return;
        if(page.from()==page.session()){
            if(mc.screen instanceof Conversation c&&c.page.session()==page.session()&&c.page.person().equals(page.person())){
                c.page=page;c.age=c.section=c.textPage=0;c.waiting=null;c.clearFocus();
                if(page.reply()==Reply.AWAY)c.onClose();
            }
            return;
        }
        if(!(mc.level.getEntity(page.entity()) instanceof LivingEntity person)||!person.getUUID().equals(page.person()))return;
        boolean ready=mc.screen==null&&page.from()==0||mc.screen instanceof TradeScreen s&&s.switching(page.from())||
            mc.screen instanceof Conversation c&&c.waiting==Act.LOOK&&c.person==person;
        if(mc.screen instanceof Regency desk&&desk.expects(page.entity())){
            var conversation=new Conversation(page,person);conversation.back=desk;
            mc.setScreen(conversation);
        }else if(ready)mc.setScreen(new Conversation(page,person));else ask(page,Act.CLOSE,0,1);
    }
    boolean shopping(){return waiting==Act.SHOP;}
    private boolean near(){
        return minecraft.player!=null&&minecraft.player.isAlive()&&minecraft.level!=null&&minecraft.level.dimension()==Level.OVERWORLD
            &&minecraft.level.getEntity(page.entity())==person&&person.isAlive()&&minecraft.player.distanceToSqr(person)<=36
            &&minecraft.player.hasLineOfSight(person);
    }
    @Override protected void init(){
        super.init();
        if(leaving){
            leaving=false;waiting=Act.LOOK;age=0;
            if(near())look(person.getId(),person.getUUID());
        }
    }
    @Override public void onClose(){minecraft.setScreen(back);}
    @Override public void removed(){
        if(minecraft.player!=null&&minecraft.player.connection.getConnection().isConnected())ask(page,Act.CLOSE,0,1);
    }
    @Override public void tick(){
        if(!near()||++age>=(waiting==null?600:120)){onClose();return;}
        if((person.isSleeping()&&page.reply()!=Reply.ASLEEP)||person.hurtTime>0&&page.reply()!=Reply.UNSAFE)onClose();
    }
    // Generated residents may already carry "name · profession" in their
    // display name. Retain the unmodified entity name for checks and tags.
    static String nameOnly(String display,String job){
        display=net.minecraft.ChatFormatting.stripFormatting(display);
        int end=display.lastIndexOf('·');
        if(end>0&&display.substring(end+1).strip().equalsIgnoreCase(job))return display.substring(0,end).strip();
        return display;
    }
    static String role(LivingEntity person){
        if(person.isBaby())return talk("child");
        if(person instanceof Human r&&r.guard())return talk("guard."+r.duty());
        if(person instanceof Human p&&p.crew())return talk("pioneer."+p.role());
        if(person instanceof Villager v){
            var id=BuiltInRegistries.VILLAGER_PROFESSION.getKey(v.getVillagerData().getProfession());
            String key="entity.minecraft.villager."+id.getPath();
            if(I18n.exists(key))return I18n.get(key);
        }
        return talk("resident");
    }
    private ItemStack item(){return minecraft.player.getInventory().getItem(slot);}
    private void step(int direction){
        for(int i=1;i<=36;i++){
            int candidate=Math.floorMod(slot+direction*i,36);
            if(!minecraft.player.getInventory().getItem(candidate).isEmpty()){slot=candidate;count=1;return;}
        }
    }
    private void change(int delta){count=Math.max(1,Math.min(Math.min(64,item().getCount()),count+delta));}
    private void request(Act act){
        if(waiting!=null)return;
        waiting=act;age=0;clearFocus();ask(page,act,slot,count);
    }
    private String itemName(int id){return id<=0?"":new ItemStack(Item.byId(id)).getHoverName().getString();}
    private String speech(){
        if(waiting!=null)return talk("waiting");
        String key=page.reply().name().toLowerCase(Locale.ROOT);
        String answer=talk("reply."+key,page.count(),itemName(page.given()),itemName(page.received()));
        if(page.reply()==Reply.GREET&&page.receipt()!=0)answer=talk("thanks",page.receipt());
        if(page.reply()==Reply.HELP||page.reply()==Reply.RELAY||page.reply()==Reply.WORK||page.reply()==Reply.NEWS||page.reply()==Reply.FAMILY||page.reply()==Reply.GREET){
            if(!page.story().isBlank())answer=page.reply()==Reply.GREET&&page.receipt()!=0?answer+" "+page.story():page.story();
        }
        if(page.receipt()!=0&&page.reply()!=Reply.GREET)answer+="  "+talk("receipt",page.receipt());
        return answer;
    }
    private int n;
    private void option(GuiGraphics g,String name,Runnable choose){
        int col=n%2,row=n/2;n++;
        button(g,318+col*102,158+row*25,98,21,name,false,waiting==null?choose:null);
    }
    private void offer(GuiGraphics g,Act action){option(g,talk("act."+action.name().toLowerCase(Locale.ROOT)),()->request(action));}
    private void actions(GuiGraphics g){
        n=0;
        if(page.reply()==Reply.ASLEEP||page.reply()==Reply.FORBIDDEN||page.reply()==Reply.UNSAFE||
           page.reply()==Reply.EXPIRED||page.reply()==Reply.AWAY){
            option(g,talk("leave"),this::onClose);return;
        }
        if(page.pending()){
            offer(g,Act.CONFIRM);option(g,talk("cancel"),()->request(Act.NEWS));return;
        }
        switch(section){
            case 0->{
                offer(g,Act.WORK);offer(g,Act.NEWS);
                option(g,talk("chat"),()->section=1);option(g,talk("exchange"),()->section=2);
                if(page.has(TRADE))offer(g,Act.SHOP);
                if(page.has(ORDERS)&&Chronicle.current!=null)option(g,talk("build"),()->{
                    leaving=true;Planner.open(this,person.blockPosition());
                });
                if(page.has(GUARD)&&page.has(ORDERS))option(g,talk("command"),()->{
                    leaving=true;WarRoom.open(this,person.getId(),page.site());
                });
                if(page.has(CIVIL)&&page.has(ORDERS))option(g,talk("duty"),()->section=3);
            }
            case 1->{
                offer(g,Act.CHAT);offer(g,Act.COMFORT);offer(g,Act.PRAISE);offer(g,Act.SCOLD);offer(g,Act.FAMILY);offer(g,Act.HELP);
            }
            case 2->{
                option(g,talk("prev"),()->step(-1));option(g,talk("next"),()->step(1));
                option(g,talk("less"),()->change(-1));option(g,talk("more"),()->change(1));
                offer(g,Act.GIFT);offer(g,Act.SWAP);
                if(page.has(HURT))offer(g,Act.HEAL);
                if(page.has(ORDERS))offer(g,Act.REWARD);
            }
            case 3->offer(g,page.has(GUARD)?Act.DISMISS:Act.ENLIST);
        }
    }
    private void back(){
        if(waiting==null&&page.pending())request(Act.NEWS);
        else if(section!=0){section=0;clearFocus();}
        else onClose();
    }
    @Override void paint(GuiGraphics g,float partial){
        rect(g,3,37,302,237,0x1810272b);rect(g,305,37,232,237,OAK);
        String job=role(person),name=nameOnly(person.getDisplayName().getString(),job);
        String place=page.site()>=0&&page.site()<33&&I18n.exists("dragonkingdoms.atlas.place."+page.site())?
            AtlasNames.tr("place."+page.site()):page.place();
        line(g,talk("title")+(place.isEmpty()?"":"  /  "+place),38,15,300,PALE);
        line(g,talk("coins",page.wallet()),343,15,108,GOLD);
        button(g,454,10,74,section!=0||page.pending()?talk("back"):talk("leave"),this::back);
        String spot=person.blockPosition().toShortString();
        rect(g,10,45,Math.min(260,font.width(spot)+16),19,0xdb382414);rect(g,10,45,3,19,GOLD);
        line(g,spot,18,51,245,PALE);
        paper(g,308,40,226,231);
        line(g,name,318,52,202,INK);line(g,(name.equals(job)?talk("resident"):job)+(page.has(HURT)?"  /  "+talk("hurt"):""),318,67,202,SOFT);
        rect(g,318,82,202,1,BRASS);
        var lines=font.split(Component.literal(speech()),200);
        int pages=Math.max(1,(lines.size()+3)/4);textPage=Math.floorMod(textPage,pages);
        for(int i=0;i<4&&i+textPage*4<lines.size();i++)g.drawString(font,lines.get(i+textPage*4),318,89+i*12,INK,false);
        if(pages>1)button(g,318,136,202,16,talk("continue",textPage+1,pages),false,()->textPage++);
        else rect(g,318,146,202,1,BRASS);
        actions(g);
        var held=item();
        if(section==2){
            rect(g,10,206,286,59,0xe3291b10);
            paragraph(g,talk("items"),18,214,268,3,PALE);
            if(!held.isEmpty())line(g,talk("giving",count,held.getHoverName().getString()),18,251,268,GOLD);
        }
        String selected=held.isEmpty()?talk("empty_slot",slot+1):talk("slot",slot+1,held.getHoverName().getString(),held.getCount());
        line(g,selected,12,282,358,PALE);
        line(g,talk("keys"),376,282,155,GOLD);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(Compass.key!=null&&Compass.key.matches(key,scan)){onClose();return true;}
        if(key==GLFW.GLFW_KEY_ESCAPE||key==GLFW.GLFW_KEY_BACKSPACE){back();return true;}
        if(section==2&&(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT)){step(key==GLFW.GLFW_KEY_LEFT?-1:1);return true;}
        return super.keyPressed(key,scan,mods);
    }
}
