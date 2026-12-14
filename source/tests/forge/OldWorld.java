package realm.kingdoms;
import java.util.*;
final class OldWorld {
    static Survey geo()throws Exception{
        var list=new ArrayList<Survey.Hub>();
        try(var r=Crown.resource("northwind.tsv")){
            for(String s;(s=r.readLine())!=null;){
                if(s.isBlank()||s.startsWith("#"))continue;
                int[] a=Arrays.stream(s.split("\\s+")).mapToInt(Integer::parseInt).toArray();
                int h=a[0],t=a[1];
                list.add(new Survey.Hub(h,a[2],a[4],h==0?303:h>7?45:t==0?60:t==1?39:30,t));
            }
        }
        return new Survey(Crown.NORTHWIND,Survey.northwind(),list);
    }
}
