package realm.kingdoms.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.MilitaryWire.*;

/** The map and personal audience use the same fully server-issued roll.
 * There is no automatic reopening when a delayed reply arrives. */
public final class WarRoom extends AtlasCanvas {
    private final Screen parent;
    final long id=nonce();
    private final int entity;
    final int site;
    private Page page;
    private int post=-1,group=1,focus=-1;
    private boolean waiting,confirm;
    private boolean fieldGuide;
    private static String forces(String suffix,Object... args){
        return suffix.equals("orders")?PaperScreen.word("forces.orders",FieldWheel.binding()):PaperScreen.word("forces."+suffix,args);
    }
    static String arm(int post,int role,int entity){
        if(Chronicle.current==null||Chronicle.current.founding==null)return words("role."+role);
        var level=Minecraft.getInstance().level;
        var branch=level!=null&&entity>0&&level.getEntity(entity) instanceof Human h?h.branch():
            WarMounts.branch(post,role,WarMounts.ice());
        if(branch==WarMounts.Branch.MARINE&&!WarMounts.ice())return forces("boat");
        return forces(branch.name().toLowerCase(Locale.ROOT));
    }
    private void guide(){
        if(confirm)return;
        fieldGuide=!fieldGuide;focus=-1;
    }
    private void guide(GuiGraphics g){
        var sim=Chronicle.current;
        boolean ice=WarMounts.ice();
        OakTheme.card(g,14,37,242,214);
        OakTheme.card(g,262,37,241,214);
        heading(g,forces("roster"),23,48,222,OakTheme.INK_GOLD);
        String[] units={"land",ice?"ocean":"ocean_plain",ice?"wing":"wing_plain","orders"};
        for(int n=0;n<units.length;n++)text(g,forces(units[n]),23,73+n*15,223,n==3?MINT:INK);
        OakTheme.divider(g,23,137,222);
        heading(g,forces("standards"),23,145,221,OakTheme.INK_GOLD);
        String[] lines={"signal","campaign","occupation","pressure","reset"};
        for(int i=0;i<lines.length;i++)text(g,forces(lines[i]),23,167+i*15,223,i==2?RED:INK);
        heading(g,forces("ledger"),271,48,215,OakTheme.INK_GOLD);
        if(sim!=null)for(int h=0;h<8;h++){
            int y=67+h*22;
            var state=sim.realms[h].guardian;
            int element=state==null?h==0&&sim.founding!=null?sim.founding.egg:0:state.kind;
            OakTheme.row(g,269,y,226,21,h==0,hit(269,y,226,21),h%2==0,OakTheme.crestInk(sim.original(h)));
            image(g,ARMS[sim.original(h)],273,y+2,14,17,32,40);
            text(g,AtlasNames.nation(h),291,y+6,83,INK);
            var item=Accession.egg(element);
            if(item!=net.minecraft.world.item.Items.AIR)g.renderItem(new net.minecraft.world.item.ItemStack(item),374,y+2);
            String status=element==0?PaperScreen.word("aerie.none"):
                h==0?PaperScreen.word("aerie.bearer"):
                state.lost?Accession.message(StatusNote.Code.RIDER_LOST).getString():
                !ice?PaperScreen.word("aerie.paused"):
                state.ready()?Accession.message(StatusNote.Code.RIDER_READY).getString():
                PaperScreen.word(state.age<Expanse.Guardian.HATCH?"aerie.egg":"aerie.young",state.age);
            right(g,status,490,y+6,98,state!=null&&state.lost?RED:MUTE);
            if(hit(269,y,226,21))tip=AtlasNames.nation(h)+" · "+status;
        }
        String info=sim==null||sim.founding==null?forces("legacy"):ice?PaperScreen.word("aerie.note")+"  "+PaperScreen.word("aerie.battle"):forces("orders");
        text(g,info,18,263,483,MUTE);
    }

