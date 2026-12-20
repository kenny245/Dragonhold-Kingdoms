package realm.kingdoms.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.Works.*;
import static realm.kingdoms.BuildingWire.*;

/** A map click is always a draft edit. Only the seal on a separately
 * reviewed, server-bound page can change a plot, allowance or reservation. */
public final class Planner extends PaperScreen {
    private static Draft last;
    private final Screen back;
    private final PlotMap map;
    private Draft draft;
    private Page page;
    private Query query;
    private int tab,order,wait,age,cooldown,town,mode=2,mask=28;
    private boolean field;
    private int zoning=1,projects=3;
    boolean district(){return tab==4;}
    private boolean plotting(){return tab<2||district();}
    private int grant(){return zoning==2?0:zoning==0?63:projects&~(1<<Kind.BARRACKS.ordinal());}
    private Building blueprint;
    private static String tr(String k,Object... args){return word("works."+k,args);}
    private static String label(Enum<?> key){return tr((key instanceof Kind?"kind.":key instanceof Reason?"reason.":"phase.")+key.name().toLowerCase(Locale.ROOT));}
    static void reset(){last=null;}
    static void open(Screen back,BlockPos focus){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;
        var at=focus!=null?focus:mc.player.blockPosition().relative(mc.player.getDirection(),9);
        var start=focus==null&&last!=null?last:new Draft(Kind.GRANARY,at.getX(),at.getY(),at.getZ(),0,1,48,0);
        mc.setScreen(new Planner(back,start));
    }
    static void orders(Screen back){
        open(back,null);
        if(Minecraft.getInstance().screen instanceof Planner p)p.tab(2);
    }
    private Planner(Screen back,Draft d){
        super(tr("title"));this.back=back;draft=d;
        map=new PlotMap(this,d.anchor());tab=d.kind().town()?1:0;loadBlueprint();
    }
    private void loadBlueprint(){blueprint=draft.kind().town()?null:draft.plan();}
    @Override protected void init(){super.init();if(query==null)refresh();}
    @Override public void onClose(){
        if(review()){refresh();return;}
        if(plotting())last=draft;
        minecraft.setScreen(back);
    }
    @Override public void removed(){
        if(query!=null&&minecraft.player!=null&&minecraft.player.connection.getConnection().isConnected())
            send(new Query(query.id(),0,Action.CLOSE,0,0,0,draft));
        query=null;page=null;wait=0;
    }
    @Override public void tick(){
        if(minecraft.player==null||!minecraft.player.isAlive()||minecraft.level==null||
            minecraft.level.dimension()!=Level.OVERWORLD){minecraft.setScreen(null);return;}
        if(wait>0&&--wait==0)query=null;
        if(cooldown>0&&--cooldown==0)refresh();
        if(++age>=60&&tab==2&&!review()&&wait==0)refresh();
    }
    private boolean review(){return page!=null&&page.proof()!=0&&query!=null&&page.query()==query.id();}
    private void request(Action action,int value){
        if(Chronicle.current==null)return;
        age=cooldown=0;page=null;clearFocus();wait=100;
        long id=UUID.randomUUID().getLeastSignificantBits();if(id==0)id=1;
        query=new Query(id,0,action,order,tab==3?128+town:0,value,draft);send(query);
    }
    private void refresh(){
        if(district())request(Action.AREA,0);else if(tab==2)request(Action.LIST,0);else if(tab<2)request(Action.PREVIEW,0);
        else{page=null;query=null;wait=age=cooldown=0;clearFocus();}
    }
    private void confirm(){
        if(!review()||wait>0)return;
        wait=100;clearFocus();send(query.signed(page.proof()));
    }
    public static void receive(Page incoming){
        if(!(Minecraft.getInstance().screen instanceof Planner p)||p.query==null||p.query.id()!=incoming.query())return;
        p.page=incoming;p.wait=p.age=0;p.clearFocus();
        if(incoming.signed()&&p.tab<2&&incoming.order()>0){p.tab=2;p.order=incoming.order();}
        if(p.tab==2&&incoming.order()>0){
            p.order=incoming.order();p.draft=incoming.draft();p.loadBlueprint();p.map.center(p.draft.anchor());
        }
        if(incoming.signed()&&incoming.action()==Action.CANCEL)p.order=0;
        if(incoming.signed()&&incoming.action()==Action.SIGN&&p.draft.kind().town())p.order=0;
    }
    private void tab(int next){
        if(plotting())last=draft;
        field=false;tab=next;
        if(next<2){
            if(last!=null)draft=last;
            if(next==1&&!draft.kind().town())kind(Kind.FARM);
            if(next==0&&draft.kind().town())kind(Kind.GRANARY);
            loadBlueprint();map.center(draft.anchor());
        }else if(next==3)chooseTown(0);
        else if(district()){
            if(last!=null)draft=last;
            if(draft.kind().town()||draft.parent()!=0)kind(Kind.GRANARY);
            map.center(draft.anchor());
        }
        refresh();
    }
    private void edit(Kind k,BlockPos at,int facing,int hands,int budget,int parent){
        if(wait>0&&query!=null&&review())return;
        draft=new Draft(k,at.getX(),at.getY(),at.getZ(),Math.floorMod(facing,4),Math.max(1,Math.min(4,hands)),
            Math.max(0,Math.min(1024,budget)),parent);
        last=draft;loadBlueprint();page=null;query=null;wait=0;clearFocus();cooldown=4;
    }
    private void kind(Kind k){edit(k,draft.anchor(),draft.turn(),draft.hands(),draft.budget(),0);}
    private void cycle(int step){
        int n=Kind.FARM.ordinal();
        kind(Kind.values()[tab==0?Math.floorMod(draft.kind().ordinal()+step,n):
            n+Math.floorMod(draft.kind().ordinal()-n+step,3)]);
    }
    private void rotate(){if(plotting()&&draft.parent()==0)edit(draft.kind(),draft.anchor(),draft.turn()+1,draft.hands(),draft.budget(),0);}
    private void adjust(int hands,int budget){edit(draft.kind(),draft.anchor(),draft.turn(),draft.hands()+hands,draft.budget()+budget,draft.parent());}
    private void move(int dx,int dy,int dz){
        if(!plotting()||draft.parent()!=0)return;
        var p=draft.anchor().offset(dx,dy,dz);
        if(minecraft.level.isOutsideBuildHeight(p))return;
        edit(draft.kind(),p,draft.turn(),draft.hands(),draft.budget(),0);map.center(p);
    }
    void pin(int x,int z){
        if(!plotting()||draft.parent()!=0||Math.abs((long)x)>29_999_000||Math.abs((long)z)>29_999_000)return;
        int y=draft.y();
        int surface=PlotMap.footing(x,z);if(surface!=Integer.MIN_VALUE)y=surface;
        edit(draft.kind(),new BlockPos(x,y,z),draft.turn(),draft.hands(),draft.budget(),0);
    }
    private void locate(){
        if(draft.parent()!=0)return;
        var at=minecraft.player.blockPosition().relative(minecraft.player.getDirection(),10);
        pin(at.getX(),at.getZ());map.center(draft.anchor());
    }
    private void track(){
        Compass.point(blueprint==null?draft.anchor():blueprint.stand,label(draft.kind())+" "+draft.anchor().toShortString());
        minecraft.setScreen(null);
    }
    private void chooseTown(int step){
        if(Chronicle.current==null)return;
        var towns=Chronicle.current.towns.stream().filter(t->!t.fallen()&&t.occupier==0&&t.stage>=1).toList();
        if(towns.isEmpty()){town=0;return;}
        int index=Math.max(0,towns.indexOf(Chronicle.current.town(town)));
        var t=towns.get(Math.floorMod(index+step,towns.size()));
        town=t.id;mode=t.autonomy;mask=t.permittedRanks;
        draft=new Draft(Kind.FARM,t.x,t.y,t.z,t.azimuth,1,t.allowance,0);
        loadBlueprint();map.center(draft.anchor());page=null;query=null;wait=0;clearFocus();
    }
    private void navigate(int id){order=id;refresh();}
    private void reopen(boolean upgrade){
        int parent=upgrade?order:draft.parent();
        draft=new Draft(draft.kind(),draft.x(),draft.y(),draft.z(),draft.turn(),draft.hands(),draft.budget(),parent);
        tab=draft.kind().town()?1:0;last=draft;loadBlueprint();refresh();
    }
    private void primary(GuiGraphics g,int x,int y,int w,String text,Runnable action){
        button(g,x,y,w,21,text,wait==0&&action!=null,wait==0?action:null);
    }
    private void pair(GuiGraphics g,int y,String text,Runnable less,Runnable more){
        button(g,315,y,23,18,"−",false,less);center(g,text,339,y+5,162,INK);button(g,502,y,23,18,"+",false,more);
    }
    private void header(GuiGraphics g){
        line(g,tr("title"),39,15,90,GOLD);
        for(int i=0;i<5;i++){
            int next=i;button(g,131+63*i,10,61,20,tr("tab."+i),i==tab,()->tab(next));
        }
        button(g,450,10,78,tr("back"),this::onClose);
    }
    private void status(GuiGraphics g,int y){
        String message;
        if(wait>0)message=tr("waiting");
        else if(Chronicle.current==null)message=tr("inactive");
        else if(page==null)message=cooldown>0?tr("waiting"):tr("retry");
        else if(page.signed())message=tr("issued");
        else if(page.result()!=Reason.OK){
            boolean entrance=page.result()==Reason.ROUTE&&page.order()==0&&tab==0;
            message=(entrance?tr("entry_blocked"):label(page.result()))+"  "+page.problem().toShortString();
        }
        else if(page.order()>0)message=label(page.hold())+(page.hold()==Reason.OK?"":"  "+page.problem().toShortString());
        else message=label(page.result());
        paragraph(g,message,315,y,210,2,page!=null&&page.result()==Reason.OK?GOOD:BAD);
    }
    private String cost(){return tr("cost",draft.wood(),draft.stone(),draft.budget());}
    private void stock(GuiGraphics g,int y){
        if(page==null)return;
        line(g,tr("stock",page.stockWood(),page.stockStone(),page.heldWood(),page.heldStone()),315,y,210,SOFT);
    }
    private void plan(GuiGraphics g){
        boolean fixed=draft.parent()!=0;
        pair(g,49,(fixed?tr("expand")+" ":"")+label(draft.kind()),()->cycle(-1),()->cycle(1));
        paragraph(g,tr("use."+draft.kind().name().toLowerCase(Locale.ROOT)),315,73,210,2,SOFT);
        pair(g,99,"Y "+draft.y()+"  ·  "+tr("face."+draft.turn()),fixed?null:()->move(0,-1,0),fixed?null:()->move(0,1,0));
        if(blueprint!=null)pair(g,120,tr("crew",draft.hands(),blueprint.width(),blueprint.depth(),
            (blueprint.parts.size()+draft.hands()-1)/draft.hands()),()->adjust(-1,0),()->adjust(1,0));
        else line(g,tr("expedition"),315,126,210,INK);
        pair(g,141,cost(),()->adjust(0,-4),()->adjust(0,4));
        stock(g,165);
        int gap=page==null?0:Math.max(0,draft.wood()-page.stockWood())+Math.max(0,draft.stone()-page.stockStone());
        line(g,gap>0?tr("gap",gap):tr("budget"),315,179,210,gap>0?BAD:SOFT);
        status(g,196);
        button(g,315,223,100,18,tr("inspect"),false,this::refresh);
        button(g,419,223,106,18,tr("file"),false,()->request(Action.FILE,0));
        primary(g,315,244,210,tr("review"),page!=null&&page.result()==Reason.OK?()->request(Action.SIGN,0):null);
    }
    private void orders(GuiGraphics g){
        if(page==null||page.order()==0){
            paragraph(g,wait>0?tr("waiting"):page!=null&&page.result()==Reason.DENIED?label(Reason.DENIED):tr("empty"),315,59,210,4,SOFT);
            button(g,315,208,210,tr("refresh"),this::refresh);button(g,315,234,210,tr("new"),()->tab(0));return;
        }
        pair(g,49,"#"+page.order()+"  "+label(draft.kind()),()->navigate(page.previous()),()->navigate(page.next()));
        var phase=page.phase();
        line(g,label(phase)+"  "+page.cursor()+" / "+page.total()+"  "+tr("workers",page.workers(),draft.hands()),315,74,210,INK);
        rect(g,315,87,210,4,0xffc6b38d);rect(g,315,87,page.cursor()*210/Math.max(1,page.total()),4,GOOD);
        line(g,cost(),315,99,210,SOFT);stock(g,113);
        line(g,tr("cargo",page.timber(),page.rock(),page.priority()+1),315,127,210,SOFT);status(g,143);
        button(g,315,174,101,tr("track"),this::track);button(g,420,174,105,tr("refresh"),this::refresh);
        if(page.hold()==Reason.DENIED){
            button(g,315,201,210,tr("adopt"),()->request(Action.ADOPT,0));return;
        }
        if(phase==Phase.DRAFT){
            button(g,315,201,210,tr("edit"),()->reopen(false));
        }else if(phase==Phase.OPEN){
            if(draft.parent()==0&&draft.kind()!=Kind.ROAD)button(g,315,201,210,tr("expand"),()->reopen(true));
            button(g,315,232,210,tr("remove"),()->request(Action.REMOVE,0));return;
        }else if(phase!=Phase.CANCELLED&&phase!=Phase.REMOVED&&phase!=Phase.LOST){
            button(g,315,201,101,tr(page.paused()?"resume":"pause"),()->request(page.paused()?Action.RESUME:Action.PAUSE,0));
            button(g,420,201,105,tr("priority"),()->request(Action.PRIORITY,(page.priority()+1)%3));
        }
        if(phase!=Phase.CANCELLED&&phase!=Phase.REMOVED&&phase!=Phase.RETURNING&&phase!=Phase.REMOVING)
            button(g,315,232,101,tr("cancel"),()->request(Action.CANCEL,0));
    }
    private void policy(GuiGraphics g){
        var m=Chronicle.current;var t=m==null?null:m.town(town);
        if(t==null){paragraph(g,tr("no_town"),315,62,210,5,SOFT);return;}
        pair(g,49,t.name,()->chooseTown(-1),()->chooseTown(1));
        line(g,tr("current",tr("policy."+t.autonomy),t.allowance),315,74,210,INK);
        for(int i=0;i<3;i++){int value=i;button(g,315+71*i,89,68,19,tr("policy."+i),mode==i,()->mode=value);}
        line(g,tr("allow"),315,116,210,SOFT);
        for(int i=0;i<3;i++){int bit=1<<(i+2);button(g,315+71*i,131,68,19,tr("rank."+i),(mask&bit)!=0,()->mask^=bit);}
        pair(g,154,tr("limit",draft.budget()),()->adjust(0,-8),()->adjust(0,8));
        line(g,tr("proposal",t.stage,t.nextBill()),315,181,210,INK);
        if(page!=null)status(g,196);else paragraph(g,tr("rule"),315,196,210,2,SOFT);
        button(g,315,237,101,tr("approve"),t.stage<6?()->request(Action.APPROVE,t.stage+1):null);
        primary(g,420,237,105,tr("grant"),()->request(Action.POLICY,mode|mask));
    }
    private void locatePermit(){
        var at=page.center();zoning=page.policy()&3;projects=page.policy()>>>2;
        edit(Kind.GRANARY,at,draft.turn(),1,page.funds(),0);map.center(at);
    }
    private void district(GuiGraphics g){
        boolean existing=page!=null&&(page.policy()&3)!=2;
        line(g,tr("district"),315,50,210,INK);
        for(int i=0;i<3;i++){int v=i;button(g,315+71*i,65,68,18,tr("policy."+i),zoning==i,()->zoning=v);}
        for(int i=0;i<6;i++){
            int flag=1<<i;
            var kind=Kind.values()[i];
            boolean enabled=zoning==1&&kind!=Kind.BARRACKS;
            button(g,315+71*(i%3),88+21*(i/3),68,18,label(kind),(grant()&flag)!=0,enabled?()->projects^=flag:null);
        }
        pair(g,133,tr("limit",draft.budget()),()->adjust(0,-4),()->adjust(0,4));
        pair(g,154,"Y "+draft.y()+"  ·  "+tr("face."+draft.turn()),()->move(0,-1,0),()->move(0,1,0));
        if(page==null||page.signed()||page.result()!=Reason.OK)status(g,179);
        else if(existing){
            line(g,tr("current",tr("policy."+(page.policy()&3)),page.funds()),315,179,210,INK);
            line(g,page.center().toShortString(),315,193,210,SOFT);
            line(g,(page.policy()>>>2)==0?tr("done"):label(page.waiting()),315,207,210,page.waiting()==Reason.OK?GOOD:BAD);
        }else paragraph(g,tr("district_help"),315,179,210,4,SOFT);
        button(g,315,237,101,tr("locate_permit"),existing?this::locatePermit:null);
        primary(g,420,237,105,tr(zoning==2?"reclaim":"grant"),
            zoning==2&&!existing?null:()->request(Action.DISTRICT,zoning|grant()<<2));
    }
    private void confirmation(GuiGraphics g){
        var a=page.action();
        line(g,tr("review")+"  /  "+(district()?tr("tab.4"):label(draft.kind())),315,55,210,INK);
        line(g,draft.anchor().toShortString()+"  "+tr("face."+draft.turn()),315,74,210,SOFT);
        if(district()){
            line(g,tr("current",tr("policy."+zoning),draft.budget()),315,94,210,INK);
            var list=new StringJoiner(" / ");
            for(int i=0;i<6;i++)if((grant()&(1<<i))!=0)list.add(label(Kind.values()[i]));
            paragraph(g,list.toString(),315,110,210,3,SOFT);
        }else if(tab==3){
            var t=Chronicle.current.town(town);
            if(t!=null)line(g,t.name+"  "+tr("policy."+mode)+"  "+tr("limit",draft.budget()),315,94,210,INK);
        }else{
            line(g,cost(),315,94,210,INK);stock(g,110);
            if(page.order()>0)line(g,"#"+page.order()+"  "+tr("cargo",page.timber(),page.rock(),page.priority()+1),315,126,210,SOFT);
        }
        paragraph(g,district()&&zoning==2?tr("stop_district"):tr("confirm."+a.name().toLowerCase(Locale.ROOT)),315,147,210,6,
            a==Action.REMOVE||a==Action.CANCEL?BAD:GOOD);
        button(g,315,234,101,tr("edit"),wait==0?this::refresh:null);
        primary(g,420,234,105,tr("seal"),this::confirm);
    }
    @Override void paint(GuiGraphics g,float partial){
        header(g);rect(g,302,37,235,237,OAK);paper(g,305,40,229,230);
        if(field)rect(g,3,37,299,237,0x16122828);
        else{rect(g,3,37,299,237,OAK);map.paint(g,draft,page);}
        if(!review()){
            button(g,10,244,39,"−",()->map.zoom(-1));button(g,52,244,39,"+",()->map.zoom(1));
            if(plotting()){
                button(g,94,244,62,tr("here"),this::locate);button(g,159,244,59,tr("rotate"),this::rotate);
            }
            if(!district())button(g,221,244,74,tr(field?"map":"field"),()->field=!field);
        }
        if(review())confirmation(g);else if(tab==2)orders(g);else if(tab==3)policy(g);else if(district())district(g);else plan(g);
        line(g,("X "+draft.x()+"   Y "+draft.y()+"   Z "+draft.z()),11,282,193,GOLD);
        line(g,tr(district()?"keys.district":field?"keys.field":"keys.map"),206,282,324,PALE);
    }
    int labelWidth(String value){return font.width(value);}
    Building blueprint(){return blueprint;}
    Building ghost(){return field?blueprint:null;}
    BlockPos problem(){return page!=null&&page.result()!=Reason.OK?page.problem():null;}
    @Override public boolean mouseClicked(double x,double y,int button){
        int a=px(x),b=py(y);
        if(!review()&&!field&&map.begin(a,b,button))return true;
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(map.drag(px(x),py(y)))return true;return super.mouseDragged(x,y,b,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int b){
        if(map.end(px(x),py(y)))return true;return super.mouseReleased(x,y,b);
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(!review()&&delta!=0&&px(x)<302){map.zoom(delta>0?1:-1);return true;}
        return super.mouseScrolled(x,y,delta);
    }
    @Override public boolean keyPressed(int k,int scan,int mods){
        if(Compass.key!=null&&Compass.key.matches(k,scan)){onClose();return true;}
        if(!review()&&plotting())switch(k){
            case GLFW.GLFW_KEY_LEFT-> {move(-1,0,0);return true;}
            case GLFW.GLFW_KEY_RIGHT-> {move(1,0,0);return true;}
            case GLFW.GLFW_KEY_UP-> {move(0,0,-1);return true;}
            case GLFW.GLFW_KEY_DOWN-> {move(0,0,1);return true;}
            case GLFW.GLFW_KEY_R-> {rotate();return true;}
            case GLFW.GLFW_KEY_F-> {if(!district())field=!field;return true;}
        }
        return super.keyPressed(k,scan,mods);
    }
}
