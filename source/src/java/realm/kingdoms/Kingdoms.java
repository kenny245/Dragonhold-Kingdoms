package realm.kingdoms;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;
import net.minecraft.world.entity.*;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;

@Mod(Kingdoms.ID)
public final class Kingdoms {
    public static final String ID="dragonkingdoms";
    private static final DeferredRegister<EntityType<?>> TROOPS=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    public static final RegistryObject<EntityType<Retainer>> RETAINER=TROOPS.register("retainer",()->
            EntityType.Builder.<Retainer>of(Retainer::new,MobCategory.MISC).sized(.6f,1.92f).clientTrackingRange(6)
                .noSummon().noSave().updateInterval(3).build(ID+":retainer"));
    public static final RegistryObject<EntityType<Pioneer>> PIONEER=TROOPS.register("pioneer",()->
            EntityType.Builder.<Pioneer>of(Pioneer::new,MobCategory.MISC).sized(.6f,1.91f)
                .clientTrackingRange(6).noSummon().noSave().updateInterval(4).build(ID+":pioneer"));
    public Kingdoms() {
        var bus=net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        TROOPS.register(bus);
        Mint.register(bus);
        Commerce.register();
        bus.addListener(this::attributes);
        TownFeature.REG.register(bus);
        TownFeature.listen();
        Gazette.register();
        Chronicle.register();
        RoyalWire.register();
        Reputation.register();
        Watch.bind();
    }
    private void attributes(EntityAttributeCreationEvent event){
        event.put(RETAINER.get(),Retainer.stats().build());
        event.put(PIONEER.get(),Pioneer.attributes().build());
    }
}
