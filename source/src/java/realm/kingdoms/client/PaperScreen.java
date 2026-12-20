package realm.kingdoms.client;

import java.util.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Scaled parchment controls for the court and the person standing in front of us. */
abstract class PaperScreen extends Screen {
    static final int W=540,H=300;
    static final int OAK=OakTheme.OAK_MID,DEEP=OakTheme.OAK_DARK,GOLD=OakTheme.BTN_GOLD,BRASS=OakTheme.COPPER,
        PAPER=OakTheme.VELLUM,PALE=OakTheme.BTN_TEXT,INK=OakTheme.INK,SOFT=OakTheme.INK_SOFT,GOOD=OakTheme.INK_EMERALD,BAD=OakTheme.INK_CRIMSON;
    record Button(int x,int y,int w,int h,Runnable action){
        boolean contains(int a,int b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
    }
    private final List<Button> buttons=new ArrayList<>();
    private int focus=-1,ox,oy;
    int mx,my;
    float scale;
    private boolean held;
    private String tip="";
    PaperScreen(String title){super(new TextComponent(title));}
    static String word(String key,Object... args){return I18n.get("dragonkingdoms."+key,args);}
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        double pixel=minecraft.getWindow().getGuiScale();
        float fit=Math.min((width-6f)/W,(height-6f)/H);
        scale=(float)Math.min(fit,Math.max(1,Math.floor(fit*pixel))/pixel);
        ox=Math.round((width-W*scale)/2);oy=Math.round((height-H*scale)/2);clearFocus();
    }
    void clearFocus(){buttons.clear();focus=-1;tip="";}
    int px(double x){return (int)Math.floor((x-ox)/scale);}
    int py(double y){return (int)Math.floor((y-oy)/scale);}
    boolean hit(int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    void rect(PoseStack g,int x,int y,int w,int h,int color){if(w>0&&h>0)fill(g,x,y,x+w,y+h,color);}
    void frame(PoseStack g,int x,int y,int w,int h,int color){
        rect(g,x,y,w,1,color);rect(g,x,y+h-1,w,1,color);rect(g,x,y,1,h,color);rect(g,x+w-1,y,1,h,color);
    }
    void paper(PoseStack g,int x,int y,int w,int h){
        OakTheme.card(g,x,y,w,h,PAPER,OakTheme.BORDER_DARK);
        frame(g,x+3,y+3,w-6,h-6,0xffceba90);
    }
    void line(PoseStack g,String text,int x,int y,int w,int color){
        if(text.isEmpty()||w<1)return;
        if(font.width(text)>w){
            if(hit(x,y-2,w,14))tip=text;
            text=font.plainSubstrByWidth(text,Math.max(1,w-font.width("…")))+"…";
        }
        font.draw(g,text,x,y,color);
    }
    void center(PoseStack g,String text,int x,int y,int w,int color){
        int len=font.width(text);if(len<=w){line(g,text,x+(w-len)/2,y,w,color);return;}
        float factor=Math.max(.72f,w/(float)len);
        if(hit(x,y-3,w,16))tip=text;
        g.pushPose();g.translate(x,y+(1-factor)*4,0);g.scale(factor,factor,1);line(g,text,0,0,(int)(w/factor),color);g.popPose();
    }
    void paragraph(PoseStack g,String text,int x,int y,int w,int rows,int color){
        var split=font.split(new TextComponent(text),w);
        for(int i=0;i<Math.min(split.size(),rows);i++)font.draw(g,split.get(i),x,y+i*12,color);
        if(split.size()>rows&&hit(x,y,w,rows*12))tip=text;
    }
    void crown(PoseStack g,int x,int y){
        rect(g,x,y,20,19,0xffaa4e22);rect(g,x,y,20,1,GOLD);
        for(int j=0;j<5;j++)rect(g,x+2*j,y+19+j,20-4*j,1,0xffaa4e22);
        rect(g,x+4,y+10,12,3,GOLD);rect(g,x+4,y+14,12,1,GOLD);
        for(int j=0;j<3;j++)rect(g,x+4+5*j,y+(j==1?5:7),2,j==1?5:3,GOLD);
    }
    void button(PoseStack g,int x,int y,int w,int h,String label,boolean selected,Runnable action){
        boolean enabled=action!=null;
        boolean chosen=enabled&&focus==buttons.size(),hot=enabled&&hit(x,y,w,h);
        if(enabled)buttons.add(new Button(x,y,w,h,action));
        var tone=selected?OakTheme.Tone.OAK:OakTheme.Tone.CREAM;
        int ink=OakTheme.bevelButton(g,x,y,w,h,tone,hot||chosen,false,enabled||selected);
        if(selected)rect(g,x+2,y+h-3,w-4,2,BRASS);
        if(chosen)frame(g,x+2,y+2,w-4,h-4,selected?GOLD:GOOD);
        center(g,label,x+4,y+(h-9)/2,w-8,ink);
    }
    void button(PoseStack g,int x,int y,int w,String label,Runnable action){button(g,x,y,w,20,label,false,action);}
    void region(int x,int y,int w,int h,Runnable action){buttons.add(new Button(x,y,w,h,action));}
    boolean framed(){return true;}
    void hudPanel(PoseStack g,int x,int y,int w,int h){
        rect(g,x,y,w,h,0xd81f150e);
        frame(g,x,y,w,h,0xff5a3d24);
        rect(g,x+1,y+1,w-2,1,0x55d8aa64);
    }
    void pill(PoseStack g,int x,int y,int w,int h,String label,boolean selected,boolean accent,Runnable action){
        boolean enabled=action!=null;
        boolean chosen=enabled&&focus==buttons.size(),hot=enabled&&hit(x,y,w,h);
        if(enabled)buttons.add(new Button(x,y,w,h,action));
        int bg=!enabled?0x9e1a130e:accent?(hot||chosen?0xe82d6b47:0xdd225236):selected?(hot||chosen?0xe86e4320:0xe0583418):(hot||chosen?0xe53b2719:0xd4261a11);
        int border=!enabled?0x88443528:accent?0xff6bc28c:(selected||hot||chosen)?0xffe2b468:0xff6b4b2d;
        rect(g,x,y,w,h,bg);
        frame(g,x,y,w,h,border);
        if(selected||hot||chosen)rect(g,x+1,y+1,2,h-2,accent?0xff9ff0ba:GOLD);
        int ink=!enabled?0xff948474:accent?0xfff2ffe9:(selected||hot||chosen)?0xfffff1d0:0xfff0dfc0;
        center(g,label,x+5,y+(h-8)/2,w-10,ink);
    }
    void pillLeft(PoseStack g,int x,int y,int w,int h,String prefix,String label,String suffix,boolean highlight,Runnable action){
        boolean enabled=action!=null;
        boolean chosen=enabled&&focus==buttons.size(),hot=enabled&&hit(x,y,w,h);
        if(enabled)buttons.add(new Button(x,y,w,h,action));
        boolean active=hot||chosen||highlight;
        int bg=!enabled?0x991a130e:active?0xe8422b1b:0xd4221710;
        int border=!enabled?0x88443528:active?0xffe5b869:0xff5d4026;
        rect(g,x,y,w,h,bg);
        frame(g,x,y,w,h,border);
        if(active)rect(g,x+1,y+1,3,h-2,GOLD);
        int lx=x+7;
        if(!prefix.isEmpty()){
            font.draw(g,prefix,lx,y+(h-8)/2,active?GOLD:0xffb89464);
            lx+=font.width(prefix)+4;
        }
        int rightPad=suffix.isEmpty()?6:font.width(suffix)+10;
        int ink=!enabled?0xff8c7d6e:active?0xfffff4da:0xfff2e3c8;
        line(g,label,lx,y+(h-8)/2,Math.max(8,x+w-rightPad-lx),ink);
        if(!suffix.isEmpty())font.draw(g,suffix,x+w-font.width(suffix)-6,y+(h-8)/2,active?GOLD:0xffc29c68);
    }
    void itemIcon(PoseStack g,ItemStack stack,int x,int y){
        if(stack.isEmpty())return;
        var matrix=RenderSystem.getModelViewStack();
        matrix.pushPose();matrix.mulPoseMatrix(g.last().pose());RenderSystem.applyModelViewMatrix();
        itemRenderer.renderAndDecorateFakeItem(stack,x,y);
        matrix.popPose();RenderSystem.applyModelViewMatrix();
    }
    void hint(String text){if(text!=null&&!text.isEmpty())tip=text;}
    abstract void paint(PoseStack g,float partial);
    @Override public void render(PoseStack g,int mouseX,int mouseY,float partial){
        mx=px(mouseX);my=py(mouseY);buttons.clear();tip="";
        g.pushPose();g.translate(ox,oy,0);g.scale(scale,scale,1);
        if(framed()){
            frame(g,0,0,W,H,OakTheme.OAK_OUTLINE);
            frame(g,1,1,W-2,H-2,OakTheme.OAK_HI);frame(g,2,2,W-4,H-4,DEEP);
            rect(g,3,3,W-6,34,OAK);rect(g,3,H-26,W-6,23,DEEP);
            rect(g,3,4,W-6,1,OakTheme.OAK_HI);
            for(int x:new int[]{4,W-9})for(int y:new int[]{5,H-11})OakTheme.rivet(g,x,y);
            rect(g,3,36,W-6,1,BRASS);rect(g,3,H-26,W-6,1,BRASS);
            crown(g,11,8);
        }
        paint(g,partial);
        OakTheme.tooltip(g,font,mx,my,W,H,tip);
        g.popPose();
    }
    private void click(Button button){clearFocus();Compass.turn();button.action.run();}
    @Override public boolean mouseClicked(double x,double y,int key){
        if(key>1&&Compass.key!=null&&Compass.key.matchesMouse(key)){onClose();return true;}
        if(key==0)for(var b:buttons)if(b.contains(px(x),py(y))){click(b);return true;}
        return super.mouseClicked(x,y,key);
    }
    @Override public void mouseMoved(double x,double y){focus=-1;}
    void focusStep(int by){
        if(!buttons.isEmpty())focus=Math.floorMod(focus<0?(by<0?buttons.size()-1:0):focus+by,buttons.size());
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_TAB&&!buttons.isEmpty()){
            focusStep(hasShiftDown()?-1:1);return true;
        }
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER||key==GLFW.GLFW_KEY_SPACE){
            if(!held&&focus>=0&&focus<buttons.size())click(buttons.get(focus));held=true;return true;
        }
        if(Compass.key!=null&&Compass.key.matches(key,scan)){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public boolean keyReleased(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER||key==GLFW.GLFW_KEY_SPACE)held=false;
        return super.keyReleased(key,scan,mods);
    }
}
