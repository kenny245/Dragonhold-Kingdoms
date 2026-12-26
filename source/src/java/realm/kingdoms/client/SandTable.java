package realm.kingdoms.client;

import net.minecraft.client.gui.GuiGraphics;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.Expedition.*;
import static realm.kingdoms.MarchWire.*;
import static realm.kingdoms.client.WarRoom.words;

/** An atlas of positions established by the server. Plotting a bearing
 * neither touches a chunk nor prepares a transaction on the server. */
public final class SandTable extends AtlasCanvas {
    private final Screen parent;
    private final long id=WarRoom.nonce();
    private Page view;
    private int source=-1,target,via=-1,mission,groups,leader=-1,radius=12,retreat=25,payload=12,flags=ENGAGE,page;
    private Duty duty=Duty.MARCH;
    private Action confirm;
    private boolean waiting;
    private int mode,select,offset,focus=-1,age;
    private final List<Runnable> keys=new ArrayList<>();
    private SandTable(Screen back,int site,int group){
        super("army");parent=back;target=site;groups=group;
        if(site>=128&&Chronicle.current!=null){
            var town=Chronicle.current.town(site-128);
            if(town!=null)duty=town.occupier==0?Duty.RELIEF:Duty.SIEGE;
        }else if(site>=30&&site<=32)duty=Duty.RAID;
        else if((site==0||site>=3&&site<24&&(site%3==0||Chronicle.current!=null&&Chronicle.current.continent))&&
            (Chronicle.current==null?site!=0:Chronicle.current.ownerOf(site)!=0))duty=Duty.SIEGE;
    }
    static void open(Screen back,int site,int group){
        Minecraft.getInstance().setScreen(new SandTable(back,site,group));
    }
    @Override protected void init(){super.init();refresh();}
    private Options options(){return new Options(source,target,via,mission,groups,leader,duty,radius,retreat,payload,flags,page);}
    private void refresh(){
        waiting=true;age=0;confirm=null;
        MarchWire.send(new Request(id,0,Action.PREVIEW,options()));
    }
    private void sign(Action action){
        if(waiting||view==null)return;
        waiting=true;age=0;confirm=null;
        MarchWire.send(new Request(id,view.token(),action,view.options()));
    }
    public static void receive(Page p){
        if(!(Minecraft.getInstance().screen instanceof SandTable screen)||screen.id!=p.id())return;
        var o=p.options();
        screen.view=p;screen.waiting=false;screen.age=0;screen.page=o.page();screen.source=o.source();
        screen.mission=o.mission();
        if(p.report()!=null)screen.mode=2;
        if(p.feedback()==Result.GRANTED)screen.offset=0;
    }
    @Override public void tick(){
        if(minecraft.level==null||minecraft.player==null||minecraft.level.dimension()!=Level.OVERWORLD||
            !minecraft.player.isAlive()||!minecraft.isWindowActive()){minecraft.setScreen(null);return;}
        age++;
        if(waiting&&age>=120){
            minecraft.player.displayClientMessage(Component.literal(words("timeout")),true);
            confirm=null;minecraft.setScreen(parent);return;
        }
        if(!waiting&&age>=100&&mode==2&&confirm==null&&view!=null&&view.report()!=null&&view.report().stage()!=Stage.CLOSED)refresh();
    }
    @Override public void onClose(){
        if(confirm!=null){confirm=null;focus=-1;return;}
        minecraft.setScreen(parent);
    }
    @Override public void removed(){
        if(minecraft.getConnection()!=null)MarchWire.send(new Request(id,0,Action.CLOSE,options()));
    }
    private void btn(GuiGraphics g,int x,int y,int w,String text,boolean selected,Runnable action){
        btn(g,x,y,w,text,selected,OakTheme.Tone.OAK,action);
    }
    private void btn(GuiGraphics g,int x,int y,int w,String text,boolean selected,OakTheme.Tone tone,Runnable action){
        if(waiting)action=null;
        boolean keyboard=action!=null&&keys.size()==focus;
        if(action!=null)keys.add(action);
        button(g,x,y,w,text,"",tone,selected||keyboard,action);
    }
    private void tab(int next){
        mode=next;confirm=null;offset=0;focus=-1;
        if(next==2){
            if(view.missions().isEmpty())return;
            mission=view.missions().get(0);refresh();
        }else if(mission!=0){mission=0;refresh();}
    }
    private static String place(Place p){
        if(p==null)return words("none");
        String label=p.name();
        if(p.kind()==Kind.CAPITAL)label=AtlasNames.seat(p.owner());
        if(p.kind()==Kind.CAMP)label=AtlasNames.nation(p.owner());
        if(p.kind()==Kind.STANDARD)label=AtlasNames.tr("place."+p.id())+" · "+AtlasNames.nation(p.owner());
        return words("kind."+p.kind())+" · "+label;
    }
    private void choose(Place point){
        if(select==1){
            if(!point.supply())return;
            source=point.id();leader=-1;
        }else if(select==2)via=via==point.id()?-1:point.id();
        else{
            target=point.id();
            flags&=~STATION;
            duty=switch(point.kind()){
                case TOWN->point.owner()==0?Duty.RELIEF:Duty.SIEGE;
                case CAPITAL,STANDARD->point.owner()==0?Duty.MARCH:Duty.SIEGE;
                case CAMP->Duty.RAID;
                case SUPPLY->Duty.ESCORT;
                case BARRACKS->Duty.GARRISON;
                case ROAD->Duty.PATROL;
                default->Duty.MARCH;
            };
        }
        select=0;refresh();
    }
    private void sketch(GuiGraphics g){
        OakTheme.card(g,16,63,239,77,OakTheme.VELLUM_RECESS,OakTheme.BORDER_WARM);
        int minX=Integer.MAX_VALUE,minZ=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,maxZ=Integer.MIN_VALUE;
        var known=new LinkedHashMap<Integer,Place>();
        for(var point:view.places())known.put(point.id(),point);
        if(view.from()!=null)known.put(view.from().id(),view.from());
        if(view.to()!=null)known.put(view.to().id(),view.to());
        if(view.via()!=null)known.put(view.via().id(),view.via());
        if(known.isEmpty()){mid(g,words("no_markers"),135,92,222,MUTE);return;}
        for(var p:known.values()){
            minX=Math.min(minX,p.x());maxX=Math.max(maxX,p.x());
            minZ=Math.min(minZ,p.z());maxZ=Math.max(maxZ,p.z());
        }
        double units=Math.min(217.0/Math.max(1,maxX-minX),58.0/Math.max(1,maxZ-minZ));
        var coords=new HashMap<Integer,int[]>();
        for(var point:known.values()){
            int px=135+(int)(units*(point.x()-(minX+maxX)/2)),py=101+(int)(units*(point.z()-(minZ+maxZ)/2));
            coords.put(point.id(),new int[]{px,py});
        }
        int[] start=coords.get(source);
        for(int key:new int[]{via,target}){
            var end=coords.get(key);
            if(start!=null&&end!=null){
                int steps=Math.max(1,(int)Math.hypot(start[0]-end[0],start[1]-end[1])/4);
                for(int i=1;i<steps;i++)rect(g,start[0]+(end[0]-start[0])*i/steps,start[1]+(end[1]-start[1])*i/steps,2,2,COPPER);
            }
            if(end!=null)start=end;
        }
        for(var p:known.values()){
            var at=coords.get(p.id());int x=at[0],y=at[1];
            if(p.id()==source)box(g,x-5,y-5,11,11,MINT,OakTheme.VELLUM_CARD);
            gem(g,x,y,p.id()==target?5:3,p.id()==target?RED:p.id()==via?COPPER:OakTheme.crestInk(AtlasNames.banner(p.owner())));
            area(x-6,y-6,12,12,place(p),waiting?null:()->choose(p));
        }
    }
    private void places(GuiGraphics g){
        String[] labels={"destination","origin","via"};
        for(int i=0;i<3;i++){
            int index=i;
            btn(g,16+i*81,41,77,words(labels[i]),select==i,()->select=index);
        }
        sketch(g);
        for(int i=0;i<view.places().size();i++){
            var p=view.places().get(i);
            int which=select==1?source:select==2?via:target;
            btn(g,16+(i%2)*122,144+(i/2)*19,117,place(p),which==p.id(),
                select==1&&!p.supply()||select==2&&(p.owner()!=0||p.kind()==Kind.SUPPLY)?null:()->choose(p));
        }
        btn(g,16,241,82,words("prev"),false,page<=0?null:()->{page--;refresh();});
        mid(g,(page+1)+" / "+view.pages(),136,246,67,INK);
        btn(g,172,241,83,words("next"),false,page+1>=view.pages()?null:()->{page++;refresh();});
    }
    private void people(GuiGraphics g){
        var rows=view.people();
        int max=Math.max(1,(rows.size()+7)/8);
        offset=Math.min(max-1,offset);
        text(g,words(mode==2?"report_roll":"appoint"),18,45,231,OakTheme.INK_GOLD);
        for(int n=0;n<8&&offset*8+n<rows.size();n++){
            var s=rows.get(offset*8+n);
            int y=59+22*n;
            boolean hot=mode!=2&&!waiting&&(hit(17,y,238,21)||focus==keys.size());
            OakTheme.row(g,17,y,238,21,s.leader(),hot,n%2==1,OakTheme.COPPER_DARK);
            String title=(s.leader()?"◆ ":"")+s.name()+" #"+s.post();
            text(g,title,21,y+2,133,INK);
            right(g,words("group",s.group())+" · "+WarRoom.arm(s.post(),s.role(),0),250,y+2,92,MUTE);
            text(g,words("health",s.health(),s.arrows()),21,y+12,126,s.hurt()?RED:MUTE);
            right(g,words("fate."+s.fate())+(s.turn()>0?" · "+s.turn():""),250,y+12,102,INK);
            if(mode!=2&&!waiting){
                Runnable pick=()->{leader=s.post();refresh();};
                keys.add(pick);area(17,y,238,21,"",pick);
            }
        }
        btn(g,16,241,82,words("prev"),false,offset==0?null:()->offset--);
        mid(g,(offset+1)+" / "+max,136,246,67,INK);
        btn(g,172,241,83,words("next"),false,offset+1>=max?null:()->offset++);
    }
    private void flip(int mask){flags^=mask;refresh();}
    private void options(GuiGraphics g){
        var to=view.to();
        text(g,place(view.from())+" → "+place(to),273,44,220,OakTheme.INK_GOLD);
        String foreign=view.relation()<0?words("own"):words("relation."+view.relation());
        text(g,foreign+" · "+words("intel",to==null||to.known()<0?"?":to.known()),273,57,220,MUTE);
        btn(g,273,69,106,words("duty."+duty),false,()->{
            duty=Duty.values()[(duty.ordinal()+1)%(Duty.values().length-1)];refresh();
        });
        btn(g,384,69,109,words((flags&PERSONAL)!=0?"lead":"delegate"),(flags&PERSONAL)!=0,()->flip(PERSONAL));
        if(mode==1){
            text(g,words("groups",view.count(),SIZE),273,91,220,INK);
            for(int i=0;i<8;i++){
                int ix=i;int n=view.groups().get(i);
                btn(g,273+(i%4)*56,103+i/4*19,52,(i+1)+" · "+n,(groups&(1<<i))!=0,
                    ()->{groups^=1<<ix;leader=-1;refresh();});
            }
            btn(g,273,143,106,words("radius",radius),false,()->{radius=radius>=24?6:radius+6;refresh();});
            btn(g,384,143,109,words("retreat",retreat),false,()->{retreat=retreat>=75?25:retreat+25;refresh();});
            btn(g,273,163,106,words((flags&ENGAGE)!=0?"engage":"defend"),(flags&ENGAGE)!=0,()->flip(ENGAGE));
            if(duty==Duty.ESCORT)
                btn(g,384,163,109,words("payload",payload),false,()->{payload=payload>=48?3:payload==3?6:payload==6?12:payload+12;refresh();});
            else btn(g,384,163,109,words("remain"),(flags&STATION)!=0,()->flip(STATION));
        }else{
            text(g,words("waypoint",place(view.via())),273,94,220,MUTE);
            text(g,words("travel",view.travel()),273,108,220,INK);
            text(g,words("costs"),273,122,220,MUTE);
            text(g,words("strategy",radius,retreat),273,136,220,INK);
            btn(g,273,153,220,words("choose"),false,()->tab(1));
        }
        text(g,words("muster",view.count(),view.leave()),273,185,220,INK);
        text(g,words("estimate",view.reserved(),view.stock()),273,198,220,view.stock()<view.reserved()?RED:MINT);
        text(g,words("result."+view.check()),273,212,220,view.check()==Result.READY?MINT:RED);
        boolean declare=view.check()==Result.DECLARE;
        btn(g,273,232,220,words(declare?"declare":"issue"),false,declare?OakTheme.Tone.CRIMSON:OakTheme.Tone.EMERALD,
            declare||view.check()==Result.READY?()->{confirm=declare?Action.DECLARE:Action.ISSUE;focus=-1;}:null);
    }

