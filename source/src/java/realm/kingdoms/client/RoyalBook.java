package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.world.level.Level;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import static realm.kingdoms.Diplomacy.*;
import static realm.kingdoms.RoyalPages.*;
import static realm.kingdoms.client.Compass.*;
import static realm.kingdoms.client.FrontierBook.*;
import static realm.kingdoms.client.RoyalText.*;

/** Only this screen retains its current page. Closing it cancels a quote;
 * a late reply cannot populate another world, another page or another screen. */
public final class RoyalBook extends Screen {
    private record Hit(int x,int y,int w,int h,Runnable click){}
    private final List<Hit> hits=new ArrayList<>();
    private final Screen back;
    private final Level level;
    private int house,partner,dynasty=ALL,index,row,ox,oy,mx,my,age,noticeTicks;
    private Section section;
    private Query query;
    private Page page;
    private boolean sending;
    private Action confirm;
    private float scale;
    private String tip="",notice="";

    private RoyalBook(Screen back,int house,Section section){
        super(new TextComponent(words("王廷 · 历代与外交","Royal court · History and diplomacy")));
        this.back=back;this.house=house;this.section=section;
        partner=house==0?1:0;
        level=Minecraft.getInstance().level;
    }
    static void throne(Screen back,int house){show(back,house,Section.THRONE);}
    static void treaties(Screen back,int house){show(back,house,Section.TREATIES);}
    static void history(Screen back,int house){show(back,house,Section.EVENTS);}
    private static void show(Screen back,int house,Section section){
        var mc=Minecraft.getInstance();
        turn();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD){
            mc.setScreen(new net.minecraft.client.gui.screens.AlertScreen(()->mc.setScreen(back),
                new TextComponent(words("王廷","Royal court")),
                new TextComponent(words("请回到主世界查看王廷文书。","Return to the Overworld to read court papers."))));
        }else mc.setScreen(new RoyalBook(back,house,section));
    }
    private boolean here(){
        return minecraft.level==level&&minecraft.player!=null&&minecraft.player.isAlive()&&Chronicle.current!=null;
    }
    @Override protected void init(){
        scale=Math.min(2.65f,Math.min((width-8)/(float)W,(height-8)/(float)H));
        ox=Math.round((width-W*scale)/2);oy=Math.round((height-H*scale)/2);
        if(query==null)load();
    }
    @Override public boolean isPauseScreen(){return false;}
    private void load(){
        if(!here())return;
        clearConfirmation();age=0;page=null;sending=false;hits.clear();
        query=new Query(UUID.randomUUID().getMostSignificantBits(),section,house,partner,dynasty,index);
        RoyalWire.request(query);
    }
    public static void receive(Page answer){
        if(!(Minecraft.getInstance().screen instanceof RoyalBook screen)||!screen.here()||
           !answer.query().equals(screen.query))return;
        screen.page=answer;screen.age=0;screen.sending=false;screen.hits.clear();
        screen.clearConfirmation();
        if(answer.result()!=null)screen.flash(result(answer.result()));
        if(answer.content() instanceof History h){
            if(screen.index>=h.pages()){screen.index=h.pages()-1;screen.row=0;screen.load();}
            else if(screen.dynasty!=ALL&&!h.dynasties().contains(screen.dynasty)){
                screen.dynasty=ALL;screen.index=screen.row=0;screen.load();
            }
        }
    }
    private void flash(String text){notice=text;noticeTicks=75;}
    private void clearConfirmation(){confirm=null;}
    @Override public void tick(){
        if(!here()){onClose();return;}
        if(noticeTicks>0)noticeTicks--;
        age++;
        if(page==null||sending){
            if(age>100){flash(words("未收到回执，重新核对","Checking for a reply"));load();}
        }else if(age>300||age>10&&Chronicle.current.turn>page.turn()){
            if(confirm!=null)flash(words("轮次变化，请重新核对","New watch. Review terms again."));
            load();
        }
    }
    @Override public void removed(){
        if(query!=null&&minecraft.getConnection()!=null&&minecraft.level==level)RoyalWire.close(query.id());
        page=null;query=null;hits.clear();clearConfirmation();super.removed();
    }
    private void goBack(){if(here())minecraft.setScreen(back);else onClose();}
    private void select(int h,Section tab){
        if(sending)return;
        h=Math.floorMod(h,8);
        if(house!=h)partner=h==0?1:0;
        house=h;section=tab;index=row=0;dynasty=ALL;noticeTicks=0;load();
    }
    private void selectPartner(int h){
        if(!sending&&h!=house){partner=h;noticeTicks=0;load();}
    }
    private void nextPartner(int dir){
        int next=Math.floorMod(partner+dir,8);
        selectPartner(next==house?Math.floorMod(next+dir,8):next);
    }
    private void nextPage(int dir){
        if(page!=null&&page.content() instanceof History h){
            index=Math.floorMod(index+dir,h.pages());row=0;load();
        }
    }
    private void filter(){
        if(page==null||!(page.content() instanceof History h)||h.dynasties().isEmpty())return;
        int next=h.dynasties().indexOf(dynasty)+1;
        dynasty=next<h.dynasties().size()?h.dynasties().get(next):ALL;
        index=row=0;load();
    }
    private void mark(int site){
        boolean city=site==0;
        var t=Chronicle.current.town(site);
        int point=city?house*3:128+site;
        if(city?Gazette.client==null||Gazette.client.find(point)==null:
            t==null||t.fallen()||t.awaitingSite()||t.stage<1){
            flash(words("当前没有可用的地点","This destination is unavailable."));return;
        }
        target=target==point?-1:point;
        flash(target<0?words("指引已清除","Waypoint cleared"):
            words("正在指引 · ","Waypoint · ")+(city?realm(house):t.name));
    }
    private void line(PoseStack g,String text,int x,int y,int w,int color){
        int width=font.width(text);
        if(width<=w){font.draw(g,text,x,y,color);return;}
        float s=(float)w/width;
        g.pushPose();g.translate(x,y+(1-s)*4,0);g.scale(s,s,1);font.draw(g,text,0,0,color);g.popPose();
        if(in(mx,my,x,y-2,w,13))tip=text;
    }
    private void paragraph(PoseStack g,String text,int x,int y,int w,int h,int color){
        var lines=font.split(new TextComponent(text),w);
        float s=Math.min(1f,h/(12f*Math.max(1,lines.size())));
        g.pushPose();g.translate(x,y,0);g.scale(s,s,1);
        int i=0;
        for(var part:lines)font.draw(g,part,0,12*i++,color);
        g.popPose();
        if(s<1&&in(mx,my,x,y,w,h))tip=text;
    }
    private void button(PoseStack g,int x,int y,int w,String label,boolean selected,Runnable click){
        boolean hot=in(mx,my,x,y,w,16);
        int tone=click==null?MUTED:selected||hot?GOLD:IVORY;
        box(g,x,y,w,16,selected||hot?GOLD:TAUPE,selected?0xff74452a:hot?0xff35545a:INK);
        line(g,label,x+Math.max(4,(w-font.width(label))/2),y+4,w-8,tone);
        if(click!=null)hits.add(new Hit(x,y,w,16,click));
    }
    private void header(PoseStack g){
        line(g,words("王廷 · ","Court · ")+realm(house),15,21,136,GOLD);
        for(int i=0;i<8;i++){
            int h=i,x=154+i*26;
            boolean hot=in(mx,my,x,12,24,25);
            box(g,x,12,24,25,h==house||hot?GOLD:TAUPE,h==house?0xff74452a:INK);
            art(g,FLAGS[h],x+4,14,16,20,32,40);
            if(hot)tip=realm(h);
            hits.add(new Hit(x,12,24,25,()->select(h,section)));
        }
        button(g,394,16,79,words("返回  Esc","Back  Esc"),false,this::goBack);
        for(var tab:Section.values()){
            int i=tab.ordinal();
            button(g,14+92*i,43,89,(i+1)+"  "+section(tab),section==tab,()->select(house,tab));
        }
    }
    private void throne(PoseStack g,Throne t){
        boolean regency=t.until()>0;
        String holder=house==0?player():t.holder().isEmpty()?words("王室","Royal council"):t.holder();
        box(g,14,67,219,168,TAUPE,INK);box(g,239,67,234,168,TAUPE,INK);
        art(g,FLAGS[house],25,79,28,35,32,40);
        line(g,dynasty(house,t.dynasty()),61,81,161,GOLD);
        String ordinal=t.number()>0?words("本朝第 "+t.number()+" 任","Reign "+t.number()):unknown();
        line(g,regency?words("摄政 · 不计一任","Regency · no new reign"):ordinal,61,101,161,IVORY);
        line(g,(regency?words("摄政 · ","Regent · "):words("在位 · ","Ruler · "))+holder,24,123,198,PALE);
        line(g,words("前任 · ","Predecessor · ")+(t.former().isEmpty()?
            (t.legacy()?unknown():words("暂无","None")):t.former()),24,140,198,IVORY);
        line(g,t.dynasty()==0?unknown():words("本朝始载 ","House recorded from ")+watch(t.began()),24,157,198,MUTED);
        String report=(regency?words("前任 · ","Last ruler · "):"")+method(t.how(),t.number());
        paragraph(g,report,24,175,198,27,GOLD);
        line(g,t.how()==null?unknown():(t.legacy()&&t.how()==Annals.Accession.LEGACY?unknown():
            words("本任始载 ","Reign recorded from ")+watch(t.start())),24,213,198,MUTED);
        String seat=regency?words("摄政余 "+Math.max(0,t.until()-page.turn())+" 轮 · 暂缓签署",
            "Regency · "+Math.max(0,t.until()-page.turn())+" watches left. No signing."):
            words("可签署 · ","Signatory · ")+(house==0?words("存档主人","World owner"):holder);
        line(g,seat,251,80,210,GOLD);
        String heir=t.heir().isEmpty()?words("尚未指定","Undesignated"):t.heir();
        line(g,words("继承人 · ","Heir · ")+heir,251,99,210,IVORY);
        String fact;
        if(house==0)fact=words("玩家重生或离线时保留王位。","The player keeps the throne on death and logout.");
        else if(regency)fact=words("第 "+t.until()+" 轮复议，换摄政者不延期。","New ballot at watch "+t.until()+". A new regent keeps this date.");
        else if(!t.heir().isEmpty())fact=words("指定优先。人选忠诚 "+t.loyalty()+"，低于 30 或抗命将撤销指定。",
            "The heir takes priority. Loyalty "+t.loyalty()+". Defiance or loyalty below 30 voids the nomination.");
        else if(t.voters()==0)fact=words("没有合资格封臣投票。若此时空位，摄政三轮。",
            "No eligible voters. A vacancy now would trigger a three-watch regency.");
        else fact=words("无指定时由合资格封臣推举，须过半。","With no heir, eligible lords vote by majority.");
        paragraph(g,fact,251,119,210,38,PALE);
        line(g,words("合资格 "+t.eligible()+" 人 · 其中封臣 "+t.voters()+" 人",
            "Eligible "+t.eligible()+" · Landed voters "+t.voters()),251,161,210,GREEN);
        paragraph(g,words("领土、账目、工程、条约与已承诺运单保留。私交与经历归本人。",
            "Lands, stores, works, pacts and shipments carry over. Personal ties stay with their owner."),251,180,210,44,MUTED);
    }
    private Action[] options(Treaties t){
        if(!page.owner()||house!=0&&partner!=0)return new Action[0];
        if(t.letter()!=null)return t.letter().from()==0?new Action[0]:new Action[]{Action.ACCEPT,Action.DECLINE};
        return switch(t.link(partner).relation()){
            case NORMAL->new Action[]{Action.OPEN};
            case TRADE->new Action[]{Action.RENEW,Action.END,Action.EMBARGO};
            case HOSTILE->new Action[]{Action.TRUCE};
            case TRUCE->new Action[0];
        };
    }
    private String restriction(Treaties t,Action a){
        var status=t.actions().get(a.ordinal());
        return status==Result.COOLING?result(status)+" · "+watch(t.retry().get(a.ordinal())):result(status);
    }
    private void choose(Action action){
        if(page==null||sending||!(page.content() instanceof Treaties t))return;
        if(t.actions().get(action.ordinal())==Result.OK){confirm=action;hits.clear();}
        else flash(restriction(t,action));
    }
    private void sign(){
        if(confirm==null||page==null||sending)return;
        sending=true;age=0;hits.clear();
        RoyalWire.submit(page,confirm);clearConfirmation();
    }
    private void treaties(PoseStack g,Treaties t){
        box(g,14,67,148,168,TAUPE,INK);
        int y=74;
        for(var info:t.links()){
            int other=info.partner();
            String prefix=info.waiting()?info.incoming()?"! ":"→ ":"";
            button(g,21,y,134,prefix+badge(other)+" · "+relation(info.relation()),partner==other,()->selectPartner(other));
            if(in(mx,my,21,y,134,16))tip=realm(other)+" · "+effect(info.relation());
            y+=23;
        }
        box(g,168,67,305,168,TAUPE,INK);
        var link=t.link(partner);
        boolean orange=house==0||partner==0;
        String state=relation(link.relation())+(link.until()==0?words(" · 自 "," · Since ")+watch(t.since()):
            words(" · 至 "," · Until ")+watch(link.until()));
        line(g,realm(house)+" × "+realm(partner)+"   "+state,177,76,286,GOLD);
        paragraph(g,effect(link.relation()),177,92,286,24,link.relation()==Relation.HOSTILE?TERRA:IVORY);
        String who=!page.owner()?result(Result.READ_ONLY):orange?
            words("以橙旗王印签署","Signing for Dragonhold"):words("只读 · 双方均为外邦","Read only · Two foreign realms");
        if(t.letter()!=null){
            var letter=t.letter();
            line(g,realm(letter.from())+" · "+action(letter.term())+words(" · 答复截止 "," · Reply by ")+
                watch(link.until()==0?letter.expires():Math.min(link.until(),letter.expires())),177,120,286,GOLD);
            String terms=letter.motive()==Reason.NONE?reason(Reason.PENDING):reason(letter.motive());
            line(g,terms+" · "+who,177,135,286,MUTED);
            paragraph(g,effect(letter.term()),177,151,286,30,PALE);
        }else{
            String detail=t.reason()==Reason.NONE?reason(t.reason()):watch(t.last())+" · "+reason(t.reason());
            line(g,detail,177,120,286,PALE);
            line(g,who,177,135,286,MUTED);
            var foreign=Chronicle.current.realms[partner].peers;
            String name=partner==0?player():foreign.ruler==0?words("摄政中","Under regency"):foreign.sovereign(partner);
            line(g,words("对方 · ","Partner · ")+name,177,150,286,IVORY);
            if(t.actions().contains(Result.VACANCY))line(g,result(Result.VACANCY),177,165,286,TERRA);
        }
        var choices=options(t);
        if(choices.length==0){
            String hint=t.letter()!=null?reason(Reason.PENDING):link.relation()==Relation.TRUCE?
                words("期满自动恢复常态","Normal relations resume on expiry."):words("本页无可签署条款","No terms to sign on this page.");
            line(g,hint,177,188,286,MUTED);
        }
        String blocked="";
        for(int i=0;i<choices.length;i++){
            var choice=choices[i];
            int x=177+96*i;
            boolean allowed=t.actions().get(choice.ordinal())==Result.OK;
            String label=(char)('A'+i)+"  "+action(choice);
            button(g,x,184,93,label,false,allowed?()->choose(choice):null);
            if(!allowed&&blocked.isEmpty())blocked=restriction(t,choice);
            if(in(mx,my,x,184,93,16))tip=allowed?effect(choice==Action.ACCEPT?t.letter().term():choice):restriction(t,choice);
        }
        line(g,blocked.isEmpty()?words("↑ ↓ 选国 · 先读条款，再确认","↑ ↓ choose realm · Review before signing"):blocked,
            177,206,286,blocked.isEmpty()?MUTED:TERRA);
        line(g,words("个人案卷与赈济仍在声望页办理。","For personal charges and relief, see Standing."),177,220,286,MUTED);
    }
    private void confirmation(PoseStack g,Treaties t){
        hits.clear();tip="";
        fill(g,5,5,W-5,H-5,0xab080d0f);
        boolean breach=confirm==Action.EMBARGO;
        var choice=confirm==Action.ACCEPT?t.letter().term():confirm;
        box(g,58,44,372,179,breach?TERRA:GOLD,INK);
        String title=action(confirm)+(confirm==Action.ACCEPT?" · "+action(choice):"");
        line(g,realm(house)+" × "+realm(partner)+" · "+title,72,57,344,breach?TERRA:GOLD);
        paragraph(g,effect(choice),72,79,344,49,IVORY);
        boolean instant=breach||confirm==Action.DECLINE||confirm==Action.ACCEPT;
        String duration=instant?words("本次确认立即生效。","Confirmation takes effect immediately."):
            words("提案有效 "+OFFER+" 轮。对方下一轮答复，签约后生效。","Offer valid for "+OFFER+" watches. The other ruler replies next watch.");
        paragraph(g,duration,72,133,344,25,PALE);
        paragraph(g,words("个人案件、赈济和已发出的税援不受影响。","Warrants, relief and tax shipments already sent remain unchanged."),
            72,162,344,25,MUTED);
        button(g,72,195,164,words("取消  Esc","Cancel  Esc"),false,this::clearConfirmation);
        button(g,251,195,164,breach?words("确认违约  Enter","Break pact  Enter"):words("确认  Enter","Confirm  Enter"),true,this::sign);
    }
    private void history(PoseStack g,History h){
        button(g,14,66,156,"F  "+(dynasty==ALL?words("全部王朝","All dynasties"):dynasty(house,dynasty)),
            dynasty!=ALL,this::filter);
        line(g,h.legacy()?unknown():words("按新到旧 · 点记录指路","Newest first · Select a waypoint"),177,70,151,MUTED);
        button(g,335,66,43,"◀",false,()->nextPage(-1));
        line(g,(index+1)+" / "+h.pages(),390,70,38,GOLD);
        button(g,430,66,43,"▶",false,()->nextPage(1));
        int n=h.rulers().size()+h.events().size();
        if(n==0)line(g,words("尚无对应的记录。","No entries for this selection."),28,122,426,MUTED);
        for(int i=0;i<n;i++){
            int y=89+i*24;
            boolean hot=in(mx,my,14,y,459,22);
            box(g,14,y,459,22,row==i?GOLD:TAUPE,hot?0xff35545a:INK);
            String first,detail;int site;
            if(section==Section.REIGNS){
                var r=h.rulers().get(i);
                String end=r.end()<0?words("至今","now"):Integer.toString(r.end());
                first=watch(r.at())+" – "+end+"    "+dynasty(house,r.dynasty())+words(" 第 "+r.number()+" 任"," · Reign "+r.number());
                detail=(r.name().isEmpty()?player():r.name())+" · "+method(r.how(),r.number());
                site=0;
            }else{
                var e=h.events().get(i);
                site=e.site();
                first=watch(e.at())+"    "+dynasty(house,e.dynasty());
                var town=Chronicle.current.town(site);
                String place=town==null?"":town.name+" · ";
                detail=place+event(e);
            }
            line(g,first,20,y+2,447,PALE);line(g,detail,20,y+12,447,IVORY);
            if(hot)tip=first+"\n"+detail+"\n"+words("点击设置或取消指引","Click to set or clear waypoint");
            int selected=i;
            hits.add(new Hit(14,y,459,22,()->{row=selected;mark(site);}));
        }
    }
    private void digest(PoseStack g,Digest data){
        box(g,14,67,459,168,TAUPE,INK);
        line(g,words("每国保存最近 12 任与 24 项大事。其余按 400 轮分段汇总。",
            "Each realm keeps 12 reigns and 24 milestones. Older records are grouped by 400 watches."),25,80,435,GOLD);
        int y=105;
        for(int i=data.periods().size()-1;i>=0;i--){
            var p=data.periods().get(i);
            String dates=watch(p.first())+" – "+Math.min(page.turn(),p.first()+399L);
            line(g,dates,25,y,192,PALE);line(g,totals(p.reigns(),p.events()),225,y,234,IVORY);
            y+=19;
        }
        line(g,words("更早记录","Earlier records"),25,190,192,MUTED);
        line(g,totals(data.olderReigns(),data.olderEvents()),225,190,233,MUTED);
        line(g,data.legacy()?unknown():words("本卷只记已发生的交接与里程碑。","Only recorded changes appear in this summary."),25,214,433,MUTED);
    }
    private String totals(long rulers,long events){
        return words(rulers+" 任君主 · "+events+" 项大事",rulers+" reigns · "+events+" milestones");
    }
    private String help(){
        if(noticeTicks>0)return notice;
        return switch(section){
            case THRONE,DIGEST->words("← → 选国 · 1–5 切页 · Esc 返回","← → realm · 1–5 tabs · Esc back");
            case TREATIES->words("← → 选国 · ↑ ↓ 选对方 · 字母键查看条款","← → realm · ↑ ↓ partner · A / B / C review terms");
            case REIGNS,EVENTS->words("↑ ↓ 选记录 · Enter 指路 · F 选朝 · PgUp / PgDn 翻页",
                "↑ ↓ entry · Enter waypoint · F dynasty · PgUp / PgDn pages");
        };
    }
    @Override public void render(PoseStack g,int x,int y,float partial){
        if(!here()){onClose();return;}
        mx=(int)((x-ox)/scale);my=(int)((y-oy)/scale);hits.clear();tip="";
        renderBackground(g);
        g.pushPose();g.translate(ox,oy,0);g.scale(scale,scale,1);
        box(g,0,0,W,H,EDGE,0xff69472a);box(g,2,2,W-4,H-4,GOLD,INK);box(g,5,5,W-10,H-10,TAUPE,NAVY);
        header(g);
        if(page==null||sending){
            String status=sending?words("正在核对签署资格…","Checking the signature…"):words("调阅中…","Fetching records…");
            line(g,status,172,126,240,MUTED);
        }else if(page.content() instanceof Throne t)throne(g,t);
        else if(page.content() instanceof Treaties t)treaties(g,t);
        else if(page.content() instanceof History h)history(g,h);
        else if(page.content() instanceof Digest d)digest(g,d);
        line(g,help(),15,245,353,noticeTicks>0?GOLD:MUTED);
        if(page!=null)line(g,watch(page.turn()),376,245,96,PALE);
        if(confirm!=null&&page!=null&&page.content() instanceof Treaties t)confirmation(g,t);
        if(!tip.isBlank()){
            int w=Math.min(410,Math.max(80,font.width(tip)+12));
            var lines=font.split(new TextComponent(tip),w-12);
            int h=8+lines.size()*12;
            int a=Math.max(8,Math.min(W-w-8,mx-w/2)),b=my>h+12?my-h-4:Math.min(H-h-8,my+15);
            box(g,a,b,w,h,EDGE,INK);
            for(int i=0;i<lines.size();i++)font.draw(g,lines.get(i),a+6,b+5+12*i,IVORY);
        }
        g.popPose();
    }
    @Override public boolean mouseClicked(double xx,double yy,int button){
        if(button>1&&key.matchesMouse(button)){onClose();return true;}
        if(button!=0)return false;
        int x=(int)((xx-ox)/scale),y=(int)((yy-oy)/scale);
        for(var hit:hits)if(in(x,y,hit.x,hit.y,hit.w,hit.h)){turn();hit.click.run();return true;}
        return false;
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(delta==0||confirm!=null||sending)return false;
        int dir=delta>0?-1:1;
        switch(section){
            case REIGNS,EVENTS->nextPage(dir);
            case TREATIES->nextPartner(dir);
            default->select(house+dir,section);
        }
        turn();return true;
    }
    private void vertical(int dir){
        if(section==Section.TREATIES)nextPartner(dir);
        else if(page!=null&&page.content() instanceof History h){
            int count=h.rulers().size()+h.events().size();
            row=count==0?0:Math.floorMod(row+dir,count);
        }else select(house+dir,section);
    }
    private void activate(){
        if(page==null||!(page.content() instanceof History h))return;
        if(row<h.rulers().size())mark(0);
        else if(row<h.events().size())mark(h.events().get(row).site());
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(key.matches(code,scan)){onClose();return true;}
        if(code==GLFW.GLFW_KEY_ESCAPE){
            if(confirm==null)goBack();else clearConfirmation();
            turn();return true;
        }
        if(sending)return true;
        if(confirm!=null){
            if(code==GLFW.GLFW_KEY_ENTER||code==GLFW.GLFW_KEY_KP_ENTER){turn();sign();}
            return true;
        }
        if(code>=GLFW.GLFW_KEY_1&&code<=GLFW.GLFW_KEY_5){
            select(house,Section.values()[code-GLFW.GLFW_KEY_1]);
        }else if(code>=GLFW.GLFW_KEY_A&&code<=GLFW.GLFW_KEY_C&&page!=null&&page.content() instanceof Treaties t){
            var choices=options(t);int i=code-GLFW.GLFW_KEY_A;
            if(i<choices.length)choose(choices[i]);
        }else switch(code){
            case GLFW.GLFW_KEY_TAB->select(house,Section.values()[Math.floorMod(section.ordinal()+(hasShiftDown()?-1:1),5)]);
            case GLFW.GLFW_KEY_LEFT->select(house-1,section);
            case GLFW.GLFW_KEY_RIGHT->select(house+1,section);
            case GLFW.GLFW_KEY_UP->vertical(-1);
            case GLFW.GLFW_KEY_DOWN->vertical(1);
            case GLFW.GLFW_KEY_PAGE_UP->nextPage(-1);
            case GLFW.GLFW_KEY_PAGE_DOWN->nextPage(1);
            case GLFW.GLFW_KEY_F->filter();
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER->activate();
            default->{return super.keyPressed(code,scan,mods);}
        }
        turn();return true;
    }
}
