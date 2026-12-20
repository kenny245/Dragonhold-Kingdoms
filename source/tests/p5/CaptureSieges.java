package realm.kingdoms;

import java.io.*;
import java.util.zip.GZIPOutputStream;
import java.nio.charset.StandardCharsets;

/** Compiled exclusively against a pinned pre-P5 economic model. Export
 * inputs before resolution, never verdicts, so the current code arbitrates. */
public final class CaptureSieges {
    public static void main(String[] args)throws Exception{
        var geo=OldBehaviour.survey();
        for(int mode=0;mode<2;mode++){
            var world=OldBehaviour.create(geo,0);
            try(var out=new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(
                    new FileOutputStream(args[mode])),StandardCharsets.UTF_8))){
                for(int i=1;i<=2000;i++){
                    int current=i;
                    if(world.wars.stream().anyMatch(b->b.finish==current)){
                        out.write(OldBehaviour.json.toJson(world));out.newLine();
                    }
                    if(mode==0)world.develop(geo,k->false,true);
                    else world.advance(geo,k->false,true);
                }
            }
        }
    }
}
