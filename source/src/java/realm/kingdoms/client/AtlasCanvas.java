package realm.kingdoms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import realm.kingdoms.Kingdoms;
import static realm.kingdoms.client.AtlasNames.tr;
import static realm.kingdoms.client.Compass.*;

/** All pointer tests and drawing use the same logical coordinates. */
abstract class AtlasCanvas extends Screen {
    static final int W=518,H=292,PANEL=274,RIGHT=506,PW=RIGHT-PANEL;
    static final int INK=0xff142329,NAVY=0xff1d3239,EDGE=0xffa37b49,MUTE=0xffbac9bf,
        COPPER=0xff82502b,MINT=0xff9fdbb2,RED=0xffffa27e,STONE=0xff455a5e;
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
    AtlasCanvas(String title){super(new TextComponent(tr(title)));}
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
    static void rect(PoseStack g,int x,int y,int w,int h,int color){
        if(w>0&&h>0)fill(g,x,y,x+w,y+h,color);
    }
    static void box(PoseStack g,int x,int y,int w,int h,int edge,int center){
        rect(g,x,y,w,h,edge);rect(g,x+1,y+1,w-2,h-2,center);
    }
    static void gem(PoseStack g,int x,int y,int radius,int color){
        for(int i=-radius;i<=radius;i++)rect(g,x-radius+Math.abs(i),y+i,2*(radius-Math.abs(i))+1,1,color);
    }
    static void rule(PoseStack g,int y){rect(g,PANEL,y,PW,1,0xff826541);gem(g,PANEL+PW/2,y,2,EDGE);}
    static void image(PoseStack g,ResourceLocation tex,int x,int y,int w,int h,int u,int v){
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);RenderSystem.setShaderTexture(0,tex);
        blit(g,x,y,w,h,0,0,u,v,u,v);RenderSystem.disableBlend();
    }
    private void line(PoseStack g,String s,int x,int y,int max,int c,float size,int align){
        if(s.isEmpty()||max<=0)return;
        int w=font.width(s);
        float ratio=Math.min(size,max/(float)Math.max(1,w));
        int start=x-Math.round(w*ratio*align/2);
        if(ratio<.86f&&hit(start,y-2,max,13))tip=s;
        g.pushPose();g.translate(start,y+(size-ratio)*4,0);g.scale(ratio,ratio,1);
        font.draw(g,s,0,0,c);
        g.popPose();
    }
    void text(PoseStack g,String s,int x,int y,int w,int c){line(g,s,x,y,w,c,1,0);}
    void right(PoseStack g,String s,int x,int y,int w,int c){line(g,s,x,y,w,c,1,2);}
    void mid(PoseStack g,String s,int x,int y,int w,int c){line(g,s,x,y,w,c,1,1);}
    void heading(PoseStack g,String s,int x,int y,int w,int c){line(g,s,x,y,w,c,1.24f,0);}
    void button(PoseStack g,int x,int y,int w,String name,String help,boolean selected,Runnable press){
        boolean enabled=press!=null,hot=enabled&&hit(x,y,w,17);
        box(g,x,y,w,17,selected||hot?GOLD:enabled?EDGE:STONE,
            selected?COPPER:hot?0xff3e5558:INK);
        mid(g,name,x+w/2,y+5,w-6,!enabled?MUTE:hot||selected?GOLD:IVORY);
        area(x,y,w,17,help,press);
    }
    abstract void paint(PoseStack pose);
    @Override public void render(PoseStack g,int x,int y,float partial){
        mx=u(x);my=v(y);tip="";controls.clear();
        renderBackground(g);
        g.pushPose();g.translate(ox,oy,0);g.scale(scale,scale,1);
        rect(g,-3,-3,W+6,H+6,0xa5120f0c);
        box(g,0,0,W,H,0xff513524,0xffaa804b);
        box(g,2,2,W-4,H-4,0xfff3d69b,INK);
        box(g,5,5,W-10,H-10,EDGE,NAVY);
        for(int a:new int[]{6,W-7})for(int b:new int[]{6,H-7})gem(g,a,b,2,GOLD);
        paint(g);
        if(!tip.isEmpty()){
            var lines=font.split(new TextComponent(tip),226);
            int w=0;
            for(var row:lines)w=Math.max(w,font.width(row));
            int h=lines.size()*11+8;
            int ax=Mth.clamp(mx-w/2-5,8,W-w-18);
            int ay=my+13+h<=H-7?my+13:Math.max(9,my-h-5);
            box(g,ax,ay,w+10,h,EDGE,0xfa112127);
            for(int i=0;i<lines.size();i++)font.draw(g,lines.get(i),ax+5,ay+5+11*i,IVORY);
        }
        g.popPose();
    }
}
