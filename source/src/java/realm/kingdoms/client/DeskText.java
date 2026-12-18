package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.util.Mth;

/** Text cells in the older desks share the atlas' logical pixel coordinates. */
final class DeskText {
    private final Font font;
    private final int mx,my;
    private String enlarged="";
    DeskText(Font font,int mx,int my){this.font=font;this.mx=mx;this.my=my;}
    static String ui(String key,Object... args){return AtlasNames.tr("desk."+key,args);}

    void left(PoseStack g,String s,int x,int y,int w,int c){cell(g,s,x,y,w,c,0);}
    void mid(PoseStack g,String s,int x,int y,int w,int c){cell(g,s,x-w/2,y,w,c,.5f);}
    void right(PoseStack g,String s,int x,int y,int w,int c){cell(g,s,x-w,y,w,c,1);}
    void pair(PoseStack g,String first,String last,int x,int y,int width,int a,int b){
        int n=font.width(first),m=font.width(last);
        int split=Math.round((width-4f)*n/Math.max(1,n+m));
        left(g,first,x,y,split,a);right(g,last,x+width,y,width-split-4,b);
    }
    private void cell(PoseStack g,String s,int x,int y,int width,int color,float align){
        int actual=font.width(s);
        if(actual<=width){font.draw(g,s,x+(width-actual)*align,y,color);return;}
        if(FrontierBook.in(mx,my,x,y-2,width,13))enlarged=s;
        float ratio=width/(float)actual;
        g.pushPose();g.translate(x,y+4*(1-ratio),0);g.scale(ratio,ratio,1);
        font.draw(g,s,0,0,color);g.popPose();
    }
    void tooltip(PoseStack g,int width,int height,String detail){
        String value=detail;
        if(!enlarged.isBlank()&&!detail.contains(enlarged))value=enlarged+(detail.isBlank()?"":"\n"+detail);
        OakTheme.tooltip(g,font,mx,my,width,height,value);
    }
}
