package realm.kingdoms.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import realm.kingdoms.*;

/** Translucent 3D block ghost preview (MineColonies-style) plus walk-around
 * inspection mode. Never modifies client chunks, block entities or POIs. */
@Mod.EventBusSubscriber(value=Dist.CLIENT,modid=Kingdoms.ID)
public final class FieldOutline {
    private static Works.Draft walkDraft;
    private static Building walkPlan;
    private static Screen walkBack;

    static boolean walking(){return walkDraft!=null&&walkPlan!=null;}
    static Works.Draft walkDraft(){return walkDraft;}
    static Screen walkBack(){return walkBack;}
    static void startWalk(Works.Draft draft,Screen back){
        if(draft==null||draft.kind().town()){clearWalk();return;}
        walkDraft=draft;walkPlan=draft.plan();walkBack=back;
    }
    static void clearWalk(){walkDraft=null;walkPlan=null;walkBack=null;}
    static boolean moveToAim(Minecraft mc){
        if(!walking()||walkDraft.parent()!=0||mc.player==null||mc.level==null)return false;
        var hit=mc.player.pick(48,0,false);
        if(!(hit instanceof BlockHitResult b)||hit.getType()!=HitResult.Type.BLOCK)return false;
        var at=b.getBlockPos();
        var s=mc.level.getBlockState(at);
        int y=s.is(Blocks.GRASS)||s.is(Blocks.SNOW)||s.is(Blocks.FERN)?at.getY():at.getY()+1;
        walkDraft=new Works.Draft(walkDraft.kind(),at.getX(),y,at.getZ(),walkDraft.turn(),
            walkDraft.hands(),walkDraft.budget(),walkDraft.parent());
        walkPlan=walkDraft.plan();
        Compass.turn();
        mc.player.displayClientMessage(Component.literal(PaperScreen.word("works.walk_moved",
            walkDraft.anchor().toShortString())),true);
        return true;
    }

    /** Tinted translucent wrapper for real BakedModel rendering. */
    private static final class GhostConsumer implements VertexConsumer {
        private final VertexConsumer delegate;
        private float tr,tg,tb,ta;
        GhostConsumer(VertexConsumer delegate){this.delegate=delegate;}
        void tint(float r,float g,float b,float a){tr=r;tg=g;tb=b;ta=a;}
        @Override public VertexConsumer vertex(double x,double y,double z){delegate.vertex(x,y,z);return this;}
        @Override public VertexConsumer color(int r,int g,int b,int a){
            delegate.color((int)(r*tr),(int)(g*tg),(int)(b*tb),(int)(a*ta));return this;
        }
        @Override public VertexConsumer uv(float u,float v){delegate.uv(u,v);return this;}
        @Override public VertexConsumer overlayCoords(int u,int v){delegate.overlayCoords(u,v);return this;}
        @Override public VertexConsumer uv2(int u,int v){delegate.uv2(u,v);return this;}
        @Override public VertexConsumer normal(float x,float y,float z){delegate.normal(x,y,z);return this;}
        @Override public void endVertex(){delegate.endVertex();}
        @Override public void defaultColor(int r,int g,int b,int a){
            delegate.defaultColor((int)(r*tr),(int)(g*tg),(int)(b*tb),(int)(a*ta));
        }
        @Override public void unsetDefaultColor(){delegate.unsetDefaultColor();}
    }

    private static void line(PoseStack.Pose pose,VertexConsumer lines,double x0,double y0,double z0,
                             double x1,double y1,double z1,float r,float g,float b,float a){
        float dx=(float)(x1-x0),dy=(float)(y1-y0),dz=(float)(z1-z0);
        float len=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(len<1e-4f){dx=0;dy=1;dz=0;}else{dx/=len;dy/=len;dz/=len;}
        lines.vertex(pose.pose(),(float)x0,(float)y0,(float)z0).color(r,g,b,a).normal(pose.normal(),dx,dy,dz).endVertex();
        lines.vertex(pose.pose(),(float)x1,(float)y1,(float)z1).color(r,g,b,a).normal(pose.normal(),dx,dy,dz).endVertex();
    }

