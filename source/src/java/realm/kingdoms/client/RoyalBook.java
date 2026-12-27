package realm.kingdoms.client;

import net.minecraft.client.gui.GuiGraphics;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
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
        super(Component.literal(words("王廷 · 历代与外交","Royal court · History and diplomacy")));
        this.back=back;this.house=house;this.section=section;
        partner=house==0?1:0;
        level=Minecraft.getInstance().level;
    }
    static void throne(Screen back,int house){show(back,house,Section.THRONE);}
    static void treaties(Screen back,int house){show(back,house,Section.TREATIES);}
    static void treatiesAt(Screen back,int target){
        var screen=new RoyalBook(back,0,Section.TREATIES);
        if(target>=1&&target<=7)screen.partner=target;
        Minecraft.getInstance().setScreen(screen);
    }
    static void history(Screen back,int house){show(back,house,Section.EVENTS);}
    private static void show(Screen back,int house,Section section){
        var mc=Minecraft.getInstance();
        turn();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD){
            mc.setScreen(new net.minecraft.client.gui.screens.AlertScreen(()->mc.setScreen(back),
                Component.literal(words("王廷","Royal court")),
                Component.literal(words("请回到主世界查看王廷文书。","Return to the Overworld to read court papers."))));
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
        int point=city?Chronicle.current.capital(house):128+site;
        if(city?Gazette.client==null||Gazette.client.find(point)==null:
            t==null||t.fallen()||t.awaitingSite()||t.stage<1){
            flash(words("当前没有可用的地点","This destination is unavailable."));return;
        }
        target=target==point?-1:point;
        flash(target<0?words("指引已清除","Waypoint cleared"):
            words("正在指引 · ","Waypoint · ")+(city?realm(house):t.name));
    }
    private void line(GuiGraphics g,String text,int x,int y,int w,int color){
        int width=font.width(text);
        if(width<=w){g.drawString(font,text,x,y,color,false);return;}
        float s=(float)w/width;
        g.pose().pushPose();g.pose().translate(x,y+(1-s)*4,0);g.pose().scale(s,s,1);g.drawString(font,text,0,0,color,false);g.pose().popPose();
        if(in(mx,my,x,y-2,w,13))tip=text;
    }
    private void paragraph(GuiGraphics g,String text,int x,int y,int w,int h,int color){
        var lines=font.split(Component.literal(text),w);
        float s=Math.min(1f,h/(12f*Math.max(1,lines.size())));
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(s,s,1);
        int i=0;
        for(var part:lines)g.drawString(font,part,0,12*i++,color,false);
        g.pose().popPose();
        if(s<1&&in(mx,my,x,y,w,h))tip=text;
    }
    private void button(GuiGraphics g,int x,int y,int w,String label,boolean selected,Runnable click){
        button(g,x,y,w,label,OakTheme.Tone.OAK,selected,click);
    }
    private void button(GuiGraphics g,int x,int y,int w,String label,OakTheme.Tone tone,boolean selected,Runnable click){
        boolean hot=in(mx,my,x,y,w,16);
        int fg=OakTheme.bevelButton(g,x,y,w,16,tone,hot,selected,click!=null);
        line(g,label,x+Math.max(4,(w-font.width(label))/2),y+4,w-8,fg);
        if(click!=null)hits.add(new Hit(x,y,w,16,click));
    }
    private void header(GuiGraphics g){
        line(g,words("王朝与外交 · ","Court · ")+realm(house),15,21,136,OakTheme.crestInk(AtlasNames.banner(house)));
        for(int i=0;i<8;i++){
            int h=i,x=154+i*26;
            boolean hot=in(mx,my,x,12,24,25);
            OakTheme.card(g,x,12,24,25,h==house?OakTheme.VELLUM_SEL:hot?OakTheme.VELLUM_HOVER:OakTheme.VELLUM_CARD,
                h==house?OakTheme.COPPER_DARK:hot?OakTheme.COPPER:OakTheme.BORDER_WARM);
            art(g,FLAGS[AtlasNames.banner(h)],x+4,14,16,20,32,40);
            if(hot)tip=realm(h);
            hits.add(new Hit(x,12,24,25,()->select(h,section)));
        }
        button(g,394,16,79,words("返回  Esc","Back  Esc"),OakTheme.Tone.OAK,false,this::goBack);
        for(var tab:Section.values()){
            int i=tab.ordinal(),tx=14+92*i;
            boolean hot=in(mx,my,tx,43,89,17);
            int fg=OakTheme.tab(g,tx,43,89,17,section==tab,hot);
            String lbl=(i+1)+"  "+section(tab);
            line(g,lbl,tx+Math.max(4,(89-font.width(lbl))/2),48,81,fg);
            hits.add(new Hit(tx,43,89,17,()->select(house,tab)));
        }
    }
    private void throne(GuiGraphics g,Throne t){
        boolean regency=t.until()>0;
        String holder=house==0?player():t.holder().isEmpty()?words("王廷议会","Royal council"):t.holder();
        OakTheme.card(g,14,67,219,168,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        OakTheme.card(g,239,67,234,168,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        OakTheme.card(g,23,77,32,39,OakTheme.VELLUM_RECESS,OakTheme.BORDER_DARK);
        art(g,FLAGS[AtlasNames.banner(house)],25,79,28,35,32,40);
        line(g,dynasty(house,t.dynasty()),61,81,161,OakTheme.crestInk(AtlasNames.banner(house)));
        if(Chronicle.current.dead(house)){
            line(g,words("王国覆灭","Kingdom dissolved"),61,101,161,OakTheme.INK);
            line(g,watch(Chronicle.current.realms[house].extinct-1),24,123,198,OakTheme.INK_GOLD);
            line(g,words("王位废止 · 停止继承与签约","Throne and treaties ended"),251,80,210,OakTheme.INK);
            line(g,words("可在国史查阅历代君主","See the annals for former rulers"),251,99,210,OakTheme.INK);
            return;
        }
        String ordinal=t.number()>0?words("本朝第 "+t.number()+" 任","Reign "+t.number()):unknown();
        line(g,regency?words("摄政过渡中","Regency in progress"):ordinal,61,101,161,OakTheme.INK);
        line(g,(regency?words("摄政：","Regent: "):words("君主：","Ruler: "))+holder,24,123,198,OakTheme.INK_GOLD);
        line(g,words("前任：","Predecessor: ")+(t.former().isEmpty()?
            (t.legacy()?unknown():words("无","None")):t.former()),24,140,198,OakTheme.INK);
        line(g,t.dynasty()==0?unknown():words("建朝于 ","Founded ")+watch(t.began()),24,157,198,OakTheme.INK_MUTE);
        String report=(regency?words("前任：","Last ruler: "):"")+method(t.how(),t.number());
        paragraph(g,report,24,175,198,27,OakTheme.INK_GOLD);
        line(g,t.how()==null?unknown():(t.legacy()&&t.how()==Annals.Accession.LEGACY?unknown():
            words("即位于 ","Crowned ")+watch(t.start())),24,213,198,OakTheme.INK_MUTE);
        String seat=regency?words("摄政还剩 "+Math.max(0,t.until()-page.turn())+" 轮（期间暂停签约）",
            "Regency · "+Math.max(0,t.until()-page.turn())+" watches left"):
            words("签约人：","Signatory: ")+holder;
        line(g,seat,251,80,210,OakTheme.INK_GOLD);
        String heir=t.heir().isEmpty()?words("尚未指定","Undesignated"):t.heir();
        line(g,words("继承人：","Heir: ")+heir,251,99,210,OakTheme.INK);
        String fact;
        if(house==0)fact=words("王位永归你所有，战死重生也不会易主。","Your crown is yours forever, even after death.");
        else if(regency)fact=words("第 "+t.until()+" 轮重选新君。","Next election at watch "+t.until()+".");
        else if(!t.heir().isEmpty())fact=words("优先由指定继承人继位。当前忠诚 "+t.loyalty()+"（低于 30 或抗命则作废）。",
            "Designated heir takes priority. Loyalty "+t.loyalty()+" (void if below 30 or defiant).");
        else if(t.voters()==0)fact=words("目前没有合资格领主可投票，空位将由王廷暂代三轮。",
            "No eligible voters. A vacancy triggers a 3-watch regency.");
        else fact=words("未指定时，由合资格封臣过半数推举新王。","Without an heir, landed lords elect the next ruler.");
        paragraph(g,fact,251,119,210,38,OakTheme.INK_SOFT);
        line(g,words("有资格继承 "+t.eligible()+" 人 · 持封领主 "+t.voters()+" 人",
            "Eligible "+t.eligible()+" · Landed voters "+t.voters()),251,161,210,OakTheme.INK_EMERALD);
        paragraph(g,words("改朝换代后，疆土、国库和已签条约都会延续下来。",
            "Lands, treasury and pacts endure across reigns."),251,180,210,44,OakTheme.INK_MUTE);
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
    private void treaties(GuiGraphics g,Treaties t){
        OakTheme.card(g,14,67,148,168,OakTheme.VELLUM_RECESS,OakTheme.BORDER_WARM);
        int y=74;
        for(var info:t.links()){
            int other=info.partner();
            String prefix=info.waiting()?info.incoming()?"! ":"→ ":"";
            button(g,21,y,134,prefix+badge(other)+" · "+relation(info.relation()),
                info.waiting()&&info.incoming()?OakTheme.Tone.CRIMSON:OakTheme.Tone.CREAM,partner==other,()->selectPartner(other));
            if(in(mx,my,21,y,134,16))tip=realm(other)+" · "+effect(info.relation());
            y+=23;
        }
        OakTheme.card(g,168,67,305,168,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        var link=t.link(partner);
        boolean orange=house==0||partner==0;
        String state=relation(link.relation())+(link.until()==0?words(" · 自 "," · Since ")+watch(t.since()):
            words(" · 至 "," · Until ")+watch(link.until()));
        line(g,realm(house)+" × "+realm(partner)+"   "+state,177,76,286,OakTheme.INK_GOLD);
        paragraph(g,effect(link.relation()),177,92,286,24,link.relation()==Relation.HOSTILE?OakTheme.INK_CRIMSON:OakTheme.INK);
        String who=!page.owner()?result(Result.READ_ONLY):orange?
            words("可用本国王印直接签署","Sign with your royal seal"):words("只读（他国之间的外交）","Read only (foreign diplomacy)");
        if(t.letter()!=null){
            var letter=t.letter();
            line(g,realm(letter.from())+" · "+action(letter.term())+words(" · 截止 "," · Reply by ")+
                watch(link.until()==0?letter.expires():Math.min(link.until(),letter.expires())),177,120,286,OakTheme.INK_GOLD);
            String terms=letter.motive()==Reason.NONE?reason(Reason.PENDING):reason(letter.motive());
            line(g,terms+" · "+who,177,135,286,OakTheme.INK_MUTE);
            paragraph(g,effect(letter.term()),177,151,286,30,OakTheme.INK_SOFT);
        }else{
            String detail=t.reason()==Reason.NONE?reason(t.reason()):watch(t.last())+" · "+reason(t.reason());
            line(g,detail,177,120,286,OakTheme.INK_SOFT);
            line(g,who,177,135,286,OakTheme.INK_MUTE);
            var foreign=Chronicle.current.realms[partner].peers;
            String name=partner==0?player():Chronicle.current.dead(partner)?words("已灭国","Dissolved"):foreign.ruler==0?words("摄政中","Under regency"):foreign.sovereign(partner);
            line(g,words("对方君主：","Partner: ")+name,177,150,286,OakTheme.INK);
            if(t.actions().contains(Result.VACANCY))line(g,result(Result.VACANCY),177,165,286,OakTheme.INK_CRIMSON);
        }
        var choices=options(t);
        if(choices.length==0){
            String hint=t.letter()!=null?reason(Reason.PENDING):link.relation()==Relation.TRUCE?
                words("停战期满后自动恢复正常往来","Normal relations resume once truce ends."):words("眼下没有可签的条约","No pacts to sign here.");
            line(g,hint,177,188,286,OakTheme.INK_MUTE);
        }
        String blocked="";
        for(int i=0;i<choices.length;i++){
            var choice=choices[i];
            int x=177+96*i;
            boolean allowed=t.actions().get(choice.ordinal())==Result.OK;
            String label=(char)('A'+i)+"  "+action(choice);
            OakTheme.Tone cTone=choice==Action.EMBARGO||choice==Action.DECLINE?OakTheme.Tone.CRIMSON:
                choice==Action.ACCEPT||choice==Action.OPEN||choice==Action.RENEW?OakTheme.Tone.EMERALD:OakTheme.Tone.OAK;
            button(g,x,184,93,label,cTone,false,allowed?()->choose(choice):null);
            if(!allowed&&blocked.isEmpty())blocked=restriction(t,choice);
            if(in(mx,my,x,184,93,16))tip=allowed?effect(choice==Action.ACCEPT?t.letter().term():choice):restriction(t,choice);
        }
        line(g,blocked.isEmpty()?words("↑ ↓ 选国 · 先看条款，点确认签约","↑ ↓ choose realm · Review before signing"):blocked,
            177,206,286,blocked.isEmpty()?OakTheme.INK_MUTE:OakTheme.INK_CRIMSON);
        line(g,words("个人声望、通缉与赔礼请到「各国关系」办理。","For personal standing & relief, open Relations."),177,220,286,OakTheme.INK_SOFT);
    }
    private void confirmation(GuiGraphics g,Treaties t){
        hits.clear();tip="";
        g.fill(6,6,W-6,H-6,0xa0160e08);
        boolean breach=confirm==Action.EMBARGO;
        var choice=confirm==Action.ACCEPT?t.letter().term():confirm;
        OakTheme.card(g,58,44,372,179,breach?OakTheme.VELLUM_WARN:OakTheme.VELLUM_CARD,breach?OakTheme.INK_CRIMSON:OakTheme.BORDER_DARK);
        String title=action(confirm)+(confirm==Action.ACCEPT?" · "+action(choice):"");
        line(g,realm(house)+" × "+realm(partner)+" · "+title,72,57,344,breach?OakTheme.INK_CRIMSON:OakTheme.INK_GOLD);
        paragraph(g,effect(choice),72,79,344,49,OakTheme.INK);
        boolean instant=breach||confirm==Action.DECLINE||confirm==Action.ACCEPT;
        String duration=instant?words("点击确认后立刻生效。","Takes effect immediately."):
            words("国书将在下一轮送达对方，"+OFFER+" 轮内有效。","Delivered next watch; valid for "+OFFER+" watches.");
        paragraph(g,duration,72,133,344,25,OakTheme.INK_SOFT);
        paragraph(g,words("在路上的粮车和个人声望不受此次签约影响。","Shipments already en route and personal standing stay unaffected."),
            72,162,344,25,OakTheme.INK_MUTE);
        button(g,72,195,164,words("取消  Esc","Cancel  Esc"),OakTheme.Tone.CREAM,false,this::clearConfirmation);
        button(g,251,195,164,breach?words("确认撕毁条约  Enter","Break pact  Enter"):words("确认签署  Enter","Confirm  Enter"),
            breach?OakTheme.Tone.CRIMSON:OakTheme.Tone.EMERALD,true,this::sign);
    }
    private void history(GuiGraphics g,History h){
        button(g,14,66,156,"F  "+(dynasty==ALL?words("全部王朝","All dynasties"):dynasty(house,dynasty)),
            OakTheme.Tone.CREAM,dynasty!=ALL,this::filter);
        line(g,h.legacy()?unknown():words("最新在前 · 点击可导航前往","Newest first · Click to navigate"),177,70,151,OakTheme.INK_MUTE);
        button(g,335,66,43,"◀",OakTheme.Tone.CREAM,false,()->nextPage(-1));
        line(g,(index+1)+" / "+h.pages(),390,70,38,OakTheme.INK_GOLD);
        button(g,430,66,43,"▶",OakTheme.Tone.CREAM,false,()->nextPage(1));
        int n=h.rulers().size()+h.events().size();
        if(n==0)line(g,words("还没有相关记录。","No entries yet."),28,122,426,OakTheme.INK_MUTE);
        for(int i=0;i<n;i++){
            int y=89+i*24;
            boolean hot=in(mx,my,14,y,459,22);
            OakTheme.row(g,14,y,459,22,row==i,hot,i%2==1,OakTheme.crestInk(AtlasNames.banner(house)));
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
            line(g,first,20,y+2,447,OakTheme.INK_SOFT);line(g,detail,20,y+12,447,OakTheme.INK);
            if(hot)tip=first+"\n"+detail+"\n"+words("点击设为罗盘导航目标","Click to set or clear waypoint");
            int selected=i;
            hits.add(new Hit(14,y,459,22,()->{row=selected;mark(site);}));
        }
    }
    private void digest(GuiGraphics g,Digest data){
        OakTheme.card(g,14,67,459,168,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        line(g,words("各国详记近 12 任君主与 24 项大事，更早的归入总览。",
            "Recent 12 reigns and 24 milestones are kept in full; older history is summarized."),25,80,435,OakTheme.INK_GOLD);
        int y=105;
        for(int i=data.periods().size()-1;i>=0;i--){
            var p=data.periods().get(i);
            String dates=watch(p.first())+" – "+Math.min(page.turn(),p.first()+399L);
            line(g,dates,25,y,192,OakTheme.INK_SOFT);line(g,totals(p.reigns(),p.events()),225,y,234,OakTheme.INK);
            y+=19;
        }
        line(g,words("更早年代","Earlier eras"),25,190,192,OakTheme.INK_MUTE);
        line(g,totals(data.olderReigns(),data.olderEvents()),225,190,233,OakTheme.INK_MUTE);
        line(g,data.legacy()?unknown():words("此处收录各国真正发生过的王位更迭与大事件。","Summarizes recorded successions and milestones."),25,214,433,OakTheme.INK_MUTE);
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
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        if(!here()){onClose();return;}
        mx=(int)((x-ox)/scale);my=(int)((y-oy)/scale);hits.clear();tip="";
        renderBackground(g);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        OakTheme.window(g,W,H);
        header(g);
        if(page==null||sending){
            String status=sending?words("正在送出王印文书…","Sending sealed reply…"):words("正在翻阅典籍…","Loading records…");
            line(g,status,172,126,240,OakTheme.INK_MUTE);
        }else if(page.content() instanceof Throne t)throne(g,t);
        else if(page.content() instanceof Treaties t)treaties(g,t);
        else if(page.content() instanceof History h)history(g,h);
        else if(page.content() instanceof Digest d)digest(g,d);
        line(g,help(),15,245,353,noticeTicks>0?OakTheme.INK_GOLD:OakTheme.INK_MUTE);
        if(page!=null)line(g,watch(page.turn()),376,245,96,OakTheme.INK_SOFT);
        if(confirm!=null&&page!=null&&page.content() instanceof Treaties t)confirmation(g,t);
        OakTheme.tooltip(g,font,mx,my,W,H,tip);
        g.pose().popPose();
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
