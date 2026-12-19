package realm.kingdoms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import realm.kingdoms.Kingdoms;
import static realm.kingdoms.client.AtlasNames.tr;
import static realm.kingdoms.client.Compass.*;

/** All pointer tests and drawing use the same logical coordinates. */
abstract class AtlasCanvas extends Screen {
    static final int W=518,H=292,PANEL=274,RIGHT=506,PW=RIGHT-PANEL;
    static final int INK=OakTheme.INK,NAVY=OakTheme.VELLUM,EDGE=OakTheme.BORDER_WARM,MUTE=OakTheme.INK_MUTE,
        COPPER=OakTheme.COPPER,MINT=OakTheme.INK_EMERALD,RED=OakTheme.INK_CRIMSON,STONE=OakTheme.BORDER_WARM;
    static final ResourceLocation[] ARMS=new ResourceLocation[11];
    static final ResourceLocation NORTH=art("northwind"),PAPER=art("vellum");
    static {for(int i=0;i<ARMS.length;i++)ARMS[i]=art("seal_"+i);}
    record Box(int x,int y,int w,int h){
        boolean contains(int a,int b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
        boolean meets(Box b){return x+w>b.x&&x<b.x+b.w&&y+h>b.y&&y<b.y+b.h;}
    }
    private record Control(Box box,Runnable click){}
    private final List<Control> controls=new ArrayList<>();
    private float scale;
    private int ox,oy;
    int mx,my;
    String tip="";
    AtlasCanvas(){this("title");}
    AtlasCanvas(String title){super(Component.literal(tr(title)));}
    static ResourceLocation art(String id){return ResourceLocation.tryParse(Kingdoms.ID+":textures/gui/"+id+".png");}
    @Override protected void init(){
        scale=Math.min(2.65f,Math.min((width-8f)/W,(height-8f)/H));
        if(scale>1&&scale<1.055f)scale=1;
        if(scale>2&&scale<2.1f)scale=2;
        ox=Math.round((width-W*scale)/2);oy=Math.round((height-H*scale)/2);
        controls.clear();
    }
    @Override public boolean isPauseScreen(){return false;}
    int u(double x){return (int)Math.floor((x-ox)/scale);}
    int v(double y){return (int)Math.floor((y-oy)/scale);}
    void clipMap(){
        var window=minecraft.getWindow();
        double rx=window.getWidth()/(double)width,ry=window.getHeight()/(double)height;
        int x=(int)Math.round((ox+AtlasView.LEFT*scale)*rx),y=(int)Math.round((oy+AtlasView.TOP*scale)*ry);
        int x1=(int)Math.round((ox+AtlasView.END*scale)*rx),y1=(int)Math.round((oy+AtlasView.END*scale)*ry);
        RenderSystem.enableScissor(x,window.getHeight()-y1,x1-x,y1-y);
    }
    boolean hit(int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    void area(int x,int y,int w,int h,String help,Runnable action){
        if(hit(x,y,w,h)&&!help.isEmpty())tip=help;
        controls.add(new Control(new Box(x,y,w,h),action));
    }
    boolean press(int x,int y){
        for(int i=controls.size()-1;i>=0;i--){
            var widget=controls.get(i);
            if(widget.box.contains(x,y)){
                if(widget.click!=null)widget.click.run();
                return true;
            }
        }
        return false;
    }
    static void rect(GuiGraphics g,int x,int y,int w,int h,int color){
        if(w>0&&h>0)g.fill(x,y,x+w,y+h,color);
    }
    static void box(GuiGraphics g,int x,int y,int w,int h,int edge,int center){
        rect(g,x,y,w,h,edge);rect(g,x+1,y+1,w-2,h-2,center);
    }
    static void gem(GuiGraphics g,int x,int y,int radius,int color){
        for(int i=-radius;i<=radius;i++)rect(g,x-radius+Math.abs(i),y+i,2*(radius-Math.abs(i))+1,1,color);
    }
    static void rule(GuiGraphics g,int y){OakTheme.divider(g,PANEL,y,PW);}
    static void image(GuiGraphics g,ResourceLocation tex,int x,int y,int w,int h,int u,int v){
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);g.blit(tex,x,y,w,h,0,0,u,v,u,v);RenderSystem.disableBlend();
    }
    private void line(GuiGraphics g,String s,int x,int y,int max,int c,float size,int align){
        if(s.isEmpty()||max<=0)return;
        int w=font.width(s);
        float ratio=Math.min(size,max/(float)Math.max(1,w));
        int start=x-Math.round(w*ratio*align/2);
        if(ratio<.86f&&hit(start,y-2,max,13))tip=s;
        g.pose().pushPose();g.pose().translate(start,y+(size-ratio)*4,0);g.pose().scale(ratio,ratio,1);
        g.drawString(font,s,0,0,c,false);
        g.pose().popPose();
    }
    void text(GuiGraphics g,String s,int x,int y,int w,int c){line(g,s,x,y,w,c,1,0);}
    void right(GuiGraphics g,String s,int x,int y,int w,int c){line(g,s,x,y,w,c,1,2);}
    void mid(GuiGraphics g,String s,int x,int y,int w,int c){line(g,s,x,y,w,c,1,1);}
    void heading(GuiGraphics g,String s,int x,int y,int w,int c){line(g,s,x,y,w,c,1.24f,0);}
    void button(GuiGraphics g,int x,int y,int w,String name,String help,boolean selected,Runnable press){
        button(g,x,y,w,name,help,OakTheme.Tone.OAK,selected,press);
    }
    void button(GuiGraphics g,int x,int y,int w,String name,String help,OakTheme.Tone tone,boolean selected,Runnable press){
        boolean enabled=press!=null,hot=enabled&&hit(x,y,w,17);
        int fg=OakTheme.bevelButton(g,x,y,w,17,tone,hot,selected,enabled);
        mid(g,name,x+w/2,y+5,w-6,fg);
        area(x,y,w,17,help,press);
    }
    abstract void paint(GuiGraphics pose);
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        mx=u(x);my=v(y);tip="";controls.clear();
        renderBackground(g);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        OakTheme.window(g,W,H);
        paint(g);
        OakTheme.tooltip(g,font,mx,my,W,H,tip);
        g.pose().popPose();
    }
}
