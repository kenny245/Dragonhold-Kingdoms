package realm.kingdoms.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.ParleyWire.*;

/** Frameless immersive NPC interaction: floating options on the left of the
 * character and a lightweight cinematic subtitle ribbon near the bottom. */
public final class Conversation extends PaperScreen {
    private Page page;
    private Act waiting;
    private int age,slot,count=1,section,textPage;
    private boolean leaving;
    private final LivingEntity person;
    private Regency back;
    private String tradeReceipt="";
    private final List<Runnable> quick=new ArrayList<>();
    private static String talk(String key,Object... args){return word("talk."+key,args);}
    private Conversation(Page page,LivingEntity person){
        super(talk("title"));this.page=page;this.person=person;
        slot=Minecraft.getInstance().player.getInventory().selected;
    }
    @Override boolean framed(){return false;}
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
        }else if(ready){
            var conversation=new Conversation(page,person);
            if(mc.screen instanceof TradeScreen shop)conversation.tradeReceipt=shop.lastReceipt();
            mc.setScreen(conversation);
        }else ask(page,Act.CLOSE,0,1);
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
        if(person instanceof Human p&&p.crew())return I18n.get(p.crewKey());
        var profile=Scriptorium.profile(person);
        if(profile!=null){
            var id=BuiltInRegistries.VILLAGER_PROFESSION.getKey(profile.getProfession());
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
    private void change(int delta){count=Math.max(1,Math.min(Math.min(64,Math.max(1,item().getCount())),count+delta));}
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
        if(page.reply()==Reply.CHAT||page.reply()==Reply.HELP||page.reply()==Reply.RELAY||page.reply()==Reply.WORK||page.reply()==Reply.NEWS||page.reply()==Reply.FAMILY||page.reply()==Reply.GREET){
            if(!page.story().isBlank())answer=page.reply()==Reply.GREET&&page.receipt()!=0?answer+" "+page.story():page.story();
        }
        if(page.reply()==Reply.CHAT&&!tradeReceipt.isBlank())answer=tradeReceipt+" "+answer;
        else if(page.reply()==Reply.CHAT&&page.site()>=0){
            var district=ShopTrail.current();
            if(district!=null&&district.site()==page.site()){
                var nearest=district.shops().stream().filter(e->e.available()&&e.stock().offers(null))
                    .filter(e->e.location()!=null&&e.location().distSqr(person.blockPosition())<=24*24)
                    .min(Comparator.comparingDouble(e->e.location().distSqr(person.blockPosition()))).orElse(null);
                if(nearest!=null)answer+=" "+(nearest.entity()==person.getId()?talk("my_shop"):talk("local_shop",nearest.name()));
            }
        }
        if(page.receipt()!=0&&page.reply()!=Reply.GREET)answer+="  ·  "+talk("receipt",page.receipt());
        return answer;
    }

    private int rowY;
    private void option(GuiGraphics g,String name,String suffix,boolean highlight,Runnable choose){
        Runnable act=waiting==null?choose:null;
        String num="";
        if(act!=null&&quick.size()<9){
            quick.add(act);num=String.valueOf(quick.size());
        }
        pillLeft(g,18,rowY,152,18,num,name,suffix,highlight,act);
        rowY+=20;
    }
    private void offer(GuiGraphics g,Act action){
        option(g,talk("act."+action.name().toLowerCase(Locale.ROOT)),"",action==Act.CONFIRM,()->request(action));
    }
    private void actions(GuiGraphics g){
        rowY=63;quick.clear();
        if(page.reply()==Reply.ASLEEP||page.reply()==Reply.FORBIDDEN||page.reply()==Reply.UNSAFE||
           page.reply()==Reply.EXPIRED||page.reply()==Reply.AWAY){
            option(g,talk("leave"),"",false,this::onClose);return;
        }
        if(page.pending()){
            offer(g,Act.CONFIRM);
            option(g,talk("cancel"),"",false,()->request(Act.NEWS));
            return;
        }
        if(section!=0)option(g,"‹ "+talk("back"),"",false,()->{section=0;clearFocus();});
        switch(section){
            case 0->{
                offer(g,Act.WORK);
                offer(g,Act.NEWS);
                option(g,talk("chat"),"›",false,()->{section=1;clearFocus();});
                option(g,talk("exchange"),"›",false,()->{section=2;clearFocus();});
                if(page.has(TRADE))offer(g,Act.SHOP);
                if(page.has(ORDERS)&&Chronicle.current!=null)option(g,talk("build"),"›",false,()->{
                    leaving=true;Planner.open(this,person.blockPosition());
                });
                if(page.has(GUARD)&&page.has(ORDERS))option(g,talk("command"),"›",false,()->{
                    leaving=true;WarRoom.open(this,person.getId(),page.site());
                });
                if(page.has(CIVIL)&&page.has(ORDERS))option(g,talk("duty"),"›",false,()->{section=3;clearFocus();});
            }
            case 1->{
                offer(g,Act.CHAT);
                offer(g,Act.COMFORT);offer(g,Act.PRAISE);offer(g,Act.SCOLD);offer(g,Act.FAMILY);offer(g,Act.HELP);
                var guide=ShopTrail.current();
                if(guide!=null&&guide.site()==page.site()){
                    var atlas=Gazette.client;
                    var here=atlas==null?null:atlas.find(page.site());
                    boolean mapped=here!=null&&here.house()!=0&&atlas.known(here);
                    if(mapped||ShopTrail.nearest(minecraft.player.blockPosition(),null)!=null)
                        option(g,talk("directions"),"›",false,()->{
                            if(mapped&&Almanac.openAt(null,here,true))return;
                            ShopTrail.find(minecraft,null);
                        });
                }
            }
            case 2->{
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
    private void handStrip(GuiGraphics g){
        var held=item();
        int x=18,y=167,w=220,h=54;
        hudPanel(g,x,y,w,h);
        rect(g,x+6,y+6,22,22,0xcc140d08);frame(g,x+6,y+6,22,22,0xff8b6238);
        if(!held.isEmpty())itemIcon(g,held,x+9,y+9);
        String label=held.isEmpty()?talk("empty_slot",slot+1):talk("slot",slot+1,held.getHoverName().getString(),held.getCount());
        line(g,label,x+33,y+7,w-40,0xffffefd4);
        String detail=held.isEmpty()?talk("items"):talk("giving",count,held.getHoverName().getString());
        line(g,detail,x+33,y+19,w-40,held.isEmpty()?0xffbfa78a:GOLD);
        pill(g,x+6,y+33,44,16,"‹",false,false,()->step(-1));
        pill(g,x+53,y+33,44,16,"›",false,false,()->step(1));
        pill(g,x+103,y+33,36,16,talk("less"),false,false,held.isEmpty()?null:()->change(-1));
        pill(g,x+142,y+33,28,16,""+count,true,false,null);
        pill(g,x+173,y+33,41,16,talk("more"),false,false,held.isEmpty()?null:()->change(1));
    }
    @Override void paint(GuiGraphics g,float partial){
        String job=role(person),name=nameOnly(person.getDisplayName().getString(),job);
        String place=page.site()>=0&&page.site()<33&&I18n.exists("dragonkingdoms.atlas.place."+page.site())?
            AtlasNames.tr("place."+page.site()):page.place();

        // Top-right light HUD controls (purse + farewell)
        String purse=talk("coins",page.wallet());
        int pw=Math.max(66,font.width(purse)+16);
        hudPanel(g,458-pw,8,pw,19);
        center(g,purse,460-pw,13,pw-4,GOLD);
        pill(g,462,8,68,19,section!=0||page.pending()?talk("back"):talk("leave"),false,false,this::back);

        // Left-of-NPC floating nameplate
        hudPanel(g,18,24,152,35);
        rect(g,19,25,3,33,page.has(HURT)?0xffd9534f:GOLD);
        line(g,name,27,29,137,0xfffff4da);
        String sub=(name.equals(job)?talk("resident"):job)+(place.isEmpty()?"":" · "+place)+(page.has(HURT)?" · "+talk("hurt"):"");
        line(g,sub,27,44,137,page.has(HURT)?0xffff9b93:0xffd4ba96);

        // Left-of-NPC vertical floating action pills
        actions(g);

        // Compact floating item selector when exchanging items
        if(section==2&&!page.pending())handStrip(g);

        // Bottom lightweight cinematic subtitle ribbon (above vanilla hotbar)
        int sx=64,sy=228,sw=412,sh=44;
        hudPanel(g,sx,sy,sw,sh);
        rect(g,sx+1,sy+sh-2,sw-2,1,0x55d8aa64);
        String spoken=speech();
        var caption=Component.literal(name).withStyle(s->s.withColor(0xffe8bc6b))
            .append(Component.literal("  ").withStyle(s->s.withColor(0xfff8ebd2)))
            .append(Component.literal(spoken).withStyle(s->s.withColor(0xfff8ebd2)));
        var lines=font.split(caption,sw-22);
        if(lines.size()>3)lines=font.split(caption,sw-94);
        int pages=Math.max(1,(lines.size()+2)/3);
        textPage=Math.floorMod(textPage,pages);
        int visible=Math.min(3,lines.size()-textPage*3);
        int startY=sy+(visible==1?17:visible==2?11:5);
        for(int i=0;i<visible;i++){
            g.drawString(font,lines.get(i+textPage*3),sx+11,startY+i*12,0xfff8ebd2,false);
        }
        if(pages>1)pill(g,sx+sw-78,sy+sh-19,72,15,talk("continue",textPage+1,pages),false,false,()->textPage++);

        // Keep hints beside the actions, clear of the survival HUD.
        hudPanel(g,18,5,152,17);
        center(g,talk("short_keys"),22,9,144,0xffdbc7a8);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(Compass.key!=null&&Compass.key.matches(key,scan)){onClose();return true;}
        if(key==GLFW.GLFW_KEY_ESCAPE||key==GLFW.GLFW_KEY_BACKSPACE){back();return true;}
        if(key==GLFW.GLFW_KEY_UP||key==GLFW.GLFW_KEY_DOWN){focusStep(key==GLFW.GLFW_KEY_UP?-1:1);return true;}
        if(key>=GLFW.GLFW_KEY_1&&key<=GLFW.GLFW_KEY_9){
            int idx=key-GLFW.GLFW_KEY_1;
            if(idx<quick.size()){clearFocus();Compass.turn();quick.get(idx).run();return true;}
        }
        if(section==2&&(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT)){step(key==GLFW.GLFW_KEY_LEFT?-1:1);return true;}
        return super.keyPressed(key,scan,mods);
    }
}
