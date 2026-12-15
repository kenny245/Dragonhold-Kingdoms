package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.client.FrontierBook.*;
import static realm.kingdoms.client.Compass.GOLD;
import static realm.kingdoms.client.Compass.IVORY;

/** The reports are observations when the letter was sealed, never live stock or a quote. */
final class TradeRoads extends Screen {
    private final Screen parent;
    private int row,ox,oy;
    private float scale;
    TradeRoads(Screen parent){super(new TextComponent("商路 · Routes"));this.parent=parent;}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        scale=Math.min(2.6f,Math.min((width-8f)/W,(height-8f)/H));
        ox=Math.round((width-W*scale)*.5f);oy=Math.round((height-H*scale)*.5f);
    }
    private boolean chinese(){return minecraft.getLanguageManager().getSelected().getCode().startsWith("zh");}
    private String label(String cn,String en){return chinese()?cn:en;}
    private String town(int house){
        return chinese()?Crown.of(house).places()[0]:switch(house){
            case 1->"Cold Bough";case 2->"Starbell";case 3->"Sunear";case 4->"Ringwood";
            case 5->"Tideport";case 6->"Sunspire";case 7->"Ironspine";default->"Windsalt";
        };
    }
    private void line(PoseStack g,int x,int y,String value,int color){font.draw(g,value,x,y,color);}
    @Override public void render(PoseStack g,int x,int y,float partial){
        var m=Chronicle.current;
        if(m==null||m.convoys.lanes.isEmpty()){onClose();return;}
        int mx=(int)((x-ox)/scale),my=(int)((y-oy)/scale);
        var routes=m.convoys.lanes;
        row=Math.floorMod(row,routes.size());
        renderBackground(g);g.pushPose();g.translate(ox,oy,0);g.scale(scale,scale,1);
        box(g,0,0,W,H,EDGE,INK);
        box(g,4,4,W-8,H-8,GOLD,0xff172c30);
        line(g,17,17,label("商盟驿路   ·   第 "+m.turn+" 轮","Guild routes   /   Turn "+m.turn),GOLD);
        line(g,391,17,label("返回   G / Esc","Back   G / Esc"),PALE);
        for(int i=0;i<routes.size();i++){
            var t=routes.get(i);
            int top=36+24*i;
            boolean hot=mx>=15&&mx<214&&my>=top&&my<top+22;
            box(g,15,top,198,22,hot||i==row?GOLD:TAUPE,i==row?0xff76482a:INK);
            art(g,FLAGS[t.from],20,top+3,13,16,32,40);
            line(g,39,top+7,town(t.from)+"  →  "+town(t.to),IVORY);
        }
        var l=routes.get(row);
        box(g,222,36,249,165,TAUPE,INK);
        line(g,232,47,town(l.from)+(l.relay?" → "+town(9):"")+" → "+town(l.to),GOLD);
        line(g,232,65,l.distance+label(" 格  ·  预计 "+l.duration()+" 轮"," blocks  /  "+l.duration()+" turns"),PALE);
        String state=l.halted>0?label("停运 · 等待恢复通商","Suspended · waiting for trade"):
            l.moving()?label("在途 · 还需 "+(l.due-m.turn)+" 轮","Travelling · "+(l.due-m.turn)+" turns remaining"):
            label("等候下次发函","Awaiting next departure");
        line(g,232,82,state,l.halted>0?0xfff49875:GREEN);
        if(l.moving()){
            int done=(int)(220L*(m.turn-l.sent)/l.duration());
            box(g,232,95,225,6,EDGE,0xff374f52);
            if(done>0)box(g,234,97,done,2,GOLD,GOLD);
        }
        line(g,232,108,label("已收 "+l.delivered+"   失联 "+l.lost+"   撤回 "+l.revoked,
                "Received "+l.delivered+"   Lost "+l.lost+"   Recalled "+l.revoked),IVORY);
        String goods=switch(l.report){
            case 1->label("粮食紧缺","Grain needed");case 2->label("木料紧缺","Timber needed");
            case 3->label("石材紧缺","Stone needed");default->label("常态","Normal supplies");};
        line(g,232,133,l.received==0?label("尚未收到来函","No letter received"):town(l.from)+" · "+goods,GOLD);
        if(l.received>0)line(g,232,148,label("第 "+l.sourceTurn+" 轮发函 · 第 "+l.received+" 轮签收",
                "Sent "+l.sourceTurn+"   Received "+l.received),MUTED);
        line(g,232,178,label("回车标记到达地","Enter to track destination"),PALE);
        line(g,17,214,label("每条商路每日一份行资，信使运送出发时的行情。交易以柜台复核为准。",
                "One dispatch per route per day. Letters show earlier demand. Check prices at the counter."),IVORY);
        line(g,17,232,label("建议路线，沿途道路尚需勘察。方向键切换，点选路线或按回车指路。",
                "Suggested routes. Terrain may vary. Use arrows to select a route and Enter to track it."),MUTED);
        g.popPose();
    }
    private void track(){
        var m=Chronicle.current;
        if(m==null||m.convoys.lanes.isEmpty())return;
        Compass.target=m.convoys.lanes.get(Math.floorMod(row,m.convoys.lanes.size())).to*3;
        minecraft.setScreen(null);
    }
    @Override public void onClose(){minecraft.setScreen(parent);}
    @Override public boolean mouseClicked(double x,double y,int button){
        int a=(int)((x-ox)/scale),b=(int)((y-oy)/scale);
        if(a>=380&&a<=474&&b>=9&&b<31)onClose();
        else if(a>=15&&a<=213&&b>=36&&b<204&&Chronicle.current!=null){
            int i=(b-36)/24;
            if(i<Chronicle.current.convoys.lanes.size()){row=i;if(button==1)track();}
        }else if(a>=226&&a<=470&&b>=170&&b<=197)track();
        else return false;
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        switch(key){
            case GLFW.GLFW_KEY_G,GLFW.GLFW_KEY_ESCAPE,GLFW.GLFW_KEY_TAB->onClose();
            case GLFW.GLFW_KEY_UP,GLFW.GLFW_KEY_LEFT->row--;
            case GLFW.GLFW_KEY_DOWN,GLFW.GLFW_KEY_RIGHT->row++;
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER->track();
            default->{return super.keyPressed(key,scan,mods);}
        }
        return true;
    }
}
