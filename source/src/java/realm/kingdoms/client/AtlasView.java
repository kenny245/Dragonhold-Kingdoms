package realm.kingdoms.client;

import realm.kingdoms.Gazette;
import realm.kingdoms.Site;
import realm.kingdoms.StreetGuide;

/** North-up projection. Offsets stay in doubles until the final point.
 * The historic Northwind image is registered to the old world origin. */
final class AtlasView {
    static final int LEFT=12,TOP=12,SIDE=250,CENTER=137,END=262;
    final double originX,originZ,span;
    private final int limit;
    private double x,z;
    private int zoom;
    AtlasView(double x,double z,double span,int limit){
        this.originX=this.x=x;this.originZ=this.z=z;this.span=span;this.limit=limit;
    }
    static AtlasView continental(Gazette issue){
        if(issue.north())return new AtlasView(0,0,5120,5);
        var seat=issue.find(0);
        double x=seat==null?0:seat.x(),z=seat==null?0:seat.z(),r=issue.wide()?7000:2200;
        for(var s:issue.chart())r=Math.max(r,Math.max(Math.abs(s.x()-x),Math.abs(s.z()-z))+s.envelope());
        return new AtlasView(x,z,r*2.38,issue.wide()?6:5);
    }
    static AtlasView district(Site s){
        return new AtlasView(s.x(),s.z(),2*StreetGuide.radius(s)+1,s.districts()&&s.type()==0?4:2);
    }
    double scale(){return SIDE*(1<<zoom)/span;}
    int level(){return zoom;}
    boolean canZoom(int n){return zoom+n>=0&&zoom+n<=limit;}
    int px(double worldX){return CENTER+(int)Math.round((worldX-x)*scale());}
    int py(double worldZ){return CENTER+(int)Math.round((worldZ-z)*scale());}
    double x(int pixel){return x+(pixel-CENTER)/scale();}
    double z(int pixel){return z+(pixel-CENTER)/scale();}
    static boolean inside(int px,int py){return px>=LEFT&&px<END&&py>=TOP&&py<END;}
    void reset(){zoom=0;x=originX;z=originZ;}
    private double bounded(double v,double center){
        double max=(span-SIDE/scale())*.5;
        return center+Math.max(-max,Math.min(max,v-center));
    }
    void center(double nx,double nz){x=bounded(nx,originX);z=bounded(nz,originZ);}
    void pan(double dx,double dy){center(x-dx/scale(),z-dy/scale());}
    void zoomAt(int delta,int anchorX,int anchorY){
        if(!canZoom(delta))return;
        double a=x(anchorX),b=z(anchorY);
        zoom+=delta;
        center(x+a-x(anchorX),z+b-z(anchorY));
    }
    int ruler(){
        double max=47/scale();
        int base=1;
        while(base*10<=max)base*=10;
        return base*(max>=5*base?5:max>=2*base?2:1);
    }
}
