package realm.kingdoms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import com.mojang.math.Axis;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import realm.kingdoms.StreetGuide.Stop;
import static realm.kingdoms.client.AtlasNames.*;
import static realm.kingdoms.client.AtlasView.*;
import static realm.kingdoms.client.Compass.*;

/** A read-only atlas. An unopened district needs neither a network request
 * nor a texture or street graph. Only a chosen bearing outlives the page. */
public final class Almanac extends AtlasCanvas {
    private static final int ROWS=7;
    private Gazette issue;
    private int house,selected,counterCursor=-1;
    private Site site,supply;
    private Convoys.Lane lane;
    private final AtlasView continent;
    private final BorderLayer borders=new BorderLayer(LEFT,TOP,SIDE,SIDE,true);
    private AtlasView view;
    private StreetMap streets;
    private StreetMap.Route preview;
    private ResourceLocation plate;
    private Screen back;
    private BlockPos proposed;
    Almanac returnTo(Screen parent){back=parent;return this;}
    private int dragX,dragY;
    private boolean held,dragged,showTour;
    private String notice="";
    private int remaining;
    private final List<Box> occupied=new ArrayList<>();

    public Almanac(Gazette issue){this(issue,null);}
    Almanac(Gazette issue,Site nearby){
        this.issue=issue;
        view=continent=AtlasView.continental(issue);
        var rep=Reputation.currentBook;
        int h=last>=0?last:rep!=null&&rep.current()>=0?banner(rep.current()):banner(0);
        choose(nearby==null?h:nearby.house(),nearby==null?0:nearby.type());
    }
    public static boolean openNearby(Screen from){
        var mc=Minecraft.getInstance();
        var latest=Gazette.client;
        if(mc.player==null||mc.level==null||mc.level.dimension()!=Level.OVERWORLD||latest==null)return false;
        for(var place:latest.chart()){
            if(place.house()==0||!latest.known(place)||!StreetMap.nearby(place,mc.player.blockPosition()))continue;
            return openAt(from,place,false);
        }
        return false;
    }
    static boolean openAt(Screen from,Site place,boolean counter){
        var latest=Gazette.client;
        if(latest==null||place==null||!place.equals(latest.find(place.key()))||!latest.known(place))return false;
        var map=new Almanac(latest,place);
        if(!map.openStreets())return false;
        map.back=from;
        Minecraft.getInstance().setScreen(map);
        if(counter)map.nextCounter();
        return true;
    }
    private BlockPos player(){return Minecraft.getInstance().player.blockPosition();}
    private void choose(int h,int type){
        tags.clear();
        house=last=Math.floorMod(h,Crown.ALL.length);
        site=issue.find(house*3+type);
        if(site==null)site=issue.find(house*3);
        if(site!=null&&view.level()>0)focus(site.waypoint());
    }
    private void focus(BlockPos p){view.center(p.getX(),p.getZ());}
    private void select(int row){
        tags.clear();showTour=false;
        selected=Math.floorMod(row,streets.stops.size());
        preview=streets.new Route(streets.stops.get(selected));
        if(view.level()>0)focus(preview.stop.feet());
    }
    private int page(){return selected/ROWS;}
    private int pages(){return (streets.stops.size()+ROWS-1)/ROWS;}
    private void flip(int step){
        if(streets==null)choose(house+step,0);
        else select(Math.floorMod(page()+step,pages())*ROWS);
        turn();
    }
    private void move(int delta){
        if(streets!=null)select(selected+delta);
        else if(site!=null){
            int n=site.type();
            do n=Math.floorMod(n+delta,3);while(issue.find(house*3+n)==null);
            choose(house,n);
        }
        turn();
    }
    private boolean available(){return site!=null&&site.house()!=0&&issue.known(site);}
    private boolean openStreets(){
        if(!available())return false;
        streets=active(site);
        if(streets==null)streets=StreetMap.open(site);
        if(streets==null)return false;
        observeGates();
        view=AtlasView.district(site);
        plate=art(streets.texture);
        var tracked=tracked(site);
        int first=tracked==null?-1:streets.stops.indexOf(tracked);
        counterCursor=tracked!=null&&tracked.counter()?first:-1;
        if(first<0)first=streets.nearestCounter(player(),ShopTrail.current());
        select(Math.max(0,first));
        showTour=active(site)!=null&&touring();
        return true;
    }
    private void mainland(){
        tags.clear();showTour=false;
        streets=null;preview=null;plate=null;view=continent;
    }
    private void switchMap(){
        turn();
        if(streets!=null)mainland();
        else if(!available())note(lockReason());
        else if(!openStreets())note(tr("missing"));
    }
    private String lockReason(){
        if(site==null)return tr("unset");
        if(site.house()==0)return tr("home.tip");
        return tr("visit");
    }
    private void note(String message){notice=message;remaining=font!=null&&font.width(message)>PW-6?120:65;}
    private void observeGates(){
        var mc=Minecraft.getInstance();
        if(streets!=null&&mc.level!=null&&mc.player!=null)streets.exits.refresh(mc.level,mc.player.tickCount,streets.stops);
    }
    private String exitTip(Stop gate){
        var reading=streets.exits.get(gate);
        var shore=reading.shore();
        return tr(reading.key())+(shore==null?"":" · "+tr("gate.land",shore.getX(),shore.getZ()));
    }
    private String advice(Stop gate){
        var front=streets.stops.get(0);
        if(!streets.exits.get(gate).dry())return stop(site,gate)+" · "+tr(streets.exits.get(gate).key());
        return tr(streets.exits.get(front).front()==GateSurvey.State.WATER_FRONT&&
            streets.exits.get(gate).dry()&&!gate.equals(front)?"gate.detour":"return.via",stop(site,gate));
    }
    @Override public void tick(){
        if(remaining>0)remaining--;
        var latest=Gazette.client;
        if(latest==null||minecraft.level==null||minecraft.level.dimension()!=Level.OVERWORLD){
            minecraft.setScreen(null);return;
        }
        if(latest!=issue){
            var old=site;
            issue=latest;
            tags.clear();
            site=issue.find(house*3+(old==null?0:old.type()));
            if(streets!=null&&(!Objects.equals(site,old)||!available()))mainland();
        }
        observeGates();
        if(showTour&&touring()&&active(site)==streets){
            var next=tracked(site);
            if(next!=null&&!preview.stop.equals(next)){
                select(streets.stops.indexOf(next));showTour=true;
            }
        }
    }
    @Override public void onClose(){minecraft.setScreen(back);}
    private void navigate(Site dest){
        choose(dest.house(),dest.type());
        boolean remove=target==dest.key();
        clear();
        if(!remove)target=dest.key();
        turn();
    }
    private void navigate(int index){
        select(index);
        counterCursor=preview.stop.counter()?index:-1;
        if(preview.stop.equals(tracked(site)))clear();else follow(streets,List.of(preview.stop));
        turn();
    }
    private void guide(){
        if(streets!=null)navigate(selected);
        else if(site!=null)navigate(site);
    }
    private void nextCounter(){
        if(!available()){note(lockReason());return;}
        if(streets==null&&!openStreets()){note(tr("missing"));return;}
        int first=counterCursor<0?streets.nearestCounter(player(),ShopTrail.current()):counterCursor+1;
        if(first<0){note(tr("no.counter"));return;}
        for(int n=0;n<streets.stops.size();n++){
            int i=(n+first)%streets.stops.size();
            var s=streets.stops.get(i);
            if(!s.counter())continue;
            select(i);counterCursor=i;follow(streets,List.of(s));turn();return;
        }
        note(tr("no.counter"));
    }
    private void gateBearing(){
        if(streets==null)return;
        var gate=returnGate(streets,player());
        select(streets.stops.indexOf(gate));
        follow(streets,List.of(gate));note(advice(gate)+" · "+exitTip(gate));turn();
    }
    private void circuit(){
        if(streets==null)return;
        if(active(site)!=null&&touring())clear();
        else{select(0);follow(streets,StreetGuide.circuit(streets.stops));showTour=true;}
        turn();
    }

