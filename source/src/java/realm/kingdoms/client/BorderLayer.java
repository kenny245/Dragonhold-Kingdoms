package realm.kingdoms.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import realm.kingdoms.Chronicle;
import realm.kingdoms.Crown;
import realm.kingdoms.Dominion;
import realm.kingdoms.Expanse;
import realm.kingdoms.Gazette;
import realm.kingdoms.Site;

/** Project only the public survey and report. Ownership tests never sample client chunks. */
final class BorderLayer {
    private static final int[] FLAG=new int[8];
    static {for(int i=0;i<FLAG.length;i++)FLAG[i]=Crown.of(i).rgb();}
    private record Stripe(int x,int y,int end,int color){}
    private final int left,top,width,height;
    private final double sampleBias;
    // A one-pixel fringe distinguishes actual border lines from the edge of a panned viewport.
    private final byte[] cover;
    private final ArrayList<Stripe> stripes=new ArrayList<>();
    private List<Dominion.Area> areas=List.of();
    private List<Site> sites=List.of();
    private Expanse report;
    private double centerX,centerZ,scale;
    private boolean visible=true;
    private int lastX,lastZ,owner=-1,claim=-1;
    private boolean picked;

    BorderLayer(int left,int top,int width,int height,boolean floorCoordinates){
        this.left=left;this.top=top;this.width=width;this.height=height;
        // The atlas floors its world cursor. Both plot and frontier maps round to the nearest block.
        sampleBias=floorCoordinates?0:.5;
        cover=new byte[(width+2)*(height+2)];
    }
    static boolean available(){
        var m=Chronicle.current;
        return m!=null&&m.continent&&Gazette.client!=null&&!Gazette.client.chart().isEmpty();
    }
    boolean active(){return visible&&available();}
    void toggle(){visible=!visible;}
    void toggleKey(){toggle();Compass.turn();}
    static String label(String key,Object... args){return PaperScreen.word("border."+key,args);}
    String legend(){return label(visible?"legend":"show");}
    String help(){return label("help",Dominion.RADIUS,Dominion.CORE*2,Dominion.OUTPOST*2);}
    String at(int x,int z){
        if(!picked||x!=lastX||z!=lastZ){
            lastX=x;lastZ=z;picked=true;
            owner=Dominion.ownerAt(areas,x,z);
            claim=-1;
            for(var s:sites)if(capital(s)&&Dominion.within(s.x(),s.z(),x,z)){
                claim=s.house();break;
            }
        }
        if(owner>=0&&claim>=0&&report.original(claim)!=owner)
            return label("joint",AtlasNames.realm(claim),AtlasNames.nation(owner));
        if(owner>=0)return label("controlled",AtlasNames.nation(owner));
        return claim>=0?label("claimed",AtlasNames.realm(claim)):label("outside");
    }
    static String holder(int key){
        return label("holder",AtlasNames.nation(AtlasRoutes.owner(key)));
    }
    private static boolean capital(Site s){return s.type()==Site.CAPITAL&&s.house()<8;}

    /** The snapshot is immutable on the client. Pan and zoom only rebuild when their transform changes. */
    @SuppressWarnings("deprecation")
    void draw(GuiGraphics g,double x,double z,double pixelsPerBlock){
        if(!active())return;
        var m=Chronicle.current;
        var chart=Gazette.client.chart();
        boolean refresh=false;
        if(report!=m||sites!=chart){
            var updated=Dominion.areas(m,chart);
            refresh=report==null||report.original(0)!=m.original(0)||!sites.equals(chart)||!areas.equals(updated);
            report=m;sites=chart;areas=updated;
            if(refresh)picked=false;
        }
        if(refresh||x!=centerX||z!=centerZ||scale!=pixelsPerBlock){
            centerX=x;centerZ=z;scale=pixelsPerBlock;
            project();
        }
        if(!stripes.isEmpty())g.drawManaged(()->{
            for(var r:stripes)g.fill(left+r.x,top+r.y,left+r.end,top+r.y+1,r.color);
        });
    }

    private void project(){
        stripes.clear();
        Arrays.fill(cover,(byte)0);
        int stride=width+2;
        // Rasterise the union in server precedence order, once. Overlaps do not darken the map
        // or introduce a false internal frontier. Pixel bounds correspond to [min, max).
        for(var a:areas){
            double x=width/2+(a.x()-centerX-sampleBias)*scale,z=height/2+(a.z()-centerZ-sampleBias)*scale;
            double r=a.half()*scale;
            int l=Math.max(-1,(int)Math.ceil(x-r)),h=Math.min(width+1,(int)Math.ceil(x+r));
            int u=Math.max(-1,(int)Math.ceil(z-r)),v=Math.min(height+1,(int)Math.ceil(z+r));
            if(l>=h||u>=v)continue;
            byte banner=(byte)(1+report.original(a.owner()));
            for(int row=u;row<v;row++){
                int start=(row+1)*stride+1;
                Arrays.fill(cover,start+l,start+h,banner);
            }
        }
        for(int y=0;y<height;y++){
            int start=(y+1)*stride+1;
            for(int x=0;x<width;){
                int i=start+x;
                if(cover[i]==0){x++;continue;}
                int flag=cover[i]-1;
                boolean edge=edge(i,stride);
                int end=x+1;
                while(end<width&&cover[start+end]==cover[i]&&edge(start+end,stride)==edge)end++;
                int color=(edge?0xef000000:0x48000000)|FLAG[flag];
                stripes.add(new Stripe(x,y,end,color));
                x=end;
            }
        }
        for(var s:sites)if(capital(s)){
            int cx=width/2+(int)Math.round((s.x()-centerX)*scale);
            int cy=height/2+(int)Math.round((s.z()-centerZ)*scale);
            ring(cx,cy,Dominion.RADIUS*scale,s.house());
        }
    }
    private boolean edge(int i,int stride){
        byte b=cover[i];
        return b!=cover[i-1]||b!=cover[i+1]||b!=cover[i-stride]||b!=cover[i+stride];
    }
    private void ring(int cx,int cy,double r,int flag){
        if(cx+r<0||cy+r<0||cx-r>=width||cy-r>=height)return;
        int ink=OakTheme.crestInk(flag);
        // Walk only the two visible pairs of octants. At block zoom a 2000-block arc
        // is much larger than the whole window and must not be traced off screen.
        int reach=(int)(r*.7071067812);
        for(int dx=Math.max(-reach,-cx);dx<=Math.min(reach,width-1-cx);dx++){
            if(Math.abs(dx)%6>=4)continue;
            int dy=(int)Math.round(Math.sqrt(r*r-(double)dx*dx));
            dot(cx+dx,cy-dy,ink,false);dot(cx+dx,cy+dy,ink,false);
        }
        for(int dy=Math.max(-reach,-cy);dy<=Math.min(reach,height-1-cy);dy++){
            if(Math.abs(dy)%6>=4)continue;
            int dx=(int)Math.round(Math.sqrt(r*r-(double)dy*dy));
            dot(cx-dx,cy+dy,ink,true);dot(cx+dx,cy+dy,ink,true);
        }
    }
    private void dot(int x,int y,int color,boolean vertical){
        if(x<0||x>=width||y<0||y>=height)return;
        if(vertical&&x+1<width)stripes.add(new Stripe(x+1,y,x+2,0xadfff1cc));
        if(!vertical&&y+1<height)stripes.add(new Stripe(x,y+1,x+1,0xadfff1cc));
        stripes.add(new Stripe(x,y,x+1,color));
    }
}
