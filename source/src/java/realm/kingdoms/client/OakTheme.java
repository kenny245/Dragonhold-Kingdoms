package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.util.Mth;
import realm.kingdoms.*;

/** Shared Minecraft-native carved oak, copper-rivet and warm cream vellum theme (Concept C). */
final class OakTheme {
    private OakTheme(){}

    // Oak wood frame & copper hardware
    static final int SHADOW       = 0x98100a06;
    static final int OAK_OUTLINE  = 0xff160e08;
    static final int OAK_DARK     = 0xff26170e;
    static final int OAK_MID      = 0xff462d1c;
    static final int OAK_LIGHT    = 0xff6b472d;
    static final int OAK_HI       = 0xff8c613e;

    static final int COPPER       = 0xffd5793d;
    static final int COPPER_HI    = 0xfff3a867;
    static final int COPPER_DARK  = 0xff7b3c17;
    static final int VERDIGRIS    = 0xff3b8772;

    // Warm cream vellum surfaces (daylight readable, high contrast)
    static final int VELLUM       = 0xfff1e6ce;
    static final int VELLUM_CARD  = 0xfffaf3e2;
    static final int VELLUM_ALT   = 0xffe8dab8;
    static final int VELLUM_RECESS= 0xffdfd0ac;
    static final int VELLUM_HOVER = 0xfffff9ec;
    static final int VELLUM_SEL   = 0xfff4d695;
    static final int VELLUM_WARN  = 0xfffbe8e2;
    static final int VELLUM_TIP   = 0xffebf5e4;

    static final int BORDER_DARK  = 0xff4a3321;
    static final int BORDER_WARM  = 0xff8b7250;
    static final int HI_CREAM     = 0xfffffdf6;
    static final int SHADOW_CREAM = 0xffc6b48e;

    // Slot & pixel bar colors
    static final int SLOT_BG      = 0xffd8c7a3;
    static final int SLOT_SHADOW  = 0xff7e6b4f;
    static final int SLOT_HI      = 0xfffffbf0;
    static final int BAR_TRACK    = 0xff473627;
    static final int BAR_EMPTY    = 0xff75624d;
    static final int BAR_GREEN    = 0xff3fb86c;
    static final int BAR_GREEN_HI = 0xff87eba9;
    static final int BAR_GOLD     = 0xffe09f2b;
    static final int BAR_GOLD_HI  = 0xffffdc7e;
    static final int BAR_RED      = 0xffcf463d;
    static final int BAR_RED_HI   = 0xffff8f87;
    static final int BAR_SKY      = 0xff3682b8;
    static final int BAR_SKY_HI   = 0xff7fc4f5;

    // High-contrast ink colors on cream vellum
    static final int INK          = 0xff2b1d12;
    static final int INK_SOFT     = 0xff5a4330;
    static final int INK_MUTE     = 0xff715a42;
    static final int INK_GOLD     = 0xff91470b;
    static final int INK_EMERALD  = 0xff1c6b3b;
    static final int INK_CRIMSON  = 0xffa62820;
    static final int INK_SKY      = 0xff1b5b8a;

    // Bright text on dark/colored buttons & floating HUD
    static final int BTN_TEXT     = 0xfffff6e3;
    static final int BTN_GOLD     = 0xffffdf8c;
    static final int BTN_DISABLED = 0xffa3927b;
    static final int TIP_BG       = 0xf523160f;

    // Saturated heraldic ink colors readable on warm cream vellum for all 11 factions
    private static final int[] CREST_INK = {
        0xffb54a0c, // 0 Dragonhold
        0xff1d4b8a, // 1 Frostfir
        0xff5f318c, // 2 Cloudbell
        0xff8f620a, // 3 Goldgrain
        0xff27632a, // 4 Greenstag
        0xff0e626e, // 5 Tidesail
        0xff9e251e, // 6 Redsand
        0xff3d3952, // 7 Ironridge
        0xff465c66, // 8 Whitefeather
        0xff205f85, // 9 Indigosail
        0xff7a1e2e  // 10 Crimson Wolves
    };

    enum Tone { OAK, COPPER, CREAM, EMERALD, CRIMSON, SKY }

    static int crestInk(int house){
        return CREST_INK[Crown.safe(house)];
    }

    static void fillRect(PoseStack g,int x,int y,int w,int h,int color){
        if(w>0&&h>0)GuiComponent.fill(g,x,y,x+w,y+h,color);
    }

