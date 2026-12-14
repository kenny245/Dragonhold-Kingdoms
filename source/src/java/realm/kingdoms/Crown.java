package realm.kingdoms;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import com.google.gson.Gson;

/** This ordered, symmetric roster is also the protocol table. Index 0 is the player's realm. */
public record Crown(String name,String badge,String regiment,String dye,
                    String main,String shade,String edge,String motto,String lore,int[] enemies,String[] places) {
    public static final Crown[] ALL;
    private static final boolean[][] HOSTILE;
    public static final int HOME=0,CHAPEL=8,MARKET=9,WOLVES=10;
    public static final long NORTHWIND=-5377699103830758403L;
    static {
        try(var r=resource("crowns.json")){
            Gson gson=new Gson();
            var rows=gson.fromJson(r,com.google.gson.JsonObject[].class);
            ALL=new Crown[rows.length];
            for(int i=0;i<rows.length;i++){
                var row=rows[i];
                ALL[i]=new Crown(row.get("name").getAsString(),row.get("badge").getAsString(),
                    row.get("regiment").getAsString(),row.get("dye").getAsString(),row.get("main").getAsString(),
                    row.get("shade").getAsString(),row.get("edge").getAsString(),row.get("motto").getAsString(),
                    row.get("lore").getAsString(),gson.fromJson(row.get("enemies"),int[].class),gson.fromJson(row.get("places"),String[].class));
            }
        }catch(IOException x){throw new UncheckedIOException(x);}
        if(ALL.length!=11)throw new IllegalArgumentException("Invalid roster");
        HOSTILE=new boolean[ALL.length][ALL.length];
        for(int i=0;i<ALL.length;i++)for(int e:ALL[i].enemies)HOSTILE[i][e]=true;
        for(int i=0;i<ALL.length;i++)for(int j=0;j<ALL.length;j++)
            if(HOSTILE[i][j]!=HOSTILE[j][i]||i==j&&HOSTILE[i][j])throw new IllegalArgumentException("Invalid treaty");
    }
    public int rgb(){return Integer.parseInt(main,16);}
    public int contrast(){return Integer.parseInt(edge,16);}
    public static int safe(int i){return i>=0&&i<ALL.length?i:0;}
    public static Crown of(int i){return ALL[safe(i)];}
    public static boolean foes(int a,int b){return HOSTILE[safe(a)][safe(b)];}
    static BufferedReader resource(String name){
        return new BufferedReader(new InputStreamReader(Objects.requireNonNull(Crown.class.getResourceAsStream(name),name),StandardCharsets.UTF_8));
    }
}
