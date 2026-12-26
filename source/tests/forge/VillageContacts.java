package realm.kingdoms;

import net.minecraft.tags.StructureTags;
import net.minecraft.core.registries.Registries;
import static realm.kingdoms.ForgeCheck.say;

/** Seed 42 placed a plains house inside the approach and a taiga house under
 * the gallery. A third ordinary village outside both plans is the control. */
final class VillageContacts {
    static void run(WorldChecks x,String phase){
        x.verify(x.w.getSeed()==42&&x.watch.chart.continent,"fixed spacing replay");
        boolean present=!phase.equals("worldSpacing");
        for(var test:new int[][]{{40,-231,3},{-225,138,7},{41,-19,0}}){
            int cx=test[0],cz=test[1],owner=test[2];
            var chunk=x.w.getChunk(cx,cz);
            var site=x.watch.chart.atChunk(cx,cz);
            if(owner>0)x.verify(site!=null&&site.house()==owner&&site.districts(),"target "+owner);
            else x.verify(site==null,"ordinary village");
            int pieces=0;
            for(var e:chunk.getAllStarts().entrySet())if(x.w.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(e.getKey()).is(StructureTags.VILLAGE)&&e.getValue().isValid())
                pieces+=e.getValue().getPieces().size();
            say("BLD-03 "+phase+" start="+cx+","+cz+" city="+owner+" village pieces="+pieces);
            x.verify((pieces>0)==(owner==0||present),"village start retained only where expected");
        }
        say("BLD-03 "+phase+" PASS original village and both city overlaps");
    }
}
