package realm.kingdoms;
import com.google.gson.Gson;
import java.util.*;

/** Deterministic starting positions shared by the current simulation checks. */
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
}
