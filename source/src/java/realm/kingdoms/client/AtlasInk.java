package realm.kingdoms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import static realm.kingdoms.client.AtlasView.*;

/** Batch the route layer. Long journeys are clipped before dashing, even if
 * the player is millions of blocks beyond the edge of the chart. */
final class AtlasInk implements AutoCloseable {
    enum Line {
        PAVED(0xff305647,2.4,0,0),SUGGESTED(0xff914826,1.8,6,3),
        UNKNOWN(0xff695747,1.5,1.5,3),WATER(0xff155f85,2,3,2),
        WALK(0xff093d45,3.3,0,0),THREAD(0xffffdc76,1.5,0,0);
        final int color;
        final double width,dash,gap;
        Line(int color,double width,double dash,double gap){
            this.color=color;this.width=width;this.dash=dash;this.gap=gap;
        }
    }
    private final AtlasView view;
    private final BufferBuilder buffer=Tesselator.getInstance().getBuilder();
    private final Matrix4f matrix;
    AtlasInk(PoseStack pose,AtlasView view){
        this.view=view;
        matrix=pose.last().pose();
        RenderSystem.enableBlend();
        RenderSystem.disableTexture();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
    }
    private void vertex(double x,double y,int c){
        buffer.vertex(matrix,(float)x,(float)y,0).color(c>>16&255,c>>8&255,c&255,255).endVertex();
    }
    void between(BlockPos a,BlockPos b,Line pen){
        between(a.getX(),a.getZ(),b.getX(),b.getZ(),pen);
    }
    void between(int x0,int z0,int x1,int z1,Line pen){
        double x=view.px(x0),y=view.py(z0),dx=view.px(x1)-x,dy=view.py(z1)-y;
        double length=Math.hypot(dx,dy);
        if(length<.5)return;
        dx/=length;dy/=length;
        double a=0,b=length;
        if(dx!=0){
            a=Math.max(a,((dx>0?LEFT-3:END+3)-x)/dx);
            b=Math.min(b,((dx>0?END+3:LEFT-3)-x)/dx);
        }else if(x<LEFT-3||x>END+3)return;
        if(dy!=0){
            a=Math.max(a,((dy>0?TOP-3:END+3)-y)/dy);
            b=Math.min(b,((dy>0?END+3:TOP-3)-y)/dy);
        }else if(y<TOP-3||y>END+3)return;
        double rx=-dy*pen.width*.5,ry=dx*pen.width*.5;
        double dash=pen.dash==0?length:pen.dash;
        for(double i=a;i<b;i+=dash+pen.gap){
            double end=Math.min(b,i+dash);
            double ax=x+dx*i,ay=y+dy*i,bx=x+dx*end,by=y+dy*end;
            vertex(ax+rx,ay+ry,pen.color);vertex(bx+rx,by+ry,pen.color);
            vertex(bx-rx,by-ry,pen.color);vertex(ax-rx,ay-ry,pen.color);
        }
    }
    @Override public void close(){
        Tesselator.getInstance().end();
        RenderSystem.enableTexture();
        RenderSystem.disableBlend();
    }
}
