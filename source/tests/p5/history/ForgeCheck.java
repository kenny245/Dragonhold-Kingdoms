package realm.kingdoms;

import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraftforge.event.entity.PlaySoundAtEntityEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraft.world.entity.Mob;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.SharedConstants;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.*;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.server.loading.ServerModLoader;

/** This tiny server suite is compiled separately against each pinned API.
 * It is injected only into quiet.launch's throwaway check.jar. */
public final class ForgeCheck {
    private static final UUID CUSTOMER=new UUID(8113,40051);
    private static final Site SITE=new Site(3,1,-896,131,44,0);
    private static final int SLOT=0;
    private static final String NAME="方晴 · 粮商";
    private static final int FLAGS=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    static void say(String text){System.out.println("CHECK "+text);}
    private final List<SoundEvent> sounds=new ArrayList<>();
    private void listen(PlaySoundAtEntityEvent event){sounds.add(event.getSound());}
    private void voices(Mob keeper,Villager local,boolean modern){
        sounds.clear();
        local.playAmbientSound();
        check(sounds.equals(List.of(SoundEvents.VILLAGER_AMBIENT)),"native ambient control "+sounds);
        sounds.clear();
        keeper.playAmbientSound();
        if(modern){
            check(!keeper.isSilent()&&sounds.isEmpty(),"no idle grunt or blanket mute");
            check(!(keeper instanceof AbstractVillager)&&!(keeper instanceof net.minecraft.world.item.trading.Merchant),
                "no vanilla merchant voice path");
        }else{
            var old=(Villager)keeper;
            old.setTradingPlayer(p);old.playAmbientSound();old.setTradingPlayer(null);
            check(sounds.equals(List.of(SoundEvents.VILLAGER_AMBIENT,SoundEvents.VILLAGER_TRADE)),"old voice control "+sounds);
        }
        say("VOICE native=1 keeper="+sounds.size()+" modern="+modern);
        sounds.clear();
    }
    private final ServerLevel w;
    private final Watch watch;
    private final Buyer p;
    private final Blueprint.Bed place;
    private final BlockPos desk,bed;
    private final Path buyerFile;
    private static final class Buyer extends FakePlayer {
        Buyer(ServerLevel w){super(w,new GameProfile(CUSTOMER,"ArchiveGuest"));}
        @Override public Vec3 position(){return new Vec3(getX(),getY(),getZ());}
        @Override public BlockPos blockPosition(){return new BlockPos(getX(),getY(),getZ());}
        @Override public void displayClientMessage(Component message,boolean status){}
    }
    @SuppressWarnings("unchecked")
    private ForgeCheck(ServerLevel level,Path arena)throws Exception{
        MinecraftForge.EVENT_BUS.addListener(this::listen);
        w=level;buyerFile=arena.resolve("court/data/cp7-buyer.nbt");
        place=Blueprint.forSite(SITE).beds.get(SLOT);
        check(place.job().equals("farmer"),"legacy farmer blueprint");
        desk=SITE.at(place.jobX(),place.floor()+1,place.jobZ());
        bed=SITE.at(place.bedX(),place.floor()+1,place.bedZ());
        check(new ChunkPos(Household.HOUSE).equals(new ChunkPos(desk)),"private and managed sites in one entity chunk");
        Household.load(w);
        p=new Buyer(w);
        if(Files.isRegularFile(buyerFile))p.load(NbtIo.readCompressed(buyerFile.toFile()));
        p.moveTo(desk.getX()+.5,desk.getY(),desk.getZ()+1.5,0,0);w.addNewPlayer(p);
        var factory=Watch.class.getDeclaredConstructor(ServerLevel.class);factory.setAccessible(true);
        watch=factory.newInstance(w);
        var live=Watch.class.getDeclaredField("live");live.setAccessible(true);live.set(null,watch);
        check(watch.court!=null&&watch.book!=null&&Court.actual(p),"real local court");
        // This test supplies a surveyed original village in a blank arena.
        // Only its one household is populated, by Census.house itself.
        watch.chart.sites=List.of(SITE);
        var byChunk=Site.Atlas.class.getDeclaredField("byChunk");byChunk.setAccessible(true);
        ((Map<Long,Site>)byChunk.get(watch.chart)).put(new ChunkPos(desk).toLong(),SITE);
        var map=watch.court.map;
        map.sites.put(SITE.key(),new Justice.Place(SITE.key(),SITE.house(),SITE.x(),SITE.z(),SITE.label()));
        map.radii.put(SITE.key(),SITE.radius()+9);map.established.add(SITE.key());
    }
    private void house(){
        int y=desk.getY()-1;
        for(int x=-922;x<=-915;x++)for(int z=30;z<=42;z++)
            w.setBlock(new BlockPos(x,y,z),Blocks.OAK_PLANKS.defaultBlockState(),FLAGS);
        var mattress=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.EAST);
        w.setBlock(bed.west(),mattress.setValue(BedBlock.PART,BedPart.FOOT),FLAGS);
        w.setBlock(bed,mattress.setValue(BedBlock.PART,BedPart.HEAD),FLAGS);
        w.setBlock(desk,Blocks.COMPOSTER.defaultBlockState(),FLAGS);
        w.setBlock(SITE.at(0,-1,0),Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState(),FLAGS);
        check(Landmarks.house(w,SITE,place)&&watch.landmarks.inspect(SITE).valid(),"workstation, bed and village");
        check(watch.book.house(w,SITE,place,SLOT),"old census household");
    }
    private LivingEntity keeper(){
        var id=watch.book.tenant(SITE,SLOT);
        check(id!=null,"no recorded shopkeeper");
        var body=w.getEntity(id);
        check(body instanceof LivingEntity,"recorded resident did not load "+id);
        if(body instanceof Villager v)
            check(watch.book.residence(v)==SITE.key()&&watch.court.map.localResident(v)==SITE.key(),"known occupant");
        return (LivingEntity)body;
    }
    private void write()throws Exception{
        Household.create(w);
        Household.recover(w);Household.verify(w);
        house();
        // Only the pinned pre-change writer runs this method.
        Villager v=(Villager)keeper();
        v.setNoAi(true);v.setHealth(13);v.setVillagerXp(37);
        v.setCustomName(new TextComponent(NAME));
        v.getInventory().setItem(0,new ItemStack(Items.POTATO,11));
        v.getInventory().setItem(1,new ItemStack(Items.CARROT,7));
        var offer=new MerchantOffer(new ItemStack(Items.WHEAT,19),new ItemStack(Items.EMERALD,2),12,5,.05f);
        v.getOffers().clear();v.getOffers().add(offer);offer.increaseUses();offer.increaseUses();
        p.getInventory().items.set(0,new ItemStack(Mint.SILVER.get()));
        var shop=Commerce.market(w);
        var c=Counters.find(p,desk);
        check(c!=null&&c.merchant()==v&&desk.equals(Counters.assigned(watch,SITE.key(),v)),"old keeper assignment "+c);
        var opened=shop.openResident(p,desk,c);
        check(opened.status()==TradeStatus.OK,"openResident "+opened.status());
        var menu=opened.view();
        int line=-1;
        // Bread is a licensed retail product in all supported writers. The
        // former village-only wheat quote is no longer a farmer entitlement.
        for(int i=0;i<menu.rows().size();i++)if(menu.rows().get(i).id().equals("buy_bread"))line=i;
        check(line>=0,"farmer bread offer "+menu.rows().stream().map(r->r.id()).toList());
        var request=new TradeView.Request(menu.session(),menu.token(),line,2);
        var paid=shop.act(p,request,Counters.find(p,desk));
        check(paid.status()==TradeStatus.BOUGHT,"old sale "+paid.status());
        check(shop.act(p,request,c).status()!=TradeStatus.BOUGHT,"replay was paid twice");
        NbtIo.writeCompressed(p.saveWithoutId(new CompoundTag()),buyerFile.toFile());
        checkReceipt();
        inspect(false);
        watch.book.setDirty();w.getDataStorage().save();
        say("CP7 legacy input created and paid");
    }
    private void inspect(boolean modern)throws Exception{
        var outsider=Household.verify(w);
        check(outsider.getType()==net.minecraft.world.entity.EntityType.VILLAGER&&watch.book.residence(outsider)<0&&
            outsider.getPersistentData().isEmpty(),"unregistered villager was claimed");
        var v=keeper();
        var kind=ForgeRegistries.ENTITIES.getKey(v.getType()).toString();
        check(kind.equals((modern||"archiveWriteHuman".equals(System.getProperty("check.phase")))?"dragonkingdoms:human":"minecraft:villager"),"wrong runtime type "+kind);
        var saved=v.saveWithoutId(new CompoundTag());
        check(v.getHealth()==13&&saved.getInt("Xp")==37&&v.getCustomName()!=null&&NAME.equals(v.getCustomName().getString())&&
            ((VillagerDataHolder)v).getVillagerData().getProfession()==VillagerProfession.FARMER,"identity, health and profession");
        var bag=((InventoryCarrier)v).getInventory();
        check(bag.countItem(Items.POTATO)==11&&bag.countItem(Items.CARROT)==7,"private goods");
        var offers=new MerchantOffers(saved.getCompound("Offers"));
        check(offers.size()==1,"one archived offer");
        var offer=offers.get(0);
        check(offer.getUses()==2&&offer.getMaxUses()==12&&offer.getXp()==5&&offer.getBaseCostA().is(Items.WHEAT)&&
            offer.getBaseCostA().getCount()==19&&offer.getResult().is(Items.EMERALD)&&offer.getResult().getCount()==2,
            "original offer and uses");
        check(v.getBrain().getMemory(MemoryModuleType.HOME).orElseThrow().pos().equals(bed)&&
            v.getBrain().getMemory(MemoryModuleType.JOB_SITE).orElseThrow().pos().equals(desk),"work and home memories");
        voices((Mob)v,outsider,modern);
        if(modern){
            Class.forName("realm.kingdoms.HumanProof").getDeclaredMethod("verify",Watch.class,LivingEntity.class)
                .invoke(null,watch,v);
            check(Collections.disjoint(sounds,List.of(SoundEvents.VILLAGER_AMBIENT,SoundEvents.VILLAGER_YES,
                SoundEvents.VILLAGER_NO,SoundEvents.VILLAGER_TRADE)),"kingdom shop voice "+sounds);
        }
        say("IDENTITY "+v.getUUID()+" "+kind+" site="+SITE.key()+" slot="+v.getPersistentData().getInt("DragonholdHome")+
            " hp=13 xp=37 potatoes=11 carrots=7 uses=2/12 private="+outsider.getUUID()+" xp=23 uses=1");
    }
    private void checkReceipt(){
        var shop=Commerce.market(w);
        check(!shop.book.failed&&shop.book.sequence==1&&shop.book.recent.size()==1,"one market receipt");
        var entry=shop.book.recent.getFirst();
        var tray=new Tray(p);
        check(entry.id()==1&&entry.site()==SITE.key()&&entry.stall()==SLOT&&entry.product().equals("buy_bread")&&
            entry.lots()==2&&entry.units()==6&&entry.debit()==16&&entry.before()==12&&entry.after()==10,
            "old receipt "+entry);
        check(tray.amount(new ItemStack(Items.BREAD))==entry.units()&&tray.total()==100-entry.debit(),"buyer debit and goods");
        say("RECEIPT "+entry+" wallet="+tray.total()+" archive="+TradeBook.EDITION);
    }
    private void reopen(boolean modern)throws Exception{
        Household.recover(w);
        inspect(modern);
        checkReceipt();
        var book=Commerce.market(w).book;
        check(book.recover(p,watch.court)==TradeStatus.OK&&book.recover(p,watch.court)==TradeStatus.OK,
            "idempotent recovery");
        checkReceipt();
        w.getDataStorage().save();
        say("CP7 "+(modern?"upgraded":"matching rollback")+" verified");
    }
    public static void run(){
        try{
            check(Boolean.getBoolean("java.awt.headless")&&Path.of("").toAbsolutePath().equals(Path.of(System.getProperty("check.where"))),"isolated fixture");
            SharedConstants.tryDetectVersion();Bootstrap.bootStrap();Bootstrap.validate();ServerModLoader.load();
            var arena=Path.of(System.getProperty("check.sandbox"));
            var access=LevelStorageSource.createDefault(arena).createAccess("court");
            var packs=new PackRepository(PackType.SERVER_DATA,new ServerPacksSource());
            var batch=List.of(new GameTestBatch("legacy",List.of(new TestFunction("legacy","line","empty",1200,0L,true,h->h.succeed())),null,null));
            var server=GameTestServer.create(Thread.currentThread(),access,packs,batch,new BlockPos(0,6,0));
            check(server.initServer(),"GameTestServer init");
            var fixture=new ForgeCheck(server.overworld(),arena);
            String phase=System.getProperty("check.phase");
            if(phase.startsWith("archiveOutcome")){
                Household.recover(fixture.w);
                Household.verify(fixture.w);
                fixture.checkReceipt();
                Class.forName("realm.kingdoms.Outcome").getDeclaredMethod("inspect",Watch.class,ServerPlayer.class,
                    Path.class,boolean.class).invoke(null,fixture.watch,fixture.p,fixture.buyerFile,!phase.equals("archiveOutcome"));
            }else if(phase.startsWith("archiveWrite"))fixture.write();
            else if(phase.startsWith("archiveP5")||phase.startsWith("archiveRollback"))fixture.reopen(phase.startsWith("archiveP5"));
            else throw new IllegalArgumentException(phase);
            if(phase.equals("archiveP5EntityAgain")){
                Class.forName("realm.kingdoms.HandoverProof").getDeclaredMethod("run",Watch.class,ServerPlayer.class,Class.forName("realm.kingdoms.Human"))
                    .invoke(null,fixture.watch,fixture.p,fixture.keeper());
            }
            server.stopServer();say("FINISHED");System.exit(0);
        }catch(Throwable error){error.printStackTrace();say("FAILED "+error);System.exit(4);}
    }
}
