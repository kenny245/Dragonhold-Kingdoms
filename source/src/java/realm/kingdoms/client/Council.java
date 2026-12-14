package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.TextComponent;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;
import java.util.*;
import static realm.kingdoms.client.Compass.*;
import static realm.kingdoms.client.FrontierBook.*;

/** The royal desk uses the same live report and scale as the frontier atlas. */
final class Council extends Screen {
    private record Button(int x,int y,int w,int h,Runnable click){}
    private final List<Button> buttons=new ArrayList<>();
    private final FrontierBook back;
    private int house,town,person,ox,oy,mx,my;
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
    private void choose(int h){house=Math.floorMod(h,8);town=person=0;}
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
        line(g,"王廷  ·  "+Crown.of(house).name(),15,21,138,GOLD);
        for(int i=0;i<8;i++){
            int h=i,x=154+i*26;
            boolean hot=in(mx,my,x,12,24,25);
            box(g,x,12,24,25,h==house||hot?GOLD:TAUPE,h==house?0xff74452a:INK);
            art(g,FLAGS[h],x+4,14,16,20,32,40);
            if(hot)tip=Crown.of(h).name();
            buttons.add(new Button(x,12,24,25,()->choose(h)));
        }
        button(g,396,16,76,"返回拓境志",false,this::back);
        line(g,"王都直辖  ·  "+Crown.of(house).places()[0],16,47,182,IVORY);
        line(g,"在位  ·  "+r.peers.sovereign(house),209,47,259,GOLD);
    }
    private void lands(PoseStack g,Expanse m,Expanse.Realm r){
        var list=m.towns.stream().filter(t->t.occupier==house&&t.stage>=1).toList();
        int i=list.indexOf(m.town(town));
        if(i<0){town=list.isEmpty()?0:list.get(0).id;i=0;}
        int first=i/5*5;
        box(g,12,62,181,191,TAUPE,INK);
        line(g,"王库  ·  "+(house==0&&Chronicle.owner?"可执王印":"只读"),20,71,165,GOLD);
        line(g,"粮 "+r.grain+"   木 "+r.wood+"   石 "+r.stone+"   金 "+r.treasury,20,86,166,IVORY);
        line(g,"只用公账，私产归原主",20,101,166,MUTED);
        line(g,"边镇  "+list.size(),20,121,80,GOLD);
        if(list.size()>5){
            int next=first+5<list.size()?first+5:0;
            button(g,122,117,62,"下一页",false,()->town=list.get(next).id);
        }
        if(list.isEmpty())line(g,"落营后可查地方治理权",20,146,164,MUTED);
        for(int j=first;j<Math.min(first+5,list.size());j++){
            var t=list.get(j);
            button(g,19,136+(j-first)*18,166,t.name+" · "+m.governor(t),t.id==town,()->town=t.id);
        }
        if(town!=0)button(g,19,230,166,target==128+town?"取消边镇指引":"前往所选边镇",false,()->back.guide(town));
    }
    private void roster(PoseStack g,Expanse m,Peerage peers){
        var selected=peers.find(person);
        if(selected==null&&!peers.members.isEmpty()){selected=peers.members.get(0);person=selected.id;}
        line(g,"名册  ·  空手右击本人可交谈",208,70,260,GOLD);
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
                int stock=m.realms[house].grain;
                var reply=selected.answer(50,stock,seatTown.provision(),seatTown.order,0,false);
                line(g,"试问征粮 50 · "+reply.answer().label+" · "+reply.reason(),208,232,260,IVORY);
                if(in(mx,my,208,228,260,17))tip="试问由此人治理"+seatTown.name+"，按现有粮 "+stock+" 估算，不实际征收。\n"+reply.reason();
            }else line(g,"封地保留盈余，领主负责民生、纳贡与应召。",208,232,260,IVORY);
        }
    }
    @Override public void render(PoseStack g,int x,int y,float partial){
        var m=Chronicle.current;
        if(m==null){onClose();return;}
        var r=m.realms[house];
        mx=(int)((x-ox)/scale);my=(int)((y-oy)/scale);buttons.clear();tip="";
        renderBackground(g);
        g.pushPose();g.translate(ox,oy,0);g.scale(scale,scale,1);
        box(g,0,0,W,H,EDGE,0xff69472a);box(g,2,2,W-4,H-4,GOLD,INK);box(g,5,5,W-10,H-10,TAUPE,NAVY);
        header(g,r);lands(g,m,r);roster(g,m,r.peers);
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
            case GLFW.GLFW_KEY_LEFT->choose(house-1);
            case GLFW.GLFW_KEY_RIGHT->choose(house+1);
            default->{return super.keyPressed(code,scan,mods);}
        }
        turn();return true;
    }
}
