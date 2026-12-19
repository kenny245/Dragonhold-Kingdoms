package realm.kingdoms;
import net.minecraft.core.*;
import net.minecraft.network.syncher.*;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.pathfinder.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;

/** Surveyors and work crews are short-range representations of a persistent expedition.
 * They never own or withdraw items from a vanilla player inventory. */
public final class Pioneer extends PathfinderMob {
    public static final int SCOUT=0,PORTER=1,CARPENTER=2,MINER=3,FARMHAND=4,LOGGER=5,NOBLE=6,KING=7;
    static final String[] ROLES={"斥候","移民领队","木匠","石工","田工","樵夫","贵族","君主"};
    private static final EntityDataAccessor<Integer> UNIFORM=SynchedEntityData.defineId(Pioneer.class,EntityDataSerializers.INT);
    private BlockPos destination;
    private int pause,refuge;
    private int work;
    int project,journey,traveller=-1;
    int peer;
    long carriage;
    Expanse.LocalLoad assignment; // temporary work order, never the inventory
    int updated;
    private String dispatch="";
    Pioneer(EntityType<? extends Pioneer> type,Level level){
        super(type,level);
        setCanPickUpLoot(false);getNavigation().setCanFloat(true);
        setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE,-1);setPathfindingMalus(BlockPathTypes.DANGER_FIRE,-1);
    }
    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(UNIFORM,0);}
    public int role(){return entityData.get(UNIFORM)&7;}
    public int house(){return entityData.get(UNIFORM)>>3;}
    static AttributeSupplier.Builder attributes(){
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,20).add(Attributes.MOVEMENT_SPEED,.275)
            .add(Attributes.FOLLOW_RANGE,18.0);
    }
    @Override protected void registerGoals(){goalSelector.addGoal(0,new FloatGoal(this));}
    @Override public boolean shouldBeSaved(){return false;}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public boolean removeWhenFarAway(double d){return false;}
    @Override public boolean canBeLeashed(Player player){return false;}
    @Override public boolean isPushable(){return false;}
    @Override protected boolean shouldDropLoot(){return false;}
    @Override public boolean shouldDropExperience(){return false;}
    @Override public Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket(){return NetworkHooks.getEntitySpawningPacket(this);}
    void hire(int crown,int profession,int id,BlockPos spawn){
        entityData.set(UNIFORM,(crown<<3)|profession);
        project=id;
        if(profession==NOBLE||profession==KING)goalSelector.addGoal(1,new LookAtPlayerGoal(this,Player.class,6,1));
        moveTo(spawn.getX()+.5,spawn.getY()+.02,spawn.getZ()+.5,0,0);
        setCustomName(Component.literal(Expanse.flag(crown)+" · "+ROLES[profession]));
        equip(false);
    }
    void equip(boolean carrying){
        Item item=carrying?switch(role()){
            case LOGGER->Items.OAK_LOG;
            case MINER->Items.COBBLESTONE;
            default->Items.WHEAT;
        }:switch(role()){
            case SCOUT->Items.MAP;
            case NOBLE->Items.WRITABLE_BOOK;
            case KING->Items.GOLDEN_APPLE;
            case CARPENTER->Items.OAK_PLANKS;
            case FARMHAND->Items.STONE_HOE;
            case PORTER->Items.CHEST;
            case MINER->Items.IRON_PICKAXE;
            default->Items.IRON_AXE;
        };
        if(!getMainHandItem().is(item)){
            setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(item));setDropChance(EquipmentSlot.MAINHAND,0);
        }
    }
    boolean hiding(){return tickCount<refuge;}
    void hide(BlockPos at,int ticks){
        updated=tickCount;refuge=tickCount+ticks;work=0;
        dispatch="寻找庇护，暂停作业";destination=at.immutable();pause=0;
    }
    void relay(BlockPos destination,String name){
        hide(destination,38);
        dispatch="正在赶往"+name+"报信";
    }
    void work(BlockPos at,String job,boolean swing){
        if(hiding()){updated=tickCount;return;}
        updated=tickCount;dispatch=job;
        destination=at.immutable();
        if(swing){
            work=8;
            if(!swinging)swing(InteractionHand.MAIN_HAND);
        }
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        if(hiding())updated=tickCount;
        if(tickCount-updated>140){discard();return;}
        if(destination==null)return;
        if(work>0)work--;
        double d=destination.distToCenterSqr(position());
        if(d<10*10&&(peer==0||d>=3))getLookControl().setLookAt(destination.getX()+.5,destination.getY()+.7,destination.getZ()+.5,37,30);
        if(--pause>0)return;
        pause=18+getId()%9;
        if(d<3.0){navigation.stop();return;}
        var server=(ServerLevel)level();
        double frac=Math.min(1,12/Math.max(1,Math.sqrt(d)));
        int x=(int)Math.floor(getX()+(destination.getX()+.5-getX())*frac);
        int z=(int)Math.floor(getZ()+(destination.getZ()+.5-getZ())*frac);
        var at=new BlockPos(x,destination.getY(),z);
        if(!Watch.loaded(server,at,11))return;
        int floor=destination.getY();
        if(!Watch.clear(server,at)){
            BlockPos surf=Frontier.ground(server,x,z);
            if(surf!=null&&Math.abs(surf.getY()-getY())<6)floor=surf.getY();
        }
        navigation.moveTo(x+.5,floor,z+.5,hiding()?1.18:role()<=PORTER?1.13:.89);
    }
    @Override protected InteractionResult mobInteract(Player p,InteractionHand hand){
        if(hand!=InteractionHand.MAIN_HAND||!p.getMainHandItem().isEmpty())return InteractionResult.PASS;
        if(role()==NOBLE||role()==KING){
            if(level().isClientSide){
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT,()->()->realm.kingdoms.client.Council.openFor(house(),getUUID()));
                return InteractionResult.SUCCESS;
            }
            if(peer!=0&&p instanceof ServerPlayer viewer){
                Frontier f=Watch.border(viewer.serverLevel());
                if(f!=null)f.audience.speak(viewer,this);
            }
            return InteractionResult.SUCCESS;
        }
        if(!level().isClientSide&&p instanceof ServerPlayer viewer&&journey!=0&&p.isShiftKeyDown()){
            Frontier service=Watch.border(viewer.serverLevel());
            if(service!=null&&service.workers.recover(viewer,this))return InteractionResult.SUCCESS;
        }
        if(!level().isClientSide)p.displayClientMessage(Component.literal("§6"+getName().getString()+"  §f"+dispatch),true);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
