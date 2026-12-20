package realm.kingdoms;

import java.util.List;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import static net.minecraft.world.entity.ai.memory.MemoryModuleType.*;

/** Body shared by residents, travelling workers and soldiers. A profession is
 * data, not a second AI, merchant or source of stock. Life owns the person. */
public abstract class HumanBase extends AgeableMob implements InventoryCarrier,VillagerDataHolder,Npc {
    private static final EntityDataAccessor<VillagerData> OCCUPATION=
        SynchedEntityData.defineId(HumanBase.class,EntityDataSerializers.VILLAGER_DATA);
    private final SimpleContainer inventory=new SimpleContainer(8);
    private int experience;
    // Keep pre-existing data for old worlds without creating or refreshing offers.
    private static final List<String> LEGACY=List.of("Offers","Gossips","FoodLevel","LastRestock",
        "LastGossipDecay","RestocksToday","AssignProfessionWhenSpawned");
    private final CompoundTag legacy=new CompoundTag();

    protected HumanBase(EntityType<? extends HumanBase> type,Level world){super(type,world);}

    // Idle citizens have no voice loop. Footsteps, meals and combat remain audible.
    @Override protected SoundEvent getAmbientSound(){return null;}
    @Override protected float getStandingEyeHeight(Pose pose,EntityDimensions size){return isBaby()?.81f:1.62f;}
    @Override public boolean canBreed(){return false;} // Households owns births and the food debit.
    @Override public AgeableMob getBreedOffspring(ServerLevel world,AgeableMob other){return null;}

    @Override protected void defineSynchedData(){
        super.defineSynchedData();
        entityData.define(OCCUPATION,new VillagerData(VillagerType.PLAINS,VillagerProfession.NONE,1));
    }
    @Override public VillagerData getVillagerData(){return entityData.get(OCCUPATION);}
    @Override public void setVillagerData(VillagerData data){entityData.set(OCCUPATION,data);}
    public int getVillagerXp(){return experience;}
    public void setVillagerXp(int value){experience=value;}
    @Override public SimpleContainer getInventory(){return inventory;}
    @Override public SlotAccess getSlot(int id){
        int slot=id-300;
        return slot>=0&&slot<inventory.getContainerSize()?SlotAccess.forContainer(inventory,slot):super.getSlot(id);
    }

    // Keep address memories in their original Brain.memories format. No
    // villager sensors, job search, breeding, restocking or work schedule.
    @Override protected Brain.Provider<?> brainProvider(){
        return Brain.provider(List.of(HOME,JOB_SITE,POTENTIAL_JOB_SITE,MEETING_POINT,
            LAST_SLEPT,LAST_WOKEN,LAST_WORKED_AT_POI,GOLEM_DETECTED_RECENTLY),List.of());
    }

    @Override public void die(DamageSource source){
        boolean wasDead=dead;
        super.die(source);
        if(wasDead||!dead||!(level() instanceof ServerLevel world))return;
        release(world,HOME);
        release(world,JOB_SITE);
        release(world,POTENTIAL_JOB_SITE);
        release(world,MEETING_POINT);
    }
    private void release(ServerLevel world,MemoryModuleType<GlobalPos> memory){
        var at=getBrain().getMemory(memory).orElse(null);
        if(at==null)return;
        var target=world.getServer().getLevel(at.dimension());
        if(target==null)return;
        var poi=target.getPoiManager();
        if(poi.exists(at.pos(),type->memory==HOME?type.is(PoiTypes.HOME):
            memory==MEETING_POINT?type.is(PoiTypes.MEETING):
            memory==POTENTIAL_JOB_SITE?type.is(net.minecraft.tags.PoiTypeTags.ACQUIRABLE_JOB_SITE):
            getVillagerData().getProfession().heldJobSite().test(type)))
            poi.release(at.pos());
    }

    @Override public void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);
        tag.merge(legacy);
        tag.put("VillagerData",VillagerData.CODEC.encodeStart(NbtOps.INSTANCE,getVillagerData()).result().orElseThrow());
        tag.putInt("Xp",experience);
        // A private handover receipt refers to a particular slot. Preserve
        // holes and separate stacks while keeping the old Inventory list.
        var items=new ListTag();
        for(int i=0;i<inventory.getContainerSize();i++){
            var stack=inventory.getItem(i);
            if(stack.isEmpty())continue;
            var item=stack.save(new CompoundTag());
            item.putByte("Slot",(byte)i);
            items.add(item);
        }
        tag.put("Inventory",items);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);
        for(String key:LEGACY){
            if(tag.contains(key))legacy.put(key,tag.get(key).copy());
            else legacy.remove(key);
        }
        if(tag.contains("VillagerData",Tag.TAG_COMPOUND))
            VillagerData.CODEC.parse(NbtOps.INSTANCE,tag.getCompound("VillagerData")).result().ifPresent(this::setVillagerData);
        experience=tag.getInt("Xp");
        inventory.clearContent();
        var items=tag.getList("Inventory",Tag.TAG_COMPOUND);
        for(int i=0;i<items.size();i++){
            var item=items.getCompound(i);
            int slot=item.contains("Slot")?item.getByte("Slot")&255:i;
            if(slot<inventory.getContainerSize())inventory.setItem(slot,ItemStack.of(item));
        }
    }
}
