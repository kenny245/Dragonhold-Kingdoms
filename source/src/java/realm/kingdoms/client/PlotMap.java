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
        if(!inside(a,b)||key!=0)return false;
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
    private static int tile(int x,int z){
        var world=Minecraft.getInstance().level();
        if(world==null||!world.hasChunkAt(new BlockPos(x,0,z)))return 0xff244348;
        int y=world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
        var p=new BlockPos(x,y,z);var s=world.getBlockState(p);
        if(!s.getFluidState().isEmpty())return 0xff497b91;
        if(s.is(Blocks.FARMLAND)||s.is(BlockTags.CROPS))return 0xffbe9b4b;
        if(s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.MOSS_BLOCK))return 0xff618066+(y&3)*0x030303;
        if(s.is(Blocks.SAND)||s.is(Blocks.GRAVEL)||s.is(Blocks.DIRT_PATH)||s.is(Blocks.STONE_BRICKS))return 0xffbfaa79;
        if(s.hasBlockEntity()||s.is(BlockTags.BEDS))return 0xffaf5c3e;
        if(s.is(BlockTags.LOGS))return 0xff355f49;
        return 0xff797564;
    }
    private void terrain(GuiGraphics g){
        long now=Minecraft.getInstance().level().getGameTime();
        if(dirty||now-painted>=30){
            painted=now;dirty=false;
            for(int a=0;a<72;a++)for(int b=0;b<49;b++)terrain[b*72+a]=tile(worldX(X+2+a*4),worldZ(Y+2+b*4));
        }
        for(int b=0;b<49;b++)for(int a=0;a<72;){
            int k=a+1,c=terrain[b*72+a];
            while(k<72&&terrain[b*72+k]==c)k++;
            ui.rect(g,X+a*4,Y+b*4,4*(k-a),4,c);a=k;
        }
    }
    private void mark(GuiGraphics g,int wx,int wz,int color,String name){
        int a=screenX(wx),b=screenZ(wz);if(!inside(a,b))return;
        ui.rect(g,a-2,b-2,5,5,DEEP);ui.rect(g,a-1,b-1,3,3,color);
        if(a<X+W-40&&b>Y+15&&!name.isEmpty()){
            ui.rect(g,a+4,b-10,Math.min(75,X+W-a-6),12,0xdc152e30);
            ui.line(g,name,a+6,b-9,Math.min(70,X+W-a-10),color);
        }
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
        terrain(g);
        var gazette=Gazette.client;
        if(gazette!=null)for(var s:gazette.chart())if(s.house()==0||gazette.known(s)){
            int rad=s.envelope();
            boundary(g,s.x()-rad,s.z()-rad,s.x()+rad,s.z()+rad,s.house()==0?0xffebba65:0xffcf8d77);
            mark(g,s.x(),s.z(),PALE,AtlasNames.place(s));
        }
        if(Chronicle.current!=null)for(var t:Chronicle.current.towns)if(t.occupier==0&&!t.fallen())
            mark(g,t.x,t.z,GOLD,t.name);
        var player=Minecraft.getInstance().player;
        mark(g,player.getBlockX(),player.getBlockZ(),0xffb2ffcb,word("works.you"));
        int x=draft.x(),z=draft.z();
        boolean ok=page==null||page.result()==Reason.OK;
        int outline=ok?0xffffdd7e:0xffff9078;
        if(!draft.kind().town()){
            var plan=ui.blueprint();
            boundary(g,plan.min.getX(),plan.min.getZ(),plan.max.getX(),plan.max.getZ(),outline);
            mark(g,plan.entry.getX(),plan.entry.getZ(),PALE,word("works.entry"));
        }else boundary(g,x-32,z-32,x+31,z+31,outline);
        if(page!=null&&!page.depot().equals(BlockPos.ZERO))mark(g,page.depot().getX(),page.depot().getZ(),GOLD,word("works.store"));
        int a=screenX(x),b=screenZ(z);
        if(inside(a,b)){
            ui.rect(g,Math.max(X,a-5),b,Math.min(a+5,X+W)-Math.max(X,a-5),1,outline);
            ui.rect(g,a,Math.max(Y,b-5),1,Math.min(b+5,Y+H)-Math.max(Y,b-5),outline);
        }
        if(!ok)mark(g,page.problem().getX(),page.problem().getZ(),0xffffa087,"!");
        ui.frame(g,X,Y,W,H,BRASS);
        ui.rect(g,X+5,Y+5,142,15,0xdd132d31);
        ui.line(g,word("works.north",Math.round(32/ZOOM[zoom])),X+9,Y+9,134,PALE);
        if(inside(ui.mx,ui.my)){
            ui.rect(g,X+5,Y+H-20,140,15,0xdd132d31);
            ui.line(g,"X "+worldX(ui.mx)+"   Z "+worldZ(ui.my),X+9,Y+H-16,132,GOLD);
        }
    }
}