    private String coordinates(BlockPos p){
        return "X "+p.getX()+"   Y "+p.getY()+"   Z "+p.getZ();
    }
    private String bearing(BlockPos p){
        int d=distance(p);
        if(d==0){
            int climb=p.getY()-player().getY();
            return Math.abs(climb)<2?tr("here"):tr(climb>0?"up":"down",Math.abs(climb));
        }
        return direction(p)+"  "+tr("blocks",d);
    }
    private int nearest(int mx,int my){
        if(!inside(mx,my))return -1;
        for(var tag:tags)if(tag.box.contains(mx,my))return tag.id;
        double best=Double.MAX_VALUE;
        int near=-1;
        int count=streets==null?issue.chart().size():streets.stops.size();
        for(int i=0;i<count;i++){
            var s=streets==null?issue.chart().get(i):null;
            BlockPos p=s==null?streets.stops.get(i).feet():s.waypoint();
            int x=view.px(p.getX()),y=view.py(p.getZ());
            if(!inside(x,y))continue;
            double d=Math.hypot(x-mx,y-my);
            if(d<best&&d<=(s!=null&&s.type()==0?9:6)){
                best=d;near=s==null?i:s.key();
            }
        }
        return near;
    }
    private record Tag(Box box,int id){}
    private final List<Tag> tags=new ArrayList<>();
    // Keep the mark inside the label's horizontal (or vertical) extent. Slide
    // the name sideways to miss nearby village symbols before moving it away.
    private void label(GuiGraphics g,String name,BlockPos p,boolean focus,int id){
        int x=view.px(p.getX()),y=view.py(p.getZ());
        if(!inside(x,y))return;
        int w=Math.min(87,font.width(name)+7);
        int gap=streets==null?(focus?13:10):7;
        int shift=Math.max(0,w/2-5);
        for(int d=gap;d<=gap+8;d+=4)for(int i=0;i<12;i++){
            int ax=x-w/2,ay=y-6;
            if(i<8){
                int offset=switch(i/2){case 1->shift;case 2->-shift;case 3->shift/2;default->0;};
                ax=Math.max(LEFT+2,Math.min(END-w-2,ax+offset));
                ay=i%2==0?y+d:y-d-13;
                if(x<ax||x>ax+w)continue;
            }else{
                ax=i%2==0?x+d:x-d-w;
                if(i>=10)ay+=4;
            }
            if(ax<=LEFT+1||ax+w>=END-1||ay<=TOP+1||ay+13>=END-1)continue;
            var test=new Box(ax-1,ay-1,w+2,15);
            boolean blocked=false;
            for(var b:occupied)if(b.meets(test)){blocked=true;break;}
            if(blocked)continue;
            occupied.add(test);
            tags.add(new Tag(test,id));
            if(d>gap){
                if(i<8)rect(g,x,i%2==0?y+gap:ay+13,1,d-gap,OakTheme.BORDER_DARK);
                else rect(g,i%2==0?x+gap:ax+w,y,d-gap,1,OakTheme.BORDER_DARK);
            }
            box(g,ax,ay,w,13,focus?OakTheme.OAK_OUTLINE:OakTheme.BORDER_DARK,focus?OakTheme.COPPER:OakTheme.VELLUM_CARD);
            mid(g,name,ax+w/2,ay+3,w-5,focus?OakTheme.BTN_TEXT:OakTheme.INK);
            return;
        }
    }
    private void placePin(GuiGraphics g,Site s,int hover){
        BlockPos p=s.waypoint();
        int x=view.px(p.getX()),y=view.py(p.getZ());
        if(!inside(x,y))return;
        boolean selected=s.equals(site),focus=s.key()==hover||selected||target==s.key();
        int radius=s.type()==0?8:4;
        occupied.add(new Box(x-radius,y-radius,2*radius+1,2*radius+1));
        int flag=banner(AtlasRoutes.owner(s.key()));
        int color=Crown.of(flag).rgb()|0xff000000;
        if(s.type()==0){
            int w=focus?15:s.house()==0?13:11,h=w+3;
            if(focus){
                box(g,x-9,y-10,19,21,OakTheme.COPPER_DARK,OakTheme.VELLUM_SEL);
                rect(g,x-7,y-8,15,17,OakTheme.VELLUM_CARD);
            }
            image(g,ARMS[flag],x-w/2,y-h/2,w,h,32,40);
        }else{
            int r=focus||house==s.house()?4:3;
            if(s.type()==1){
                gem(g,x,y,r,focus?OakTheme.HI_CREAM:OakTheme.OAK_OUTLINE);gem(g,x,y,r-1,color);
            }else box(g,x-r,y-r,2*r+1,2*r+1,focus?OakTheme.HI_CREAM:OakTheme.OAK_OUTLINE,color);
            if(issue.known(s))rect(g,x,y,1,1,OakTheme.HI_CREAM);
        }
        if(target==s.key()||active(s)!=null){
            rect(g,x-4,y+radius+2,9,3,OakTheme.OAK_OUTLINE);
            rect(g,x-3,y+radius+3,7,1,OakTheme.COPPER_HI);
        }
    }
    private void streetPin(GuiGraphics g,int i,int hover){
        var s=streets.stops.get(i);
        BlockPos p=s.feet();
        int x=view.px(p.getX()),y=view.py(p.getZ());
        if(!inside(x,y))return;
        boolean tracked=s.equals(tracked(site));
        boolean focus=i==selected||i==hover||tracked;
        boolean numbered=focus||i/ROWS==page()&&(i<4||view.level()>1);
        int radius=numbered?5:2;
        occupied.add(new Box(x-radius,y-radius,2*radius+1,2*radius+1));
        int color=s.entrance()?0xff275651:s.kind().equals("shop")?0xff894526:0xff413955;
        if(numbered){
            box(g,x-5,y-5,11,11,focus?OakTheme.COPPER_HI:OakTheme.HI_CREAM,focus?OakTheme.COPPER_DARK:color);
            mid(g,i/ROWS==page()?""+(i%ROWS+1):"+",x,y-3,8,OakTheme.BTN_TEXT);
        }else if(s.entrance())box(g,x-3,y-3,7,7,OakTheme.HI_CREAM,color);
        else{gem(g,x,y,3,OakTheme.HI_CREAM);gem(g,x,y,2,color);}
        if(tracked)rect(g,x-4,y+6,9,2,OakTheme.COPPER_HI);
    }
    private void playerPin(GuiGraphics g){
        var p=minecraft.player;
        double dx=view.px(p.getX()-.5)-CENTER,dy=view.py(p.getZ()-.5)-CENTER;
        double edge=Math.max(1,Math.max(Math.abs(dx),Math.abs(dy))/(SIDE/2-8));
        int x=(int)Math.round(CENTER+dx/edge),y=(int)Math.round(CENTER+dy/edge);
        double angle=Math.toRadians(p.getYRot());
        int ax=edge>1?(int)Math.round(5*dx/Math.hypot(dx,dy)):(int)Math.round(-5*Math.sin(angle));
        int ay=edge>1?(int)Math.round(5*dy/Math.hypot(dx,dy)):(int)Math.round(5*Math.cos(angle));
        gem(g,x+ax,y+ay,2,INK);gem(g,x+ax,y+ay,1,IVORY);
        gem(g,x,y,3,INK);gem(g,x,y,2,IVORY);gem(g,x,y,1,0xffc34c23);
        occupied.add(new Box(x-6,y-6,13,13));
    }
    private void pins(GuiGraphics g,int hover){
        occupied.clear();tags.clear();
        occupied.add(new Box(LEFT,TOP,80,23));
        occupied.add(new Box(CENTER-8,TOP,16,18));
        occupied.add(new Box(END-65,TOP,65,23));
        occupied.add(new Box(LEFT,END-19,95,19));
        if(streets==null){
            for(var s:issue.chart())if(!s.equals(site)&&s.type()!=0)placePin(g,s,hover);
            for(var s:issue.chart())if(!s.equals(site)&&s.type()==0)placePin(g,s,hover);
            if(site!=null)placePin(g,site,hover);
            var m=Chronicle.current;
            if(m!=null&&lane!=null&&lane.moving()){
                int x=view.px(lane.position(m.turn,m.remainder,true));
                int y=view.py(lane.position(m.turn,m.remainder,false));
                if(inside(x,y)){
                    gem(g,x,y,3,INK);gem(g,x,y,2,MINT);gem(g,x,y,1,INK);
                    occupied.add(new Box(x-4,y-4,9,9));
                    if(hover<0&&hit(x-4,y-4,9,9))tip=AtlasRoutes.journey(lane)+"\n"+AtlasRoutes.progress(lane,m.turn);
                }
            }
            playerPin(g);
            if(site!=null)label(g,place(site),site.waypoint(),true,site.key());
            if(supply!=null)label(g,place(supply),supply.waypoint(),false,supply.key());
            for(var s:issue.chart())if(!s.equals(site)&&!s.equals(supply)&&(s.type()==0||view.level()>1))
                label(g,place(s),s.waypoint(),false,s.key());
            var at=issue.find(hover);
            if(at!=null)tip=place(at)+"  /  "+kind(at)+"   "+bearing(at.waypoint())+"\n"+
                coordinates(at.waypoint())+"\n"+(borders.active()&&at.house()<8?BorderLayer.holder(at.key())+"\n":"")+tr("pin.tip");
        }else{
            for(int i=streets.stops.size()-1;i>=0;i--)if(i!=selected)streetPin(g,i,hover);
            streetPin(g,selected,hover);
            if(StreetMap.nearby(site,player()))playerPin(g);
            label(g,stop(site,preview.stop),preview.stop.feet(),true,selected);
            for(int i=0;i<Math.min(4,streets.stops.size());i++){
                Stop s=streets.stops.get(i);
                if(i!=selected)label(g,stop(site,s),s.feet(),false,i);
            }
            if(hover>=0)tip=stopDetail(streets.stops.get(hover))+"\n"+tr("pin.tip");
        }
    }

