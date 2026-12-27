package realm.kingdoms.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import realm.kingdoms.Outworks.Yard;
import static realm.kingdoms.client.AtlasNames.*;
import static realm.kingdoms.client.Compass.*;

/** Uses the same surveyed entrances as the walking map. No command can
 * spend funds or force a chunk from this report. */
final class YardBook extends AtlasCanvas {
    private final Screen parent;
    private final List<Integer> houses;
    private int row,slot=1;
    YardBook(Screen source){
        super("yard.title");
        parent=source;
        houses=Chronicle.current.outworks.plans.stream().map(y->y.house).distinct().sorted().toList();
        row=Math.max(0,houses.indexOf(banner(FrontierBook.realm)));
    }
    @Override public void tick(){
        if(minecraft.level==null||minecraft.level.dimension()!=Level.OVERWORLD||Chronicle.current==null||Gazette.client==null)
            minecraft.setScreen(null);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
    private void select(int i){row=Math.floorMod(i,houses.size());turn();}
    private static String role(int n){return n==1?"industry":"service";}
    private void track(int n){
        var site=Gazette.client.find(3*houses.get(row));
        if(site==null)return;
        if(!Gazette.client.known(site)){clear();target=site.key();last=site.house();}
        else{
            var map=StreetMap.open(site);
            if(map==null)return;
            var stop=map.stops.stream().filter(p->p.kind().equals("extension")&&p.profile().equals(role(n))).findFirst();
            if(stop.isEmpty())return;
            follow(map,List.of(stop.get()));
        }
        turn();minecraft.setScreen(null);
    }
    private static String stage(Expanse m,Yard y){
        if(y.open())return tr("yard.open",y.done);
        if(y.hold!=Outworks.Hold.CLEAR)return tr("yard."+y.hold.name());
        if(y.seen<0)return tr("yard.wait");
        if(y.paid<0){
            if(m.turn<y.earliest())return tr("yard.reserve",y.earliest());
            var r=m.realms[m.ownerOf(y.house*3)];
            int wood=Math.max(0,y.wood()-r.wood),stone=Math.max(0,y.stone()-r.stone);
            return wood+stone>0?tr("yard.need",wood,stone):tr("yard.queue");
        }
        if(!y.ready(m.turn))return tr("yard.prep",y.paid+3);
        return tr(y.cursor==0?"yard.ready":"yard.work");
    }
    private void entry(GuiGraphics g,Expanse m,Yard p,int top){
        if(p==null)return;
        int n=p.number;
        boolean held=p.hold!=Outworks.Hold.CLEAR;
        area(188,top,313,99,"",()->{slot=n;turn();});
        OakTheme.card(g,188,top,313,99,held?OakTheme.VELLUM_WARN:OakTheme.VELLUM_CARD,slot==n?OakTheme.COPPER_DARK:OakTheme.BORDER_WARM);
        text(g,tr("yard."+role(n)),197,top+8,185,OakTheme.INK_GOLD);
        String pos=p.seen<0?tr("yard.gate"):p.x+"   "+p.y+"   "+p.z;
        button(g,393,top+5,99,tr("yard.track"),pos,OakTheme.Tone.SKY,false,()->track(n));
        text(g,stage(m,p),197,top+24,188,held?OakTheme.INK_CRIMSON:OakTheme.INK_EMERALD);
        text(g,tr(p.paid<0?"yard.cost":"yard.paid",p.wood(),p.stone()),197,top+40,287,OakTheme.INK);
        text(g,held?tr("yard.at",p.blockedX,p.blockedY,p.blockedZ):tr("yard.perk."+n),197,top+55,295,held?OakTheme.INK_CRIMSON:OakTheme.INK_SOFT);
        OakTheme.pixelBar(g,197,top+71,215,9,p.cursor,Math.max(1,p.total),12,
            p.open()?OakTheme.BAR_GREEN:OakTheme.BAR_GOLD,p.open()?OakTheme.BAR_GREEN_HI:OakTheme.BAR_GOLD_HI);
        right(g,p.cursor+" / "+p.total,491,top+72,74,OakTheme.INK_MUTE);
        text(g,pos,197,top+85,244,OakTheme.INK_MUTE);
    }
    @Override void paint(GuiGraphics g){
        var m=Chronicle.current;
        if(m==null||Gazette.client==null||houses.isEmpty())return;
        heading(g,tr("yard.title"),17,16,162,OakTheme.INK_GOLD);
        int h=houses.get(row);
        text(g,capital(h),189,18,126,OakTheme.crestInk(h));
        right(g,tr("trade.turn",m.turn),396,18,80,OakTheme.INK_SOFT);
        button(g,410,13,90,tr("yard.back"),"",OakTheme.Tone.OAK,false,this::onClose);
        for(int i=0;i<houses.size();i++){
            int id=houses.get(i),y=39+i*29,j=i,count=0;
            for(var p:m.outworks.plans)if(p.house==id&&p.open())count++;
            OakTheme.row(g,16,y,164,26,i==row,hit(16,y,164,26),i%2==1,OakTheme.crestInk(id));
            image(g,ARMS[id],22,y+4,15,18,32,40);
            text(g,capital(id),44,y+9,108,i==row?OakTheme.INK_GOLD:OakTheme.INK);
            right(g,count+"/2",173,y+9,23,OakTheme.INK_EMERALD);
            area(16,y,164,26,"",()->select(j));
        }
        entry(g,m,m.outworks.get(h,1),39);
        entry(g,m,m.outworks.get(h,2),142);
        text(g,tr("yard.note"),18,250,480,OakTheme.INK_SOFT);
        mid(g,tr("yard.keys"),W/2,269,W-32,OakTheme.INK_GOLD);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button>1&&key.matchesMouse(button)){minecraft.setScreen(null);return true;}
        return button==0&&press(u(x),v(y))||super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double v){
        if(v==0)return false;
        select(row+(v>0?-1:1));return true;
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(key.matches(code,scan)){minecraft.setScreen(null);return true;}
        switch(code){
            case GLFW.GLFW_KEY_ESCAPE,GLFW.GLFW_KEY_TAB,GLFW.GLFW_KEY_Y->onClose();
            case GLFW.GLFW_KEY_UP->select(row-1);
            case GLFW.GLFW_KEY_DOWN->select(row+1);
            case GLFW.GLFW_KEY_LEFT,GLFW.GLFW_KEY_RIGHT->{slot=3-slot;turn();}
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER->track(slot);
            default->{return super.keyPressed(code,scan,mods);}
        }
        return true;
    }
}
