package realm.kingdoms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.Accession;
import realm.kingdoms.Crown;
import realm.kingdoms.StatusNote;

/** A choice remains a preview until the server acknowledges this world and ticket. */
public final class FoundingScreen extends PaperScreen {
    // Primary timber, beam, footing and roof, in boroughs.py palette order.
    private static final Item[][] MATERIALS={
        {Items.OAK_PLANKS,Items.SPRUCE_LOG,Items.STONE_BRICKS,Items.WAXED_CUT_COPPER_STAIRS},
        {Items.SPRUCE_PLANKS,Items.DARK_OAK_LOG,Items.STONE_BRICKS,Items.DEEPSLATE_TILE_STAIRS},
        {Items.BIRCH_PLANKS,Items.DARK_OAK_LOG,Items.CALCITE,Items.PURPUR_STAIRS},
        {Items.OAK_PLANKS,Items.SPRUCE_LOG,Items.SMOOTH_SANDSTONE,Items.BRICK_STAIRS},
        {Items.DARK_OAK_PLANKS,Items.BIRCH_LOG,Items.MOSSY_STONE_BRICKS,Items.MOSSY_STONE_BRICK_STAIRS},
        {Items.MANGROVE_PLANKS,Items.JUNGLE_LOG,Items.SANDSTONE,Items.WAXED_OXIDIZED_CUT_COPPER_STAIRS},
        {Items.ACACIA_PLANKS,Items.DARK_OAK_LOG,Items.SMOOTH_SANDSTONE,Items.SMOOTH_RED_SANDSTONE_STAIRS},
        {Items.SPRUCE_PLANKS,Items.DARK_OAK_LOG,Items.DEEPSLATE_BRICKS,Items.POLISHED_BLACKSTONE_BRICK_STAIRS}
    };
    private static final int[] POPULATION={1,2,1,0},WEALTH={1,2,2,0};
    private static final Item[] SYMBOLS={Items.WRITABLE_BOOK,Items.EMERALD,Items.IRON_SWORD,Items.IRON_PICKAXE};
    // InventoryScreen may open the creative inventory. Restore only this invitation's choices
    // when the player returns, without keeping a screen, player or world alive across disconnect.
    private record Draft(long ticket,int house,int egg,int government,int style,int population,int wealth,int page){}
    private static Draft resume;
    private final long ticket;
    private final ItemStack[] eggs=new ItemStack[4],symbols=new ItemStack[4],materials=new ItemStack[4];
    private int mask,house,egg,government,style,population=1,wealth=1;
    private int page,ticks,waiting,shownPalette=-1;
    private boolean ice,tabbing,enterDown,leaving,retry,needsRoom;

