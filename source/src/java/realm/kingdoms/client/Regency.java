package realm.kingdoms.client;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.CivicWire.*;

/** First page of J. Keep a single atlas instance so passing through the
 * court, diplomacy, field orders or the planner never resets the map. */
public final class Regency extends PaperScreen {
    private final Almanac atlas;
    private Page page;
    private Query pending;
    private int tab,index,row,site=-1,group,age,waiting=-1;
    private Book book=Book.OVERVIEW;
    private boolean till;
    private static String tr(String k,Object... args){return word("realm."+k,args);}
    Regency(Gazette issue,Site local){
        super(tr("tab.0"));atlas=new Almanac(issue,local).returnTo(this);
    }
    @Override protected void init(){super.init();waiting=-1;load();}
    private void load(){
        long id=UUID.randomUUID().getMostSignificantBits();
        pending=new Query(id==0?1:id,book,site,group,index);
        age=0;request(pending);
    }
    boolean expects(int person){return waiting==person;}
    public static void receive(Page result){
        var current=net.minecraft.client.Minecraft.getInstance().screen;
        if(current instanceof Regency desk&&desk.pending!=null&&desk.pending.id()==result.id()){
            desk.pending=null;desk.page=result;desk.age=0;
            desk.row=Math.max(0,Math.min(desk.row,result.rows().size()-1));desk.clearFocus();
        }
    }
    @Override public void tick(){
        ticks++;
        if(minecraft.player==null||!minecraft.player.isAlive()||minecraft.level==null||minecraft.level.dimension()!=Level.OVERWORLD||
            Gazette.client==null){minecraft.setScreen(null);return;}
        if(++age>=100){waiting=-1;load();}
    }
    @Override public void onClose(){if(tab!=0)select(0);else minecraft.setScreen(null);}
    private void legacy(int key){
        minecraft.setScreen(atlas);
        if(key!=0)atlas.keyPressed(key,0,0);
    }
    private void change(Book next){
        till=false;book=next;index=row=0;page=null;clearFocus();load();
    }
    private void select(int selected){
        if(selected>=5&&Chronicle.current==null){legacy(GLFW.GLFW_KEY_TAB);return;}
        switch(selected){
            case 1->legacy(0);
            case 2->Planner.open(this,null);
            case 3->{tab=3;change(Book.PEOPLE);}
            case 4->{tab=4;change(Book.STORES);}
            case 5->WarRoom.open(this,-1,-1);
            case 6->RoyalBook.treaties(this,0);
            case 7->RoyalBook.throne(this,0);
            default->{tab=0;change(Book.OVERVIEW);}
        }
    }
    private void hearing(int section){
        if(Chronicle.current==null){legacy(GLFW.GLFW_KEY_TAB);return;}
        int town=OakTheme.firstUrgentTown(Chronicle.current);
        if(town<=0)for(var t:Chronicle.current.towns)if(t.occupier==0&&t.stage>0&&!t.fallen()){town=t.id;break;}
        minecraft.setScreen(new Council(this,0,Math.max(0,town),0,section));
    }
    private void lines(GuiGraphics g,String title,String message,int y,boolean flag,Runnable jump){
        int color=flag?BAD:GOOD;
        line(g,(flag?"!  ":"•  ")+title,21,y,185,color);
        line(g,message,21,y+14,195,SOFT);
        button(g,221,y+1,70,20,tr("view"),flag,jump);
    }
    private void overview(GuiGraphics g){
        var m=Chronicle.current;
        String rule=m!=null&&m.founding!=null?" · "+word("rule."+m.founding.government):"";
        line(g,AtlasNames.nation(0)+rule+"   /   "+tr("day",minecraft.level.getDayTime()/24000+1),21,55,265,INK);
        rect(g,21,71,269,1,BRASS);
        if(m==null){
            var issue=Gazette.client;
            String reason=issue==null?"":AtlasNames.restriction(issue);
            paragraph(g,reason.isBlank()?tr("pending"):reason,21,80,261,8,SOFT);
            button(g,21,204,269,tr("frontier"),()->legacy(GLFW.GLFW_KEY_TAB));
        }else{
            var r=m.realms[0];
            int active=page==null?0:page.active(),blocked=page==null?0:page.blocked();
            int urgent=OakTheme.urgentCount(m);
            long wars=m.wars.stream().filter(w->w.attacker==0||w.defender==0).count();
            var flow=page!=null&&page.allowed()?page.flow():null;
            var strength=flow==null?null:flow.strength();
            String restricted=page==null?tr("loading"):tr("public");
            String accounts=flow==null?restricted:flow.verified()?tr("accounts",flow.cash(),flow.budget()):tr("audit");
            lines(g,tr("finance")+(Chronicle.owner?" · "+tr("fiscal."+r.fiscal.state):""),Chronicle.owner?accounts:tr("public"),
                82,Chronicle.owner&&r.fiscal.stressed(),()->select(4));
            if(Chronicle.owner&&flow!=null)line(g,tr("physical",r.grain,r.wood,r.stone),21,108,267,INK);
            lines(g,tr("works"),page==null?tr("loading"):page.allowed()?tr("progress",active,blocked):tr("public"),
                122,blocked>0,()->Planner.orders(this));
            lines(g,tr("petition"),tr("attention",urgent),162,urgent>0,()->hearing(3));
            lines(g,tr("war")+" · "+tr("forces",strength==null?r.men:strength.strategic(),wars),strength==null?restricted:
                tr("muster",strength.available(),strength.total(),strength.holding(),strength.returning()),202,wars>0,()->select(5));
            line(g,tr("charter",tr(m.charter?"signed":"unsigned")),21,246,125,SOFT);
            if(page!=null&&page.allowed())line(g,tr("residents",page.residents(),page.young()),152,246,139,INK);
        }
        if(Chronicle.owner&&Chronicle.mail.connected()){
            int count=Chronicle.mail.open().size();
            button(g,319,48,88,18,word("mail.book")+(count==0?"":"  "+count),count>0,()->CourtMail.open(this));
        }else line(g,tr("shortcuts"),319,55,89,INK);
        button(g,411,48,109,18,tr("steward"),m!=null&&m.steward.mode!=0,
                m!=null&&Chronicle.owner?this::editSteward:null);
        rect(g,319,71,201,1,BRASS);
        button(g,319,81,98,tr("frontier"),()->legacy(GLFW.GLFW_KEY_TAB));
        button(g,422,81,99,tr("standing"),()->minecraft.setScreen(new Standing(this,0)));
        button(g,319,108,98,tr("streets"),()->legacy(GLFW.GLFW_KEY_M));
        button(g,422,108,99,tr("counter"),()->legacy(GLFW.GLFW_KEY_C));
        button(g,319,135,98,tr("trade"),()->legacy(GLFW.GLFW_KEY_G));
        button(g,422,135,99,tr("history"),m==null?()->legacy(GLFW.GLFW_KEY_TAB):()->RoyalBook.history(this,0));
        button(g,319,162,98,tr("council"),()->hearing(0));
        button(g,422,162,99,tr("orders"),()->hearing(3));
        boolean yards=m!=null&&!m.outworks.plans.isEmpty();
        button(g,319,189,98,tr(yards?"yard":"no_yard"),yards?()->minecraft.setScreen(new YardBook(this)):null);
        button(g,422,189,99,tr("levy"),()->hearing(2));
        if(page!=null&&page.allowed()){
            grain(g,318,215,204,page.flow());
            region(318,214,204,46,()->select(4));
        }else{
            line(g,tr("inspect",Compass.inspect.getTranslatedKeyMessage().getString()),319,220,203,GOOD);
            paragraph(g,tr("hint"),319,235,203,2,SOFT);
        }
    }
    private int mandate,when,where,types,cap,goal,sentAt;
    private boolean sending,saved;
    private void editSteward(){
        if(Chronicle.current==null||!Chronicle.owner)return;
        var s=Chronicle.current.steward;
        mandate=s.revision;when=s.mode;where=s.scope;types=s.mask;cap=s.budget;goal=s.goal;
        sending=false;saved=false;tab=8;clearFocus();
    }
    private void applySteward(){
        Chronicle.delegate(mandate,when,where,types,cap,goal);
        sending=true;sentAt=ticks;
    }
    private int ticks;
    private void steward(GuiGraphics g){
        var m=Chronicle.current;
        if(m==null||!Chronicle.owner){button(g,21,55,264,tr("steward.back"),()->select(0));return;}
        var s=m.steward;
        if(sending&&s.revision!=mandate){
            if(when==s.mode&&where==s.scope&&types==s.mask&&cap==s.budget&&goal==s.goal){
                mandate=s.revision;saved=true;
            }
            sending=false;
        }
        boolean stale=s.revision!=mandate;
        boolean changed=when!=s.mode||where!=s.scope||types!=s.mask||cap!=s.budget||goal!=s.goal;
        boolean lock=sending&&!stale&&ticks-sentAt<60;
        line(g,tr("steward"),21,53,267,INK);
        for(int i=0;i<3;i++){
            int k=i;
            button(g,21+91*i,68,87,18,tr("steward.mode."+i),when==i,lock?null:()->when=k);
            button(g,21+91*i,90,87,18,tr("steward.scope."+(i+1)),where==i+1,lock?null:()->where=k+1);
        }
        line(g,tr("steward.types"),21,115,270,SOFT);
        for(var t:Stewardship.Task.values()){
            int i=t.ordinal(),bit=1<<i;
            boolean on=(types&bit)!=0;
            var kind=Works.Kind.valueOf(t.name());
            String label=(on?"✓ ":"")+word("works.kind."+t.name().toLowerCase(Locale.ROOT))+"  "+(kind.wood+kind.stone);
            button(g,21+136*(i%2),129+20*(i/2),132,18,label,on,lock?null:()->types^=bit);
        }
        line(g,tr("steward.budget"),21,216,98,INK);
        int col=0;
        for(int n:new int[]{24,48,96,144})button(g,119+43*col++,211,40,18,""+n,n==cap,lock?null:()->cap=n);
        button(g,21,237,98,tr("steward.back"),()->select(0));
        String action=lock?"pending":stale?"refresh":changed?"apply":saved?"saved":"apply";
        button(g,124,237,165,20,tr("steward."+action),changed&&!stale,lock?null:
            stale?this::editSteward:changed?this::applySteward:saved?()->select(0):null);
        line(g,tr("steward.active",tr("steward.mode."+s.mode)),319,53,201,INK);
        rect(g,319,67,201,1,BRASS);
        line(g,tr("steward.status."+s.status),319,75,201,s.running?GOOD:SOFT);
        line(g,tr("steward.used",s.spentToday(m.turn),s.budget),319,91,201,INK);
        line(g,tr("steward.totals",s.completed,s.started,s.ranks),319,107,201,INK);
        if(s.lastId>0)line(g,tr("steward.last",s.lastId,s.lastX,s.lastZ),319,123,201,SOFT);
        rect(g,319,139,201,1,BRASS);
        button(g,319,144,201,18,tr("steward.goal."+goal),false,lock?null:()->goal=(goal+1)%3);
        paragraph(g,tr(goal==Stewardship.EXPAND&&!m.charter?"steward.unsigned":"steward.goal.tip."+goal),319,167,201,3,INK);
        paragraph(g,tr("steward.travel"),319,199,201,2,SOFT);
        paragraph(g,tr("steward.reserve"),319,225,201,3,SOFT);
    }
    private void place(){
        var places=new ArrayList<Integer>();places.add(-1);places.add(Chronicle.current==null?0:Chronicle.current.capital(0));
        if(Chronicle.current!=null)for(var t:Chronicle.current.towns)if(t.occupier==0&&!t.fallen())places.add(128+t.id);
        site=places.get((places.indexOf(site)+1)%places.size());change(Book.PEOPLE);
    }
    private String place(int id){
        if(id<0)return tr("near");
        if(id==0)return AtlasNames.seat(0);
        if(id<33)return AtlasNames.tr("place."+id);
        var t=Chronicle.current==null?null:Chronicle.current.town(id-128);
        return t==null?tr("unknown"):t.name;
    }
    private void turnPage(int step){
        if(page==null||page.total()==0)return;
        index=Math.floorMod(index+step,(page.total()+SIZE-1)/SIZE);row=0;page=null;clearFocus();load();
    }
    private static String occupation(Row r){return I18n.exists(r.job())?I18n.get(r.job()):tr("group."+r.group());}
    private static String personLabel(Row r){
        String role=occupation(r),name=Conversation.nameOnly(r.name(),role);
        return name.equalsIgnoreCase(role)?name:name+"  ·  "+role;
    }
    private void records(GuiGraphics g){
        boolean people=book==Book.PEOPLE;
        if(people){
            button(g,20,50,132,place(site),this::place);
            button(g,156,50,134,tr("group."+group),()->{group=(group+1)%6;change(Book.PEOPLE);});
        }else{
            button(g,20,50,61,20,tr("stores"),!till&&book==Book.STORES,()->change(Book.STORES));
            button(g,84,50,61,20,tr("receipts"),!till&&book==Book.RECEIPTS,()->change(Book.RECEIPTS));
            button(g,148,50,61,20,tr("pending_tab"),!till&&book==Book.PAYMENTS,()->change(Book.PAYMENTS));
            button(g,212,50,78,20,tr("coffer"),till,()->{till=true;clearFocus();load();});
        }
        if(page==null){line(g,tr("loading"),24,90,250,SOFT);return;}
        if(!people&&till&&page.allowed()){treasury(g);return;}
        if(page.rows().isEmpty())paragraph(g,tr(!page.allowed()&&!people?"public":
            book==Book.PAYMENTS?page.flow().verified()?"settled":"audit":"empty"),24,91,255,5,SOFT);
        for(int i=0;i<page.rows().size();i++){
            var data=page.rows().get(i);int n=i;
            String text=people?personLabel(data):
                book==Book.STORES?tr("store."+data.status())+"  ·  "+data.where().toShortString():
                book==Book.PAYMENTS?data.name()+"  "+place(data.first())+"  "+tr(data.second()>0?"paid":"collect",data.third()):data.name();
            button(g,20,77+25*i,270,22,(i==row?"> ":"")+text,i==row,()->row=n);
        }
        button(g,20,235,42,"<",()->turnPage(-1));button(g,248,235,42,">",()->turnPage(1));
        center(g,tr("pages",index+1,Math.max(1,(page.total()+5)/6),page.total()),65,241,179,INK);
        var selected=row<page.rows().size()?page.rows().get(row):null;
        if(people)person(g,selected);else economy(g,selected);
    }
    private void person(GuiGraphics g,Row r){
        if(r!=null){
            paragraph(g,Conversation.nameOnly(r.name(),occupation(r)),319,54,201,2,INK);
            line(g,occupation(r)+"    /    "+tr("state."+r.status()),319,85,201,SOFT);
            line(g,place(r.first()),319,101,201,SOFT);
            line(g,r.where().toShortString(),319,117,201,INK);
            var target=minecraft.level.getEntity(r.entity());
            boolean near=target instanceof LivingEntity v&&v.isAlive()&&minecraft.player.distanceToSqr(v)<=36&&
                minecraft.player.hasLineOfSight(v)&&target.getDisplayName().getString().equals(r.name());
            button(g,319,141,98,tr("track"),()->{Compass.point(r.where(),r.name());minecraft.setScreen(null);});
            button(g,422,141,99,tr("talk"),near?()->{
                waiting=r.entity();age=0;ParleyWire.look(r.entity(),target.getUUID());
            }:null);
            paragraph(g,tr(near?"face":"nearby_only"),319,171,201,3,SOFT);
        }
        button(g,319,214,98,tr("council"),()->hearing(0));
        button(g,422,214,99,tr("orders"),()->hearing(3));
        line(g,tr("roll"),319,246,201,SOFT);
    }
    /** Four different physical counts. None is added to the spendable meal balance. */
    private void grain(GuiGraphics g,int x,int y,int width,Flow flow){
        int[] n={flow.field(),flow.wheat(),flow.mill(),flow.bread()};
        int step=width/4;
        for(int i=0;i<n.length;i++){
            int a=x+i*step;
            OakTheme.card(g,a,y,step-4,39,i==3?0xffe2ead2:0xfff8ebcc,OakTheme.BORDER_WARM);
            center(g,tr("node."+i),a+2,y+7,step-8,SOFT);
            center(g,""+n[i],a+2,y+22,step-8,i==3?GOOD:INK);
            if(i<3)line(g,">",a+step-4,y+15,6,OakTheme.INK_GOLD);
        }
    }
    private void treasury(GuiGraphics g){
        var flow=page.flow();
        line(g,flow.verified()?tr("cash",flow.cash()):tr("audit"),21,80,262,GOOD);
        line(g,tr("budget",flow.budget(),flow.turn()),21,95,262,INK);
        OakTheme.divider(g,21,109,261);
        if(flow.verified()){
            center(g,tr("due",flow.due()),20,117,132,INK);center(g,tr("moving",flow.moving()),155,117,132,INK);
            center(g,tr("paid",flow.prepaid()),20,132,132,INK);center(g,tr("collect",flow.incoming()),155,132,132,INK);
            if(flow.source()>=0)line(g,tr("received",AtlasNames.realm(flow.source()),flow.received()),21,147,265,SOFT);
            else line(g,tr("loads",flow.loads()),21,147,265,SOFT);
        }
        button(g,20,163,270,tr("payments"),flow.verified()?()->change(Book.PAYMENTS):null);
        var m=Chronicle.current;
        if(m!=null&&Chronicle.owner){
            var r=m.realms[0];var f=r.fiscal;
            line(g,tr("fiscal."+f.state)+" · "+tr("snapshot",m.turn),21,193,265,f.stressed()?BAD:GOOD);
            line(g,f.samples()==0?tr("first_day"):tr("fiscal.net",f.samples(),f.net(1),f.net(2),f.net(3)),21,208,265,INK);
            line(g,tr("fiscal.reserve",f.food,f.timber,f.rock),21,223,265,INK);
            line(g,tr("fiscal.free",f.free(m,r,1),f.free(m,r,2),f.free(m,r,3)),21,238,265,INK);
            line(g,tr("shortage",Math.max(0,f.food-r.grain),Math.max(0,f.timber-r.wood),
                Math.max(0,f.rock-r.stone)),319,55,201,f.stressed()?BAD:GOOD);
            line(g,tr("need",r.costAt(1,1)+r.costAt(2,1)+r.costAt(3,1),r.costAt(1,2)+r.costAt(2,2)+r.costAt(3,2),
                r.costAt(1,3)+r.costAt(2,3)+r.costAt(3,3)),319,71,201,INK);
        }
        paragraph(g,tr("budget_tip"),319,92,201,5,SOFT);
        paragraph(g,tr("coffer_tip"),319,148,201,5,SOFT);
        button(g,319,206,201,tr("stores"),()->change(Book.STORES));
        button(g,319,232,201,tr("receipts"),()->change(Book.RECEIPTS));
    }
    private void economy(GuiGraphics g,Row r){
        if(page.allowed()){
            if(book==Book.PAYMENTS){
                var flow=page.flow();
                line(g,flow.verified()?tr("paid",flow.prepaid())+" · "+tr("collect",flow.incoming()):tr("audit"),319,55,202,INK);
                if(r==null)paragraph(g,tr("settlement_tip"),319,85,201,8,SOFT);
            }else line(g,tr("held",page.grain(),page.wood(),page.stone()),319,55,202,INK);
            rect(g,319,71,201,1,BRASS);
            if(r!=null&&book==Book.PAYMENTS){
                line(g,r.name()+" · "+place(r.first()),319,83,201,INK);
                var name=I18n.exists(r.job())?I18n.get(r.job()):tr("slot",r.extra());
                line(g,tr(r.second()>0?"purchase":"sale",name,Math.abs(r.second()),r.third()),319,103,201,INK);
                line(g,r.where().toShortString(),319,123,201,SOFT);
                paragraph(g,tr(r.second()>0?"purchase_tip":"sale_tip"),319,143,201,5,SOFT);
            }else if(r!=null&&book==Book.STORES){
                line(g,tr("store."+r.status()),319,83,201,SOFT);
                line(g,r.where().toShortString(),319,100,201,INK);
                line(g,tr("food",r.first(),r.extra()),319,118,201,INK);
                line(g,tr("materials",r.second(),r.third()),319,133,201,INK);
                line(g,tr("stored"),319,148,201,SOFT);
                button(g,319,163,202,tr("track"),()->{Compass.point(r.where(),tr("stores"));minecraft.setScreen(null);});
            }else if(r!=null)paragraph(g,r.name(),319,85,201,9,INK);
        }else paragraph(g,tr("public"),319,55,200,5,SOFT);
        button(g,319,209,98,tr("levy"),()->hearing(2));
        button(g,422,209,99,tr("orders"),()->hearing(3));
        button(g,319,235,202,tr("trade"),()->legacy(GLFW.GLFW_KEY_G));
    }
    @Override void paint(GuiGraphics g,float partial){
        rect(g,3,37,W-6,237,OAK);
        for(int i=0;i<8;i++){
            int item=i;
            button(g,37+i*59,9,57,22,tr("tab."+i),tab==i,()->select(item));
        }
        button(g,511,9,20,22,"×",false,()->minecraft.setScreen(null));
        paper(g,10,41,290,228);paper(g,307,41,223,228);
        if(tab==0)overview(g);else if(tab==8)steward(g);else records(g);
        line(g,tr(Chronicle.owner?"owner":"guest"),14,282,144,GOLD);
        int hover=hit(37,9,472,22)?(mx-37)/59:-1;
        line(g,hover>=0?tr("about."+hover):tr("keys"),164,282,365,PALE);
    }
    @Override public boolean keyPressed(int k,int scan,int mods){
        if(Compass.key!=null&&Compass.key.matches(k,scan)){minecraft.setScreen(null);return true;}
        if(k>=GLFW.GLFW_KEY_1&&k<=GLFW.GLFW_KEY_8){select(k-GLFW.GLFW_KEY_1);return true;}
        if(k==GLFW.GLFW_KEY_R){minecraft.setScreen(new Standing(this,0));return true;}
        if(k==GLFW.GLFW_KEY_TAB&&!hasShiftDown()&&tab==0){legacy(k);return true;}
        if(k==GLFW.GLFW_KEY_M||k==GLFW.GLFW_KEY_G||k==GLFW.GLFW_KEY_H||k==GLFW.GLFW_KEY_C||
           k==GLFW.GLFW_KEY_L||k==GLFW.GLFW_KEY_B){legacy(k);return true;}
        if(k==GLFW.GLFW_KEY_UP||k==GLFW.GLFW_KEY_DOWN){focusStep(k==GLFW.GLFW_KEY_UP?-1:1);return true;}
        if(tab!=0&&tab!=8&&!till&&(k==GLFW.GLFW_KEY_LEFT||k==GLFW.GLFW_KEY_RIGHT)){turnPage(k==GLFW.GLFW_KEY_LEFT?-1:1);return true;}
        return super.keyPressed(k,scan,mods);
    }
}
