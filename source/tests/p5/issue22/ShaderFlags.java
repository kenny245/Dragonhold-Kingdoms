import java.nio.file.*;
import java.util.*;
import java.io.*;
import net.irisshaders.iris.helpers.StringPair;
import net.irisshaders.iris.shaderpack.preprocessor.PropertiesPreprocessor;

/** The actual preprocessing implementation shipped in the benchmark's Oculus JAR. */
public final class ShaderFlags {
    static Properties read(String src,List<StringPair> macros)throws Exception{
        var props=new Properties();
        props.load(new StringReader(PropertiesPreprocessor.preprocessSource(src,macros)));
        return props;
    }
    public static void main(String[] args)throws Exception{
        String old=Files.readString(Path.of(args[0])),patched=Files.readString(Path.of(args[1]));
        var keys=new LinkedHashMap<String,String>();
        for(String row:Files.readAllLines(Path.of(args[2]))){var p=row.split(" ");keys.put(p[0],p[1]);}
        var flags=new ArrayList<>(new TreeSet<>(keys.values()));var hits=new HashSet<String>();
        if(flags.size()!=8||keys.size()!=64)throw new AssertionError("Stage count "+keys.size());
        int checked=0;
        for(int mask=0;mask<1<<flags.size();mask++){
            var defines=new ArrayList<StringPair>();
            defines.add(new StringPair("MC_VERSION","12001"));defines.add(new StringPair("IS_IRIS","1"));
            for(int i=0;i<flags.size();i++)if((mask&1<<i)!=0)defines.add(new StringPair(flags.get(i),"1"));
            var source=read(old,defines);var dest=read(patched,defines);
            if(!source.keySet().equals(dest.keySet()))throw new AssertionError("Property set changed "+mask);
            for(String key:source.stringPropertyNames()){
                String before=source.getProperty(key).trim(),after=dest.getProperty(key).trim();
                String flag=keys.get(key);
                if(flag==null){
                    if(!before.equals(after))throw new AssertionError("Unrelated setting changed: "+key);
                    continue;
                }
                boolean on=(mask&1<<flags.indexOf(flag))!=0;
                if(!before.equals(on?"1":flag)&&!before.equals("false")&&!before.equals("true"))
                    throw new AssertionError("Unexpected baseline "+key+": "+before);
                String expected=before.equals("1")||before.equals(flag)?String.valueOf(on):before;
                if(!after.equals(expected))throw new AssertionError(key+" expected "+expected+" got "+after);
                if(!before.equals(after))hits.add(key);
                checked++;
            }
        }
        if(hits.size()!=keys.size())throw new AssertionError("Unexercised stage");
        System.out.println("Oculus 1.8.0 PASS: 256 complete configuration runs, "+hits.size()+" toggled stages, "+checked+" stage checks.");
    }
}