    public FoundingScreen(long ticket,boolean ice,int mask){
        super(tr("title"));
        this.ticket=ticket;
        for(int i=0;i<symbols.length;i++)symbols[i]=new ItemStack(SYMBOLS[i]);
        options(ice,mask);
    }
    public static void show(long ticket,boolean ice,int mask){
        var mc=Minecraft.getInstance();
        if(ticket==0){
            resume=null;
            if(mc.screen instanceof FoundingScreen)mc.setScreen(null);
            return;
        }
        if(mc.level==null||mc.player==null)return;
        if(mc.screen instanceof FoundingScreen current&&current.ticket==ticket){
            current.options(ice,mask);
            return;
        }
        var next=new FoundingScreen(ticket,ice,mask);
        if(resume!=null&&resume.ticket==ticket&&next.allowed(resume.house)){
            next.house=resume.house;
            next.egg=next.ice?resume.egg:0;
            next.government=resume.government;
            next.style=resume.style;
            next.population=resume.population;
            next.wealth=resume.wealth;
            next.page=resume.page;
            next.retry=true;
            next.needsRoom=true;
        }
        resume=null;
        mc.setScreen(next);
    }
    private void options(boolean enabled,int choices){
        boolean available=enabled&&ModList.get().isLoaded("iceandfire");
        if(available&&!ice)for(int i=1;i<=3;i++)eggs[i]=new ItemStack(Accession.egg(i));
        int allowed=choices&255;
        if(mask==allowed&&ice==available)return;
        ice=available;
        if(!ice)egg=0;
        mask=allowed;
        if(!allowed(house)){
            house=mask==0?0:Integer.numberOfTrailingZeros(mask);
            page=0;
        }
        clearFocus();
    }
    private boolean allowed(int h){return (mask&(1<<h))!=0;}
    private static String tr(String key,Object... args){return word("founding."+key,args);}
    private String seat(int h){return h==0?tr("wilderness"):AtlasNames.capital(h);}
    private int palette(){return style==0?house:style;}
    private String styleName(){return style==0?tr("traditional",AtlasNames.realm(house)):AtlasNames.realm(style);}
    private String governmentName(){return word("rule."+government);}
    private void preset(int index){
        government=index;
        population=POPULATION[index];
        wealth=WEALTH[index];
        style=0;
    }
    private boolean matchesPreset(int i){
        return government==i&&style==0&&population==POPULATION[i]&&wealth==WEALTH[i];
    }
    private void submit(){
        if(waiting>0||locked()||!allowed(house)||page!=2)return;
        waiting=1;
        needsRoom=false;
        clearFocus();
        Accession.choose(ticket,house,ice?egg:0,government,style,population,wealth);
    }
    @Override public void tick(){
        ticks++;
        var invite=Accession.invitation;
        if(invite==null||invite.ticket()!=ticket)return;
        var code=invite.problem();
        if(invite.locked()){
            var c=invite.signed();
            if(waiting==0||page!=2)clearFocus();
            house=c.house;government=c.government;style=c.style;population=c.population;wealth=c.wealth;egg=c.egg;
            page=2;retry=false;waiting=Math.max(1,waiting);
        }else if(waiting>0&&code!=StatusNote.Code.NONE){
            waiting=0;retry=true;clearFocus();
        }
        needsRoom=code==StatusNote.Code.FOUND_NO_ROOM;
        // A timeout cannot revoke a signature. Only ask for the existing receipt.
        if(waiting>0&&++waiting%100==0)Accession.check(ticket);
    }
    private boolean locked(){
        var invite=Accession.invitation;
        return invite!=null&&invite.ticket()==ticket&&invite.locked();
    }
    private void go(int next){
        if(waiting>0||mask==0)return;
        page=next;
        retry=false;
        clearFocus();
    }
    @Override void clearFocus(){super.clearFocus();tabbing=false;}
    @Override public void mouseMoved(double x,double y){super.mouseMoved(x,y);tabbing=false;}
    @Override public void onClose(){
        leaving=!leaving;
        clearFocus();
    }
    private void quit(){
        if(minecraft.level!=null){
            minecraft.level.disconnect();
            minecraft.clearLevel();
        }
        minecraft.setScreen(new TitleScreen());
    }
    private void inventory(){
        if(!needsRoom||leaving||minecraft.player==null)return;
        resume=new Draft(ticket,house,egg,government,style,population,wealth,page);
        minecraft.setScreen(new InventoryScreen(minecraft.player));
    }
    @Override public boolean mouseClicked(double x,double y,int key){
        if(needsRoom&&!leaving&&key>1&&minecraft.options.keyInventory.matchesMouse(key)){
            inventory();return true;
        }
        return super.mouseClicked(x,y,key);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_ESCAPE){onClose();return true;}
        if(needsRoom&&!leaving&&minecraft.options.keyInventory.matches(key,scan)){
            inventory();return true;
        }
        if(key==GLFW.GLFW_KEY_TAB){tabbing=true;return super.keyPressed(key,scan,mods);}
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER||key==GLFW.GLFW_KEY_SPACE){
            if(enterDown)return true;
            enterDown=true;
            if(tabbing)return super.keyPressed(key,scan,mods);
            if(leaving)quit();
            else if(waiting==0&&mask!=0){
                Compass.turn();
                if(page==2)submit();else go(page+1);
            }
            return true;
        }
        if(leaving||waiting>0||mask==0)return true;
        int n=key-GLFW.GLFW_KEY_1;
        if(key==GLFW.GLFW_KEY_RIGHT&&page<2)go(page+1);
        else if(key==GLFW.GLFW_KEY_LEFT&&page>0)go(page-1);
        else if(page==0&&n>=0&&n<8&&allowed(n))house=n;
        else if(page==1&&n>=0&&n<4)preset(n);
        else if(page==1&&ice&&key==GLFW.GLFW_KEY_R)egg=0;
        else if(page==1&&ice&&key==GLFW.GLFW_KEY_F)egg=1;
        else if(page==1&&ice&&key==GLFW.GLFW_KEY_I)egg=2;
        else if(page==1&&ice&&key==GLFW.GLFW_KEY_L)egg=3;
        else return super.keyPressed(key,scan,mods);
        clearFocus();
        Compass.turn();
        return true;
    }
    @Override public boolean keyReleased(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER||key==GLFW.GLFW_KEY_SPACE)enterDown=false;
        return super.keyReleased(key,scan,mods);
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        renderBackground(g);
        super.render(g,x,y,partial);
    }
    private void seal(GuiGraphics g,int h,int x,int y,int w){
        AtlasCanvas.image(g,AtlasCanvas.ARMS[h],x,y,w,w*5/4,32,40);
    }
    private void materials(GuiGraphics g,int x,int y){
        if(palette()!=shownPalette){
            shownPalette=palette();
            for(int i=0;i<4;i++)materials[i]=new ItemStack(MATERIALS[shownPalette][i]);
        }
        for(int i=0;i<4;i++){
            int left=x+i*23;
            OakTheme.slot(g,left,y,20,20);
            itemIcon(g,materials[i],left+2,y+2);
            if(hit(left,y,20,20))hint(materials[i].getHoverName().getString());
        }
    }
    private void eggIcon(GuiGraphics g,int choice,int x,int y){
        var shown=eggs[choice==0?1+ticks/24%3:choice];
        if(shown.isEmpty())center(g,"?",x,y+4,16,INK);
        else itemIcon(g,shown,x,y);
    }
    private void realms(GuiGraphics g){
        for(int i=0;i<8;i++){
            int h=i,x=13+i%2*128,y=47+i/2*47;
            boolean on=house==h&&allowed(h);
            button(g,x,y,123,42,"",on,allowed(h)?()->house=h:null);
            seal(g,h,x+7,y+6,24);
            line(g,AtlasNames.realm(h),x+35,y+9,74,on?GOLD:OakTheme.crestInk(h));
            line(g,allowed(h)?seat(h):tr("unavailable"),x+35,y+24,83,on?PALE:SOFT);
            line(g,Integer.toString(h+1),x+111,y+7,8,on?GOLD:OakTheme.INK_MUTE);
        }
    }
    private void preview(GuiGraphics g,int x){
        OakTheme.card(g,x,47,253,183);
        vista(g,x+4,51);
        line(g,AtlasNames.realm(house)+"  ·  "+seat(house),x+10,134,232,OakTheme.crestInk(house));
        paragraph(g,house==0?tr("homeland"):AtlasNames.tr("lore."+house),x+10,151,233,3,SOFT);
        OakTheme.divider(g,x+9,191,235);
        line(g,tr("materials",AtlasNames.realm(palette())),x+10,207,136,INK);
        materials(g,x+152,201);
    }
    private void tier(GuiGraphics g,int y,boolean residents){
        int current=residents?population:wealth;
        line(g,tr(residents?"population":"wealth"),282,y+6,72,SOFT);
        for(int i=0;i<3;i++){
            int n=i;
            button(g,355+i*56,y,53,21,tr("tier."+i),current==n,()->{
                if(residents)population=n;else wealth=n;
            });
        }
    }
    private void charter(GuiGraphics g){
        line(g,tr("preset"),14,52,57,SOFT);
        for(int i=0;i<4;i++){
            int n=i;
            button(g,73+i*114,45,110,23,(i+1)+"  "+tr("preset."+i),matchesPreset(i),()->preset(n));
        }
        OakTheme.card(g,13,75,253,155);
        line(g,tr("government"),23,84,233,OakTheme.INK_GOLD);
        for(int i=0;i<4;i++){
            int n=i,x=21+i%2*120,y=99+i/2*33;
            button(g,x,y,116,29,"",government==i,()->government=n);
            itemIcon(g,symbols[i],x+6,y+6);
            center(g,word("rule."+i),x+24,y+10,87,government==i?GOLD:INK);
        }
        OakTheme.divider(g,23,169,232);
        line(g,governmentName(),23,178,233,GOOD);
        paragraph(g,tr("effect."+government),23,193,233,3,SOFT);
        OakTheme.card(g,273,75,253,155);
        line(g,tr("style"),282,89,70,SOFT);
        button(g,355,82,20,"<",()->style=(style+7)%8);
        button(g,378,82,119,20,styleName(),false,()->style=(style+1)%8);
        button(g,500,82,20,">",()->style=(style+1)%8);
        tier(g,ice?108:143,true);
        tier(g,ice?134:174,false);
        if(!ice){
            line(g,tr("materials",AtlasNames.realm(palette())),282,117,136,INK);
            materials(g,421,111);
            center(g,tr("tier_hint"),281,206,238,SOFT);
            return;
        }
        line(g,tr("egg"),282,165,232,OakTheme.INK_GOLD);
        for(int i=0;i<4;i++){
            int n=i,x=281+60*i;
            button(g,x,179,56,44,"",egg==n,()->egg=n);
            eggIcon(g,i,x+20,184);
            center(g,tr("egg."+i),x+3,206,50,egg==n?GOLD:INK);
            if(hit(x,179,56,44))hint(tr("egg_detail."+i));
        }
    }
    private void review(GuiGraphics g){
        OakTheme.card(g,273,47,253,183);
        itemIcon(g,symbols[government],284,57);
        line(g,governmentName(),307,61,205,GOOD);
        paragraph(g,tr("effect."+government),284,81,231,3,SOFT);
        OakTheme.divider(g,283,118,232);
        line(g,tr("style_line",styleName()),285,129,228,INK);
        line(g,tr("population_line",tr("tier."+population)),285,146,228,INK);
        line(g,tr("wealth_line",tr("tier."+wealth)),285,163,228,INK);
        if(ice){
            eggIcon(g,egg,283,177);
            line(g,tr("egg_line",tr("egg."+egg)),305,181,207,INK);
        }
        OakTheme.divider(g,283,199,232);
        center(g,tr("final"),281,209,236,OakTheme.INK_GOLD);
    }
    @Override void paint(GuiGraphics g,float partial){
        rect(g,3,37,W-6,H-63,OakTheme.VELLUM);
        line(g,tr("title"),39,9,220,GOLD);
        line(g,tr("step."+page),39,22,225,PALE);
        if(leaving){
            seal(g,house,250,55,40);
            center(g,tr("exit_title"),30,124,480,INK);
            center(g,tr(locked()?"safe_exit":"exit_body"),24,147,492,SOFT);
            button(g,126,181,140,25,tr("stay"),true,this::onClose);
            button(g,274,181,140,25,tr("quit"),false,this::quit);
            center(g,tr("exit_keys"),10,282,520,GOLD);
            return;
        }
        if(page==0){realms(g);preview(g,273);}
        if(page==1)charter(g);
        if(page==2){preview(g,13);review(g);}
        var issue=Accession.problem();
        if(issue==null)OakTheme.divider(g,13,236,513);
        else center(g,issue.getString(),13,232,513,locked()&&!needsRoom?GOOD:BAD);
        button(g,13,244,83,23,tr("exit"),false,this::onClose);
        if(needsRoom){
            var key=minecraft.options.keyInventory;
            String label=key.isUnbound()?tr("inventory"):tr("inventory")+"  ["+key.getTranslatedKeyMessage().getString()+"]";
            button(g,104,244,198,23,label,false,this::inventory);
        }else line(g,mask==0?tr("no_realm"):waiting>0?tr(locked()?"locked":waiting>=100?"checking":"pending"):tr("chosen",seat(house)),105,251,196,waiting>0?GOOD:SOFT);
        if(page>0)button(g,311,244,78,23,tr("back"),false,waiting==0?()->go(page-1):null);
        String action=page<2?tr("next."+page):waiting>0?tr("sending"):retry?tr("retry"):tr("submit");
        pill(g,394,244,132,23,action,false,true,waiting>0||mask==0?null:()->{
            if(page==2)submit();else go(page+1);
        });
        for(int i=0;i<3;i++){
            int n=i;
            button(g,270+i*87,9,83,21,(i+1)+"  "+tr("tab."+i),page==i,
                waiting==0&&mask!=0?()->go(n):null);
        }
        center(g,tr(locked()?"safe_exit":page==0?"keys_realm":page==1?(ice?"keys_egg":"keys_start"):"keys_review"),10,282,520,GOLD);
    }
    // A heraldic scene rather than a terrain survey. All coordinates here are in the 245 × 74 inset.
    private void vista(GuiGraphics g,int x,int y){
        int accent=0xff000000|Crown.of(house).rgb(),roof=OakTheme.crestInk(palette());
        boolean night=house==2||house==7;
        int hills=night?0xff393347:house==6?0xffa95232:house==1?0xff69839a:0xff427061;
        int ground=house==1?0xffdceaf1:house==3?0xffd8a249:house==5?0xff277980:house==6?0xffe6a35c:0xff314943;
        g.pose().pushPose();g.pose().translate(x,y,0);
        g.fillGradient(0,0,245,74,night?0xff1b223d:0xff77aec2,night?0xffb77175:0xffffe3aa);
        int sun=night?0xfff2eacd:0xffffdf87;
        rect(g,184,9,14,22,sun);rect(g,180,13,22,14,sun);rect(g,182,11,18,18,sun);
        if(night){
            for(int i=0;i<22;i++)rect(g,9+i*37%226,4+i*i%22,1,1,PALE);
        }else{
            rect(g,65,17,29,3,0xbbfff5dc);rect(g,70,14,13,3,PALE);
            rect(g,193,26,32,3,0xccfff5de);
        }
        for(int i=0;i<5;i++){
            int left=49*i,n=4+Math.floorMod(i*3+house,6);
            for(int k=0;k<n;k++)rect(g,left+2*k,62-k*4,49-4*k,4,hills);
            if(house==1)rect(g,left+2*n,62-n*4,49-4*n,5,PALE);
        }
        rect(g,0,64,245,10,ground);
        for(int i=0;i<13;i++)rect(g,3+i*17,65+i*5%8,7+i%4,1,0x60ffe59e);
        int wall=night?0xff86738b:house==6?0xffd99467:0xffe1c494;
        for(int i=0;i<3;i++){
            int tx=106+32*i,top=house==0?50:house==6?37:31;
            if(i==1)top-=house==2?10:8;
            rect(g,tx,top,25,66-top,wall);
            rect(g,tx+18,top,7,66-top,OakTheme.OAK_HI);
            rect(g,tx-3,top-2,31,4,DEEP);
            for(int k=0;k<5;k++)rect(g,tx-3+3*k,top-4-2*k,31-6*k,2,k==4?accent:roof);
            rect(g,tx+6,top+6,4,7,DEEP);
            rect(g,tx+7,top+7,2,5,GOLD);
            if(i==1){
                rect(g,tx+12,top-21,1,10,DEEP);
                rect(g,tx+13,top-21,13,6,accent);rect(g,tx+13,top-21,13,1,GOLD);
            }
        }
        if(house!=0){
            rect(g,95,51,111,15,wall);rect(g,95,50,111,3,DEEP);
            for(int j=0;j<14;j++)rect(g,95+8*j,46,6,4,wall);
            rect(g,141,57,17,9,DEEP);rect(g,144,54,11,3,DEEP);
            for(int dx:new int[]{126,165})rect(g,dx,54,7,9,accent);
        }
        if(house==5){
            rect(g,72,41,2,21,DEEP);
            for(int k=0;k<5;k++)rect(g,75,43+3*k,3+3*k,3,PALE);
            rect(g,61,61,35,3,DEEP);rect(g,66,64,25,3,OAK);
        }else for(int dx:new int[]{65,79,214,226}){
            int ht=house==4?33:house==6?13:20+dx%8;
            rect(g,dx,69-ht,3,ht,DEEP);
            for(int k=0;k<4;k++)rect(g,dx-2-k*2,65-ht+k*5,7+4*k,5,house==6?0xff824529:0xff203f36);
        }
        seal(g,house,13,8,48);
        frame(g,0,0,245,74,OakTheme.BORDER_DARK);
        g.pose().popPose();
    }
}
