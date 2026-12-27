package realm.kingdoms;

import java.util.*;
import java.io.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;
import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.ForgeCheck.ok;

/** Real block collision for old counter access and the persistent receipt,
 * plus all rotated static shop/depot pairs. No existing game or user save. */
final class FirstDaysChecks {
    private static void grant(){
        UUID ruler=UUID.randomUUID(),charter=UUID.randomUUID();
        var saved=new CompoundTag();
        var coords=new ListTag();
        for(double v:new double[]{-22.5,72.01,95.5})coords.add(DoubleTag.valueOf(v));
        saved.put("Pos",coords);saved.putString("Dimension","minecraft:overworld");
        saved.putUUID("UUID",ruler);
        var bag=new ListTag();var stack=new CompoundTag();stack.putInt("Count",9);bag.add(stack);
        saved.put("Inventory",bag.copy());
        var receipt=new CompoundTag();receipt.putUUID("DragonholdAccession",charter);
        var tags=new CompoundTag();tags.put("PlayerPersisted",receipt);saved.put("ForgeData",tags);
        ok(Accession.atLanding(saved,new BlockPos(-23,72,95))&&Accession.verifies(saved,ruler,charter,bag),"whole initial receipt");
        ok(!Accession.atLanding(saved,new BlockPos(-23,72,96))&&!Accession.verifies(saved,charter,ruler,bag),"other place or ruler");
        saved.putString("Dimension","minecraft:the_nether");
        ok(!Accession.atLanding(saved,new BlockPos(-23,72,95)),"wrong dimension");
        stack.putInt("Count",18);
        ok(!Accession.verifies(saved,ruler,charter,bag),"partial or doubled supplies");
    }
    private static void plans() throws IOException{
        int checked=0;
        try(var reader=Crown.resource("cities/index.txt")){
            for(String key:reader.lines().toList()){
                var fields=key.split("-");
                int house=Integer.parseInt(fields[0]),kind=Integer.parseInt(fields[1]),variant=fields[2].charAt(0)-64;
                var local=new HashSet<BlockPos>();
                try(var in=new DataInputStream(Crown.class.getResourceAsStream("streets/"+key+".dkr"))){
                    in.skipNBytes(7);
                    int n=in.readUnsignedShort();in.readUnsignedShort();
                    for(int i=0;i<n;i++)local.add(new BlockPos(in.readShort(),in.readShort(),in.readShort()));
                }
                for(int turn=0;turn<4;turn++){
                    var site=new Site(house,kind,1072,75,-1516,turn,variant,true);
                    var city=CityPlan.of(site);
                    var forbidden=new HashSet<BlockPos>();
                    var tenants=new HashSet<Integer>();
                    var first=new HashSet<Integer>();
                    for(var shop:city.shops)tenants.add(city.trader(shop));
                    for(int i=0;i<city.homes.size();i++){
                        int slot=city.homeAt(i);
                        ok(slot>=0&&slot<city.homes.size()&&first.add(slot),"stable housing identity");
                        if(kind==0&&i<tenants.size())ok(tenants.contains(slot),"capital vendors first");
                    }
                    for(var v:local)forbidden.add(site.at(v.getX(),v.getY(),v.getZ()));
                    for(var p:city.points){forbidden.add(p.feet(site));forbidden.add(p.block(site));}
                    for(var b:city.homes)forbidden.add(Counters.job(site,b));
                    for(var p:city.points)if(p.kind().equals("delivery")&&p.phase()==0){
                        var positions=city.depots(p);
                        ok(positions!=null&&positions.length>0,"no safe side for "+key+"/"+p.id());
                        for(var q:positions){
                            var spot=site.at(q[0],q[1],q[2]);
                            ok(spot.closerThan(p.feet(site),4)&&!forbidden.contains(spot),"blocked street "+key+" "+turn);
                            var col=city.column(q[0],q[2]);
                            boolean support=false;
                            for(int i=0;i<col.heights.length;i++){
                                var state=city.palette[col.states[i]];
                                if(col.heights[i]==q[1]-1)
                                    support=state.isFaceSturdy(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,spot.below(),Direction.UP);
                                if(col.heights[i]==q[1]||col.heights[i]==q[1]+1)ok(state.isAir(),"covered depot "+key);
                            }
                            ok(support,"unstable depot "+key+" "+spot);
                        }
                        checked++;
                    }
                }
            }
        }
        ok(checked>=396,"missing delivery markers");
    }
    private static void recovery(ServerLevel w,boolean ice)throws Exception{
        var p=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"Sealed"));
        var who=p.getUUID();var other=UUID.randomUUID();
        var s=new Accession.Session(UUID.randomUUID(),who,null);
        ok(Accession.protects(s,who)&&Accession.protects(s,other),"protect all before signing");
        s.pins.put(who,p.position());s.failed=true;s.ticket=13;s.reminder=9999;
        Accession.reset(w,s,who,true);
        ok(s.player==null&&s.pins.isEmpty()&&!s.failed&&s.ticket==0&&s.reminder==0,"exit relinquishes unsigned charter");
        s.player=who;s.choice=new Expanse.Founding(5,ice?2:0,1,0,1,1);
        s.pins.put(who,p.position());
        Accession.reset(w,s,who,false);
        ok(who.equals(s.player)&&s.pins.isEmpty()&&Accession.protects(s,who)&&!Accession.protects(s,other),"respawn and guest");
        p.moveTo(30.5,66,3.5,25,5);
        var home=new BlockPos(40,66,40);
        p.setRespawnPosition(Level.OVERWORLD,home,73,true,false);
        p.getInventory().setItem(2,new ItemStack(Items.STICK,7));
        var entry=new CompoundTag();entry.putString("Preserve","kept");
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG,entry);
        var before=new Accession.Prior(p);
        var destination=new BlockPos(38,66,3);w.getChunkAt(destination);
        boolean saved=w.noSave;
        try{
            w.noSave=true;
            ok(!Accession.deliver(p,s,destination,90,Accession.egg(s.choice.egg)),"save-off");
            ok(before.equals(new Accession.Prior(p)),"save-off made no edits");
            w.noSave=false;
            // This unregistered player has no file. Force the *real* post-save
            // verification to fail after filling the slots and stamping the bag.
            ok(!Accession.deliver(p,s,destination,90,Accession.egg(s.choice.egg)),"missing player cannot commit");
            ok(before.equals(new Accession.Prior(p)),"rollback before disconnect save");
        }finally{w.noSave=saved;}
        var file=BookIO.directory(w).resolve("dragonkingdoms_accession.dat");
        ok(!Files.exists(file),"fresh fixture only");
        try{
            Files.write(file,new byte[]{1,2,3});
            Accession.clear();
            ok(Accession.waiting(w)&&Accession.waiting(w)&&!Accession.approved(w),"bad charter fails closed");
            ok(Files.size(file)==3,"preserve broken original");
        }finally{Files.deleteIfExists(file);Accession.clear();}
    }
    static void run(ServerLevel w,boolean ice)throws Exception{
        grant();
        var owner=new CompoundTag();var id=UUID.randomUUID();
        owner.putString("OwnerUUID",id.toString());
        ok(id.equals(EggCare.owner(owner)),"2.1.13 textual egg owner");
        owner.putUUID("OwnerUUID",id);
        ok(id.equals(EggCare.owner(owner)),"native egg owner");
        owner.putString("OwnerUUID","unknown");
        ok(EggCare.owner(owner)==null,"do not guess the owner");
        ok(EggCare.of(Items.DRAGON_EGG)==null,"do not change End egg");
        for(int k=1;k<=3;k++)ok(EggCare.of(Accession.egg(k))==(ice?EggCare.values()[k-1]:null),"optional egg tips");
        plans();
        var ctor=Watch.class.getDeclaredConstructor(ServerLevel.class);ctor.setAccessible(true);
        var watch=ctor.newInstance(w);
        var ledger=new Ledger();
        ledger.sim.found(new Expanse.Founding(5,0,1,0,1,1));
        var f=watch.frontier=new Frontier(watch,w,ledger);
        var city=new Site(2,0,1608,64,1616,1,2,true);
        var plan=CityPlan.of(city);
        var desk=plan.shops.stream().filter(s->s.id().equals("counter_guild")).findFirst().orElseThrow();
        var at=desk.feet(city);
        for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++){
            var p=at.offset(i,0,j);w.getChunkAt(p);
            w.setBlock(p.below(),Blocks.STONE.defaultBlockState(),2);
            w.setBlock(p,Blocks.AIR.defaultBlockState(),2);w.setBlock(p.above(),Blocks.AIR.defaultBlockState(),2);
        }
        w.setBlock(desk.block(city),Blocks.CYAN_TERRACOTTA.defaultBlockState(),2);
        ok(at.equals(Counters.servicePoint(watch,city,desk)),"normal counter");
        w.setBlock(at,Mint.GRANARY.get().defaultBlockState(),2);
        ok(Counters.servicePoint(watch,city,desk)==null,"unregistered obstruction");
        var realm=f.sim.realms[2];var bay=realm.warehouse.add(city.key(),at.asLong());
        var side=Counters.servicePoint(watch,city,desk);
        ok(side!=null&&!side.equals(at)&&Watch.clear(w,side),"legacy registered depot side");
        ShopSites.captureStand(watch,w.getChunkAt(at),city,desk);
        ok(watch.book.shops.known(ShopSites.Part.STAND,at),"durable alternate stand for unloaded service");
        var viewer=new FakePlayer(w,new GameProfile(UUID.randomUUID(),"ShopVisitor"));
        var listing=Counters.describe(watch,city,plan,desk,viewer,false);
        ok(listing.stand().equals(side)&&listing.entity()==-1&&listing.location()==null,"safe anonymous stand when unavailable");
        ok(bay==realm.warehouse.find(at.asLong())&&w.getBlockState(at).is(Mint.GRANARY.get()),"no depot relocation");
        for(var dir:Direction.Plane.HORIZONTAL)w.setBlock(desk.block(city).relative(dir),Blocks.STONE.defaultBlockState(),2);
        w.setBlock(at,Mint.GRANARY.get().defaultBlockState(),2);
        ok(Counters.servicePoint(watch,city,desk)==null,"full obstruction is still blocked");
        ShopSites.captureStand(watch,w.getChunkAt(at),city,desk);
        ok(!watch.book.shops.known(ShopSites.Part.STAND,at),"invalidate blocked alternate");
        var search=new Works.Search();
        search.skip(new Works.Check(Works.Reason.SURVEY_LIMIT,at));
        search.skip(new Works.Check(Works.Reason.SURVEY_LIMIT,at.east(64)));
        ok(search.rejected.pos().equals(at),"nearest budget boundary");
        for(int slot:new int[]{300,301,302,306,307}){
            var g=f.sim.army.enlist(UUID.randomUUID(),slot,1,40,66,5,24);
            if(slot==302||slot==307)continue;
            g.order=new Army.Order();
            g.order.task=slot==301?Army.Task.RELEASE:Army.Task.HOLD;
            g.state=slot==301?Army.State.RETURNING:Army.State.ARRIVED;
        }
        ok(f.military.strength(null).equals(new MilitaryWire.Strength(15,5,2,2,1,0)),"named guard breakdown");
        var march=new Expedition();march.id=15;
        f.sim.army.marches.add(march);
        var guard=f.sim.army.roll.get(302);guard.mission=march.id;
        march.stage=Expedition.Stage.STATION;
        ok(f.military.strength(null).equals(new MilitaryWire.Strength(15,5,1,3,1,0)),"station guard");
        march.stage=Expedition.Stage.HOMEBOUND;
        ok(f.military.strength(null).equals(new MilitaryWire.Strength(15,5,1,2,2,0)),"returning expedition");
        var blocked=new Army.Guard();blocked.state=Army.State.BLOCKED;
        var hurt=new Army.Guard();hurt.state=Army.State.WOUNDED;
        for(var tally:List.of(FieldCommand.Tally.EMPTY.include(blocked).include(hurt),FieldCommand.Tally.EMPTY.include(hurt).include(blocked)))
            ok(tally.blocked()==1&&tally.problem()==hurt&&tally.obstacle()==blocked&&tally.message(33)!=null,"mixed order warning");
        recovery(w,ice);
        System.out.println("CHECK first days: grant, optional eggs, rotated depot access, legacy custody, guard totals");
    }
}
