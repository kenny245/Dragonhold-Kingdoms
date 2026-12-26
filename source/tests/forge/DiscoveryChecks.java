package realm.kingdoms;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.registries.ForgeRegistries;
import static realm.kingdoms.ForgeCheck.say;

/** Draw the installed tables. Loot value is copper plus the best single
 * direct bid for each raw commodity at the opening quantities. The latter
 * is an upper bound. Travel, conversion and price of decorations are excluded. */
final class DiscoveryChecks {
    private static void require(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static LootTable table(ServerLevel w,int h,String tier){
        var id=ResourceLocation.tryParse("dragonkingdoms:discovery/"+h+"/"+tier);
        var t=w.getServer().getLootData().getLootTable(id);
        require(t!=LootTable.EMPTY,"installed table "+id);
        return t;
    }
    private static void drain(ServerLevel w){
        var p=w.getSharedSpawnPos().above(8);
        w.getChunkAt(p);
        w.setBlock(p.below(),Blocks.HOPPER.defaultBlockState(),2);
        w.setBlock(p,Blocks.CHEST.defaultBlockState(),2);
        var box=(ChestBlockEntity)w.getBlockEntity(p);
        var hopper=(HopperBlockEntity)w.getBlockEntity(p.below());
        Discovery.assign(box,73,3,"3/stop","supply");
        var first=box.saveWithFullMetadata();
        Discovery.assign(box,74,7,"7/replacement","rare");
        require(first.equals(box.saveWithFullMetadata()),"repeat assignment");
        int transfers=0;
        while(HopperBlockEntity.suckInItems(w,hopper)&&transfers<64)transfers++;
        require(transfers>=4&&transfers<64&&box.isEmpty()&&!hopper.isEmpty(),"actual hopper "+transfers);
        Discovery.assign(box,73,3,"3/stop","supply");
        require(!HopperBlockEntity.suckInItems(w,hopper)&&box.isEmpty(),"no refilling on transfer");
        var unopened=p.east(5);w.getChunkAt(unopened);
        w.setBlock(unopened,Blocks.CHEST.defaultBlockState(),2);
        var sealed=(ChestBlockEntity)w.getBlockEntity(unopened);
        Discovery.assign(sealed,93,7,"7/find","rare");
        require(sealed.saveWithFullMetadata().contains("LootTable"),"unopened before removal");
        w.destroyBlock(unopened,true);
        var items=w.getEntitiesOfClass(ItemEntity.class,new AABB(unopened).inflate(1));
        require(items.stream().filter(d->d.getItem().is(Mint.decoration(7,0))&&d.getItem().hasCustomHoverName())
            .mapToInt(d->d.getItem().getCount()).sum()==1,"one keepsake on break");
        w.setBlock(unopened,Blocks.CHEST.defaultBlockState(),2);
        var own=(ChestBlockEntity)w.getBlockEntity(unopened);
        require(own.isEmpty()&&!own.getPersistentData().contains("DragonholdDiscovery"),"empty personal replacement");
        say("LOOT-01 transferred="+transfers+" one opened and one unopened break, one named drop, replacement private");
    }

    private static int bids(Map<Item,Integer> bag){
        int sum=0;
        for(var e:bag.entrySet()){
            int best=0;
            for(int h=0;h<=10;h++)for(var line:Goods.lines(h))if(line.bid()&&
                    e.getKey()==ForgeRegistries.ITEMS.getValue(ResourceLocation.tryParse(line.item()))){
                int lots=Math.min(e.getValue()/line.count(),line.limit());
                best=Math.max(best,lots*Goods.price(line,0,0,0,true,line.limit()).unit());
            }
            sum+=best;
        }
        return sum;
    }
    private static void city(ServerLevel w,int h,int v){
        var site=new Site(h,0,0,64,0,0,v,true);
        var points=CityPlan.of(site).points.stream().filter(p->p.kind().equals("loot")).toList();
        var tables=points.stream().map(p->table(w,h,p.profile())).toList();
        var random=new Random(0x56782353L+site.key());
        var coins=new int[1024];int total=0,silver=0,highest=0;
        for(int i=0;i<coins.length;i++){
            var bag=new HashMap<Item,Integer>();
            for(int j=0;j<tables.size();j++){
                var origin=Vec3.atCenterOf(points.get(j).at());
                var c=new LootParams.Builder(w).withParameter(LootContextParams.ORIGIN,origin).create(LootContextParamSets.CHEST);
                var result=tables.get(j).getRandomItems(c,random.nextLong());
                require(!result.isEmpty(),"empty discovery "+points.get(j));
                int named=0;
                for(var s:result){
                    require(!s.is(Mint.GOLD.get()),"no gold");
                    if(s.is(Mint.SILVER.get()))silver+=s.getCount();
                    if(Mint.standard(s))coins[i]+=s.getCount()*Wallet.value(Mint.metal(s));
                    else if(s.hasCustomHoverName()){
                        require(s.is(Mint.decoration(h,0))&&s.getTag().getCompound("display").contains("Lore"),"craft clue");
                        named++;
                    }else bag.merge(s.getItem(),s.getCount(),Integer::sum);
                }
                require(named==(points.get(j).profile().equals("rare")?1:0),"keepsake tier");
            }
            total+=coins[i];highest=Math.max(highest,bids(bag));
        }
        Arrays.sort(coins);
        require(coins[1023]<=154&&highest<100&&silver<=130,"city ceiling");
        say("LOOT-01 house="+h+" variant="+v+" tables="+points.size()+" n=1024 mean="+(total/1024.0)+
            " median="+coins[512]+" p95="+coins[972]+" max="+coins[1023]+" silver="+silver+" best bid ceiling="+highest);
    }
    static void run(ServerLevel w){
        drain(w);
        for(int h=1;h<=7;h++)for(int v=1;v<=3;v++)if(CityPlan.exists(h,0,v))city(w,h,v);
        say("LOOT-01 PASS");
    }
}
