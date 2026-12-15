package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import realm.kingdoms.Convoys.Lane;
import static realm.kingdoms.client.AtlasNames.*;
import static realm.kingdoms.client.Compass.*;

/** Only the last signed report is public. Prices, unsent demand, household
 * data and the merchant's actual availability stay at the counter. */
final class TradeRoads extends AtlasCanvas {
    private final Screen parent;
    private int row;
    TradeRoads(Screen parent){this(parent,FrontierBook.realm);}
    TradeRoads(Screen parent,int house){
        super("trade.title");
        this.parent=parent;
        List<Lane> lanes=routes();
        for(int i=0;i<lanes.size();i++)if(lanes.get(i).from==house||
            (house==Crown.HOME||house==Crown.MARKET)&&lanes.get(i).relay){row=i;break;}
    }
    private List<Lane> routes(){
        var m=Chronicle.current;
        if(m==null)return List.of();
        return m.convoys.lanes.stream().filter(l->AtlasRoutes.published(Gazette.client,l)).toList();
    }
    private Lane lane(){
        var all=routes();
        return all.isEmpty()?null:all.get(Math.floorMod(row,all.size()));
    }
    @Override public void tick(){
        if(minecraft.level==null||minecraft.level.dimension()!=Level.OVERWORLD||Gazette.client==null)
            minecraft.setScreen(null);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
    private void select(int index){row=index;turn();}
    private void track(int stop){
        var l=lane();
        if(l==null||stop==2&&!l.relay)return;
        int h=stop==1?l.from:stop==2?Crown.MARKET:l.to;
        clear();last=h;target=3*h;
        turn();minecraft.setScreen(null);
    }
    private void open(boolean counter){
        var l=lane();
        if(l!=null&&Almanac.openAt(this,Gazette.client.find(3*l.to),counter))turn();
    }
    @Override void paint(PoseStack g){
        var m=Chronicle.current;
        var all=routes();
        heading(g,tr("trade.title"),17,16,211,GOLD);
        button(g,410,13,90,tr("trade.back"),"",false,this::onClose);
        if(m==null||all.isEmpty()){
            mid(g,tr("trade.none"),W/2,H/2,W-30,MUTE);
            return;
        }
        right(g,tr("trade.turn",m.turn),398,18,145,IVORY);
        row=Math.floorMod(row,all.size());
        for(int i=0;i<all.size();i++){
            var l=all.get(i);
            int y=39+25*i;
            boolean hot=hit(16,y,210,23);
            box(g,16,y,210,23,hot||row==i?GOLD:EDGE,row==i?COPPER:hot?STONE:INK);
            image(g,ARMS[l.from],21,y+3,13,16,32,40);
            text(g,capital(l.from)+"  →  "+capital(l.to),41,y+8,167,row==i?GOLD:IVORY);
            gem(g,216,y+11,3,l.halted>0?RED:l.moving()?MINT:STONE);
            int j=i;
            area(16,y,210,23,AtlasRoutes.journey(l)+"\n"+AtlasRoutes.progress(l,m.turn)+"\n"+tr("trade.row"),()->select(j));
        }
        var l=all.get(row);
        box(g,235,39,266,173,EDGE,INK);
        text(g,AtlasRoutes.journey(l),244,47,248,GOLD);
        text(g,tr("trade.distance",l.distance,l.duration()),244,63,248,IVORY);
        text(g,AtlasRoutes.progress(l,m.turn),244,78,248,l.halted>0?RED:MINT);
        if(l.moving()){
            int done=(int)(246L*(m.turn-l.sent)/l.duration());
            box(g,244,90,248,5,EDGE,STONE);
            rect(g,245,91,Math.min(246,done),3,GOLD);
        }
        text(g,tr("trade.total",l.delivered,l.lost,l.revoked),244,101,248,IVORY);
        String goods=l.received==0?tr("trade.no.letter"):capital(l.from)+"   /   "+tr("trade.report."+l.report);
        text(g,goods,244,118,248,GOLD);
        if(l.received>0)text(g,tr("trade.letter",l.sourceTurn,l.received),244,132,248,MUTE);
        button(g,244,149,77,tr("trade.from"),capital(l.from),target==3*l.from,()->track(1));
        button(g,325,149,83,tr("trade.relay"),l.relay?capital(Crown.MARKET):tr("trade.direct"),
            l.relay&&target==3*Crown.MARKET,l.relay?()->track(2):null);
        button(g,412,149,80,tr("trade.end"),capital(l.to),target==3*l.to,()->track(3));
        boolean known=Gazette.client.known(Gazette.client.find(3*l.to));
        button(g,244,173,121,tr("trade.streets"),known?tr("toggle.tip"):tr("visit"),false,known?()->open(false):null);
        button(g,370,173,122,tr("trade.counter"),known?tr("counter.tip"):tr("visit"),false,known?()->open(true):null);
        mid(g,tr(known?"trade.known":"visit"),368,196,248,MUTE);
        rect(g,17,221,484,1,EDGE);
        text(g,tr("trade.note"),18,231,481,IVORY);
        text(g,tr("trade.caution"),18,247,481,MUTE);
        mid(g,tr("trade.controls"),W/2,269,W-36,GOLD);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button>1&&key.matchesMouse(button)){minecraft.setScreen(null);return true;}
        int a=u(x),b=v(y);
        if(button==0&&press(a,b))return true;
        if(button==1&&a>=16&&a<226&&b>=39&&(b-39)%25<23){
            int i=(b-39)/25;
            if(i<routes().size()){row=i;track(3);}
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double value){
        if(value==0)return false;
        select(row+(value>0?-1:1));return true;
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(key.matches(code,scan)){minecraft.setScreen(null);return true;}
        switch(code){
            case GLFW.GLFW_KEY_G,GLFW.GLFW_KEY_ESCAPE,GLFW.GLFW_KEY_TAB->onClose();
            case GLFW.GLFW_KEY_UP,GLFW.GLFW_KEY_LEFT->select(row-1);
            case GLFW.GLFW_KEY_DOWN,GLFW.GLFW_KEY_RIGHT->select(row+1);
            case GLFW.GLFW_KEY_1->track(1);
            case GLFW.GLFW_KEY_2->track(2);
            case GLFW.GLFW_KEY_3,GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER->track(3);
            case GLFW.GLFW_KEY_M->open(false);
            case GLFW.GLFW_KEY_C->open(true);
            default->{return super.keyPressed(code,scan,mods);}
        }
        return true;
    }
}