    private void base(GuiGraphics g){
        image(g,PAPER,LEFT,TOP,SIDE,SIDE,1024,1024);
        if(streets==null&&!issue.north())return;
        g.pose().pushPose();
        g.pose().translate(view.px(view.originX),view.py(view.originZ),0);
        if(streets!=null)g.pose().mulPose(Axis.ZP.rotationDegrees(90*site.turn()));
        int d=SIDE<<view.level();
        int units=streets==null?1024:StreetGuide.radius(site)*2+1;
        image(g,streets==null?NORTH:plate,-d/2,-d/2,d,d,units,units);
        g.pose().popPose();
    }
    private void routes(GuiGraphics g){
        try(var ink=new AtlasInk(g,view)){
            if(streets==null){
                if(site!=null)AtlasRoutes.roads(ink,lane,site,player(),supply);
            }else{
                // Water uses the authored dock positions. The walking path
                // ends at their dry stands even on the same street sheet.
                if(streets.waterway())ink.between(streets.inlet,streets.basin,AtlasInk.Line.WATER);
                var trace=preview.from(player());
                var path=trace.corners();
                if(trace.approach()&&StreetMap.nearby(site,player()))
                    ink.between(player(),path.get(0),AtlasInk.Line.UNKNOWN);
                for(int i=1;i<path.size();i++)ink.between(path.get(i-1),path.get(i),AtlasInk.Line.WALK);
                for(int i=1;i<path.size();i++)ink.between(path.get(i-1),path.get(i),AtlasInk.Line.THREAD);
            }
        }
    }
    private void legend(GuiGraphics g){
        if(streets==null){
            boolean political=BorderLayer.available();
            int y=political?264:269;
            for(int i=0;i<4;i++){
                int x=LEFT+i*63;
                var line=AtlasInk.Line.values()[i];
                box(g,x,y,17,10,OakTheme.BORDER_DARK,OakTheme.VELLUM_CARD);
                int dash=i==0?13:i==1?5:i==2?1:3;
                for(int k=0;k<13;k+=dash+3)rect(g,x+2+k,y+4,Math.min(dash,13-k),2,line.color);
                text(g,tr("legend."+i),x+20,y+1,39,OakTheme.INK_SOFT);
            }
            area(LEFT,political?264:265,SIDE,political?10:17,tr("legend.tip"),this::help);
            if(political){
                boolean hot=hit(LEFT,274,SIDE,11);
                rect(g,LEFT,274,SIDE,11,hot?OakTheme.VELLUM_SEL:OakTheme.VELLUM_ALT);
                mid(g,borders.legend()+"   [N]",CENTER,276,SIDE-6,OakTheme.INK_GOLD);
                area(LEFT,274,SIDE,11,borders.help()+"\n"+BorderLayer.label("hint"),borders::toggleKey);
            }
        }else{
            mid(g,tr(streets.waterway()?"water.legend":"walking.legend"),CENTER,270,SIDE,OakTheme.INK_SOFT);
            area(LEFT,265,SIDE,17,tr("walking.tip")+(streets.waterway()?"\n"+tr("water.tip"):""),this::help);
        }
    }
    private void map(GuiGraphics g,int hover){
        box(g,10,10,254,254,OakTheme.BORDER_DARK,OakTheme.OAK_DARK);
        clipMap();
        try{
            base(g);
            if(streets==null){
                borders.draw(g,view.x(CENTER),view.z(CENTER),view.scale());
                if(borders.active()&&hover<0&&inside(mx,my)&&hasShiftDown())
                    tip=borders.at((int)Math.floor(view.x(mx)),(int)Math.floor(view.z(my)));
            }
            routes(g);pins(g,hover);
        }
        finally{RenderSystem.disableScissor();}
        String heading=tr(streets==null?"main":"local")+"  "+(1<<view.level())+"×";
        int w=Math.min(77,font.width(heading)+12);
        box(g,16,16,w,15,OakTheme.OAK_OUTLINE,OakTheme.OAK_MID);
        mid(g,heading,16+w/2,20,w-6,OakTheme.BTN_GOLD);
        area(16,16,w,15,tr("zoom.tip"),this::help);
        box(g,CENTER-7,16,15,13,OakTheme.BORDER_DARK,OakTheme.VELLUM_CARD);
        mid(g,tr("direction.4"),CENTER,19,11,OakTheme.INK_GOLD);
        button(g,199,16,18,"-",tr("zoom.out"),OakTheme.Tone.CREAM,false,view.canZoom(-1)?()->zoom(-1):null);
        button(g,219,16,18,"+",tr("zoom.in"),OakTheme.Tone.CREAM,false,view.canZoom(1)?()->zoom(1):null);
        button(g,239,16,18,"1×",tr("zoom.fit"),OakTheme.Tone.CREAM,false,view::reset);
        int units=view.ruler(),delta=(int)Math.round(units*view.scale());
        String meter=tr("blocks",units);
        int n=Math.min(46,font.width(meter));
        box(g,16,243,delta+n+14,15,OakTheme.BORDER_DARK,OakTheme.VELLUM_CARD);
        rect(g,21,251,delta,1,OakTheme.INK);
        rect(g,21,248,1,4,OakTheme.INK);rect(g,20+delta,248,1,4,OakTheme.INK);
        text(g,meter,delta+25,247,n,OakTheme.INK);
        legend(g);
    }
    private void top(GuiGraphics g){
        boolean can=streets!=null||available();
        button(g,PANEL,12,72,tr(streets==null?"local":"main")+"  M",can?tr("toggle.tip"):lockReason(),
            OakTheme.Tone.OAK,streets!=null,can?this::switchMap:null);
        int urgent=OakTheme.urgentCount(Chronicle.current);
        button(g,350,12,70,tr("frontier"),tr("frontier.tip"),
            urgent>0?OakTheme.Tone.COPPER:OakTheme.Tone.OAK,false,this::frontier);
        if(urgent>0)OakTheme.alertBadge(g,font,412,9,urgent);
        button(g,424,12,60,tr("reputation"),tr("reputation.tip"),OakTheme.Tone.OAK,false,this::court);
        button(g,488,12,18,"×",tr("close",key.getTranslatedKeyMessage().getString()),OakTheme.Tone.OAK,false,this::onClose);
        rule(g,34);
        OakTheme.card(g,PANEL,38,27,33,OakTheme.VELLUM_CARD,OakTheme.BORDER_DARK);
        image(g,ARMS[house],PANEL+1,39,25,31,32,40);
        String title=streets==null?realm(house):place(site);
        heading(g,title,305,40,153,OakTheme.crestInk(house));
        button(g,466,39,18,"<",tr("prev"),OakTheme.Tone.CREAM,false,()->flip(-1));
        button(g,488,39,18,">",tr("next"),OakTheme.Tone.CREAM,false,()->flip(1));
        if(streets==null){
            text(g,badge(house)+"  /  "+tr("regiment."+house),305,59,149,OakTheme.INK_SOFT);
            right(g,(house+1)+" / "+Crown.ALL.length,RIGHT-2,59,40,OakTheme.INK_MUTE);
            area(PANEL,38,184,32,tr("lore."+house),null);
        }else{
            var gate=returnGate(streets,player());
            text(g,advice(gate),305,59,149,OakTheme.INK_SOFT);
            area(305,56,151,12,advice(gate)+"\n"+exitTip(gate),null);
            right(g,(page()+1)+" / "+pages(),RIGHT-2,59,40,OakTheme.INK_MUTE);
        }
    }
    private void row(GuiGraphics g,int y,int height,String hotkey,String name,String right,
                     boolean known,boolean focus,boolean tracking,String help,Runnable action){
        boolean hot=hit(PANEL,y,PW,height)&&action!=null;
        OakTheme.row(g,PANEL,y,PW,height,tracking||focus,hot,false,tracking?OakTheme.INK_SKY:OakTheme.COPPER);
        int t=y+(height-8)/2;
        mid(g,hotkey,PANEL+10,t,12,tracking||focus?OakTheme.INK_GOLD:OakTheme.INK_MUTE);
        gem(g,PANEL+21,t+3,2,known?OakTheme.INK_EMERALD:OakTheme.BORDER_WARM);
        text(g,name,PANEL+28,t,112,action==null?OakTheme.INK_MUTE:tracking?OakTheme.INK_SKY:focus?OakTheme.INK_GOLD:OakTheme.INK);
        right(g,right,RIGHT-6,t,76,tracking?OakTheme.INK_SKY:hot?OakTheme.INK_GOLD:OakTheme.INK_SOFT);
        area(PANEL,y,PW,height,help,action);
    }

