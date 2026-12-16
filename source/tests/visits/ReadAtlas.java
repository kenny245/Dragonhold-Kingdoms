package realm.kingdoms;
import net.minecraft.client.*;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import realm.kingdoms.client.Compass;
import realm.kingdoms.client.FrontierBook;
import static realm.kingdoms.Tour.expect;

final class ReadAtlas {
    int index=4,ticks;
    String[] cmd;
    final Minecraft mc;
    ReadAtlas(Minecraft mc,String[] command){
        this.mc=mc;cmd=command;
    }
    boolean tick()throws Exception{
        if(cmd[0].equals("desk"))return desk();
        if(++ticks<15)return false;
        ticks=0;
        if(index>=cmd.length){
            Tour.shot(cmd[1]);
            Tour.log("guide "+cmd[1]+" screen="+(mc.screen==null?"closed":mc.screen.getClass().getSimpleName())+" target="+realm.kingdoms.client.Compass.target);
            return true;
        }
        var value=cmd[index++].toUpperCase(Locale.ROOT);
        if(value.equals("CAPTURE")){Tour.shot(cmd[1]+"-"+index);return false;}
        if(value.equals("WAIT"))return false;
        String alias=value.replace("BIND_","");
        int code=GLFW.class.getField("GLFW_KEY_"+alias).getInt(null);
        if(value.startsWith("BIND_")){
            var binding=Arrays.stream(mc.options.keyMappings).filter(b->b.getName().equals("key.dragonkingdoms.atlas")).findFirst().orElseThrow();
            binding.setKey(InputConstants.Type.KEYSYM.getOrCreate(code));KeyMapping.resetMapping();
            Tour.log("guide rebind "+binding.getName()+" to "+alias);return false;
        }
        if(mc.screen==null){
            if(!value.equals("J")&&!value.equals("U"))throw new AssertionError("Atlas not visible before "+value);
            KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(code));
        }else{
            var s=mc.screen;
            boolean accepted=s.keyPressed(code,0,0);
            s.keyReleased(code,0,0);
            Tour.log("guide key "+value+" from "+s.getClass().getSimpleName()+" handled="+accepted);
        }
        return false;
    }

    // Read the active mod screen only. Looking up CP9-only fields here keeps
    // the shared visitor compilable against CP6 for the earlier itineraries.
    private static Object field(Object source,String name)throws ReflectiveOperationException{
        Class<?> type=source instanceof Class<?> c?c:source.getClass();
        while(type!=null){
            try{
                var f=type.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(source instanceof Class<?>?null:source);
            }catch(NoSuchFieldException missing){type=type.getSuperclass();}
        }
        throw new NoSuchFieldException(source+"."+name);
    }
    static void checkCleared()throws Exception{
        expect(Reputation.currentBook==null&&TradeView.incoming==null,"personal or shop report survived logout");
        expect(!Chronicle.owner&&Chronicle.launch==Expanse.Launch.UNSIGNED,"old charter permission");
        expect(Compass.target==-1&&(int)field(Compass.class,"last")==-1,"old realm or destination");
        for(String name:List.of("streets","route","local","entered"))
            expect(field(Compass.class,name)==null,"old map "+name);
        for(String name:List.of("itinerary","gates"))
            expect(((List<?>)field(Compass.class,name)).isEmpty(),"old "+name);
        expect((int)field(Compass.class,"leg")==0&&(int)field(FrontierBook.class,"realm")==0&&
            (int)field(FrontierBook.class,"place")==0,"old tour or frontier selection");
    }
    private void display(){
        var window=mc.getWindow();
        var env=System.getenv();
        int width=Integer.parseInt(env.getOrDefault("P4_WIDTH","1408"));
        int height=Integer.parseInt(env.getOrDefault("P4_HEIGHT","792"));
        int scale=Integer.parseInt(env.getOrDefault("P4_SCALE","2"));
        String lang=mc.getLanguageManager().getSelected().getCode();
        String actual=window.getWidth()+"x"+window.getHeight()+" GUI "+window.getGuiScaledWidth()+"x"+
            window.getGuiScaledHeight()+" scale="+window.getGuiScale()+" language="+lang;
        Tour.log("desk display "+actual);
        expect(window.getWidth()==width&&window.getHeight()==height&&window.getGuiScale()==scale&&
            lang.equals(env.getOrDefault("P4_LANG","zh_cn")),"unexpected display "+actual);
    }
    private String screen(){return mc.screen==null?"CLOSED":mc.screen.getClass().getSimpleName();}
    private String royal()throws Exception{
        var page=field(mc.screen,"page");
        if(page==null||(boolean)field(mc.screen,"sending"))return "LOADING";
        var query=field(page,"query");
        String section=field(mc.screen,"section").toString();
        expect(query.equals(field(mc.screen,"query"))&&section.equals(field(query,"section").toString())&&
            field(query,"house").equals(field(mc.screen,"house"))&&field(query,"partner").equals(field(mc.screen,"partner"))&&
            field(query,"page").equals(field(mc.screen,"index"))&&field(query,"dynasty").equals(field(mc.screen,"dynasty")),
            "stale royal response "+section);
        String expected=switch(section){
            case "THRONE"->"Throne";
            case "TREATIES"->"Treaties";
            case "REIGNS","EVENTS"->"History";
            case "DIGEST"->"Digest";
            default->throw new AssertionError(section);
        };
        expect(field(page,"content").getClass().getSimpleName().equals(expected),"wrong royal content "+section);
        var confirm=field(mc.screen,"confirm");
        if(confirm!=null)expect((int)field(query,"house")==0&&(int)field(query,"partner")==1,"wrong treaty pair");
        return confirm==null?section:"REVIEW_"+confirm;
    }
    private String council()throws Exception{
        int tab=(int)field(mc.screen,"tab");
        var pending=field(mc.screen,"pending");
        if(pending!=null){
            var request=(Decree)field(pending,"request");
            String caption=(String)field(mc.screen,"confirmation");
            expect(!caption.isBlank()&&caption.equals(field(pending,"action")),"confirmation missing action");
            if(request.action()==Decree.Action.NOMINATE||request.action()==Decree.Action.APPOINT){
                expect(request.choice()>0&&caption.contains(Chronicle.current.realms[0].peers.find(request.choice()).name()),
                    "wrong candidate shown");
                if(request.action()==Decree.Action.APPOINT){
                    var town=Chronicle.current.town(request.town());
                    expect(tab==1&&town.lord==0,"first grant needs a direct holding");
                    String key="dragonkingdoms.atlas.desk.court.endow";
                    String terms=I18n.get(key,Math.max(0,30-town.local.grain),Math.max(0,40-town.local.wood),
                        Math.max(0,19-town.local.stone));
                    expect(!terms.equals(key)&&terms.equals(field(pending,"terms")),"wrong first grant costs");
                }else expect(tab==4,"wrong succession page");
            }else if(request.action()==Decree.Action.AID){
                expect(tab==2&&request.choice()==1&&caption.contains(Integer.toString(request.amount()))&&
                    caption.contains(Chronicle.current.town(request.town()).name),"wrong aid destination or amount");
                return "REVIEW_AID_"+request.amount();
            }
            return "REVIEW_"+request.action();
        }
        return List.of("ROSTER","FIEFS","TAXES","ORDERS","HEIR").get(tab);
    }
    private TradeView refreshing;
    private String shop()throws Exception{
        if((int)field(mc.screen,"waiting")>0)return "LOADING";
        var report=(TradeView)field(mc.screen,"report");
        expect(report.origin()==Tour.site.house()&&report.site()==Tour.site.key(),"wrong physical stall");
        if(refreshing!=null){
            expect(report.session()==refreshing.session()&&report.token()!=refreshing.token()&&report.status()==TradeStatus.OK,
                "refresh did not return a new quote in the same session");
            refreshing=null;
        }
        int slot=(int)field(mc.screen,"selected");
        int choice=(int)((List<?>)field(mc.screen,"choices")).get(slot);
        var row=report.rows().get(choice);
        expect(row.reason()==TradeStatus.OK&&report.wallet()==Shopping.coins(mc),"unusable quote "+row.id());
        return ((int)field(mc.screen,"confirm")>0?"REVIEW_":"")+row.id().toUpperCase(Locale.ROOT)+"_"+field(mc.screen,"lots");
    }
    private String state()throws Exception{
        return switch(screen()){
            case "Almanac"->field(mc.screen,"streets")==null?"ATLAS":"STREETS";
            case "Standing"->Reputation.currentBook==null?"LOADING":(boolean)field(mc.screen,"help")?"LAW":
                (boolean)field(mc.screen,"past")?"RECORD":"STANDING";
            case "FrontierBook"->{
                if((int)field(mc.screen,"confirm")>0){
                    expect((int)field(FrontierBook.class,"realm")==0&&
                        (boolean)field(mc.screen,"requested")!=Chronicle.current.charter,"wrong charter preview");
                    yield "CHARTER";
                }
                yield List.of("FRONTIER","NEWS","BATTLES").get((int)field(mc.screen,"mode"));
            }
            case "Council"->council();
            case "RoyalBook"->royal();
            case "TradeScreen"->shop();
            case "YardBook"->"YARDS";
            case "TradeRoads"->"ROUTES";
            default->screen();
        };
    }
    private boolean ready(String wanted)throws Exception{
        return switch(wanted){
            case "READY"->mc.screen==null&&Gazette.client!=null&&Chronicle.current!=null&&Chronicle.owner&&
                Reputation.currentBook!=null&&Reputation.currentBook.rows().size()==11&&TradeView.incoming==null;
            // In the 1.2.3 fixture a fourth party is one watch from camp.
            // Observe its arrival before comparing the two office rosters.
            case "SETTLED"->Chronicle.current!=null&&Chronicle.current.towns.stream()
                .noneMatch(t->t.occupier==0&&t.stage==0);
            case "CLEAR"->Compass.target==-1&&field(Compass.class,"route")==null&&field(Compass.class,"streets")==null;
            case "HINT"->aimMarket()&&mc.hitResult instanceof BlockHitResult hit&&hit.getType()==HitResult.Type.BLOCK&&
                hit.getBlockPos().equals(Tour.service(Tour.site,"market",true));
            case "COUNTER"->state().equals("STREETS")&&Tour.site.equals(field(mc.screen,"site"))&&
                (int)field(mc.screen,"counterCursor")>=0&&Compass.target==64+Tour.site.key()&&field(Compass.class,"route")!=null;
            default->state().equals(wanted);
        };
    }

    private KeyMapping binding(){
        return Arrays.stream(mc.options.keyMappings).filter(b->b.getName().equals("key.dragonkingdoms.atlas")).findFirst().orElseThrow();
    }
    private static final int SIDE=GLFW.GLFW_MOUSE_BUTTON_4;
    private void input(String token)throws Exception{
        boolean bind=token.startsWith("BIND_");
        String key=bind?token.substring(5):token;
        boolean mouse=key.equals("SIDE");
        int code=mouse?SIDE:GLFW.class.getField("GLFW_KEY_"+key).getInt(null);
        var actual=(mouse?InputConstants.Type.MOUSE:InputConstants.Type.KEYSYM).getOrCreate(code);
        if(bind){
            var atlas=binding();
            atlas.setKey(actual);KeyMapping.resetMapping();
            expect(mouse?atlas.matchesMouse(code):atlas.matches(code,0),"atlas binding "+key);
        }else if(mc.screen==null){
            expect(mouse||key.equals("J")||key.equals("U"),"missing menu before "+token);
            KeyMapping.click(actual);
        }else{
            var s=mc.screen;
            if(mouse){
                expect(binding().matchesMouse(code)&&s.mouseClicked(0,0,code),"side button on "+screen());
                s.mouseReleased(0,0,code);
            }else{
                if(code==GLFW.GLFW_KEY_ENTER||code==GLFW.GLFW_KEY_KP_ENTER)
                    expect(state().startsWith("BUY_WHEAT_"),"only an unconfirmed wheat preview can receive Enter");
                if(code==GLFW.GLFW_KEY_F5)refreshing=(TradeView)field(s,"report");
                expect(s.keyPressed(code,0,0),"unhandled "+token+" on "+screen());
                s.keyReleased(code,0,0);
            }
        }
    }
    private void click(String token)throws Exception{
        var s=mc.screen;
        expect(s!=null&&!state().startsWith("REVIEW_")&&!state().equals("CHARTER")&&
            (!screen().equals("Standing")||(int)field(s,"confirm")==0),"no confirming clicks");
        var args=token.split(":");
        float scale=(float)field(s,"scale");
        double x=(int)field(s,"ox")+scale*Integer.parseInt(args[1]);
        double y=(int)field(s,"oy")+scale*Integer.parseInt(args[2]);
        expect(x>=0&&x<s.width&&y>=0&&y<s.height&&s.mouseClicked(x,y,0),"missed "+token+" on "+screen());
        s.mouseReleased(x,y,0);
    }

    // Observe on the integrated server's own thread. No action packet is
    // manufactured by this driver and no receipt or balance is edited.
    private record Snapshot(boolean charter,int heir,int seal,boolean proposal,int revision,long sequence,long coins,
                            int wheat,List<String> offices){}
    private volatile Snapshot sample;
    private Snapshot baseline;
    private volatile boolean sampling;
    private boolean audit()throws Exception{
        if(!sampling){
            var server=mc.getSingleplayerServer();var id=mc.player.getUUID();
            sampling=true;
            server.execute(()->{
                try{
                    var world=server.overworld();var sim=Watch.border(world).sim;
                    var player=server.getPlayerList().getPlayer(id);var tray=new Tray(player);
                    var line=sim.realms[0].peers.line;
                    var pact=((Object[])field(field(sim,"diplomacy"),"pairs"))[0];
                    expect((int)field(pact,"low")==0&&(int)field(pact,"high")==1,"unexpected treaty pair");
                    var market=Commerce.market(world);
                    if(market.session(player)!=null){sampling=false;return;}
                    var offices=sim.towns.stream().filter(t->t.occupier==0&&t.stage>0)
                        .map(t->t.id+"/"+t.lord+"/"+t.seal).toList();
                    sample=new Snapshot(sim.charter,line.heir,line.seal,field(pact,"pending")!=null,(int)field(pact,"revision"),
                        market.book.sequence,tray.total(),tray.amount(new ItemStack(Items.WHEAT)),offices);
                }catch(Throwable e){Tour.error=e.toString();}
            });
        }
        if(sample==null)return false;
        Tour.log("desk audit "+sample);
        if(baseline==null)baseline=sample;
        else{expect(baseline.equals(sample),"preview changed assets or decisions "+baseline+" -> "+sample);baseline=null;}
        sample=null;sampling=false;return true;
    }
    private boolean aimMarket(){
        if(mc.screen!=null||mc.options.hideGui)return false;
        var pos=Tour.service(Tour.site,"market",true);
        Shopping.freeHand(mc);
        return Shopping.aim(mc,pos,.6)||Shopping.aim(mc,pos,.32)||Shopping.aim(mc,pos,.85);
    }
    private boolean openMarket(){
        if(mc.screen!=null)return screen().equals("TradeScreen");
        if(!aimMarket())return false;
        if(ticks%80==12){
            var hit=Shopping.pointed(mc,Tour.service(Tour.site,"market",true));
            if(hit!=null)mc.gameMode.useItemOn(mc.player,mc.level,InteractionHand.MAIN_HAND,hit);
        }
        return false;
    }
    private int lastFrame=-1,visible=-1;
    private Object seen;
    private boolean desk()throws Exception{
        if(index==cmd.length){
            expect(baseline==null&&refreshing==null,"missing closing audit or refreshed quote");
            Tour.log("desk complete "+cmd[1]+" screen="+screen()+" target="+Compass.target);return true;
        }
        String op=cmd[index].toUpperCase(Locale.ROOT);
        if(++ticks>(op.equals("MARKET")?1200:400))
            throw new AssertionError(cmd[1]+" timed out at "+op+" on "+state()+" target="+Compass.target);
        if(Tour.frames<lastFrame+2)return false;
        if(op.startsWith("IS:")||op.startsWith("SNAP:")){
            String wanted=op.substring(op.indexOf(':')+1);
            if(!ready(wanted)){visible=-1;return false;}
            Object now=screen().equals("RoyalBook")?field(mc.screen,"page"):mc.screen;
            if(visible<0||now!=seen){visible=Tour.frames;seen=now;return false;}
            if(Tour.frames<visible+2)return false;
            if(op.startsWith("SNAP:"))Tour.shot(cmd[1]+"-"+index+"-"+wanted.toLowerCase(Locale.ROOT));
        }else if(op.equals("DISPLAY"))display();
        else if(op.equals("AUDIT")){if(!audit())return false;}
        else if(op.equals("MARKET")){if(!openMarket())return false;}
        else if(op.startsWith("CLICK:"))click(op);
        else input(op);
        Tour.log("desk "+cmd[1]+" "+op+" screen="+screen()+" frames="+Tour.frames+" waited="+ticks);
        lastFrame=Tour.frames;visible=-1;seen=null;index++;ticks=0;return false;
    }
}
