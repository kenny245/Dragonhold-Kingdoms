package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import java.util.*;
import static realm.kingdoms.client.Compass.*;
import static realm.kingdoms.client.FrontierBook.*;
import static realm.kingdoms.Decree.Action.*;

/** The royal desk uses the same live report and scale as the frontier atlas. */
final class Council extends Screen {
    private record Button(int x,int y,int w,int h,Runnable click){}
    private final List<Button> buttons=new ArrayList<>();
    private final FrontierBook back;
    private int house,town,person,ox,oy,mx,my,tab,confirm;
    private Decree pending;
    private int units=20,recipient;
    private float scale;
    private String tip="";

    Council(FrontierBook back,int realm,int place){
        super(new TextComponent("龙冠诸国 · 王廷"));
        this.back=back;house=realm;town=place;
    }
    @Override protected void init(){
        scale=Math.min(2.65f,Math.min((width-8)/(float)W,(height-8)/(float)H));
        ox=Math.round((width-W*scale)/2);oy=Math.round((height-H*scale)/2);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){if(confirm>0&&--confirm==0)pending=null;}
    private void choose(int h){house=Math.floorMod(h,8);town=person=0;pending=null;}
    private void select(int id){town=id;pending=null;}
    private boolean allowed(){return house==Crown.HOME&&Chronicle.owner;}
    private void line(PoseStack g,String s,int x,int y,int w,int color){
        String part=font.plainSubstrByWidth(s,w);
        font.draw(g,part,x,y,color);
        if(!part.equals(s)&&in(mx,my,x,y-2,w,13))tip=s;
    }
    private void button(PoseStack g,int x,int y,int w,String text,boolean selected,Runnable click){
        boolean hot=in(mx,my,x,y,w,16);
        box(g,x,y,w,16,selected||hot?GOLD:TAUPE,selected?0xff74452a:hot?0xff35545a:INK);
        line(g,text,x+Math.max(4,(w-font.width(text))/2),y+4,w-7,selected||hot?GOLD:IVORY);
        buttons.add(new Button(x,y,w,16,click));
    }
    private void header(PoseStack g,Expanse.Realm r){
        line(g,RoyalText.words("王廷  ·  ","Court  ·  ")+RoyalText.realm(house),15,21,138,GOLD);
        for(int i=0;i<8;i++){
            int h=i,x=154+i*26;
            boolean hot=in(mx,my,x,12,24,25);
            box(g,x,12,24,25,h==house||hot?GOLD:TAUPE,h==house?0xff74452a:INK);
            art(g,FLAGS[h],x+4,14,16,20,32,40);
            if(hot)tip=Crown.of(h).name();
            buttons.add(new Button(x,12,24,25,()->choose(h)));
        }
        button(g,396,16,76,RoyalText.words("返回拓境志","Back"),false,this::back);
        line(g,"王都直辖  ·  "+Crown.of(house).places()[0],16,47,182,IVORY);
        line(g,"在位  ·  "+r.peers.sovereign(house),209,47,259,GOLD);
        String[] tabs={"名册","封地","财赋","王令","继承"};
        for(int i=0;i<tabs.length;i++){
            int section=i;
            button(g,208+53*i,62,49,tabs[i],tab==i,()->{tab=section;pending=null;});
        }
    }
    private void lands(PoseStack g,Expanse m,Expanse.Realm r){
        var list=m.towns.stream().filter(t->t.occupier==house&&t.stage>=1).toList();
        int i=list.indexOf(m.town(town));
        if(i<0){town=list.isEmpty()?0:list.get(0).id;i=0;}
        int first=i/5*5;
        box(g,12,62,181,191,TAUPE,INK);
        line(g,"王库  ·  "+(allowed()?"可执王印":"只读"),20,71,165,GOLD);
        line(g,r.balance(),20,86,166,IVORY);
        if(in(mx,my,20,70,168,28))tip=RoyalText.words("只用公账，私产归原主","Only royal stores are used.");
        button(g,19,100,81,RoyalText.words("王朝  V","Dynasty V"),false,()->RoyalBook.throne(this,house));
        button(g,104,100,81,RoyalText.words("外交  D","Diplomacy D"),false,()->RoyalBook.treaties(this,house));
        line(g,"边镇  "+list.size(),20,121,80,GOLD);
        if(list.size()>5){
            int next=first+5<list.size()?first+5:0;
            button(g,122,117,62,"下一页",false,()->select(list.get(next).id));
        }
        if(list.isEmpty())line(g,"落营后可查地方治理权",20,146,164,MUTED);
        for(int j=first;j<Math.min(first+5,list.size());j++){
            var t=list.get(j);
            boolean waiting=t.writ!=null&&t.writ.state==Writ.State.PETITION||Petition.current(m,t)!=Petition.NONE;
            button(g,19,136+(j-first)*18,166,(waiting?"! ":"")+t.name+" · "+m.governor(t),t.id==town,()->select(t.id));
        }
        if(town!=0)button(g,19,230,166,target==128+town?"取消边镇指引":"前往所选边镇",false,()->back.guide(town));
    }
    private void roster(PoseStack g,Expanse m,Peerage peers){
        var selected=peers.find(person);
        if(selected==null&&!peers.members.isEmpty()){selected=peers.members.get(0);person=selected.id;}
        int i=0;
        for(var n:peers.members){
            int x=208+(i%2)*131,y=86+(i/2)*19;i++;
            button(g,x,y,126,n.name()+" · "+m.office(n),n.id==person,()->person=n.id);
        }
        if(selected!=null){
            var t=m.fief(selected.id);
            String seat=t==null?Crown.of(house).places()[0]:t.name;
            line(g,selected.name()+"  ·  "+m.office(selected)+"  ·  驻 "+seat,208,168,260,IVORY);
            line(g,selected.traits(),208,183,260,PALE);
            if(selected.id!=peers.ruler)line(g,selected.attitude(),208,198,260,GREEN);
            else line(g,"王冠掌管国库与直辖领",208,198,260,GREEN);
            line(g,selected.recall(),208,213,260,MUTED);
            if(in(mx,my,208,210,260,14)&&!selected.memories.isEmpty())
                tip=String.join("\n",selected.memories.stream().map(Peerage.Memory::describe).toList());
            var seatTown=t==null?m.town(town):t;
            if(selected.id!=peers.ruler&&seatTown!=null){
                int stock=m.stores(seatTown).grain;
                var reply=selected.answer(50,stock,seatTown.provision(),seatTown.order,0,false);
                line(g,"试问征粮 50 · "+reply.answer().label+" · "+reply.reason(),208,232,260,IVORY);
                if(in(mx,my,208,228,260,17))tip="试问由此人治理"+seatTown.name+"，按现有粮 "+stock+" 估算，不实际征收。\n"+reply.reason();
            }else line(g,"封地保留盈余，领主负责民生、纳贡与应召。",208,232,260,IVORY);
        }
    }
    private void succession(PoseStack g,Expanse m,Peerage peers){
        var history=peers.line;
        var heir=peers.find(history.heir);
        String who=heir==null?"尚未指定":heir.name()+" · "+m.office(heir);
        line(g,"继承人  ·  "+who,208,86,260,GOLD);
        int i=0;
        for(var n:peers.members)if(n.id!=peers.ruler){
            String reason=Succession.ineligible(m,house,n.id);
            int x=208+(i%3)*88,y=101+(i/3)*19;i++;
            button(g,x,y,84,n.name()+(reason.isEmpty()?"":" ×"),person==n.id,()->{person=n.id;pending=null;});
            if(in(mx,my,x,y,84,16))tip=m.office(n)+" · "+n.attitude()+"\n"+(reason.isEmpty()?"有资格承继":reason);
        }
        if(peers.find(person)==null||person==peers.ruler)person=history.heir;
        String qualification=person==0?"请选择人选":Succession.ineligible(m,house,person);
        line(g,qualification.isEmpty()?"具备资格 · "+peers.find(person).name():qualification,208,146,260,
            qualification.isEmpty()?GREEN:PALE);
        if(allowed()){
            var select=Decree.designate(m,house,person);
            command(g,208,161,126,"指定继承人",select,person==0?"请选择人选":select.refusal(m,house));
            var revoke=Decree.designate(m,house,0);
            command(g,342,161,126,"撤回指定",revoke,revoke.refusal(m,house));
        }else line(g,"封臣过半推举，未决时摄政三轮。",208,164,260,MUTED);
        line(g,history.report.isEmpty()?"尚无继承变动":history.report,208,186,260,IVORY);
        line(g,"须忠诚至少 30、在世，且未公开抗命。",208,202,260,MUTED);
        line(g,house==0?"玩家死亡、重生、离线均保留王位。":"指定优先，无人时由王室补举。",208,217,260,PALE);
        line(g,"国家领土、国库和生效的运单继续保留。",208,232,260,MUTED);
    }
    private void command(PoseStack g,int x,int y,int w,String label,Decree request,String reason){
        if(!reason.isEmpty()){
            box(g,x,y,w,16,TAUPE,INK);
            line(g,label,x+Math.max(3,(w-font.width(label))/2),y+4,w-6,MUTED);
            if(in(mx,my,x,y,w,16))tip=reason;
            return;
        }
        boolean second=request.equals(pending);
        button(g,x,y,w,second?(w<82?"确认":"确认"+label):label,second,()->{
            if(second){Chronicle.issue(request);pending=null;}
            else{pending=request;confirm=80;}
        });
    }
    private void order(PoseStack g,int x,int y,int w,String label,Expanse m,Expanse.Town t,Decree.Action act,int choice,int amount){
        var request=Decree.request(m,t,act,choice,amount);
        command(g,x,y,w,label,request,allowed()?request.refusal(m,house):"仅本国君主可下令");
    }
    private void manor(PoseStack g,Expanse m,Expanse.Town t){
        String how=t.lord==0?"王库负担建设和救济，直接调遣":"地方保留盈余、承担开支并应召";
        line(g,t.name+" · "+m.governor(t)+"    民心 "+t.order,208,87,260,GOLD);
        line(g,how,208,102,260,PALE);
        line(g,(t.lord==0?"王库  ":"地方  ")+m.stores(t).balance(),208,117,260,GREEN);
        if(t.lord==0&&!t.local.empty())
            line(g,"暂存  "+t.local.balance(),208,132,260,MUTED);
        else line(g,"领民私产、床位和王旗不变",208,132,260,MUTED);
        if(!allowed())return;
        int i=0;
        for(var n:m.realms[house].peers.members)if(m.candidate(house,n.id)){
            int x=208+(i%3)*88,y=147+(i/3)*19;i++;
            button(g,x,y,84,n.name(),person==n.id,()->{person=n.id;pending=null;});
            if(in(mx,my,x,y,84,16))tip=n.traits()+"\n"+n.attitude();
        }
        var candidate=m.candidate(house,person)?m.realms[house].peers.find(person):null;
        line(g,candidate==null?"选择一位无封地的候选人":candidate.name()+" · "+candidate.attitude(),208,190,260,IVORY);
        int who=pending!=null?pending.choice():candidate==null?0:person;
        line(g,Manors.terms(m,t,who),208,206,260,Manors.popular(m,t)?TERRA:PALE);
        command(g,208,228,126,t.lord==0?"分封":"换任",Decree.request(m,t,APPOINT,person,0),
                candidate==null?"请先选择人选":Manors.refusal(m,house,t,person));
        if(t.lord!=0)order(g,342,228,126,"收回直辖",m,t,APPOINT,0,0);
    }
    private void receipt(PoseStack g,Expanse m,int y,Accounts.Shipment s,String name){
        if(s==null){line(g,name+" · 暂无记录",208,y,260,MUTED);return;}
        line(g,name+" "+s.route(m)+" · "+s.progress(m.turn),208,y,260,s.moving()?PALE:GREEN);
        if(in(mx,my,208,y-2,260,13))tip=s.route(m)+" · 第 "+s.sent+" 轮启运\n"+s.progress(m.turn);
    }
    private void accounts(PoseStack g,Expanse m,Expanse.Town t){
        var a=t.accounts;
        line(g,t.name+" · "+(t.lord==0?"直辖":t.local.balance()),208,85,260,GOLD);
        if(t.lord!=0){
            String time=m.turn<a.exempt?"免至 "+a.exempt+" 轮":"下次 "+Math.max(0,a.next-m.turn)+" 轮后";
            line(g,"日贡 "+a.rate+"  欠 "+a.owed+"  留粮 "+t.provision()+"  "+time,208,99,260,IVORY);
            int i=0;
            for(int amount:new int[]{0,10,20,50})
                order(g,208+43*i++,113,41,"征"+amount,m,t,RATE,0,amount);
            order(g,380,113,42,"免征",m,t,WAIVE,0,0);
            order(g,425,113,43,"延期",m,t,DEFER,0,0);
            line(g,a.notice.isEmpty()?"每 20 轮征收。免征清原欠，延期只改征期。":a.notice,208,135,260,MUTED);
        }else{
            line(g,"王库直接负担建设与救济，无须向本镇征税。",208,104,260,IVORY);
            line(g,"发粮到镇直接赈济，木、石和金由王库统管。",208,123,260,MUTED);
        }
        line(g,"调拨 · 两轮后到达",208,154,130,IVORY);
        for(int i=0;i<3;i++){
            int n=i==0?10:i==1?20:50;
            button(g,341+43*i,150,41,""+n,n==units,()->{units=n;pending=null;});
        }
        for(int job=1;job<=4;job++)order(g,208+(job-1)*50,172,48,Accounts.GOODS[job]+units,m,t,AID,job,units);
        order(g,408,172,60,"退运",m,t,RECALL,0,0);
        receipt(g,m,196,a.tax,"贡赋");
        receipt(g,m,211,a.aid,"救济");
        line(g,"再点一次确认 · 悬停查看受阻原因或收据",208,233,260,MUTED);
    }
    private void orders(PoseStack g,Expanse m,Expanse.Town t){
        var w=t.writ;
        boolean hearing=w!=null&&w.state==Writ.State.PETITION;
        String brief=w==null?"尚未发令":w.summary(m);
        if(m.turn<t.defiantUntil)brief+=" · 抗命余 "+(t.defiantUntil-m.turn)+" 轮";
        line(g,t.name+" · "+brief,208,85,260,GOLD);
        line(g,w==null?"发令后一轮答复，候复时可亲赴当地。":(w.reply==null?"":"回函 · ")+w.reason,208,99,260,IVORY);
        line(g,w==null?"向封地征粮或求援，可调遣已建岗哨。":w.progress(),208,112,260,hearing?TERRA:GREEN);
        if(hearing){
            order(g,208,125,126,"准许答复",m,t,ALLOW,0,0);
            order(g,342,125,126,"坚持原令",m,t,INSIST,0,0);
        }else{
            var others=m.towns.stream().filter(z->z.occupier==house&&z.stage>0&&z!=t).toList();
            int i=others.indexOf(m.town(recipient));
            if(i<0)recipient=others.isEmpty()?0:others.get(0).id;
            order(g,208,125,56,"征粮50",m,t,DEMAND,0,50);
            order(g,267,125,52,"召一岗",m,t,CALL,0,0);
            order(g,322,125,59,"援粮20",m,t,SUPPORT,recipient,20);
            if(recipient>0){
                int next=others.get((Math.max(i,0)+1)%others.size()).id;
                button(g,384,125,84,"→ "+m.town(recipient).name,false,()->{recipient=next;pending=null;});
                if(in(mx,my,384,125,84,16))tip="点击切换受援镇，左侧选择出粮的封地。";
            }
        }
        int i=0;
        for(var d:Development.values())order(g,208+i++*66,145,62,d.label,m,t,FOCUS,d.ordinal(),0);
        var job=t.focus==Development.AUTO?t.project:t.focus;
        String held=job.obstacle(m,t);
        line(g,t.focus.label+" · "+(job==Development.AUTO?"日常经营":job.label+" "+t.progressLocal+"/3")+
            "  "+(held.isEmpty()?t.lastJob:held),208,166,260,PALE);
        var plea=Petition.current(m,t);
        String source=plea==Petition.APPEAL||plea==Petition.NONE?"":t.lord==0?"镇民 · ":"领主 · ";
        String request=hearing&&plea==Petition.NONE?"另无地方请愿":source+plea.text;
        line(g,request+"   现粮 "+m.stores(t).grain+" / 留 "+t.provision(),208,181,260,plea==Petition.NONE?MUTED:TERRA);
        if(plea!=Petition.NONE){
            order(g,208,195,126,plea.remedy(t),m,t,GRANT,plea.ordinal(),0);
            order(g,342,195,126,"驳回请愿",m,t,DENY,plea.ordinal(),0);
        }else line(g,"选择行动后再点确认 · 悬停查看受阻原因",208,199,260,MUTED);
        line(g,t.service==null?"应召者须在岗，出发后在王都服役 8 轮":t.service.status(m.turn),208,217,260,IVORY);
        line(g,"亲赈 · 潜行持普通小麦右击领主，按缺口交付",208,232,260,MUTED);
    }
    @Override public void render(PoseStack g,int x,int y,float partial){
        var m=Chronicle.current;
        if(m==null){onClose();return;}
        var r=m.realms[house];
        mx=(int)((x-ox)/scale);my=(int)((y-oy)/scale);buttons.clear();tip="";
        renderBackground(g);
        g.pushPose();g.translate(ox,oy,0);g.scale(scale,scale,1);
        box(g,0,0,W,H,EDGE,0xff69472a);box(g,2,2,W-4,H-4,GOLD,INK);box(g,5,5,W-10,H-10,TAUPE,NAVY);
        header(g,r);lands(g,m,r);
        if(tab==0)roster(g,m,r.peers);
        else if(tab==4)succession(g,m,r.peers);
        else if(town==0)line(g,"须有已落营的边镇。可在拓境志签发拓境令。",208,98,260,MUTED);
        else if(tab==1)manor(g,m,m.town(town));
        else if(tab==2)accounts(g,m,m.town(town));
        else orders(g,m,m.town(town));
        if(!tip.isEmpty()){
            String[] lines=tip.split("\n");
            int w=Math.min(W-20,Arrays.stream(lines).mapToInt(font::width).max().orElse(0)+12);
            int h=4+lines.length*12;
            int a=Math.max(8,Math.min(W-w-8,mx-w/2)),b=my>h+12?my-h-4:my+15;
            box(g,a,b,w,h,EDGE,INK);
            for(int i=0;i<lines.length;i++)font.draw(g,font.plainSubstrByWidth(lines[i],w-10),a+5,b+4+i*12,IVORY);
        }
        g.popPose();
    }
    private void back(){realm=house;place=town;minecraft.setScreen(back);}
    @Override public boolean mouseClicked(double xx,double yy,int button){
        if(button!=0)return false;
        int x=(int)((xx-ox)/scale),y=(int)((yy-oy)/scale);
        for(var b:buttons)if(in(x,y,b.x,b.y,b.w,b.h)){turn();b.click.run();return true;}
        return false;
    }
    @Override public boolean keyPressed(int code,int scan,int mods){
        if(key.matches(code,scan)){onClose();return true;}
        switch(code){
            case GLFW.GLFW_KEY_TAB,GLFW.GLFW_KEY_ESCAPE,GLFW.GLFW_KEY_4->back();
            case GLFW.GLFW_KEY_V->{RoyalBook.throne(this,house);return true;}
            case GLFW.GLFW_KEY_D->{RoyalBook.treaties(this,house);return true;}
            case GLFW.GLFW_KEY_LEFT->choose(house-1);
            case GLFW.GLFW_KEY_RIGHT->choose(house+1);
            default->{return super.keyPressed(code,scan,mods);}
        }
        turn();return true;
    }
}