    private void mainland(GuiGraphics g,int hover){
        int count=Crown.of(house).places().length;
        if(house>7&&issue.find(house*3+1)==null&&issue.find(house*3+2)==null)count=1;
        for(int i=0;i<count;i++){
            Site s=issue.find(house*3+i);
            int y=74+i*20;
            if(s==null){
                row(g,y,18,""+(i+1),tr("place."+(house*3+i)),tr("unplaced"),false,false,false,tr(issue.wide()&&house!=0?"unset.tip":"unset"),null);
                continue;
            }
            var p=s.waypoint();
            String detail=kind(s)+"  /  "+place(s)+"    "+coordinates(p)+"\n"+tr("row.tip");
            row(g,y,18,""+(i+1),place(s),bearing(p),issue.known(s),s.equals(site)||hover==s.key(),
                target==s.key(),detail,()->navigate(s));
        }
        if(count==1){
            OakTheme.card(g,PANEL,94,PW,38,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
            var lines=font.split(Component.literal(tr("lore."+house)),PW-12);
            for(int i=0;i<Math.min(3,lines.size());i++)g.drawString(font,lines.get(i),PANEL+6,98+11*i,OakTheme.INK,false);
        }
        rule(g,136);
        OakTheme.card(g,PANEL,140,PW,72,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        if(site!=null){
            var p=site.waypoint();
            int ruler=AtlasRoutes.owner(site.key());
            boolean home=ruler==0&&site.type()==Site.CAPITAL&&banner(0)==site.house();
            String land=site.house()==0&&!home?realm(0):terrain(site);
            text(g,kind(site)+"  /  "+land,PANEL+5,144,131,OakTheme.INK_GOLD);
            String state=home?tr("home"):issue.known(site)?tr("visited"):tr("planned");
            if(banner(ruler)!=site.house())state=BorderLayer.holder(site.key());
            right(g,state,RIGHT-5,144,85,issue.known(site)||home?OakTheme.INK_EMERALD:OakTheme.INK_MUTE);
            text(g,coordinates(p),PANEL+5,159,145,OakTheme.INK);
            right(g,site.house()==0?tr("meet"):gate(site,p),RIGHT-5,159,72,OakTheme.INK_GOLD);
            area(PANEL,140,PW,31,site.house()==0?tr("home.tip"):tr("gate.tip"),null);
            boolean near=distance(p)<300;
            String via;
            if(supply==null)via=tr("no.supply");
            else if(AtlasRoutes.hasRelay(lane)&&supply.type()==0)via=tr("trade.via",place(supply),bearing(supply.waypoint()));
            else if(near&&ruler==0)via=tr("start.supply",place(supply),bearing(supply.waypoint()));
            else via=tr("supply",place(supply));
            text(g,via,PANEL+5,174,PW-10,supply==null?OakTheme.INK_MUTE:OakTheme.INK_EMERALD);
            Site halt=supply;
            area(PANEL,171,PW,13,supply==null?tr("no.supply.tip"):tr("supply.tip",place(supply)),
                halt==null?null:()->navigate(halt));
            if(lane!=null&&Chronicle.current!=null){
                String progress=AtlasRoutes.progress(lane,Chronicle.current.turn);
                text(g,tr("trade.line",capital(lane.to),progress),PANEL+5,187,PW-10,lane.halted>0?OakTheme.INK_CRIMSON:OakTheme.INK_SKY);
                area(PANEL,184,PW,14,AtlasRoutes.journey(lane)+"\n"+progress+"\n"+tr("trade.caution"),this::trade);
            }else text(g,tr(near&&available()?"route.local":"route.info"),PANEL+5,187,PW-10,OakTheme.INK_SOFT);
        }else{
            text(g,tr("unset"),PANEL+5,151,PW-10,OakTheme.INK_CRIMSON);
            text(g,tr("no.coordinates"),PANEL+5,171,PW-10,OakTheme.INK_MUTE);
            if(issue.wide()&&house!=0)area(PANEL,140,PW,50,tr("unset.tip"),null);
        }
        var enemies=AtlasRoutes.enemies(ruler());
        String summary=font.width(enemies.detail())<=PW-10?enemies.detail():
            enemies.count()==Crown.ALL.length-1?tr("rivals.all"):tr("rivals.count",enemies.count());
        text(g,summary,PANEL+5,200,PW-10,OakTheme.INK_CRIMSON);
        area(PANEL,198,PW,13,enemies.detail(),null);
        int visited=0;
        for(var entry:issue.chart())if(issue.known(entry))visited++;
        text(g,tr("visits",visited,issue.chart().size()),PANEL+3,219,116,OakTheme.INK);
        right(g,tr("battles",issue.battles()),RIGHT-3,219,104,OakTheme.INK_SOFT);
        area(PANEL,215,PW,15,issue.battles()==0?tr("peace"):issue.headline(),null);
    }
    private String stopDetail(Stop p){
        return stop(site,p)+"  /  "+district(p)+"   "+bearing(p.feet())+"\n"+coordinates(p.feet())+
            (p.entrance()?"\n"+exitTip(p):p.counter()?"\n"+AtlasRoutes.status(site,p)+ShopTrail.shelves(site,p):"");
    }
    private void local(GuiGraphics g,int hover){
        int first=page()*ROWS;
        for(int i=first;i<Math.min(first+ROWS,streets.stops.size());i++){
            int j=i;
            var p=streets.stops.get(i);
            var entry=ShopTrail.entry(site,p);
            row(g,74+17*(i-first),16,""+(i-first+1),stop(site,p),p.entrance()?tr(streets.exits.get(p).key()):entry==null?bearing(p.feet()):tr(entry.available()?entry.stock().key():entry.key()),
                p.entrance(),i==selected||i==hover,p.equals(tracked(site)),stopDetail(p),()->navigate(j));
        }
        rule(g,196);
        OakTheme.card(g,PANEL,200,PW,29,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        Stop at=preview.stop;
        text(g,coordinates(at.feet()),PANEL+5,204,145,OakTheme.INK);
        int count=preview.from(player()).steps();
        right(g,tr("steps",count),RIGHT-5,204,74,OakTheme.INK_GOLD);
        text(g,AtlasRoutes.status(site,at),PANEL+5,217,PW-10,OakTheme.INK_EMERALD);
        area(PANEL,199,PW,31,stopDetail(at)+"\n"+tr("walking.tip"),null);
    }
    private void footer(GuiGraphics g){
        if(remaining>0){
            if(font.width(notice)<=PW-6)mid(g,notice,PANEL+PW/2,236,PW-4,OakTheme.INK_CRIMSON);
            else{
                var lines=font.split(Component.literal(notice),PW-10);
                int h=lines.size()*10+6,y=248-h;
                OakTheme.card(g,PANEL,y,PW,h,OakTheme.VELLUM_WARN,OakTheme.INK_CRIMSON);
                for(int i=0;i<lines.size();i++)g.drawString(font,lines.get(i),PANEL+5,y+4+i*10,OakTheme.INK,false);
            }
        }
        else if(target>=0){
            boolean hot=hit(PANEL,232,PW,15);
            OakTheme.card(g,PANEL,232,PW,15,hot?OakTheme.VELLUM_SEL:OakTheme.VELLUM_TIP,hot?OakTheme.COPPER_DARK:OakTheme.INK_EMERALD);
            text(g,tr("target",destination()),PANEL+5,236,PW-26,OakTheme.INK_EMERALD);
            right(g,"×",RIGHT-6,236,14,OakTheme.INK_CRIMSON);
            area(PANEL,232,PW,15,tr("clear"),()->{clear();turn();});
        }else if(available()){
            mid(g,tr("counter.cycle"),PANEL+PW/2,236,PW-4,OakTheme.INK_SKY);
            area(PANEL,232,PW,15,tr("counter.tip"),this::nextCounter);
        }else mid(g,tr("controls"),PANEL+PW/2,236,PW-4,OakTheme.INK_MUTE);
        boolean active=site!=null&&(streets==null?target==site.key():preview.stop.equals(tracked(site)));
        button(g,PANEL,251,96,tr(active?"cancel":"go"),tr("row.tip"),
            active?OakTheme.Tone.COPPER:OakTheme.Tone.SKY,active,site==null?null:this::guide);
        if(streets==null){
            button(g,374,251,77,tr("help"),tr("help.tip"),OakTheme.Tone.CREAM,false,this::help);
            button(g,455,251,51,tr("close",key.getTranslatedKeyMessage().getString()),"",OakTheme.Tone.OAK,false,this::onClose);
        }else{
            button(g,374,251,65,tr("gate.back"),tr("gate.back.tip"),OakTheme.Tone.CREAM,false,this::gateBearing);
            boolean loop=active(site)!=null&&touring();
            button(g,443,251,63,tr(loop?"loop.stop":"loop"),tr("loop.tip"),
                loop?OakTheme.Tone.EMERALD:OakTheme.Tone.OAK,loop,this::circuit);
        }
        if(streets==null&&Chronicle.current!=null){
            boolean known=site!=null&&(site.house()==0||issue.known(site));
            button(g,PANEL,271,74,PaperScreen.word("realm.tab.2"),PaperScreen.word("realm.map_tip"),OakTheme.Tone.CREAM,false,
                ()->Planner.open(this,proposed!=null?proposed:known?site.waypoint():null));
            button(g,352,271,74,PaperScreen.word("realm.tab.5"),tr("visit"),OakTheme.Tone.CREAM,false,
                known?()->WarRoom.open(this,-1,site.key()):null);
            int ruler=ruler();
            button(g,430,271,76,PaperScreen.word("realm.tab.6"),tr("visit"),OakTheme.Tone.CREAM,false,
                known&&ruler>=1&&ruler<=7?()->RoyalBook.treatiesAt(this,ruler):null);
        }else mid(g,tr(streets==null?"keys":"street.keys"),PANEL+PW/2,273,PW-4,OakTheme.INK_MUTE);
    }
    @Override void paint(GuiGraphics g){
        if(minecraft.player==null)return;
        lane=streets==null?AtlasRoutes.lane(issue,site):null;
        supply=streets!=null||site==null?null:AtlasRoutes.supply(issue,site,player(),lane);
        int hover=nearest(mx,my);
        map(g,hover);
        top(g);
        if(streets==null)mainland(g,hover);else local(g,hover);
        footer(g);
    }

    private void help(){
        turn();
        minecraft.setScreen(new AlertScreen(()->minecraft.setScreen(this),Component.literal(tr("title")),
            Component.literal(tr("help.body",key.getTranslatedKeyMessage().getString()))));
    }
    private void frontier(){
        if(Chronicle.current==null){
            var latest=Gazette.client;
            if(latest!=null&&latest.canJoin()){
                turn();
                minecraft.setScreen(new ConfirmScreen(yes->{
                    if(yes){latest.confirm();minecraft.setScreen(null);}
                    else minecraft.setScreen(this);
                },Component.literal(tr("confirm.title")),Component.literal(tr("confirm.body")),
                Component.literal(tr("confirm.yes")),Component.literal(tr("confirm.no"))));
                return;
            }
            String reason=restriction(issue);
            minecraft.setScreen(new AlertScreen(()->minecraft.setScreen(this),
                Component.literal(tr(reason.isEmpty()?"loading":"unavailable")),
                Component.literal(reason.isEmpty()?tr("pending"):reason)));
            return;
        }
        FrontierBook.realm=house>7?0:ruler();FrontierBook.place=0;
        turn();minecraft.setScreen(new FrontierBook(this));
    }
    private void trade(){
        if(Chronicle.current==null||Chronicle.current.convoys.lanes.isEmpty()){note(tr("trade.none"));return;}
        turn();minecraft.setScreen(new TradeRoads(this,house));
    }
    private int ruler(){return site==null?banner(house):AtlasRoutes.owner(site.key());}
    private void court(){turn();minecraft.setScreen(new Standing(this,ruler()));}
    private void zoom(int step){
        if(!view.canZoom(step))return;
        view.zoomAt(step,CENTER,CENTER);
        if(view.level()>0&&site!=null)focus(streets==null?site.waypoint():preview.stop.feet());
    }
    private void pin(int id,boolean guide){
        if(id<0)return;
        if(streets==null){
            var at=issue.find(id);
            if(at==null)return;
            if(guide)navigate(at);
            else{choose(at.house(),at.type());turn();}
        }else if(id<streets.stops.size()){
            if(guide)navigate(id);else{select(id);turn();}
        }
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button>1&&key.matchesMouse(button)){onClose();return true;}
        int a=u(x),b=v(y);
        if(button==0&&press(a,b))return true;
        if(inside(a,b)){
            if(button==1)pin(nearest(a,b),true);
            if(button==0){held=true;dragged=false;dragX=a;dragY=b;}
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(held&&button==0){
            int a=u(x),b=v(y);
            if(dragged||Math.abs(a-dragX)+Math.abs(b-dragY)>2){
                view.pan(a-dragX,b-dragY);dragged=true;dragX=a;dragY=b;
            }
            return true;
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(held&&button==0){
            held=false;
            if(!dragged){
                int id=nearest(u(x),v(y));
                if(streets==null&&inside(u(x),v(y))){
                    proposed=null;
                    if(id<0){
                        proposed=new BlockPos((int)Math.floor(view.x(u(x))),player().getY(),(int)Math.floor(view.z(v(y))));
                        note(PaperScreen.word("realm.picked",proposed.getX(),proposed.getZ()));
                    }
                }
                pin(id,false);
            }
            return true;
        }
        return super.mouseReleased(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double amount){
        if(amount==0)return false;
        int a=u(x),b=v(y),step=amount>0?1:-1;
        if(inside(a,b))view.zoomAt(step,a,b);
        else flip(-step);
        return true;
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(key.matches(code,scan)){minecraft.setScreen(null);return true;}
        switch(code){
            case GLFW.GLFW_KEY_R->court();
            case GLFW.GLFW_KEY_TAB->frontier();
            case GLFW.GLFW_KEY_M->switchMap();
            case GLFW.GLFW_KEY_N->{if(streets==null&&BorderLayer.available())borders.toggleKey();}
            case GLFW.GLFW_KEY_H->help();
            case GLFW.GLFW_KEY_G->trade();
            case GLFW.GLFW_KEY_B->gateBearing();
            case GLFW.GLFW_KEY_C->nextCounter();
            case GLFW.GLFW_KEY_L->circuit();
            case GLFW.GLFW_KEY_ESCAPE,GLFW.GLFW_KEY_BACKSPACE->{if(streets!=null&&back==null)mainland();else onClose();}
            case GLFW.GLFW_KEY_LEFT,GLFW.GLFW_KEY_PAGE_UP->flip(-1);
            case GLFW.GLFW_KEY_RIGHT,GLFW.GLFW_KEY_PAGE_DOWN->flip(1);
            case GLFW.GLFW_KEY_UP->move(-1);
            case GLFW.GLFW_KEY_DOWN->move(1);
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER->guide();
            case GLFW.GLFW_KEY_DELETE->{clear();turn();}
            case GLFW.GLFW_KEY_HOME,GLFW.GLFW_KEY_0->view.reset();
            case GLFW.GLFW_KEY_KP_ADD,GLFW.GLFW_KEY_EQUAL->zoom(1);
            case GLFW.GLFW_KEY_KP_SUBTRACT,GLFW.GLFW_KEY_MINUS->zoom(-1);
            case GLFW.GLFW_KEY_W->view.pan(0,32);
            case GLFW.GLFW_KEY_S->view.pan(0,-32);
            case GLFW.GLFW_KEY_A->view.pan(32,0);
            case GLFW.GLFW_KEY_D->view.pan(-32,0);
            default->{
                int n=code-GLFW.GLFW_KEY_1;
                if(streets==null&&n>=0&&n<3){
                    Site s=issue.find(house*3+n);
                    if(s!=null)navigate(s);
                }else if(streets!=null&&n>=0&&n<ROWS){
                    int ix=page()*ROWS+n;
                    if(ix<streets.stops.size())navigate(ix);
                }else return super.keyPressed(code,scan,mods);
            }
        }
        return true;
    }
}
