"""Packet tests on a plain JVM. Only channel creation needs the Forge event bus."""
import os,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from quiet import QA,ROOT,CACHE,J17,setup,compile_to,run
QA.mkdir(parents=True,exist_ok=True)
out=QA/'expansion'
# A standalone JVM has no Forge launch transformer. Use the fully named
# vanilla classes ahead of partially patched SRG game classes.
classpath=list(dict.fromkeys([CACHE/'main-dev.jar',ROOT/'src/resources',CACHE/'official.jar',*setup()]))
# Isolate codec tests from channel registration. No production source or JAR
# is changed. Test classes go under .build/checks and never enter the mod.
registry=QA/'NetworkRegistry.java'
registry.write_text("""package net.minecraftforge.network;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.simple.SimpleChannel;
public final class NetworkRegistry {
    public static SimpleChannel newSimpleChannel(ResourceLocation id, Supplier<String> version,
        Predicate<String> client,Predicate<String> server){return null;}
}
""",encoding='utf-8')
compile_to([registry,Path(__file__).with_name('ExpansionCodecChecks.java')],out,classpath)
run([J17,'-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx384M',
     '-cp',os.pathsep.join(map(str,[out,*classpath])),'realm.kingdoms.ExpansionCodecChecks'])