    static void frame(PoseStack g,int x,int y,int w,int h,int border,int fill){
        fillRect(g,x,y,w,h,border);
        fillRect(g,x+1,y+1,w-2,h-2,fill);
    }

    /** Carved oak bezel with 4 copper corner rivets and warm cream vellum interior. */
    static void window(PoseStack g,int w,int h){
        fillRect(g,-3,-3,w+6,h+6,SHADOW);
        fillRect(g,0,0,w,h,OAK_OUTLINE);
        fillRect(g,1,1,w-2,h-2,OAK_MID);
        // 3D oak plank bevel
        fillRect(g,1,1,w-2,1,OAK_HI);
        fillRect(g,1,1,1,h-2,OAK_HI);
        fillRect(g,2,2,w-4,1,OAK_LIGHT);
        fillRect(g,2,2,1,h-4,OAK_LIGHT);
        fillRect(g,1,h-2,w-2,1,OAK_DARK);
        fillRect(g,w-2,1,1,h-2,OAK_DARK);
        // Subtle timber join lines
        fillRect(g,w/2,1,1,5,OAK_DARK);
        fillRect(g,w/2,h-6,1,5,OAK_DARK);
        // Inner vellum sheet with recessed dark rim
        fillRect(g,6,6,w-12,h-12,OAK_OUTLINE);
        fillRect(g,7,7,w-14,h-14,VELLUM);
        fillRect(g,7,7,w-14,1,HI_CREAM);
        fillRect(g,7,7,1,h-14,HI_CREAM);
        fillRect(g,7,h-8,w-14,1,SHADOW_CREAM);
        fillRect(g,w-8,7,1,h-14,SHADOW_CREAM);
        // Four riveted copper corner brackets
        rivet(g,2,2);
        rivet(g,w-7,2);
        rivet(g,2,h-7);
        rivet(g,w-7,h-7);
    }

    static void rivet(PoseStack g,int x,int y){
        fillRect(g,x,y,5,5,OAK_OUTLINE);
        fillRect(g,x+1,y+1,3,3,COPPER);
        fillRect(g,x+1,y+1,2,1,COPPER_HI);
        fillRect(g,x+1,y+1,1,2,COPPER_HI);
        fillRect(g,x+3,y+2,1,2,COPPER_DARK);
        fillRect(g,x+2,y+3,2,1,COPPER_DARK);
    }

    static void card(PoseStack g,int x,int y,int w,int h){
        card(g,x,y,w,h,VELLUM_CARD,BORDER_WARM);
    }

    static void card(PoseStack g,int x,int y,int w,int h,int fill,int border){
        fillRect(g,x,y,w,h,border);
        fillRect(g,x+1,y+1,w-2,h-2,fill);
        if(w>4&&h>4){
            fillRect(g,x+1,y+1,w-2,1,HI_CREAM);
            fillRect(g,x+1,y+1,1,h-2,HI_CREAM);
            fillRect(g,x+1,y+h-2,w-2,1,SHADOW_CREAM);
            fillRect(g,x+w-2,y+1,1,h-2,SHADOW_CREAM);
        }
    }

    static void slot(PoseStack g,int x,int y,int w,int h){
        fillRect(g,x,y,w,h,BORDER_WARM);
        fillRect(g,x+1,y+1,w-2,h-2,SLOT_BG);
        fillRect(g,x+1,y+1,w-2,1,SLOT_SHADOW);
        fillRect(g,x+1,y+1,1,h-2,SLOT_SHADOW);
        fillRect(g,x+1,y+h-2,w-2,1,SLOT_HI);
        fillRect(g,x+w-2,y+1,1,h-2,SLOT_HI);
    }

    static void divider(PoseStack g,int x,int y,int w){
        fillRect(g,x,y,w,1,BORDER_WARM);
        fillRect(g,x,y+1,w,1,HI_CREAM);
        int cx=x+w/2;
        fillRect(g,cx-1,y-1,3,3,COPPER);
        fillRect(g,cx,y-1,1,1,COPPER_HI);
    }

    static void row(PoseStack g,int x,int y,int w,int h,boolean selected,boolean hot,boolean alt,int accent){
        int bg=selected?VELLUM_SEL:hot?VELLUM_HOVER:alt?VELLUM_ALT:VELLUM_CARD;
        int edge=selected?COPPER_DARK:hot?COPPER:BORDER_WARM;
        frame(g,x,y,w,h,edge,bg);
        if(selected&&accent!=0)fillRect(g,x+1,y+1,2,h-2,accent);
    }

