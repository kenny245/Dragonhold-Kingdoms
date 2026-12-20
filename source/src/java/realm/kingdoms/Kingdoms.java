package realm.kingdoms;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;
import net.minecraft.world.entity.*;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;

@Mod(Kingdoms.ID)
public final class Kingdoms {
    public static final String ID="dragonkingdoms";
    private static final DeferredRegister<EntityType<?>> TROOPS=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,ID);
    public static final RegistryObject<EntityType<Human>> HUMAN=TROOPS.register("human",()->
            EntityType.Builder.<Human>of(Human::new,MobCategory.MISC).sized(.6f,1.92f)
                .clientTrackingRange(7).noSummon().updateInterval(3).build(ID+":human"));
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
        ParleyWire.register();
        BuildingWire.register();
        CivicWire.register();
        MilitaryWire.register();
        Reputation.register();
        Watch.bind();
    }
    private void attributes(EntityAttributeCreationEvent event){
        event.put(HUMAN.get(),Human.stats().build());
    }
}
