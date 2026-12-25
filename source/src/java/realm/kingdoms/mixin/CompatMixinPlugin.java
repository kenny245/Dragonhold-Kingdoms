package realm.kingdoms.mixin;

import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Only load the Ice and Fire compatibility mixin when that optional mod is present. */
public final class CompatMixinPlugin implements IMixinConfigPlugin {
    private static final String ICE_AND_FIRE_MOD="iceandfire";
    private static final String ICE_AND_FIRE_RESOURCE="com/github/alexthe666/iceandfire/world/IafWorldRegistry.class";
    private boolean available;

    private static boolean modListPresent(){
        var mods=LoadingModList.get();
        return mods!=null&&mods.getModFileById(ICE_AND_FIRE_MOD)!=null;
    }

    static boolean present(ClassLoader loader){
        try{
            if(modListPresent())return true;
        }catch(Throwable ignored){
        }
        return loader!=null&&loader.getResource(ICE_AND_FIRE_RESOURCE)!=null;
    }

    private static boolean present(){
        ClassLoader loader=CompatMixinPlugin.class.getClassLoader();
        if(present(loader))return true;
        ClassLoader ctx=Thread.currentThread().getContextClassLoader();
        return ctx!=null&&ctx!=loader&&ctx.getResource(ICE_AND_FIRE_RESOURCE)!=null;
    }

    @Override public void onLoad(String mixinPackage){available=present();}
    @Override public String getRefMapperConfig(){return null;}
    @Override public boolean shouldApplyMixin(String targetClassName,String mixinClassName){return available;}
    @Override public void acceptTargets(Set<String> myTargets,Set<String> otherTargets){}
    @Override public List<String> getMixins(){return null;}
    @Override public void preApply(String targetClassName,ClassNode targetClass,String mixinClassName,IMixinInfo mixinInfo){}
    @Override public void postApply(String targetClassName,ClassNode targetClass,String mixinClassName,IMixinInfo mixinInfo){}
}
