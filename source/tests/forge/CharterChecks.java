package realm.kingdoms;

import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import static realm.kingdoms.ForgeCheck.say;

/** In-memory mutations of a real continental ledger. No corrupt fixture reaches the world. */
final class CharterChecks {
    private static JsonObject first(JsonObject history){
        return history.getAsJsonArray("towns").get(0).getAsJsonObject();
    }
    private static Ledger read(CompoundTag tag,JsonObject history){
        tag.putByteArray("History",history.toString().getBytes(StandardCharsets.UTF_8));
        return Ledger.read(tag);
    }
    private static void reject(CompoundTag tag,JsonObject history,String why){
        try{read(tag,history);throw new AssertionError("Accepted "+why);}
        catch(IllegalStateException|com.google.gson.JsonParseException expected){}
    }
    static void run(WorldChecks x){
        var tag=x.f.ledger.save(new CompoundTag());
        var raw=tag.getByteArray("History");
        var current=BookIO.json(raw,Expanse.EDITION,"towns");
        var town=first(current);
        var modern=read(tag,current).sim.town(1);
        var plan=Charter.plan(modern);
        x.verify(modern.layout==2&&plan==Charter.plan(x.f.sim.town(1)),"project Gson kept selected layout");
        x.verify(Chronicle.decode(Chronicle.view(x.f.sim)).town(1).layout==2,"reader sees the same stalls");
        x.verify(plan.crops.size()==18&&plan.logs.size()==4&&plan.quarry.size()==4,"explicit work targets");

        var previous=current.deepCopy();
        BookChecks.preGovernment(previous);
        previous.addProperty("edition",18);
        reject(tag,previous,"new layout with old edition");
        first(previous).remove("layout");
        var legacy=read(tag,previous);
        var old=legacy.sim.town(1);
        var oldPlan=Charter.plan(old);
        x.verify(old.layout==0&&oldPlan!=plan&&old.cursor==modern.cursor&&oldPlan.crops.size()==27&&
            oldPlan.shops.isEmpty()&&oldPlan.loot.isEmpty(),"old ordered tasks, no new services");
        var prior=current.deepCopy();
        first(prior).addProperty("layout",1);
        var v1=Charter.plan(read(tag,prior).sim.town(1));
        x.verify(oldPlan.homes.equals(v1.homes)&&oldPlan.posts.equals(v1.posts),"unchanged legacy homes and posts");
        x.verify(v1!=plan&&plan.homes.size()==6&&plan.posts.size()==5,"new layout has independent tasks and slots");
        var again=Ledger.read(legacy.save(new CompoundTag())).sim.town(1);
        x.verify(again.layout==0&&again.cursor==old.cursor&&Charter.plan(again)==oldPlan,"migration retained old version");

        int different=0;
        for(int i=1;i<=6;i++){
            int a=oldPlan.phases.get(i).size(),b=plan.phases.get(i).size();
            if(a==b)continue;
            // The same numeric cursor is one past the end in only one of the plans.
            int cursor=Math.min(a,b);
            for(var input:List.of(previous,current)){
                var q=first(input);
                q.addProperty("made",i-1);q.addProperty("cursor",cursor);
                var copy=read(tag,input);
                var t=Ledger.read(copy.save(new CompoundTag())).sim.town(1);
                x.verify(t.cursor==cursor&&t.invalidWork()==(input==previous?a<b:b<a),"versioned cursor phase "+i);
            }
            different++;
        }
        x.verify(different>0,"at least one unequal phase");
        town.addProperty("made",6);town.addProperty("cursor",1);
        x.verify(read(tag,current).sim.town(1).invalidWork(),"nonzero cursor after completion");
        town.addProperty("cursor",0);
        x.verify(!read(tag,current).sim.town(1).invalidWork(),"completed cursor");
        town.addProperty("made",7);reject(tag,current,"seventh phase");town.addProperty("made",6);
        town.remove("layout");reject(tag,current,"missing layout");
        for(Number n:List.of(-1,2,1.25,4294967297L)){
            town.addProperty("layout",n);reject(tag,current,"layout "+n);
        }
        town.addProperty("layout","1");reject(tag,current,"layout as text");
        town.addProperty("layout",1);town.addProperty("builder",0);reject(tag,current,"unissued plan");
        tag.putByteArray("History",Arrays.copyOf(raw,raw.length/2));
        try{Ledger.read(tag);throw new AssertionError("truncated history");}
        catch(com.google.gson.JsonParseException|IllegalStateException expected){}
        say("MIG-01/02 border "+modern.builder+" old cursor retained, distinct phase lengths="+different);
    }
}
