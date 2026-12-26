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
    // Render typed server status codes in natural Chinese or English. No raw-string matching.
    static String humanize(StatusNote note){return note.render(RoyalText.english());}
    static String humanize(Peerage.Answer answer){return StatusNote.answer(answer,RoyalText.english());}
    static String humanize(Development development){return StatusNote.development(development,RoyalText.english());}
    static String humanize(Petition petition){return StatusNote.petition(petition,RoyalText.english());}
    static String humanize(Justice.Rule rule){return StatusNote.rule(rule,RoyalText.english());}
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
        line(g,RoyalText.words("内政 · ","Court · ")+RoyalText.realm(house),15,21,136,OakTheme.crestInk(AtlasNames.banner(house)));
        for(int i=0;i<8;i++){
            int h=i,x=154+i*26;
            boolean hot=in(mx,my,x,12,24,25);
            OakTheme.card(g,x,12,24,25,h==house?OakTheme.VELLUM_SEL:hot?OakTheme.VELLUM_HOVER:OakTheme.VELLUM_CARD,
                h==house?OakTheme.COPPER_DARK:hot?OakTheme.COPPER:OakTheme.BORDER_WARM);
            art(g,FLAGS[AtlasNames.banner(h)],x+4,14,16,20,32,40);
            if(hot)tip=AtlasNames.nation(h);
            buttons.add(new Button(x,12,24,25,()->choose(h)));
        }
        button(g,396,16,76,ui("court.back"),OakTheme.Tone.OAK,false,this::back);
        if(in(mx,my,396,16,76,16))tip=AtlasNames.tr("close",key.getTranslatedKeyMessage().getString());
        line(g,ui("court.capital",AtlasNames.seat(house)),16,47,182,OakTheme.INK);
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
            String seat=t==null?AtlasNames.seat(house):t.name;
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
                line(g,ui("court.trial",LEVY,humanize(reply.answer()),humanize(reply.note())),212,228,254,OakTheme.INK);
                if(in(mx,my,212,225,254,16))tip=ui("court.trial.tip",seatTown.name,stock)+"\n"+humanize(reply.note());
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
            var reason=Succession.ineligibleNote(m,house,n.id);
            int x=208+(i%3)*88,y=101+(i/3)*19;i++;
            button(g,x,y,84,n.name()+(reason.isEmpty()?"":" ×"),OakTheme.Tone.CREAM,person==n.id,()->{person=n.id;pending=null;});
            if(in(mx,my,x,y,84,16))tip=office(m,n)+" · "+attitude(n)+"\n"+(reason.isEmpty()?ui("court.eligible"):humanize(reason));
        }
        if(peers.find(person)==null||person==peers.ruler)person=history.heir;
        var qualification=person==0?StatusNote.EMPTY:Succession.ineligibleNote(m,house,person);
        line(g,qualification.isEmpty()?ui("court.eligible")+" · "+peers.find(person).name():humanize(qualification),208,146,260,
            qualification.isEmpty()?OakTheme.INK_EMERALD:OakTheme.INK_SOFT);
        if(allowed()){
            var select=Decree.designate(m,house,person);
            command(g,208,161,126,ui("court.nominate"),OakTheme.Tone.EMERALD,select,person==0?ui("court.select"):humanize(select.refusalNote(m,house)));
            var revoke=Decree.designate(m,house,0);
            command(g,342,161,126,ui("court.revoke"),OakTheme.Tone.OAK,revoke,humanize(revoke.refusalNote(m,house)));
        }else line(g,ui("court.vote"),208,164,260,OakTheme.INK_MUTE);
        line(g,history.report.isEmpty()?ui("court.no.change"):history.report,208,186,260,OakTheme.INK);
        line(g,ui("court.qualify"),208,202,260,OakTheme.INK_SOFT);
        line(g,ui(house==0?"court.player":"court.fallback"),208,217,260,OakTheme.INK_GOLD);
        line(g,ui("court.keep"),208,232,260,OakTheme.INK_MUTE);
    }
    private String terms(Expanse m,Expanse.Town t,int who){
        return t.lord==0?ui("court.endow",Manors.endowment(t,1),Manors.endowment(t,2),Manors.endowment(t,3)):
            humanize(Manors.termsNote(m,t,who));
    }
    private Review review(Expanse m,Decree request,String caption){
        var t=m.town(request.town());
        String place=t==null?AtlasNames.arms(house):t.name;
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
            if(in(mx,my,x,y,w,16))tip=label+" · "+reason;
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
        command(g,x,y,w,label,tone,request,allowed()?humanize(request.refusalNote(m,house)):ui("court.refuse"));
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
                candidate==null?ui("court.select"):humanize(Manors.refusalNote(m,house,t,person)));
        if(t.lord!=0)order(g,342,228,126,ui("court.reclaim"),OakTheme.Tone.CRIMSON,m,t,APPOINT,0,0);
    }
    private String endpoint(Expanse m,Accounts.Shipment s,int town){
        return town==0?AtlasNames.arms(s.house)+" "+ui("court.treasury"):m.town(town).name;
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
            case FOCUS->humanize(Development.values()[w.choice]);
            default->w.subject(m);
        };
        return subject+" · "+ui("court.writ."+w.state)+(w.reply==null?"":" · "+humanize(w.reply));
    }
    private String service(Expanse m,Service s){
        if(s==null)return ui("court.duty");
        if(s.lost||!s.away)return humanize(s.statusNote(m.turn));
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
        line(g,w==null?ui("court.delivery"):(w.reply==null?"":ui("court.reply")+" · ")+humanize(w.reasonNote()),209,99,260,OakTheme.INK);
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
        for(var d:Development.values())order(g,208+i++*66,146,62,humanize(d),OakTheme.Tone.CREAM,m,t,FOCUS,d.ordinal(),0);
        var job=t.focus==Development.AUTO?t.project:t.focus;
        var held=job.obstacleNote(m,t);
        line(g,humanize(t.focus)+" · "+(job==Development.AUTO?ui("court.daily"):humanize(job)+" "+t.progressLocal+"/3")+
            "  "+(held.isEmpty()?t.lastJob:humanize(held)),208,166,260,OakTheme.INK_SOFT);
        var plea=Petition.current(m,t);
        String source=plea==Petition.APPEAL||plea==Petition.NONE?"":ui(t.lord==0?"court.people":"court.noble")+" · ";
        String request=hearing&&plea==Petition.NONE?ui("court.other"):source+humanize(plea);
        line(g,request+"   "+ui("court.reserve",m.stores(t).grain,t.provision()),208,181,260,plea==Petition.NONE?OakTheme.INK_MUTE:OakTheme.INK_CRIMSON);
        if(plea!=Petition.NONE){
            var remedy=plea.remedyNote(t);
            String offer=remedy.code()==StatusNote.Code.PETITION_WAIVE_DEBT
                ? RoyalText.words(remedy.server(),"Forgive "+remedy.a()+" grain"):humanize(remedy);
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
