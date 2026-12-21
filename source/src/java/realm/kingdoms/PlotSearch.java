package realm.kingdoms;

/** Candidate centres in near-to-far rings. Strictly bounded and read only. */
final class PlotSearch {
    interface Probe { boolean fits(int x,int y,int z,int facing); }
    private static final int[][] DIR={{0,0},{1,0},{-1,0},{0,1},{0,-1},{1,1},{-1,1},{1,-1},{-1,-1}};
    record Choice(int x,int y,int z,int facing){}
    static Choice find(int x,int y,int z,int facing,Probe probe){
        int budget=132;
        for(int radius:new int[]{0,3,6,10,15})for(int level:new int[]{0,1,-1})for(var dir:DIR){
            if((radius==0)!=(dir[0]==0&&dir[1]==0))continue;
            int a=x+radius*dir[0],b=z+radius*dir[1];
            for(int turn=0;turn<(level==0?2:1);turn++){
                if(budget--<=0)return null;
                int r=(facing+turn)&3;
                if(probe.fits(a,y+level,b,r))return new Choice(a,y+level,b,r);
            }
        }
        return null;
    }
}
