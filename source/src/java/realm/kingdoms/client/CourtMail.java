package realm.kingdoms.client;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import realm.kingdoms.*;
import static realm.kingdoms.CourtPost.*;
import static realm.kingdoms.Chronicle.mail;

/** Mail follows the connection through portals. Rendering a card never takes input. */
final class CourtMail extends PaperScreen {
    private static final int ROWS=6;
    private static boolean loaded,localOnly;
    private final Screen back;
    private Letter selected;
    private boolean history;
    private int page;

    private static String tr(String key,Object... args){return word("mail."+key,args);}
    private static String title(Letter l){return tr("kind."+l.kind().name().toLowerCase(Locale.ROOT));}
    private static String hotkey(){return "Alt + "+Compass.key.getTranslatedKeyMessage().getString();}
    private static Path settings(){
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config/dragonkingdoms-mail.txt");
    }
    private static void loadMode(){
        if(loaded)return;
        loaded=true;
        try{
            var file=settings();
            if(Files.isRegularFile(file)&&Files.size(file)<64)mail.preference(Mode.valueOf(Files.readString(file).trim()));
        }catch(IOException|IllegalArgumentException|SecurityException ignored){localOnly=true;}
    }
    private static void cycleMode(){
        var modes=Mode.values();
        mail.mode(modes[(mail.mode().ordinal()+1)%modes.length]);
        try{
            var file=settings();
            Files.createDirectories(file.getParent());Files.writeString(file,mail.mode().name());localOnly=false;
        }catch(IOException|SecurityException ignored){localOnly=true;}
    }
    private static String subject(Letter l){
        if(!l.place().isEmpty())return l.place()+" · "+title(l);
        return title(l);
    }
    private static String body(Letter l){
        if(l.kind()==Kind.AUSTERITY&&Chronicle.owner&&Chronicle.current!=null){
            var r=Chronicle.current.realms[0];var f=r.fiscal;
            int food=Math.max(0,f.food-r.grain),wood=Math.max(0,f.timber-r.wood),stone=Math.max(0,f.rock-r.stone);
            if(food+wood+stone>0)return tr("reserve_gap",food,wood,stone);
        }
        if(l.kind()==Kind.WRIT)return tr("deadline",l.stamp(),Math.max(0,l.stamp()-mail.turn()))+
                (l.detail().isBlank()?"":" · "+l.detail());
        if(l.kind()==Kind.DEFIANCE)return tr("defy",Math.max(0,l.stamp()-mail.turn()));
        return l.detail().isBlank()?tr("text."+l.kind().name().toLowerCase(Locale.ROOT)):l.detail();
    }
    private static boolean hud(Minecraft mc){
        return mc.player!=null&&mc.player.isAlive()&&!mc.player.isSpectator()&&mc.level!=null&&
            mc.screen==null&&!mc.options.hideGui&&!mc.options.renderDebug&&!mc.isPaused();
    }
    static void update(Minecraft mc){
        loadMode();
        if(hud(mc)&&mail.tick()&&mail.visible().kind().urgent())
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(),1.25f,.36f));
    }
    private static void draw(GuiGraphics g,Font font,String s,int x,int y,int w,int color){
        if(font.width(s)>w)s=font.plainSubstrByWidth(s,Math.max(1,w-font.width("…")))+"…";
        g.drawString(font,s,x,y,color,false);
    }
    static void popup(GuiGraphics g){
        var mc=Minecraft.getInstance();var letter=mail.visible();
        if(letter==null||!hud(mc))return;
        int screen=mc.getWindow().getGuiScaledWidth();
        int w=Math.min(222,Math.max(148,screen*43/100));
        // Keep the route ribbon and vanilla effect icons above the card.
        int y=mc.player.getActiveEffects().isEmpty()?(Compass.target<0?9:42):58;
        int edge=Math.min(mail.left(),Inbox.DURATION-mail.left());
        int x=screen-w-7+(edge>=6?0:w*(6-edge)*(6-edge)/36);
        boolean urgent=letter.kind().urgent();
        int accent=urgent?0xfff08965:0xffedc77c;
        OakTheme.hudPlaque(g,x,y,x+w,y+62);
        OakTheme.fillRect(g,x+1,y+2,2,58,accent);
        OakTheme.fillRect(g,x+4,y+17,w-6,27,OakTheme.VELLUM_CARD);
        String count=mail.extra()>0?tr("more",mail.extra()):"";
        int cw=mc.font.width(count);
        draw(g,mc.font,subject(letter),x+9,y+5,w-17-cw,accent);
        draw(g,mc.font,count,x+w-6-cw,y+5,cw,PALE);
        String text=body(letter);
        String first=mc.font.plainSubstrByWidth(text,w-17);
        boolean two=first.length()<text.length();
        draw(g,mc.font,first,x+9,y+(two?20:26),w-17,INK);
        if(two)draw(g,mc.font,text.substring(first.length()).stripLeading(),x+9,y+32,w-17,INK);
        draw(g,mc.font,tr(canHear(mc,letter)?"resolve":"read",hotkey()),x+9,y+48,w-16,PALE);
        OakTheme.fillRect(g,x+3,y+60,(w-4)*mail.left()/Inbox.DURATION,1,accent);
    }
    private static boolean canHear(Minecraft mc,Letter l){
        if(l==null||!l.kind().hearing()||!mail.open().contains(l)||!Chronicle.owner||mc.level==null||
                mc.level.dimension()!=Level.OVERWORLD||Chronicle.current==null)return false;
        var t=Chronicle.current.town(l.town());
        return CourtPost.hearing(Chronicle.current,t);
    }
    static void shortcut(Minecraft mc){
        var notice=mail.visible();
        if(canHear(mc,notice)){
            mail.dismiss();
            Council.openFull(0,notice.town(),0,3);
        }else open(null);
    }
    static void open(Screen back){
        Compass.turn();
        Minecraft.getInstance().setScreen(new CourtMail(back));
    }
    private CourtMail(Screen back){
        super(tr("book"));this.back=back;loadMode();
        selected=mail.visible();
        history=selected==null?mail.open().isEmpty()&&!mail.history().isEmpty():!mail.open().contains(selected);
        if(selected!=null)page=Math.max(0,items().indexOf(selected)/ROWS);
        mail.dismiss();
    }
    private List<Letter> items(){return history?mail.history():mail.open();}
    private void show(boolean news,int offset){
        history=news;page=Math.max(0,Math.min(offset,(items().size()-1)/ROWS));selected=null;clearFocus();
    }
    @Override public void onClose(){
        minecraft.setScreen(back!=null&&minecraft.level!=null&&minecraft.level.dimension()==Level.OVERWORLD?back:null);
    }
    @Override public void tick(){
        if(minecraft.player==null||!minecraft.player.isAlive()||minecraft.level==null||!mail.connected())minecraft.setScreen(null);
    }
    private void follow(Letter letter){
        if(canHear(minecraft,letter))minecraft.setScreen(new Council(this,0,letter.town(),0,3));
        else if(letter.kind()==Kind.WORKS&&minecraft.level.dimension()==Level.OVERWORLD&&Chronicle.owner)
            Planner.orders(this);
    }
    @Override void paint(GuiGraphics g,float partial){
        line(g,tr("book"),37,16,101,GOLD);
        button(g,149,9,103,21,tr("open",mail.open().size()),!history,()->show(false,0));
        button(g,258,9,103,21,tr("history",mail.history().size()),history,()->show(true,0));
        button(g,368,9,123,21,tr("mode."+mail.mode().name().toLowerCase(Locale.ROOT)),false,CourtMail::cycleMode);
        button(g,505,9,23,21,"×",false,this::onClose);
        paper(g,10,41,260,228);paper(g,277,41,253,228);
        var list=items();
        page=Math.min(page,Math.max(0,(list.size()-1)/ROWS));
        if(selected==null||!list.contains(selected))selected=list.isEmpty()?null:list.get(page*ROWS);
        if(selected!=null)page=list.indexOf(selected)/ROWS;
        for(int i=0;i<ROWS&&page*ROWS+i<list.size();i++){
            var l=list.get(page*ROWS+i);int y=51+30*i;
            String text=(l.kind().urgent()?"!  ":"")+subject(l);
            if(history)text+=" · "+l.detail();
            boolean chosen=l.equals(selected);
            OakTheme.row(g,19,y,242,27,chosen,hit(19,y,242,27),i%2==1,l.kind().urgent()?BAD:BRASS);
            line(g,text,27,y+9,226,l.kind().urgent()?BAD:INK);
            region(19,y,242,27,()->selected=l);
        }
        if(list.isEmpty())paragraph(g,tr(history?"empty_history":"empty"),27,73,224,6,SOFT);
        button(g,20,237,62,"‹",page>0?()->show(history,page-1):null);
        center(g,(page+1)+" / "+Math.max(1,(list.size()+ROWS-1)/ROWS),87,242,104,INK);
        button(g,198,237,62,"›",(page+1)*ROWS<list.size()?()->show(history,page+1):null);
        var l=selected;
        if(l!=null){
            line(g,subject(l),290,56,227,l.kind().urgent()?BAD:GOOD);
            rect(g,290,73,227,1,BRASS);
            paragraph(g,body(l),290,86,227,9,INK);
            line(g,history?RoyalText.watch(l.stamp()):tr("live"),290,203,227,SOFT);
            if(minecraft.level.dimension()!=Level.OVERWORLD)
                paragraph(g,tr("abroad"),290,224,227,3,SOFT);
            else if(canHear(minecraft,l)||l.kind()==Kind.WORKS&&Chronicle.owner)
                button(g,289,231,229,tr(l.kind()==Kind.WORKS?"orders":"hearing"),()->follow(l));
        }else paragraph(g,tr("help",hotkey()),290,76,227,10,SOFT);
        line(g,localOnly?tr("local"):tr("help",hotkey()),14,282,510,PALE);
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(delta!=0){show(history,page+(delta>0?-1:1));return true;}
        return super.mouseScrolled(x,y,delta);
    }
}
