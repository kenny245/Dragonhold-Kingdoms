package realm.kingdoms;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.*;
import java.io.*;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.*;
import net.minecraftforge.registries.ForgeRegistries;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.GuardOrder.Job.*;
import static realm.kingdoms.Justice.*;

final class Scenario {
    static final Place capital=new Place(3,1,0,0,"寒枝堡");
    static final Place village=new Place(4,1,192,24,"松脂村");
    static final Place port=new Place(15,5,380,44,"碧潮港");
    final ServerLevel w;
    final GameTestServer server;
    final java.lang.reflect.Field gameTick;
    final Traveller hero;
    static final int Y=10;
    final List<Entity> made=new ArrayList<>();
    Watch watch;
    Court c;Justice law;
    int checks;
    class Traveller extends FakePlayer {
        List<String> messages=new ArrayList<>();
        MerchantOffers received;
        Traveller(){super(Scenario.this.w,new GameProfile(new UUID(45,781),"CourtGuest"));}
        // Forge's workbench player normally reports the origin irrespective of movement.
        @Override public net.minecraft.world.phys.Vec3 position(){return new net.minecraft.world.phys.Vec3(getX(),getY(),getZ());}
        @Override public BlockPos blockPosition(){return BlockPos.containing(getX(),getY(),getZ());}
        int enforcementAttempts;
        @Override public boolean hurt(DamageSource src,float amount){
            if(Human.guard(src.getEntity())&&amount>0)enforcementAttempts++;
            return super.hurt(src,amount);
        }
        @Override public boolean isInvulnerableTo(DamageSource d){return false;}
        @Override public void displayClientMessage(Component message,boolean status){if(messages!=null)messages.add(message.getString());}
        @Override public void sendMerchantOffers(int id,MerchantOffers offers,int rank,int xp,boolean show,boolean restock){
            FriendlyByteBuf b=new FriendlyByteBuf(Unpooled.buffer());
            try{offers.writeToStream(b);received=MerchantOffers.createFromStream(b);}
            finally{b.release();}
        }
    }
    Scenario(GameTestServer server,ServerLevel world)throws Exception{
        this.w=world;this.server=server;
        gameTick=net.minecraft.server.MinecraftServer.class.getDeclaredField("f_129766_");gameTick.setAccessible(true);
        for(int x=-3;x<=5;x++)for(int z=-3;z<=3;z++)w.getChunk(x,z);
        for(int x=-29;x<=66;x++)for(int z=-20;z<=23;z++)w.setBlock(new BlockPos(x,Y-1,z),Blocks.STONE_BRICKS.defaultBlockState(),2);
        hero=new Traveller();hero.moveTo(.5,Y,.5,0,0);
        w.addNewPlayer(hero);
        ok(w.players().contains(hero)&&Court.actual(hero),"spawned survival player");
        ok(Watch.loaded(w,hero.blockPosition(),10),"arena loaded");
        say("Player and town arena ready");
    }
    void ok(boolean b,String s){
        checks++;
        if(!b)throw new AssertionError(s+" at "+w.getGameTime());
    }
    void join()throws Exception{
        var cons=Watch.class.getDeclaredConstructor(ServerLevel.class);
        cons.setAccessible(true);
        watch=cons.newInstance(w);
        var field=Watch.class.getDeclaredField("live");
        field.setAccessible(true);field.set(null,watch);
        c=watch.court;law=c.law;
        c.map.sites.clear();
        for(var place:List.of(capital,village,port)){
            c.map.sites.put(place.key(),place);c.map.established.add(place.key());c.map.radii.put(place.key(),24);
        }
        ok(Watch.court(w)==c,"fixture registered");
    }
    void reset()throws Exception{
        if(hero.containerMenu!=hero.inventoryMenu)hero.closeContainer();
        for(var e:made)if(!e.isRemoved())e.discard();
        made.clear();
        if(c!=null){c.market.clear();c.book.law=new Justice();}
        join();pos(0,0);hero.setShiftKeyDown(false);
        hero.getInventory().clearContent();hero.received=null;
        hero.messages.clear();tableTime(10500);
        wall(false);
    }
    void wall(boolean exists){
        for(int z=-7;z<=7;z++)for(int h=0;h<4;h++)
            w.setBlock(new BlockPos(4,Y+h,z),(exists?Blocks.STONE:Blocks.AIR).defaultBlockState(),2);
    }
    void tableTime(long tick){
        // Vanilla goal selectors alternate by (server tick + entity id), NOT world time.
        // Drive both clocks in this synchronous, isolated GameTest fixture.
        try{gameTick.setInt(server,(int)tick);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        ((ServerLevelData)w.getLevelData()).setGameTime(tick);
        for(Entity x:made)if(x instanceof Mob e)e.getSensing().tick();
    }
    void pos(int x,int z){hero.moveTo(x+.5,Y,z+.5,90,0);}
    void after(int dt){
        tableTime(w.getGameTime()+dt);
        c.step();
    }
    <T extends LivingEntity>T add(EntityType<T> type,int x,int z){return add(type,x,z,null);}
    <T extends LivingEntity>T add(EntityType<T> type,int x,int z,UUID identity){
        T entity=type.create(w);
        if(identity!=null)entity.setUUID(identity);
        entity.moveTo(x+.5,Y,z+.5,45,0);
        if(entity instanceof Human h){
            h.setVillagerData(h.getVillagerData().setProfession(VillagerProfession.FARMER));
            h.setVillagerXp(5);
        }else if(entity instanceof Villager v){
            v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.FARMER));
            v.setVillagerXp(5);
        }
        ok(w.addFreshEntity(entity),"spawn "+type);
        made.add(entity);return entity;
    }
    Human guard(int h,int role,int slot,int x,int z){
        var from=new BlockPos(x,Y,z);
        if(!watch.spawn(h,role,slot,from,from.offset(0,0,3),slot>=10000))throw new AssertionError("watch spawn");
        var r=watch.active.get(slot);made.add(r);return r;
    }
    Human scout(int x,int z,int h){
        var unit=Human.create(w);
        unit.hire(h,Human.SCOUT,1,new BlockPos(x,Y,z));
        ok(w.addFreshEntity(unit),"scout");made.add(unit);return unit;
    }
    void hit(LivingEntity target,float dmg){
        target.invulnerableTime=0;
        ok(target.hurt(hero.damageSources().playerAttack(hero),dmg),"player damage "+target.getName().getString());
    }
    void act(LivingEntity v,float harm){hit(v,harm);after(0);}
    void save()throws Exception{
        var raw=c.book.save(new CompoundTag());
        var buffer=new ByteArrayOutputStream();
        NbtIo.writeCompressed(raw,buffer);
        var back=CourtBook.load(NbtIo.readCompressed(new ByteArrayInputStream(buffer.toByteArray())));
        c.book.law=back.law;
        // Entity streaming recreates the watch. Reload the actual compressed court NBT.
        for(var r:watch.active.values())r.discard();
        join();
    }
    void checkAll()throws Exception{
        reset();
        var v=add(EntityType.VILLAGER,1,1);
        var r=guard(1,Human.GUARD,20,5,1);
        ok(c.map.home(v)==capital&&c.map.home(r)==capital,"jurisdiction");
        act(v,2);
        ok(law.peek(hero.getUUID(),1)!=null,"real event captured");
        ok(law.peek(hero.getUUID(),1).violent==0&&r.getTarget()==null,"warning is not a fight");
        ok(c.response.frightened(v,capital),"retreat");
        after(20);act(v,2);
        ok(r.getTarget()==hero,"immediate intervention");
        say("damage and warning pass");
        more();
        say("World integration asserts "+checks);
    }
    int failures=0;
    interface Suite {void proceed() throws Exception;}
    void attempt(String desc,Suite test){
        try{test.proceed();}catch(Throwable e){failures++;say(desc+" test failure: "+e);e.printStackTrace();}
    }
    void visibility()throws Exception{
        reset();
        wall(true);
        var v=add(EntityType.VILLAGER,1,1);
        var r=guard(1,Human.GUARD,20,7,0);
        ok(!r.hasLineOfSight(hero)&&!r.hasLineOfSight(v),"real full-block occlusion");
        act(v,7);
        ok(r.order.job==INQUIRE&&r.getTarget()==null,"sound alone sends an inquiry");
        ok(law.peek(hero.getUUID(),1)==null,"survivor not yet interviewed");
        var fixed=r.order.aim;
        pos(-8,1);after(10);
        ok(r.order.aim.equals(fixed)&&!r.canAttack(hero)&&r.order.target==null,"no position through wall");
        wall(false);after(10);
        ok(r.getTarget()==null,"seeing player later is not evidence");
        r.moveTo(2.5,Y,2.5,0,0);
        after(10);after(5);
        ok(r.getTarget()==hero,"officer receives eyewitness testimony");
        BlockPos last=r.order.aim;
        wall(true);r.moveTo(7.5,Y,.5,0,0);pos(-14,2);after(5);
        ok(r.getTarget()==null&&r.order.job==SEARCH&&r.order.aim.equals(last),"break contact at last observed point");
        pos(-17,-2);after(20);
        ok(r.order.aim.equals(last)&&!r.canAttack(hero),"no invisible breadcrumb");
        after(300);r.order.move(r);
        ok(r.order.job==WITHDRAW||r.order.job==POST,"returns to post");
        say("occlusion, interview, search and withdrawal pass");
    }
    void lonely()throws Exception{
        reset();
        pos(48,4);
        var alone=scout(49,4,1);
        act(alone,80);
        ok(!alone.isAlive(),"instant kill of scout");
        ok(law.runners.isEmpty()&&law.peek(hero.getUUID(),1)==null,"no witness no charge");
        after(1900);c.book.review(c.time());
        ok(c.book.bulletin.contains("失联"),"missing person only");
        pos(0,1);
        var gate=guard(1,1,20,2,0);
        after(5);
        ok(gate.getTarget()==null,"unmolested visitor");
        reset();pos(48,4);
        var victim=scout(49,4,1);
        var courier=scout(50,4,1);
        say("field sight "+Court.sees(courier,hero,34)+" "+Court.sees(courier,victim,27)+" around "+w.getEntitiesOfClass(LivingEntity.class,victim.getBoundingBox().inflate(12)).size()+" membership "+c.map.home(courier));
        act(victim,90);
        say("reports "+law.waiting(hero.getUUID(),1)+" carrier "+law.knownCourier(courier.getUUID())+" anonymous="+c.book.missing[1]+" clerk="+law.peek(hero.getUUID(),1)+" scene="+c.response.alarms.size());
        ok(law.waiting(hero.getUUID(),1)==1&&law.knownCourier(courier.getUUID()),"survivor in transit");
        long arrival=law.firstReport(hero.getUUID(),1);
        save();
        pos(0,0);gate=guard(1,1,20,3,0);after(100);
        ok(gate.getTarget()==null&&!gate.canAttack(hero),"first return before courier");
        say("first entry at "+c.time()+" / courier "+arrival+" target=none");
        tableTime((arrival+4)/5*5);c.step();
        ok(gate.getTarget()==hero&&gate.canAttack(hero),"second return after courier");
        ok(law.grade(hero.getUUID(),1,4,c.time())==CLEAR&&law.peek(hero.getUUID(),5)==null,"no instantaneous realm or foreign knowledge");
        say("second entry at "+c.time()+" after message target=recognised");
        save();
        gate=guard(1,1,20,2,1);
        after(5);
        ok(gate.getTarget()==hero,"new sentry remembers via sealed warrant");
        after(5000);
        ok(law.grade(hero.getUUID(),1,4,c.time())==WANTED&&law.peek(hero.getUUID(),1).dead==1,"cross-town dispatch still one death");
        reset();
        pos(48,4);
        var relay=scout(50,4,1);
        act(scout(49,4,1),70);after(5);
        relay.hurt(relay.damageSources().fellOutOfWorld(),100);
        after(5);after(1200);
        ok(law.peek(hero.getUUID(),1)==null&&law.runners.isEmpty(),"dead witness never delivers");
        say("scout, two returns, relay loss and reload pass");
    }
    void assault()throws Exception{
        reset();
        var child=add(EntityType.VILLAGER,1,-2);child.setBaby(true);
        var a=add(EntityType.VILLAGER,1,1);
        var b=add(EntityType.VILLAGER,-1,2);
        var d=add(EntityType.VILLAGER,-1,1);
        var r=guard(1,1,20,7,0);
        var cpt=guard(1,0,21,14,0);
        var bow=guard(1,2,22,9,-1);
        var patrol=guard(1,1,10007,27,-2);
        var foe=add(EntityType.ZOMBIE,-2,1);
        var rival=guard(5,1,10024,5,7);
        foe.setTarget(a);
        MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(hero,foe));
        hit(a,1);hit(b,1);hit(d,1);after(0);
        var f=law.peek(hero.getUUID(),1);
        ok(f!=null&&f.violent==0&&r.getTarget()==null,"multiple collateral friends one action");
        after(20);
        MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(hero,b));act(b,1);
        ok(r.getTarget()==hero&&bow.getTarget()==hero&&cpt.order.job==COVER,"roles and reserve");
        ok(child.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET),"children given first refuge");
        ok(patrol.getTarget()==hero,"patrol reinforcement");
        ok(rival.getTarget()!=hero,"foreign troop stays neutral");
        after(15);act(d,65);after(15);act(b,65);
        ok(f.dead==2&&f.debt==2,"two eyewitness killings");
        ok(c.response.sealed(3)&&c.response.unsafe(a.blockPosition()),"town alarm and closure");
        ok(cpt.order.job==COVER&&cpt.getTarget()==null,"cannot lure all garrison");
        after(20);
        pos(39,3);after(5);
        ok(cpt.getTarget()==null&&bow.getTarget()==hero,"guard stays and others follow");
        pos(61,0);after(10);
        ok(r.getTarget()==null,"leash");
        after(1500);
        ok(!c.response.sealed(3)&&!c.response.frightened(a,capital),"town safe again");
        say("single sweep, switched victims, civilians and guard split pass");
    }

    static final int RATE=16;
    MerchantOffer deal(Villager v){
        var o=new MerchantOffer(new ItemStack(Items.EMERALD,RATE),new ItemStack(Items.BREAD,2),8,2,.05f);
        v.getOffers().clear();v.getOffers().add(o);return o;
    }
    PlayerInteractEvent.EntityInteract interact(LivingEntity v){
        var e=new PlayerInteractEvent.EntityInteract(hero,InteractionHand.MAIN_HAND,v);
        MinecraftForge.EVENT_BUS.post(e);
        return e;
    }
    void commerce()throws Exception{
        reset();
        var vendor=add(EntityType.VILLAGER,2,0);var offer=deal(vendor);
        var original=offer.createTag();
        ok(offer instanceof Quote,"live merchant mixin applied");
        var who=hero.getUUID();
        law.help(who,1,UUID.randomUUID(),Help.DRAGON,c.time(),c);
        law.help(who,1,UUID.randomUUID(),Help.DEFENCE,c.time(),c);
        ok(law.peek(who,1).trade(3,c.time())==-12,"standing");
        ok(!interact(vendor).isCanceled(),"pleased merchant available");
        vendor.setTradingPlayer(hero);
        vendor.openTradingScreen(hero,vendor.getDisplayName(),1);
        ok(hero.containerMenu instanceof MerchantMenu,"actual trade menu");
        ok(offer.getCostA().getCount()==14,"discount on server");
        ok(hero.received!=null&&hero.received.get(0).getCostA().getCount()==14,"discount on client packet");
        ok(offer.createTag().equals(original),"quote does not leak to saved NBT");
        var coins=new ItemStack(Items.EMERALD,14);
        ok(offer.take(coins,ItemStack.EMPTY)&&coins.isEmpty(),"actual discounted cost");
        hero.closeContainer();
        ok(offer.getCostA().getCount()==RATE&&offer.getSpecialPriceDiff()==0,"reset on menu close");
        reset();
        vendor=add(EntityType.VILLAGER,2,0);offer=deal(vendor);
        var t=new Testimony(who,capital,1,1,"商人",c.time()).add(false,true,false,true);
        t.tell(new UUID(5,1),true);
        law.report(t,capital,true,c.map.sites.values(),c);
        ok(interact(vendor).isCanceled(),"refusal during active trouble");
        after(1810);
        ok(!interact(vendor).isCanceled(),"trade resumes once cooled");
        vendor.setTradingPlayer(hero);vendor.openTradingScreen(hero,vendor.getDisplayName(),1);
        ok(offer.getCostA().getCount()>RATE,"surcharge on return");
        ok(hero.received.get(0).getCostA().getCount()==offer.getCostA().getCount(),"client surcharge parity");
        act(vendor,1);
        ok(hero.containerMenu==hero.inventoryMenu&&offer.getCostA().getCount()==RATE,"interrupted menu restores price");
        say("real merchant screen packets, adjusted transaction, refusal, recovery, NBT pass");
    }
    void agency()throws Exception{
        reset();
        var enemy=guard(Crown.WOLVES,1,10553,5,0);
        var peace=guard(1,1,20,8,0);
        var allied=add(EntityType.VILLAGER,1,1);
        var dog=add(EntityType.WOLF,1,-1);dog.tame(hero);
        ok(!peace.opponent(dog)&&!peace.opponent(allied)&&!peace.opponent(hero),"domestic allies protected");
        act(enemy,89);
        ok(law.peek(hero.getUUID(),1)==null&&law.peek(hero.getUUID(),Crown.WOLVES)==null,"defeating wolves is never a crime");
        var z=add(EntityType.ZOMBIE,0,3);
        z.setTarget(allied);allied.hurt(z.damageSources().mobAttack(z),5);after(5);
        ok(law.peek(hero.getUUID(),1)==null,"nearby casualty is not guilt");
        act(z,90);
        ok(law.peek(hero.getUUID(),1).standing(c.time())>0,"defence reward");
        int credit=law.peek(hero.getUUID(),1).goodDeeds;
        var bystander=add(EntityType.ZOMBIE,-1,-2);act(bystander,100);
        ok(law.peek(hero.getUUID(),1).goodDeeds==credit,"no credit for unrelated kill");
        after(100);
        hero.setShiftKeyDown(true);
        hero.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BREAD,3));
        ok(interact(allied).isCanceled()&&allied.getHealth()==allied.getMaxHealth()&&hero.getMainHandItem().getCount()==2,"feed wounded resident");
        ok(law.peek(hero.getUUID(),1).goodDeeds>credit,"earned caretaker credit");
        reset();
        var defending=guard(1,1,22,1,0);
        var invading=guard(2,1,10039,1,3);
        invading.setTarget(defending);
        defending.hurt(invading.damageSources().mobAttack(invading),5);after(5);
        act(invading,130);
        ok(law.peek(hero.getUUID(),2)==null,"war aid not murder");
        ok(law.peek(hero.getUUID(),1)!=null&&law.peek(hero.getUUID(),1).standing(c.time())>0,"war aid rewarded");
        reset();
        var target=add(EntityType.VILLAGER,2,0);guard(1,2,20,4,0);
        target.hurt(hero.damageSources().thorns(hero),5);after(5);
        ok(law.peek(hero.getUUID(),1)==null,"reflected damage not assault");
        var shot=new Arrow(w,hero);
        target.invulnerableTime=0;
        target.hurt(shot.damageSources().arrow(shot,hero),80);
        after(0);
        ok(law.grade(hero.getUUID(),1,3,c.time())==WANTED,"player-owned projectile attributed");
        say("source attribution, wolves, pets, care, monster and war aid pass");
    }
    void dragon()throws Exception{
        if(!Boolean.getBoolean("check.ice"))return;
        reset();
        var dr=ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation.tryParse("iceandfire:fire_dragon"));
        ok(dr!=null,"Ice and Fire is loaded");
        var d=(Mob)dr.create(w);d.setNoAi(true);d.moveTo(4.5,Y,3.5,0,0);
        w.addFreshEntity(d);made.add(d);
        var soldier=guard(1,1,20,4,0);
        var casualty=add(EntityType.VILLAGER,2,0);
        ok(Court.wildDragon(d)&&soldier.canAttack(d),"wild dragon is a threat before it strikes");
        casualty.hurt(d.damageSources().mobAttack(d),5);after(0);
        ok(law.peek(hero.getUUID(),1)==null,"not accused of dragon damage");
        d.setHealth(4);act(d,1000);
        ok(law.peek(hero.getUUID(),1)!=null&&law.peek(hero.getUUID(),1).esteem==18,"award for threat to residents");
        var t=(TamableAnimal)dr.create(w);t.tame(hero);
        ok(!Court.wildDragon(t)&&!soldier.canAttack(t),"tame dragon excluded");
        say("Ice and Fire live dragon validation pass");
    }

    void aftermath()throws Exception{
        reset();
        var heroId=hero.getUUID();
        var g=guard(1,Human.GUARD,20,5,1);
        var shop=add(EntityType.VILLAGER,1,0);
        deal(shop);
        var old=shop.getPlayerReputation(hero);
        act(shop,1);
        ok(shop.getPlayerReputation(hero)==old,"no duplicate punishment through vanilla gossip");
        ok(interact(shop).isCanceled(),"frightened victim declines immediately");
        after(300);
        ok(g.getTarget()==null&&!interact(shop).isCanceled(),"stopping ends minor alarm");
        act(add(EntityType.VILLAGER,0,2),100);
        after(20);act(add(EntityType.VILLAGER,0,2),100);
        ok(c.law.peek(heroId,1).debt==2,"two grave counts");
        watch.postBudget=3;
        w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
        c.response.second();
        ok(watch.active.size()==1,"doMobSpawning false respected");
        w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,server);
        say("call check "+watch.wildEnabled()+" difficulty="+w.getDifficulty()+" mobspawns="+w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)+" job="+g.order.job+" observer="+g.order.enforcing(hero)+" aware="+Court.sees(g,hero,31)+" standing="+law.grade(heroId,1,3,c.time()));
        c.response.second();
        long parties=watch.active.values().stream().filter(x->x.order.troop).count();
        ok(parties>0&&parties<=3,"limited expedition");
        for(var x:watch.active.values())if(x.order.troop)made.add(x);
        watch.postBudget=3;c.response.second();
        ok(watch.active.size()==1+parties,"no second party");
        var snapshot=Reputation.make(c,hero);
        ok(snapshot.rows().get(1).rank().equals("通缉")&&snapshot.rows().get(1).towns().size()==2,"town-by-town danger");
        ok(!snapshot.rows().get(1).history().isEmpty(),"readable history");
        FriendlyByteBuf buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            snapshot.write(buf);
            int size=buf.readableBytes();ok(size<24000,"bounded personal payload");
            ok(snapshot.equals(Reputation.read(buf))&&buf.readableBytes()==0,"network roundtrip");
            say("news packet "+size+" bytes on local fixture");
        }finally{buf.release();}
        hero.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.EMERALD,23));
        c.relief(hero,1);
        ok(hero.getMainHandItem().getCount()==23,"do not charge in combat");
        after(3200);c.relief(hero,1);
        ok(hero.getMainHandItem().getCount()==23&&c.response.inCombat(hero),"no settlement under direct pursuit");
        pos(-57,-10);after(40);
        c.relief(hero,1);
        ok(hero.getMainHandItem().getCount()==23&&law.peek(heroId,1).debt==2,"cannot settle outside a peaceful town");
        pos(port.x(),port.z());after(40);
        c.relief(hero,1);
        ok(hero.getMainHandItem().getCount()==11&&law.peek(heroId,1).debt==1,"two counts cost twelve emeralds at a neutral port");
        c.relief(hero,1);ok(hero.getMainHandItem().getCount()==11,"no replay");
        after(1300);
        hero.getMainHandItem().setCount(7);
        ItemStack heirloom=new ItemStack(Items.EMERALD,3);heirloom.setHoverName(Component.literal("family keepsake"));
        hero.getInventory().items.set(2,heirloom);
        c.relief(hero,1);ok(hero.getMainHandItem().getCount()==7&&heirloom.getCount()==3,"insufficient clean funds");
        hero.getInventory().items.set(3,new ItemStack(Items.EMERALD,2));
        c.relief(hero,1);
        ok(hero.getInventory().items.get(3).getCount()==1&&heirloom.getCount()==3&&law.peek(heroId,1).debt==0,"pardon and tagged items intact");
        pos(0,0);after(30);
        ok(g.getTarget()==null&&!interact(shop).isCanceled(),"trade and normal patrol recover");
        say("party, guarded deductions, NBT and recovery pass");
    }
    void edgeCases()throws Exception{
        reset();
        var v=add(EntityType.VILLAGER,2,0);
        var r=guard(1,1,20,7,0);
        v.setInvulnerable(true);
        v.hurt(hero.damageSources().playerAttack(hero),99);
        after(5);ok(law.peek(hero.getUUID(),1)==null,"invulnerable impact no crime");
        v.setInvulnerable(false);
        act(v,1);
        after(20);
        wall(true);
        v.moveTo(28.5,Y,12.5,0,0);
        var witnessFree=add(EntityType.VILLAGER,1,-1);
        act(witnessFree,70);
        wall(false);after(10);
        ok(law.peek(hero.getUUID(),1).dead==0&&law.peek(hero.getUUID(),1).debt==0,"anonymous murder cannot borrow previous evidence");
        ok(r.getTarget()==null,"no hostile target borrowed from older warning");
        reset();
        c.map.sites.put(6,new Place(6,2,133,22,"星钟城"));
        var ret=guard(2,1,10011,3,2);
        var other=guard(2,2,10012,6,1);
        hero.invulnerableTime=0;
        MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingDamageEvent(hero,ret.damageSources().mobAttack(ret),3));
        act(ret,2);after(10);
        ok(law.peek(hero.getUUID(),2)==null&&!other.opponent(hero),"proportionate self-defence");
        act(ret,60);after(10);
        ok(law.peek(hero.getUUID(),2)==null&&law.waiting(hero.getUUID(),2)==1&&law.knownCourier(other.getUUID()),
            "the surviving patrol carries the account of fatal retaliation");
        long arrival=law.firstReport(hero.getUUID(),2);
        tableTime((arrival+4)/5*5);c.step();
        var response=law.peek(hero.getUUID(),2);
        ok(response!=null&&response.debt==1&&law.grade(hero.getUUID(),2,6,c.time())==WANTED,
            "a witnessed fatal retaliation is prosecuted when the message arrives");
        reset();
        var outsider=add(EntityType.VILLAGER,50,0);
        act(outsider,8);
        ok(law.peek(hero.getUUID(),1)==null,"unaffiliated vanilla village unaffected");
        reset();
        var wolf=guard(Crown.WOLVES,1,10099,0,0);
        pos(501,5);
        ok(wolf.opponent(hero),"wolves retain wild hostility");
        pos(0,0);
        ok(!wolf.opponent(hero),"safe palace zone");
        say("occluded witness, independent villagers, no nearby auto-blame pass");
    }
    void runKing()throws Exception{
        reset();
        var home=new Place(0,0,0,0,"王城");
        c.map.sites.remove(3);c.map.sites.put(0,home);c.map.established.add(0);
        c.map.radii.put(0,70);c.book.ruler=hero.getUUID();
        var a=guard(0,1,0,6,1);
        var b=guard(0,0,1,18,1);
        var v=add(EntityType.VILLAGER,1,2);
        ok(c.map.home(v)==null,"an unbuilt meeting point cannot claim a native villager");
        FrontierWorld.put(watch,"marked",true);
        ok(c.map.home(v)==home,"villager in the marked capital");
        act(v,1);
        ok(hero.messages.stream().anyMatch(s->s.contains("陛下"))&&c.loyalty()==72,"royal warning");
        after(20);act(v,1);ok(a.getTarget()==hero&&b.getTarget()==null,"guard intercedes without mass attack");
        for(int i=0;i<3;i++){after(20);act(add(EntityType.VILLAGER,2,0),90);}
        var king=c.sovereign();
        ok(king.riotAt>c.time()&&!c.rebellion(),"official warning before uprising");
        pos(-24,2);after(1560);
        ok(c.loyalty()<22,"guard disaffection");
        after(2300);ok(c.rebellion()&&a.getTarget()==hero,"formal uprising");
        pos(-45,-2);after(350);
        hero.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.EMERALD,36));
        for(int left:new int[]{20,8,0}){
            c.relief(hero,0);
            ok(hero.getMainHandItem().getCount()==left,"uprising payments 16 + 12 + 8, remaining "+left);
            after(1300);
        }
        ok(!c.rebellion()&&c.loyalty()>=40&&king.debt==0,"royal reconciliation");
        say("royal tolerance, guards, revolt and peace pass");
    }

    void walking()throws Exception{
        reset();
        var r=guard(1,1,20,13,0);
        var v=add(EntityType.VILLAGER,1,1);
        act(v,7);
        int attacks=hero.enforcementAttempts;
        double before=r.distanceToSqr(hero);
        for(int i=0;i<86;i++){
            after(1);w.tickNonPassenger(r);w.tickNonPassenger(v);
            if(i==45||i==85){
              say("AI "+r.tickCount+" at="+r.position()+" start="+r.start+" order="+r.order.job+" hp="+hero.getHealth()+
                " target="+(r.getTarget()==hero)+" attackable="+r.canAttack(hero)+" idle="+r.idle+
                " path="+r.getNavigation().getTargetPos()+" done="+r.getNavigation().isDone()+" goal="+r.getMoveControl().getWantedX()+
                " vel="+r.getDeltaMovement()+" ai="+r.isEffectiveAi()+" onGround="+r.onGround());
            }
        }
        say("AI approach "+Math.sqrt(before)+" -> "+r.distanceTo(hero)+" shelter move "+Math.sqrt(v.distanceToSqr(1.5,Y,1.5)));
        if(r.distanceToSqr(hero)>=before*.55){
          say("failed movement test y="+hero.getY()+" player="+hero.position()+" ai="+r.isEffectiveAi()+" sight="+r.hasLineOfSight(hero)+" nav.can="+r.getNavigation().createPath(hero,0));
          for(var field:Mob.class.getDeclaredFields())if(field.getType()==net.minecraft.world.entity.ai.goal.GoalSelector.class){
            field.setAccessible(true);var gs=(net.minecraft.world.entity.ai.goal.GoalSelector)field.get(r);
            for(var wrapped:gs.getAvailableGoals())say("Goal "+wrapped.getGoal().getClass()+" "+wrapped.isRunning()+" "+wrapped.canUse());
          }
        }
        ok(r.distanceToSqr(hero)<before*.55,"guard closes distance under real goal ticks");
        ok(hero.enforcementAttempts>attacks,"vanilla melee goal actually intervenes");
        int engaged=hero.enforcementAttempts;
        ok(v.distanceToSqr(1.5,Y,1.5)>4,"victim physically moves");
        pos(-6,0);r.moveTo(7.5,Y,.5,0,0);
        wall(true);after(4);
        ok(r.order.job==SEARCH&&r.getTarget()==null,"search if sight is lost");
        var focus=r.order.aim;
        pos(-14,-9);
        for(int i=0;i<37;i++){after(1);w.tickNonPassenger(r);}
        ok(r.getTarget()==null&&r.order.aim.equals(focus),"static search after 37 real AI ticks");
        ok(hero.enforcementAttempts==engaged&&!r.doHurtTarget(hero),"no attack on an occluded player");
        wall(false);pos(-58,20);
        for(int i=0;i<680;i++){after(1);w.tickNonPassenger(r);}
        say("After patrol "+r.order.job+" at="+r.position()+" aim="+r.order.aim+" home="+r.start+" path "+r.getNavigation().getTargetPos()+" done="+r.getNavigation().isDone()+" sees="+Court.sees(r,hero,31));
        ok(r.order.job==POST&&!r.opponent(hero)&&r.start.distToCenterSqr(r.position())<45,"actually returns to garrison");
        reset();
        var courier=scout(55,0,1);
        var fallen=scout(54,1,1);
        pos(53,0);act(fallen,70);
        double begin=courier.getX();
        for(int i=0;i<100;i++){after(1);w.tickNonPassenger(courier);}
        say("courier X "+begin+" -> "+courier.getX());
        ok(courier.isAlive()&&courier.getX()<begin-1&&law.peek(hero.getUUID(),1)==null,"visible runner moves in direction of town before report");
        say("movement and withdrawal pass");
    }
    void cover()throws Exception{
        reset();
        var archer=guard(1,Human.RANGER,20,10,0);
        var friend=add(EntityType.VILLAGER,5,0);
        var witness=add(EntityType.VILLAGER,1,2);
        act(witness,70);
        var shoot=Class.forName("realm.kingdoms.Human$Shoot");
        var cons=shoot.getDeclaredConstructor(Human.class);
        cons.setAccessible(true);
        var lane=shoot.getDeclaredMethod("lane",LivingEntity.class);lane.setAccessible(true);
        var controller=cons.newInstance(archer);
        ok(!(Boolean)lane.invoke(controller,hero),"bystander in lane");
        float old=friend.getHealth();
        var arrow=new Human.WatchArrow(w,archer);
        arrow.onHitEntity(new net.minecraft.world.phys.EntityHitResult(friend));
        ok(arrow.isRemoved()&&friend.getHealth()==old,"no collateral damage");
        friend.moveTo(5.5,Y,5.5,0,0);
        ok((Boolean)lane.invoke(controller,hero),"lane opens");
        reset();
        var brave=guard(1,Human.GUARD,20,22,0);
        var foe=add(EntityType.ZOMBIE,1,1);
        MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingDamageEvent(hero,foe.damageSources().mobAttack(foe),3));
        ok(brave.getTarget()==null,"ordinary travellers have ordinary patrol radius");
        law.help(hero.getUUID(),1,UUID.randomUUID(),Help.DRAGON,c.time(),c);
        law.help(hero.getUUID(),1,UUID.randomUUID(),Help.DEFENCE,c.time(),c);
        MinecraftForge.EVENT_BUS.post(new net.minecraftforge.event.entity.living.LivingDamageEvent(hero,foe.damageSources().mobAttack(foe),3));
        ok(brave.getTarget()==foe,"defend trusted guests");
        say("guardian lanes and extended aid pass");
    }
    void civilWorks()throws Exception{
        reset();
        var f=new Frontier(watch,w);
        var project=new Expanse.Town();
        project.x=14;project.z=0;project.stage=1;project.y=project.base=Y-1;project.surveyed=true;
        project.id=1;project.builder=project.occupier=1;project.name="Harbor";
        f.sim.towns.clear();f.sim.towns.add(project);
        for(int x=4;x<=24;x++)for(int z=-9;z<=9;z++)w.setBlock(new BlockPos(x,Y-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),2);
        pos(-2,0);
        ok(f.works.safeCell(project),"loaded construction perimeter");
        f.buildNext(c.time());
        ok(project.cursor>0&&!project.frozen,"progressive construction begins "+project.reason);
        var witness=guard(1,1,20,7,0);
        var worker=scout(3,2,1);
        act(worker,6);
        int was=project.cursor;
        for(int i=0;i<45;i++){after(1);f.buildNext(c.time());}
        ok(worker.hiding()&&project.cursor==was,"exposed worker takes cover and construction pauses");
        after(900);
        for(int i=0;i<12;i++){after(1);f.buildNext(c.time());}
        ok(project.cursor>was&&!project.frozen,"project resumes from same work cursor");
        for(var actor:w.getAllEntities())if(Human.crew(actor)&&!made.contains(actor))made.add(actor);
        say("construction pause and resume pass");
    }

    void vanillaAttack()throws Exception{
        reset();
        var friend=add(EntityType.VILLAGER,2,0);
        var soldier=guard(1,1,20,4,1);
        hero.attack(friend);
        after(0);
        ok(friend.getHealth()<friend.getMaxHealth(),"vanilla Player.attack path reached the villager");
        ok(law.peek(hero.getUUID(),1)!=null&&soldier.getTarget()==null,"warning via actual Player.attack");
        var innocent=add(EntityType.VILLAGER,3,1);
        hero.attack(innocent);after(0);
        ok(soldier.getTarget()==hero,"two actual attacks in one tick are not a sweep");
        reset();
        var spectator=add(EntityType.VILLAGER,2,2);var guard=guard(1,1,20,8,3);
        var rogue=add(EntityType.ZOMBIE,3,3);rogue.setTarget(spectator);
        spectator.setHealth(5f);
        MinecraftForge.EVENT_BUS.post(new AttackEntityEvent(hero,rogue));
        act(spectator,1);
        ok(guard.getTarget()==null,"first nonlethal defensive graze of a wounded ally");
        reset();
        var reader=add(EntityType.VILLAGER,1,1);
        var ranger=guard(1,2,20,8,0);
        var counter=guard(1,1,21,8,2);
        act(reader,7);
        ok(ranger.getTarget()==hero,"two eyewitnesses observe one hit");
        var f=law.peek(hero.getUUID(),1);
        ok(f.violent==1,"no double charge from two officers");
        hero.setInvisible(true);after(5);
        ok(counter.getTarget()==null&&ranger.getTarget()==null,"losing visual contact with invisible player");
        hero.setInvisible(false);after(5);
        ok(counter.getTarget()==hero,"recognized upon seeing again");
        hero.setShiftKeyDown(true);hero.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.BREAD,2));
        after(600);
        var before=reader.getHealth();
        interact(reader);
        ok(reader.getHealth()==before&&hero.getMainHandItem().getCount()==2,"no hit-then-feed loop");
        say("real attack path, sweep interference, concealment and care guard pass");
    }
    void stress()throws Exception{
        reset();
        int base=20;
        for(int i=0;i<36;i++){
            guard(1,i%3,i>=20?10400+i:base+i,(i%9)*3-12,(i/9)*4-7);
        }

        for(int i=0;i<84;i++)add(EntityType.VILLAGER,(i%12)-6,(i/12)*2+1);
        for(int i=0;i<12;i++)scout(4+i,4,1);
        ok(watch.active.size()==Watch.MAX,"guard cap");
        long st=System.nanoTime();
        for(int i=0;i<1000;i++)after(1);
        long cost=System.nanoTime()-st;
        var target1=add(EntityType.VILLAGER,2,-2);
        var target2=add(EntityType.VILLAGER,1,-2);
        act(target1,60);act(target2,60);
        int posted=(int)watch.active.values().stream().filter(x->x.order.job==COVER||x.order.postedOnly).count();
        ok(posted>=1,"the reserve is present in a full district");
        int chunks=w.getChunkSource().getLoadedChunksCount();
        long start=System.nanoTime();long[] ticks=new long[900];
        for(int i=0;i<ticks.length;i++){
            long before=System.nanoTime();after(1);if(c.time()%20==0)c.second();ticks[i]=System.nanoTime()-before;
        }
        long elapsed=System.nanoTime()-start;
        Arrays.sort(ticks);
        ok(watch.active.size()<=Watch.MAX&&w.getChunkSource().getLoadedChunksCount()==chunks,"no forced loading or summons above cap");
        say("profile 36 guards/84 living villagers/12 pioneers. quiet 1000="+(cost/1000000)+" ms; alerted 900="+elapsed/1000000+
            " ms, p95="+ticks[855]/1000+" us; chunks unchanged "+chunks);
    }


    void more()throws Exception{attempt("visibility",this::visibility);
        attempt("lonely",this::lonely);
        attempt("commerce",this::commerce);
        attempt("agency",this::agency);
        attempt("assault",this::assault);
        attempt("dragon",this::dragon);
        attempt("aftermath",this::aftermath);
        attempt("edgeCases",this::edgeCases);
        attempt("runKing",this::runKing);
        for(int i=0;i<5;i++)attempt("walking",this::walking);
        attempt("cover",this::cover);
        attempt("civilWorks",this::civilWorks);
        attempt("vanillaAttack",this::vanillaAttack);
        attempt("stress",this::stress);
        ok(failures==0,"failed suites "+failures);}

}
