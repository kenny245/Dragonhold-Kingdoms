package realm.kingdoms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import java.util.*;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.client.Compass.*;

/** A live border chart, dispatch register and integrated-world charter desk. */
public final class FrontierBook extends Screen {
    static final int W=488,H=266,OX=10,OY=10,S=246,LEFT=267,RIGHT=477,MID=372;
    static final int INK=0xff132126,NAVY=0xff192d35,EDGE=0xffa78251,TAUPE=0xff7f6647,SEAL=0xffcb8345,
        MUTED=0xffb1bbad,GREEN=0xff94d9ac,TERRA=0xfffc9872,PALE=0xfff4e6bd,WHITE=0xffffedd0;
    static final ResourceLocation MAP=ResourceLocation.tryParse(Kingdoms.ID+":textures/gui/marches.png");
    static final ResourceLocation BLANK=ResourceLocation.tryParse(Kingdoms.ID+":textures/gui/vellum.png");
    static final ResourceLocation[] FLAGS=new ResourceLocation[11];
    static {for(int i=0;i<11;i++)FLAGS[i]=ResourceLocation.tryParse(Kingdoms.ID+":textures/gui/seal_"+i+".png");}
    static int realm=0,place=0;
    int ox,oy,mode,offset,confirm,hover=-1,page,online;
    boolean requested;
    float scale;
    private String tip="";
    final List<Town> view=new ArrayList<>();
    public FrontierBook(){super(new TextComponent("龙冠诸国 · 拓境志"));}
    public static void reset(){realm=0;place=0;}
    @Override protected void init(){
        scale=Math.min(2.65f,Math.min((width-8)/(float)W,(height-8)/(float)H));
        ox=Math.round((width-W*scale)/2);oy=Math.round((height-H*scale)/2);
        orient(Chronicle.current);
    }
    @Override public void tick(){if(confirm>0)confirm--;online++;}
    @Override public boolean isPauseScreen(){return false;}
    private void orient(Expanse m){
        view.clear();if(m==null)return;
        for(Town t:m.towns)if(t.occupier==realm||t.fallen()&&t.builder==realm)view.add(t);
        if(view.isEmpty()){place=0;page=0;}
        else if(!view.contains(m.town(place))){place=view.get(0).id;page=0;}
        else page=view.indexOf(m.town(place))/4;
        offset=Math.min(offset,Math.max(0,m.log.size()-10));
    }
    private void focus(int id){
        var m=Chronicle.current;
        if(m==null)return;
        Town t=m.town(id);
        if(t==null)return;
        realm=t.fallen()?t.builder:t.occupier;place=id;mode=0;confirm=0;orient(m);turn();
    }
    private void select(int id){
        realm=Math.floorMod(id,8);place=0;mode=0;confirm=0;orient(Chronicle.current);turn();
    }
    private int span(){return Gazette.client!=null&&Gazette.client.wide()?30000:8192;}
    private int px(int block){return OX+S/2+Math.round(block*(float)S/span());}
    private int py(int block){return OY+S/2+Math.round(block*(float)S/span());}
    private static void solid(PoseStack g,int x,int y,int w,int h,int col){if(w>0&&h>0)fill(g,x,y,x+w,y+h,col);}
    static void box(PoseStack g,int x,int y,int w,int h,int pen,int fill){
        solid(g,x,y,w,h,pen);solid(g,x+1,y+1,w-2,h-2,fill);
    }
    private static void pip(PoseStack g,int x,int y,int r,int c){
        for(int i=-r;i<=r;i++)solid(g,x-r+Math.abs(i),y+i,2*r+1-2*Math.abs(i),1,c);
    }
    static void art(PoseStack g,ResourceLocation src,int x,int y,int w,int h,int a,int b){
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1,1,1,1);RenderSystem.setShader(GameRenderer::getPositionTexShader);RenderSystem.setShaderTexture(0,src);
        blit(g,x,y,w,h,0,0,a,b,a,b);RenderSystem.disableBlend();
    }
    static boolean in(int x,int y,int u,int v,int w,int h){return x>=u&&x<u+w&&y>=v&&y<v+h;}
    private void text(PoseStack g,String str,int x,int y,int col){font.draw(g,str,x,y,col);}
    private void mid(PoseStack g,String str,int x,int y,int col){text(g,str,x-font.width(str)/2,y,col);}
    private void right(PoseStack g,String str,int x,int y,int col){text(g,str,x-font.width(str),y,col);}
    private void button(PoseStack g,String name,int x,int y,int w,boolean hot,boolean sel){
        box(g,x,y,w,15,hot||sel?GOLD:TAUPE,sel?0xff754821:hot?0xff35545a:INK);
        mid(g,name,x+w/2,y+4,sel||hot?GOLD:IVORY);
    }
    private void line(PoseStack g,int y){solid(g,LEFT,y,RIGHT-LEFT,1,0xff756144);}
    private void road(PoseStack g,int ax,int az,int bx,int bz,int col){
        int x=px(ax),y=py(az),dx=px(bx)-x,dy=py(bz)-y;
        int len=1+(int)(Math.sqrt(dx*dx+dy*dy)/3);
        for(int j=1;j<len;j++)solid(g,x+dx*j/len,y+dy*j/len,2,1,col);
    }
    private int hit(Expanse m,int x,int y){
        if(!in(x,y,OX,OY,S,S))return -1;
        int best=39,id=-1;
        for(Town t:m.towns){
            int dx=px(t.x)-x,dy=py(t.z)-y,d=dx*dx+dy*dy;
            if(d<best){best=d;id=t.id;}
        }
        if(Gazette.client!=null)for(Site p:Gazette.client.chart())if(p.house()<8&&p.type()==0){
            int dx=px(p.x())-x,dy=py(p.z())-y,d=dx*dx+dy*dy;
            if(d<best){best=d;id=256+p.house();}
        }
        return id;
    }
    private void map(PoseStack g,Expanse m,int mx,int my){
        box(g,8,8,250,250,EDGE,0xff543e2b);art(g,Gazette.client!=null&&Gazette.client.north()?MAP:BLANK,OX,OY,S,S,1024,1024);
        hover=hit(m,mx,my);
        if(Gazette.client!=null)for(var p:Gazette.client.chart()){
            int x=px(p.x()),y=py(p.z());
            if(p.type()==0&&p.house()<8){
                if(p.house()==realm)pip(g,x,y,9,0xfff9d47c);
                art(g,FLAGS[p.house()],x-5,y-6,11,13,32,40);
                if(hover==256+p.house())tip=Crown.of(p.house()).name()+" · "+p.label();
            }else if(p.type()==0)box(g,x-2,y-2,5,5,INK,Crown.of(p.house()).rgb()|0xff000000);
        }
        Town selected=m.town(place);
        for(Town t:m.towns){
            int x=px(t.x),y=py(t.z),id=t.occupier;
            int z=Math.max(0,t.zone()*S/span());
            if(z>0)solid(g,x-z,y-z,z*2+1,z*2+1,(Crown.of(id).rgb()&0xffffff)|0x41000000);
            if(!t.awaitingSite()&&(t==selected||t.stage<1))road(g,t.ax,t.az,t.x,t.z,0xae4d3525);
            if(t.stage<1){
                int tx=px(t.xNow(m.turn)),tz=py(t.zNow(m.turn));
                pip(g,tx,tz,2,INK);pip(g,tx,tz,1,0xfff1c759);
            }
        }
        for(Journey journey:m.journeys){
            if(journey.house!=realm)continue;
            road(g,journey.fromX,journey.fromZ,journey.toX,journey.toZ,0xff38685e);
            double u=journey.fraction(m.turn,m.remainder);
            int x=px(journey.fromX+(int)((journey.toX-journey.fromX)*u));
            int y=py(journey.fromZ+(int)((journey.toZ-journey.fromZ)*u));
            pip(g,x,y,3,INK);pip(g,x,y,2,GREEN);
        }
        for(Battle b:m.wars){
            Town dest=m.town(b.destination);if(dest==null)continue;
            road(g,b.x,b.z,dest.x,dest.z,0xffaa2a17);
            int x=px(b.march(m.turn,b.x,dest.x)),y=py(b.march(m.turn,b.z,dest.z));
            pip(g,x,y,3,0xff7a291a);pip(g,x,y,1,0xffffd0a0);
        }
        for(Town t:m.towns){
            int x=px(t.x),y=py(t.z);
            int color=t.fallen()?0xff594e43:Crown.of(t.occupier).rgb()|0xff000000;
            boolean fortified=t.facilities()>=5;
            int r=fortified?3:2;
            boolean chosen=t.id==place||t.id==hover;
            if(chosen||target==128+t.id)box(g,x-5,y-5,11,11,0xff5a341c,GOLD);
            if(t.fallen()){mid(g,"×",x,y-4,INK);}
            else if(t.stage<=0){pip(g,x,y,3,0xff4b3328);pip(g,x,y,2,color);}
            else{
                box(g,x-r,y-r,r*2+1,r*2+1,INK,color);
                if(fortified)solid(g,x-3,y-4,2,2,INK);
                if(fortified)solid(g,x+2,y-4,2,2,INK);
                if(t.made>=1)solid(g,x,y,1,1,IVORY);
            }
            if(m.contest(t.id)!=null)solid(g,x-2,y-6,5,2,0xffca3420);
            if(hover==t.id)tip=t.name+"  ·  "+t.development()+"  "+t.x+"  "+t.z;
        }
        if(minecraft.player!=null&&minecraft.level.dimension()==Level.OVERWORLD){
            int x=Mth.clamp(px(minecraft.player.getBlockX()),17,249),y=Mth.clamp(py(minecraft.player.getBlockZ()),17,249);
            pip(g,x,y,3,INK);pip(g,x,y,2,IVORY);pip(g,x,y,1,0xffac3823);
        }
        mid(g,"北",133,15,0xff573825);
        String d="第 "+(1+m.turn/DAY)+" 日  ·  "+SEASONS[(m.turn/40)%4];
        box(g,16,16,font.width(d)+10,14,0xff735333,0xffe5ce96);
        text(g,d,21,19,0xff482e1e);
        if(!m.outworks.plans.isEmpty())button(g,AtlasNames.tr("yard.short"),195,217,54,in(mx,my,195,217,54,15),false);
        if(!m.convoys.lanes.isEmpty())button(g,AtlasNames.tr("trade.short"),195,235,54,in(mx,my,195,235,54,15),false);
        button(g,"声望  R",195,15,54,in(mx,my,195,15,54,15),false);
        button(g,RoyalText.words("王廷  4","Court 4"),137,15,54,in(mx,my,137,15,54,15),false);
        String legend="◆ 勘察    ■ 聚落    红线 远征";
        int size=font.width(legend)+14;
        int legendCenter=m.convoys.lanes.isEmpty()?133:103;
        box(g,legendCenter-size/2,236,size,15,0xff71512c,0xffe9d29a);
        mid(g,legend,legendCenter,240,0xff432f21);
    }
    private void heading(PoseStack g,Expanse m,int mx,int my){
        button(g,"图志",267,11,44,in(mx,my,267,11,44,15),false);
        button(g,"拓境",315,11,44,in(mx,my,315,11,44,15),mode==0);
        button(g,RoyalText.words("国史","History"),363,11,44,in(mx,my,363,11,44,15),mode==1);
        button(g,"战局",411,11,44,in(mx,my,411,11,44,15),mode==2);
        mid(g,"×",469,15,in(mx,my,459,11,18,15)?WHITE:GOLD);
        for(int h=0;h<8;h++){
            int x=LEFT+h*26;boolean focus=in(mx,my,x,30,24,25);
            box(g,x,30,24,25,h==realm||focus?GOLD:0xff405252,h==realm?0xff74452a:INK);
            art(g,FLAGS[h],x+4,32,16,20,32,40);
            if(focus)tip=Crown.of(h).name();
        }
        text(g,Crown.of(realm).name(),LEFT,61,GOLD);
        right(g,mode==0?"边镇 "+m.count(realm)+"   民 "+m.people(realm)+"   军 "+m.realms[realm].men:mode==1?RoyalText.words("近期  ·  ","Recent  ·  ")+m.log.size():"边境战事  ·  "+m.wars.size(),RIGHT,61,PALE);
        line(g,73);
    }
    private String condition(Expanse m,Town t){
        if(t.invalidWork())return "工序异常";
        if(t.awaitingSite())return "待改址";
        if(t.frozen)return t.fallen()?"荒镇":t.facilities()>0?label(t.facilities()):"待设营";
        if(t.occupier==0&&m.rebelling())return "待命";
        if(t.fallen())return "荒镇";
        if(!m.active(t.occupier))return "暂停";
        if(m.contest(t.id)!=null)return "交战";
        if(t.stage<0)return t.waiting==1?"候粮":"勘察";
        if(t.stage==0)return "迁徙";
        return t.facilities()==0?"待设营":label(t.facilities());
    }
    private void detail(PoseStack g,Expanse m,int mx,int my){
        var r=m.realms[realm];
        String[] labels={"粮","木","石","金"};int[] values={r.grain,r.wood,r.stone,r.treasury};
        int[] yields={r.foodNet,r.woodNet,r.rockNet,0};
        for(int i=0;i<4;i++){
            int x=LEFT+i*53;
            solid(g,x,78,50,15,INK);
            text(g,labels[i],x+4,82,MUTED);
            right(g,String.valueOf(values[i]),x+45,82,IVORY);
            if(in(mx,my,x,78,50,15))tip=i==3?"库金  ·  商队往来 "+r.trade+" 次":"每轮产收结余 "+(yields[i]>=0?"+":"")+yields[i]+"   不含战争与工程";
        }
        text(g,"拓境名册",LEFT,99,GOLD);
        if(view.size()>4)right(g,"<  "+(page+1)+" / "+((view.size()+3)/4)+"  >",RIGHT,99,IVORY);
        else {
            String header="勘察 "+r.explored+" 次   ·   远行 "+r.missions;
            for(Journey j:m.journeys)if(j.house==realm)header=j.mission()+" "+j.survivors()+"人 · "+(j.back(m.turn)?"返 "+j.carrying()+j.unit():"出发中");
            right(g,header,RIGHT,99,MUTED);
        }
        if(in(mx,my,LEFT,94,130,16)){
            tip=(r.delivery.isEmpty()?"":r.delivery+"  ·  ")+"交货 "+r.missions+" 趟 · 折损 "+r.damaged+" 趟 · 全灭 "+r.lostCrews+" 趟";
            for(Journey j:m.journeys)if(j.house==realm)tip=j.mission()+" · 剩 "+j.survivors()+" 人，"+(j.back(m.turn)?"返程载货 "+j.carrying()+j.unit():"尚未取货");
        }
        if(view.isEmpty()){
            String status="侦察队正在准备下一次远行";
            if(realm==0){
                if(!m.charter)status=Chronicle.owner&&m.accepts()?"签发橙旗拓境令可派出第一队":"橙旗王室尚未签发拓境令";
                else if(Chronicle.owner)status=Chronicle.launch.label;
            }
            mid(g,status,MID,134,WHITE);
            boolean noLand=realm==0&&Chronicle.owner&&Chronicle.launch==Launch.NO_SITE;
            mid(g,noLand?"旧地不补建，可另建默认世界":"王室自备物资，不动玩家库存",MID,151,MUTED);
        }
        for(int i=0;i<4&&i+page*4<view.size();i++){
            var t=view.get(i+page*4);int y=111+i*15;
            boolean hot=in(mx,my,LEFT,y,210,14),focus=t.id==place;
            solid(g,LEFT,y,210,14,focus?0xff6b4426:hot?0xff36565a:0xff223a40);
            text(g,t.name,LEFT+5,y+3,focus?GOLD:WHITE);
            text(g,condition(m,t),LEFT+54,y+3,t.fallen()||m.contest(t.id)!=null?TERRA:GREEN);
            String extra=t.invalidWork()?"暂停施工":t.fallen()?"待复兴":t.frozen?(t.facilities()>0?"扩建暂停":"营地暂停"):!t.delayReason().isEmpty()?t.delayReason():!t.roadStatus().isEmpty()?"道路暂停":t.stage<=0?Math.max(0,t.due-m.turn)+" 轮":t.made<t.stage&&t.surveyed?
                "施工 "+t.stepPct+"%":t.stage>=6?(t.surveyed?"守备 +"+t.standing():"远方推演"):t.waiting>0?new String[]{"","候粮","缺木","缺石","整备","待命"}[Math.min(t.waiting,5)]:"筹建 "+t.percent()+"%";
            right(g,extra,LEFT+148,y+3,MUTED);
            int dist=distance(Compass.outpost(t));
            right(g,dist+" 格",RIGHT-4,y+3,IVORY);
            if(hot)tip=t.name+" · "+t.development()+(t.frozen?" · "+t.delayReason():"")+(t.roadStatus().isEmpty()?"":" · "+t.roadStatus())+"   "+t.x+"  "+t.z+"    右击指路";
        }
        line(g,173);
        Town t=m.town(place);
        if(t!=null&&view.contains(t)){
            text(g,t.name+"  ·  "+CLIMATES[t.biome],LEFT,180,WHITE);
            right(g,(t.awaitingSite()?"原址 ":"")+"X "+t.x+"   Z "+t.z,RIGHT,180,MUTED);
            boolean stopped=t.frozen||!t.delayReason().isEmpty();
            String stage=t.awaitingSite()?t.delayReason():t.invalidWork()?"施工暂停 · "+t.delayReason():t.frozen?
                (t.facilities()>0?label(t.facilities())+"运转中 · 扩建暂停":t.hold==UNCERTAIN?UNCERTAIN_REASON:"停工 · "+t.reason+"，清障后复核"):t.fallen()?"降旗 · 等候移民":
                t.stage==0?t.residents+" 户在途  ·  "+t.company():t.stage<0?"出发地 "+t.ax+" / "+t.az:!t.surveyed?"远方推演 · 到访后核验地块":
                "现场 "+(t.made>0?label(t.made):"奠基")+"  ·  入住 "+t.households+" 户  ·  运回 "+t.hauls+" 趟";
            int pending=0;
            for(var lot:t.loads)if(lot.pending())pending+=lot.amount;
            if(t.surveyed&&!t.fallen()&&!t.invalidWork()&&t.stage>t.made)
                stage=t.development()+(t.frozen?" · 扩建暂停":"");
            else if(pending>0&&!stopped)stage="运回 "+t.hauls+" 趟  ·  待入库 "+pending+" 份  ·  悬停查货";
            text(g,font.plainSubstrByWidth(stage,206),LEFT,193,stopped||t.fallen()?TERRA:GREEN);
            text(g,"土 "+t.soil+"  林 "+t.forest+"  矿 "+t.rock+"  水 "+t.water,LEFT,206,MUTED);
            right(g,"民 "+t.people()+"  民心 "+t.order,RIGHT,206,IVORY);
            String work;
            if(t.invalidWork())work="请核对存档与蓝图版本，未跳过工序";
            else if(t.awaitingSite())work="原队继续选址，无需重新派遣";
            else if(t.frozen)work=t.surveyed?t.reason+" "+t.frozenX+" / "+t.frozenY+" / "+t.frozenZ:"无合适地块 · 其他队伍仍可出发";
            else if(t.fallen())work="暂不扩建，保留原有住房";
            else if(t.stage==0)work="代表伤亡不减户数  ·  还需 "+Math.max(0,t.due-m.turn)+" 轮";
            else if(t.stage<0)work="斥候正在勘察";
            else if(t.hold!=OPEN)work=t.delayReason()+" · 现场进度 "+t.stepPct+"%";
            else if(!t.roadStatus().isEmpty())work=t.roadStatus()+" · 已铺 "+t.roads+" 段";
            else if(t.made<t.stage)work=t.surveyed?WORK[t.made+1]+" · 施工 "+t.stepPct+"%":"待实地施工 · 当前规划为"+label(t.stage);
            else if(t.stage==6)work="领主堡完工 · 已铺 "+t.roads+" 段道路";
            else work=WORK[t.stage+1]+"需  粮 "+cost(t.stage+1,1)+"  木 "+cost(t.stage+1,2)+"  石 "+cost(t.stage+1,3);
            text(g,font.plainSubstrByWidth(work,206),LEFT,219,stopped||!t.roadStatus().isEmpty()?TERRA:PALE);
            if(in(mx,my,LEFT,190,210,42)){
                tip=work+(t.censusNote.isEmpty()?"":" · "+t.censusNote);
                if(t.stage>0)tip+="\n"+t.development()+" · 入住 "+t.households+" 户 · 运回 "+t.hauls+" 趟";
                if(t.stage==0)tip+="\n"+t.company()+"  ·  "+t.residents+" 户同行";
                if(t.representativeLosses!=0||t.escortLosses!=0)tip+="\n初次移民途中"+t.toll();
                if(t.stage==1&&!t.fallen())tip+="\n落户计入经营户数，住房建成后村民才会入住";
                for(var lot:t.loads){
                    String cargo=lot.report(t.occupier);
                    if(!cargo.isEmpty())tip+="\n"+cargo;
                }
            }
            button(g,target==t.id+128?"取消指引":"前往此地",LEFT,236,73,in(mx,my,LEFT,236,73,15),target==128+t.id);
        }else{
            mid(g,"选中一面王旗，查看它的边镇",MID,196,FAINT);
            mid(g,"每轮约一分钟，睡眠可推进",MID,212,FAINT);
        }
        boolean active=realm==0&&Chronicle.owner;
        if(active){
            if(confirm>0&&(requested==m.charter||requested&&!m.accepts()))confirm=0;
            String label=confirm>0?(requested?"确认签发拓境令":"确认暂停新派遣"):
                m.charter?"已签令 · 暂停新队":!m.accepts()?(m.rebelling()?"叛乱 · R 查看":"民心不足 · R 查看"):"未签令 · 签发";
            button(g,label,344,236,133,in(mx,my,344,236,133,15),confirm>0);
            if(in(mx,my,344,236,133,15)){
                tip=m.mandate().reason()+"  ·  "+(m.charter?"已签令":"未签令")+"  ·  "+Chronicle.launch.label;
                tip+="\n"+(m.charter?"可暂停新队，保留原城镇和在途行程":"开拓使用王室物资，最多建立 "+CAP+" 处橙旗聚落");
            }
        }else right(g,"滚轮选国  ·  Tab 返回",RIGHT,240,MUTED);
    }
    private static final int FAINT=0xffb2b8ac;
    private void news(PoseStack g,Expanse m,int mx,int my){
        int n=m.log.size();if(n==0)mid(g,"新一卷史书正在等待第一封信",MID,122,PALE);
        for(int i=0;i<10&&i+offset<n;i++){
            Line l=m.log.get(n-1-offset-i);int y=79+15*i;
            boolean here=l.a==realm||l.b==realm;
            solid(g,LEFT,y,210,14,in(mx,my,LEFT,y,210,14)?0xff37595a:here?0xff353f3b:i%2==0?0xff20363d:INK);
            text(g,"日"+(1+l.at/DAY),LEFT+3,y+3,MUTED);
            int color=l.kind==4||l.kind==3?TERRA:l.kind==2?GREEN:l.kind==1?GOLD:IVORY;
            text(g,font.plainSubstrByWidth(l.text,168),LEFT+39,y+3,color);
            if(in(mx,my,LEFT,y,210,14))tip=(l.at==0?"开局":"第 "+l.at+" 轮")+"  ·  "+l.text;
        }
        button(g,"较新",LEFT,235,48,in(mx,my,LEFT,235,48,15),false);
        button(g,RoyalText.words("历代  H","Archives  H"),MID-50,235,100,in(mx,my,MID-50,235,100,15),false);
        button(g,"较早",RIGHT-48,235,48,in(mx,my,RIGHT-48,235,48,15),false);
    }
    private void battle(PoseStack g,Expanse m,int mx,int my){
        text(g,"出征 "+m.fought+"    易帜 "+m.taken+"    守成 "+m.agreed,LEFT,82,GOLD);
        text(g,"荒废 "+m.deserted+"    复兴 "+m.recovered+"    龙袭 "+m.drakes,LEFT,97,MUTED);
        line(g,110);
        int i=0;
        for(Journey journey:m.journeys){
            if(journey.house!=realm)continue;
            road(g,journey.fromX,journey.fromZ,journey.toX,journey.toZ,0xff38685e);
            double u=journey.fraction(m.turn,m.remainder);
            int x=px(journey.fromX+(int)((journey.toX-journey.fromX)*u));
            int y=py(journey.fromZ+(int)((journey.toZ-journey.fromZ)*u));
            pip(g,x,y,3,INK);pip(g,x,y,2,GREEN);
        }
        for(Battle b:m.wars){
            var t=m.town(b.destination);if(t==null)continue;
            int y=117+48*i++;
            box(g,LEFT,y,210,43,TAUPE,INK);
            text(g,flag(b.attacker)+"  →  "+flag(b.defender)+"  ·  "+t.name,LEFT+5,y+5,WHITE);
            text(g,"远征 "+b.remaining(0)+"/"+b.force+"   驻守 "+b.remaining(1)+"/"+b.local,LEFT+5,y+19,IVORY);
            right(g,b.remaining(0)==0?"来军尽失":m.turn<b.arrival?"前锋 "+Integer.bitCount(b.line(0,false)):"后队 "+b.rear(),RIGHT-6,y+19,TERRA);
            int len=196*clip(m.turn-b.start,0,b.finish-b.start)/(b.finish-b.start);
            solid(g,LEFT+6,y+33,196,3,NAVY);solid(g,LEFT+6,y+33,len,3,SEAL);
            if(in(mx,my,LEFT,y,210,43))tip=t.name+" · "+t.development()+"\n攻损 "+b.gone+" 守损 "+b.foes+" · 后队来自原名册 · "+b.costLine()+" · 点击指路";
        }
        if(m.wars.isEmpty()){
            mid(g,"此刻没有边镇被围",MID,142,WHITE);
            mid(g,"撤军 "+m.withdrawn+" 次 · 近期战果见下方",MID,160,MUTED);
            String message=m.realms[realm].delivery.isEmpty()?"远行队按实际返程载货入库":m.realms[realm].delivery;
            mid(g,font.plainSubstrByWidth(message,206),MID,180,GREEN);
            if(in(mx,my,LEFT,174,210,19))tip=message;
        }
        mid(g,m.lastBattle.isEmpty()?"固定王都和玩家领地不参与易帜":font.plainSubstrByWidth(m.lastBattle,205),MID,221,GOLD);
        mid(g,m.lastCost.isEmpty()?"近处的实际战损会改变战局":font.plainSubstrByWidth(m.lastCost,206),MID,237,MUTED);
        if(in(mx,my,LEFT,214,210,37)&&!m.lastCost.isEmpty())tip=m.lastBattle+"\n"+m.lastCost;
    }
    @Override public void render(PoseStack g,int x,int y,float partial){
        Expanse m=Chronicle.current;if(m==null){onClose();return;}
        int mx=(int)((x-ox)/scale),my=(int)((y-oy)/scale);
        renderBackground(g);
        g.pushPose();g.translate(ox,oy,0);g.scale(scale,scale,1);
        solid(g,-3,-3,W+6,H+6,0xb7101517);box(g,0,0,W,H,EDGE,0xff69472a);
        box(g,2,2,W-4,H-4,0xfff1c778,INK);box(g,5,5,W-10,H-10,TAUPE,NAVY);
        for(int xx:new int[]{6,W-7})for(int yy:new int[]{6,H-7})pip(g,xx,yy,2,GOLD);
        orient(m);tip="";map(g,m,mx,my);heading(g,m,mx,my);
        if(mode==1)news(g,m,mx,my);else if(mode==2)battle(g,m,mx,my);else detail(g,m,mx,my);
        if(!tip.isBlank()){
            String[] lines=tip.split("\n",6);
            int length=14,height=4+11*lines.length;
            for(int i=0;i<lines.length;i++){
                lines[i]=font.plainSubstrByWidth(lines[i],W-32);
                length=Math.max(length,font.width(lines[i])+14);
            }
            int left=Mth.clamp(mx-length/2,8,W-8-length),top=my<height+12?my+14:my-height-4;
            box(g,left,top,length,height,EDGE,INK);
            for(int i=0;i<lines.length;i++)mid(g,lines[i],left+length/2,top+4+11*i,IVORY);
        }
        g.popPose();
    }
    private void back(){
        if(Gazette.client!=null){last=realm;turn();minecraft.setScreen(new Almanac(Gazette.client));}
        else onClose();
    }
    void guide(int id){target=target==128+id?-1:128+id;turn();}
    private void council(){turn();minecraft.setScreen(new Council(this,realm,place));}
    @Override public boolean mouseClicked(double xx,double yy,int button){
        int x=(int)((xx-ox)/scale),y=(int)((yy-oy)/scale);
        var m=Chronicle.current;if(m==null)return false;
        orient(m);
        if(in(x,y,195,15,54,15)){turn();minecraft.setScreen(new Standing(this,realm));return true;}
        if(in(x,y,137,15,54,15)){council();return true;}
        if(!m.outworks.plans.isEmpty()&&in(x,y,195,217,54,15)){turn();minecraft.setScreen(new YardBook(this));return true;}
        if(!m.convoys.lanes.isEmpty()&&in(x,y,195,235,54,15)){turn();minecraft.setScreen(new TradeRoads(this));return true;}
        int id=hit(m,x,y);
        if(id>=256){select(id-256);return true;}
        if(id>0){focus(id);if(button==1)guide(id);return true;}
        if(in(x,y,459,11,18,15)){onClose();return true;}
        if(in(x,y,267,11,44,15)){back();return true;}
        if(in(x,y,315,11,140,15)){mode=(x-315)/48;offset=0;confirm=0;turn();return true;}
        if(in(x,y,LEFT,30,208,25)){select((x-LEFT)/26);return true;}
        if(mode==0){
            if(view.size()>4&&in(x,y,400,94,77,16)){
                int p=Math.floorMod(page+(x>443?1:-1),(view.size()+3)/4);
                focus(view.get(p*4).id);return true;
            }
            if(in(x,y,LEFT,111,210,60)){
                int ix=(y-111)/15+page*4;
                if(ix<view.size()){
                    int selected=view.get(ix).id;focus(selected);
                    if(button==1)guide(selected);
                }
                return true;
            }
            if(place>0&&in(x,y,LEFT,236,73,15)){guide(place);return true;}
            if(realm==0&&Chronicle.owner&&in(x,y,344,236,133,15)){
                if(!m.charter&&!m.accepts()){
                    turn();minecraft.setScreen(new Standing(this,0));return true;
                }
                if(confirm>0){
                    if(requested!=m.charter)Chronicle.seal(requested);
                    confirm=0;
                }else{requested=!m.charter;confirm=85;}
                turn();return true;
            }
        }else if(mode==1){
            if(in(x,y,LEFT,79,210,150)){
                int ix=m.log.size()-1-offset-(y-79)/15;
                if(ix>=0){Line l=m.log.get(ix);if(l.where>0)focus(l.where);else if(l.a>=0&&l.a<8)select(l.a);}
                return true;
            }
            if(in(x,y,MID-50,235,100,15)){RoyalBook.history(this,realm);return true;}
            if(in(x,y,LEFT,235,210,15)){offset=Math.max(0,offset+(x<MID?-10:10));orient(m);turn();return true;}
        }else if(in(x,y,LEFT,117,210,96)){
            int ix=(y-117)/48;
            if(ix<m.wars.size()){
                int dest=m.wars.get(ix).destination;
                focus(dest);target=128+dest;
            }
            return true;
        }
        return super.mouseClicked(xx,yy,button);
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(code==GLFW.GLFW_KEY_R){turn();minecraft.setScreen(new Standing(this,realm));return true;}
        if(code==GLFW.GLFW_KEY_Y&&Chronicle.current!=null&&!Chronicle.current.outworks.plans.isEmpty()){
            turn();minecraft.setScreen(new YardBook(this));return true;
        }
        if(code==GLFW.GLFW_KEY_G&&Chronicle.current!=null&&!Chronicle.current.convoys.lanes.isEmpty()){
            turn();minecraft.setScreen(new TradeRoads(this));return true;
        }
        if(key.matches(code,scan)){onClose();return true;}
        if(mode==1&&code==GLFW.GLFW_KEY_H){RoyalBook.history(this,realm);return true;}
        switch(code){
          case GLFW.GLFW_KEY_TAB->back();
          case GLFW.GLFW_KEY_4->council();
          case GLFW.GLFW_KEY_LEFT->select(realm-1);
          case GLFW.GLFW_KEY_RIGHT->select(realm+1);
          case GLFW.GLFW_KEY_ENTER->{
              // A new order report can precede the next rendered frame.
              orient(Chronicle.current);
              if(place>0)guide(place);
          }
          case GLFW.GLFW_KEY_1,GLFW.GLFW_KEY_2,GLFW.GLFW_KEY_3->{mode=code-GLFW.GLFW_KEY_1;confirm=0;turn();}
          default->{return super.keyPressed(code,scan,mods);}
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double d){
        if(mode==1){offset=Math.max(0,offset+(d>0?-3:3));orient(Chronicle.current);}
        else select(realm+(d>0?-1:1));return true;
    }
}
