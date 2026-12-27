package realm.kingdoms.client;

import net.minecraft.client.gui.GuiGraphics;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.Decree.Action.*;
import static realm.kingdoms.client.Compass.*;
import static realm.kingdoms.client.DeskText.ui;
import static realm.kingdoms.client.FrontierBook.FLAGS;
import static realm.kingdoms.client.FrontierBook.art;
import static realm.kingdoms.client.FrontierBook.in;
import static realm.kingdoms.client.OakTheme.*;

/** Lightweight non-blocking right-side parchment card opened when interacting with a noble in-world. */
final class NobleDrawer extends Screen {
    private static final int W=232,H=262;
    private record Hit(int x,int y,int w,int h,Runnable click){}
    private final List<Hit> hits=new ArrayList<>();
    private final int house,memberId;
    private int ox,oy,mx,my,confirm;
    private float scale;
    private Decree pending;
    private String pendingLabel="",tip="";

    NobleDrawer(int house,int memberId){
        super(Component.literal(ui("court.title")));
        this.house=house;
        this.memberId=memberId;
    }

    @Override protected void init(){
        scale=Math.min(2.35f,Math.min((width-24f)/(W*1.15f),(height-28f)/H));
        if(scale<1f)scale=Math.min((width-10f)/W,(height-10f)/H);
        ox=width-Math.round(W*scale)-10;
        oy=Math.round((height-H*scale)/2f);
        hits.clear();
    }

    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){
        if(confirm>0&&--confirm==0){pending=null;pendingLabel="";}
        if(Chronicle.current==null||minecraft.player==null||!minecraft.player.isAlive())onClose();
    }

    private boolean allowed(){return house==Crown.HOME&&Chronicle.owner;}

    private void drawWrapped(GuiGraphics g,String text,int x,int y,int w,int maxLines,int color){
        var lines=font.split(Component.literal(text),w);
        int shown=Math.min(maxLines,lines.size());
        for(int i=0;i<shown;i++)g.drawString(font,lines.get(i),x,y+i*10,color,false);
        if(lines.size()>maxLines&&in(mx,my,x,y,w,maxLines*10))tip=text;
    }

    private void drawBtn(GuiGraphics g,int x,int y,int w,int h,String label,Tone tone,boolean active,Runnable click){
        boolean enabled=click!=null,hot=enabled&&in(mx,my,x,y,w,h);
        int fg=bevelButton(g,x,y,w,h,tone,hot,active,enabled);
        var ink=new DeskText(font,mx,my);
        ink.mid(g,label,x+w/2,y+(h-8)/2,w-6,fg);
        if(enabled)hits.add(new Hit(x,y,w,h,click));
    }

    private void decreeBtn(GuiGraphics g,Expanse m,int x,int y,int w,String label,Tone tone,Decree req){
        String refusal=allowed()?Council.humanize(req.refusalNote(m,house)):ui("court.refuse");
        if(!refusal.isEmpty()){
            drawBtn(g,x,y,w,17,label,tone,false,null);
            if(in(mx,my,x,y,w,17))tip=label+" · "+refusal;
            return;
        }
        boolean second=req.equals(pending);
        String text=second?ui("court.confirm")+" · "+label:label;
        drawBtn(g,x,y,w,17,text,tone,second,()->{
            var cur=Chronicle.current;
            if(cur==null||!allowed()||!req.refusalNote(cur,house).isEmpty())return;
            if(second&&req.equals(pending)){
                Chronicle.issue(req);
                pending=null;pendingLabel="";confirm=0;
            }else{
                pending=req;pendingLabel=label;confirm=240;
            }
        });
    }

    private String speech(Expanse m,Peerage.Noble n,Expanse.Town fief){
        boolean zh=RoyalText.words("1","0").equals("1");
        if(fief!=null&&fief.writ!=null&&fief.writ.state==Writ.State.PETITION){
            int stock=m.stores(fief).grain,need=fief.provision();
            String reason=Council.humanize(fief.writ.reasonNote());
            return zh
                ? "「陛下，"+fief.name+"眼下存粮 "+stock+"（保底须留 "+need+"）。"+reason+"」"
                : "\""+fief.name+" holds "+stock+" grain (reserve "+need+"). "+reason+"\"";
        }
        var plea=fief==null?Petition.NONE:Petition.current(m,fief);
        if(fief!=null&&plea!=Petition.NONE){
            return zh
                ? "「陛下，"+fief.name+"眼下遇到难处："+Council.humanize(plea)+"，请您定夺！」"
                : "\""+fief.name+" needs your word: "+Council.humanize(plea)+"\"";
        }
        String motto=AtlasNames.tr("motto."+AtlasNames.banner(house));
        if(house==Crown.HOME){
            if(fief!=null)return zh
                ? "「"+motto+"」陛下亲临，"+fief.name+"一切安稳，随时听候差遣。"
                : "\""+motto+"\" All is steady in "+fief.name+", Your Majesty.";
            return zh
                ? "「"+motto+"」陛下，臣正在王廷待命，若有新建边镇，随时可为陛下镇守！"
                : "\""+motto+"\" Standing ready in court, Your Majesty. Assign me a town whenever you wish.";
        }
        return zh
            ? "「"+motto+"」远客大驾光临，愿两邦和睦安宁。"
            : "\""+motto+"\" Welcome to our halls, traveller.";
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        var m=Chronicle.current;
        if(m==null||house<0||house>=m.realms.length){onClose();return;}
        var peers=m.realms[house].peers;
        var n=peers.find(memberId);
        if(n==null){onClose();return;}
        var fief=m.fief(n.id);
        mx=(int)((mouseX-ox)/scale);
        my=(int)((mouseY-oy)/scale);
        hits.clear();tip="";
        var ink=new DeskText(font,mx,my);

        // Intentionally NO renderBackground(g): keep the live 3D Minecraft courtyard visible!
        g.pose().pushPose();
        g.pose().translate(ox,oy,0);
        g.pose().scale(scale,scale,1);

        window(g,W,H);

        // Header: Crest + Noble Name + Role + Close
        card(g,12,12,24,28,VELLUM_CARD,BORDER_DARK);
        art(g,FLAGS[AtlasNames.banner(house)],16,15,16,20,32,40);
        String role=n.id==peers.ruler?ui("court.king"):fief==null?ui(n.id==peers.line.regent?"court.acting":"court.candidate"):ui("court.estate",fief.name);
        ink.left(g,n.name(),41,14,152,crestInk(AtlasNames.banner(house)));
        ink.left(g,AtlasNames.nation(house)+" · "+role,41,27,152,INK_SOFT);
        drawBtn(g,W-28,13,16,16,"×",Tone.OAK,false,this::onClose);

        divider(g,12,44,W-24);

        // Speech / Urgent Decision Card
        boolean hearing=fief!=null&&fief.writ!=null&&fief.writ.state==Writ.State.PETITION;
        var plea=fief==null?Petition.NONE:Petition.current(m,fief);
        boolean urgent=hearing||plea!=Petition.NONE;

        int boxH=urgent?96:56;
        card(g,12,50,W-24,boxH,urgent?VELLUM_WARN:VELLUM_CARD,urgent?INK_CRIMSON:BORDER_WARM);
        if(urgent){
            String badge=hearing?RoyalText.words("急件待批","Urgent reply"):RoyalText.words("地方请愿","Petition");
            ink.left(g,"! "+badge,18,55,140,INK_CRIMSON);
            if(fief!=null)ink.right(g,fief.name,W-18,55,70,INK_SOFT);
            drawWrapped(g,speech(m,n,fief),18,68,W-36,4,INK);
            if(hearing&&allowed()){
                decreeBtn(g,m,18,122,96,ui("court.allow"),Tone.EMERALD,Decree.request(m,fief,ALLOW,0,0));
                decreeBtn(g,m,118,122,96,ui("court.insist"),Tone.CRIMSON,Decree.request(m,fief,INSIST,0,0));
            }else if(plea!=Petition.NONE&&allowed()){
                String offer=Council.humanize(plea.remedyNote(fief));
                decreeBtn(g,m,18,122,112,ui("court.fields",offer),Tone.EMERALD,Decree.request(m,fief,GRANT,plea.ordinal(),0));
                decreeBtn(g,m,134,122,80,ui("court.deny"),Tone.CRIMSON,Decree.request(m,fief,DENY,plea.ordinal(),0));
            }else{
                ink.left(g,ui("court.refuse"),18,125,W-36,INK_MUTE);
            }
        }else{
            drawWrapped(g,speech(m,n,fief),18,56,W-36,4,INK);
        }

        int y=50+boxH+6;

        // Attitude & Personality Card
        card(g,12,y,W-24,62,VELLUM_CARD,BORDER_WARM);
        ink.left(g,personalityLine(n),18,y+6,W-36,INK_GOLD);
        if(n.id!=peers.ruler){
            ink.left(g,RoyalText.words("忠诚","Loyalty"),18,y+20,34,INK_SOFT);
            pixelBar(g,52,y+20,124,8,n.loyalty,100,10,BAR_GOLD,BAR_GOLD_HI);
            ink.right(g,""+n.loyalty,W-18,y+20,28,INK);

            ink.left(g,RoyalText.words("信任","Trust"),18,y+33,34,INK_SOFT);
            pixelBar(g,52,y+33,124,8,n.trust,100,10,BAR_GREEN,BAR_GREEN_HI);
            ink.right(g,""+n.trust,W-18,y+33,28,INK);

            ink.left(g,RoyalText.words("畏惧","Fear"),18,y+46,34,INK_SOFT);
            pixelBar(g,52,y+46,124,8,n.fear,100,10,BAR_RED,BAR_RED_HI);
            ink.right(g,""+n.fear,W-18,y+46,28,INK);
        }else{
            ink.left(g,ui("court.powers"),18,y+24,W-36,INK_EMERALD);
            ink.left(g,ui("court.duties"),18,y+40,W-36,INK_SOFT);
        }
        y+=68;

        // Granary bar when governing a town (if room)
        if(!urgent&&fief!=null){
            card(g,12,y,W-24,34,VELLUM_TIP,BORDER_WARM);
            int stock=m.stores(fief).grain,res=fief.provision();
            ink.pair(g,fief.name+" · "+RoyalText.words("存粮","Grain")+" "+stock,
                RoyalText.words("保底 ","Min ")+res+" · "+RoyalText.words("民心 ","Morale ")+fief.order,
                18,y+6,W-36,INK,INK_SOFT);
            pixelBar(g,18,y+20,W-36,8,stock,Math.max(res,Math.max(1,stock)),10,
                stock>=res?BAR_GREEN:BAR_RED,stock>=res?BAR_GREEN_HI:BAR_RED_HI);
        }

        // Bottom Action Buttons
        int btnY=H-42;
        if(fief!=null){
            boolean tracked=target==128+fief.id;
            drawBtn(g,12,btnY,100,17,
                tracked?RoyalText.words("✓ 取消导航","✓ Untrack"):RoyalText.words("导航去领地","Track town"),
                tracked?Tone.EMERALD:Tone.SKY,tracked,()->{
                    target=target==128+fief.id?-1:128+fief.id;turn();
                });
            drawBtn(g,116,btnY,104,17,RoyalText.words("展开完整内政","Full Council"),Tone.COPPER,false,()->{
                Council.openFull(house,fief.id,n.id,urgent?3:0);
            });
        }else if(allowed()){
            drawBtn(g,12,btnY,100,17,RoyalText.words("去分封领地","Grant fief"),Tone.EMERALD,false,()->{
                Council.openFull(house,0,n.id,1);
            });
            drawBtn(g,116,btnY,104,17,RoyalText.words("展开完整内政","Full Council"),Tone.COPPER,false,()->{
                Council.openFull(house,0,n.id,0);
            });
        }else{
            drawBtn(g,12,btnY,W-24,17,RoyalText.words("查看完整王廷","Open full court"),Tone.OAK,false,()->{
                Council.openFull(house,0,n.id,0);
            });
        }

        // Footer hint or confirmation prompt
        String foot=pending!=null
            ? RoyalText.words("再点一次确认：","Click again: ")+pendingLabel+" ("+((confirm+19)/20)+"s)"
            : (fief!=null&&allowed()
                ? RoyalText.words("提示：按住 Shift 拿小麦右键领主可直接送粮","Tip: Shift + Wheat right-click to deliver grain")
                : RoyalText.words("Esc 关闭浮窗 · 不遮挡视野","Esc to close"));
        ink.mid(g,foot,W/2,H-20,W-24,pending!=null?INK_CRIMSON:INK_MUTE);

        OakTheme.tooltip(g,font,mx,my,W,H,tip);
        g.pose().popPose();
    }

    @Override public boolean mouseClicked(double x,double y,int button){
        if(button>1&&key!=null&&key.matchesMouse(button)){onClose();return true;}
        if(button!=0)return false;
        int a=(int)((x-ox)/scale),b=(int)((y-oy)/scale);
        for(var h:hits)if(in(a,b,h.x,h.y,h.w,h.h)){turn();h.click.run();return true;}
        // Clicking outside the floating card closes it cleanly like an RPG dialogue drawer
        if(!in(a,b,0,0,W,H)){onClose();return true;}
        return super.mouseClicked(x,y,button);
    }

    @Override public boolean keyPressed(int code,int scan,int mods){
        if(key!=null&&key.matches(code,scan)){onClose();return true;}
        if(code==GLFW.GLFW_KEY_ESCAPE){onClose();return true;}
        if((code==GLFW.GLFW_KEY_ENTER||code==GLFW.GLFW_KEY_KP_ENTER)&&pending!=null&&allowed()){
            var cur=Chronicle.current;
            if(cur!=null&&pending.refusalNote(cur,house).isEmpty())Chronicle.issue(pending);
            pending=null;pendingLabel="";confirm=0;turn();return true;
        }
        return super.keyPressed(code,scan,mods);
    }
}
