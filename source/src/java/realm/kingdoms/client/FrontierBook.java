package realm.kingdoms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import java.util.*;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.client.Compass.*;
import static realm.kingdoms.client.DeskText.ui;

/** A live border chart, dispatch register and integrated-world charter desk. */
public final class FrontierBook extends Screen {
    static final int W=488,H=266,OX=10,OY=10,S=246,LEFT=267,RIGHT=477,MID=372;
    static final int INK=OakTheme.INK,NAVY=OakTheme.VELLUM,EDGE=OakTheme.BORDER_WARM,TAUPE=OakTheme.BORDER_WARM,
        SEAL=OakTheme.COPPER,MUTED=OakTheme.INK_MUTE,GREEN=OakTheme.INK_EMERALD,TERRA=OakTheme.INK_CRIMSON,
        PALE=OakTheme.INK_SOFT,WHITE=OakTheme.INK;
    static final ResourceLocation MAP=ResourceLocation.tryParse(Kingdoms.ID+":textures/gui/marches.png");
    static final ResourceLocation BLANK=ResourceLocation.tryParse(Kingdoms.ID+":textures/gui/vellum.png");
    static final ResourceLocation[] FLAGS=new ResourceLocation[11];
    static {for(int i=0;i<11;i++)FLAGS[i]=ResourceLocation.tryParse(Kingdoms.ID+":textures/gui/seal_"+i+".png");}
    static int realm=0,place=0;
    int ox,oy,mode,offset,confirm,hover=-1,page,event,war;
    private DeskText ink;
    boolean requested;
    float scale;
    private String tip="";
    private final BorderLayer borders=new BorderLayer(OX,OY,S,S,false);
    final List<Town> view=new ArrayList<>();
    private final Screen source;
    public FrontierBook(){this(null);}
    FrontierBook(Screen source){super(Component.literal(ui("frontier")));this.source=source;}
    public static void reset(){realm=0;place=0;}
    @Override protected void init(){
        scale=Math.min(2.65f,Math.min((width-8)/(float)W,(height-8)/(float)H));
        ox=Math.round((width-W*scale)/2);oy=Math.round((height-H*scale)/2);
        confirm=0;orient(Chronicle.current);
    }
    @Override public void tick(){if(confirm>0)confirm--;}
    @Override public boolean isPauseScreen(){return false;}
    private void orient(Expanse m){
        view.clear();if(m==null)return;
        for(Town t:m.towns)if(t.occupier==realm||t.fallen()&&t.builder==realm)view.add(t);
        if(view.isEmpty()){place=0;page=0;}
        else if(!view.contains(m.town(place))){place=view.get(0).id;page=0;}
        else page=view.indexOf(m.town(place))/4;
        offset=Math.min(offset,Math.max(0,m.log.size()-10));
        event=Math.min(event,Math.max(0,m.log.size()-offset-1));
        war=Math.min(war,Math.max(0,m.wars.size()-1));
    }
    private void focus(int id){
        var m=Chronicle.current;
        if(m==null)return;
        Town t=m.town(id);
        if(t==null)return;
        realm=t.fallen()?t.builder:t.occupier;place=id;mode=0;confirm=0;orient(m);turn();
    }
    private void select(int id){
        realm=Math.floorMod(id,8);place=0;mode=0;confirm=0;orient(Chronicle.current);turn();
    }
    private int span(){return Gazette.client!=null&&Gazette.client.wide()?30000:8192;}
    private int px(int block){return OX+S/2+Math.round(block*(float)S/span());}
    private int py(int block){return OY+S/2+Math.round(block*(float)S/span());}
    private static void solid(GuiGraphics g,int x,int y,int w,int h,int col){if(w>0&&h>0)g.fill(x,y,x+w,y+h,col);}
    static void box(GuiGraphics g,int x,int y,int w,int h,int pen,int fill){
        solid(g,x,y,w,h,pen);solid(g,x+1,y+1,w-2,h-2,fill);
    }
    private static void pip(GuiGraphics g,int x,int y,int r,int c){
        for(int i=-r;i<=r;i++)solid(g,x-r+Math.abs(i),y+i,2*r+1-2*Math.abs(i),1,c);
    }
    static void art(GuiGraphics g,ResourceLocation src,int x,int y,int w,int h,int a,int b){
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1,1,1,1);RenderSystem.setShader(GameRenderer::getPositionTexShader);g.blit(src,x,y,w,h,0,0,a,b,a,b);RenderSystem.disableBlend();
    }
    static boolean in(int x,int y,int u,int v,int w,int h){return x>=u&&x<u+w&&y>=v&&y<v+h;}
    private void button(GuiGraphics g,String name,int x,int y,int w,boolean hot,boolean sel){
        button(g,name,x,y,w,OakTheme.Tone.OAK,hot,sel);
    }
    private void button(GuiGraphics g,String name,int x,int y,int w,OakTheme.Tone tone,boolean hot,boolean sel){
        int fg=OakTheme.bevelButton(g,x,y,w,15,tone,hot,sel,true);
        ink.mid(g,name,x+w/2,y+4,w-5,fg);
    }
    private void line(GuiGraphics g,int y){OakTheme.divider(g,LEFT,y,RIGHT-LEFT);}
    private void road(GuiGraphics g,int ax,int az,int bx,int bz,int col){
        int x=px(ax),y=py(az),dx=px(bx)-x,dy=py(bz)-y;
        int len=1+(int)(Math.sqrt(dx*dx+dy*dy)/3);
        for(int j=1;j<len;j++)solid(g,x+dx*j/len,y+dy*j/len,2,1,col);
    }
    private int hit(Expanse m,int x,int y){
        if(!in(x,y,OX,OY,S,S))return -1;
        int best=39,id=-1;
        for(Town t:m.towns){
            int dx=px(t.x)-x,dy=py(t.z)-y,d=dx*dx+dy*dy;
            if(d<best){best=d;id=t.id;}
        }
        if(Gazette.client!=null)for(Site p:Gazette.client.chart())if(p.house()<8&&p.type()==0){
            int dx=px(p.x())-x,dy=py(p.z())-y,d=dx*dx+dy*dy;
            if(d<best){best=d;id=-2-m.original(p.house());}
        }
        return id;
    }
    private void map(GuiGraphics g,Expanse m,int mx,int my){
        box(g,8,8,250,250,OakTheme.BORDER_DARK,OakTheme.OAK_DARK);art(g,Gazette.client!=null&&Gazette.client.north()?MAP:BLANK,OX,OY,S,S,1024,1024);
        borders.draw(g,0,0,S/(double)span());
        hover=hit(m,mx,my);
        if(borders.active()&&hover==-1&&hasShiftDown()&&in(mx,my,OX,OY,S,S)){
            double units=span()/(double)S;
            tip=borders.at((int)Math.round((mx-OX-S/2)*units),(int)Math.round((my-OY-S/2)*units));
        }
        if(Gazette.client!=null)for(var p:Gazette.client.chart()){
            int x=px(p.x()),y=py(p.z());
            if(p.type()==0&&p.house()<8){
                if(m.original(p.house())==realm)pip(g,x,y,9,0xfff9d47c);
                art(g,FLAGS[p.house()],x-5,y-6,11,13,32,40);
                if(borders.active()){
                    // A 1000-block capital is smaller than its crest on the continental overview.
                    // Keep a square of the current ruler's colours beside the historical crest.
                    box(g,x+3,y+2,6,6,INK,0xff000000|Crown.of(m.original(m.ownerOf(p.key()))).rgb());
                }
                if(hover==-2-m.original(p.house()))tip=AtlasNames.realm(p.house())+" · "+AtlasNames.place(p)+
                    (borders.active()?"\n"+BorderLayer.holder(p.key()):"");
            }else if(p.type()==0)box(g,x-2,y-2,5,5,INK,Crown.of(p.house()).rgb()|0xff000000);
        }
        Town selected=m.town(place);
        for(Town t:m.towns){
            int x=px(t.x),y=py(t.z),id=t.occupier;
            int z=Math.max(0,t.zone()*S/span());
            if(z>0&&!BorderLayer.available())solid(g,x-z,y-z,z*2+1,z*2+1,(Crown.of(m.original(id)).rgb()&0xffffff)|0x41000000);
            if(!t.awaitingSite()&&(t==selected||t.stage<1))road(g,t.ax,t.az,t.x,t.z,0xae4d3525);
            if(t.stage<1){
                int tx=px(t.xNow(m.turn)),tz=py(t.zNow(m.turn));
                pip(g,tx,tz,2,INK);pip(g,tx,tz,1,0xfff1c759);
            }
        }
        for(Journey journey:m.journeys){
            if(journey.house!=realm)continue;
            road(g,journey.fromX,journey.fromZ,journey.toX,journey.toZ,0xff38685e);
            double u=journey.fraction(m.turn,m.remainder);
            int x=px(journey.fromX+(int)((journey.toX-journey.fromX)*u));
            int y=py(journey.fromZ+(int)((journey.toZ-journey.fromZ)*u));
            pip(g,x,y,3,INK);pip(g,x,y,2,GREEN);
        }
        for(Battle b:m.wars){
            Town dest=m.town(b.destination);if(dest==null)continue;
            road(g,b.x,b.z,dest.x,dest.z,0xffaa2a17);
            int x=px(b.march(m.turn,b.x,dest.x)),y=py(b.march(m.turn,b.z,dest.z));
            pip(g,x,y,3,0xff7a291a);pip(g,x,y,1,0xffffd0a0);
        }
        for(Town t:m.towns){
            int x=px(t.x),y=py(t.z);
            int color=t.fallen()?0xff594e43:Crown.of(m.original(t.occupier)).rgb()|0xff000000;
            boolean fortified=t.facilities()>=5;
            int r=fortified?3:2;
            boolean chosen=t.id==place||t.id==hover;
            if(chosen||target==128+t.id)box(g,x-5,y-5,11,11,0xff5a341c,GOLD);
            if(t.fallen()){ink.mid(g,"×",x,y-4,10,INK);}
            else if(t.stage<=0){pip(g,x,y,3,0xff4b3328);pip(g,x,y,2,color);}
            else{
                box(g,x-r,y-r,r*2+1,r*2+1,INK,color);
                if(fortified)solid(g,x-3,y-4,2,2,INK);
                if(fortified)solid(g,x+2,y-4,2,2,INK);
                if(t.made>=1)solid(g,x,y,1,1,IVORY);
            }
            if(m.contest(t.id)!=null)solid(g,x-2,y-6,5,2,0xffca3420);
            if(hover==t.id)tip=t.name+"  ·  "+development(t)+"  "+t.x+"  "+t.z+
                (borders.active()?"\n"+borders.at(t.x,t.z):"");
        }
        if(minecraft.player!=null&&minecraft.level.dimension()==Level.OVERWORLD){
            int x=Mth.clamp(px(minecraft.player.getBlockX()),17,249),y=Mth.clamp(py(minecraft.player.getBlockZ()),17,249);
            pip(g,x,y,3,INK);pip(g,x,y,2,IVORY);pip(g,x,y,1,0xffac3823);
        }
        ink.mid(g,AtlasNames.tr("direction.4"),127,19,13,0xff573825);
        String d=ui("day",1+m.turn/DAY,ui("season."+(m.turn/40)%4));
        OakTheme.card(g,16,16,101,14,OakTheme.VELLUM_CARD,OakTheme.BORDER_DARK);
        ink.mid(g,d,66,19,95,OakTheme.INK);
        if(!m.outworks.plans.isEmpty())button(g,AtlasNames.tr("yard.short"),195,217,54,OakTheme.Tone.OAK,in(mx,my,195,217,54,15),false);
        if(!m.convoys.lanes.isEmpty())button(g,AtlasNames.tr("trade.short"),195,235,54,OakTheme.Tone.OAK,in(mx,my,195,235,54,15),false);
        button(g,AtlasNames.tr("reputation"),195,15,54,OakTheme.Tone.OAK,in(mx,my,195,15,54,15),false);
        int urgent=OakTheme.urgentCount(m);
        button(g,ui("court"),137,15,54,urgent>0?OakTheme.Tone.CRIMSON:OakTheme.Tone.COPPER,in(mx,my,137,15,54,15),false);
        if(urgent>0)OakTheme.alertBadge(g,font,183,12,urgent);
        if(in(mx,my,195,15,54,15))tip=AtlasNames.tr("reputation.tip");
        for(int i=0;i<2;i++){
            int y=217+18*i;
            if(i==1&&BorderLayer.available()){
                boolean hot=in(mx,my,16,y,174,15);
                button(g,borders.legend()+"   [N]",16,y,174,OakTheme.Tone.CREAM,hot,borders.active());
                if(hot)tip=borders.help()+"\n"+BorderLayer.label("hint")+"\n"+ui("legend");
                continue;
            }
            String text=i==0?ui("keys."+mode):ui("legend");
            OakTheme.card(g,16,y,174,15,OakTheme.VELLUM_CARD,OakTheme.BORDER_DARK);
            ink.mid(g,text,103,y+4,167,OakTheme.INK_SOFT);
        }
    }
    private void heading(GuiGraphics g,Expanse m,int mx,int my){
        button(g,ui("atlas"),267,11,44,OakTheme.Tone.OAK,in(mx,my,267,11,44,15),false);
        for(int k=0;k<3;k++){
            int x=315+48*k;
            int fg=OakTheme.tab(g,x,11,44,16,mode==k,in(mx,my,x,11,44,16));
            ink.mid(g,ui("tab."+k),x+22,15,40,fg);
        }
        int xFg=OakTheme.bevelButton(g,459,11,18,15,OakTheme.Tone.OAK,in(mx,my,459,11,18,15),false,true);
        ink.mid(g,"×",468,15,14,xFg);
        if(in(mx,my,459,11,18,15))tip=AtlasNames.tr("close",key.getTranslatedKeyMessage().getString());
        for(int h=0;h<8;h++){
            int x=LEFT+h*26;boolean focus=in(mx,my,x,30,24,25);
            OakTheme.card(g,x,30,24,25,h==realm?OakTheme.VELLUM_SEL:focus?OakTheme.VELLUM_HOVER:OakTheme.VELLUM_CARD,
                h==realm?OakTheme.COPPER_DARK:focus?OakTheme.COPPER:OakTheme.BORDER_WARM);
            art(g,FLAGS[AtlasNames.banner(h)],x+4,32,16,20,32,40);
            if(focus)tip=AtlasNames.nation(h);
        }
        String stats=mode==0?ui("stats",m.count(realm),m.people(realm),m.realms[realm].men):
            mode==1?ui("history",m.log.size()):ui("battles",m.wars.size());
        if(m.dead(realm))stats=ui("dissolved",m.realms[realm].extinct-1);
        else if(m.realms[realm].exile>0){
            var t=m.town(m.realms[realm].exile);
            if(t!=null)stats=ui("exile",t.name);
        }
        ink.pair(g,AtlasNames.nation(realm),stats,LEFT,61,RIGHT-LEFT,OakTheme.crestInk(AtlasNames.banner(realm)),OakTheme.INK_SOFT);
        line(g,73);
    }
    private String stage(int rank){return rank==0?ui("uncamped"):ui("stage."+rank);}
    private String condition(Expanse m,Town t){
        if(t.invalidWork())return ui("invalid");
        if(t.awaitingSite())return ui("relocate");
        if(t.frozen)return t.fallen()?ui("ruins"):stage(t.facilities());
        if(t.occupier==0&&m.rebelling())return ui("standby");
        if(t.fallen())return ui("ruins");
        if(!m.active(t.occupier))return ui("halt");
        if(m.contest(t.id)!=null)return ui("siege");
        if(t.stage<0)return ui(t.waiting==1?"waiting.1":"scout");
        if(t.stage==0)return ui("settlers");
        return stage(t.facilities());
    }
    private String development(Town t){
        if(t.fallen())return ui("ruins");
        if(t.awaitingSite())return ui("relocate")+" · "+ui("original");
        if(t.stage<1)return ui(t.stage<0?"scout":"settlers");
        return ui("progress",stage(t.stage),stage(t.made))+(!t.surveyed&&t.facilities()>0?" · "+ui("far"):"");
    }
    private String delay(StatusNote note){return note.render(RoyalText.english());}
    private String cargo(LocalLoad lot,int house){
        String route=lot.source==lot.owner?AtlasNames.arms(lot.owner):AtlasNames.arms(lot.source)+" → "+AtlasNames.arms(lot.owner);
        String state=lot.needsTransfer(house)?ui("cargo.transfer",AtlasNames.arms(house)):ui("cargo."+lot.state);
        return ui("goods."+lot.job)+" "+lot.amount+" · "+route+" · "+state;
    }
    private String progress(Expanse m,Town t){
        if(t.invalidWork())return ui("work.stop");
        if(t.fallen())return ui("revival");
        if(t.frozen)return ui(t.facilities()>0?"upgrade.stop":"camp.stop");
        if(!t.delayReason().isEmpty())return delay(t.delayNote());
        if(!t.roadStatus().isEmpty())return ui("road.stop");
        if(t.stage<=0)return ui("turns",Math.max(0,t.due-m.turn));
        if(t.made<t.stage&&t.surveyed)return ui("building",t.stepPct);
        if(t.stage>=6)return t.surveyed?ui("garrison",t.standing()):ui("far");
        return t.waiting>0?ui("waiting."+Math.min(t.waiting,5)):ui("planning",t.percent());
    }
    private void detail(GuiGraphics g,Expanse m,int mx,int my){
        var r=m.realms[realm];
        int[] yields={r.foodNet,r.woodNet,r.rockNet};
        for(int i=0;i<4;i++){
            int x=LEFT+i*53;
            OakTheme.slot(g,x,78,50,15);
            String label=ui("goods."+(i+1)),value=String.valueOf(r.amount(i+1));
            int w=Math.min(27,font.width(label));
            ink.left(g,label,x+3,82,w,OakTheme.INK_SOFT);
            ink.right(g,value,x+47,82,42-w,OakTheme.INK);
            if(in(mx,my,x,78,50,15))tip=label+" "+value+"\n"+(i==3?ui("trade",r.trade):ui("yield",(yields[i]>=0?"+":"")+yields[i]));
        }
        ink.left(g,ui("register"),LEFT,99,56,OakTheme.INK_GOLD);
        String header=ui("survey",r.explored,r.missions);
        if(in(mx,my,LEFT,94,130,16))tip=(r.delivery.isEmpty()?"":r.delivery+"\n")+ui("journeys",r.missions,r.damaged,r.lostCrews);
        for(Journey j:m.journeys)if(j.house==realm){
            String cargo=j.back(m.turn)?ui("return",j.carrying(),ui("goods."+j.role)):ui("out");
            header=ui("journey",ui("mission."+j.role),j.survivors(),cargo);
            if(in(mx,my,LEFT,94,130,16))tip+="\n"+header;
        }
        if(view.size()>4)ink.right(g,"<  "+(page+1)+" / "+((view.size()+3)/4)+"  >",RIGHT,99,77,OakTheme.INK);
        else ink.right(g,header,RIGHT,99,150,OakTheme.INK_MUTE);
        if(view.isEmpty()){
            OakTheme.card(g,LEFT,114,210,54,OakTheme.VELLUM_TIP,OakTheme.BORDER_WARM);
            String status=ui("preparing");
            if(realm==0){
                if(!m.charter)status=ui(Chronicle.owner&&m.accepts()?"sign":"unsigned");
                else if(Chronicle.owner)status=ui("launch."+Chronicle.launch);
            }
            ink.mid(g,status,MID,129,200,OakTheme.INK_GOLD);
            boolean noLand=realm==0&&Chronicle.owner&&Chronicle.launch==Launch.NO_SITE;
            ink.mid(g,ui(noLand?"old":"public"),MID,146,200,OakTheme.INK_SOFT);
        }
        for(int i=0;i<4&&i+page*4<view.size();i++){
            var t=view.get(i+page*4);int y=111+i*15;
            boolean hot=in(mx,my,LEFT,y,210,14),focus=t.id==place;
            boolean urgent=t.occupier==0&&(t.writ!=null&&t.writ.state==Writ.State.PETITION||Petition.current(m,t)!=Petition.NONE);
            OakTheme.row(g,LEFT,y,210,14,focus,hot,i%2==1,urgent?OakTheme.INK_CRIMSON:OakTheme.crestInk(AtlasNames.banner(realm)));
            ink.left(g,(urgent?"! ":"")+t.name,LEFT+5,y+3,45,urgent?OakTheme.INK_CRIMSON:focus?OakTheme.INK_GOLD:OakTheme.INK);
            ink.left(g,condition(m,t),LEFT+52,y+3,45,t.fallen()||m.contest(t.id)!=null?OakTheme.INK_CRIMSON:OakTheme.INK_EMERALD);
            ink.right(g,progress(m,t),LEFT+153,y+3,52,OakTheme.INK_SOFT);
            String distance=AtlasNames.tr("blocks",distance(Compass.outpost(t)));
            ink.right(g,distance,RIGHT-4,y+3,51,OakTheme.INK_SKY);
            if(hot)tip=t.name+" · "+development(t)+" · "+progress(m,t)+(t.frozen?" · "+delay(t.delayNote()):"")+
                (t.roadStatus().isEmpty()?"":" · "+delay(t.roadNote()))+"\n"+t.x+"  "+t.z+" · "+distance+" · "+ui("guide.tip");
        }
        line(g,173);
        Town t=m.town(place);
        if(t!=null&&view.contains(t)){
            OakTheme.card(g,LEFT,176,210,56,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
            String coords=(t.awaitingSite()?ui("original")+" ":"")+"X "+t.x+"  Z "+t.z;
            ink.pair(g,t.name+" · "+ui("climate."+t.biome),coords,LEFT+5,180,200,OakTheme.INK_GOLD,OakTheme.INK_MUTE);
            if(t.stage>=1)OakTheme.pixelBar(g,LEFT+5,191,64,7,t.stage,6,6,OakTheme.BAR_GOLD,OakTheme.BAR_GOLD_HI);
            boolean stopped=t.frozen||!t.delayReason().isEmpty();
            String stage=t.awaitingSite()?delay(t.delayNote()):t.invalidWork()?ui("work.stop")+" · "+delay(t.delayNote()):
                t.fallen()?ui("fallen"):t.stage==0?ui("moving",t.residents,t.representatives(),t.escorts()):
                t.stage<0?ui("origin",t.ax,t.az):development(t);
            int pending=0;
            for(var lot:t.loads)if(lot.pending())pending+=lot.amount;
            if(pending>0&&!stopped)stage+=" · "+ui("pending",pending);
            int sx=t.stage>=1?LEFT+73:LEFT+5,sw=t.stage>=1?132:200;
            ink.left(g,stage,sx,191,sw,stopped||t.fallen()?OakTheme.INK_CRIMSON:OakTheme.INK_EMERALD);
            ink.pair(g,ui("terrain",t.soil,t.forest,t.rock,t.water),ui("population",t.people(),t.order),
                LEFT+5,204,200,OakTheme.INK_SOFT,OakTheme.INK);
            String work;
            if(t.invalidWork())work=ui("repair");
            else if(t.awaitingSite())work=ui("retry");
            else if(t.frozen)work=t.surveyed?delay(t.delayNote())+" "+t.frozenX+" / "+t.frozenY+" / "+t.frozenZ:ui("no.site");
            else if(t.fallen())work=ui("vacant");
            else if(t.stage==0)work=ui("arrival",Math.max(0,t.due-m.turn));
            else if(t.stage<0)work=ui("scouting");
            else if(t.hold!=OPEN)work=delay(t.delayNote())+" · "+ui("building",t.stepPct);
            else if(!t.roadStatus().isEmpty())work=ui("road",delay(t.roadNote()),t.roads);
            else if(t.made<t.stage)work=t.surveyed?ui("work."+(t.made+1))+" · "+ui("building",t.stepPct):ui("survey.first",stage(t.stage));
            else if(t.stage==6)work=ui("complete",t.roads);
            else{
                int next=t.stage+1,shortage=m.stores(t).need(next);
                work=ui("cost",ui("work."+next),cost(next,1),cost(next,2),cost(next,3));
                if(shortage>0)work=ui("missing",ui("goods."+shortage))+" · "+work;
            }
            ink.left(g,work,LEFT+5,218,200,stopped||!t.roadStatus().isEmpty()?OakTheme.INK_CRIMSON:OakTheme.INK_SOFT);
            if(in(mx,my,LEFT,176,210,56)){
                tip=stage+"\n"+work+(t.censusNote.isEmpty()?"":" · "+t.censusNote);
                if(t.stage>0)tip+="\n"+ui("settled",stage(t.facilities()),t.households,t.hauls);
                if(t.stage>0&&t.stage<6&&t.made==t.stage&&!t.fallen()){
                    int next=t.stage+1;
                    tip+="\n"+ui("supplies",cost(next,1),cost(next,2),cost(next,3));
                }
                if(t.representativeLosses!=0||t.escortLosses!=0)tip+="\n"+ui("losses",Integer.bitCount(t.representativeLosses),Integer.bitCount(t.escortLosses));
                if(t.stage==1&&!t.fallen())tip+="\n"+ui("movein");
                for(var lot:t.loads)if(lot.state!=LocalLoad.State.EMPTY)tip+="\n"+cargo(lot,t.occupier);
            }
            button(g,ui(target==t.id+128?"untrack":"track"),LEFT,236,73,
                target==128+t.id?OakTheme.Tone.COPPER:OakTheme.Tone.SKY,in(mx,my,LEFT,236,73,15),target==128+t.id);
        }else{
            ink.mid(g,ui("choose"),MID,196,206,OakTheme.INK_SOFT);
            ink.mid(g,ui("watch"),MID,212,206,OakTheme.INK_MUTE);
        }
        if(realm==0&&Chronicle.owner){
            if(confirm>0&&(requested==m.charter||requested&&!m.accepts()))confirm=0;
            String label=confirm>0?(requested?"confirm.sign":"confirm.pause"):
                m.charter?"pause":!m.accepts()?(m.rebelling()?"rebel":"low"):"issue";
            String caption=ui(label)+(confirm>0?" ("+((confirm+19)/20)+"s)":"");
            OakTheme.Tone charterTone=confirm>0?OakTheme.Tone.COPPER:
                m.charter?OakTheme.Tone.OAK:!m.accepts()?OakTheme.Tone.CRIMSON:OakTheme.Tone.EMERALD;
            button(g,caption,344,236,133,charterTone,in(mx,my,344,236,133,15),confirm>0);
            if(in(mx,my,344,236,133,15)){
                tip=ui("mandate."+m.mandate(),Mandate.MINIMUM)+" · "+ui(m.charter?"signed":"not.signed")+" · "+ui("launch."+Chronicle.launch);
                tip+="\n"+(m.charter?ui("pause.tip"):ui("issue.tip"));
            }
        }else ink.right(g,ui("back"),RIGHT,240,132,OakTheme.INK_MUTE);
    }
    private void news(GuiGraphics g,Expanse m,int mx,int my){
        int n=m.log.size();if(n==0)ink.mid(g,ui("empty"),MID,122,206,OakTheme.INK_SOFT);
        for(int i=0;i<10&&i+offset<n;i++){
            Line l=m.log.get(n-1-offset-i);int y=79+15*i;
            boolean here=l.a==realm||l.b==realm;
            OakTheme.row(g,LEFT,y,210,14,i==event,in(mx,my,LEFT,y,210,14),i%2==1,
                here?OakTheme.crestInk(AtlasNames.banner(realm)):OakTheme.COPPER);
            String day=ui("date",1+l.at/DAY);
            boolean named=l.a>=0&&l.a<FLAGS.length;
            if(named)day+=" · "+AtlasNames.arms(l.a);
            int w=Mth.clamp(font.width(day),34,69);
            ink.left(g,day,LEFT+5,y+3,w,OakTheme.INK_MUTE);
            int color=l.kind==4||l.kind==3?OakTheme.INK_CRIMSON:l.kind==2?OakTheme.INK_EMERALD:l.kind==1?OakTheme.INK_GOLD:OakTheme.INK;
            ink.left(g,l.text,LEFT+w+9,y+3,197-w,color);
            if(in(mx,my,LEFT,y,210,14)){
                tip=l.at==0?ui("start"):RoyalText.watch(l.at);
                if(named)tip+=" · "+AtlasNames.nation(l.a);
                if(l.b>=0&&l.b<FLAGS.length)tip+=" · "+AtlasNames.nation(l.b);
                tip+="\n"+l.text;
            }
        }
        button(g,ui("newer"),LEFT,235,48,OakTheme.Tone.CREAM,in(mx,my,LEFT,235,48,15),false);
        button(g,ui("past"),MID-50,235,100,OakTheme.Tone.OAK,in(mx,my,MID-50,235,100,15),false);
        button(g,ui("older"),RIGHT-48,235,48,OakTheme.Tone.CREAM,in(mx,my,RIGHT-48,235,48,15),false);
    }
    private void battle(GuiGraphics g,Expanse m,int mx,int my){
        ink.left(g,ui("war",m.fought,m.taken,m.agreed),LEFT,82,210,OakTheme.INK_GOLD);
        ink.left(g,ui("damage",m.deserted,m.recovered,m.drakes),LEFT,97,210,OakTheme.INK_SOFT);
        line(g,110);
        int i=0;
        for(Battle b:m.wars){
            var t=m.town(b.destination);if(t==null)continue;
            int y=117+48*i++;
            OakTheme.card(g,LEFT,y,210,43,OakTheme.VELLUM_WARN,i-1==war?OakTheme.COPPER_DARK:OakTheme.INK_CRIMSON);
            ink.left(g,AtlasNames.arms(b.attacker)+" → "+AtlasNames.arms(b.defender)+" · "+t.name,LEFT+5,y+5,200,OakTheme.INK);
            ink.left(g,ui("forces",b.remaining(0),b.force,b.remaining(1),b.local),LEFT+5,y+19,133,OakTheme.INK_SOFT);
            String status=b.remaining(0)==0?ui("defeated"):m.turn<b.arrival?ui("front",Integer.bitCount(b.line(0,false))):ui("rear",b.rear());
            ink.right(g,status,RIGHT-6,y+19,64,OakTheme.INK_CRIMSON);
            int duration=Math.max(1,b.finish-b.start);
            OakTheme.pixelBar(g,LEFT+6,y+31,196,8,(int)clip(m.turn-b.start,0,duration),duration,12,OakTheme.BAR_RED,OakTheme.BAR_RED_HI);
            if(in(mx,my,LEFT,y,210,43))tip=t.name+" · "+development(t)+"\n"+ui("attrition",b.gone,b.foes)+"\n"+b.costLine();
        }
        if(m.wars.isEmpty()){
            OakTheme.card(g,LEFT,124,210,76,OakTheme.VELLUM_TIP,OakTheme.BORDER_WARM);
            ink.mid(g,ui("quiet"),MID,140,200,OakTheme.INK);
            ink.mid(g,ui("withdrawn",m.withdrawn),MID,158,200,OakTheme.INK_SOFT);
            String message=m.realms[realm].delivery.isEmpty()?ui("delivery"):m.realms[realm].delivery;
            ink.mid(g,message,MID,178,200,OakTheme.INK_EMERALD);
            if(in(mx,my,LEFT,172,210,19))tip=message;
        }
        ink.mid(g,m.lastBattle.isEmpty()?ui("safe"):m.lastBattle,MID,221,206,OakTheme.INK_GOLD);
        ink.mid(g,m.lastCost.isEmpty()?ui("loss"):m.lastCost,MID,237,206,OakTheme.INK_MUTE);
        if(in(mx,my,LEFT,214,210,37)&&!m.lastCost.isEmpty())tip=m.lastBattle+"\n"+m.lastCost;
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        Expanse m=Chronicle.current;if(m==null){onClose();return;}
        int mx=(int)((x-ox)/scale),my=(int)((y-oy)/scale);
        renderBackground(g);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        OakTheme.window(g,W,H);
        orient(m);ink=new DeskText(font,mx,my);tip="";map(g,m,mx,my);heading(g,m,mx,my);
        if(mode==1)news(g,m,mx,my);else if(mode==2)battle(g,m,mx,my);else detail(g,m,mx,my);
        ink.tooltip(g,W,H,tip);
        g.pose().popPose();
    }
    private void back(){
        if(source!=null){turn();minecraft.setScreen(source);return;}
        if(Gazette.client!=null){last=AtlasNames.banner(realm);turn();minecraft.setScreen(new Almanac(Gazette.client));}
        else onClose();
    }
    void guide(int id){target=target==128+id?-1:128+id;turn();}
    private void council(){
        var m=Chronicle.current;
        int urgentTown=OakTheme.firstUrgentTown(m);
        turn();
        if(urgentTown>0)minecraft.setScreen(new Council(this,Crown.HOME,urgentTown,0,3));
        else minecraft.setScreen(new Council(this,realm,place));
    }
    private void section(int next){mode=next;offset=event=war=confirm=0;turn();}
    private void charter(Expanse m,boolean accept){
        if(mode!=0||realm!=0||!Chronicle.owner)return;
        if(!m.charter&&!m.accepts()){
            confirm=0;turn();minecraft.setScreen(new Standing(this,0));return;
        }
        if(accept&&confirm>0){
            if(requested!=m.charter)Chronicle.seal(requested);
            confirm=0;
        }else{requested=!m.charter;confirm=240;}
        turn();
    }
    private void visit(Expanse m,int row){
        if(mode==1){
            int ix=m.log.size()-1-offset-row;
            if(ix<0)return;
            Line l=m.log.get(ix);
            if(l.where>0)focus(l.where);else if(l.a>=0&&l.a<8)select(l.a);
        }else if(mode==2&&row<m.wars.size()){
            int dest=m.wars.get(row).destination;
            focus(dest);target=128+dest;
        }
    }
    private void move(Expanse m,int delta){
        if(mode==1){
            int chosen=Mth.clamp(offset+event+delta,0,Math.max(0,m.log.size()-1));
            offset=Mth.clamp(offset,Math.max(0,chosen-9),chosen);event=chosen-offset;turn();
        }else if(mode==2){
            war=Math.floorMod(war+delta,Math.max(1,m.wars.size()));turn();
        }else if(!view.isEmpty())focus(view.get(Math.floorMod(view.indexOf(m.town(place))+delta,view.size())).id);
    }
    private void flip(Expanse m,int delta){
        if(mode==1){offset=Math.max(0,offset+delta*10);event=0;orient(m);turn();}
        else if(mode==0&&view.size()>4){
            int p=Math.floorMod(page+delta,(view.size()+3)/4);
            focus(view.get(p*4).id);
        }
    }
    @Override public boolean mouseClicked(double xx,double yy,int button){
        if(button>1&&key.matchesMouse(button)){onClose();return true;}
        if(button>1)return false;
        int x=(int)((xx-ox)/scale),y=(int)((yy-oy)/scale);
        var m=Chronicle.current;if(m==null)return false;
        orient(m);
        if(in(x,y,195,15,54,15)){turn();minecraft.setScreen(new Standing(this,realm));return true;}
        if(in(x,y,137,15,54,15)){council();return true;}
        if(!m.outworks.plans.isEmpty()&&in(x,y,195,217,54,15)){turn();minecraft.setScreen(new YardBook(this));return true;}
        if(!m.convoys.lanes.isEmpty()&&in(x,y,195,235,54,15)){turn();minecraft.setScreen(new TradeRoads(this));return true;}
        if(button==0&&BorderLayer.available()&&in(x,y,16,235,174,15)){borders.toggleKey();return true;}
        int id=hit(m,x,y);
        if(id<=-2){select(-2-id);return true;}
        if(id>0){focus(id);if(button==1)guide(id);return true;}
        if(in(x,y,459,11,18,15)){onClose();return true;}
        if(in(x,y,267,11,44,15)){back();return true;}
        if(in(x,y,315,11,140,15)){section((x-315)/48);return true;}
        if(in(x,y,LEFT,30,208,25)){select((x-LEFT)/26);return true;}
        if(mode==0){
            if(view.size()>4&&in(x,y,400,94,77,16)){flip(m,x>443?1:-1);return true;}
            if(in(x,y,LEFT,111,210,60)){
                int ix=(y-111)/15+page*4;
                if(ix<view.size()){
                    int selected=view.get(ix).id;focus(selected);
                    if(button==1)guide(selected);
                }
                return true;
            }
            if(place>0&&in(x,y,LEFT,236,73,15)){confirm=0;guide(place);return true;}
            if(button==0&&in(x,y,344,236,133,15)){charter(m,true);return true;}
        }else if(mode==1){
            if(in(x,y,LEFT,79,210,150)){visit(m,(y-79)/15);return true;}
            if(in(x,y,MID-50,235,100,15)){RoyalBook.history(this,realm);return true;}
            if(in(x,y,LEFT,235,210,15)){flip(m,x<MID?-1:1);return true;}
        }else if(in(x,y,LEFT,117,210,96)){visit(m,(y-117)/48);return true;}
        return super.mouseClicked(xx,yy,button);
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(key.matches(code,scan)){onClose();return true;}
        var m=Chronicle.current;
        if(m==null)return super.keyPressed(code,scan,mods);
        // A new order report can precede the next rendered frame.
        orient(m);
        switch(code){
          case GLFW.GLFW_KEY_TAB->back();
          case GLFW.GLFW_KEY_N->{if(BorderLayer.available())borders.toggleKey();}
          case GLFW.GLFW_KEY_R->{turn();minecraft.setScreen(new Standing(this,realm));}
          case GLFW.GLFW_KEY_Y->{if(!m.outworks.plans.isEmpty()){turn();minecraft.setScreen(new YardBook(this));}}
          case GLFW.GLFW_KEY_G->{if(!m.convoys.lanes.isEmpty()){turn();minecraft.setScreen(new TradeRoads(this));}}
          case GLFW.GLFW_KEY_H->{if(mode==1)RoyalBook.history(this,realm);}
          case GLFW.GLFW_KEY_F->charter(m,false);
          case GLFW.GLFW_KEY_4->council();
          case GLFW.GLFW_KEY_LEFT->select(realm-1);
          case GLFW.GLFW_KEY_RIGHT->select(realm+1);
          case GLFW.GLFW_KEY_UP->move(m,-1);
          case GLFW.GLFW_KEY_DOWN->move(m,1);
          case GLFW.GLFW_KEY_PAGE_UP->flip(m,-1);
          case GLFW.GLFW_KEY_PAGE_DOWN->flip(m,1);
          case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER->{
              if(confirm>0)charter(m,true);
              else if(mode!=0)visit(m,mode==1?event:war);
              else if(place>0)guide(place);
          }
          case GLFW.GLFW_KEY_1,GLFW.GLFW_KEY_2,GLFW.GLFW_KEY_3->section(code-GLFW.GLFW_KEY_1);
          default->{return super.keyPressed(code,scan,mods);}
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double d){
        if(mode==1){offset=Math.max(0,offset+(d>0?-3:3));event=0;orient(Chronicle.current);}
        else select(realm+(d>0?-1:1));return true;
    }
}