    private static void shop(RenderLevelStageEvent event,Minecraft mc){
        BlockPos desk=ShopTrail.desk(),door=ShopTrail.door();
        if(desk==null||ShopTrail.following()||desk.distToCenterSqr(mc.player.position())>48*48)return;
        var view=event.getCamera();var camera=view.getPosition();
        var pose=new PoseStack();
        pose.mulPose(Axis.XP.rotationDegrees(view.getXRot()));
        pose.mulPose(Axis.YP.rotationDegrees(view.getYRot()+180));
        pose.translate(-camera.x,-camera.y,-camera.z);
        var lines=Tesselator.getInstance().getBuilder();
        lines.begin(VertexFormat.Mode.LINES,DefaultVertexFormat.POSITION_COLOR_NORMAL);
        LevelRenderer.renderLineBox(pose,lines,new AABB(desk).inflate(.04),.25f,1f,.55f,1f);
        if(door!=null)LevelRenderer.renderLineBox(pose,lines,new AABB(door).expandTowards(0,1,0).inflate(.02),1f,.8f,.26f,1f);
        drawOverlay(RenderType.lines());
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_LEVEL)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||mc.level.dimension()!=Level.OVERWORLD)return;
        Building plan;
        BlockPos problem=null;
        long footings=0;
        if(mc.screen instanceof Planner planner){
            plan=planner.ghost();
            problem=planner.problem();
            footings=planner.footings();
        }else if(mc.screen==null&&walking()){
            plan=walkPlan;
        }else{
            if(mc.screen==null&&!mc.options.hideGui)shop(event,mc);
            return;
        }
        if(plan==null||plan.entry.distToCenterSqr(mc.player.position())>128*128)return;

        // AFTER_LEVEL runs after shader post-processing. The projection is
        // already bound, so build the view once from the active camera.
        var view=event.getCamera();
        var camera=view.getPosition();
        var pose=new PoseStack();
        pose.mulPose(Axis.XP.rotationDegrees(view.getXRot()));
        pose.mulPose(Axis.YP.rotationDegrees(view.getYRot()+180));
        var buffer=Tesselator.getInstance().getBuilder();
        var dispatcher=mc.getBlockRenderer();
        var modelRenderer=dispatcher.getModelRenderer();

        // Sort the plan's translucent faces back to front, independently of
        // the world. Only the proposed building is part of this overlay.
        var ghostType=RenderType.entityTranslucentCull(InventoryMenu.BLOCK_ATLAS);
        buffer.begin(ghostType.mode(),ghostType.format());
        var ghost=new GhostConsumer(buffer);
        boolean blocked=problem!=null;
        pose.pushPose();
        pose.translate(-camera.x,-camera.y,-camera.z);
        for(var part:plan.parts){
            var q=part.pos();
            var state=part.state();
            if(state.isAir()||state.getRenderShape()==RenderShape.INVISIBLE)continue;
            boolean isProblem=q.equals(problem);
            if(isProblem)ghost.tint(1f,.26f,.22f,.84f);
            else if(blocked)ghost.tint(1f,.84f,.78f,.30f);
            else ghost.tint(.88f,.97f,1f,.36f);

            pose.pushPose();
            pose.translate(q.getX()+.5,q.getY()+.5,q.getZ()+.5);
            if(state.getRenderShape()==RenderShape.MODEL){
                pose.scale(.996f,.996f,.996f);
                pose.translate(-.5,-.5,-.5);
                var model=dispatcher.getBlockModel(state);
                modelRenderer.renderModel(pose.last(),ghost,state,model,1f,1f,1f,
                    LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            }else{
                // Entity-rendered blocks (such as beds) use a clean scaled wool slab placeholder.
                pose.translate(-.49,-.5,-.49);
                pose.scale(.98f,.56f,.98f);
                var fallback=Blocks.ORANGE_WOOL.defaultBlockState();
                modelRenderer.renderModel(pose.last(),ghost,fallback,dispatcher.getBlockModel(fallback),
                    1f,1f,1f,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            }
            pose.popPose();
        }
        buffer.setQuadSorting(RenderSystem.getVertexSorting());
        drawOverlay(ghostType);

        var lines=buffer;
        lines.begin(VertexFormat.Mode.LINES,DefaultVertexFormat.POSITION_COLOR_NORMAL);
        if(footings!=0)for(var piece:plan.parts){
            var at=piece.pos();
            if(at.getY()==plan.min.getY()&&(footings&plan.bit(at))!=0)
                LevelRenderer.renderLineBox(pose,lines,new AABB(at.below()).inflate(.015),1f,.68f,.12f,1f);
        }
        var groundBox=new AABB(plan.min.getX(),plan.origin.y(),plan.min.getZ(),
            plan.max.getX()+1,plan.origin.y()+.09,plan.max.getZ()+1);
        LevelRenderer.renderLineBox(pose,lines,groundBox,blocked?1f:.98f,blocked?.28f:.82f,blocked?.22f:.34f,.95f);

        // Entrance doorway frame + ground directional arrow pointing outward from entry -> stand
        LevelRenderer.renderLineBox(pose,lines,new AABB(plan.entry).expandTowards(0,1,0),1f,.80f,.26f,1f);
        double ex=plan.entry.getX()+.5,ey=plan.origin.y()+.16,ez=plan.entry.getZ()+.5;
        double sx=plan.stand.getX()+.5-ex,sz=plan.stand.getZ()+.5-ez;
        double d=Math.hypot(sx,sz);
        if(d>.1){
            double nx=sx/d,nz=sz/d;
            double ax=ex+nx*.6,az=ez+nz*.6,bx=ex+nx*2.4,bz=ez+nz*2.4;
            var last=pose.last();
            line(last,lines,ax,ey,az,bx,ey,bz,1f,.84f,.28f,1f);
            line(last,lines,bx,ey,bz,bx-nx*.55+nz*.42,ey,bz-nz*.55-nx*.42,1f,.84f,.28f,1f);
            line(last,lines,bx,ey,bz,bx-nx*.55-nz*.42,ey,bz-nz*.55+nx*.42,1f,.84f,.28f,1f);
        }

        // Core facility highlight (barrel, bed, smoker, smithing table, target)
        LevelRenderer.renderLineBox(pose,lines,new AABB(plan.facility).inflate(.04),.25f,1f,.55f,1f);

        // Exact conflict block highlight
        if(problem!=null){
            LevelRenderer.renderLineBox(pose,lines,new AABB(problem).inflate(.04),1f,.18f,.14f,1f);
        }
        pose.popPose();
        drawOverlay(RenderType.lines());
    }

    // Upscaling shaders may leave a low-resolution depth buffer after the
    // world pass. The preview must neither sample nor overwrite that buffer.
    private static void drawOverlay(RenderType type){
        type.setupRenderState();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        try{Tesselator.getInstance().end();}
        finally{
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            type.clearRenderState();
        }
    }

    @SubscribeEvent public static void walkHud(RenderGuiEvent.Post event){
        if(!walking())return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||mc.screen!=null||mc.options.hideGui||mc.level.dimension()!=Level.OVERWORLD)return;
        String kind=PaperScreen.word("works.kind."+walkDraft.kind().name().toLowerCase(java.util.Locale.ROOT));
        String atlasKey=Compass.key==null?"J":Compass.key.getTranslatedKeyMessage().getString();
        String aimKey=Compass.inspect==null?"K":Compass.inspect.getTranslatedKeyMessage().getString();
        String text=PaperScreen.word("works.walk_hud",kind,walkDraft.anchor().toShortString(),atlasKey,aimKey,atlasKey);
        GuiGraphics g=event.getGuiGraphics();
        int cx=mc.getWindow().getGuiScaledWidth()/2;
        int y=Compass.target>=0?40:9;
        int maxW=mc.getWindow().getGuiScaledWidth()-20;
        int tw=mc.font.width(text);
        float s=Math.min(1f,(maxW-16f)/Math.max(1,tw));
        int half=Math.min(maxW/2,Math.round(tw*s/2)+10);
        OakTheme.hudPlaque(g,cx-half,y-3,cx+half,y+12);
        g.pose().pushPose();g.pose().translate(cx,y,0);g.pose().scale(s,s,1);
        g.drawCenteredString(mc.font,text,0,0,0xffffe9b8);
        g.pose().popPose();
    }
}
