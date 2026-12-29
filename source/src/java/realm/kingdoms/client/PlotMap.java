package realm.kingdoms.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import realm.kingdoms.*;
import static realm.kingdoms.client.PaperScreen.*;
import static realm.kingdoms.Works.*;

/** The map samples only client chunks. It never asks the server to survey
 * a remote coordinate. One transform serves labels, markers and picking. */
final class PlotMap {
    private static final int X=9,Y=43,W=287,H=195,MID_X=X+W/2,MID_Z=Y+H/2;
    private static final double[] ZOOM={1./32,1./16,1./8,.25,.5,1,2,4,8};
    private final Planner ui;
    private final BorderLayer borders=new BorderLayer(X,Y,W,H,false);
    private Box legend;
    private int x,z,zoom=7,startX,startY,baseX,baseZ;
    private boolean dirty=true,held,moved;
    private long painted;
    private final int[] terrain=new int[72*49];
    PlotMap(Planner ui,BlockPos center){this.ui=ui;center(center);}
    void center(BlockPos p){x=p.getX();z=p.getZ();dirty=true;}
    private int worldX(int col){return x+(int)Math.round((col-MID_X)/ZOOM[zoom]);}
    private int worldZ(int row){return z+(int)Math.round((row-MID_Z)/ZOOM[zoom]);}
    private int screenX(int wx){return MID_X+(int)Math.round((wx-x)*ZOOM[zoom]);}
    private int screenZ(int wz){return MID_Z+(int)Math.round((wz-z)*ZOOM[zoom]);}
    private boolean inside(int a,int b){return a>X+2&&a<X+W-3&&b>Y+2&&b<Y+H-3;}
    boolean begin(int a,int b,int key){
        if(!inside(a,b)||key!=0||legend!=null&&legend.contains(a,b))return false;
        held=true;moved=false;startX=a;startY=b;baseX=x;baseZ=z;return true;
    }
    boolean drag(int a,int b){
        if(!held)return false;
        if(moved||Math.abs(a-startX)+Math.abs(b-startY)>2){
            moved=dirty=true;
            x=baseX-(int)Math.round((a-startX)/ZOOM[zoom]);z=baseZ-(int)Math.round((b-startY)/ZOOM[zoom]);
        }
        return true;
    }
    boolean end(int a,int b){
        if(!held)return false;
        held=false;
        if(inside(a,b)&&!moved)ui.pin(worldX(a),worldZ(b));
        return true;
    }
    void zoom(int delta){
        int a=inside(ui.mx,ui.my)?ui.mx:MID_X,b=inside(ui.mx,ui.my)?ui.my:MID_Z;
        int wx=worldX(a),wz=worldZ(b);zoom=Math.max(0,Math.min(ZOOM.length-1,zoom+delta));
        x+=wx-worldX(a);z+=wz-worldZ(b);dirty=true;
    }
    private final int[] heights=new int[72*49];
    private static final int MISSING=Integer.MIN_VALUE;
    /** WORLD_SURFACE travels in the chunk packet. Generation-only and
     * server pathfinding heightmaps are not a reliable client data source. */
    private static int surface(int x,int z){
        var mc=Minecraft.getInstance();var world=mc.level;
        if(world==null||!GateSurvey.loaded(world,new BlockPos(x,0,z)))return MISSING;
        int y=world.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-1;
        // A custom generator may have sent a partial or empty heightmap.
        // Only examine the loaded column around the viewer in this case.
        if(y<world.getMinBuildHeight()||world.isEmptyBlock(new BlockPos(x,y,z))){
            int around=mc.player.getBlockY();
            y=Math.min(world.getMaxBuildHeight()-1,around+36);
            int bottom=Math.max(world.getMinBuildHeight(),around-36);
            while(y>=bottom&&world.isEmptyBlock(new BlockPos(x,y,z)))y--;
            if(y<bottom)return MISSING;
        }
        return y;
    }
    static int footing(int x,int z){
        int y=surface(x,z);if(y==MISSING)return y;
        var world=Minecraft.getInstance().level;
        var s=world.getBlockState(new BlockPos(x,y,z));
        return s.is(Blocks.GRASS)||s.is(Blocks.SNOW)||s.is(Blocks.FERN)?y:y+1;
    }
    private static int shade(int rgb,int light){
        int r=Math.min(255,(rgb>>16&255)*light/100);
        int g=Math.min(255,(rgb>>8&255)*light/100);
        int b=Math.min(255,(rgb&255)*light/100);
        return 0xff000000|r<<16|g<<8|b;
    }
    private static int tile(int x,int y,int z,int north,int west){
        if(y==MISSING)return ((x>>4)+(z>>4)&1)==0?0xff254248:0xff29494d;
        var world=Minecraft.getInstance().level;
        int color=0;
        for(int depth=0;depth<5&&color==0;depth++){
            var p=new BlockPos(x,y-depth,z);var s=world.getBlockState(p);
            if(s.isAir())continue;
            color=s.getMapColor(world,p).col;
            if(!s.getFluidState().isEmpty())color=0x4b91ac;
            else if(s.is(Blocks.FARMLAND)||s.is(BlockTags.CROPS))color=0xd9ab4f;
            else if(s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.MOSS_BLOCK)||s.is(Blocks.GRASS))color=0x779c5c;
            else if(s.is(BlockTags.LEAVES))color=0x386447;
            else if(s.is(Blocks.DIRT_PATH)||s.is(Blocks.GRAVEL))color=0xc5ac7c;
            else if(s.is(Blocks.STONE_BRICKS)||s.is(Blocks.SMOOTH_STONE)||s.is(Blocks.ANDESITE))color=0xafaa9b;
            else if(s.is(Blocks.COBBLESTONE)||s.is(Blocks.COBBLESTONE_SLAB))color=0x8c8b82;
            else if(s.hasBlockEntity()||s.is(BlockTags.BEDS))color=0xb76d48;
            else if(s.is(BlockTags.LOGS))color=0x795333;
            else if(s.is(BlockTags.PLANKS))color=0xb48551;
        }
        int delta=(north==MISSING?0:7*(y-north))+(west==MISSING?0:5*(y-west));
        int light=100+Math.max(-32,Math.min(26,delta))+Math.floorMod(x*13+z*7,5)-2;
        return shade(color==0?0x857b64:color,light);
    }
    private void terrain(GuiGraphics g){
        long now=Minecraft.getInstance().level.getGameTime();
        if(dirty||now-painted>=30){
            painted=now;dirty=false;
            for(int b=0;b<49;b++)for(int a=0;a<72;a++){
                int wx=worldX(X+2+a*4),wz=worldZ(Y+2+b*4),i=b*72+a;
                int y=heights[i]=surface(wx,wz);
                terrain[i]=tile(wx,y,wz,b==0?y:heights[i-72],a==0?y:heights[i-1]);
            }
        }
        for(int b=0;b<49;b++)for(int a=0;a<72;){
            int k=a+1,c=terrain[b*72+a];
            while(k<72&&terrain[b*72+k]==c)k++;
            ui.rect(g,X+a*4,Y+b*4,Math.min(4*(k-a),W-4*a),Math.min(4,H-4*b),c);a=k;
        }
    }
    private record Label(int x,int y,int color,String text){}
    private record Box(int x,int y,int w,int h){
        boolean contains(int a,int b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
        boolean overlaps(Box b){return x<=b.x+b.w&&x+w>=b.x&&y<=b.y+b.h&&y+h>=b.y;}
        boolean inside(){return x>X+1&&y>Y+1&&x+w<X+W-1&&y+h<Y+H-1;}
    }
    private final java.util.List<Label> labels=new java.util.ArrayList<>();
    private final java.util.List<Box> occupied=new java.util.ArrayList<>();
    private void mark(GuiGraphics g,int wx,int wz,int color,String name){
        int a=screenX(wx),b=screenZ(wz);if(!inside(a,b))return;
        ui.rect(g,a-3,b-3,7,7,DEEP);ui.rect(g,a-2,b-2,5,5,color);
        ui.rect(g,a-1,b-1,3,3,DEEP);
        occupied.add(new Box(a-4,b-4,9,9));labels.add(new Label(a,b,color,name));
    }
    private void label(GuiGraphics g,Label p){
        int w=Math.min(93,ui.labelWidth(p.text)+8),h=14;
        int[] left={p.x+6,p.x-w-6,p.x+6,p.x-w-6,p.x-w/2,p.x-w/2,p.x+7,p.x-w-7,
            p.x+17,p.x-w-17,p.x+32,p.x-w-32,p.x-w/2,p.x-w/2};
        int[] top={p.y-7,p.y-7,p.y+6,p.y+6,p.y-21,p.y+7,p.y-19,p.y-19,
            p.y-7,p.y-7,p.y-7,p.y-7,p.y+18,p.y-32};
        candidate:for(int i=0;i<left.length;i++){
            var box=new Box(left[i],top[i],w,h);
            if(!box.inside())continue;
            for(var used:occupied)if(box.overlaps(used))continue candidate;
            occupied.add(box);
            ui.rect(g,box.x,box.y,w,h,0xe710282c);
            ui.rect(g,box.x,box.y,1,h,p.color);
            ui.line(g,p.text,box.x+4,box.y+3,w-7,p.color);
            return;
        }
    }
    private void footprint(GuiGraphics g,int x0,int z0,int x1,int z1,int color){
        double unit=ZOOM[zoom];
        int a=(int)Math.floor(screenX(x0)-unit/2),b=(int)Math.floor(screenZ(z0)-unit/2);
        int endX=(int)Math.ceil(screenX(x1)+unit/2),endZ=(int)Math.ceil(screenZ(z1)+unit/2);
        if(endX<X||endZ<Y||a>=X+W||b>=Y+H)return;
        int left=Math.max(X,a),top=Math.max(Y,b),w=Math.min(endX,X+W)-left,h=Math.min(endZ,Y+H)-top;
        ui.rect(g,left,top,w,h,0x3c000000|color&0xffffff);
        ui.frame(g,left,top,w,h,DEEP);
        if(w>2&&h>2)ui.frame(g,left+1,top+1,w-2,h-2,color);
        if(w<100&&h<100)occupied.add(new Box(left,top,w,h));
    }
    private void boundary(GuiGraphics g,int x0,int z0,int x1,int z1,int color){
        int a=screenX(x0),b=screenZ(z0),c=screenX(x1),d=screenZ(z1);
        if(c<X||d<Y||a>=X+W||b>=Y+H)return;
        int left=Math.max(a,X),right=Math.min(c,X+W-1),top=Math.max(b,Y),bottom=Math.min(d,Y+H-1);
        if(a==left)ui.rect(g,left,top,1,bottom-top+1,color);
        if(c==right)ui.rect(g,right,top,1,bottom-top+1,color);
        if(b==top)ui.rect(g,left,top,right-left+1,1,color);
        if(d==bottom)ui.rect(g,left,bottom,right-left+1,1,color);
    }
    void paint(GuiGraphics g,Draft draft,BuildingWire.Page page){
        terrain(g);labels.clear();occupied.clear();
        borders.draw(g,x,z,ZOOM[zoom]);
        var gazette=Gazette.client;
        if(gazette!=null)for(var s:gazette.chart())if(s.house()==0||AtlasRoutes.owner(s.key())==0||gazette.known(s)){
            int rad=s.envelope();
            boundary(g,s.x()-rad,s.z()-rad,s.x()+rad,s.z()+rad,AtlasRoutes.owner(s.key())==0?0xffebba65:0xffcf8d77);
            mark(g,s.x(),s.z(),PALE,AtlasNames.place(s));
        }
        if(Chronicle.current!=null)for(var t:Chronicle.current.towns)if(t.occupier==0&&!t.fallen())
            mark(g,t.x,t.z,GOLD,t.name);
        var player=Minecraft.getInstance().player;
        mark(g,player.getBlockX(),player.getBlockZ(),0xffb2ffcb,word("works.you"));
        int x=draft.x(),z=draft.z();
        boolean ok=page==null||page.result()==Reason.OK;
        int outline=ok?0xffffdd7e:0xffff9078;
        if(ui.district()){
            if(page!=null&&(page.policy()&3)!=2){
                int a=page.center().getX(),b=page.center().getZ();
                boundary(g,a-16,b-16,a+16,b+16,0xff7fe5ab);
            }
            footprint(g,x-16,z-16,x+16,z+16,outline);
        }else if(!draft.kind().town()){
            var plan=ui.blueprint();
            footprint(g,plan.min.getX(),plan.min.getZ(),plan.max.getX(),plan.max.getZ(),outline);
            mark(g,plan.entry.getX(),plan.entry.getZ(),PALE,word("works.entry"));
        }else footprint(g,x-32,z-32,x+31,z+31,outline);
        if(page!=null&&!page.depot().equals(BlockPos.ZERO))mark(g,page.depot().getX(),page.depot().getZ(),GOLD,word("works.store"));
        int a=screenX(x),b=screenZ(z);
        if(inside(a,b)){
            ui.rect(g,Math.max(X,a-5),b,Math.min(a+5,X+W)-Math.max(X,a-5),1,outline);
            ui.rect(g,a,Math.max(Y,b-5),1,Math.min(b+5,Y+H)-Math.max(Y,b-5),outline);
        }
        // Reserve symbols and the ruler before fitting text. In a crowd,
        // important marks remain visible even when secondary labels must go.
        if(!ok){
            int px=screenX(page.problem().getX()),pz=screenZ(page.problem().getZ());
            if(inside(px,pz)){
                occupied.add(new Box(px-6,pz-7,12,15));
                ui.rect(g,px-4,pz-6,9,13,0xff70281d);
                ui.frame(g,px-4,pz-6,9,13,0xffffd09a);
                ui.rect(g,px,pz-3,1,5,PALE);ui.rect(g,px,pz+3,1,1,PALE);
            }
        }
        String north=word("works.north",Math.round(32/ZOOM[zoom]));
        int ruler=ui.labelWidth(north)+12;
        occupied.add(new Box(X+4,Y+4,ruler+40,16));
        ui.rect(g,X+4,Y+4,ruler+40,16,0xe710282c);
        ui.line(g,north,X+9,Y+8,ruler,PALE);
        ui.rect(g,X+ruler+2,Y+12,32,1,GOLD);
        for(int i=0;i<=4;i++)ui.rect(g,X+ruler+2+i*8,Y+10,1,i%2==0?5:3,GOLD);
        legend=null;
        if(BorderLayer.available()){
            // Avoid stealing a click from an existing pin or an obstruction.
            for(int sy=Y+4;sy<=Y+44;sy+=20){
                var test=new Box(X+W-129,sy,125,16);
                if(occupied.stream().anyMatch(test::overlaps))continue;
                legend=test;occupied.add(test);
                ui.button(g,test.x,test.y,test.w,test.h,borders.legend(),borders.active(),borders::toggle);
                if(test.contains(ui.mx,ui.my))ui.hint(borders.help()+"\n"+BorderLayer.label("plot"));
                break;
            }
        }
        boolean cursor=inside(ui.mx,ui.my)&&(legend==null||!legend.contains(ui.mx,ui.my));
        if(cursor||borders.active()){
            int wx=cursor?worldX(ui.mx):x,wz=cursor?worldZ(ui.my):z;
            String here="X "+wx+"   Z "+wz;
            if(borders.active())here+="   ·   "+borders.at(wx,wz);
            int width=Math.min(W-8,ui.labelWidth(here)+11);
            occupied.add(new Box(X+4,Y+H-20,width,16));
            ui.rect(g,X+4,Y+H-20,width,16,0xe710282c);
            ui.line(g,here,X+9,Y+H-16,width-10,GOLD);
        }
        for(int i=labels.size()-1;i>=0;i--)label(g,labels.get(i));
        ui.frame(g,X,Y,W,H,BRASS);
    }
}