    /** Chunky Minecraft-style beveled pixel button; returns recommended text color. */
    static int bevelButton(PoseStack g,int x,int y,int w,int h,Tone tone,boolean hot,boolean active,boolean enabled){
        if(!enabled){
            fillRect(g,x,y,w,h,BORDER_WARM);
            fillRect(g,x+1,y+1,w-2,h-2,VELLUM_RECESS);
            return INK_MUTE;
        }
        Tone actual=active&&tone==Tone.OAK?Tone.COPPER:tone;
        int bg,hi,lo,fg;
        switch(actual){
            case COPPER -> {
                bg=hot?0xffe08446:COPPER; hi=COPPER_HI; lo=COPPER_DARK; fg=BTN_TEXT;
            }
            case EMERALD -> {
                bg=hot?0xff34a362:0xff2a8a52; hi=0xff58c987; lo=0xff195733; fg=BTN_TEXT;
            }
            case CRIMSON -> {
                bg=hot?0xffcc3c33:0xffb33129; hi=0xffe86e66; lo=0xff6b1a15; fg=BTN_TEXT;
            }
            case SKY -> {
                bg=hot?0xff2e84bd:0xff2470a3; hi=0xff5eaee3; lo=0xff154566; fg=BTN_TEXT;
            }
            case CREAM -> {
                bg=active?VELLUM_SEL:hot?HI_CREAM:VELLUM_CARD;
                hi=HI_CREAM; lo=SHADOW_CREAM; fg=active?INK_GOLD:INK;
            }
            default -> {
                bg=hot?0xff583924:OAK_MID; hi=OAK_HI; lo=OAK_DARK; fg=hot?BTN_GOLD:BTN_TEXT;
            }
        }
        fillRect(g,x,y,w,h,actual==Tone.CREAM?(active?COPPER_DARK:BORDER_DARK):OAK_OUTLINE);
        fillRect(g,x+1,y+1,w-2,h-2,bg);
        fillRect(g,x+1,y+1,w-2,1,hi);
        fillRect(g,x+1,y+1,1,h-2,hi);
        fillRect(g,x+1,y+h-2,w-2,1,lo);
        fillRect(g,x+w-2,y+1,1,h-2,lo);
        return fg;
    }

    /** File-folder style top tab; returns recommended text color. */
    static int tab(PoseStack g,int x,int y,int w,int h,boolean active,boolean hot){
        if(active){
            fillRect(g,x,y,w,h,BORDER_DARK);
            fillRect(g,x+1,y+1,w-2,h-1,VELLUM_CARD);
            fillRect(g,x+1,y+1,w-2,2,COPPER);
            fillRect(g,x+1,y+1,w-2,1,COPPER_HI);
            return INK_GOLD;
        }
        int bg=hot?0xff593923:0xff3b2517;
        fillRect(g,x,y+1,w,h-1,OAK_OUTLINE);
        fillRect(g,x+1,y+2,w-2,h-2,bg);
        fillRect(g,x+1,y+2,w-2,1,hot?OAK_HI:OAK_LIGHT);
        return hot?BTN_GOLD:0xffe4d3b8;
    }

    /** Discrete Minecraft-style pixel-stepped progress bar. */
    static void pixelBar(PoseStack g,int x,int y,int w,int h,int value,int max,int segments,int fillCol,int hiCol){
        fillRect(g,x,y,w,h,OAK_OUTLINE);
        fillRect(g,x+1,y+1,w-2,h-2,BAR_TRACK);
        int innerW=w-4,innerH=Math.max(1,h-4);
        int clamped=Mth.clamp(value,0,Math.max(1,max));
        int lit=Math.round((float)clamped*segments/Math.max(1,max));
        int gap=1;
        for(int i=0;i<segments;i++){
            int sx=x+2+i*innerW/segments;
            int ex=x+2+(i+1)*innerW/segments-(i==segments-1?0:gap);
            int sw=Math.max(1,ex-sx);
            boolean on=i<lit;
            fillRect(g,sx,y+2,sw,innerH,on?fillCol:BAR_EMPTY);
            if(on&&innerH>=3)fillRect(g,sx,y+2,sw,1,hiCol);
        }
    }

