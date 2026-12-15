package realm.kingdoms.mixin;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Forge 40.3.12 adds emitters during decoration but never drops a replaced one.
 * The feature owns its centre protochunk until it returns. */
@Mixin(value=ProtoChunk.class,remap=false)
public interface GenerationLights {
    @Accessor("f_63158_")
    List<BlockPos> dragonkingdoms$getLights();
}
