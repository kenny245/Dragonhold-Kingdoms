import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.util.*;
import java.util.zip.*;
import java.io.*;

/** Validate names after the Mojang-to-SRG remap using bytecode only. No game class is initialized. */
public final class VerifyLinks {
    static final List<ZipFile> jars=new ArrayList<>();
    static final Map<String,ClassNode> cache=new HashMap<>();
    static final Set<String> problems=new TreeSet<>();
    static int checked,classes,client;
    static ClassNode type(String name)throws IOException{
        if(name==null||name.startsWith("["))return null;
        if(cache.containsKey(name))return cache.get(name);
        for(var z:jars){
            var e=z.getEntry(name+".class");
            if(e==null)continue;
            var n=new ClassNode();
            try(var s=z.getInputStream(e)){new ClassReader(s).accept(n,ClassReader.SKIP_DEBUG|ClassReader.SKIP_FRAMES|(name.startsWith("realm/kingdoms/")?0:ClassReader.SKIP_CODE));}
            cache.put(name,n);return n;
        }
        if(name.startsWith("java/")){
            try(var s=ClassLoader.getSystemResourceAsStream(name+".class")){
                if(s!=null){var n=new ClassNode();new ClassReader(s).accept(n,ClassReader.SKIP_CODE|ClassReader.SKIP_FRAMES|ClassReader.SKIP_DEBUG);cache.put(name,n);return n;}
            }
        }
        cache.put(name,null);return null;
    }
    static boolean found(String owner,String name,String desc,boolean method,Set<String> used)throws IOException{
        if(owner==null||!used.add(owner))return false;
        var n=type(owner);if(n==null)return false;
        if(method&&n.methods.stream().anyMatch(m->m.name.equals(name)&&m.desc.equals(desc)))return true;
        if(!method&&n.fields.stream().anyMatch(m->m.name.equals(name)&&m.desc.equals(desc)))return true;
        if(name.equals("<init>"))return false;
        if(found(n.superName,name,desc,method,used))return true;
        for(String i:n.interfaces)if(found(i,name,desc,method,used))return true;
        return false;
    }
    static void check(ClassNode caller,String owner,String member,String desc,boolean method)throws IOException{
        if(!(owner.startsWith("net/minecraft")||owner.startsWith("realm/kingdoms")||owner.startsWith("com/mojang/")))return;
        if(!caller.name.contains("/client/")&&owner.startsWith("net/minecraft/client/"))
            problems.add("server side links to client "+caller.name+" > "+owner);
        if(!found(owner,member,desc,method,new HashSet<>()))
            problems.add(caller.name+" > "+owner+"."+member+" "+desc);
        checked++;
        if(caller.name.contains("/client/"))client++;
    }
    public static void main(String[] args)throws Exception{
        for(String f:args)jars.add(new ZipFile(f));
        for(var e:Collections.list(jars.get(0).entries())){
            if(!e.getName().endsWith(".class"))continue;
            var n=type(e.getName().substring(0,e.getName().length()-6));classes++;
            if(n.version!=61)throw new IllegalStateException("expected Java 17");
            for(var m:n.methods)for(var insn:m.instructions){
                if(insn instanceof MethodInsnNode c)check(n,c.owner,c.name,c.desc,true);
                if(insn instanceof FieldInsnNode c)check(n,c.owner,c.name,c.desc,false);
                if(insn instanceof InvokeDynamicInsnNode d)
                    for(var arg:d.bsmArgs)if(arg instanceof Handle h)check(n,h.getOwner(),h.getName(),h.getDesc(),h.getTag()>4);
            }
        }
        problems.forEach(System.out::println);
        System.out.println("Classes="+classes+" linked="+checked+" client="+client+" broken="+problems.size());
        for(var z:jars)z.close();
        if(!problems.isEmpty())throw new AssertionError("Unresolved members");
    }
}