    private int age;
    private final List<Runnable> keys=new ArrayList<>();
    private WarRoom(Screen back,int entityId,int siteKey){
        super("army");parent=back;entity=entityId;site=siteKey;
    }
    public static void open(Screen back,int entityId,int siteKey){
        if(Chronicle.current==null){
            var mc=Minecraft.getInstance();
            if(mc.player!=null)mc.player.displayClientMessage(Component.literal(PaperScreen.word("works.inactive")),true);
            return;
        }
        var screen=new WarRoom(back,entityId,siteKey);
        if(entityId<0&&siteKey>=0){SandTable.open(screen,siteKey,1);return;}
        Minecraft.getInstance().setScreen(screen);
    }
    @Override protected void init(){super.init();read(page==null?0:page.page(),entity);}
    static long nonce(){long n=UUID.randomUUID().getLeastSignificantBits();return n==0?1:n;}
    static String words(String key,Object... args){return I18n.get("dragonkingdoms.army."+key,args);}
    public static void receive(Page response){
        var mc=Minecraft.getInstance();
        if(mc.screen instanceof WarRoom room&&room.id==response.id()){
            room.page=response;room.waiting=false;
            if(response.focus()>=0)room.post=response.focus();
            if(room.chosen()==null&&!response.members().isEmpty())room.select(response.members().get(0));
        }else FieldWheel.receive(response);
    }
    private Member chosen(){
        if(page!=null)for(var m:page.members())if(m.post()==post)return m;
        return null;
    }
    private void select(Member m){post=m.post();if(m.group()>0)group=m.group();}
    @Override public void tick(){
        if(minecraft.level==null||minecraft.level.dimension()!=Level.OVERWORLD||minecraft.player==null||
            !minecraft.player.isAlive()||!minecraft.isWindowActive()){minecraft.setScreen(null);return;}
        if(waiting&&++age>=120){
            minecraft.player.displayClientMessage(Component.literal(words("timeout")),true);
            confirm=false;minecraft.setScreen(parent);
        }
    }
    @Override public void onClose(){
        if(fieldGuide){guide();return;}
        if(confirm){confirm=false;return;}
        minecraft.setScreen(parent);
    }
    @Override public void removed(){
        if(minecraft.getConnection()!=null)MilitaryWire.close(id);
    }
    private void read(int number,int target){
        waiting=true;age=0;focus=-1;
        MilitaryWire.send(Request.view(id,false,number,target));
    }
    private void send(Action action,int value){
        if(waiting||page==null)return;
        waiting=true;age=0;confirm=false;
        var p=minecraft.player;
        MilitaryWire.send(new Request(id,page.token(),action,false,page.page(),entity,post,0,value,
            p.blockPosition(),p.getDirection().get2DDataValue(),Army.WATCH_RADIUS));
    }
    private void control(GuiGraphics g,int x,int y,int w,String title,boolean active,Runnable run){
        boolean enabled=run!=null;
        boolean selected=active||enabled&&focus==keys.size();
        if(enabled)keys.add(run);
        button(g,x,y,w,title,"",selected,run);
    }
    private static String point(long key,boolean known){
        var p=BlockPos.of(key);
        return known?p.getX()+", "+p.getZ():words("unset");
    }
    @Override void paint(GuiGraphics g){
        keys.clear();
        heading(g,words("title"),16,15,120,OakTheme.INK_GOLD);
        control(g,427,12,75,words("back"),false,this::onClose);
        if(page==null){mid(g,words("waiting"),259,140,460,MUTE);return;}
        control(g,314,12,108,forces(fieldGuide?"back":"open"),fieldGuide,confirm?null:this::guide);
        if(fieldGuide){guide(g);return;}
        text(g,words("count",page.total(),page.available(),page.busy(),page.food()),118,17,190,INK);
        OakTheme.card(g,14,37,263,214);
        var roll=page.strength();
        text(g,words("roll",roll.holding(),roll.returning(),roll.tasked(),roll.unavailable()),21,44,209,OakTheme.INK_GOLD);
        right(g,(page.page()+1)+" / "+page.pages(),269,44,38,MUTE);
        int y=55;
        for(var m:page.members()){
            boolean key=keys.size()==focus;
            OakTheme.row(g,19,y,253,22,post==m.post(),key||hit(19,y,253,22),y%4==1,OakTheme.COPPER_DARK);
            String badge=m.group()==0?"–":String.valueOf(m.group());
            text(g,(m.leader()?"◆":"·")+" "+badge,24,y+7,22,OakTheme.INK_GOLD);
            text(g,m.name()+" #"+m.post(),49,y+3,128,INK);
            text(g,words("health",m.health(),m.arrows()),49,y+13,126,MUTE);
            right(g,words("state."+m.state()),267,y+3,88,m.eligibility()==Army.State.READY?MINT:RED);
            right(g,m.x()+"   "+m.z(),267,y+13,88,MUTE);
            Runnable pick=()->select(m);
            area(19,y,253,22,"",pick);keys.add(pick);y+=22;
        }
        if(page.members().isEmpty())mid(g,words("empty"),145,115,242,MUTE);
        control(g,19,232,120,words("prev"),false,!waiting&&page.page()>0?()->read(page.page()-1,-1):null);
        control(g,150,232,120,words("next"),false,!waiting&&page.page()+1<page.pages()?()->read(page.page()+1,-1):null);
        OakTheme.card(g,284,37,219,214);
        var m=chosen();
        text(g,words("group",group),292,44,112,OakTheme.INK_GOLD);
        var squad=page.groups().get(group-1);
        right(g,words("available",squad.nearby(),squad.total()),494,44,102,INK);
        for(int i=1;i<=Army.GROUPS;i++){
            int ix=i;
            control(g,291+(i-1)*26,58,24,""+i,i==group,()->group=ix);
        }
        text(g,words("camp",point(squad.rally(),squad.setRally()),point(squad.base(),squad.setBase())),292,82,202,MUTE);
        control(g,291,96,99,words("rally"),false,()->send(Action.RALLY,group));
        control(g,396,96,99,words("base"),false,()->send(Action.BASE,group));
        OakTheme.divider(g,291,119,204);
        if(page.draft()){
            text(g,words("consent"),292,133,202,RED);
            if(confirm){
                control(g,291,172,99,words("confirm"),false,()->send(Action.DRAFT,0));
                control(g,396,172,99,words("back"),false,()->confirm=false);
            }else{
                control(g,291,151,204,words("volunteer"),false,()->confirm=true);
                control(g,291,176,204,words("dismiss"),false,()->send(Action.DISMISS,0));
            }
        }else if(m!=null){
            text(g,m.name()+" #"+m.post(),292,126,202,INK);
            text(g,arm(m.post(),m.role(),m.entity())+" · "+(m.leader()?words("leader")+" · ":"")+
                (m.order()==null?words("state."+m.state()):words("task."+m.order())+" #"+m.receipt()),292,139,202,MUTE);
            control(g,291,153,99,words("join"),false,()->send(Action.GROUP,group));
            control(g,396,153,99,words("promote"),false,()->send(Action.PROMOTE,group));
            control(g,291,174,99,words("remove"),false,()->send(Action.GROUP,0));
            control(g,396,174,99,words("focus"),false,m.entity()>0?()->FieldWheel.open(m.post(),0):null);
        }
        control(g,291,199,204,words("command"),false,()->FieldWheel.open(-1,1<<(group-1)));
        control(g,291,220,204,words("plan"),false,()->SandTable.open(this,site,1<<(group-1)));
        // READY is also the default successful page response, not a soldier's availability.
        if(waiting)text(g,words("waiting"),292,239,202,MUTE);
        else if(page.result()!=Army.State.READY)text(g,words("state."+page.result()),292,239,202,RED);
        String detail=words("nearby",Army.RANGE)+"   ·   "+words("send");
        if(m!=null&&!page.draft()&&m.resolve()>=0){
            detail=words("nerve",m.training(),m.resolve())+(m.rallied()?"   ·   "+words("rallied"):"");
            if(m.refusal()!=Army.State.READY)detail+="   ·   "+words("declined",m.refusalResolve(),words("state."+m.refusal()));
        }
        text(g,words("strategic_roll",roll.strategic(),page.turn())+"   ·   "+detail,18,263,483,MUTE);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button>1&&Compass.key!=null&&Compass.key.matchesMouse(button)){onClose();return true;}
        if(button==0)return press(u(x),v(y));
        if(button==1){onClose();return true;}
        return false;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(Compass.key!=null&&Compass.key.matches(key,scan)){onClose();return true;}
        if(key==GLFW.GLFW_KEY_H&&page!=null&&!confirm){guide();return true;}
        if(!keys.isEmpty()){
            if(key==GLFW.GLFW_KEY_TAB||key==GLFW.GLFW_KEY_DOWN||key==GLFW.GLFW_KEY_UP){
                int step=key==GLFW.GLFW_KEY_UP||hasShiftDown()?-1:1;
                focus=Math.floorMod(focus+step,keys.size());return true;
            }
            if((key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_SPACE)&&focus>=0&&focus<keys.size()){
                keys.get(focus).run();return true;
            }
        }
        return super.keyPressed(key,scan,mods);
    }
}
