package realm.kingdoms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.client.Compass.*;

/** A personal, live ledger. Never pauses the courier clock and never grants a client-side pardon. */
public final class Standing extends Screen {
    private static final int W=474,H=264,INK=0xff142126,SLATE=0xff20353b,LINE=0xffa78453,
        SUB=0xffb4c7bd,RED=0xffff9979,TEAL=0xff9cdeba,WHITE=0xfff4ead9;
    private static final ResourceLocation[] SEALS=new ResourceLocation[11];
    static {
        for(int i=0;i<11;i++)SEALS[i]=ResourceLocation.tryParse("dragonkingdoms:textures/gui/seal_"+i+".png");
    }
    private final Screen from;
    private int flag,page,ox,oy,confirm;
    private float scale;
    private long pendingStamp;
    private boolean past,help,coin;
    private int pendingDebt;
    public Standing(Screen back,int h){
        super(new TextComponent("龙冠诸国 · 声望与通缉"));
        from=back;flag=Crown.safe(h);
        var rep=Reputation.currentBook;
        if(rep!=null&&rep.current()>=0&&last<0)flag=rep.current();
    }
    @Override protected void init(){
        scale=Math.min(2.65f,Math.min((width-8f)/W,(height-8f)/H));
        ox=Math.round((width-W*scale)/2);oy=Math.round((height-H*scale)/2);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){if(confirm>0)confirm--;}
    private boolean hit(int x,int y,int a,int b,int w,int h){return x>=a&&x<a+w&&y>=b&&y<b+h;}
    private void fillBox(PoseStack g,int x,int y,int w,int h,int c){fill(g,x,y,x+w,y+h,c);}
    private void frame(PoseStack g,int x,int y,int w,int h,int outer,int c){
        fillBox(g,x,y,w,h,outer);fillBox(g,x+1,y+1,w-2,h-2,c);
    }
    private void text(PoseStack g,String title,int x,int y,int max,int color){
        String s=font.width(title)>max?font.plainSubstrByWidth(title,max-9)+"…":title;
        font.draw(g,s,x,y,color);
    }
    private void right(PoseStack g,String s,int x,int y,int color){font.draw(g,s,x-font.width(s),y,color);}
    private void middle(PoseStack g,String s,int x,int y,int color){font.draw(g,s,x-font.width(s)/2f,y,color);}
    private void seal(PoseStack g,int index,int x,int y,int w,int h){
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0,SEALS[index]);blit(g,x,y,w,h,0,0,32,40,32,40);RenderSystem.disableBlend();
    }
    private static int color(Reputation.Row r){return r.revolt()||r.debt()>0||r.score()<0?RED:r.score()>=10?TEAL:IVORY;}
    @Override public void render(PoseStack g,int mouseX,int mouseY,float partial){
        int x=(int)((mouseX-ox)/scale),y=(int)((mouseY-oy)/scale);
        renderBackground(g);
        var rep=Reputation.currentBook;
        if(rep==null){middle(g,"声望簿正在送达 · R 返回",width/2,height/2,GOLD);return;}
        var r=rep.rows().get(flag);var crown=Crown.of(flag);
        if(!(coin?r.coins():r.pay())||pendingStamp!=r.stamp()||pendingDebt!=r.debt())confirm=0;
        int pages=Math.max(1,((past?r.history().size():r.towns().size())+3)/4);page=Math.min(page,pages-1);
        g.pushPose();g.translate(ox,oy,0);g.scale(scale,scale,1);
        frame(g,0,0,W,H,LINE,INK);frame(g,3,3,W-6,H-6,GOLD,SLATE);
        frame(g,7,7,136,H-14,LINE,INK);
        text(g,"声望与通缉",15,15,82,GOLD);
        right(g,"诸国",134,15,SUB);
        for(int i=0;i<11;i++){
            int top=31+i*19;var row=rep.rows().get(i);
            boolean on=flag==i,hot=hit(x,y,10,top,130,18);
            fillBox(g,10,top,130,18,on?0xff694426:hot?0xff32494e:INK);
            if(rep.current()==i)fillBox(g,10,top,2,18,GOLD);
            seal(g,i,15,top+1,13,16);
            text(g,Crown.of(i).name(),32,top+5,54,on?GOLD:WHITE);
            right(g,row.rank(),135,top+5,color(row));
        }
        middle(g,"滚轮 / ← → 选国",75,244,SUB);
        seal(g,flag,155,13,28,35);
        text(g,crown.name()+"  ·  "+r.rank(),190,16,183,crown.contrast()|0xff000000);
        text(g,flag==Crown.WOLVES?"本就敌对，不记声望":("声望 "+(r.score()>0?"+":"")+r.score()+"    重案 "+r.debt()+" 份    旧案伤亡 "+r.deaths()),190,33,254,color(r));
        frame(g,334,12,56,17,LINE,hit(x,y,334,12,56,17)||help?0xff754924:INK);
        middle(g,help?"收起 H":"律法 H",362,17,IVORY);
        frame(g,396,12,65,17,LINE,hit(x,y,396,12,65,17)?0xff754924:INK);
        middle(g,"返回  R",428,17,IVORY);
        int accent=r.debt()>0||r.revolt()?RED:GOLD;
        fillBox(g,153,52,309,1,LINE);
        text(g,"记录   "+r.recent(),155,61,304,accent);
        if(flag==0){
            String rule=Justice.rule(r.loyalty(),r.revolt());
            text(g,"民心   "+r.loyalty()+" / 100  ·  "+rule,155,77,191,r.loyalty()<55?RED:TEAL);
            fillBox(g,352,79,105,6,INK);fillBox(g,353,80,103*r.loyalty()/100,4,r.loyalty()<55?RED:TEAL);
            for(int v:new int[]{12,22,30,42,55,85})fillBox(g,353+103*v/100,78,1,8,LINE);
        }else text(g,"功绩   "+r.thanks(),155,77,304,TEAL);
        text(g,"各地通报",155,97,91,past?SUB:GOLD);
        text(g,"个人记录",211,97,89,past?GOLD:SUB);
        fillBox(g,past?210:154,107,37,1,GOLD);
        if(pages>1)right(g,"<   "+(page+1)+" / "+pages+"   >",459,97,WHITE);
        else right(g,past?"最近记录在前":"点击地名开启指引",459,97,SUB);
        String detail=null;
        for(int i=0;i<4;i++){
            int k=page*4+i,yy=111+i*16;
            if(past){
                if(k>=r.history().size())break;
                var line=r.history().get(r.history().size()-1-k);
                fillBox(g,152,yy,310,15,k%2==0?0xff17292f:0xff1b3036);
                text(g,line,158,yy+3,297,line.contains("立案")||line.contains("通缉")?RED:IVORY);
                continue;
            }
            if(k>=r.towns().size())break;
            var point=r.towns().get(k);boolean here=rep.seat()==point.key();
            if(hit(x,y,152,yy,310,15)&&font.width(point.detail())>215)detail=point.detail();
            fillBox(g,152,yy,310,15,hit(x,y,152,yy,310,15)?0xff3a5054:here?0xff634729:i%2==0?0xff17292f:0xff1b3036);
            text(g,(here?"◆ ":"")+point.site(),156,yy+3,84,here?GOLD:WHITE);
            text(g,point.detail(),244,yy+3,215,point.grade()>=Justice.REFUSE?RED:point.grade()==Justice.OBSERVE||point.detail().contains("在途")?GOLD:TEAL);
        }
        if(past&&r.history().isEmpty())middle(g,"暂无新记录",307,136,SUB);
        if(!past&&r.towns().isEmpty())middle(g,flag==Crown.WOLVES?"绯狼团不受各国法令约束。":"这面王旗在本世界暂无领地。",307,136,SUB);
        fillBox(g,153,181,309,1,LINE);
        text(g,r.recovery(),155,190,304,r.debt()>0||r.revolt()?GOLD:WHITE);
        if(flag==0&&r.loyalty()<=12&&!r.revolt())
            text(g,r.thanks(),155,205,302,RED);
        else text(g,flag==0?"功绩   "+r.thanks():"轻伤及时收手；重案只靠打怪无法消除。",155,205,302,SUB);
        if(r.pay()||r.coins()||r.debt()>0||r.coinStatus()!=TradeStatus.UNAVAILABLE){
            for(int i=0;i<2;i++){
                boolean copper=i==1,enabled=copper?r.coins():r.pay(),pending=confirm>0&&coin==copper;
                int dx=153+i*157;
                boolean hot=hit(x,y,dx,220,151,19);
                frame(g,dx,220,151,19,pending?GOLD:LINE,pending?0xff843f26:hot&&enabled?0xff6e4627:INK);
                String key="dragonkingdoms.relief."+(pending?"confirm_":"")+(copper?"copper":"gem");
                String caption=I18n.get(key,copper?Reputation.COIN_COST:Justice.COST);
                middle(g,(enabled?"":"× ")+caption,dx+75,226,pending?IVORY:enabled?GOLD:SUB);
                if(hot)detail=enabled?I18n.get("dragonkingdoms.relief.hint"):
                    r.coinStatus()==TradeStatus.UNAVAILABLE?r.recovery():
                    copper?r.coinStatus().message().getString():I18n.get("dragonkingdoms.relief.need_gems",Justice.COST);
            }
        }else text(g,flag==0?"民心低于 "+Mandate.MINIMUM+" 暂停新派遣，85 起拓境加快。":
            I18n.get("dragonkingdoms.relief.amount",Justice.COST,Reputation.COIN_COST),155,225,303,SUB);
        text(g,rep.news(),155,244,302,0xffcab181);
        if(help){
            frame(g,149,47,318,206,LINE,INK);
            String[] notes={
                "目击与报信",
                "轻伤及时收手可获宽恕；连续换人追打也会被拦截。",
                "卫兵只听见呼救会先查访。幸存者回城后才会报案。",
                "失去视野会短时搜寻；搜寻结束不代表重案已撤销。",
                "修复关系",
                "潜行、手持面包右击缺两颗心的伤员。不能刚伤人就领功。",
                "守城、抵御野龙能赢得优待。重案只能逐份赔偿。",
                "案后等 "+Justice.AFTER_CASE/20+" 秒，赈济间隔 "+Justice.AFTER_PAYMENT/20+" 秒，脱战满 "+Justice.PEACE_TICKS/20+" 秒。",
                "橙旗民心",
                "低于 55 发展放缓，42 以下有人离乡，低于 "+Mandate.MINIMUM+" 停派新队。",
                "低于 22 禁卫抗命。民心不高于 12 持续三分钟会叛乱。",
                "守护臣民、驻城维持安定或赈济。平乱须清偿并恢复到 40。"
            };
            for(int n=0;n<notes.length;n++)text(g,notes[n],156,54+16*n,303,n%4==0?GOLD:IVORY);
        }
        if(!help&&detail!=null){
            int w=Math.min(W-20,font.width(detail)+12);
            frame(g,W-10-w,y-20,w,16,LINE,INK);text(g,detail,W-4-w,y-16,w-12,IVORY);
        }
        g.popPose();
    }
    private void relief(Reputation.Row r,boolean copper,boolean accept){
        if(!(copper?r.coins():r.pay())){confirm=0;return;}
        if(accept&&confirm>0&&coin==copper&&pendingStamp==r.stamp()&&pendingDebt==r.debt()){
            confirm=0;Reputation.request(flag,r,copper);
        }else {
            coin=copper;confirm=80;pendingStamp=r.stamp();pendingDebt=r.debt();
        }
        turn();
    }
    private void back(){turn();minecraft.setScreen(from);}
    private void choose(int h){flag=Math.floorMod(h,11);page=confirm=0;turn();}
    @Override public boolean keyPressed(int keyCode,int scan,int mods){
        if(keyCode==GLFW.GLFW_KEY_H||help&&keyCode==GLFW.GLFW_KEY_ESCAPE){help=!help;confirm=0;turn();return true;}
        if(keyCode==GLFW.GLFW_KEY_R||keyCode==GLFW.GLFW_KEY_ESCAPE){back();return true;}
        if(key.matches(keyCode,scan)){onClose();return true;}
        var book=Reputation.currentBook;
        if(!help&&book!=null){
            var r=book.rows().get(flag);
            if(keyCode==GLFW.GLFW_KEY_C||keyCode==GLFW.GLFW_KEY_G){
                relief(r,keyCode==GLFW.GLFW_KEY_C,false);return true;
            }
            if(keyCode==GLFW.GLFW_KEY_ENTER&&confirm>0){relief(r,coin,true);return true;}
        }
        if(keyCode==GLFW.GLFW_KEY_LEFT||keyCode==GLFW.GLFW_KEY_RIGHT){choose(flag+(keyCode==GLFW.GLFW_KEY_LEFT?-1:1));return true;}
        return super.keyPressed(keyCode,scan,mods);
    }
    @Override public boolean mouseScrolled(double mx,double my,double d){
        if(d!=0)choose(flag+(d>0?-1:1));return true;
    }
    @Override public boolean mouseClicked(double mx,double my,int button){
        int x=(int)((mx-ox)/scale),y=(int)((my-oy)/scale);
        if(hit(x,y,396,12,65,17)){back();return true;}
        if(hit(x,y,334,12,56,17)){help=!help;confirm=0;turn();return true;}
        if(help){help=false;turn();return true;}
        if(hit(x,y,10,31,130,209)){choose((y-31)/19);return true;}
        var rep=Reputation.currentBook;if(rep==null)return false;
        var r=rep.rows().get(flag);
        if(hit(x,y,152,91,108,18)){
            past=x>=204;page=confirm=0;turn();return true;
        }
        if(hit(x,y,392,91,70,18)){
            int pages=Math.max(1,((past?r.history().size():r.towns().size())+3)/4);
            page=Math.floorMod(page+(x<426?-1:1),pages);turn();confirm=0;return true;
        }
        if(!past&&hit(x,y,152,111,310,64)){
            int ix=page*4+(y-111)/16;
            if(ix<r.towns().size()){
                int id=r.towns().get(ix).key();
                target=target==id?-1:id;turn();confirm=0;
            }
            return true;
        }
        if(button==0&&(hit(x,y,153,220,151,19)||hit(x,y,310,220,151,19))){
            relief(r,x>=310,true);return true;
        }
        confirm=0;return super.mouseClicked(mx,my,button);
    }
}
