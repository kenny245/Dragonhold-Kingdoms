package realm.kingdoms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import realm.kingdoms.*;
import static realm.kingdoms.client.Compass.*;

/** A local, read-only atlas. Users can set a bearing but cannot teleport or edit server data. */
public final class Almanac extends Screen {
    private static final int W=456,H=240,SIZE=218,ORIGIN=11,CENTER=120;
    private static final int INK=0xff172229,NAVY=0xff1e3038,EDGE=0xffa37a45,FAINT=0xffb5b5a0,EMBER=0xffffca73;
    private static final ResourceLocation[] ARMS=new ResourceLocation[11];
    private static final ResourceLocation MAP=art("northwind"),BLANK=art("vellum");
    static {for(int i=0;i<11;i++)ARMS[i]=art("seal_"+i);}
    private final Gazette issue;
    private final List<Site> crowns,entries=new ArrayList<>();
    private int current;
    private Site hover;
    private float ratio;
    private int padX,padY;
    @SuppressWarnings("removal")
    private static ResourceLocation art(String k){return new ResourceLocation(Kingdoms.ID,"textures/gui/"+k+".png");}
    public Almanac(Gazette map){
        super(new TextComponent("龙冠诸国 · 诸国图志"));
        issue=map;
        crowns=issue.chart().stream().filter(s->s.type()==0).toList();
        var rep=Reputation.currentBook;
        choose(last<0?(rep!=null&&rep.current()>=0?rep.current():crowns.get(0).house()):last);
    }
    private void choose(int kingdom){
        current=kingdom;last=kingdom;
        entries.clear();
        for(Site s:issue.chart())if(s.house()==kingdom)entries.add(s);
        if(entries.isEmpty()&&kingdom!=crowns.get(0).house())choose(crowns.get(0).house());
    }
    private void next(int step){
        turn();int pos=0;
        for(int i=0;i<crowns.size();i++)if(crowns.get(i).house()==current)pos=i;
        choose(crowns.get(Math.floorMod(pos+step,crowns.size())).house());
    }
    @Override protected void init(){
        ratio=Math.min(2.65f,Math.min((width-8)/(float)W,(height-8)/(float)H));
        if(ratio>1.94f&&ratio<2.10f)ratio=Math.min(2,ratio);
        padX=Math.round((width-W*ratio)*.5f);padY=Math.round((height-H*ratio)*.5f);
    }
    @Override public boolean isPauseScreen(){return false;}
    private static void image(PoseStack g,ResourceLocation tex,int x,int y,int w,int h,int uw,int uh){
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0,tex);
        blit(g,x,y,w,h,0,0,uw,uh,uw,uh);
        RenderSystem.disableBlend();
    }
    private static void rect(PoseStack g,int x,int y,int w,int h,int c){fill(g,x,y,x+w,y+h,c);}
    private static void border(PoseStack g,int x,int y,int w,int h,int c,int bg){
        rect(g,x,y,w,h,c);rect(g,x+1,y+1,w-2,h-2,bg);
    }
    private static void gem(PoseStack g,int x,int y,int r,int c){
        for(int j=-r;j<=r;j++)rect(g,x-r+Math.abs(j),y+j,2*r-2*Math.abs(j)+1,1,c);
    }
    private void text(PoseStack g,String s,int x,int y,int c){font.draw(g,s,x,y,c);}
    private void mid(PoseStack g,String s,int x,int y,int c){text(g,s,x-font.width(s)/2,y,c);}
    private void right(PoseStack g,String s,int x,int y,int c){text(g,s,x-font.width(s),y,c);}
    private void rule(PoseStack g,int y){
        rect(g,241,y,202,1,0xff765938);gem(g,342,y,2,EDGE);
    }
    private void heading(PoseStack g,String s,int x,int y,float factor,int col){
        g.pushPose();g.translate(x,y,0);g.scale(factor,factor,1);
        text(g,s,0,0,col);g.popPose();
    }
    private int point(double x){return Math.round((float)(CENTER+x*SIZE/(issue.wide()?23600:5120)));}
    private static int row(int type){return 119+type*20;}
    private static boolean hit(int mx,int my,int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    private Site near(int mx,int my){
        if(!hit(mx,my,ORIGIN,ORIGIN,SIZE,SIZE))return null;
        Site result=null;
        double best=Double.MAX_VALUE;
        for(Site s:issue.chart()){
            double d2=Math.hypot(point(s.x())-mx,point(s.z())-my);
            if(d2<best&&d2<=(s.type()==0?10:5)){
                result=s;best=d2;
            }
        }
        return result;
    }
    private void pin(PoseStack g,Site a){
        int x=point(a.x()),y=point(a.z());
        boolean focus=hover==a||a.key()==target;
        if(a.type()==0){
            int w=focus||current==a.house()?16:13,h=w+3;
            if(current==a.house()||focus){
                gem(g,x,y,11,0xaa322218);gem(g,x,y,10,0xffffe09d);
            }
            image(g,ARMS[a.house()],x-w/2,y-h/2,w,h,32,40);
        }else{
            int k=focus||current==a.house()?3:2;
            int tone=0xff000000|Crown.of(a.house()).rgb();
            if(a.type()==1){
                gem(g,x,y,k+1,focus?IVORY:INK);gem(g,x,y,k,tone);
                if(issue.known(a))gem(g,x,y,1,IVORY);
            }else{
                border(g,x-k,y-k,k*2+1,k*2+1,focus?IVORY:INK,tone);
                if(issue.known(a))rect(g,x,y,1,1,IVORY);
            }
        }
    }
    private void map(PoseStack g,int mx,int my){
        border(g,9,9,222,222,EDGE,0xff473321);
        image(g,issue.north()?MAP:BLANK,ORIGIN,ORIGIN,SIZE,SIZE,1024,1024);
        for(Site s:issue.chart())if(s.type()!=0)pin(g,s);
        for(Site s:crowns)if(s.house()!=current)pin(g,s);
        for(Site s:crowns)if(s.house()==current)pin(g,s);
        if(target>=0&&issue.find(target)!=null){
            Site s=issue.find(target);int x=point(s.x()),y=point(s.z());
            rect(g,x-4,y+9,9,2,INK);rect(g,x-3,y+9,7,1,GOLD);
        }
        if(minecraft.player!=null&&minecraft.level!=null&&minecraft.level.dimension()==Level.OVERWORLD){
            var p=minecraft.player;
            int x=Mth.clamp(point(p.getX()),17,223),y=Mth.clamp(point(p.getZ()),17,223);
            double dir=Math.toRadians(p.getYRot());
            int dx=Math.round((float)(-5*Math.sin(dir))),dy=Math.round((float)(5*Math.cos(dir)));
            gem(g,x+dx,y+dy,2,INK);gem(g,x+dx,y+dy,1,IVORY);
            gem(g,x,y,3,INK);gem(g,x,y,2,IVORY);gem(g,x,y,1,0xffaf4428);
        }
        mid(g,"北",CENTER,16,0xff563719);
        if(hover!=null){
            String which=hover.label()+" · "+hover.kind();
            int len=font.width(which)+12;
            int x=Mth.clamp(mx-len/2,12,228-len),y=my<=34?my+12:my-22;
            border(g,x,y,len,15,EDGE,INK);mid(g,which,x+len/2,y+4,IVORY);
        }else{
            String help="点选旗徽  ·  菱形村庄  ·  方形前哨";
            int len=font.width(help)+12;
            border(g,CENTER-len/2,209,len,15,0xffa58255,0xffead5a4);
            mid(g,help,CENTER,213,0xff523623);
        }
    }
    private void panel(PoseStack g,int mx,int my){
        Crown c=Crown.of(current);
        int accent=c.contrast()|0xff000000;
        heading(g,"龙冠诸国",242,14,1.34f,GOLD);
        border(g,296,11,56,15,EDGE,hit(mx,my,296,11,56,15)?0xff845430:0xff392d21);
        mid(g,"拓境  Tab",324,15,issue.restriction().isEmpty()?GOLD:FAINT);
        border(g,360,11,58,15,EDGE,hit(mx,my,360,11,58,15)?0xff845430:0xff392d21);
        mid(g,"声望  R",389,15,GOLD);
        mid(g,"×",436,15,hit(mx,my,427,10,18,17)?IVORY:GOLD);
        rule(g,30);
        image(g,ARMS[current],240,37,30,37,32,40);
        heading(g,c.name(),275,39,1.28f,accent);
        text(g,c.regiment()+"  ·  "+c.badge()+"旗",276,57,IVORY);
        for(int i=0;i<2;i++){
            int x=409+18*i;
            border(g,x,37,16,16,EDGE,hit(mx,my,x,37,16,16)?0xff735031:INK);
            mid(g,i==0?"<":">",x+8,41,GOLD);
        }
        String story=current==0?"王国原点是橙旗王廷的会面处。原有建筑随世界保留。":c.lore();
        int mid=story.length()/2,cut=mid;
        for(int i=0;i<story.length()-1;i++){
            if("，。；".indexOf(story.charAt(i))>=0&&Math.abs(i-mid)<=5)cut=i+1;
        }
        text(g,story.substring(0,cut),242,78,0xffe4d9bd);
        text(g,story.substring(cut),242,89,0xffe4d9bd);
        StringBuilder hostiles=new StringBuilder();
        for(int j:c.enemies()){
            if(!hostiles.isEmpty())hostiles.append(" · ");
            hostiles.append(Crown.of(j).badge());
        }
        text(g,"敌旗    "+(current==Crown.WOLVES?"诸国与两处独立领":hostiles),242,102,0xffe79978);
        rule(g,114);
        boolean mainland=minecraft.level!=null&&minecraft.level.dimension()==Level.OVERWORLD;
        for(Site s:entries){
            int y=row(s.type());boolean focus=hit(mx,my,241,y,202,18)||s==hover;
            boolean chosen=target==s.key();
            border(g,241,y,202,18,chosen?GOLD:focus?EDGE:0xff475653,chosen?0xff754924:focus?0xff415455:0xff283e43);
            gem(g,248,y+8,2,issue.known(s)?GOLD:0xff7b8e88);
            text(g,s.label(),254,y+5,IVORY);
            var point=s.waypoint();
            String tip=chosen?"取消指引":focus?"设为目的地":mainland?direction(s)+"  "+distance(s)+" 格":"主世界";
            String coords=point.getX()+"  "+point.getZ();
            if(font.width(coords)+font.width(tip)<=134)text(g,coords,300,y+5,0xffb9c7bb);
            else if(!focus)text(g,coords,300,y+5,0xffb9c7bb);
            if(!focus&&font.width(coords)+font.width(tip)>134)tip=direction(s)+" "+distance(s);
            right(g,tip,439,y+5,chosen||focus?GOLD:IVORY);
        }
        if(entries.size()==1){
            mid(g,"「"+c.motto()+"」",342,147,GOLD);
            mid(g,current==0?"王国原点   ·   不自动修筑王城":"独立领地",342,164,FAINT);
        }
        rule(g,182);
        text(g,"边地见闻  ·  已至 "+Long.bitCount(issue.known())+"/"+issue.chart().size(),242,189,GOLD);
        right(g,issue.battles()+" 次交锋",441,189,FAINT);
        String note=issue.battles()==0?"边境未传来交战消息。":issue.headline();
        text(g,font.plainSubstrByWidth(note,200),242,201,IVORY);
        if(target>=0&&issue.find(target)!=null){
            boolean hot=hit(mx,my,240,215,203,14);
            text(g,"指引    "+issue.find(target).label(),242,218,GOLD);
            right(g,"清除  ×",441,218,hot?IVORY:GOLD);
        }else{
            text(g,"点击地名指路",242,218,FAINT);
            right(g,"滚轮翻页  ·  "+key.getTranslatedKeyMessage().getString()+" 收起",441,218,FAINT);
        }
    }
    @Override public void render(PoseStack g,int x,int y,float partial){
        int mx=(int)((x-padX)/ratio),my=(int)((y-padY)/ratio);
        hover=near(mx,my);
        renderBackground(g);
        g.pushPose();g.translate(padX,padY,0);g.scale(ratio,ratio,1);
        rect(g,-3,-3,W+6,H+6,0xa5120f0c);
        border(g,0,0,W,H,0xff4f3520,0xffae854a);
        border(g,2,2,W-4,H-4,0xfff8d99a,INK);
        border(g,5,5,W-10,H-10,EDGE,NAVY);
        for(int i:new int[]{6,W-7})for(int j:new int[]{6,H-7})gem(g,i,j,2,GOLD);
        map(g,mx,my);panel(g,mx,my);
        g.popPose();
    }
    private void frontier(){
        if(Chronicle.current==null){
            var latest=Gazette.client;
            if(latest!=null&&latest.canJoin()){
                turn();
                minecraft.setScreen(new net.minecraft.client.gui.screens.ConfirmScreen(yes->{
                    if(yes){latest.confirm();minecraft.setScreen(null);}
                    else minecraft.setScreen(this);
                },new TextComponent("在此世界开启拓境？"),
                new TextComponent("请先备份整个世界。七国会自动开拓，橙旗另行签令。边镇和道路只使用接入后新生成的地块，旧区域不补建。若图内已全部探索，将没有合适地点。已落地的工程会随世界保存，回退须恢复备份。"),
                new TextComponent("确认开启拓境"),new TextComponent("暂不接入")));
                return;
            }
            String reason=issue.restriction();
            minecraft.setScreen(new net.minecraft.client.gui.screens.AlertScreen(()->minecraft.setScreen(this),
                new TextComponent(reason.isEmpty()?"拓境志正在送达":"拓境未启用"),
                new TextComponent(reason.isEmpty()?"请在主世界稍候。":reason)));
            return;
        }
        FrontierBook.realm=current>7?0:current;FrontierBook.place=0;
        turn();minecraft.setScreen(new FrontierBook());
    }
    private void court(){turn();minecraft.setScreen(new Standing(this,current));}
    private void toggle(Site s){turn();target=target==s.key()?-1:s.key();}
    @Override public boolean mouseClicked(double x,double y,int button){
        int mx=(int)((x-padX)/ratio),my=(int)((y-padY)/ratio);
        if(hit(mx,my,360,11,58,15)){court();return true;}
        if(hit(mx,my,296,11,56,15)){frontier();return true;}
        var h=near(mx,my);
        if(h!=null){
            choose(h.house());
            if(button==1)toggle(h);else turn();
            return true;
        }
        if(hit(mx,my,427,10,18,17)){onClose();return true;}
        if(hit(mx,my,409,37,16,16)){next(-1);return true;}
        if(hit(mx,my,427,37,16,16)){next(1);return true;}
        if(target>=0&&hit(mx,my,240,215,203,14)){turn();target=-1;return true;}
        for(var s:entries)if(hit(mx,my,241,row(s.type()),202,18)){toggle(s);return true;}
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double mx,double my,double d){if(d!=0)next(d>0?-1:1);return true;}
    @Override public boolean keyPressed(int code,int scan,int modifiers){
        if(code==GLFW.GLFW_KEY_R){court();return true;}
        if(code==GLFW.GLFW_KEY_TAB){frontier();return true;}
        if(key.matches(code,scan)){onClose();return true;}
        if(code==GLFW.GLFW_KEY_LEFT||code==GLFW.GLFW_KEY_RIGHT){next(code==GLFW.GLFW_KEY_LEFT?-1:1);return true;}
        if(code>=GLFW.GLFW_KEY_1&&code<=GLFW.GLFW_KEY_3){
            int i=code-GLFW.GLFW_KEY_1;
            if(i<entries.size())toggle(entries.get(i));return true;
        }
        return super.keyPressed(code,scan,modifiers);
    }
}
