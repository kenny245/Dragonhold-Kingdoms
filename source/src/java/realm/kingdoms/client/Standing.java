package realm.kingdoms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.client.Compass.*;
import static realm.kingdoms.client.DeskText.ui;

/** A personal, live ledger. Never pauses the courier clock and never grants a client-side pardon. */
public final class Standing extends Screen {
    private static final int W=474,H=264,INK=OakTheme.INK,SLATE=OakTheme.VELLUM,LINE=OakTheme.BORDER_WARM,
        SUB=OakTheme.INK_MUTE,RED=OakTheme.INK_CRIMSON,TEAL=OakTheme.INK_EMERALD,WHITE=OakTheme.INK;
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
        super(Component.literal(ui("law.title")));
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
    private void fillBox(GuiGraphics g,int x,int y,int w,int h,int c){g.fill(x,y,x+w,y+h,c);}
    private void frame(GuiGraphics g,int x,int y,int w,int h,int outer,int c){
        fillBox(g,x,y,w,h,outer);fillBox(g,x+1,y+1,w-2,h-2,c);
    }
    private void seal(GuiGraphics g,int index,int x,int y,int w,int h){
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        g.blit(SEALS[index],x,y,w,h,0,0,32,40,32,40);RenderSystem.disableBlend();
    }
    private static int color(Reputation.Row r){return r.revolt()||r.debt()>0||r.score()<0?RED:r.score()>=10||"君主".equals(r.rank())?TEAL:OakTheme.INK_SOFT;}
    // Natural human-readable status labels for both Chinese and English without changing server tokens.
    private static String status(String label){
        return switch(label){
            case "叛乱"->RoyalText.words("叛乱中","Revolt");
            case "通缉"->RoyalText.words("通缉犯","Wanted");
            case "驱逐"->RoyalText.words("禁止入城","Exiled");
            case "拒市"->RoyalText.words("拒绝交易","Refused trade");
            case "警戒"->RoyalText.words("严密盯防","Under watch");
            case "英雄"->RoyalText.words("护国英雄","Hero");
            case "恩人"->RoyalText.words("城邦恩人","Patron");
            case "友善"->RoyalText.words("友善贵客","Friend");
            case "戒备"->RoyalText.words("略有戒心","Wary");
            case "旅客"->RoyalText.words("陌生旅人","Traveller");
            case "君主"->RoyalText.words("国王（本国）","Sovereign");
            case "待报"->RoyalText.words("消息在途","Pending");
            case "敌对"->RoyalText.words("敌对匪帮","Hostile");
            case "濒临叛乱"->RoyalText.words("民怨沸腾","Near revolt");
            case "禁卫抗命"->RoyalText.words("禁卫不听号令","Guards defiant");
            case "拒绝出征"->RoyalText.words("暂停向外拓荒","Teams halted");
            case "居民出走"->RoyalText.words("百姓陆续离乡","Folks leaving");
            case "民心不安"->RoyalText.words("人心浮动","Unrest");
            case "万众一心"->RoyalText.words("万众一心","United");
            case "安定"->RoyalText.words("安居乐业","Stable");
            case "没有已确认的过错"->RoyalText.words("清白（可安心进城交易）","Clear — welcome to trade");
            case "尚无救护记录"->RoyalText.words("尚未在当地帮过居民","No deeds recorded yet");
            case "绯狼团主动劫掠，正当自卫不会获罪。"->RoyalText.words("绯狼团是主动抢劫的匪帮，反击他们不会遭各国通缉。","Fighting back against Crimson Wolves carries no penalty.");
            case "绯狼团不接受赈济，也不参与诸国通缉。"->RoyalText.words("绯狼团只认刀剑不认钱，无法花钱买平安。","The Wolves never negotiate and accept no relief.");
            default->label;
        };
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
    private static String recoveryLine(Reputation.Row r){
        if(r.recovery().kind()==Reputation.Advice.EMERALDS)
            return I18n.get("dragonkingdoms.relief.advice.emeralds",Justice.gemCost(r.debt()),r.recovery().value());
        return r.recovery().message().getString();
    }
    private static String reason(Reputation.Row r,boolean copper){
        if(copper?r.coins():r.pay())return I18n.get("dragonkingdoms.relief.hint");
        if(r.coinStatus()==TradeStatus.UNAVAILABLE)return switch(r.recovery().kind()){
            case HELP,INACTIVE,CALM,THRIVING->I18n.get("dragonkingdoms.relief.advice.clear");
            default->recoveryLine(r);
        };
        return copper?r.coinStatus().message().getString():I18n.get("dragonkingdoms.relief.need_gems",Justice.gemCost(r.debt()));
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        int x=(int)((mouseX-ox)/scale),y=(int)((mouseY-oy)/scale);
        renderBackground(g);
        var rep=Reputation.currentBook;
        if(rep==null){g.drawCenteredString(font,ui("law.pending"),width/2,height/2,GOLD);return;}
        var r=rep.rows().get(flag);
        if(!(coin?r.coins():r.pay())||pendingStamp!=r.stamp()||pendingDebt!=r.debt())confirm=0;
        cursor=Math.min(cursor,Math.max(0,count(r)-1));
        int page=cursor/4,pages=pages(r);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        var ink=new DeskText(font,x,y);
        String detail="";
        OakTheme.window(g,W,H);
        OakTheme.card(g,9,9,134,H-18,OakTheme.VELLUM_RECESS,OakTheme.BORDER_DARK);
        ink.mid(g,ui("law.side"),76,15,120,OakTheme.INK_GOLD);
        for(int i=0;i<11;i++){
            int top=31+i*19;var row=rep.rows().get(i);
            boolean on=flag==i,hot=hit(x,y,10,top,130,18);
            OakTheme.row(g,11,top,130,18,on,hot,i%2==1,rep.current()==i?OakTheme.COPPER:OakTheme.crestInk(i));
            seal(g,i,15,top+1,13,16);
            String name=AtlasNames.realm(i);
            ink.left(g,font.width(name)>65?AtlasNames.badge(i):name,32,top+5,58,on?OakTheme.INK_GOLD:OakTheme.INK);
            ink.right(g,status(row.rank()),137,top+5,44,color(row));
            if(hot)detail=name+" · "+status(row.rank());
        }
        ink.mid(g,ui("law.pick"),76,244,124,SUB);
        OakTheme.card(g,153,11,32,39,OakTheme.VELLUM_CARD,OakTheme.BORDER_DARK);
        seal(g,flag,155,13,28,35);
        ink.left(g,AtlasNames.realm(flag)+" · "+status(r.rank()),190,16,139,OakTheme.crestInk(flag));
        ink.left(g,flag==Crown.WOLVES?ui("law.hostile"):ui("law.score",(r.score()>0?"+":"")+r.score(),r.debt(),r.deaths()),190,33,270,color(r));
        int hFg=OakTheme.bevelButton(g,334,12,56,17,help?OakTheme.Tone.COPPER:OakTheme.Tone.CREAM,hit(x,y,334,12,56,17),help,true);
        ink.mid(g,ui(help?"law.hide":"law.help"),362,17,50,hFg);
        int bFg=OakTheme.bevelButton(g,396,12,65,17,OakTheme.Tone.OAK,hit(x,y,396,12,65,17),false,true);
        ink.mid(g,ui("law.back"),428,17,59,bFg);
        int accent=r.debt()>0||r.revolt()?RED:OakTheme.INK_GOLD;
        OakTheme.divider(g,153,53,309);
        OakTheme.card(g,152,57,310,32,r.debt()>0||r.revolt()?OakTheme.VELLUM_WARN:OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        String recent=r.timers().testimony()<0?status(r.recent()):ui("law.testimony",r.timers().testimony());
        ink.left(g,ui("law.case",recent),156,61,302,accent);
        if(flag==0){
            String rule=status(Justice.rule(r.loyalty(),r.revolt()));
            ink.left(g,ui("law.morale",r.loyalty(),rule),156,76,190,r.loyalty()<55?RED:TEAL);
            OakTheme.pixelBar(g,352,75,105,9,r.loyalty(),100,10,
                r.loyalty()<55?OakTheme.BAR_RED:OakTheme.BAR_GREEN,r.loyalty()<55?OakTheme.BAR_RED_HI:OakTheme.BAR_GREEN_HI);
        }else ink.left(g,ui("law.deeds",status(r.thanks())),156,76,302,TEAL);
        ink.left(g,ui("law.notices"),155,96,47,past?SUB:OakTheme.INK_GOLD);
        ink.left(g,ui("law.personal"),209,96,48,past?OakTheme.INK_GOLD:SUB);
        ink.left(g,ui("law.tabs"),261,96,60,SUB);
        fillBox(g,past?208:154,106,37,2,OakTheme.COPPER);
        if(pages>1){
            ink.left(g,ui(past?"law.turn":"law.short"),325,96,64,SUB);
            ink.right(g,"<  "+(page+1)+" / "+pages+"  >",459,96,64,OakTheme.INK);
        }else ink.right(g,ui(past?"law.newest":"law.track"),459,96,134,SUB);
        if(hit(x,y,152,91,310,18))detail=ui("law.page");
        for(int i=0;i<4&&page*4+i<count(r);i++){
            int k=page*4+i,yy=111+i*16;
            if(past){
                var line=r.history().get(r.history().size()-1-k);
                OakTheme.row(g,152,yy,310,15,false,false,k%2==1,0);
                ink.left(g,line,158,yy+3,297,line.contains("立案")||line.contains("通缉")?RED:OakTheme.INK);
                continue;
            }
            var point=r.towns().get(k);boolean here=rep.seat()==point.key(),hot=hit(x,y,152,yy,310,15);
            var site=Gazette.client==null?null:Gazette.client.find(point.key());
            String name=site==null?point.site():AtlasNames.place(site),state=notice(point);
            OakTheme.row(g,152,yy,310,15,here||cursor==k,hot,i%2==1,here?OakTheme.COPPER:OakTheme.INK_SKY);
            ink.left(g,(target==point.key()?"→ ":here?"◆ ":"")+name,157,yy+3,84,here?OakTheme.INK_GOLD:OakTheme.INK);
            ink.left(g,state,244,yy+3,215,point.grade()>=Justice.REFUSE?RED:
                point.grade()==Justice.OBSERVE||point.notice()==Reputation.Notice.MESSENGER?OakTheme.INK_GOLD:TEAL);
            if(hot)detail=name+" · "+state+"\n"+ui("law.track");
        }
        if(count(r)==0)ink.mid(g,ui(past?"law.empty":flag==Crown.WOLVES?"law.wolves":"law.none"),307,136,298,SUB);
        OakTheme.divider(g,153,181,309);
        ink.left(g,recoveryLine(r),155,190,304,r.debt()>0||r.revolt()?OakTheme.INK_CRIMSON:OakTheme.INK);
        boolean urgent=flag==0&&r.loyalty()<=12&&!r.revolt();
        String deeds=urgent&&r.timers().riot()>=0?I18n.get("dragonkingdoms.relief.advice.riot",r.timers().riot()):
            flag==0?ui("law.deeds",status(r.thanks())):ui("law.debt");
        boolean paying=r.pay()||r.coins();
        String hint=confirm>0?ui("law.enter")+" ("+((confirm+19)/20)+"s)":paying&&!urgent?ui("law.choose"):deeds;
        ink.left(g,hint,155,205,302,confirm>0?OakTheme.INK_CRIMSON:urgent?RED:SUB);
        if(hit(x,y,155,202,302,15)&&!hint.equals(deeds))detail=deeds;
        String news=rep.news().equals("各国独立记案。按 R 返回图志。")?ui("law.news",key.getTranslatedKeyMessage().getString()):rep.news();
        if(flag!=Crown.WOLVES){
            for(int i=0;i<2;i++){
                boolean copper=i==1,enabled=copper?r.coins():r.pay(),pending=confirm>0&&coin==copper;
                int dx=153+i*157;
                boolean hot=hit(x,y,dx,220,151,19);
                int fg=OakTheme.bevelButton(g,dx,220,151,19,
                    pending?OakTheme.Tone.COPPER:enabled?OakTheme.Tone.EMERALD:OakTheme.Tone.CREAM,hot,pending,enabled);
                String id="dragonkingdoms.relief."+(pending?"confirm_":"")+(copper?"copper":"gem");
                String caption=I18n.get(id,copper?Justice.coinCost(r.debt()):Justice.gemCost(r.debt()));
                ink.mid(g,(enabled?"":"× ")+caption,dx+75,226,145,fg);
                if(hot)detail=reason(r,copper);
            }
            if(explain>0)news=reason(r,coin);
            else if(flag==0&&hit(x,y,154,74,306,15))detail=ui("law.growth",Mandate.MINIMUM);
        }
        ink.left(g,news,155,244,302,OakTheme.INK_SOFT);
        if(help){
            OakTheme.card(g,149,47,318,206,OakTheme.VELLUM_CARD,OakTheme.BORDER_DARK);
            var notes=new DeskText(font,x,y);
            for(int n=0;n<12;n++){
                String id="law.guide."+n;
                String note=switch(n){
                    case 7->ui(id,Justice.AFTER_CASE/20,Justice.AFTER_PAYMENT/20,Justice.PEACE_TICKS/20);
                    case 9->ui(id,Mandate.MINIMUM);
                    default->ui(id);
                };
                notes.left(g,note,156,54+16*n,303,n%4==0?OakTheme.INK_GOLD:OakTheme.INK);
            }
            notes.tooltip(g,W,H,"");
        }else ink.tooltip(g,W,H,detail);
        g.pose().popPose();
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
