package realm.kingdoms.client;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.*;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.*;

/** Four keyboard-accessible pages. Confirmation is tied to this snapshot;
 * changing page, quantity, or price always cancels a pending confirmation. */
@Mod.EventBusSubscriber(value=Dist.CLIENT,modid=Kingdoms.ID)
public final class TradeScreen extends Screen {
    private static final int W=514,H=294,PAGE=6;
    private static final int INK=OakTheme.VELLUM_CARD,PANEL=OakTheme.VELLUM,ROW=OakTheme.VELLUM_ALT,BORDER=OakTheme.BORDER_WARM,
        GOLD=OakTheme.INK_GOLD,PALE=OakTheme.INK,SUB=OakTheme.INK_SOFT,TEAL=OakTheme.INK_EMERALD,RED=OakTheme.INK_CRIMSON,
        HOT=OakTheme.VELLUM_HOVER,ON=OakTheme.VELLUM_SEL;
    private final List<Integer> choices=new ArrayList<>();
    private TradeView report;
    private int tab,selected,lots=1,confirm,waiting,ox,oy,mx,my;
    private boolean help,enter,done,asking,counterOnly;
    private float scale;
    private String tip="",receipt="";
    private TradeStatus result=TradeStatus.OK;
    private static String tr(String id,Object... args){return I18n.get("dragonkingdoms.market."+id,args);}
    private static String money(long value){return tr("cash",value);}
    private String town(){
        return report.site()<128?AtlasNames.tr("place."+report.site()):report.label();
    }
    private TradeScreen(TradeView view){
        super(Component.literal(tr("title")));
        report=view;
        selectTab(-1);
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){TradeView.incoming=null;}
    @SubscribeEvent public static void receive(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END)return;
        var view=TradeView.incoming;if(view==null)return;
        TradeView.incoming=null;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD||mc.player==null||!mc.player.isAlive())return;
        if(view.opening()){
            if(mc.screen==null||mc.screen instanceof TradeScreen||mc.screen instanceof Conversation c&&c.shopping())mc.setScreen(new TradeScreen(view));
            else view.close();
            return;
        }
        if(view.ended()){
            if(mc.screen instanceof TradeScreen screen&&screen.report.session()==view.session()){
                screen.done=true;screen.onClose();
            }
            mc.player.displayClientMessage(view.status().message(),true);
        }else if(mc.screen instanceof TradeScreen screen&&screen.report.session()==view.session())screen.replace(view);
    }
    private void replace(TradeView view){
        // A reply on the same shop session instead of a conversation
        // signals a vanilla cartography counter. Its shop is still usable.
        if(asking){asking=false;counterOnly=true;}
        String id=tab!=3&&!choices.isEmpty()?row().id():"";
        int route=tab==3&&count()>0?report.routes().get(selected).house():-1;
        // Refresh resets the selector to one batch. Keep the acknowledged
        // batch count and net change separate from that next quote.
        if(view.status()==TradeStatus.BOUGHT||view.status()==TradeStatus.SOLD){
            receipt=tr(view.status()==TradeStatus.BOUGHT?"paid_receipt":"sold_receipt",
                lots,lots*line().count(),Math.abs(view.wallet()-report.wallet()));
        }
        report=view;selectTab(tab);
        // Row offsets are valid only for the old report. Preserve a
        // selection only when that same product or destination survives.
        for(int i=0;i<choices.size();i++)if(report.rows().get(choices.get(i)).id().equals(id))selected=i;
        if(tab==3&&route>=0)for(int i=0;i<count();i++)if(report.routes().get(i).house()==route)selected=i;
        waiting=0;result=view.status();
    }
    @Override protected void init(){
        double pixel=minecraft.getWindow().getGuiScale();
        float fit=Math.min((width-6f)/W,(height-6f)/H);
        scale=(float)Math.min(fit,Math.max(1,Math.floor(fit*pixel))/pixel);
        ox=Math.round((width-W*scale)/2);oy=Math.round((height-H*scale)/2);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void removed(){
        if(!done&&minecraft.player!=null&&minecraft.player.connection.getConnection().isConnected())report.close();
    }
    @Override public void tick(){
        if(minecraft.player==null||minecraft.level==null||minecraft.level.dimension()!=Level.OVERWORLD||
            !minecraft.player.isAlive()||minecraft.player.isSleeping()){onClose();return;}
        if(confirm>0)confirm--;
        if(waiting>0&&--waiting==0){done=true;onClose();minecraft.player.displayClientMessage(TradeStatus.RETRY.message(),false);}
    }

    private static int category(Goods.Line line){return line.bid()?1:line.kind()==Goods.Kind.BUY?0:2;}
    private boolean has(int page){
        if(page==3)return !report.routes().isEmpty()||report.chart();
        for(var r:report.rows())if(category(Goods.get(report.origin(),r.id()))==page)return true;
        return false;
    }
    private int count(){return tab==3?report.routes().size():choices.size();}
    private TradeView.Row row(){return report.rows().get(choices.get(selected));}
    private Goods.Line line(){return Goods.get(report.origin(),row().id());}
    private void change(){
        confirm=0;result=TradeStatus.OK;
    }
    private void selectTab(int page){
        // Losing a public desk can remove the entire services tab while
        // the keeper's own catalogue remains valid. Always rebuild it.
        if(page<0||!has(page))
            page=report.chart()?3:report.wallet()==0&&has(1)?1:has(0)?0:has(1)?1:has(2)?2:3;
        tab=page;selected=0;lots=1;change();choices.clear();
        if(tab!=3){
            for(int i=0;i<report.rows().size();i++)if(category(Goods.get(report.origin(),report.rows().get(i).id()))==page)choices.add(i);
        }else for(int i=0;i<report.routes().size();i++)if(report.routes().get(i).house()==7)selected=i;
    }
    private void cycle(int dir){
        for(int n=1;n<=4;n++){
            int page=Math.floorMod(tab+dir*n,4);
            if(has(page)){selectTab(page);Compass.turn();return;}
        }
    }
    private void choose(int target){
        if(count()==0)return;
        selected=Math.floorMod(target,count());lots=1;change();Compass.turn();
    }
    private int max(){
        var line=line();var row=row();
        if(line.single())return 1;
        int ceiling=row.left();
        if(line.bid())ceiling=Math.min(ceiling,row.available()/line.count());
        else if(line.kind()==Goods.Kind.CHANGE)ceiling=Math.min(ceiling,line.from()<line.to()?row.available()/100:Math.min(row.available(),Goods.MAX_SPLIT));
        else if(row.unit()>0)ceiling=Math.min(ceiling,(int)(report.wallet()/row.unit()));
        return Math.max(1,ceiling);
    }
    private void amount(int target){
        if(tab==3||count()==0)return;
        lots=Mth.clamp(target,1,max());change();
    }
    private void action(){
        if(waiting>0||count()==0)return;
        if(tab==3){
            Compass.target=report.routes().get(selected).house()*3;
            Compass.turn();onClose();return;
        }
        if(row().reason()!=TradeStatus.OK){result=row().reason();return;}
        if(confirm==0){change();confirm=80;Compass.turn();return;}
        confirm=0;waiting=180;report.buy(choices.get(selected),lots);Compass.turn();
    }
    String lastReceipt(){return receipt;}
    boolean switching(long id){return report.session()==id&&asking&&!done;}
    private void talk(){
        if(report.chart()||counterOnly||waiting>0)return;
        change();asking=true;waiting=180;report.talk();
    }
    private void refresh(){
        if(waiting>0||report.chart())return;
        change();waiting=180;report.refresh();
    }
    private void localMap(){
        if(!report.chart())return;
        if(Almanac.openNearby(null))return;
        if(Gazette.client!=null&&!Gazette.client.chart().isEmpty())minecraft.setScreen(new Almanac(Gazette.client));
        else result=TradeStatus.UNAVAILABLE;
    }

    @Override public boolean keyPressed(int k,int scan,int mods){
        if(Compass.key!=null&&Compass.key.matches(k,scan)){onClose();return true;}
        if(k==GLFW.GLFW_KEY_H||help&&k==GLFW.GLFW_KEY_ESCAPE){help=!help;change();Compass.turn();return true;}
        if(k==GLFW.GLFW_KEY_ESCAPE){onClose();return true;}
        if(help||waiting>0)return true;
        int step=hasShiftDown()?5:1;
        switch(k){
            case GLFW.GLFW_KEY_TAB->cycle(hasShiftDown()?-1:1);
            case GLFW.GLFW_KEY_UP->choose(selected-1);
            case GLFW.GLFW_KEY_DOWN->choose(selected+1);
            case GLFW.GLFW_KEY_PAGE_UP->choose(Math.max(0,selected-PAGE));
            case GLFW.GLFW_KEY_PAGE_DOWN->choose(Math.min(count()-1,selected+PAGE));
            case GLFW.GLFW_KEY_HOME->amount(1);
            case GLFW.GLFW_KEY_END->amount(Integer.MAX_VALUE);
            case GLFW.GLFW_KEY_LEFT,GLFW.GLFW_KEY_MINUS->amount(lots-step);
            case GLFW.GLFW_KEY_RIGHT,GLFW.GLFW_KEY_EQUAL->amount(lots+step);
            case GLFW.GLFW_KEY_F5->refresh();
            case GLFW.GLFW_KEY_T->talk();
            case GLFW.GLFW_KEY_M->localMap();
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_KP_ENTER->{if(!enter)action();enter=true;}
            default->{return super.keyPressed(k,scan,mods);}
        }
        return true;
    }
    @Override public boolean keyReleased(int k,int scan,int mods){
        if(k==GLFW.GLFW_KEY_ENTER||k==GLFW.GLFW_KEY_KP_ENTER){enter=false;return true;}
        return super.keyReleased(k,scan,mods);
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(!help&&waiting==0&&delta!=0)choose(selected+(delta>0?-1:1));
        return true;
    }
    private void point(double x,double y){mx=(int)Math.floor((x-ox)/scale);my=(int)Math.floor((y-oy)/scale);}
    private boolean hit(int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button>1&&Compass.key!=null&&Compass.key.matchesMouse(button)){onClose();return true;}
        if(button!=0)return false;point(x,y);
        if(hit(480,12,22,22)){onClose();return true;}
        if(hit(453,12,22,22)){help=!help;change();Compass.turn();return true;}
        if(help||waiting>0)return true;
        for(int i=0;i<4;i++)if(hit(12+i*124,48,118,19)&&has(i)){selectTab(i);Compass.turn();return true;}
        if(!report.chart()&&hit(367,266,65,18)){talk();return true;}
        if(hit(437,266,65,18)){if(report.chart())localMap();else refresh();return true;}
        if(tab==3){
            for(int i=0;i<count();i++)if(hit(15,78+21*i,203,20)){choose(i);return true;}
            if(hit(363,202,132,21))action();
            return true;
        }
        int start=selected/PAGE*PAGE;
        for(int i=0;i<PAGE&&start+i<count();i++)if(hit(15,77+i*23,203,22)){choose(start+i);return true;}
        if(hit(15,216,50,14)){choose(Math.max(0,start-PAGE));return true;}
        if(hit(165,216,53,14)){choose(Math.min(count()-1,start+PAGE));return true;}
        if(hit(237,202,21,21))amount(lots-(hasShiftDown()?5:1));
        else if(hit(297,202,21,21))amount(lots+(hasShiftDown()?5:1));
        else if(hit(322,202,37,21))amount(Integer.MAX_VALUE);
        else if(hit(364,202,131,21))action();
        else change();
        return true;
    }

    private void box(GuiGraphics g,int x,int y,int w,int h,int color){g.fill(x,y,x+w,y+h,color);}
    private void frame(GuiGraphics g,int x,int y,int w,int h,int edge,int color){
        box(g,x,y,w,h,edge);box(g,x+1,y+1,w-2,h-2,color);
    }
    private void text(GuiGraphics g,String value,int x,int y,int width,int color){
        int length=font.width(value);
        if(length<=width){g.drawString(font,value,x,y,color,false);return;}
        if(hit(x,y-2,width,13))tip=value;
        float factor=width/(float)length;
        g.pose().pushPose();g.pose().translate(x,y+(1-factor)*4,0);g.pose().scale(factor,factor,1);g.drawString(font,value,0,0,color,false);g.pose().popPose();
    }
    private void right(GuiGraphics g,String v,int x,int y,int width,int c){text(g,v,x-Math.min(width,font.width(v)),y,width,c);}
    private void center(GuiGraphics g,String v,int x,int y,int width,int c){text(g,v,x-Math.min(width,font.width(v))/2,y,width,c);}
    private void wrapped(GuiGraphics g,String v,int x,int y,int w,int h,int c){
        var lines=font.split(Component.literal(v),w);
        float factor=Math.min(1f,h/(float)Math.max(1,lines.size()*12));
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(factor,factor,1);
        int i=0;
        for(var line:lines)g.drawString(font,line,0,i++*12,c,false);
        g.pose().popPose();
    }
    private void button(GuiGraphics g,int x,int y,int w,int h,String value,boolean enabled,boolean active){
        button(g,x,y,w,h,value,OakTheme.Tone.OAK,enabled,active);
    }
    private void button(GuiGraphics g,int x,int y,int w,int h,String value,OakTheme.Tone tone,boolean enabled,boolean active){
        int fg=OakTheme.bevelButton(g,x,y,w,h,tone,enabled&&hit(x,y,w,h),active,enabled);
        center(g,value,x+w/2,y+(h-8)/2,w-6,fg);
    }
    private void icon(GuiGraphics g,ItemStack stack,int x,int y){
        g.renderItem(stack,x,y);
    }
    private void seal(GuiGraphics g,int house,int x,int y,int w,int h){
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        g.blit(ResourceLocation.tryParse("dragonkingdoms:textures/gui/seal_"+house+".png"),x,y,w,h,0,0,32,40,32,40);RenderSystem.disableBlend();
    }
    private static ItemStack item(String name){return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.tryParse(name)));}
    private static ItemStack coin(int metal){return item("dragonkingdoms:"+switch(metal){case 0->"copper_coin";case 1->"silver_coin";default->"gold_coin";});}
    private static ItemStack icon(Goods.Line line,TradeView.Row row){
        return switch(line.kind()){
            case HORSE->new ItemStack(Items.LEAD);
            case REST->new ItemStack(Items.WHITE_BED);
            case REPAIR->new ItemStack(row.repairItem()>0?BuiltInRegistries.ITEM.byId(row.repairItem()):Items.ANVIL);
            case CHANGE->coin(line.to());
            default->line.id().equals("binding")?EnchantedBookItem.createForEnchantment(new EnchantmentInstance(Enchantments.UNBREAKING,2)):item(line.item());
        };
    }
    private static String label(Goods.Line line,ItemStack icon){
        return line.item().isEmpty()||line.id().equals("binding")?tr(line.id()):icon.getHoverName().getString();
    }
    private static boolean english(){return !Minecraft.getInstance().getLanguageManager().getSelected().startsWith("zh");}
    private static String note(StatusNote.Code code){return StatusNote.of(code).render(english());}
    private String fees(){
        String rep=(report.reputation()>0?"+":"")+report.reputation()+"%";
        String tax=(report.tariff()/100)+(report.tariff()%100==0?"":String.format(Locale.ROOT,".%02d",report.tariff()%100))+"%";
        return tr("rate",report.score(),rep,tax);
    }
    private void header(GuiGraphics g){
        boolean chart=report.chart();
        if(chart)icon(g,item("dragonkingdoms:route_chart"),17,17);else seal(g,AtlasNames.banner(report.owner()),15,11,23,29);
        String title=chart?I18n.get("item.dragonkingdoms.route_chart"):town()+"  ·  "+report.keeper();
        text(g,title,45,13,222,GOLD);
        int trade=Integer.highestOneBit(report.services()&~Goods.FACILITIES);
        String role=trade==0?"":tr("service"+trade)+"  ·  ";
        String district=report.industry()==null?tr("owner",AtlasNames.nation(report.owner())):
                note(StatusNote.Code.valueOf(report.industry().name()))+" · "+AtlasNames.nation(report.owner());
        text(g,chart?tr("issue"):role+district,45,29,222,SUB);
        if(!chart&&hit(45,27,222,13))tip=role+district;
        right(g,chart?tr("public"):tr("wallet",report.wallet()),443,13,173,PALE);
        right(g,chart?tr("quote",report.turn()):fees(),443,29,174,SUB);
        if(!chart&&report.excluded()>0){
            text(g,"!",272,13,7,RED);
            if(hit(267,9,180,30))tip=tr("ignored",report.excluded());
        }
        button(g,453,12,22,22,"?",OakTheme.Tone.CREAM,true,help);button(g,480,12,22,22,"×",OakTheme.Tone.OAK,true,false);
        if(hit(453,12,22,22))tip=tr("help")+" · H";
        if(hit(480,12,22,22))tip=tr("close")+" · Esc";
        for(int i=0;i<4;i++){
            boolean enabled=has(i),active=i==tab&&!help;
            int tx=12+124*i;
            int fg=enabled?OakTheme.tab(g,tx,48,118,19,active,hit(tx,48,118,19))
                :OakTheme.bevelButton(g,tx,48,118,19,OakTheme.Tone.CREAM,false,false,false);
            center(g,(enabled?"":"– ")+tr("tab"+i),tx+59,53,112,fg);
        }
    }
    private void list(GuiGraphics g){
        int first=selected/PAGE*PAGE;
        OakTheme.card(g,12,73,209,160,OakTheme.VELLUM_CARD,OakTheme.BORDER_DARK);
        for(int i=0;i<PAGE&&first+i<count();i++){
            int y=77+i*23;
            var row=report.rows().get(choices.get(first+i));
            var line=Goods.get(report.origin(),row.id());
            boolean on=selected==first+i,hot=hit(15,y,203,22),enabled=row.reason()==TradeStatus.OK;
            box(g,15,y,203,22,on?ON:hot?HOT:i%2==0?ROW:INK);
            if(on)box(g,15,y,2,22,OakTheme.COPPER);
            var stack=icon(line,row);
            icon(g,stack,20,y+3);
            String name=label(line,stack)+(line.count()>1?" ×"+line.count():"");
            text(g,name,41,y+7,112,on?GOLD:enabled?PALE:SUB);
            String price=row.left()==0?tr(line.bid()?"filled":"out"):
                row.reason()==TradeStatus.LEVEL?tr("closed"):
                line.kind()==Goods.Kind.CHANGE?"1 ↔ 100":money(row.unit());
            right(g,(enabled?"":"× ")+price,212,y+7,55,enabled?line.bid()?TEAL:PALE:RED);
            if(hot)tip=name+"   "+(enabled?tr("service"+Integer.lowestOneBit(Goods.services(line,report.origin())&report.services())):refusal(row));
        }
        int pages=Math.max(1,(count()+PAGE-1)/PAGE);
        if(pages>1){text(g,"◀",22,218,18,first>0?GOLD:SUB);right(g,"▶",210,218,18,first+PAGE<count()?GOLD:SUB);}
        center(g,(first/PAGE+1)+" / "+pages,116,218,93,SUB);
    }
    private void detail(GuiGraphics g){
        if(count()==0)return;
        var r=row();var line=line();var item=icon(line,r);
        boolean exchange=line.kind()==Goods.Kind.CHANGE;
        boolean order=line.kind()==Goods.Kind.ORDER;
        OakTheme.card(g,228,73,274,160,OakTheme.VELLUM_CARD,OakTheme.BORDER_DARK);
        icon(g,item,238,82);text(g,label(line,item),261,81,229,GOLD);
        String service=tr("service"+Integer.lowestOneBit(Goods.services(line,report.origin())&report.services()));
        String role=line.bid()?tr("recipient",town(),service):service+(line.standing()>0?"  ·  "+tr("rank",line.standing()):"");
        if(MarketGoods.specialty(line,report.industry(),report.origin()))
            role=note(StatusNote.Code.MARKET_LOCAL)+" · "+role;
        else if(line.bid()&&MarketGoods.demand(line,report.industry()))
            role=note(StatusNote.Code.MARKET_DEMAND)+" · "+role;
        text(g,role,261,95,231,SUB);
        if(hit(261,94,231,12))tip=role;
        box(g,237,109,257,1,BORDER);
        if(exchange){
            text(g,tr("money"),238,118,253,PALE);
            text(g,tr("issue"),238,134,253,SUB);
            text(g,tr("available",r.available()),238,150,253,SUB);
            int from=lots*(line.from()<line.to()?100:1),to=lots*(line.from()>line.to()?100:1);
            text(g,tr("change",coin(line.from()).getHoverName().getString(),from,coin(line.to()).getHoverName().getString(),to),238,167,253,GOLD);
            text(g,tr("free"),238,184,254,TEAL);
        }else{
            text(g,tab==2?tr("service_fee",r.unit()):tr("price",line.count(),r.unit()),238,118,157,PALE);
            right(g,tr(line.bid()?"cap":"stock",r.left()),492,118,92,r.left()==0?RED:PALE);
            text(g,order?tr(r.shortage()?"scarcity":"fixed"):tr("quote",report.turn()),238,134,137,SUB);
            right(g,tr(order?"deadline":"renew",r.due()),492,134,112,SUB);
            String info=line.bid()?tr("available",r.available()):
                line.kind()==Goods.Kind.REPAIR&&r.maximum()>0?tr("durability",r.maximum()-r.damage(),r.maximum(),r.maximum(),r.maximum()):
                line.kind()==Goods.Kind.BUY?tr("held",r.available()):tr("owner",AtlasNames.nation(report.owner()));
            text(g,info,238,150,253,TEAL);
            text(g,tr("batch",lots,line.count(),line.count()*lots),238,167,255,PALE);
            text(g,tr(line.bid()?"receive":"pay",r.unit()*lots),238,184,140,GOLD);
            right(g,tr("tax",r.tax()*lots),492,184,112,SUB);
        }
        boolean enabled=r.reason()==TradeStatus.OK&&waiting==0;
        button(g,237,202,21,21,"−",OakTheme.Tone.CREAM,lots>1,false);
        OakTheme.slot(g,261,202,33,21);
        center(g,Integer.toString(lots),277,208,30,PALE);
        button(g,297,202,21,21,"+",OakTheme.Tone.CREAM,lots<max(),false);
        button(g,322,202,37,21,tr("max"),OakTheme.Tone.CREAM,lots<max(),false);
        String action=tr(waiting>0?"await":confirm>0?"confirm":exchange?"swap":line.bid()?"sell":tab==2?"take":"buy");
        button(g,364,202,131,21,(enabled?"":"× ")+action,confirm>0?OakTheme.Tone.COPPER:OakTheme.Tone.EMERALD,enabled,confirm>0);
        if(hit(364,202,131,21))tip=enabled?tr("verify"):refusal(r);
    }
    private String freight(TradeView.Row row){
        for(var load:report.freight())if(load.id().equals(row.id())){
            String key="freight."+load.reason();
            return switch(load.reason()){
                case "caravan"->StatusNote.of(StatusNote.Code.MARKET_FREIGHT,load.units(),load.watches()).render(english());
                case "halted"->note(StatusNote.Code.MARKET_DELAY);
                case "consigned"->AtlasNames.capital(load.source())+" · "+
                    StatusNote.of(StatusNote.Code.MARKET_CONSIGNED,load.units(),0).render(english());
                case "coming"->tr(key,AtlasNames.capital(load.source()),load.units(),load.watches());
                case "delayed"->tr(key,AtlasNames.capital(load.source()),load.units());
                case "making"->tr(key,load.units());
                default->tr(key);
            };
        }
        return "";
    }
    private String refusal(TradeView.Row row){
        if(row.reason()==TradeStatus.STOCK&&!freight(row).isEmpty())return freight(row);
        if(row.reason()==TradeStatus.FROZEN&&row.id().equals("horse"))return tr("horse.pending");
        return row.reason().message().getString();
    }
    private String hint(){
        if(waiting>0)return tr("await");
        if(confirm>0)return tr("verify");
        if(result==TradeStatus.SPACE&&report.missing()>0)return tr("need_space",report.missing());
        if(result==TradeStatus.BOUGHT||result==TradeStatus.SOLD)return receipt;
        if(result==TradeStatus.STOCK&&tab!=3&&count()>0)return refusal(row());
        if(result!=TradeStatus.OK)return result.message().getString();
        if(tab==3)return tr("route_hint");
        if(count()==0)return "";
        if(row().reason()!=TradeStatus.OK)return refusal(row());
        String note=freight(row());
        if(!note.isEmpty())return note;
        var line=line();
        return switch(line.kind()){
            case HORSE->tr("horse_info");
            case REST->tr("room_info");
            case REPAIR->tr("repair_info");
            case CHANGE->tr("issue");
            case SELL->tr("plain");
            case ORDER->tr("order_ref",row().opened())+"   "+tr("release");
            case BUY->line.id().equals("chart")?tr("chart_info"):line.id().equals("buy_wheat")&&report.origin()==3?tr("trail"):tr("hint");
        };
    }
    private void routes(GuiGraphics g){
        if(count()==0){center(g,tr("no_routes"),W/2,135,380,SUB);return;}
        frame(g,12,73,209,160,BORDER,INK);
        for(int i=0;i<count();i++){
            var r=report.routes().get(i);int y=78+i*21;
            var line=Goods.get(r.house(),r.id());
            boolean active=i==selected;
            box(g,15,y,203,20,active?ON:hit(15,y,203,20)?HOT:i%2==0?ROW:INK);
            seal(g,r.house(),19,y+2,13,16);
            text(g,AtlasNames.capital(r.house()),37,y+6,81,active?GOLD:PALE);
            icon(g,item(line.item()),122,y+2);
            right(g,r.reason()==TradeStatus.OK?money(r.price()):tr(r.reason()==TradeStatus.STOCK?"filled":"closed"),212,y+6,70,
                r.reason()==TradeStatus.OK?TEAL:RED);
        }
        var r=report.routes().get(selected);var goods=Goods.get(r.house(),r.id());
        OakTheme.card(g,228,73,274,160,OakTheme.VELLUM_CARD,OakTheme.BORDER_DARK);
        map(g,r);
        text(g,tr("order_source",AtlasNames.capital(r.house())),364,82,129,GOLD);
        text(g,item(goods.item()).getHoverName().getString()+" ×"+goods.count()+"  ·  "+money(r.price()),364,98,129,PALE);
        text(g,r.reason()==TradeStatus.OK?tr("cap",r.left()):tr(r.reason()==TradeStatus.STOCK?"filled":"closed"),364,114,129,r.reason()==TradeStatus.OK?TEAL:RED);
        text(g,tr("deadline",r.due()),364,130,129,SUB);
        text(g,tr("quote",report.turn()),364,146,129,SUB);
        text(g,tr("gate",r.x(),r.z()),364,164,129,PALE);
        double dx=r.x()-minecraft.player.getX(),dz=r.z()-minecraft.player.getZ();
        int dir=Math.floorMod((int)Math.round(Math.atan2(dz,dx)*4/Math.PI),8);
        text(g,tr("distance",tr("dir"+dir),Math.round(Math.hypot(dx,dz))),364,180,129,PALE);
        button(g,363,202,132,21,tr("navigate"),Compass.target==r.house()*3?OakTheme.Tone.COPPER:OakTheme.Tone.SKY,true,Compass.target==r.house()*3);
        if(hit(363,79,132,116))tip=r.reason()==TradeStatus.OK?tr("window",r.opened(),r.due()):r.reason().message().getString();
    }
    private void map(GuiGraphics g,TradeView.Route destination){
        int px=minecraft.player.getBlockX(),pz=minecraft.player.getBlockZ(),minX=px,maxX=px,minZ=pz,maxZ=pz;
        for(var n:report.routes()){
            minX=Math.min(minX,n.x());maxX=Math.max(maxX,n.x());minZ=Math.min(minZ,n.z());maxZ=Math.max(maxZ,n.z());
        }
        double ratio=99.0/Math.max(1,Math.max(maxX-minX,maxZ-minZ));
        int left=295-(int)Math.round((maxX+minX)*.5*ratio),top=145-(int)Math.round((maxZ+minZ)*.5*ratio);
        frame(g,236,81,119,128,OakTheme.BORDER_DARK,OakTheme.VELLUM_RECESS);
        for(int n=0;n<5;n++){box(g,245+n*25,83,1,124,OakTheme.SHADOW_CREAM);box(g,238,94+n*25,115,1,OakTheme.SHADOW_CREAM);}
        center(g,tr("north")+" ↑",296,84,58,SUB);
        int x0=left+(int)Math.round(px*ratio),y0=top+(int)Math.round(pz*ratio);
        int x1=left+(int)Math.round(destination.x()*ratio),y1=top+(int)Math.round(destination.z()*ratio);
        for(int k=0;k<=18;k++)box(g,x0+(x1-x0)*k/18,y0+(y1-y0)*k/18,1,1,OakTheme.COPPER_DARK);
        for(var n:report.routes()){
            int x=left+(int)Math.round(n.x()*ratio),y=top+(int)Math.round(n.z()*ratio);
            if(n==destination)frame(g,x-6,y-6,13,13,OakTheme.COPPER_DARK,OakTheme.VELLUM_SEL);
            frame(g,x-3,y-3,7,7,OakTheme.OAK_OUTLINE,0xff000000|Crown.of(n.house()).rgb());
            if(hit(x-5,y-5,11,11))tip=AtlasNames.capital(n.house());
        }
        frame(g,x0-2,y0-2,5,5,OakTheme.OAK_OUTLINE,OakTheme.BAR_GREEN);
        center(g,"◆ "+tr("you"),295,215,112,TEAL);
    }
    private void guide(GuiGraphics g){
        OakTheme.card(g,12,73,490,189,OakTheme.VELLUM_CARD,OakTheme.BORDER_DARK);
        text(g,tr("help"),23,83,450,GOLD);
        for(int i=1;i<=5;i++)wrapped(g,i+".  "+tr("help"+i),23,103+(i-1)*30,469,26,i%2==0?SUB:PALE);
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
        point(mouseX,mouseY);tip="";renderBackground(g);
        g.pose().pushPose();g.pose().translate(ox,oy,0);g.pose().scale(scale,scale,1);
        OakTheme.window(g,W,H);
        header(g);
        if(help)guide(g);
        else{
            if(tab==3)routes(g);else{list(g);detail(g);}
            int color=result!=TradeStatus.OK&&result.ordinal()>TradeStatus.DELIVERED.ordinal()||
                result==TradeStatus.OK&&tab!=3&&count()>0&&row().reason()!=TradeStatus.OK?RED:confirm>0?GOLD:PALE;
            wrapped(g,hint(),16,239,480,24,color);
        }
        String keys=help?"help_keys":report.chart()?"chart_keys":tab==3?"routes_keys":"keys";
        text(g,tr(keys),16,272,help||report.chart()?414:344,SUB);
        if(!help&&!report.chart()){
            button(g,367,266,65,18,tr("talk"),OakTheme.Tone.CREAM,waiting==0&&!counterOnly,false);
            if(counterOnly&&hit(367,266,65,18))tip=tr("home_job");
        }
        if(!help)button(g,437,266,65,18,tr(report.chart()?"map":"refresh"),OakTheme.Tone.OAK,waiting==0,false);
        OakTheme.tooltip(g,font,mx,my,W,H,tip);
        g.pose().popPose();
    }
}
