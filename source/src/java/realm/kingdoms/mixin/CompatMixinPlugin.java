package realm.kingdoms.mixin;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Only load the Ice and Fire compatibility mixin when that optional mod is present. */
public final class CompatMixinPlugin implements IMixinConfigPlugin {
    private static final String ICE_AND_FIRE="com.github.alexthe666.iceandfire.world.IafWorldRegistry";
    private boolean available;

    private static boolean present(){
        try{
            Class.forName(ICE_AND_FIRE,false,CompatMixinPlugin.class.getClassLoader());
            return true;
        }catch(Throwable ignored){
            return false;
        }
    }

    @Override public void onLoad(String mixinPackage){available=present();}
    @Override public String getRefMapperConfig(){return null;}
    @Override public boolean shouldApplyMixin(String targetClassName,String mixinClassName){return available;}
    @Override public void acceptTargets(Set<String> myTargets,Set<String> otherTargets){}
    @Override public List<String> getMixins(){return null;}
    @Override public void preApply(String targetClassName,ClassNode targetClass,String mixinClassName,IMixinInfo mixinInfo){}
    @Override public void postApply(String targetClassName,ClassNode targetClass,String mixinClassName,IMixinInfo mixinInfo){}
}
