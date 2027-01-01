package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.*;
import realm.kingdoms.Aerie;
import realm.kingdoms.Kingdoms;

/** IAF's estimated head position omits banking and neck animation. The
 * rider layer sees the head in camera space. Post has the matching root
 * transform, including third-person cameras and any view bobbing. */
@Mod.EventBusSubscriber(value=Dist.CLIENT,modid=Kingdoms.ID)
public final class DragonBreath {
    private static final Matrix4f inverse=new Matrix4f();
    private static final Vector3f tip=new Vector3f();
    private static int pending=-1;

    @SubscribeEvent public static void begin(RenderLivingEvent.Pre<?,?> event){
        // A cancelled layer may never receive Post. Never pair it with a
        // later frame. A nested rider render is not a new dragon frame.
        if(pending!=-1&&event.getEntity() instanceof Aerie.Saddle)pending=-1;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){pending=-1;}

    public static void capture(Entity mount,PoseStack head){
        // Local Tabula coordinates between the upper and lower jaws.
        head.last().pose().transformPosition(0,2f/16,-7f/16,tip);
        pending=mount.getId();
    }
    @SubscribeEvent public static void finish(RenderLivingEvent.Post<?,?> event){
        if(event.getEntity().getId()!=pending)return;
        pending=-1;
        if(!(event.getEntity() instanceof Aerie.Saddle saddle))return;
        inverse.set(event.getPoseStack().last().pose()).invert().transformPosition(tip);
        // Only the fixed-age royal mounts use this correction. Discard a
        // singular root or a replacement rig with an implausible world scale.
        float length=tip.lengthSquared();
        saddle.dragonhold$mouth(tip.isFinite()&&length>1&&length<144?new Vec3(tip):null);
    }
}
