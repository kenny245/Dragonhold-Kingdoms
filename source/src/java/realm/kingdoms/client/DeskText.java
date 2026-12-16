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
        if(value.isBlank())return;
        var text=new TextComponent(value);
        var lines=font.split(text,276);
        if(lines.size()*11+24>height)lines=font.split(text,width-32);
        int w=12;
        for(var row:lines)w=Math.max(w,font.width(row)+12);
        int h=lines.size()*11+7;
        float scale=Math.min(1f,(height-16f)/h);
        int visible=Math.round(h*scale);
        int x=Mth.clamp(mx-w/2,8,width-w-8);
        int y=my>=visible+12?my-visible-4:Math.min(height-visible-8,my+13);
        g.pushPose();g.translate(x,y,0);g.scale(scale,scale,1);
        FrontierBook.box(g,0,0,w,h,FrontierBook.EDGE,FrontierBook.INK);
        for(int i=0;i<lines.size();i++)font.draw(g,lines.get(i),6,4+i*11,Compass.IVORY);
        g.popPose();
    }
}
