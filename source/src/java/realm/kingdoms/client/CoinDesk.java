package realm.kingdoms.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.Coffer;
import realm.kingdoms.TradeStatus;

/** A local coin hand-off, not an atlas action. */
public final class CoinDesk extends PaperScreen {
    private Coffer.Page page;
    private boolean deposit;
    private int amount,confirm,waiting,age;
    private static String tr(String key,Object... args){return word("coffer."+key,args);}
    private CoinDesk(Coffer.Page page){
        super(tr("title"));this.page=page;choose(page.wallet()>0);
    }
    public static void receive(Coffer.Page reply){
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD||mc.player==null||!mc.player.isAlive())return;
        if(reply.previous()==0){
            if(mc.screen==null||mc.screen instanceof CoinDesk)mc.setScreen(new CoinDesk(reply));
            else reply.order(0);
        }else if(mc.screen instanceof CoinDesk desk&&desk.page.nonce()==reply.previous()){
            if(reply.nonce()==0){mc.player.displayClientMessage(reply.status().message(),true);desk.onClose();return;}
            desk.page=reply;desk.waiting=desk.age=0;desk.choose(desk.deposit);
        }
    }
    @Override public void removed(){
        if(minecraft.player!=null&&minecraft.player.connection.getConnection().isConnected())page.order(0);
    }
    @Override public void tick(){
        if(minecraft.player==null||!minecraft.player.isAlive()||minecraft.level==null||
                minecraft.level.dimension()!=Level.OVERWORLD||page.at().distToCenterSqr(minecraft.player.position())>36){
            onClose();return;
        }
        if(confirm>0)confirm--;
        if(++age>=1200||waiting>0&&--waiting==0){
            minecraft.player.displayClientMessage(TradeStatus.EXPIRED.message(),true);onClose();
        }
    }
    private int limit(){return (int)Math.min(deposit?page.wallet():page.cash(),23_040_000);}
    private void choose(boolean direction){
        if(waiting!=0)return;
        deposit=direction;amount=Math.min(1,limit());confirm=0;clearFocus();
    }
    private void update(int wanted){
        if(waiting!=0)return;
        amount=Math.min(limit(),Math.max(1,wanted));confirm=0;
    }
    private void transfer(){
        if(waiting>0||amount<1||amount>limit())return;
        if(confirm==0){confirm=100;return;}
        confirm=0;waiting=160;page.order(deposit?amount:-amount);
    }
    @Override void paint(GuiGraphics g,float partial){
        line(g,tr("title"),42,16,166,GOLD);line(g,page.at().toShortString(),219,16,246,PALE);
        button(g,504,10,23,"×",this::onClose);
        rect(g,3,37,W-6,237,TEAL);
        paper(g,10,42,240,225);paper(g,256,42,274,225);
        line(g,tr("available",page.cash()),23,57,214,INK);
        line(g,tr("wallet",page.wallet()),23,78,214,GOOD);
        rect(g,23,99,214,1,BRASS);
        line(g,tr("due",page.due()),23,114,214,SOFT);
        line(g,tr("moving",page.moving()),23,135,214,SOFT);
        String source=page.source()<0?tr("none"):tr("source",AtlasNames.capital(page.source()),page.received());
        paragraph(g,source,23,160,214,3,INK);
        paragraph(g,tr("location"),23,211,214,4,SOFT);
        button(g,270,55,119,23,tr("deposit"),deposit,waiting>0?null:()->choose(true));
        button(g,396,55,119,23,tr("withdraw"),!deposit,waiting>0?null:()->choose(false));
        center(g,tr("amount",amount),268,92,250,INK);
        int[] step={-100,-10,-1,1,10,100};
        for(int i=0;i<step.length;i++){
            int d=step[i];
            button(g,270+41*i,112,39,(d>0?"+":"")+d,waiting>0||amount+d<1||amount+d>limit()?null:()->update(amount+d));
        }
        button(g,270,139,66,tr("max"),waiting>0||limit()==0?null:()->update(limit()));
        button(g,342,139,173,tr(waiting>0?"wait":confirm>0?"confirm":"review"),amount>0&&waiting==0?this::transfer:null);
        rect(g,270,174,245,1,BRASS);
        if(confirm>0)paragraph(g,tr(deposit?"preview_in":"preview_out",amount,page.cash()+(deposit?amount:-amount)),270,188,245,5,INK);
        else if(page.status()!=TradeStatus.OK)paragraph(g,page.status().message().getString(),270,188,245,5,BAD);
        else if(page.moved()!=0)paragraph(g,tr(page.moved()>0?"in":"out",Math.abs(page.moved())),270,188,245,5,GOOD);
        else paragraph(g,tr("change"),270,188,245,5,SOFT);
        line(g,tr("keys"),16,282,505,PALE);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT){
            update(amount+(key==GLFW.GLFW_KEY_LEFT?-1:1)*(hasShiftDown()?10:1));return true;
        }
        if(key==GLFW.GLFW_KEY_END){update(limit());return true;}
        if(key==GLFW.GLFW_KEY_HOME){update(1);return true;}
        return super.keyPressed(key,scan,mods);
    }
}
