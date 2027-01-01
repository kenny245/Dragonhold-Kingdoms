package realm.kingdoms.client;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.Works.*;
import static realm.kingdoms.BuildingWire.*;

/** MineColonies-inspired 3D build tool for town plots, with one-click toggle to
 * the top-down PlotMap for frontier founding, district zoning and work orders. */
public final class Planner extends PaperScreen {
    private static Draft cityDraft,townDraft;
    private List<Kind> recommendations=List.of();
    private List<Spot> choices=List.of();
    private boolean deciding,submitting;
    private int searchCooldown;
    private final Screen back;
    private final PlotMap map;
    private Draft draft;
    private Page page;
    private Query query;
    private int tab,order,wait,age,cooldown,town,mode=2,mask=28;
    private int rebuildOrder,rebuildRevision,rebuildTicks;
    private long rebuildSeal;
    private boolean field=true;
    private int zoning=1,projects=3;
    boolean district(){return tab==4;}
    private boolean plotting(){return tab<2||district();}
    private boolean field3d(){return tab==0&&field;}
    @Override boolean framed(){return !field3d();}
    private int grant(){return zoning==2?0:zoning==0?63:projects&~(1<<Kind.BARRACKS.ordinal());}
    private Building blueprint;
    private static String tr(String k,Object... args){return word("works."+k,args);}
    private static String label(Enum<?> key){return tr((key instanceof Kind?"kind.":key instanceof Reason?"reason.":"phase.")+key.name().toLowerCase(Locale.ROOT));}
    static void reset(){cityDraft=townDraft=null;FieldOutline.clearWalk();}
    private void remember(){
        if(draft.kind().town())townDraft=draft;else cityDraft=draft;
    }
    private static BlockPos ground(Minecraft mc){
        var hit=mc.player.pick(48,1,false);
        if(hit instanceof BlockHitResult b&&hit.getType()==HitResult.Type.BLOCK){
            var at=b.getBlockPos();
            if(mc.level.hasChunkAt(at)){
                var state=mc.level.getBlockState(at);
                boolean tuft=state.is(Blocks.GRASS)||state.is(Blocks.SNOW)||state.is(Blocks.FERN);
                if(tuft||b.getDirection()==net.minecraft.core.Direction.UP&&state.getFluidState().isEmpty()&&
                        !state.hasBlockEntity()&&state.isFaceSturdy(mc.level,at,net.minecraft.core.Direction.UP))
                    return tuft?at:at.above();
            }
        }
        var at=mc.player.blockPosition().relative(mc.player.getDirection(),9);
        int y=PlotMap.footing(at.getX(),at.getZ());
        return y==Integer.MIN_VALUE?at:at.atY(y);
    }
    static void openRecommended(Screen back,List<Kind> kinds){
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.level==null)return;
        FieldOutline.clearWalk();
        var suggested=kinds.stream().filter(k->!k.town()).distinct().limit(3).toList();
        var at=ground(mc);
        var draft=new Draft(suggested.isEmpty()?Kind.GRANARY:suggested.get(0),at.getX(),at.getY(),at.getZ(),0,1,48,0);
        var planner=new Planner(back,draft,true);planner.recommendations=suggested;
        mc.setScreen(planner);
    }
    static void open(Screen back,BlockPos focus){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;
        FieldOutline.clearWalk();
        var at=focus==null?ground(mc):focus;
        int y=focus==null?Integer.MIN_VALUE:PlotMap.footing(at.getX(),at.getZ());
        if(y!=Integer.MIN_VALUE)at=at.atY(y);
        var start=focus==null&&cityDraft!=null?cityDraft:new Draft(Kind.GRANARY,at.getX(),at.getY(),at.getZ(),0,1,48,0);
        mc.setScreen(new Planner(back,start,!start.kind().town()));
    }
    static void resumeWalk(){
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||!FieldOutline.walking())return;
        var d=FieldOutline.walkDraft();var b=FieldOutline.walkBack();
        FieldOutline.clearWalk();
        mc.setScreen(new Planner(b,d,true));
    }
    static void orders(Screen back){
        open(back,null);
        if(Minecraft.getInstance().screen instanceof Planner p)p.tab(2);
    }
    private Planner(Screen back,Draft d,boolean start3d){
        super(tr("title"));this.back=back;draft=d;
        map=new PlotMap(this,d.anchor());tab=d.kind().town()?1:0;
        field=tab==0&&start3d;
        loadBlueprint();
    }
    private void loadBlueprint(){blueprint=draft.kind().town()?null:draft.plan();}
    @Override protected void init(){super.init();if(query==null)refresh();}
    @Override public void onClose(){
        if(submitting)return;
        if(deciding){deciding=false;clearFocus();return;}
        if(review()){refresh();return;}
        if(plotting())remember();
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
        if(searchCooldown>0)searchCooldown--;
        if(wait>0&&--wait==0){
            query=null;page=null;
            if(submitting){
                submitting=deciding=false;order=0;tab(2);
            }
        }
        if(cooldown>0&&--cooldown==0)refresh();
        if(rebuildTicks>0)rebuildTicks--;
        if(++age>=60&&(tab==2||tab==1&&page!=null&&page.result()==Reason.UNSEEN)&&!review()&&wait==0)refresh();
    }
    private boolean quoted(){return page!=null&&page.proof()!=0&&query!=null&&page.query()==query.id();}
    private boolean inline(){return quoted()&&(page.action()==Action.PREVIEW||page.action()==Action.FIND);}
    private boolean review(){return quoted()&&(!inline()||deciding);}
    private boolean canFind(){return !submitting&&wait==0&&searchCooldown==0;}
    private void start(){
        if(submitting||wait>0||page==null||page.result()!=Reason.OK)return;
        if(!inline()){request(Action.SIGN,0);return;}
        if(page.impact().conflict()){deciding=true;clearFocus();}
        else confirm();
    }
    private void request(Action action,int value){
        if(Chronicle.current==null||submitting||action==Action.FIND&&!canFind())return;
        if(action==Action.FIND)searchCooldown=20;
        deciding=false;age=cooldown=0;page=null;clearFocus();wait=100;
        long id=UUID.randomUUID().getLeastSignificantBits();if(id==0)id=1;
        query=new Query(id,0,action,order,tab==3?128+town:0,value,draft);send(query);
    }
    private void refresh(){
        if(district())request(Action.AREA,0);else if(tab==2)request(Action.LIST,0);else if(tab<2)request(Action.PREVIEW,0);
        else{page=null;query=null;wait=age=cooldown=0;clearFocus();}
    }
    private void confirm(){
        if(!quoted()||wait>0||submitting)return;
        boolean build=inline()||page.action()==Action.SIGN&&!draft.kind().town();
        boolean conflict=build&&page.impact().conflict();
        if(conflict&&!review())return;
        submitting=true;wait=100;clearFocus();
        send(build?Query.build(query.id(),page.proof(),draft,conflict):query.signed(page.proof()));
    }
    public static void receive(Page incoming){
        if(!(Minecraft.getInstance().screen instanceof Planner p)||p.query==null||p.query.id()!=incoming.query())return;
        p.page=incoming;p.submitting=p.deciding=false;p.wait=p.age=0;p.clearFocus();
        if(incoming.signed())p.choices=List.of();
        if(incoming.action()==Action.FIND&&p.tab<2){
            p.choices=incoming.choices();p.draft=incoming.draft();p.remember();p.loadBlueprint();p.map.center(p.draft.anchor());
        }
        if(incoming.signed()&&incoming.action()==Action.RETIRE){p.order=0;p.refresh();return;}
        if(incoming.signed()&&p.tab<2&&incoming.order()>0){p.tab=2;p.field=false;p.order=incoming.order();}
        if(p.tab==2&&incoming.order()>0){
            p.order=incoming.order();p.draft=incoming.draft();p.loadBlueprint();p.map.center(p.draft.anchor());
        }
        if(incoming.signed()&&incoming.action()==Action.CANCEL)p.order=0;
        if(incoming.signed()&&incoming.action()==Action.SIGN&&p.draft.kind().town())p.order=0;
    }
    private void tab(int next){
        if(submitting)return;
        choices=List.of();
        if(plotting())remember();
        field=next==0;tab=next;
        if(next<2){
            var previous=next==1?townDraft:cityDraft;
            if(previous!=null)draft=previous;
            if(next==1&&!draft.kind().town())kind(Kind.FARM);
            if(next==0&&draft.kind().town())kind(Kind.GRANARY);
            loadBlueprint();map.center(draft.anchor());
        }else if(next==3)chooseTown(0);
        else if(district()){
            if(cityDraft!=null)draft=cityDraft;
            if(draft.kind().town()||draft.parent()!=0)kind(Kind.GRANARY);
            map.center(draft.anchor());
        }
        refresh();
    }
    private void edit(Kind k,BlockPos at,int facing,int hands,int budget,int parent){
        if(submitting)return;
        choices=List.of();deciding=false;
        draft=new Draft(k,at.getX(),at.getY(),at.getZ(),Math.floorMod(facing,4),Math.max(1,Math.min(4,hands)),
            Math.max(0,Math.min(1024,budget)),parent);
        remember();loadBlueprint();page=null;query=null;wait=0;clearFocus();cooldown=4;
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
    private void stepView(int forward,int right){
        if(!plotting()||draft.parent()!=0||minecraft.player==null)return;
        var dir=minecraft.player.getDirection();
        var side=dir.getClockWise();
        move(dir.getStepX()*forward+side.getStepX()*right,0,dir.getStepZ()*forward+side.getStepZ()*right);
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
    private void aimGround(){
        if(draft.parent()!=0||minecraft.player==null||minecraft.level==null)return;
        var hit=minecraft.player.pick(48,0,false);
        if(hit instanceof BlockHitResult b&&hit.getType()==HitResult.Type.BLOCK){
            var at=b.getBlockPos();
            var s=minecraft.level.getBlockState(at);
            int y=s.is(Blocks.GRASS)||s.is(Blocks.SNOW)||s.is(Blocks.FERN)?at.getY():at.getY()+1;
            edit(draft.kind(),new BlockPos(at.getX(),y,at.getZ()),draft.turn(),draft.hands(),draft.budget(),0);
            map.center(draft.anchor());
            return;
        }
        locate();
    }
    private void walkAround(){
        if(!field3d()||draft.kind().town())return;
        remember();
        FieldOutline.startWalk(draft,back);
        minecraft.setScreen(null);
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
        tab=draft.kind().town()?1:0;field=tab==0;remember();loadBlueprint();refresh();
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
    private String statusText(){
        if(wait>0)return tr("waiting");
        if(Chronicle.current==null)return tr("inactive");
        if(page==null)return cooldown>0?tr("waiting"):tr("retry");
        if(page.signed())return tr("issued");
        if(page.result()!=Reason.OK){
            if(page.result()==Reason.SUPPLIES){
                var r=Chronicle.current.realms[0];
                int grain=Math.max(0,r.costAt(1,1)+Expanse.SURVIVAL_GRAIN-page.stockFood());
                int timber=Math.max(0,r.costAt(1,2)-page.stockWood()),stone=Math.max(0,r.costAt(1,3)-page.stockStone());
                return grain+timber+stone>0?tr("camp.short",grain,timber,stone):label(Reason.SUPPLIES);
            }
            if(page.action()==Action.FIND&&page.result()==Reason.NO_SITE)return tr(tab==1?"camp.none":"none_near");
            boolean entrance=page.result()==Reason.ROUTE&&page.order()==0&&tab==0;
            if(page.result()==Reason.OCCUPIED&&page.order()>0)return "#"+page.order()+" "+label(page.result())+" "+page.problem().toShortString();
            return (entrance?tr("entry_blocked"):label(page.result()))+"  "+page.problem().toShortString();
        }
        if(tab==2&&page.hold()==Reason.DENIED&&page.phase().adoptable()&&page.phase().cancellable())
            return tr("adopt_or_cancel");
        if(page.order()>0)return label(page.hold())+(page.hold()==Reason.OK?"":"  "+page.problem().toShortString());
        return label(page.result());
    }
    private void status(GuiGraphics g,int y){
        paragraph(g,statusText(),315,y,210,2,page!=null&&page.result()==Reason.OK?GOOD:BAD);
    }
    private int material(int which){
        var sim=Chronicle.current;
        if(sim!=null&&draft.kind().town())return sim.realms[0].costAt(1,which);
        return which==2?draft.wood():draft.stone();
    }
    private boolean campSearch(){return tab==1&&Chronicle.current!=null&&Chronicle.current.continent;}
    private String expedition(){return tr("expedition",Chronicle.current==null?Expanse.cost(1,1):material(1));}
    private String cost(){return tr("cost",material(2),material(3),draft.budget());}
    private void stock(GuiGraphics g,int y){
        if(page==null)return;
        line(g,tr("stock",page.stockWood(),page.stockStone(),page.heldWood(),page.heldStone()),315,y,210,SOFT);
    }

    /** Unobstructed MineColonies-style 3D build toolbar: top quick selector +
     * bottom camera-relative spatial dock + centered confirmation modal. */
    private void trySpot(Spot choice){
        if(submitting)return;
        var list=choices;edit(draft.kind(),choice.at(),choice.turn(),draft.hands(),draft.budget(),0);
        choices=list;map.center(draft.anchor());
    }
    private String impact(){
        var need=page.impact().after();
        return tr("short_party",need.grain(),need.wood(),need.stone());
    }
    private void spots(GuiGraphics g){
        if(choices.isEmpty())return;
        hudPanel(g,14,58,512,22);
        for(int i=0;i<choices.size();i++){
            var c=choices.get(i);int x=20+i*168;
            boolean chosen=draft.anchor().equals(c.at())&&draft.turn()==c.turn();
            String text=tr(i==0?"pick":"alternate",i+1,c.access(),c.pads());
            if(hit(x,61,164,16))hint(tr("spot",c.at().toShortString(),tr("face."+c.turn()),c.access(),c.pads(),c.roads()));
            pill(g,x,61,164,16,text,chosen,false,()->trySpot(c));
        }
    }
    private void paint3d(GuiGraphics g){
        // 1. Top floating nav strip
        hudPanel(g,14,6,512,24);
        line(g,tr("title"),22,14,68,GOLD);
        for(int i=0;i<5;i++){
            int next=i;
            pill(g,94+i*71,9,68,18,tr("tab."+i),i==tab,false,()->tab(next));
        }
        pill(g,456,9,64,18,tr("back"),false,false,this::onClose);

        // 2. Direct building type quick-select strip (or expansion badge)
        if(!review()){
            hudPanel(g,14,33,512,22);
            if(draft.parent()==0&&!recommendations.isEmpty()){
                line(g,tr("recommended"),22,40,74,GOLD);
                for(int i=0;i<recommendations.size();i++){
                    var kind=recommendations.get(i);
                    int x=96+i*107;
                    if(hit(x,36,104,16))hint(tr("use."+kind.name().toLowerCase(Locale.ROOT)));
                    pill(g,x,36,104,16,label(kind),draft.kind()==kind,false,()->kind(kind));
                }
                pill(g,421,36,98,16,tr("all"),false,false,()->{recommendations=List.of();clearFocus();});
            }else if(draft.parent()==0){
                int count=Kind.FARM.ordinal();
                int bw=(500-(count-1)*3)/count;
                for(int i=0;i<count;i++){
                    var k=Kind.values()[i];
                    int bx=20+i*(bw+3);
                    if(hit(bx,36,bw,16))hint(tr("use."+k.name().toLowerCase(Locale.ROOT)));
                    pill(g,bx,36,bw,16,label(k),draft.kind()==k,false,()->kind(k));
                }
            }else{
                line(g,tr("expand")+"  ·  "+label(draft.kind())+"  ·  "+
                    tr("use."+draft.kind().name().toLowerCase(Locale.ROOT)),22,40,496,GOLD);
            }
        }

        // 3. Centered compact confirmation modal over live 3D ghost
        if(review()){
            int cx=140,cy=46,cw=260,ch=200;
            rect(g,cx-2,cy-2,cw+4,ch+4,OakTheme.OAK_OUTLINE);
            paper(g,cx,cy,cw,ch);
            confirmationAt(g,cx+16,cy+14,cw-32,ch-28);
            return;
        }

        spots(g);
        // 4. Bottom MineColonies compact floating dock (cleanly above vanilla hotbar)
        int dx=14,dy=215,dw=512,dh=59;
        hudPanel(g,dx,dy,dw,dh);

        // Row 1: live buildability status + cost vs stock + elevation/facing/coords
        boolean ok=page!=null&&page.result()==Reason.OK;
        String liveStatus=ok?"✓ "+tr("ok_short")+(footings()==0?"":" · "+tr("pads",Long.bitCount(footings()))):statusText();
        if(ok&&page.impact().conflict()){liveStatus=impact();ok=false;}
        line(g,liveStatus,dx+8,dy+5,232,ok?0xff7ef0a6:wait>0||page==null?GOLD:0xffff8a7a);
        String mat=page==null?cost():tr("stock_short",material(2),page.stockWood(),material(3),page.stockStone());
        boolean shortMat=page!=null&&(material(2)>page.stockWood()||material(3)>page.stockStone());
        line(g,mat,dx+244,dy+5,134,shortMat?0xffff8a7a:0xfff4e3c2);
        String geo="Y"+draft.y()+" "+tr("face."+draft.turn())+"  "+draft.x()+", "+draft.z();
        center(g,geo,dx+380,dy+5,126,0xffd7be98);

        // Row 2: camera-relative D-pad, Y elevation, rotate, aim-to-ground, walk-around, 2D map toggle
        boolean fixed=draft.parent()!=0;
        int r2=dy+19;
        pill(g,dx+8,r2,30,17,"↑"+tr("fwd"),false,false,fixed?null:()->stepView(1,0));
        pill(g,dx+40,r2,30,17,"↓"+tr("bwd"),false,false,fixed?null:()->stepView(-1,0));
        pill(g,dx+72,r2,30,17,"←"+tr("left"),false,false,fixed?null:()->stepView(0,-1));
        pill(g,dx+104,r2,30,17,"→"+tr("right"),false,false,fixed?null:()->stepView(0,1));
        pill(g,dx+140,r2,24,17,"Y+",false,false,fixed?null:()->move(0,1,0));
        pill(g,dx+166,r2,24,17,"Y−",false,false,fixed?null:()->move(0,-1,0));
        pill(g,dx+196,r2,64,17,tr("rotate"),false,false,fixed?null:this::rotate);
        pill(g,dx+263,r2,58,17,tr("aim"),false,false,fixed?null:this::aimGround);
        pill(g,dx+324,r2,58,17,tr("walk"),false,false,this::walkAround);
        pill(g,dx+385,r2,56,17,tr("map")+" [F]",false,false,()->field=false);
        pill(g,dx+444,r2,60,17,tr("inspect"),false,false,this::refresh);

        // Row 3: crew, budget, save draft, confirm build (emerald accent!)
        int r3=dy+39;
        pill(g,dx+8,r3,18,16,"−",false,false,()->adjust(-1,0));
        center(g,tr("hands_short",draft.hands()),dx+27,r3+4,46,0xfff2e3c8);
        pill(g,dx+74,r3,18,16,"+",false,false,()->adjust(1,0));

        pill(g,dx+100,r3,18,16,"−",false,false,()->adjust(0,-4));
        center(g,tr("budget_short",draft.budget()),dx+119,r3+4,52,0xfff2e3c8);
        pill(g,dx+172,r3,18,16,"+",false,false,()->adjust(0,4));

        if(!fixed)pill(g,dx+198,r3,92,16,tr("find"),false,false,canFind()?()->request(Action.FIND,0):null);
        pill(g,dx+296,r3,64,16,tr("file"),false,false,()->request(Action.FILE,0));
        boolean ready=inline()&&wait==0;
        pill(g,dx+364,r3,140,16,tr(ready&&page.impact().conflict()?"decide":"start"),false,ok,ready?this::start:null);
    }

    private void plan(GuiGraphics g){
        boolean fixed=draft.parent()!=0;
        pair(g,49,(fixed?tr("expand")+" ":"")+label(draft.kind()),()->cycle(-1),()->cycle(1));
        paragraph(g,tr("use."+draft.kind().name().toLowerCase(Locale.ROOT)),315,73,210,2,SOFT);
        pair(g,99,"Y "+draft.y()+"  ·  "+tr("face."+draft.turn()),fixed?null:()->move(0,-1,0),fixed?null:()->move(0,1,0));
        if(blueprint!=null)pair(g,120,tr("crew",draft.hands(),blueprint.width(),blueprint.depth(),
            (blueprint.parts.size()+draft.hands()-1)/draft.hands()),()->adjust(-1,0),()->adjust(1,0));
        else{
            var m=Chronicle.current;
            boolean risk=m!=null&&Chronicle.owner&&!m.realms[0].fiscal.canStart(m,m.realms[0]);
            line(g,risk?tr("risk"):expedition(),315,126,210,risk?BAD:INK);
        }
        pair(g,141,cost(),()->adjust(0,-4),()->adjust(0,4));
        stock(g,165);
        int gap=page==null?0:Math.max(0,material(2)-page.stockWood())+Math.max(0,material(3)-page.stockStone());
        line(g,gap>0?tr("gap",gap):tr("budget"),315,179,210,gap>0?BAD:SOFT);
        status(g,196);
        if((tab==0||campSearch())&&!fixed)button(g,315,223,100,18,tr(tab==1?"camp.find":"find"),false,canFind()?()->request(Action.FIND,0):null);
        else button(g,315,223,100,18,tr("inspect"),false,this::refresh);
        button(g,419,223,106,18,tr("file"),false,()->request(Action.FILE,0));
        primary(g,315,244,210,tr(tab==1?"review":inline()&&page.impact().conflict()?"decide":"start"),
            page!=null&&page.result()==Reason.OK&&wait==0?this::start:null);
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
        if(page.result()==Reason.DENIED||page.result()==Reason.OUTSIDE)return;
        if(phase==Phase.CANCELLED||phase==Phase.REMOVED){
            if(page.hold()==Reason.REBUILDABLE&&Chronicle.owner&&Chronicle.current!=null){
                int rev=Chronicle.current.steward.revision;
                long seal=Chronicle.current.authoritySeal(page.site());
                boolean confirm=rebuildTicks>0&&rebuildOrder==page.order()&&rebuildRevision==rev&&rebuildSeal==seal;
                button(g,315,201,210,tr(confirm?"rebuild.confirm":"rebuild"),()->{
                    if(!confirm){rebuildTicks=100;rebuildRevision=rev;rebuildSeal=seal;rebuildOrder=page.order();return;}
                    rebuildTicks=0;Chronicle.rebuild(rev,page.order(),seal);
                    age=50;
                });
            }
            return;
        }
        if(page.hold()==Reason.DENIED&&phase.adoptable()){
            button(g,315,201,210,tr("adopt"),()->request(Action.ADOPT,0));
        }else if(phase==Phase.DRAFT){
            button(g,315,201,210,tr("edit"),()->reopen(false));
        }else if(phase==Phase.OPEN){
            if(draft.parent()==0&&draft.kind()!=Kind.ROAD)button(g,315,201,210,tr("expand"),()->reopen(true));
            button(g,315,232,101,tr("remove"),()->request(Action.REMOVE,0));
            button(g,420,232,105,tr("retire"),()->request(Action.RETIRE,0));return;
        }else if(phase==Phase.REMOVING){
            button(g,315,201,101,tr(page.paused()?"resume":"pause"),()->request(page.paused()?Action.RESUME:Action.PAUSE,0));
            button(g,420,201,105,tr("priority"),()->request(Action.PRIORITY,(page.priority()+1)%3));
            button(g,315,232,210,tr("retire"),()->request(Action.RETIRE,0));return;
        }else if(phase.schedulable()){
            button(g,315,201,101,tr(page.paused()?"resume":"pause"),()->request(page.paused()?Action.RESUME:Action.PAUSE,0));
            button(g,420,201,105,tr("priority"),()->request(Action.PRIORITY,(page.priority()+1)%3));
        }
        if(phase.cancellable())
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
    private void confirmationAt(GuiGraphics g,int x,int y,int w,int h){
        var a=inline()?Action.SIGN:page.action();
        if(a==Action.SIGN&&page.impact().conflict()){
            line(g,tr("decide")+"  /  "+label(draft.kind()),x,y,w,INK);
            line(g,draft.anchor().toShortString()+"  ·  "+cost(),x,y+17,w,SOFT);
            paragraph(g,impact(),x,y+35,w,2,BAD);
            paragraph(g,tr("priority_tip"),x,y+62,w,3,SOFT);
            primary(g,x,y+h-69,w,tr("build_first"),this::confirm);
            button(g,x,y+h-45,w,20,tr("party_first"),false,wait==0?()->{remember();minecraft.setScreen(back);}:null);
            button(g,x,y+h-21,w,20,tr("different"),false,wait==0?()->{deciding=false;refresh();}:null);
            return;
        }
        line(g,tr("review")+"  /  "+(district()?tr("tab.4"):label(draft.kind())),x,y,w,INK);
        line(g,draft.anchor().toShortString()+"  "+tr("face."+draft.turn()),x,y+17,w,SOFT);
        if(district()){
            line(g,tr("current",tr("policy."+zoning),draft.budget()),x,y+36,w,INK);
            var list=new StringJoiner(" / ");
            for(int i=0;i<6;i++)if((grant()&(1<<i))!=0)list.add(label(Kind.values()[i]));
            paragraph(g,list.toString(),x,y+52,w,3,SOFT);
        }else if(tab==3){
            var t=Chronicle.current.town(town);
            if(t!=null)line(g,t.name+"  "+tr("policy."+mode)+"  "+tr("limit",draft.budget()),x,y+36,w,INK);
        }else{
            line(g,cost(),x,y+36,w,INK);
            if(page!=null)line(g,tr("stock",page.stockWood(),page.stockStone(),page.heldWood(),page.heldStone()),x,y+52,w,SOFT);
            if(a==Action.SIGN&&draft.kind().town())line(g,expedition(),x,y+68,w,INK);
            if(a==Action.SIGN&&footings()!=0)line(g,tr("pads",Long.bitCount(footings())),x,y+68,w,INK);
            if(page.order()>0)line(g,"#"+page.order()+"  "+tr("cargo",page.timber(),page.rock(),page.priority()+1),x,y+68,w,SOFT);
        }
        paragraph(g,district()&&zoning==2?tr("stop_district"):tr("confirm."+a.name().toLowerCase(Locale.ROOT)),x,y+86,w,5,
            a==Action.REMOVE||a==Action.RETIRE||a==Action.CANCEL?BAD:GOOD);
        int bw=(w-8)/2;
        button(g,x,y+h-21,bw,21,tr("edit"),false,wait==0?this::refresh:null);
        primary(g,x+bw+8,y+h-21,w-bw-8,tr("seal"),this::confirm);
    }
    @Override void paint(GuiGraphics g,float partial){
        if(submitting){
            hudPanel(g,130,131,280,36);center(g,tr("signing"),140,145,260,GOLD);return;
        }
        if(field3d()){paint3d(g);return;}
        header(g);rect(g,302,37,235,237,OAK);paper(g,305,40,229,230);
        rect(g,3,37,299,237,OAK);map.paint(g,draft,page);
        if(!review()){
            button(g,10,244,39,"−",()->map.zoom(-1));button(g,52,244,39,"+",()->map.zoom(1));
            if(plotting()){
                button(g,94,244,62,tr("here"),this::locate);button(g,159,244,59,tr("rotate"),this::rotate);
            }
            if(tab==0){
                button(g,221,244,74,tr("field"),()->field=true);
                for(int i=0;i<choices.size();i++){
                    var c=choices.get(i);
                    button(g,10+i*96,219,93,18,"#"+(i+1)+" · "+tr("pads",c.pads()),c.at().equals(draft.anchor()),()->trySpot(c));
                }
            }
        }
        if(review())confirmationAt(g,315,55,210,200);
        else if(tab==2)orders(g);else if(tab==3)policy(g);else if(district())district(g);else plan(g);
        line(g,("X "+draft.x()+"   Y "+draft.y()+"   Z "+draft.z()),11,282,193,GOLD);
        line(g,tr(district()?"keys.district":tab==0?"keys.field":campSearch()?"keys.camp":"keys.map"),206,282,324,PALE);
    }
    int labelWidth(String value){return font.width(value);}
    Building blueprint(){return blueprint;}
    Building ghost(){return field3d()?blueprint:null;}
    long footings(){return page==null||!draft.equals(page.draft())?0:page.footings();}
    BlockPos problem(){return page!=null&&page.result()!=Reason.OK?page.problem():null;}
    @Override public boolean mouseClicked(double x,double y,int button){
        int a=px(x),b=py(y);
        if(!review()&&!field3d()&&map.begin(a,b,button))return true;
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(!field3d()&&map.drag(px(x),py(y)))return true;return super.mouseDragged(x,y,b,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int b){
        if(!field3d()&&map.end(px(x),py(y)))return true;return super.mouseReleased(x,y,b);
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(!review()&&!field3d()&&delta!=0&&px(x)<302){map.zoom(delta>0?1:-1);return true;}
        return super.mouseScrolled(x,y,delta);
    }
    @Override public boolean keyPressed(int k,int scan,int mods){
        if(Compass.key!=null&&Compass.key.matches(k,scan)){onClose();return true;}
        if(!review()&&!submitting&&plotting())switch(k){
            case GLFW.GLFW_KEY_LEFT-> {if(field3d())stepView(0,-1);else move(-1,0,0);return true;}
            case GLFW.GLFW_KEY_RIGHT-> {if(field3d())stepView(0,1);else move(1,0,0);return true;}
            case GLFW.GLFW_KEY_UP-> {if(field3d())stepView(1,0);else move(0,0,-1);return true;}
            case GLFW.GLFW_KEY_DOWN-> {if(field3d())stepView(-1,0);else move(0,0,1);return true;}
            case GLFW.GLFW_KEY_PAGE_UP-> {move(0,1,0);return true;}
            case GLFW.GLFW_KEY_PAGE_DOWN-> {move(0,-1,0);return true;}
            case GLFW.GLFW_KEY_G-> {if((tab==0||campSearch())&&!review()&&canFind()&&draft.parent()==0)request(Action.FIND,0);return true;}
            case GLFW.GLFW_KEY_R-> {rotate();return true;}
            case GLFW.GLFW_KEY_F-> {if(tab==0)field=!field;return true;}
        }
        return super.keyPressed(k,scan,mods);
    }
}
