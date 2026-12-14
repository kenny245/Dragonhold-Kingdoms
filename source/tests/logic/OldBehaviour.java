package realm.kingdoms;
import com.google.gson.Gson;
import java.io.*;
import java.util.*;
import java.nio.file.*;

/** Black-box replay against the released, unmodified simulation classes. */
public class OldBehaviour {
    static Gson json=new Gson();
    static Survey survey()throws Exception{
        var ports=new ArrayList<Survey.Hub>();
        try(var r=Crown.resource("northwind.tsv")){
            for(String line;(line=r.readLine())!=null;){
                if(line.startsWith("#")||line.isBlank())continue;
                var a=Arrays.stream(line.split("\\s+")).mapToInt(Integer::parseInt).toArray();
                int h=a[0],k=a[1];ports.add(new Survey.Hub(h,a[2],a[4],h==0?303:h>7?45:k==0?60:k==1?39:30,k));
            }
        }
        return new Survey(Crown.NORTHWIND,Survey.northwind(),ports);
    }
    static Expanse copy(Expanse old){return json.fromJson(json.toJson(old),Expanse.class);}
    static Expanse create(Survey geo, int mode){
        var m=new Expanse();
        if(mode!=0)m.permit(true);
        if(mode==1)m.send(geo,m.realms[0],k->false);
        return m;
    }
    static String outcome(Survey g,Expanse original,int ix,int gone,int foes){
        var m=copy(original);var b=m.wars.get(ix);
        b.gone=gone;b.foes=foes;int was=m.realms[b.defender].loss;
        m.advance(g,id->false,true);
        var t=m.town(b.destination);var d=m.realms[b.defender];
        return String.format("%s morale %d pop %d lost %d food %d",t.fallen()?"RUIN":t.occupier==b.defender?"HELD":"TAKEN",t.order,t.residents,d.loss-was,d.grain);
    }
    public static void main(String[] argv)throws Exception{
        var g=survey();
        for(int mode=0;mode<3;mode++){
            var m=create(g,mode);
            int bad=0;
            for(int turn=1;turn<=500;turn++){
                for(int i=0;i<m.wars.size();i++){
                    var b=m.wars.get(i);if(b.finish!=turn)continue;
                    if(mode==1&&(turn==154||turn==500)&&argv.length>1){
                        Path dir=Path.of(argv[1]);Files.createDirectories(dir);
                        Files.writeString(dir.resolve("before-"+turn+".json"),json.toJson(m));
                    }
                    String s=outcome(g,m,i,2,0),d=outcome(g,m,i,3,0);
                    if(s.startsWith("HELD")&&d.startsWith("RUIN"))bad++;
                    if(turn==154||turn==500||s.startsWith("HELD")&&d.startsWith("RUIN")){
                        System.out.println("mode "+mode+" #"+turn+" "+m.town(b.destination).name+" "+s+" -> "+d);
                        if(argv.length>0&&argv[0].equals("cases")&&s.startsWith("HELD")&&d.startsWith("RUIN")){
                            var t=m.town(b.destination);
                            System.out.println("case: "+b.id+" "+b.attacker+" "+b.defender+" "+b.force+" "+b.local+" "+t.stage+" "+t.residents+" "+t.order+" "+m.realms[b.defender].men);
                        }
                    }
                }
                m.advance(g,i->false,true);
            }
            System.out.println("mode "+mode+" negative changes "+bad);
        }
        for(boolean freeze:new boolean[]{false,true}){
            var m=create(g,1);
            while(m.turn<1000){
                m.advance(g,i->false,true);
                if(freeze&&m.town(1).stage==1){m.town(1).frozen=true;m.town(1).surveyed=true;}
                if(m.turn==100||m.turn==1000)System.out.println("frozen "+freeze+" turn "+m.turn+" launches "+m.realms[0].launches);
            }
        }
        var s=create(g,1);while(s.wars.isEmpty())s.advance(g,i->false,true);
        var b=s.wars.get(0);b.gone=2;
        int losses=s.realms[b.attacker].loss;
        s.advance(g,i->false,false);
        System.out.println("peace: active="+s.wars.size()+" booked="+(s.realms[b.attacker].loss-losses));
        var p=create(g,1);while(p.turn<200&&!p.journeys.stream().anyMatch(j->j.house==0&&j.back(p.turn)&&j.finish>p.turn+1))p.advance(g,i->false,true);
        var r=p.realms[0];int prev=r.forage;
        p.permit(false);p.advance(g,i->false,true);
        System.out.println("pause: crews="+p.journeys.stream().filter(j->j.house==0).count()+" production="+(r.forage-prev));
    }
}
