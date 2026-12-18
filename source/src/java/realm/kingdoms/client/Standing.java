package realm.kingdoms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.client.Compass.*;
import static realm.kingdoms.client.DeskText.ui;

/** A personal, live ledger. Never pauses the courier clock and never grants a client-side pardon. */
public final class Standing extends Screen {
    private static final int W=474,H=264,INK=0xff142126,SLATE=0xff20353b,LINE=0xffa78453,
        SUB=0xffb4c7bd,RED=0xffff9979,TEAL=0xff9cdeba,WHITE=0xfff4ead9;
    private static final ResourceLocation[] SEALS=new ResourceLocation[11];
    static {
        for(int i=0;i<11;i++)SEALS[i]=ResourceLocation.tryParse("dragonkingdoms:textures/gui/seal_"+i+".png");
    }
    private final Screen from;
    private int flag,cursor,ox,oy,confirm,explain;
    private float scale;
    private long pendingStamp;
    private boolean past,help,coin;
    private int pendingDebt;
    public Standing(Screen back,int h){
        super(new TextComponent(ui("law.title")));
        from=back;flag=Crown.safe(h);
        var rep=Reputation.currentBook;
        if(rep!=null&&rep.current()>=0&&last<0)flag=rep.current();
    }
    @Override protected void init(){
        scale=Math.min(2.65f,Math.min((width-8f)/W,(height-8f)/H));
        ox=Math.round((width-W*scale)/2);oy=Math.round((height-H*scale)/2);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){if(confirm>0)confirm--;if(explain>0)explain--;}
    private boolean hit(int x,int y,int a,int b,int w,int h){return x>=a&&x<a+w&&y>=b&&y<b+h;}
    private void fillBox(PoseStack g,int x,int y,int w,int h,int c){fill(g,x,y,x+w,y+h,c);}
    private void frame(PoseStack g,int x,int y,int w,int h,int outer,int c){
        fillBox(g,x,y,w,h,outer);fillBox(g,x+1,y+1,w-2,h-2,c);
    }
    private void seal(PoseStack g,int index,int x,int y,int w,int h){
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0,SEALS[index]);blit(g,x,y,w,h,0,0,32,40,32,40);RenderSystem.disableBlend();
    }
    private static int color(Reputation.Row r){return r.revolt()||r.debt()>0||r.score()<0?RED:r.score()>=10||"君主".equals(r.rank())?TEAL:IVORY;}
    // These are closed status labels from the original ledger. Keep deeds, names and case history verbatim.
    private static String status(String label){
        return RoyalText.words(label,switch(label){
            case "叛乱"->"Revolt";case "通缉"->"Wanted";case "驱逐"->"Exiled";case "拒市"->"Refused";
            case "警戒"->"Alert";case "英雄"->"Hero";case "恩人"->"Patron";case "友善"->"Friend";
            case "戒备"->"Wary";case "旅客"->"Visitor";case "君主"->"Monarch";case "待报"->"Pending";case "敌对"->"Hostile";
            case "濒临叛乱"->"Near revolt";case "禁卫抗命"->"Guards defiant";case "拒绝出征"->"Teams halted";
            case "居民出走"->"Emigration";case "民心不安"->"Unrest";case "万众一心"->"United";case "安定"->"Stable";
            case "没有已确认的过错"->"No confirmed charge";
            case "尚无救护记录"->"No aid recorded";
            case "绯狼团主动劫掠，正当自卫不会获罪。"->"Self-defence against the Wolves carries no penalty.";
            case "绯狼团不接受赈济，也不参与诸国通缉。"->"The Wolves accept no relief and honour no warrants.";
            default->label;
        });
    }
    private static String notice(Reputation.Entry p){
        String en=switch(p.notice()){
            case REBELS->"Rebel stronghold · Keep away";
            case WARRANT->"Warrant served · Pursuit on sight";
            case EXILE->"Exiled · Return in "+p.seconds()+" s · Trade in "+p.tradeSeconds()+" s";
            case REFUSAL->"Return allowed · Trade in "+p.seconds()+" s";
            case WATCH->"Under watch · Higher prices";
            case DISCOUNT->"Open · Discount";
            case OPEN->"Open · Normal trade";
            case MESSENGER->"Warrant due in about "+p.seconds()+" s";
            case ALARM->"Town alarm · Trade suspended for "+p.seconds()+" s";
            case IDENTIFIED->"Identified · Alert for "+p.seconds()+" s";
            case INVESTIGATION->"Investigating · Unidentified";
        };
        return RoyalText.words(p.detail(),en+(p.letter()?" · Warrant en route":"")+(p.sealed()?" · Lockdown":""));
    }
    private static String reason(Reputation.Row r,boolean copper){
        if(copper?r.coins():r.pay())return I18n.get("dragonkingdoms.relief.hint");
        if(r.coinStatus()==TradeStatus.UNAVAILABLE)return switch(r.recovery().kind()){
            case HELP,INACTIVE,CALM,THRIVING->I18n.get("dragonkingdoms.relief.advice.clear");
            default->r.recovery().message().getString();
        };
        return copper?r.coinStatus().message().getString():I18n.get("dragonkingdoms.relief.need_gems",Justice.COST);
    }
    @Override public void render(PoseStack g,int mouseX,int mouseY,float partial){
        int x=(int)((mouseX-ox)/scale),y=(int)((mouseY-oy)/scale);
        renderBackground(g);
        var rep=Reputation.currentBook;
        if(rep==null){drawCenteredString(g,font,ui("law.pending"),width/2,height/2,GOLD);return;}
        var r=rep.rows().get(flag);
        if(!(coin?r.coins():r.pay())||pendingStamp!=r.stamp()||pendingDebt!=r.debt())confirm=0;
        cursor=Math.min(cursor,Math.max(0,count(r)-1));
        int page=cursor/4,pages=pages(r);
        g.pushPose();g.translate(ox,oy,0);g.scale(scale,scale,1);
        var ink=new DeskText(font,x,y);
        String detail="";
        frame(g,0,0,W,H,LINE,INK);frame(g,3,3,W-6,H-6,GOLD,SLATE);
        frame(g,7,7,136,H-14,LINE,INK);
        ink.mid(g,ui("law.side"),75,15,120,GOLD);
        for(int i=0;i<11;i++){
            int top=31+i*19;var row=rep.rows().get(i);
            boolean on=flag==i,hot=hit(x,y,10,top,130,18);
            fillBox(g,10,top,130,18,on?0xff694426:hot?0xff32494e:INK);
            if(rep.current()==i)fillBox(g,10,top,2,18,GOLD);
            seal(g,i,15,top+1,13,16);
            String name=AtlasNames.realm(i);
            ink.left(g,font.width(name)>65?AtlasNames.badge(i):name,32,top+5,60,on?GOLD:WHITE);
            ink.right(g,status(row.rank()),135,top+5,40,color(row));
            if(hot)detail=name+" · "+status(row.rank());
        }
        ink.mid(g,ui("law.pick"),75,244,124,SUB);
        seal(g,flag,155,13,28,35);
        ink.left(g,AtlasNames.realm(flag)+" · "+status(r.rank()),190,16,139,Crown.of(flag).contrast()|0xff000000);
        ink.left(g,flag==Crown.WOLVES?ui("law.hostile"):ui("law.score",(r.score()>0?"+":"")+r.score(),r.debt(),r.deaths()),190,33,270,color(r));
        frame(g,334,12,56,17,LINE,hit(x,y,334,12,56,17)||help?0xff754924:INK);
        ink.mid(g,ui(help?"law.hide":"law.help"),362,17,50,IVORY);
        frame(g,396,12,65,17,LINE,hit(x,y,396,12,65,17)?0xff754924:INK);
        ink.mid(g,ui("law.back"),428,17,59,IVORY);
        int accent=r.debt()>0||r.revolt()?RED:GOLD;
        fillBox(g,153,52,309,1,LINE);
        String recent=r.timers().testimony()<0?status(r.recent()):ui("law.testimony",r.timers().testimony());
        ink.left(g,ui("law.case",recent),155,61,304,accent);
        if(flag==0){
            String rule=status(Justice.rule(r.loyalty(),r.revolt()));
            ink.left(g,ui("law.morale",r.loyalty(),rule),155,77,191,r.loyalty()<55?RED:TEAL);
            fillBox(g,352,79,105,6,INK);fillBox(g,353,80,103*r.loyalty()/100,4,r.loyalty()<55?RED:TEAL);
            for(int v:new int[]{12,22,Mandate.MINIMUM,42,55,85})fillBox(g,353+103*v/100,78,1,8,LINE);
        }else ink.left(g,ui("law.deeds",status(r.thanks())),155,77,304,TEAL);
        ink.left(g,ui("law.notices"),155,97,47,past?SUB:GOLD);
        ink.left(g,ui("law.personal"),209,97,48,past?GOLD:SUB);
        ink.left(g,ui("law.tabs"),261,97,60,SUB);
        fillBox(g,past?208:154,107,37,1,GOLD);
        if(pages>1){
            ink.left(g,ui(past?"law.turn":"law.short"),325,97,64,SUB);
            ink.right(g,"<  "+(page+1)+" / "+pages+"  >",459,97,64,WHITE);
        }else ink.right(g,ui(past?"law.newest":"law.track"),459,97,134,SUB);
        if(hit(x,y,152,91,310,18))detail=ui("law.page");
        for(int i=0;i<4&&page*4+i<count(r);i++){
            int k=page*4+i,yy=111+i*16;
            if(past){
                var line=r.history().get(r.history().size()-1-k);
                fillBox(g,152,yy,310,15,k%2==0?0xff17292f:0xff1b3036);
                ink.left(g,line,158,yy+3,297,line.contains("立案")||line.contains("通缉")?RED:IVORY);
                continue;
            }
            var point=r.towns().get(k);boolean here=rep.seat()==point.key(),hot=hit(x,y,152,yy,310,15);
            var site=Gazette.client==null?null:Gazette.client.find(point.key());
            String name=site==null?point.site():AtlasNames.place(site),state=notice(point);
            fillBox(g,152,yy,310,15,hot?0xff3a5054:here?0xff634729:i%2==0?0xff17292f:0xff1b3036);
            if(cursor==k)fillBox(g,152,yy,2,15,GOLD);
            ink.left(g,(target==point.key()?"→ ":here?"◆ ":"")+name,156,yy+3,84,here?GOLD:WHITE);
            ink.left(g,state,244,yy+3,215,point.grade()>=Justice.REFUSE?RED:
                point.grade()==Justice.OBSERVE||point.notice()==Reputation.Notice.MESSENGER?GOLD:TEAL);
            if(hot)detail=name+" · "+state+"\n"+ui("law.track");
        }
        if(count(r)==0)ink.mid(g,ui(past?"law.empty":flag==Crown.WOLVES?"law.wolves":"law.none"),307,136,298,SUB);
        fillBox(g,153,181,309,1,LINE);
        ink.left(g,r.recovery().message().getString(),155,190,304,r.debt()>0||r.revolt()?GOLD:WHITE);
        boolean urgent=flag==0&&r.loyalty()<=12&&!r.revolt();
        String deeds=urgent&&r.timers().riot()>=0?I18n.get("dragonkingdoms.relief.advice.riot",r.timers().riot()):
            flag==0?ui("law.deeds",status(r.thanks())):ui("law.debt");
        boolean paying=r.pay()||r.coins();
        String hint=confirm>0?ui("law.enter")+" ("+((confirm+19)/20)+"s)":paying&&!urgent?ui("law.choose"):deeds;
        ink.left(g,hint,155,205,302,confirm>0?GOLD:urgent?RED:SUB);
        if(hit(x,y,155,202,302,15)&&!hint.equals(deeds))detail=deeds;
        String news=rep.news().equals("各国独立记案。按 R 返回图志。")?ui("law.news",key.getTranslatedKeyMessage().getString()):rep.news();
        if(flag!=Crown.WOLVES){
            for(int i=0;i<2;i++){
                boolean copper=i==1,enabled=copper?r.coins():r.pay(),pending=confirm>0&&coin==copper;
                int dx=153+i*157;
                boolean hot=hit(x,y,dx,220,151,19);
                frame(g,dx,220,151,19,pending?GOLD:LINE,pending?0xff843f26:hot&&enabled?0xff6e4627:INK);
                String id="dragonkingdoms.relief."+(pending?"confirm_":"")+(copper?"copper":"gem");
                String caption=I18n.get(id,copper?Reputation.COIN_COST:Justice.COST);
                ink.mid(g,(enabled?"":"× ")+caption,dx+75,226,145,pending?IVORY:enabled?GOLD:SUB);
                if(hot)detail=reason(r,copper);
            }
            if(explain>0)news=reason(r,coin);
            else if(flag==0&&hit(x,y,154,74,306,15))detail=ui("law.growth",Mandate.MINIMUM);
        }
        ink.left(g,news,155,244,302,0xffcab181);
        if(help){
            frame(g,149,47,318,206,LINE,INK);
            var notes=new DeskText(font,x,y);
            for(int n=0;n<12;n++){
                String id="law.guide."+n;
                String note=switch(n){
                    case 7->ui(id,Justice.AFTER_CASE/20,Justice.AFTER_PAYMENT/20,Justice.PEACE_TICKS/20);
                    case 9->ui(id,Mandate.MINIMUM);
                    default->ui(id);
                };
                notes.left(g,note,156,54+16*n,303,n%4==0?GOLD:IVORY);
            }
            notes.tooltip(g,W,H,"");
        }else ink.tooltip(g,W,H,detail);
        g.popPose();
    }
    private void relief(Reputation.Row r,boolean copper,boolean accept){
        if(flag==Crown.WOLVES)return;
        if(!(copper?r.coins():r.pay())){confirm=0;coin=copper;explain=80;return;}
        explain=0;
        if(accept&&confirm>0&&coin==copper&&pendingStamp==r.stamp()&&pendingDebt==r.debt()){
            confirm=0;Reputation.request(flag,r,copper);
        }else{
            coin=copper;confirm=240;pendingStamp=r.stamp();pendingDebt=r.debt();
        }
        turn();
    }
    private int count(Reputation.Row r){return past?r.history().size():r.towns().size();}
    private int pages(Reputation.Row r){return Math.max(1,(count(r)+3)/4);}
    private void move(int index){cursor=index;confirm=explain=0;turn();}
    private void flip(Reputation.Row r,int d){move(4*Math.floorMod(cursor/4+d,pages(r)));}
    private void toggle(){past=!past;move(0);}
    private void guide(Reputation.Row r,int row){
        if(!past&&row<r.towns().size()){
            int id=r.towns().get(row).key();
            target=target==id?-1:id;move(row);
        }
    }
    private void back(){turn();minecraft.setScreen(from);}
    private void choose(int h){flag=Math.floorMod(h,11);move(0);}
    @Override public boolean keyPressed(int keyCode,int scan,int mods){
        if(key.matches(keyCode,scan)){onClose();return true;}
        if(keyCode==GLFW.GLFW_KEY_H||help&&keyCode==GLFW.GLFW_KEY_ESCAPE){help=!help;confirm=explain=0;turn();return true;}
        if(keyCode==GLFW.GLFW_KEY_R||keyCode==GLFW.GLFW_KEY_ESCAPE){back();return true;}
        var book=Reputation.currentBook;
        if(help||book==null)return super.keyPressed(keyCode,scan,mods);
        var r=book.rows().get(flag);
        switch(keyCode){
            case GLFW.GLFW_KEY_C,GLFW.GLFW_KEY_G->relief(r,keyCode==GLFW.GLFW_KEY_C,false);
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER->{if(confirm>0)relief(r,coin,true);}
            case GLFW.GLFW_KEY_LEFT->choose(flag-1);
            case GLFW.GLFW_KEY_RIGHT->choose(flag+1);
            case GLFW.GLFW_KEY_TAB->toggle();
            case GLFW.GLFW_KEY_PAGE_UP->flip(r,-1);
            case GLFW.GLFW_KEY_PAGE_DOWN->flip(r,1);
            case GLFW.GLFW_KEY_UP,GLFW.GLFW_KEY_DOWN->{
                int d=keyCode==GLFW.GLFW_KEY_UP?-1:1;
                if(past)flip(r,d);else move(Math.floorMod(cursor+d,Math.max(1,count(r))));
            }
            case GLFW.GLFW_KEY_SPACE->guide(r,cursor);
            default->{return super.keyPressed(keyCode,scan,mods);}
        }
        return true;
    }
    @Override public boolean mouseScrolled(double mx,double my,double d){
        if(!help&&d!=0)choose(flag+(d>0?-1:1));return true;
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        if(button>1&&key.matchesMouse(button)){onClose();return true;}
        if(button!=0)return false;
        int x=(int)((mx-ox)/scale),y=(int)((my-oy)/scale);
        if(hit(x,y,396,12,65,17)){back();return true;}
        if(hit(x,y,334,12,56,17)){help=!help;confirm=explain=0;turn();return true;}
        if(help){help=false;turn();return true;}
        if(hit(x,y,10,31,130,209)){choose((y-31)/19);return true;}
        var rep=Reputation.currentBook;if(rep==null)return false;
        var r=rep.rows().get(flag);
        if(hit(x,y,152,91,171,18)){
            if(x>=261)toggle();else{past=x>=204;move(0);}
            return true;
        }
        if(pages(r)>1&&hit(x,y,392,91,70,18)){flip(r,x<426?-1:1);return true;}
        if(!past&&hit(x,y,152,111,310,64)){guide(r,cursor/4*4+(y-111)/16);return true;}
        if(hit(x,y,153,220,151,19)||hit(x,y,310,220,151,19)){
            relief(r,x>=310,true);return true;
        }
        confirm=explain=0;return super.mouseClicked(mx,my,button);
    }
}
