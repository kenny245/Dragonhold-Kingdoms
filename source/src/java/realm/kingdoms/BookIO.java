package realm.kingdoms;

import com.google.gson.*;
import com.google.gson.stream.*;
import java.math.BigDecimal;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import java.util.UUID;
import java.util.function.*;
import java.util.zip.GZIPInputStream;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.*;

/** Three overworld books share the same rule: only a demonstrably absent file
 * permits a new register. A null result means that this session cannot use it. */
final class BookIO {
    private BookIO(){}

    // Holding the crown never changes the file Minecraft restores on next login.
    static boolean integratedHost(ServerPlayer p){
        var server=p.getServer();
        return server!=null&&!server.isDedicatedServer()&&server.isSingleplayerOwner(p.getGameProfile());
    }
    // Only guest UUIDs may be verified offline in a LAN world. If the
    // integrated profile is unavailable, defer rather than guess the host.
    static boolean separateFile(net.minecraft.server.MinecraftServer server,UUID id){
        if(server.isDedicatedServer())return true;
        var host=server.getSingleplayerProfile();
        return host!=null&&host.getId()!=null&&!id.equals(host.getId());
    }
    static CompoundTag savedPlayer(Path root,UUID id,boolean host)throws IOException{
        Path file=host?root.resolve("level.dat"):root.resolve("playerdata").resolve(id+".dat");
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))return null;
        CompoundTag saved=NbtIo.readCompressed(file.toFile());
        if(host)saved=saved.getCompound("Data").getCompound("Player");
        return saved.hasUUID("UUID")&&id.equals(saved.getUUID("UUID"))?saved:null;
    }

    // The ordinary Gson tree reader truncates fractional numbers, wraps large
    // integers and accepts strings as booleans. Enforce storage types before
    // deserialization can turn a bad input into a valid game decision.
    private static final TypeAdapter<Number> INTEGER=integral(true);
    private static final TypeAdapter<Number> LONG=integral(false);
    static final Gson JSON=new GsonBuilder()
        .registerTypeAdapter(int.class,INTEGER)
        .registerTypeAdapter(long.class,LONG)
        .registerTypeAdapter(Long.class,LONG)
        .registerTypeAdapter(boolean.class,new TypeAdapter<Boolean>(){
            @Override public Boolean read(JsonReader in)throws IOException{
                if(in.peek()!=JsonToken.BOOLEAN)throw new JsonSyntaxException("Expected a boolean at "+in.getPath());
                return in.nextBoolean();
            }
            @Override public void write(JsonWriter out,Boolean value)throws IOException{out.value(value);}
        }).create();

    private static TypeAdapter<Number> integral(boolean narrow){
        return new TypeAdapter<>(){
            @Override public Number read(JsonReader in)throws IOException{
                if(in.peek()!=JsonToken.NUMBER)throw new JsonSyntaxException("Expected an integer at "+in.getPath());
                try{
                    var value=new BigDecimal(in.nextString());
                    if(narrow)return value.intValueExact();
                    return value.longValueExact();
                }catch(ArithmeticException|NumberFormatException bad){
                    throw new JsonSyntaxException("Invalid integer at "+in.getPath(),bad);
                }
            }
            @Override public void write(JsonWriter out,Number value)throws IOException{out.value(value);}
        };
    }
    static boolean integer(JsonElement value){
        if(value==null)return false;
        try{INTEGER.fromJsonTree(value);return true;}
        catch(JsonParseException ex){return false;}
    }
    static Path directory(ServerLevel world){
        return world.getServer().getWorldPath(LevelResource.ROOT).resolve("data");
    }
    static <T extends SavedData> T open(ServerLevel world,String key,Function<CompoundTag,T> read,Supplier<T> create){
        return open(world.getDataStorage(),directory(world),key,read,create);
    }
    static <T extends SavedData> T open(DimensionDataStorage store,Path dir,String key,
                                       Function<CompoundTag,T> read,Supplier<T> create){
        Path file=dir.resolve(key+".dat");
        boolean absent=Files.notExists(file,LinkOption.NOFOLLOW_LINKS);
        // Minecraft catches reader exceptions and returns null. computeIfAbsent
        // would turn that into a writable empty book, losing the original later.
        T result=store.get(tag->{
            checkEnvelope(file);
            return read.apply(tag);
        },key);
        if(result!=null)return result;
        if(!absent||!Files.notExists(file,LinkOption.NOFOLLOW_LINKS))return null;
        T fresh=create.get();
        store.set(key,fresh);
        return fresh;
    }
    // NBT may finish parsing before the end of the compressed stream. Force the
    // gzip trailer and CRC to be checked once, only during the first disk load.
    static void checkEnvelope(Path file){
        try(var raw=new BufferedInputStream(Files.newInputStream(file))){
            raw.mark(2);
            if(raw.read()==0x1f&&raw.read()==0x8b){
                raw.reset();
                try(var gz=new GZIPInputStream(raw)){gz.transferTo(OutputStream.nullOutputStream());}
            }
        }catch(IOException e){throw new UncheckedIOException("Incomplete "+file.getFileName(),e);}
    }
    static void require(CompoundTag n,int type,String... fields){
        for(String key:fields)if(!n.contains(key,type))throw new IllegalStateException("Missing or invalid tag "+key);
    }
    static ListTag list(CompoundTag n,String key,int type){
        if(!(n.get(key) instanceof ListTag values)||!values.isEmpty()&&values.getElementType()!=type)
            throw new IllegalStateException("Invalid list "+key);
        return values;
    }
    static JsonObject object(JsonElement value,String... fields){
        JsonObject o=value.getAsJsonObject();
        for(String name:fields)if(!o.has(name)||o.get(name).isJsonNull())
            throw new IllegalStateException("Missing record field "+name);
        return o;
    }
    static JsonObject json(byte[] bytes,int edition,String... fields){
        return json(bytes,edition,edition,fields);
    }
    static JsonObject json(byte[] bytes,int first,int last,String... fields){
        try{
            String text=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            var data=object(JsonParser.parseString(text),fields);
            var version=data.getAsJsonPrimitive("edition");
            int edition=version!=null&&version.isNumber()?Integer.parseInt(version.getAsString()):-1;
            if(edition<first||edition>last||!Integer.toString(edition).equals(version.getAsString()))
                throw new IllegalStateException("Unknown book edition");
            return data;
        }catch(java.nio.charset.CharacterCodingException e){throw new IllegalStateException("Invalid UTF-8 in ledger",e);}
    }

    // A locally quarantined work site still shares its file with healthy towns.
    // Retain the exact input once, before this ledger is admitted for any write.
    static String retain(Path file,String saved){
        try{
            Path folder=file.resolveSibling("dragonkingdoms-recovery");
            Files.createDirectories(folder);
            if(!Files.isDirectory(folder,LinkOption.NOFOLLOW_LINKS))throw new IOException("Not a recovery directory");
            if(saved.matches("[0-9a-f]{64}")&&verified(folder.resolve(saved+".dat.original"),saved))return saved;
            String digest=sha(file);
            Path target=folder.resolve(digest+".dat.original");
            if(Files.notExists(target,LinkOption.NOFOLLOW_LINKS))Files.copy(file,target);
            if(!verified(target,digest))throw new IOException("Cannot verify retained ledger");
            return digest;
        }catch(IOException e){throw new UncheckedIOException("Could not preserve original work progress",e);}
    }
    private static boolean verified(Path file,String digest)throws IOException{
        return Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)&&digest.equals(sha(file));
    }
    private static String sha(Path file)throws IOException{
        try{
            var hash=MessageDigest.getInstance("SHA-256");
            try(var in=new DigestInputStream(Files.newInputStream(file),hash)){in.transferTo(OutputStream.nullOutputStream());}
            return HexFormat.of().formatHex(hash.digest());
        }catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
}
