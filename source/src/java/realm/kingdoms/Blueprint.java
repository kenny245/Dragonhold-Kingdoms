package realm.kingdoms;
import net.minecraft.core.registries.BuiltInRegistries;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.resources.ResourceLocation;

/** Column runs are indexed in local coordinates. Only blueprints actually visited are decoded. */
public final class Blueprint {
    public record Bed(String job,int x,int floor,int z,int bedX,int bedZ,int jobX,int jobZ) {}
    public record Post(int role,int x,int floor,int z,int toX,int toZ) {}
    static final class Column {
        final byte margin;
        final byte[] heights;
        final short[] states;
        Column(DataInputStream in)throws IOException{
            margin=in.readByte();int n=in.readUnsignedByte();
            heights=new byte[n];states=new short[n];
            for(int i=0;i<n;i++){
                heights[i]=in.readByte();
                states[i]=in.readShort();
            }
        }
    }
    final CityPlan city;
    private final int radius;
    private final Column[] columns;
    final BlockState[] palette;
    public final List<Post> posts;
    public final List<Bed> beds;
    Column column(int x,int z){
        if(Math.abs(x)>radius||Math.abs(z)>radius)return null;
        if(city!=null)return city.column(x,z);
        return columns[(z+radius)*(radius*2+1)+x+radius];
    }
    private static <T extends Comparable<T>> BlockState set(BlockState s,Property<T> p,String v){
        return s.setValue(p,p.getValue(v).orElseThrow(()->new IllegalArgumentException(p+"="+v)));
    }
    @SuppressWarnings("removal")
    static BlockState parse(String line,Rotation r){
        String[] a=line.split(" ");
        if(a[0].startsWith("dk_"))return Delight.decoration(a,r);
        if(a[0].equals("scribal_desk"))return Scriptorium.desk().defaultBlockState().rotate(r);
        var id=ResourceLocation.tryParse("minecraft:"+a[0]);
        Block b=BuiltInRegistries.BLOCK.getOptional(id).orElseThrow(()->new IllegalArgumentException(line));
        var s=b.defaultBlockState();
        for(int k=1;k<a.length;k++){
            String[] kv=a[k].split("=");
            s=set(s,Objects.requireNonNull(b.getStateDefinition().getProperty(kv[0]),line),kv[1]);
        }
        return s.rotate(r);
    }
    private Blueprint(Site p){
        city=p.districts()?CityPlan.of(p):null;
        if(city!=null){
            palette=city.palette;
            radius=p.envelope();
            beds=city.homes;posts=city.posts;
            columns=null;
            return;
        }
        String f="plans/"+p.house()+"_"+p.type()+".dk";
        try(var in=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(Blueprint.class.getResourceAsStream(f),f)))){
            if(in.readInt()!=0x44484B31)throw new IOException(f);
            radius=in.readUnsignedByte();
            if(p.radius()!=radius)throw new IOException("Survey radius mismatch");
            List<Post> army=new ArrayList<>();
            for(int i=in.readUnsignedByte();i>0;i--)army.add(new Post(in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte()));
            posts=List.copyOf(army);
            List<Bed> homes=new ArrayList<>();
            for(int i=in.readUnsignedByte();i>0;i--)homes.add(new Bed(in.readUTF(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte(),in.readByte()));
            beds=List.copyOf(homes);
            palette=new BlockState[in.readUnsignedShort()];
            for(int i=0;i<palette.length;i++)palette[i]=parse(in.readUTF(),p.rotation());
            columns=new Column[(radius*2+1)*(radius*2+1)];
            for(int i=in.readInt();i>0;i--){
                int x=in.readByte(),z=in.readByte();
                Column col=new Column(in);
                columns[(z+radius)*(radius*2+1)+x+radius]=col;
            }
            if(in.read()!=-1)throw new IOException("Extra data "+f);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    private static final Map<Integer,Blueprint> MODELS=new ConcurrentHashMap<>();
    static void clear(){MODELS.clear();}
    public static Blueprint forSite(Site p){
        int variant=p.districts()?p.variant():0;
        return MODELS.computeIfAbsent(p.key()*16+variant*4+p.turn(),k->new Blueprint(p));
    }
}
