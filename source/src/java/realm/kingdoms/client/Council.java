package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;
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
    private final FrontierBook back;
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

    Council(FrontierBook back,int realm,int place){this(back,realm,place,0,0);}
    private Council(FrontierBook back,int realm,int place,int member,int initialTab){
        super(new TextComponent(ui("court.title")));
        this.back=back;house=realm;town=place;person=member;tab=initialTab;
    }
    public static void openFor(int realm,UUID entityId){
        var m=Chronicle.current;
        if(m==null||realm<0||realm>=m.realms.length)return;
        Peerage.Noble found=null;
        for(var n:m.realms[realm].peers.members)if(n.identity().equals(entityId)){found=n;break;}
        if(found==null)return;
        var fief=m.fief(found.id);
        int initialTab=fief!=null&&(fief.writ!=null&&fief.writ.state==Writ.State.PETITION||
            Petition.current(m,fief)!=Petition.NONE)?3:0;
        turn();
        Minecraft.getInstance().setScreen(new Council(null,realm,fief==null?0:fief.id,found.id,initialTab));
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
    // The existing court returns short reasons, not new eligibility flags. Match only entire labels.
    private String label(String s){
        return RoyalText.words(s,switch(s){
            case "人选不在本国名册"->"Not on this roster";case "已在位"->"Already reigning";
            case "忠诚不足 30"->"Loyalty below 30";case "仍在公开抗命"->"Still in open defiance";
            case "继承名册有变"->"Succession roster changed";case "当前无权指定"->"Cannot name an heir now";
            case "已是当前指定"->"Already designated";case "限本国已落营边镇"->"Requires a settled camp of this realm";
            case "情形有变，请重新核对"->"Conditions changed. Review the order";
            case "无效的调拨额"->"Invalid supply amount";case "直辖地材料已由王库负担"->"The Crown already pays for these goods";
            case "已有救济在途"->"Relief is on the way";case "王库不足"->"Insufficient royal stores";
            case "无在途救济"->"No relief en route";case "援粮由友邻承运"->"Another town is carrying the grain";
            case "王库无处收回余货"->"No room in royal stores for the return";
            case "请愿已变，毋须复议"->"The petition has changed";
            case "直辖地不纳贡"->"Direct holdings owe no tribute";case "请先裁定当前征令"->"Resolve the open levy first";
            case "已免征"->"Already exempt";case "无应征粮"->"No grain due";
            case "叛乱中，暂缓征调"->"Levies suspended during revolt";case "无效的征粮额"->"Invalid levy";
            case "当前定额"->"Current rate";case "叛乱中，暂缓任免"->"Appointments suspended during revolt";
            case "当前已在任"->"Already in office";case "须选本国无封地的候选人"->"Choose a local candidate without a fief";
            case "王库不足以承担首次拨款"->"Insufficient royal stores for the first grant";
            case "余资归王库，溢出暂存本地"->"Royal stores receive the surplus. Excess stays here";
            case "沿用地方库存，不再拨款"->"Local stores retained. No new grant";
            case "余资归王库，溢出暂存本地。撤换将损 12 民心"->"Return surplus to the Crown. Replacing costs 12 morale";
            case "沿用地方库存，不再拨款。撤换将损 12 民心"->"Keep local stores. Replacing costs 12 morale";
            case "拨粮 20"->"Send 20 grain";case "拨木 20"->"Send 20 wood";case "拨石 20"->"Send 20 stone";
            case "请愿已经失效"->"Petition expired";case "上一道王令尚未结案"->"Resolve the last order first";
            case "叛乱中暂缓发令"->"Orders suspended during revolt";
            case "仅向封地征粮 50"->"Levy 50 grain from fiefs only";case "请先处理原欠与在途贡赋"->"Resolve outstanding and travelling tribute first";
            case "仍在免征期"->"Still exempt";case "需另一座可接收救济的本国边镇"->"Choose another town in this realm able to receive aid";
            case "每次限一岗"->"One post at a time";case "已有服役者"->"A guard is already serving";
            case "需先实地建成岗哨"->"Build an actual guard post first";case "围城中不得调离"->"Cannot leave during a siege";
            case "未知发展方向"->"Unknown priority";case "无效王令"->"Invalid order";
            case "遵命"->"Accept";case "部分履行"->"Partial";case "请缓征"->"Defer";case "请重议"->"Review";
            case "拒绝"->"Refuse";case "公开抗命"->"Defy";
            case "不再信任王室，不肯交出余量"->"No trust in the Crown";case "民心与忠诚不足，拒绝出资"->"Low morale and loyalty";
            case "留足生计后仍有余量"->"Enough grain after reserves";case "仓中已空，请待下次收成"->"Empty stores. Wait for the harvest";
            case "自治"->"Autonomy";case "务农"->"Farm";case "通商"->"Trade";case "防务"->"Defend";
            case "暂无待裁事项"->"No petitions";case "镇民申诉 · 征粮已影响口粮"->"Appeal · Levy cut into rations";
            case "缺粮，请求赈济"->"Food shortage";case "工程缺木，请求调拨"->"Timber needed";case "工程缺石，请求调拨"->"Stone needed";
            case "工地暂停"->"Work halted";case "粮仓不足"->"Granary full";case "金库不足"->"Treasury full";case "民心已满"->"Morale at maximum";
            case "须先建成农庄"->"Build a farm first";case "须先建成村镇"->"Build a town first";case "须先建成关寨"->"Build a fort first";
            case "需木 4"->"Need 4 wood";case "须备粮 10"->"Need 10 grain";case "需木石各 4"->"Need 4 wood and 4 stone";
            case "下一轮送达"->"Arrives next turn";case "王室直辖"->"Direct rule";case "愿遵王命"->"Will obey";
            case "王室无信，难再听令"->"The Crown has lost our trust";case "当地不稳，请准留守"->"Unrest here. Let us stay";
            case "存粮未足，请先务农"->"Grain is scarce. Farm first";
            case "应召者阵亡 · 原岗待补"->"Guard lost, post vacant";case "役毕，待回原岗"->"Service complete. Awaiting return";
            default->s;
        });
    }
    private void line(PoseStack g,String s,int x,int y,int w,int color){ink.left(g,s,x,y,w,color);}
    private void button(PoseStack g,int x,int y,int w,String text,boolean selected,Runnable click){
        boolean hot=in(mx,my,x,y,w,16),disabled=click==null;
        box(g,x,y,w,16,selected||hot?GOLD:TAUPE,selected?0xff74452a:hot?0xff35545a:INK);
        ink.mid(g,(disabled?"× ":"")+text,x+w/2,y+4,w-6,disabled?MUTED:selected||hot?GOLD:IVORY);
        buttons.add(new Button(x,y,w,16,click));
    }
    private void header(PoseStack g,Expanse.Realm r){
        line(g,RoyalText.words("王廷  ·  ","Court  ·  ")+RoyalText.realm(house),15,21,136,GOLD);
        for(int i=0;i<8;i++){
            int h=i,x=154+i*26;
            boolean hot=in(mx,my,x,12,24,25);
            box(g,x,12,24,25,h==house||hot?GOLD:TAUPE,h==house?0xff74452a:INK);
            art(g,FLAGS[h],x+4,14,16,20,32,40);
            if(hot)tip=AtlasNames.realm(h);
            buttons.add(new Button(x,12,24,25,()->choose(h)));
        }
        button(g,396,16,76,ui("court.back"),false,this::back);
        if(in(mx,my,396,16,76,16))tip=AtlasNames.tr("close",key.getTranslatedKeyMessage().getString());
        line(g,ui("court.capital",AtlasNames.capital(house)),16,47,182,IVORY);
        line(g,sovereign(r.peers),209,47,259,GOLD);
        for(int i=0;i<5;i++){
            int section=i;
            button(g,208+53*i,62,49,ui("court.tab."+i),tab==i,()->{tab=section;pending=null;});
        }
    }
    private void lands(PoseStack g,Expanse m,Expanse.Realm r){
        var list=m.towns.stream().filter(t->t.occupier==house&&t.stage>=1).toList();
        int i=list.indexOf(m.town(town));
        if(i<0){town=list.isEmpty()?0:list.get(0).id;i=0;}
        int first=i/5*5;
        box(g,12,62,181,191,TAUPE,INK);
        line(g,ui(allowed()?"court.owner":"court.view"),20,71,165,GOLD);
        line(g,balance(r),20,86,166,IVORY);
        if(in(mx,my,20,70,168,28))tip=ui("court.stores")+"\n"+balance(r);
        button(g,19,100,81,ui("court.dynasty"),false,()->RoyalBook.throne(this,house));
        button(g,104,100,81,ui("court.diplomacy"),false,()->RoyalBook.treaties(this,house));
        line(g,ui("court.towns",list.size()),20,121,80,GOLD);
        if(list.size()>5){
            int next=first+5<list.size()?first+5:0;
            button(g,122,117,62,ui("court.more"),false,()->select(list.get(next).id));
        }
        if(list.isEmpty())line(g,ui("court.none"),20,146,164,MUTED);
        for(int j=first;j<Math.min(first+5,list.size());j++){
            var t=list.get(j);
            boolean waiting=t.writ!=null&&t.writ.state==Writ.State.PETITION||Petition.current(m,t)!=Petition.NONE;
            button(g,19,136+(j-first)*18,166,(waiting?"! ":"")+t.name+" · "+governor(m,t),t.id==town,()->select(t.id));
        }
        if(town!=0)button(g,19,230,166,ui(target==128+town?"court.cancel":"court.track"),false,()->{
            if(back!=null)back.guide(town);
            else{target=target==128+town?-1:128+town;turn();}
        });
    }
    private void roster(PoseStack g,Expanse m,Peerage peers){
        var selected=peers.find(person);
        if(selected==null&&!peers.members.isEmpty()){selected=peers.members.get(0);person=selected.id;}
        int i=0;
        for(var n:peers.members){
            int x=208+(i%2)*131,y=86+(i/2)*19;i++;
            button(g,x,y,126,n.name()+" · "+office(m,n),n.id==person,()->person=n.id);
        }
        if(selected!=null){
            var t=m.fief(selected.id);
            String seat=t==null?AtlasNames.capital(house):t.name;
            line(g,ui("court.seat",selected.name(),office(m,selected),seat),208,168,260,IVORY);
            line(g,traits(selected),208,183,260,PALE);
            if(selected.id!=peers.ruler)line(g,attitude(selected),208,198,260,GREEN);
            else line(g,ui("court.powers"),208,198,260,GREEN);
            line(g,selected.memories.isEmpty()?ui("court.memories"):selected.recall(),208,213,260,MUTED);
            if(in(mx,my,208,210,260,14)&&!selected.memories.isEmpty())
                tip=String.join("\n",selected.memories.stream().map(Peerage.Memory::describe).toList());
            var seatTown=t==null?m.town(town):t;
            if(selected.id!=peers.ruler&&seatTown!=null){
                int stock=m.stores(seatTown).grain;
                var reply=selected.answer(LEVY,stock,seatTown.provision(),seatTown.order,0,false);
                line(g,ui("court.trial",LEVY,label(reply.answer().label),label(reply.reason())),208,232,260,IVORY);
                if(in(mx,my,208,228,260,17))tip=ui("court.trial.tip",seatTown.name,stock)+"\n"+label(reply.reason());
            }else line(g,ui("court.duties"),208,232,260,IVORY);
        }
    }
    private void succession(PoseStack g,Expanse m,Peerage peers){
        var history=peers.line;
        var heir=peers.find(history.heir);
        String who=heir==null?ui("court.undecided"):heir.name()+" · "+office(m,heir);
        line(g,ui("court.heir",who),208,86,260,GOLD);
        int i=0;
        for(var n:peers.members)if(n.id!=peers.ruler){
            String reason=Succession.ineligible(m,house,n.id);
            int x=208+(i%3)*88,y=101+(i/3)*19;i++;
            button(g,x,y,84,n.name()+(reason.isEmpty()?"":" ×"),person==n.id,()->{person=n.id;pending=null;});
            if(in(mx,my,x,y,84,16))tip=office(m,n)+" · "+attitude(n)+"\n"+(reason.isEmpty()?ui("court.eligible"):label(reason));
        }
        if(peers.find(person)==null||person==peers.ruler)person=history.heir;
        String qualification=person==0?ui("court.select"):Succession.ineligible(m,house,person);
        line(g,qualification.isEmpty()?ui("court.eligible")+" · "+peers.find(person).name():label(qualification),208,146,260,
            qualification.isEmpty()?GREEN:PALE);
        if(allowed()){
            var select=Decree.designate(m,house,person);
            command(g,208,161,126,ui("court.nominate"),select,person==0?ui("court.select"):select.refusal(m,house));
            var revoke=Decree.designate(m,house,0);
            command(g,342,161,126,ui("court.revoke"),revoke,revoke.refusal(m,house));
        }else line(g,ui("court.vote"),208,164,260,MUTED);
        line(g,history.report.isEmpty()?ui("court.no.change"):history.report,208,186,260,IVORY);
        line(g,ui("court.qualify"),208,202,260,MUTED);
        line(g,ui(house==0?"court.player":"court.fallback"),208,217,260,PALE);
        line(g,ui("court.keep"),208,232,260,MUTED);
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
    private void command(PoseStack g,int x,int y,int w,String label,Decree request,String reason){
        if(!reason.isEmpty()){
            button(g,x,y,w,label,false,null);
            if(in(mx,my,x,y,w,16))tip=label+" · "+label(reason);
            return;
        }
        var report=Chronicle.current;
        var quote=review(report,request,label);
        boolean second=quote.equals(pending);
        // Narrow controls keep the amount visible. The full action and
        // destination replace the keyboard legend until confirmed.
        if(second)confirmation=quote.action;
        button(g,x,y,w,second&&w>=82?ui("court.confirm")+" "+label:label,second,()->{
            if(report!=Chronicle.current){pending=null;return;}
            if(second&&quote.equals(pending)&&allowed()){Chronicle.issue(request);pending=null;}
            else{pending=quote;confirm=240;}
        });
    }
    private void order(PoseStack g,int x,int y,int w,String label,Expanse m,Expanse.Town t,Decree.Action act,int choice,int amount){
        var request=Decree.request(m,t,act,choice,amount);
        command(g,x,y,w,label,request,allowed()?request.refusal(m,house):ui("court.refuse"));
    }
    private void manor(PoseStack g,Expanse m,Expanse.Town t){
        String how=ui(t.lord==0?"court.royal":"court.local");
        line(g,ui("court.order",t.name,governor(m,t),t.order),208,87,260,GOLD);
        line(g,how,208,102,260,PALE);
        line(g,ui(t.lord==0?"court.treasury":"court.stock")+"  "+balance(m.stores(t)),208,117,260,GREEN);
        if(t.lord==0&&!t.local.empty())
            line(g,ui("court.held")+"  "+balance(t.local),208,132,260,MUTED);
        else line(g,ui("court.safe"),208,132,260,MUTED);
        if(!allowed())return;
        int i=0;
        for(var n:m.realms[house].peers.members)if(m.candidate(house,n.id)){
            int x=208+(i%3)*88,y=147+(i/3)*19;i++;
            button(g,x,y,84,n.name(),person==n.id,()->{person=n.id;pending=null;});
            if(in(mx,my,x,y,84,16))tip=traits(n)+"\n"+attitude(n);
        }
        var candidate=m.candidate(house,person)?m.realms[house].peers.find(person):null;
        line(g,candidate==null?ui("court.choose"):candidate.name()+" · "+attitude(candidate),208,190,260,IVORY);
        int who=pending!=null&&pending.request.town()==t.id?pending.request.choice():candidate==null?0:person;
        line(g,terms(m,t,who),208,206,260,Manors.popular(m,t)?TERRA:PALE);
        command(g,208,228,126,ui(t.lord==0?"court.grant":"court.replace"),Decree.request(m,t,APPOINT,person,0),
                candidate==null?ui("court.select"):Manors.refusal(m,house,t,person));
        if(t.lord!=0)order(g,342,228,126,ui("court.reclaim"),m,t,APPOINT,0,0);
    }
    private String endpoint(Expanse m,Accounts.Shipment s,int town){
        return town==0?AtlasNames.badge(s.house)+" "+ui("court.treasury"):m.town(town).name;
    }
    private void receipt(PoseStack g,Expanse m,int y,Accounts.Shipment s,String name){
        if(s==null){line(g,name+" · "+ui("court.absent"),208,y,260,MUTED);return;}
        String route=endpoint(m,s,s.from)+" → "+endpoint(m,s,s.to)+" · "+ui("goods."+s.job)+" "+s.amount;
        String status=s.moving()?(m.turn<s.due?ui("court.transit",s.due-m.turn):ui("court.hold",s.remaining())):
            ui(s.returned+s.lost>0?"court.stopped":"court.settled");
        String progress=ui("court.received",s.received)+" · "+status;
        if(s.returned>0)progress+=" · "+ui("court.returned",s.returned);
        if(s.lost>0)progress+=" · "+ui("court.lost",s.lost);
        line(g,name+" "+route+" · "+progress,208,y,260,s.moving()?PALE:GREEN);
        if(in(mx,my,208,y-2,260,13))tip=route+" · "+ui("court.sent",s.sent)+"\n"+progress;
    }
    private void accounts(PoseStack g,Expanse m,Expanse.Town t){
        var a=t.accounts;
        line(g,t.name+" · "+(t.lord==0?ui("court.direct"):balance(t.local)),208,85,260,GOLD);
        if(t.lord!=0){
            String time=m.turn<a.exempt?ui("court.until",a.exempt):ui("court.next",Math.max(0,a.next-m.turn));
            line(g,ui("court.tax",a.rate,a.owed,t.provision(),time),208,99,260,IVORY);
            int i=0;
            for(int amount:new int[]{0,10,20,50})
                order(g,208+43*i++,113,41,ui("court.levy",amount),m,t,RATE,0,amount);
            order(g,380,113,42,ui("court.waive"),m,t,WAIVE,0,0);
            order(g,425,113,43,ui("court.defer"),m,t,DEFER,0,0);
            line(g,a.notice.isEmpty()?ui("court.policy",Expanse.DAY):a.notice,208,135,260,MUTED);
        }else{
            line(g,ui("court.direct.tax"),208,104,260,IVORY);
            line(g,ui("court.direct.aid"),208,123,260,IVORY);
        }
        line(g,ui("court.send"),208,154,130,IVORY);
        for(int i=0;i<3;i++){
            int n=i==0?10:i==1?20:50;
            button(g,341+43*i,150,41,""+n,n==units,()->{units=n;pending=null;});
        }
        for(int job=1;job<=4;job++)order(g,208+(job-1)*50,172,48,ui("goods."+job)+" "+units,m,t,AID,job,units);
        order(g,408,172,60,ui("court.recall"),m,t,RECALL,0,0);
        receipt(g,m,196,a.tax,ui("court.tribute"));
        receipt(g,m,211,a.aid,ui("court.aid"));
        line(g,ui("court.hint"),208,233,260,MUTED);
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
    private void orders(PoseStack g,Expanse m,Expanse.Town t){
        var w=t.writ;
        boolean hearing=w!=null&&w.state==Writ.State.PETITION;
        String brief=w==null?ui("court.idle"):summary(m,w);
        if(m.turn<t.defiantUntil)brief+=" · "+ui("court.defy",t.defiantUntil-m.turn);
        line(g,t.name+" · "+brief,208,85,260,GOLD);
        line(g,w==null?ui("court.delivery"):(w.reply==null?"":ui("court.reply")+" · ")+label(w.reason),208,99,260,IVORY);
        String progress=w==null?ui("court.options"):w.progress();
        if(w!=null&&w.state==Writ.State.ROAD)progress=ui("court.incoming",w.completed,w.proposed)+" · "+w.result;
        line(g,progress,208,112,260,hearing?TERRA:GREEN);
        if(hearing){
            order(g,208,125,126,ui("court.allow"),m,t,ALLOW,0,0);
            order(g,342,125,126,ui("court.insist"),m,t,INSIST,0,0);
        }else{
            var others=m.towns.stream().filter(z->z.occupier==house&&z.stage>0&&z!=t).toList();
            int i=others.indexOf(m.town(recipient));
            if(i<0)recipient=others.isEmpty()?0:others.get(0).id;
            order(g,208,125,56,ui("court.demand",LEVY),m,t,DEMAND,0,LEVY);
            order(g,267,125,52,ui("court.call"),m,t,CALL,0,0);
            order(g,322,125,59,ui("court.support",SUPPORT_GRAIN),m,t,SUPPORT,recipient,SUPPORT_GRAIN);
            if(recipient>0){
                int next=others.get((Math.max(i,0)+1)%others.size()).id;
                button(g,384,125,84,"→ "+m.town(recipient).name,false,()->{recipient=next;pending=null;});
                if(in(mx,my,384,125,84,16))tip=ui("court.recipient");
            }
        }
        int i=0;
        for(var d:Development.values())order(g,208+i++*66,145,62,label(d.label),m,t,FOCUS,d.ordinal(),0);
        var job=t.focus==Development.AUTO?t.project:t.focus;
        String held=job.obstacle(m,t);
        line(g,label(t.focus.label)+" · "+(job==Development.AUTO?ui("court.daily"):label(job.label)+" "+t.progressLocal+"/3")+
            "  "+(held.isEmpty()?t.lastJob:label(held)),208,166,260,PALE);
        var plea=Petition.current(m,t);
        String source=plea==Petition.APPEAL||plea==Petition.NONE?"":ui(t.lord==0?"court.people":"court.noble")+" · ";
        String request=hearing&&plea==Petition.NONE?ui("court.other"):source+label(plea.text);
        line(g,request+"   "+ui("court.reserve",m.stores(t).grain,t.provision()),208,181,260,plea==Petition.NONE?MUTED:TERRA);
        if(plea!=Petition.NONE){
            String remedy=plea.remedy(t);
            String offer=remedy.equals("免欠粮 "+t.accounts.owed)?RoyalText.words(remedy,"Forgive "+t.accounts.owed+" grain"):label(remedy);
            order(g,208,195,126,ui("court.fields",offer),m,t,GRANT,plea.ordinal(),0);
            order(g,342,195,126,ui("court.deny"),m,t,DENY,plea.ordinal(),0);
        }else line(g,ui("court.review"),208,199,260,MUTED);
        line(g,service(m,t.service),208,217,260,IVORY);
        line(g,ui("court.wheat"),208,232,260,MUTED);
    }
    @Override public void render(PoseStack g,int x,int y,float partial){
        var m=Chronicle.current;
        if(m==null){onClose();return;}
        var r=m.realms[house];
        var old=focused();
        mx=old==null?(int)((x-ox)/scale):old.x+old.w/2;
        my=old==null?(int)((y-oy)/scale):old.y+old.h/2;
        ink=new DeskText(font,mx,my);buttons.clear();tip=confirmation="";
        renderBackground(g);
        g.pushPose();g.translate(ox,oy,0);g.scale(scale,scale,1);
        box(g,0,0,W,H,EDGE,0xff69472a);box(g,2,2,W-4,H-4,GOLD,INK);box(g,5,5,W-10,H-10,TAUPE,NAVY);
        header(g,r);lands(g,m,r);
        if(tab==0)roster(g,m,r.peers);
        else if(tab==4)succession(g,m,r.peers);
        else if(town==0)line(g,ui("court.camp"),208,98,260,MUTED);
        else if(tab==1)manor(g,m,m.town(town));
        else if(tab==2)accounts(g,m,m.town(town));
        else orders(g,m,m.town(town));
        if(confirmation.isEmpty())pending=null;
        line(g,pending==null?ui("court.keys"):confirmation+" ("+((confirm+19)/20)+"s)",208,248,260,pending==null?MUTED:GOLD);
        var next=focused();
        if(old!=null&&next!=null&&old.x==next.x&&old.y==next.y){
            // The marker distinguishes keyboard focus from selected or disabled buttons.
            fill(g,next.x-2,next.y-1,next.x,next.y+next.h+1,IVORY);
        }else focus=-1;
        ink.tooltip(g,W,H,tip);
        g.popPose();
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
