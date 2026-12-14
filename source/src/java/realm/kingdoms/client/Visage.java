package realm.kingdoms.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import realm.kingdoms.*;

import java.util.*;
import java.nio.charset.StandardCharsets;
import java.io.*;

@Mod.EventBusSubscriber(value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD,modid=Kingdoms.ID)
public final class Visage<T extends Mob> extends MobRenderer<T, Citizen<T>> {
    private static final Map<UUID,Integer> LOCALS=new HashMap<>();
    private static final ResourceLocation[][] CLOTHES=new ResourceLocation[Job.values().length][12];
    private static final ResourceLocation[][][] COLOURS=new ResourceLocation[11][3][4];
    enum Job {
        FARMER,FISHERMAN,SHEPHERD,FLETCHER,LIBRARIAN,CARTOGRAPHER,CLERIC,MASON,BUTCHER,LEATHERWORKER,
        TOOLSMITH,WEAPONSMITH,ARMORER,NONE,NITWIT,WAYFARER,CHILD,SCRIBE;
    }
    static {
        try(var r=new BufferedReader(new InputStreamReader(Objects.requireNonNull(Visage.class.getResourceAsStream("/realm/kingdoms/people.txt")),StandardCharsets.UTF_8))){
            String s;
            while((s=r.readLine())!=null){
                var k=s.split(" ",3);
                LOCALS.put(UUID.fromString(k[0]),Integer.parseInt(k[1]));
            }
        }catch(IOException ex){throw new UncheckedIOException(ex);}
        for(Job j:Job.values())for(int i=0;i<12;i++)
            CLOTHES[j.ordinal()][i]=texture(j.name().toLowerCase(Locale.ROOT)+"_"+i);
        for(int p=0;p<11;p++)for(int r=0;r<3;r++)for(int f=0;f<4;f++)
            COLOURS[p][r][f]=texture("retinue_"+p+"_"+r+"_"+f);
    }
    private static ResourceLocation texture(String s){return ResourceLocation.tryParse(Kingdoms.ID+":textures/folk/"+s+".png");}
    static int face(Mob e){
        if(e instanceof Uniform u)return u.visage();
        var uuid=e.getUUID();
        var face=LOCALS.get(uuid);
        return face==null?Math.floorMod(uuid.hashCode(),12):face;
    }
    static Job job(Mob e){
        if(e instanceof Pioneer p)return switch(p.role()){
            case Pioneer.NOBLE->Job.SCRIBE;
            case Pioneer.KING->Job.CLERIC;
            case Pioneer.SCOUT->Job.CARTOGRAPHER;
            case Pioneer.PORTER->Job.LEATHERWORKER;
            case Pioneer.CARPENTER->Job.TOOLSMITH;
            case Pioneer.FARMHAND->Job.FARMER;
            case Pioneer.LOGGER->Job.FLETCHER;
            default->Job.MASON;
        };
        if(e.isBaby())return Job.CHILD;
        if(e instanceof WanderingTrader)return Job.WAYFARER;
        if(e instanceof Villager v){
            VillagerProfession p=v.getVillagerData().getProfession();
            if(p==VillagerProfession.ARMORER)return Job.ARMORER;
            if(p==VillagerProfession.BUTCHER)return Job.BUTCHER;
            if(p==VillagerProfession.CARTOGRAPHER)return Job.CARTOGRAPHER;
            if(p==VillagerProfession.CLERIC)return Job.CLERIC;
            if(p==VillagerProfession.FARMER)return Job.FARMER;
            if(p==VillagerProfession.FISHERMAN)return Job.FISHERMAN;
            if(p==VillagerProfession.FLETCHER)return Job.FLETCHER;
            if(p==VillagerProfession.LEATHERWORKER)return Job.LEATHERWORKER;
            if(p==VillagerProfession.LIBRARIAN)return Job.LIBRARIAN;
            if(p==VillagerProfession.MASON)return Job.MASON;
            if(p==VillagerProfession.SHEPHERD)return Job.SHEPHERD;
            if(p==VillagerProfession.TOOLSMITH)return Job.TOOLSMITH;
            if(p==VillagerProfession.WEAPONSMITH)return Job.WEAPONSMITH;
            if(p==VillagerProfession.NITWIT)return Job.NITWIT;
            if(p!=VillagerProfession.NONE&&Scriptorium.isScribe(p))return Job.SCRIBE;
        }
        return Job.NONE;
    }
    public Visage(EntityRendererProvider.Context ctx){
        super(ctx,new Citizen<>(Citizen.mesh().bakeRoot()),.44f);
        addLayer(new ItemInHandLayer<>(this));
    }
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers ev){
        ev.registerEntityRenderer(Kingdoms.RETAINER.get(),Visage<Retainer>::new);
        ev.registerEntityRenderer(Kingdoms.PIONEER.get(),Visage<Pioneer>::new);
        ev.registerEntityRenderer(EntityType.VILLAGER,Visage<Villager>::new);
        ev.registerEntityRenderer(EntityType.WANDERING_TRADER,Visage<WanderingTrader>::new);
    }
    @Override public ResourceLocation getTextureLocation(T e){
        if(e instanceof Uniform u)return COLOURS[u.house()][u.duty()][u.visage()];
        return CLOTHES[job(e).ordinal()][face(e)];
    }
    @Override protected void scale(T e,PoseStack pose,float delta){
        float h=(e instanceof Uniform ? 1.01f : .977f+(face(e)%4)*.0085f);
        float w=(e instanceof Uniform ? 1.01f : (face(e)%2==0?.98f:.925f));
        pose.scale(w,h,w);
        shadowRadius=e.isBaby()?.24f:.44f;
    }
}
