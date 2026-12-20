package realm.kingdoms.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import java.util.*;
import static realm.kingdoms.client.Compass.*;
import static realm.kingdoms.client.DeskText.ui;
import static realm.kingdoms.client.FrontierBook.*;
import static realm.kingdoms.Decree.Action.*;

/** The royal desk uses the same live report and scale as the frontier atlas. */
public final class Council extends Screen {
    private record Button(int x,int y,int w,int h,Runnable click){}
    private final List<Button> buttons=new ArrayList<>();
    private final Screen back;
    private int house,town,person,ox,oy,mx,my,tab,confirm;
    private static final int LEVY=50,SUPPORT_GRAIN=20;
    private int focus=-1;
    private boolean enterHeld;
    private DeskText ink;
    private record Review(Decree request,String action,String terms){}
    private Review pending;
    private String confirmation="";
    private int units=20,recipient;
    private float scale;
    private String tip="";

    Council(Screen back,int realm,int place){this(back,realm,place,0,0);}
    Council(Screen back,int realm,int place,int member,int initialTab){
        super(Component.literal(ui("court.title")));
        this.back=back;house=realm;town=place;person=member;tab=initialTab;
    }
    static void openFull(int realm,int place,int member,int initialTab){
        turn();
        Minecraft.getInstance().setScreen(new Council(null,realm,place,member,initialTab));
    }
    public static void openFor(int realm,UUID entityId){
        var m=Chronicle.current;
        if(m==null||realm<0||realm>=m.realms.length)return;
        Peerage.Noble found=null;
        for(var n:m.realms[realm].peers.members)if(n.identity().equals(entityId)){found=n;break;}
        if(found==null)return;
        turn();
        Minecraft.getInstance().setScreen(new NobleDrawer(realm,found.id));
    }
    @Override protected void init(){
        scale=Math.min(2.65f,Math.min((width-8)/(float)W,(height-8)/(float)H));
        ox=Math.round((width-W*scale)/2);oy=Math.round((height-H*scale)/2);
        buttons.clear();focus=-1;pending=null;enterHeld=false;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){if(confirm>0&&--confirm==0)pending=null;}
    private void choose(int h){house=Math.floorMod(h,8);town=person=0;pending=null;}
    private void select(int id){town=id;pending=null;}
    private boolean allowed(){return house==Crown.HOME&&Chronicle.owner;}
    private String balance(Expanse.Stores s){return ui("balance",s.grain,s.wood,s.stone,s.treasury);}
    private String attitude(Peerage.Noble n){return ui("court.attitude",n.loyalty,n.trust,n.fear);}
    private String traits(Peerage.Noble n){return ui("court.traits",n.ambition(),n.mercy(),n.greed(),n.courage(),n.honour());}
    private String office(Expanse m,Peerage.Noble n){
        var peers=m.realms[n.house()].peers;
        if(n.id==peers.ruler)return ui("court.king");
        var fief=m.fief(n.id);
        boolean regent=n.id==peers.line.regent;
        if(fief==null)return ui(regent?"court.acting":"court.candidate");
        return (regent?ui("court.acting")+" · ":"")+ui("court.estate",fief.name);
    }
    private String governor(Expanse m,Expanse.Town t){
        return t.lord==0?ui("court.direct"):ui("court.lord",m.realms[t.occupier].peers.find(t.lord).name());
    }
    private String sovereign(Peerage peers){
        if(house==Crown.HOME)return ui("court.rules",RoyalText.player()+" · "+ui("court.host"));
        if(peers.ruler!=0)return ui("court.rules",peers.find(peers.ruler).name());
        return peers.line.regent==0?ui("court.regency"):ui("court.regent",peers.find(peers.line.regent).name());
    }
    // Translate server-side status reasons into natural human prose for both Chinese and English.
    static String humanize(String s){
        return switch(s){
            case "人选不在本国名册"->RoyalText.words("这位不在本国名册里","Not on this roster");
            case "已在位"->RoyalText.words("已经在位了","Already reigning");
            case "忠诚不足 30"->RoyalText.words("忠诚太低（需要至少 30）","Loyalty below 30");
            case "仍在公开抗命"->RoyalText.words("正在抗命中，无法指定","Still in open defiance");
            case "继承名册有变"->RoyalText.words("王廷人员有变动，请重新查看","Succession roster changed");
            case "当前无权指定"->RoyalText.words("只有本国国王能指定继承人","Cannot name an heir now");
            case "已是当前指定"->RoyalText.words("已经是当前继承人了","Already designated");
            case "限本国已落营边镇"->RoyalText.words("得先在地图上建成边镇才行","Requires a settled town");
            case "情形有变，请重新核对"->RoyalText.words("领地情况刚变了，请再点一次确认","Conditions changed. Review again");
            case "无效的调拨额"->RoyalText.words("调拨数量不对","Invalid supply amount");
            case "直辖地材料已由王库负担"->RoyalText.words("国王直管领地直接花国库，不用额外拨木材石料","Crown already funds direct towns");
            case "已有救济在途"->RoyalText.words("上一批救济已经在路上了","Relief is already en route");
            case "王库不足"->RoyalText.words("国库里存货不够","Insufficient royal stores");
            case "无在途救济"->RoyalText.words("当前没有在路上的救济车队","No relief en route");
            case "援粮由友邻承运"->RoyalText.words("这批援粮是邻镇发出的","Another town is carrying this grain");
            case "王库无处收回余货"->RoyalText.words("国库装不下了，暂时收不回来","Royal stores are full");
            case "请愿已变，毋须复议"->RoyalText.words("对方请愿已经解决了","The petition has already changed");
            case "直辖地不纳贡"->RoyalText.words("这是你直管的城，不用自己给自己交税","Direct towns owe no tribute");
            case "请先裁定当前征令"->RoyalText.words("先批复手里那封征粮回信吧","Resolve the open levy first");
            case "已免征"->RoyalText.words("已经免过税了","Already exempt");
            case "无应征粮"->RoyalText.words("眼下不欠粮","No grain due");
            case "叛乱中，暂缓征调"->RoyalText.words("正在平叛中，暂时不能征调","Suspended during revolt");
            case "无效的征粮额"->RoyalText.words("征粮数额不对","Invalid levy");
            case "当前定额"->RoyalText.words("已经是这个税率了","Already at this rate");
            case "叛乱中，暂缓任免"->RoyalText.words("正在平叛中，暂缓任免领主","Appointments paused during revolt");
            case "当前已在任"->RoyalText.words("已经在管这座城了","Already governing here");
            case "须选本国无封地的候选人"->RoyalText.words("请选一位还没分封领地的将领","Choose a candidate without a fief");
            case "王库不足以承担首次拨款"->RoyalText.words("国库物资不够给新领主发启动资金","Not enough stores for startup grant");
            case "余资归王库，溢出暂存本地"->RoyalText.words("收回后余粮归国库，装不下的留在城里","Surplus returns to Crown; extra stays local");
            case "沿用地方库存，不再拨款"->RoyalText.words("换任直接接手城里现存物资，不花国库钱","Keeps local stores; no extra grant");
            case "余资归王库，溢出暂存本地。撤换将损 12 民心"->RoyalText.words("收回后余资归国库，但撤换爱戴的领主会掉 12 民心","Returns surplus, but replacing costs 12 morale");
            case "沿用地方库存，不再拨款。撤换将损 12 民心"->RoyalText.words("沿用地方库存，但撤换爱戴的领主会掉 12 民心","Keeps local stores; replacing costs 12 morale");
            case "拨粮 20"->RoyalText.words("送 20 粮食","Send 20 grain");
            case "拨木 20"->RoyalText.words("送 20 木材","Send 20 wood");
            case "拨石 20"->RoyalText.words("送 20 石料","Send 20 stone");
            case "请愿已经失效"->RoyalText.words("这份请愿已经过期了","Petition expired");
            case "上一道王令尚未结案"->RoyalText.words("先等上一道命令办完吧","Wait for the current order to finish");
            case "叛乱中暂缓发令"->RoyalText.words("正在平叛中，先稳住局面再发令","Orders paused during revolt");
            case "仅向封地征粮 50"->RoyalText.words("只能向分封出去的领主征粮 50","Only fiefs can be levied 50 grain");
            case "请先处理原欠与在途贡赋"->RoyalText.words("先结清之前的欠粮或等在途粮车送到","Wait for current tribute first");
            case "仍在免征期"->RoyalText.words("这座城还在免税期内","Town is currently tax-exempt");
            case "需另一座可接收救济的本国边镇"->RoyalText.words("需要选另一座能收粮的本国城镇","Choose another town to receive aid");
            case "每次限一岗"->RoyalText.words("每次只能抽调一处岗哨","One post at a time");
            case "已有服役者"->RoyalText.words("已经抽调过一队人马在王城值守了","A guard is already serving");
            case "需先实地建成岗哨"->RoyalText.words("得先实地建起岗哨才能抽调守卫","Build a guard post on site first");
            case "围城中不得调离"->RoyalText.words("城池正在被围攻，守军走不开","Cannot leave during a siege");
            case "未知发展方向"->RoyalText.words("发展方向不对","Unknown priority");
            case "无效王令"->RoyalText.words("这道命令当前用不了","Invalid order");
            case "遵命"->RoyalText.words("愿意遵命","Agreed");
            case "部分履行"->RoyalText.words("请求少交一点","Partial offer");
            case "请缓征"->RoyalText.words("请求宽限几日","Asks to defer");
            case "请重议"->RoyalText.words("请求重新商议","Asks to review");
            case "拒绝"->RoyalText.words("婉言谢绝","Refused");
            case "公开抗命"->RoyalText.words("公然抗命","Open defiance");
            case "不再信任王室，不肯交出余量"->RoyalText.words("对你心存疑虑，不愿交出余粮","No longer trusts the Crown");
            case "民心与忠诚不足，拒绝出资"->RoyalText.words("城里民心与忠诚太低，拒绝交粮","Low morale and loyalty");
            case "留足生计后仍有余量"->RoyalText.words("留够百姓口粮后还有余粮可交","Has grain to spare after rations");
            case "仓中已空，请待下次收成"->RoyalText.words("粮仓见底了，等下次收成再说","Granary is empty until harvest");
            case "自治"->RoyalText.words("自由发展","Auto");
            case "务农"->RoyalText.words("重点种田","Farm");
            case "通商"->RoyalText.words("重点通商","Trade");
            case "防务"->RoyalText.words("加强城防","Defend");
            case "城里安稳，眼下没有急事"->RoyalText.words("城里一切安稳，眼下没有急事","All quiet — no petitions");
            case "镇民申诉 · 征粮已影响口粮"->RoyalText.words("百姓告状：征粮太重，快吃不上饭了","Townsfolk appeal: levy cut into rations");
            case "缺粮，请求赈济"->RoyalText.words("城里缺粮，请求王城拉一把","Short on food — asking for grain");
            case "工程缺木，请求调拨"->RoyalText.words("建城缺木头，请求调拨一批","Short on timber for building");
            case "工程缺石，请求调拨"->RoyalText.words("建城缺石料，请求调拨一批","Short on stone for building");
            case "工地暂停"->RoyalText.words("工地暂停施工","Work halted");
            case "粮仓不足"->RoyalText.words("粮仓快装满了","Granary full");
            case "金库不足"->RoyalText.words("金库快装满了","Treasury full");
            case "民心已满"->RoyalText.words("百姓民心已满","Morale at maximum");
            case "须先建成农庄"->RoyalText.words("得先升到「农庄」再说","Upgrade to Farm first");
            case "须先建成村镇"->RoyalText.words("得先升到「村镇」再说","Upgrade to Town first");
            case "须先建成关寨"->RoyalText.words("得先升到「关寨」再说","Upgrade to Fort first");
            case "需木 4"->RoyalText.words("需要 4 份木材","Needs 4 wood");
            case "须备粮 10"->RoyalText.words("至少要备 10 份粮食","Needs 10 grain");
            case "需木石各 4"->RoyalText.words("需要木材和石料各 4 份","Needs 4 wood & 4 stone");
            case "下一轮送达"->RoyalText.words("下一轮就会送到","Arrives next watch");
            case "王室直辖"->RoyalText.words("国王直管","Direct rule");
            case "愿遵王命"->RoyalText.words("愿意听从调遣","Ready to obey");
            case "王室无信，难再听令"->RoyalText.words("对你已失去信任，不愿听令","Lost trust in the Crown");
            case "当地不稳，请准留守"->RoyalText.words("城里不太平，请求留守本地","Unrest at home — asks to stay");
            case "存粮未足，请先务农"->RoyalText.words("存粮不够，得先种田稳住口粮","Grain is tight — farm first");
            case "应召者阵亡 · 原岗待补"->RoyalText.words("来援的守卫阵亡了，原岗空缺","Guard fell in battle; post vacant");
            case "役毕，待回原岗"->RoyalText.words("值守期满，正在回程","Duty done; heading home");
            default->s;
        };
    }
    private String label(String s){return humanize(s);}
    private void line(GuiGraphics g,String s,int x,int y,int w,int color){ink.left(g,s,x,y,w,color);}
    private void button(GuiGraphics g,int x,int y,int w,String text,boolean selected,Runnable click){
        button(g,x,y,w,text,OakTheme.Tone.OAK,selected,click);
    }
    private void button(GuiGraphics g,int x,int y,int w,String text,OakTheme.Tone tone,boolean selected,Runnable click){
        boolean hot=in(mx,my,x,y,w,16),disabled=click==null;
        int fg=OakTheme.bevelButton(g,x,y,w,16,tone,hot,selected,!disabled);
        ink.mid(g,(disabled?"× ":"")+text,x+w/2,y+4,w-6,fg);
        buttons.add(new Button(x,y,w,16,click));
    }
    private void header(GuiGraphics g,Expanse m,Expanse.Realm r){
        line(g,RoyalText.words("内政 · ","Court · ")+RoyalText.realm(house),15,21,136,OakTheme.crestInk(house));
        for(int i=0;i<8;i++){
            int h=i,x=154+i*26;
            boolean hot=in(mx,my,x,12,24,25);
            OakTheme.card(g,x,12,24,25,h==house?OakTheme.VELLUM_SEL:hot?OakTheme.VELLUM_HOVER:OakTheme.VELLUM_CARD,
                h==house?OakTheme.COPPER_DARK:hot?OakTheme.COPPER:OakTheme.BORDER_WARM);
            art(g,FLAGS[h],x+4,14,16,20,32,40);
            if(hot)tip=AtlasNames.realm(h);
            buttons.add(new Button(x,12,24,25,()->choose(h)));
        }
        button(g,396,16,76,ui("court.back"),OakTheme.Tone.OAK,false,this::back);
        if(in(mx,my,396,16,76,16))tip=AtlasNames.tr("close",key.getTranslatedKeyMessage().getString());
        line(g,ui("court.capital",AtlasNames.capital(house)),16,47,182,OakTheme.INK);
        line(g,sovereign(r.peers),209,47,259,OakTheme.INK_GOLD);
        int urgent=house==Crown.HOME?OakTheme.urgentCount(m):0;
        for(int i=0;i<5;i++){
            int section=i,tx=208+53*i;
            boolean hot=in(mx,my,tx,61,49,17);
            int fg=OakTheme.tab(g,tx,61,49,17,tab==i,hot);
            ink.mid(g,ui("court.tab."+i),tx+24,66,44,fg);
            if(i==3&&urgent>0)OakTheme.alertBadge(g,font,tx+41,58,urgent);
            buttons.add(new Button(tx,61,49,17,()->{tab=section;pending=null;}));
        }
    }
    private void lands(GuiGraphics g,Expanse m,Expanse.Realm r){
        var list=m.towns.stream().filter(t->t.occupier==house&&t.stage>=1).toList();
        int i=list.indexOf(m.town(town));
        if(i<0){town=list.isEmpty()?0:list.get(0).id;i=0;}
        int first=i/5*5;
        OakTheme.card(g,12,62,181,191,OakTheme.VELLUM_RECESS,OakTheme.BORDER_DARK);
        OakTheme.card(g,17,67,171,30,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        line(g,ui(allowed()?"court.owner":"court.view"),22,71,161,OakTheme.INK_GOLD);
        line(g,balance(r),22,84,161,OakTheme.INK);
        if(in(mx,my,17,67,171,30))tip=ui("court.stores")+"\n"+balance(r);
        button(g,19,100,81,ui("court.dynasty"),OakTheme.Tone.OAK,false,()->RoyalBook.throne(this,house));
        button(g,104,100,81,ui("court.diplomacy"),OakTheme.Tone.OAK,false,()->RoyalBook.treaties(this,house));
        line(g,ui("court.towns",list.size()),20,121,80,OakTheme.INK_GOLD);
        if(list.size()>5){
            int next=first+5<list.size()?first+5:0;
            button(g,122,117,62,ui("court.more"),OakTheme.Tone.CREAM,false,()->select(list.get(next).id));
        }
        if(list.isEmpty())line(g,ui("court.none"),20,146,164,OakTheme.INK_MUTE);
        for(int j=first;j<Math.min(first+5,list.size());j++){
            var t=list.get(j);
            boolean waiting=t.writ!=null&&t.writ.state==Writ.State.PETITION||Petition.current(m,t)!=Petition.NONE;
            button(g,19,136+(j-first)*18,166,(waiting?"! ":"")+t.name+" · "+governor(m,t),
                waiting?OakTheme.Tone.CRIMSON:OakTheme.Tone.CREAM,t.id==town,()->select(t.id));
        }
        if(town!=0)button(g,19,230,166,ui(target==128+town?"court.cancel":"court.track"),
            target==128+town?OakTheme.Tone.COPPER:OakTheme.Tone.SKY,target==128+town,()->{
            if(back instanceof FrontierBook atlas)atlas.guide(town);
            else{target=target==128+town?-1:128+town;turn();}
        });
    }
    private void roster(GuiGraphics g,Expanse m,Peerage peers){
        var selected=peers.find(person);
        if(selected==null&&!peers.members.isEmpty()){selected=peers.members.get(0);person=selected.id;}
        int i=0;
        for(var n:peers.members){
            int x=208+(i%2)*131,y=84+(i/2)*19;i++;
            button(g,x,y,126,n.name()+" · "+office(m,n),OakTheme.Tone.CREAM,n.id==person,()->person=n.id);
        }
        if(selected!=null){
            OakTheme.card(g,206,164,266,80,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
            var t=m.fief(selected.id);
            String seat=t==null?AtlasNames.capital(house):t.name;
            line(g,ui("court.seat",selected.name(),office(m,selected),seat),212,169,254,OakTheme.INK_GOLD);
            line(g,OakTheme.personalityLine(selected)+"  ·  "+traits(selected),212,182,254,OakTheme.INK_SOFT);
            if(selected.id!=peers.ruler){
                line(g,RoyalText.words("忠","L"),212,196,12,OakTheme.INK_SOFT);
                OakTheme.pixelBar(g,224,196,52,7,selected.loyalty,100,6,OakTheme.BAR_GOLD,OakTheme.BAR_GOLD_HI);
                line(g,""+selected.loyalty,279,196,18,OakTheme.INK);
                line(g,RoyalText.words("信","T"),299,196,12,OakTheme.INK_SOFT);
                OakTheme.pixelBar(g,311,196,52,7,selected.trust,100,6,OakTheme.BAR_GREEN,OakTheme.BAR_GREEN_HI);
                line(g,""+selected.trust,366,196,18,OakTheme.INK);
                line(g,RoyalText.words("惧","F"),386,196,12,OakTheme.INK_SOFT);
                OakTheme.pixelBar(g,398,196,52,7,selected.fear,100,6,OakTheme.BAR_RED,OakTheme.BAR_RED_HI);
                line(g,""+selected.fear,453,196,18,OakTheme.INK);
            }else line(g,ui("court.powers"),212,196,254,OakTheme.INK_EMERALD);
            line(g,selected.memories.isEmpty()?ui("court.memories"):selected.recall(),212,211,254,OakTheme.INK_MUTE);
            if(in(mx,my,212,208,254,14)&&!selected.memories.isEmpty())
                tip=String.join("\n",selected.memories.stream().map(Peerage.Memory::describe).toList());
            var seatTown=t==null?m.town(town):t;
            if(selected.id!=peers.ruler&&seatTown!=null){
                int stock=m.stores(seatTown).grain;
                var reply=selected.answer(LEVY,stock,seatTown.provision(),seatTown.order,0,false);
                line(g,ui("court.trial",LEVY,label(reply.answer().label),label(reply.reason())),212,228,254,OakTheme.INK);
                if(in(mx,my,212,225,254,16))tip=ui("court.trial.tip",seatTown.name,stock)+"\n"+label(reply.reason());
            }else line(g,ui("court.duties"),212,228,254,OakTheme.INK_SOFT);
        }
    }
    private void succession(GuiGraphics g,Expanse m,Peerage peers){
        var history=peers.line;
        var heir=peers.find(history.heir);
        String who=heir==null?ui("court.undecided"):heir.name()+" · "+office(m,heir);
        line(g,ui("court.heir",who),208,86,260,OakTheme.INK_GOLD);
        int i=0;
        for(var n:peers.members)if(n.id!=peers.ruler){
            String reason=Succession.ineligible(m,house,n.id);
            int x=208+(i%3)*88,y=101+(i/3)*19;i++;
            button(g,x,y,84,n.name()+(reason.isEmpty()?"":" ×"),OakTheme.Tone.CREAM,person==n.id,()->{person=n.id;pending=null;});
            if(in(mx,my,x,y,84,16))tip=office(m,n)+" · "+attitude(n)+"\n"+(reason.isEmpty()?ui("court.eligible"):label(reason));
        }
        if(peers.find(person)==null||person==peers.ruler)person=history.heir;
        String qualification=person==0?ui("court.select"):Succession.ineligible(m,house,person);
        line(g,qualification.isEmpty()?ui("court.eligible")+" · "+peers.find(person).name():label(qualification),208,146,260,
            qualification.isEmpty()?OakTheme.INK_EMERALD:OakTheme.INK_SOFT);
        if(allowed()){
            var select=Decree.designate(m,house,person);
            command(g,208,161,126,ui("court.nominate"),OakTheme.Tone.EMERALD,select,person==0?ui("court.select"):select.refusal(m,house));
            var revoke=Decree.designate(m,house,0);
            command(g,342,161,126,ui("court.revoke"),OakTheme.Tone.OAK,revoke,revoke.refusal(m,house));
        }else line(g,ui("court.vote"),208,164,260,OakTheme.INK_MUTE);
        line(g,history.report.isEmpty()?ui("court.no.change"):history.report,208,186,260,OakTheme.INK);
        line(g,ui("court.qualify"),208,202,260,OakTheme.INK_SOFT);
        line(g,ui(house==0?"court.player":"court.fallback"),208,217,260,OakTheme.INK_GOLD);
        line(g,ui("court.keep"),208,232,260,OakTheme.INK_MUTE);
    }
    private String terms(Expanse m,Expanse.Town t,int who){
        return t.lord==0?ui("court.endow",Manors.endowment(t,1),Manors.endowment(t,2),Manors.endowment(t,3)):
            label(Manors.terms(m,t,who));
    }
    private Review review(Expanse m,Decree request,String caption){
        var t=m.town(request.town());
        String place=t==null?AtlasNames.badge(house):t.name;
        String cost="";
        switch(request.action()){
            case APPOINT,NOMINATE->{
                if(request.choice()!=0)caption+=" · "+m.realms[house].peers.find(request.choice()).name();
                if(t!=null)cost=terms(m,t,request.choice());
            }
            case AID->caption=ui("court.dispatch",caption);
            case SUPPORT->caption+=" → "+m.town(request.choice()).name;
            case RECALL->{
                var aid=t.accounts.aid;
                caption+=" · "+ui("goods."+aid.job)+" "+aid.remaining();
            }
            case WAIVE->caption+=" · "+ui("goods.1")+" "+t.accounts.owed;
            default->{}
        }
        return new Review(request,ui("court.verify",place,caption),cost);
    }
    private void command(GuiGraphics g,int x,int y,int w,String label,Decree request,String reason){
        command(g,x,y,w,label,OakTheme.Tone.OAK,request,reason);
    }
    private void command(GuiGraphics g,int x,int y,int w,String label,OakTheme.Tone tone,Decree request,String reason){
        if(!reason.isEmpty()){
            button(g,x,y,w,label,tone,false,null);
            if(in(mx,my,x,y,w,16))tip=label+" · "+label(reason);
            return;
        }
        var report=Chronicle.current;
        var quote=review(report,request,label);
        boolean second=quote.equals(pending);
        if(second)confirmation=quote.action;
        button(g,x,y,w,second&&w>=82?ui("court.confirm")+" "+label:label,second?OakTheme.Tone.COPPER:tone,second,()->{
            if(report!=Chronicle.current){pending=null;return;}
            if(second&&quote.equals(pending)&&allowed()){Chronicle.issue(request);pending=null;}
            else{pending=quote;confirm=240;}
        });
    }
    private void order(GuiGraphics g,int x,int y,int w,String label,Expanse m,Expanse.Town t,Decree.Action act,int choice,int amount){
        order(g,x,y,w,label,OakTheme.Tone.OAK,m,t,act,choice,amount);
    }
    private void order(GuiGraphics g,int x,int y,int w,String label,OakTheme.Tone tone,Expanse m,Expanse.Town t,Decree.Action act,int choice,int amount){
        var request=Decree.request(m,t,act,choice,amount);
        command(g,x,y,w,label,tone,request,allowed()?request.refusal(m,house):ui("court.refuse"));
    }
    private void manor(GuiGraphics g,Expanse m,Expanse.Town t){
        OakTheme.card(g,205,83,268,61,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        String how=ui(t.lord==0?"court.royal":"court.local");
        line(g,ui("court.order",t.name,governor(m,t),t.order),210,87,258,OakTheme.INK_GOLD);
        line(g,how,210,101,258,OakTheme.INK_SOFT);
        line(g,ui(t.lord==0?"court.treasury":"court.stock")+"  "+balance(m.stores(t)),210,115,258,OakTheme.INK_EMERALD);
        if(t.lord==0&&!t.local.empty())
            line(g,ui("court.held")+"  "+balance(t.local),210,129,258,OakTheme.INK_MUTE);
        else line(g,ui("court.safe"),210,129,258,OakTheme.INK_MUTE);
        if(!allowed())return;
        int i=0;
        for(var n:m.realms[house].peers.members)if(m.candidate(house,n.id)){
            int x=208+(i%3)*88,y=149+(i/3)*19;i++;
            button(g,x,y,84,n.name(),OakTheme.Tone.CREAM,person==n.id,()->{person=n.id;pending=null;});
            if(in(mx,my,x,y,84,16))tip=OakTheme.personalityLine(n)+"\n"+traits(n)+"\n"+attitude(n);
        }
        var candidate=m.candidate(house,person)?m.realms[house].peers.find(person):null;
        line(g,candidate==null?ui("court.choose"):candidate.name()+" · "+attitude(candidate),208,191,260,OakTheme.INK);
        int who=pending!=null&&pending.request.town()==t.id?pending.request.choice():candidate==null?0:person;
        line(g,terms(m,t,who),208,207,260,Manors.popular(m,t)?OakTheme.INK_CRIMSON:OakTheme.INK_SOFT);
        command(g,208,228,126,ui(t.lord==0?"court.grant":"court.replace"),OakTheme.Tone.EMERALD,Decree.request(m,t,APPOINT,person,0),
                candidate==null?ui("court.select"):Manors.refusal(m,house,t,person));
        if(t.lord!=0)order(g,342,228,126,ui("court.reclaim"),OakTheme.Tone.CRIMSON,m,t,APPOINT,0,0);
    }
    private String endpoint(Expanse m,Accounts.Shipment s,int town){
        return town==0?AtlasNames.badge(s.house)+" "+ui("court.treasury"):m.town(town).name;
    }
    private void receipt(GuiGraphics g,Expanse m,int y,Accounts.Shipment s,String name){
        if(s==null){line(g,name+" · "+ui("court.absent"),208,y,260,OakTheme.INK_MUTE);return;}
        String route=endpoint(m,s,s.from)+" → "+endpoint(m,s,s.to)+" · "+ui("goods."+s.job)+" "+s.amount;
        String status=s.moving()?(m.turn<s.due?ui("court.transit",s.due-m.turn):ui("court.hold",s.remaining())):
            ui(s.returned+s.lost>0?"court.stopped":"court.settled");
        String progress=ui("court.received",s.received)+" · "+status;
        if(s.returned>0)progress+=" · "+ui("court.returned",s.returned);
        if(s.lost>0)progress+=" · "+ui("court.lost",s.lost);
        line(g,name+" "+route+" · "+progress,208,y,260,s.moving()?OakTheme.INK_GOLD:OakTheme.INK_EMERALD);
        if(in(mx,my,208,y-2,260,13))tip=route+" · "+ui("court.sent",s.sent)+"\n"+progress;
    }
    private void accounts(GuiGraphics g,Expanse m,Expanse.Town t){
        var a=t.accounts;
        line(g,t.name+" · "+(t.lord==0?ui("court.direct"):balance(t.local)),208,85,260,OakTheme.INK_GOLD);
        if(t.lord!=0){
            String time=m.turn<a.exempt?ui("court.until",a.exempt):ui("court.next",Math.max(0,a.next-m.turn));
            line(g,ui("court.tax",a.rate,a.owed,t.provision(),time),208,99,260,OakTheme.INK);
            int i=0;
            for(int amount:new int[]{0,10,20,50})
                order(g,208+43*i++,113,41,ui("court.levy",amount),OakTheme.Tone.CREAM,m,t,RATE,0,amount);
            order(g,380,113,42,ui("court.waive"),OakTheme.Tone.EMERALD,m,t,WAIVE,0,0);
            order(g,425,113,43,ui("court.defer"),OakTheme.Tone.OAK,m,t,DEFER,0,0);
            line(g,a.notice.isEmpty()?ui("court.policy",Expanse.DAY):a.notice,208,135,260,OakTheme.INK_SOFT);
        }else{
            line(g,ui("court.direct.tax"),208,104,260,OakTheme.INK);
            line(g,ui("court.direct.aid"),208,123,260,OakTheme.INK_SOFT);
        }
        line(g,ui("court.send"),208,154,130,OakTheme.INK);
        for(int i=0;i<3;i++){
            int n=i==0?10:i==1?20:50;
            button(g,341+43*i,150,41,""+n,OakTheme.Tone.CREAM,n==units,()->{units=n;pending=null;});
        }
        for(int job=1;job<=4;job++)order(g,208+(job-1)*50,172,48,ui("goods."+job)+" "+units,OakTheme.Tone.OAK,m,t,AID,job,units);
        order(g,408,172,60,ui("court.recall"),OakTheme.Tone.CREAM,m,t,RECALL,0,0);
        receipt(g,m,196,a.tax,ui("court.tribute"));
        receipt(g,m,211,a.aid,ui("court.aid"));
        line(g,ui("court.hint"),208,233,260,OakTheme.INK_MUTE);
    }
    private String summary(Expanse m,Writ w){
        String subject=switch(w.action){
            case DEMAND->ui("court.demand",w.amount);
            case SUPPORT->ui("court.support",w.amount)+" → "+m.town(w.choice).name;
            case CALL->ui("court.call");
            case FOCUS->label(Development.values()[w.choice].label);
            default->w.subject(m);
        };
        return subject+" · "+ui("court.writ."+w.state)+(w.reply==null?"":" · "+label(w.reply.label));
    }
    private String service(Expanse m,Service s){
        if(s==null)return ui("court.duty");
        if(s.lost||!s.away)return label(s.status(m.turn));
        return ui("court.officer",s.post+1)+" · "+(m.turn<s.until?ui("turns",s.until-m.turn):ui("court.wait"));
    }
    private void orders(GuiGraphics g,Expanse m,Expanse.Town t){
        var w=t.writ;
        boolean hearing=w!=null&&w.state==Writ.State.PETITION;
        if(hearing)OakTheme.card(g,205,82,268,61,OakTheme.VELLUM_WARN,OakTheme.INK_CRIMSON);
        else OakTheme.card(g,205,82,268,61,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        String brief=w==null?ui("court.idle"):summary(m,w);
        if(m.turn<t.defiantUntil)brief+=" · "+ui("court.defy",t.defiantUntil-m.turn);
        line(g,t.name+" · "+brief,209,86,260,hearing?OakTheme.INK_CRIMSON:OakTheme.INK_GOLD);
        line(g,w==null?ui("court.delivery"):(w.reply==null?"":ui("court.reply")+" · ")+label(w.reason),209,99,260,OakTheme.INK);
        String progress=w==null?ui("court.options"):w.progress();
        if(w!=null&&w.state==Writ.State.ROAD)progress=ui("court.incoming",w.completed,w.proposed)+" · "+w.result;
        line(g,progress,209,111,260,hearing?OakTheme.INK_CRIMSON:OakTheme.INK_EMERALD);
        if(hearing){
            order(g,209,124,126,ui("court.allow"),OakTheme.Tone.EMERALD,m,t,ALLOW,0,0);
            order(g,342,124,126,ui("court.insist"),OakTheme.Tone.CRIMSON,m,t,INSIST,0,0);
        }else{
            var others=m.towns.stream().filter(z->z.occupier==house&&z.stage>0&&z!=t).toList();
            int i=others.indexOf(m.town(recipient));
            if(i<0)recipient=others.isEmpty()?0:others.get(0).id;
            order(g,209,124,56,ui("court.demand",LEVY),OakTheme.Tone.OAK,m,t,DEMAND,0,LEVY);
            order(g,268,124,52,ui("court.call"),OakTheme.Tone.OAK,m,t,CALL,0,0);
            order(g,323,124,59,ui("court.support",SUPPORT_GRAIN),OakTheme.Tone.EMERALD,m,t,SUPPORT,recipient,SUPPORT_GRAIN);
            if(recipient>0){
                int next=others.get((Math.max(i,0)+1)%others.size()).id;
                button(g,385,124,83,"→ "+m.town(recipient).name,OakTheme.Tone.CREAM,false,()->{recipient=next;pending=null;});
                if(in(mx,my,385,124,83,16))tip=ui("court.recipient");
            }
        }
        int i=0;
        for(var d:Development.values())order(g,208+i++*66,146,62,label(d.label),OakTheme.Tone.CREAM,m,t,FOCUS,d.ordinal(),0);
        var job=t.focus==Development.AUTO?t.project:t.focus;
        String held=job.obstacle(m,t);
        line(g,label(t.focus.label)+" · "+(job==Development.AUTO?ui("court.daily"):label(job.label)+" "+t.progressLocal+"/3")+
            "  "+(held.isEmpty()?t.lastJob:label(held)),208,166,260,OakTheme.INK_SOFT);
        var plea=Petition.current(m,t);
        String source=plea==Petition.APPEAL||plea==Petition.NONE?"":ui(t.lord==0?"court.people":"court.noble")+" · ";
        String request=hearing&&plea==Petition.NONE?ui("court.other"):source+label(plea.text);
        line(g,request+"   "+ui("court.reserve",m.stores(t).grain,t.provision()),208,181,260,plea==Petition.NONE?OakTheme.INK_MUTE:OakTheme.INK_CRIMSON);
        if(plea!=Petition.NONE){
            String remedy=plea.remedy(t);
            String offer=remedy.equals("免欠粮 "+t.accounts.owed)?RoyalText.words(remedy,"Forgive "+t.accounts.owed+" grain"):label(remedy);
            order(g,208,195,126,ui("court.fields",offer),OakTheme.Tone.EMERALD,m,t,GRANT,plea.ordinal(),0);
            order(g,342,195,126,ui("court.deny"),OakTheme.Tone.CRIMSON,m,t,DENY,plea.ordinal(),0);
        }else line(g,ui("court.review"),208,199,260,OakTheme.INK_MUTE);
        line(g,service(m,t.service),208,217,260,OakTheme.INK);
        line(g,ui("court.wheat"),208,232,260,OakTheme.INK_EMERALD);
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        var m=Chronicle.current;
        if(m==null){onClose();return;}
        var r=m.realms[house];
        var old=focused();
        mx=old==null?(int)((x-ox)/scale):old.x+old.w/2;
        my=old==null?(int)((y-oy)/scale):old.y+old.h/2;
        ink=new DeskText(font,mx,my);buttons.clear();tip=confirmation="";
        renderBackground(g);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        OakTheme.window(g,W,H);
        header(g,m,r);lands(g,m,r);
        if(tab==0)roster(g,m,r.peers);
        else if(tab==4)succession(g,m,r.peers);
        else if(town==0)line(g,ui("court.camp"),208,98,260,OakTheme.INK_SOFT);
        else if(tab==1)manor(g,m,m.town(town));
        else if(tab==2)accounts(g,m,m.town(town));
        else orders(g,m,m.town(town));
        if(confirmation.isEmpty())pending=null;
        line(g,pending==null?ui("court.keys"):confirmation+" ("+((confirm+19)/20)+"s)",208,248,260,pending==null?OakTheme.INK_MUTE:OakTheme.INK_CRIMSON);
        var next=focused();
        if(old!=null&&next!=null&&old.x==next.x&&old.y==next.y){
            g.fill(next.x-2,next.y-1,next.x,next.y+next.h+1,OakTheme.COPPER);
        }else focus=-1;
        ink.tooltip(g,W,H,tip);
        g.pose().popPose();
    }
    private Button focused(){return focus<0||focus>=buttons.size()?null:buttons.get(focus);}
    private void back(){
        realm=house;place=town;
        minecraft.setScreen(back!=null?back:new FrontierBook());
    }
    private void press(Button b){
        if(b!=null&&b.click!=null){turn();b.click.run();}
        else pending=null;
    }
    @Override public void mouseMoved(double x,double y){focus=-1;}
    @Override public boolean mouseClicked(double xx,double yy,int button){
        if(button>1&&key.matchesMouse(button)){onClose();return true;}
        if(button!=0)return false;
        focus=-1;
        int x=(int)((xx-ox)/scale),y=(int)((yy-oy)/scale);
        for(var b:buttons)if(in(x,y,b.x,b.y,b.w,b.h)){press(b);return true;}
        pending=null;
        return false;
    }
    @Override public boolean keyReleased(int code,int scan,int mods){
        if(code==GLFW.GLFW_KEY_ENTER||code==GLFW.GLFW_KEY_KP_ENTER)enterHeld=false;
        return super.keyReleased(code,scan,mods);
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(key.matches(code,scan)){onClose();return true;}
        switch(code){
            case GLFW.GLFW_KEY_TAB->back();
            case GLFW.GLFW_KEY_ESCAPE,GLFW.GLFW_KEY_4->{if(back!=null)back();else onClose();}
            case GLFW.GLFW_KEY_V->{RoyalBook.throne(this,house);return true;}
            case GLFW.GLFW_KEY_D->{RoyalBook.treaties(this,house);return true;}
            case GLFW.GLFW_KEY_LEFT->{choose(house-1);focus=-1;}
            case GLFW.GLFW_KEY_RIGHT->{choose(house+1);focus=-1;}
            case GLFW.GLFW_KEY_PAGE_UP,GLFW.GLFW_KEY_PAGE_DOWN->{
                tab=Math.floorMod(tab+(code==GLFW.GLFW_KEY_PAGE_UP?-1:1),5);focus=-1;pending=null;
            }
            case GLFW.GLFW_KEY_UP,GLFW.GLFW_KEY_DOWN->{
                if(buttons.isEmpty())return true;
                int step=code==GLFW.GLFW_KEY_UP?-1:1;
                focus=Math.floorMod(focus<0?(step<0?-1:0):focus+step,buttons.size());
                pending=null;
            }
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER->{
                if(!enterHeld){enterHeld=true;press(focused());}
                return true;
            }
            default->{return super.keyPressed(code,scan,mods);}
        }
        turn();return true;
    }
}