    /** Crisp red urgent alert dot for pending lord letters / petitions. */
    static void alertBadge(PoseStack g,Font font,int x,int y,int count){
        if(count<=0)return;
        String s=count>9?"!":Integer.toString(count);
        int w=Math.max(9,font.width(s)+4);
        fillRect(g,x,y,w,9,OAK_OUTLINE);
        fillRect(g,x+1,y+1,w-2,7,0xffc93228);
        font.draw(g,s,x+(w-font.width(s))/2f,y+1,BTN_TEXT);
    }

    /** Dark oak floating tooltip clamped safely within the screen canvas. */
    static void tooltip(PoseStack g,Font font,int mx,int my,int width,int height,String detail){
        if(detail==null||detail.isBlank())return;
        var text=new TextComponent(detail);
        var lines=font.split(text,Math.min(264,width-24));
        if(lines.size()*11+20>height)lines=font.split(text,Math.max(80,width-28));
        int w=12;
        for(var row:lines)w=Math.max(w,font.width(row)+12);
        int h=lines.size()*11+8;
        float scale=Math.min(1f,(height-14f)/Math.max(1,h));
        int visible=Math.round(h*scale);
        int x=Mth.clamp(mx-w/2,8,Math.max(8,width-w-8));
        int y=my+13+visible<=height-8?my+13:Math.max(8,my-visible-4);
        g.pushPose();g.translate(x,y,350);g.scale(scale,scale,1);
        fillRect(g,-1,-1,w+2,h+2,OAK_OUTLINE);
        frame(g,0,0,w,h,COPPER,TIP_BG);
        for(int i=0;i<lines.size();i++)font.draw(g,lines.get(i),6,5+i*11,BTN_TEXT);
        g.popPose();
    }

    /** Floating HUD plaque styled in carved oak & copper (Compass / CounterHint). */
    static void hudPlaque(PoseStack g,int x0,int y0,int x1,int y1){
        GuiComponent.fill(g,x0-1,y0-1,x1+1,y1+1,0xe0160e08);
        GuiComponent.fill(g,x0,y0,x1,y1,0xd82a1c12);
        GuiComponent.fill(g,x0,y0,x1,y0+1,0xee9c6838);
        GuiComponent.fill(g,x0,y1-1,x1,y1,0xee54351d);
        GuiComponent.fill(g,x0,y0,x0+1,y1,0xee784e29);
        GuiComponent.fill(g,x1-1,y0,x1,y1,0xee54351d);
    }

    /** Count Dragonhold towns currently waiting on a lord reply or active petition. */
    static int urgentCount(Expanse m){
        if(m==null)return 0;
        int n=0;
        for(var t:m.towns){
            if(t.occupier!=Crown.HOME||t.stage<1)continue;
            if(t.writ!=null&&t.writ.state==Writ.State.PETITION||Petition.current(m,t)!=Petition.NONE)n++;
        }
        return n;
    }

    /** Find the first Dragonhold town with an urgent lord reply or petition, or 0 if none. */
    static int firstUrgentTown(Expanse m){
        if(m==null)return 0;
        for(var t:m.towns){
            if(t.occupier!=Crown.HOME||t.stage<1)continue;
            if(t.writ!=null&&t.writ.state==Writ.State.PETITION||Petition.current(m,t)!=Petition.NONE)return t.id;
        }
        return 0;
    }

    /** Plain-language summary of a noble's dominant personality traits. */
    static String personalityLine(Peerage.Noble n){
        StringBuilder sb=new StringBuilder();
        boolean zh=RoyalText.words("1","0").equals("1");
        if(n.honour()>=4)sb.append(zh?"重诺守信":"Honourable");
        else if(n.mercy()>=4)sb.append(zh?"仁厚爱民":"Merciful");
        else if(n.courage()>=4)sb.append(zh?"胆大敢战":"Brave");
        else sb.append(zh?"沉稳干练":"Steady");
        sb.append(zh?" · ":" · ");
        if(n.courage()>=4&&n.honour()>=4)sb.append(zh?"能守硬仗":"Stalwart defender");
        else if(n.ambition()>=4)sb.append(zh?"野心勃勃":"Ambitious");
        else if(n.greed()>=4)sb.append(zh?"精于算计":"Shrewd with coin");
        else if(n.mercy()>=4)sb.append(zh?"体恤百姓口粮":"Protects rations");
        else sb.append(zh?"可靠易管":"Dependable");
        return sb.toString();
    }
}
