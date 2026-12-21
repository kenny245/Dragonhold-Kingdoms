package realm.kingdoms.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import realm.kingdoms.Kingdoms;

/** Interactive Dragonhold Codex ("龙冠魔典"): live keybinding quick-reference
 * and six illustrated chapters covering core gameplay loops. */
public final class CodexScreen extends PaperScreen {
    private static final int CHAPTERS=6;
    private static int savedChapter;
    private int chapter=savedChapter;
    private ItemStack codexIcon=ItemStack.EMPTY;

    private CodexScreen(){super(tr("title"));}
    public static void open(){
        Minecraft.getInstance().setScreen(new CodexScreen());
    }
    private static String tr(String key,Object... args){return word("codex."+key,args);}

    @Override protected void init(){
        super.init();
        var id=ResourceLocation.tryParse(Kingdoms.ID+":royal_codex");
        var item=id==null?null:BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        codexIcon=item==null?ItemStack.EMPTY:new ItemStack(item);
    }
    @Override public void onClose(){
        savedChapter=chapter;
        super.onClose();
    }
    private void select(int next){
        chapter=Math.floorMod(next,CHAPTERS);
        savedChapter=chapter;
        clearFocus();
    }
    private String keyLabel(KeyMapping mapping,String fallback){
        if(mapping==null)return fallback;
        if(mapping.isUnbound())return tr("bound_none");
        return mapping.getTranslatedKeyMessage().getString();
    }
    private String findKey(String id,String fallback){
        if(minecraft==null)return fallback;
        for(var km:minecraft.options.keyMappings){
            if(id.equals(km.getName()))return keyLabel(km,fallback);
        }
        return fallback;
    }
    private void wrapped(GuiGraphics g,String text,int x,int y,int w,int rows,int step,int color){
        var split=font.split(Component.literal(text),w);
        for(int i=0;i<Math.min(split.size(),rows);i++)g.drawString(font,split.get(i),x,y+i*step,color,false);
        if(split.size()>rows&&hit(x,y,w,rows*step))hint(text);
    }
    private void keyCard(GuiGraphics g,int x,int y,int w,int h,String badge,String title,String desc){
        OakTheme.card(g,x,y,w,h,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        rect(g,x+1,y+1,2,h-2,OakTheme.COPPER);
        int bw=Math.max(22,Math.min(68,font.width(badge)+10));
        rect(g,x+7,y+4,bw,12,DEEP);
        frame(g,x+7,y+4,bw,12,OakTheme.COPPER);
        center(g,badge,x+8,y+6,bw-2,GOLD);
        line(g,title,x+11+bw,y+6,w-16-bw,INK);
        wrapped(g,desc,x+7,y+19,w-14,3,10,SOFT);
    }
    private void sectionCard(GuiGraphics g,int x,int y,int w,int h,int accent,String heading,String body){
        OakTheme.card(g,x,y,w,h,OakTheme.VELLUM_CARD,OakTheme.BORDER_WARM);
        rect(g,x+1,y+1,3,h-2,accent);
        line(g,heading,x+9,y+5,w-16,OakTheme.INK_GOLD);
        wrapped(g,body,x+9,y+17,w-16,2,10,SOFT);
    }
    @Override void paint(GuiGraphics g,float partial){
        String atlasKey=keyLabel(Compass.key,"J");
        String talkKey=keyLabel(Compass.inspect,"K");
        String orderKey=findKey("key.dragonkingdoms.orders","V");

        // Header bar
        line(g,tr("title"),38,9,200,GOLD);
        line(g,tr("subtitle"),38,22,400,0xffe4cfa8);
        button(g,456,10,74,20,tr("close"),false,this::onClose);

        // Left chapter navigation rail
        rect(g,10,43,128,224,OAK);
        frame(g,10,43,128,224,OakTheme.OAK_OUTLINE);
        rect(g,11,44,126,1,OakTheme.OAK_HI);
        for(int i=0;i<CHAPTERS;i++){
            int idx=i;
            button(g,16,50+i*32,116,27,(i+1)+". "+tr("tab."+i),chapter==i,()->select(idx));
        }
        // Decorative codex icon + chapter index
        rect(g,16,243,116,19,DEEP);
        frame(g,16,243,116,19,OakTheme.OAK_LIGHT);
        if(!codexIcon.isEmpty())itemIcon(g,codexIcon,19,245);
        center(g,(chapter+1)+" / "+CHAPTERS,36,249,92,GOLD);

        // Right vellum reading desk
        paper(g,144,43,386,224);
        line(g,tr("head."+chapter),158,52,358,OakTheme.INK_GOLD);
        OakTheme.divider(g,158,65,358);
        wrapped(g,tr("lead."+chapter),158,71,358,2,11,SOFT);

        if(chapter==0){
            keyCard(g,158,97,175,50,atlasKey,tr("k0.title"),tr("k0.desc",atlasKey));
            keyCard(g,341,97,175,50,talkKey,tr("k1.title"),tr("k1.desc"));
            keyCard(g,158,150,175,50,orderKey,tr("k2.title"),tr("k2.desc"));
            keyCard(g,341,150,175,50,"R / F / G",tr("k3.title"),tr("k3.desc",talkKey,atlasKey));
            keyCard(g,158,203,175,50,tr("k4.badge"),tr("k4.title"),tr("k4.desc"));
            keyCard(g,341,203,175,50,"Alt+"+atlasKey,tr("k5.title"),tr("k5.desc"));
        }else{
            int[] accents={OakTheme.COPPER,OakTheme.VERDIGRIS,OakTheme.BAR_GOLD,OakTheme.BAR_SKY};
            for(int i=0;i<4;i++){
                String h=switch(chapter){
                    case 1 -> i==0?tr("c1.h0",atlasKey):i==2?tr("c1.h2",talkKey):tr("c1.h"+i);
                    case 4 -> i==2?tr("c4.h2",atlasKey):tr("c4.h"+i);
                    case 5 -> i==0?tr("c5.h0",orderKey):tr("c5.h"+i);
                    default -> tr("c"+chapter+".h"+i);
                };
                String b=switch(chapter){
                    case 1 -> i==0?tr("c1.b0",atlasKey):i==2?tr("c1.b2",talkKey):tr("c1.b"+i);
                    case 2 -> i==1?tr("c2.b1",talkKey,atlasKey):tr("c2.b"+i);
                    case 4 -> i==2?tr("c4.b2",atlasKey):tr("c4.b"+i);
                    case 5 -> i==0?tr("c5.b0",talkKey,orderKey):tr("c5.b"+i);
                    default -> tr("c"+chapter+".b"+i);
                };
                sectionCard(g,158,97+i*41,358,38,accents[i%accents.length],h,b);
            }
        }

        // Bottom footer controls
        button(g,12,276,66,18,tr("prev"),false,()->select(chapter-1));
        button(g,82,276,66,18,tr("next"),false,()->select(chapter+1));
        center(g,tr("footer"),154,281,264,PALE);
        button(g,424,276,106,18,tr("open_atlas",atlasKey),true,()->{
            savedChapter=chapter;
            Compass.openAtlas(minecraft);
        });
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_ESCAPE){onClose();return true;}
        if(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_PAGE_UP){select(chapter-1);return true;}
        if(key==GLFW.GLFW_KEY_RIGHT||key==GLFW.GLFW_KEY_PAGE_DOWN){select(chapter+1);return true;}
        if(key>=GLFW.GLFW_KEY_1&&key<=GLFW.GLFW_KEY_6){select(key-GLFW.GLFW_KEY_1);return true;}
        return super.keyPressed(key,scan,mods);
    }
}
