package realm.kingdoms.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import realm.kingdoms.Kingdoms;

/** Render directly against the current camera and depth buffer. The
 * preview never places a ghost block, touches a chunk, or changes a POI. */
@Mod.EventBusSubscriber(value=Dist.CLIENT,modid=Kingdoms.ID)
public final class FieldOutline {
    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();
        if(!(mc.screen instanceof Planner planner)||mc.level()==null||mc.player==null)return;
        var plan=planner.ghost();
        if(plan==null||plan.entry.distToCenterSqr(mc.player.position())>128*128)return;
        var pose=event.getPoseStack();var camera=event.getCamera().getPosition();
        var source=mc.renderBuffers().bufferSource();var lines=source.getBuffer(RenderType.lines());
        pose.pushPose();pose.translate(-camera.x,-camera.y,-camera.z);
        for(var part:plan.parts){
            var q=part.pos();
            boolean base=q.getY()==plan.origin.y(),roof=q.getY()>plan.origin.y()+3;
            boolean problem=q.equals(planner.problem());
            LevelRenderer.renderLineBox(pose,lines,new AABB(q).deflate(.01),problem?1f:base?.99f:.58f,
                problem?.22f:roof?.78f:.94f,problem?.12f:base?.3f:.9f,base||problem?.90f:.48f);
        }
        LevelRenderer.renderLineBox(pose,lines,new AABB(plan.entry).expandTowards(0,1,0),1f,.75f,.2f,1f);
        LevelRenderer.renderLineBox(pose,lines,new AABB(plan.facility).inflate(.04),.2f,1f,.5f,1f);
        source.endBatch(RenderType.lines());pose.popPose();
    }
}