    private void moveReport(int delta){
        int ix=view.missions().indexOf(mission);
        mission=view.missions().get(Math.floorMod(ix+delta,view.missions().size()));offset=0;refresh();
    }
    private void report(GuiGraphics g){
        var r=view.report();
        if(r==null){mid(g,words("no_report"),259,122,300,MUTE);return;}
        people(g);
        btn(g,272,41,32,"‹",false,()->moveReport(-1));
        mid(g,r.battle()>0?words("report",r.id(),r.battle()):words("report_only",r.id()),383,46,148,OakTheme.INK_GOLD);
        btn(g,462,41,32,"›",false,()->moveReport(1));
        text(g,words("duty."+r.duty())+" · "+r.objective()+" · "+words("stage."+r.stage()),273,62,219,INK);
        text(g,words("position",r.x(),r.z(),r.last()),273,75,219,MUTE);
        String outcome=r.result()!=Result.READY?words("result."+r.result()):
            r.stage()==Stage.ASSEMBLY?words("report_muster"):words("report_active");
        text(g,outcome,273,88,219,r.result()==Result.DEFEAT?RED:INK);
        text(g,words("stockbook",r.issued(),r.held(),r.received(),r.eaten()),273,101,219,MUTE);
        text(g,words("returned",r.lost(),r.given(),r.returned(),r.left()),273,114,219,MUTE);
        int home=0,posted=0,lost=0,injured=0;
        for(var s:view.people()){
            if(s.fate()==Fate.RETURNED)home++;
            if(s.fate()==Fate.POSTED)posted++;
            if(s.fate()==Fate.FALLEN)lost++;else if(s.hurt())injured++;
        }
        text(g,words("survivors",home,posted,lost,injured),273,127,219,INK);
        text(g,words(r.personal()?"lead":"delegate")+(r.succession()?" · "+words("deputy"):""),273,140,219,INK);
        if(r.signal()!=null)text(g,words("pending",words("action."+r.signal()),r.sent(),r.due()),273,154,219,RED);
        boolean active=r.stage()!=Stage.CLOSED&&r.stage()!=Stage.HOMEBOUND&&r.signal()!=Signal.RECALL;
        boolean marching=active&&r.stage()!=Stage.STATION;
        btn(g,273,169,106,words(r.personal()?"delegate":"takeover"),false,
            marching&&(r.personal()||r.present())?()->sign(r.personal()?Action.DELEGATE:Action.LEAD):null);
        btn(g,384,169,109,words("resupply"),false,active?()->{
            target=SUPPLY_BASE+r.id();mission=0;duty=Duty.ESCORT;flags=ENGAGE;mode=1;leader=-1;offset=0;refresh();
        }:null);
        btn(g,273,190,220,words("divert",place(view.via())),false,
            r.stage()==Stage.OUTBOUND&&view.via()!=null?()->sign(Action.DIVERT):null);
        btn(g,273,215,220,words("recall"),false,OakTheme.Tone.CRIMSON,active?()->{confirm=Action.RECALL;focus=-1;}:null);
        if(active&&r.duty()==Duty.SIEGE)text(g,words("no_peace"),273,240,220,MUTE);
    }
    private void confirm(GuiGraphics g){
        boolean war=confirm==Action.DECLARE,recall=confirm==Action.RECALL;
        int textColor=war||recall?RED:INK;
        heading(g,words(war?"declare":recall?"recall":"issue"),29,57,421,textColor);
        String who=recall&&view.report()!=null?"#"+view.report().id()+" · "+view.report().objective():
            place(view.from())+" → "+place(view.to());
        text(g,who,29,83,455,INK);
        if(war){
            text(g,AtlasNames.nation(0)+" × "+AtlasNames.nation(view.to().owner()),29,104,455,textColor);
            text(g,words("war_risk",view.risk()),29,124,455,RED);
            text(g,words("war_scope"),29,144,455,INK);
            text(g,words("war_effect"),29,164,455,INK);
        }else if(recall){
            if(view.report()!=null&&view.report().duty()==Duty.SIEGE)text(g,words("no_peace"),29,112,455,RED);
            text(g,words("refund"),29,135,455,INK);
        }else{
            text(g,words("muster",view.count(),view.leave())+" · "+words("travel",view.travel()),29,105,455,INK);
            text(g,words("estimate",view.reserved(),view.stock())+" · "+words("costs"),29,126,455,INK);
            text(g,words("refund"),29,147,455,RED);
            text(g,words("strategy",radius,retreat)+" · "+words((flags&PERSONAL)!=0?"lead":"delegate"),29,168,455,INK);
        }
        btn(g,29,209,204,words("defer"),false,this::onClose);
        btn(g,264,209,220,words(war?"sign_war":recall?"recall":"sign_march"),false,
            war||recall?OakTheme.Tone.CRIMSON:OakTheme.Tone.EMERALD,()->sign(confirm));
    }
    @Override void paint(GuiGraphics g){
        keys.clear();
        heading(g,words("plan"),16,16,113,OakTheme.INK_GOLD);
        if(view==null){
            mid(g,words("waiting"),W/2,131,350,MUTE);return;
        }
        if(confirm!=null){confirm(g);return;}
        btn(g,132,12,72,words("map"),mode==0,()->tab(0));
        btn(g,209,12,74,words("troops"),mode==1,()->tab(1));
        btn(g,288,12,86,words("reports"),mode==2,view.missions().isEmpty()?null:()->tab(2));
        btn(g,379,12,56,words("refresh"),false,this::refresh);
        btn(g,440,12,63,words("back"),false,this::onClose);
        OakTheme.card(g,12,36,247,226);
        OakTheme.card(g,265,36,237,226);
        if(mode==2)report(g);
        else{if(mode==0)places(g);else people(g);options(g);}
        String footer=waiting?words("waiting"):view.feedback()==Result.READY?
            words(mode==2?"report_note":"unknown"):words("result."+view.feedback());
        text(g,footer,16,268,485,view.feedback()==Result.STALE?RED:MUTE);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button>1&&Compass.key!=null&&Compass.key.matchesMouse(button)){onClose();return true;}
        if(button==0)return press(u(x),v(y));
        if(button==1){onClose();return true;}
        return false;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(Compass.key!=null&&Compass.key.matches(key,scan)){onClose();return true;}
        if(!keys.isEmpty()){
            if(key==GLFW.GLFW_KEY_TAB||key==GLFW.GLFW_KEY_UP||key==GLFW.GLFW_KEY_DOWN){
                focus=Math.floorMod(focus+(key==GLFW.GLFW_KEY_UP||hasShiftDown()?-1:1),keys.size());return true;
            }
            if((key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_SPACE)&&focus>=0&&focus<keys.size()){
                keys.get(focus).run();return true;
            }
        }
        return super.keyPressed(key,scan,mods);
    }
}
