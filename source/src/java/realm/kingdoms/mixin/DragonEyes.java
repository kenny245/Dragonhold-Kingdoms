package realm.kingdoms.mixin;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/** 2.1.13 beta 5 asks for *_Ground.tbl but packages the three *_ground.tbl
 * assets. Only the eye layer's constructor needs case normalization. */
@Pseudo
@Mixin(targets="com.github.alexthe666.iceandfire.client.render.entity.layer.LayerDragonEyes",remap=false)
public abstract class DragonEyes {
    @ModifyArg(method="<init>",at=@At(value="INVOKE",target=
        "Lcom/github/alexthe666/iceandfire/client/model/util/TabulaModelHandlerHelper;"+
        "loadTabulaModel(Ljava/lang/String;)Lcom/github/alexthe666/citadel/client/model/container/TabulaModelContainer;"),
        index=0,remap=false,require=0)
    private String dragonhold$ground(String model){
        return model.endsWith("_Ground")?model.replace("_Ground","_ground"):model;
    }
}
