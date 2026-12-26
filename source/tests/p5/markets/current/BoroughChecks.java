package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;
import static realm.kingdoms.ForgeCheck.ok;

final class BoroughChecks {
    static void verify(Watch watch,ServerLevel w,boolean fd)throws Exception{
        for(int h=1;h<=7;h++)for(int type=1;type<=2;type++)for(int turn=0;turn<4;turn++){
            var prior=new Site(h,type,128,64,128,turn,1,true);
            var newSite=new Site(h,type,128,64,128,turn,2,true);
            var city=CityPlan.of(newSite);
            ok(CityPlan.of(prior).upgrades.isEmpty()&&city!=CityPlan.of(prior),"old district untouched");
            ok(city.homes.size()==(type==1?16:14)&&city.shops.size()==(type==1?4:3),"resident and vendor slots");
            var keepers=new HashSet<Integer>();
            for(var shop:city.shops)ok(keepers.add(city.trader(shop)),"independent stalls");
            ok(city.upgrades.size()==(type==1?6:5),"improvement bills");
            var blocks=new HashSet<String>();
            for(var state:city.palette){
                var id=Objects.requireNonNull(ForgeRegistries.BLOCKS.getKey(state.getBlock()));
                if(id.getNamespace().equals("farmersdelight"))blocks.add(id.getPath());
            }
            if(fd){
                for(String s:List.of("carrot_crate","potato_crate","cabbage_crate","stove","cooking_pot",
                    "cutting_board","roast_chicken_block","honey_glazed_ham_block","shepherds_pie_block"))
                    ok(blocks.contains(s),"missing decoration "+s);
                ok(blocks.stream().anyMatch(x->x.endsWith("basket")),"basket alias");
                if(type==1)ok(blocks.contains("tomato_crate")&&blocks.contains("onion_crate"),"market crates");
            }else ok(blocks.isEmpty()&&Arrays.stream(city.palette).anyMatch(s->s.is(Blocks.CAKE)),"vanilla feast");
        }
        for(int h=0;h<8;h++)for(int turn=0;turn<4;turn++){
            var district=new Expanse.Town(h,true);district.azimuth=turn;
            var border=Charter.plan(district);
            ok(border.upgrades.size()==6&&border.homes.size()==6&&border.posts.size()==5&&
                border.shops.size()==4&&border.crops.size()==18&&border.logs.size()==4&&border.quarry.size()==4,
                "six-phase charter "+h);
            ok(Charter.plan(new Expanse.Town(h,false)).upgrades.isEmpty(),"legacy charter");
        }
        System.out.println("CHECK district, border, palette, industry, independent jobs and four rotations");
        ArchitectureChecks.verify(watch.chart);
        var f=watch.frontier;
        var place=new Site(3,1,144,64,144,1,2,true);
        build(watch,w,place);
        var city=CityPlan.of(place);int key=place.key();
        for(var target:MarketLife.inn(place))ok(Streets.floor(w,target),"inn seat "+target);
        var belowCanopy=place.at(-2,1,0);
        ok(belowCanopy.equals(Frontier.ground(w,belowCanopy.getX(),belowCanopy.getZ())),"scout walks under the well roof");
        ok(Frontier.ground(w,place.x(),place.z())==null,"no roof spawn over water");
        var state=watch.landmarks.inspect(place);
        ok(state.valid()&&state.houses()==city.homes.size()&&state.posts()==city.posts.size(),"built house checks "+state);
        for(var shop:city.shops){
            var pos=shop.block(place);
            ok(Counters.counterBlock(Blueprint.forSite(place),shop,w.getBlockState(pos))&&
                Watch.clear(w,shop.feet(place)),"stall ready "+shop.id());
        }
        var install=Provision.class.getDeclaredMethod("city",Frontier.class,Site.class);
        install.setAccessible(true);install.invoke(null,f,place);
        var realm=f.sim.realms[3];var depot=realm.warehouse;
        var bay=depot.bays.stream().filter(b->b.site==key).findFirst().orElseThrow();
        var batch=city.upgrades.get(0);
        var first=batch.changes().get(0);
        var pos=place.at(first.at().getX(),first.at().getY(),first.at().getZ());
        ok(!MarketWorks.improve(f,place,key,6,List.of(batch)),"no coal, no improvement");
        realm.grain=48;realm.wood=60;realm.stone=80;
        depot.put(realm,bay,15,8,"fixture coal");
        depot.put(realm,bay,26,50,"fixture wool");
        depot.put(realm,bay,19,12,"fixture iron");
        depot.put(realm,bay,45,16,"fixture stone bricks");
        int coal=bay.raw(15),rock=realm.stone;
        w.setBlock(pos,Blocks.DIAMOND_BLOCK.defaultBlockState(),Masonry.FLAGS);
        ok(!MarketWorks.improve(f,place,key,6,List.of(batch))&&w.getBlockState(pos).is(Blocks.DIAMOND_BLOCK)&&
            realm.stone==rock&&bay.raw(15)==coal,"do not overwrite or charge edited streets");
        w.setBlock(pos,first.before(),Masonry.FLAGS);
        for(var job:city.upgrades){
            ok(MarketWorks.improve(f,place,key,6,List.of(job)),"improvement "+job.id());
            ok(!MarketWorks.improve(f,place,key,6,List.of(job)),"never billed twice");
        }
        ok(realm.stone==rock-24&&bay.raw(15)==coal-3&&bay.raw(26)==10&&bay.raw(45)==8&&
            w.getBlockState(pos)==first.after(),"paid physical street");
        var prior=Ledger.read(f.ledger.save(new CompoundTag()));
        ok(prior.improved.get(key)==63,"all completed bills persisted");
        System.out.println("CHECK real rotated 16-home village, counters, public depot, edited road protection and six paid upgrades");
        border(w,f);
        new StreetLifeChecks(watch,place,w.players().get(0)).verify();
        if(!fd)RegionalCounterChecks.verify(watch,w.players().get(0));
    }

    static void build(Watch watch,ServerLevel w,Site place)throws Exception{
        var city=CityPlan.of(place);
        watch.chart.sites=List.of(place);
        // Mirror Continent.open's index pass, used by actual counter discovery.
        var index=Site.Atlas.class.getDeclaredMethod("index");index.setAccessible(true);index.invoke(watch.chart);
        ok(watch.chart.atChunk(place.x()>>4,place.z()>>4)==place,"market in chart index");
        int key=place.key();
        watch.court.map.sites.put(key,new Justice.Place(key,place.house(),place.x(),place.z(),place.label()));
        watch.court.map.radii.put(key,48);watch.court.map.established.add(key);
        var feature=new TownFeature();
        var write=TownFeature.class.getDeclaredMethod("write",WorldGenLevel.class,Site.class,int.class,
            int.class,Blueprint.Column.class,BlockState[].class);
        write.setAccessible(true);
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)w.getChunk((place.x()>>4)+x,(place.z()>>4)+z);
        for(int x=-38;x<=38;x++)for(int z=-38;z<=38;z++){
            var column=city.column(x,z);
            if(column==null||column.margin!=0)continue;
            var at=place.at(x,0,z);
            w.setBlock(at.below(),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
            ok((boolean)write.invoke(feature,w,place,at.getX(),at.getZ(),column,city.palette),"write "+at);
        }
    }

    static void border(ServerLevel w,Frontier f){
        var t=new Expanse.Town(7,true);
        t.id=f.sim.towns.size()+1;t.x=t.ax=352;t.z=t.az=352;t.y=63;t.base=64;t.stage=6;t.surveyed=t.claimed=true;
        t.azimuth=3;t.residents=10;t.order=95;t.name="Testing";
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)w.getChunk(22+x,22+z);
        var base=Charter.base(t);var plan=Charter.plan(t);
        for(int x=-28;x<=28;x++)for(int z=-28;z<=28;z++)
            w.setBlock(base.at(x,-1,z),Blocks.GRASS_BLOCK.defaultBlockState(),Masonry.FLAGS);
        for(int i=1;i<=6;i++){
            for(var task:plan.phases.get(i)){
                var at=base.at(task.x(),task.y(),task.z());
                ok(f.works.place(t,task,at)>=0,"border blocked "+i+" "+task+" "+t.reason);
            }
            t.made=i;
        }
        for(var target:MarketLife.inn(base))ok(Streets.floor(w,target),"frontier inn seat "+target);
        for(var entry:plan.homes)ok(Landmarks.house(w,base,entry.home()),"frontier workstation");
        for(var shop:plan.shops)ok(Watch.clear(w,shop.point().feet(base)),"frontier stall access");
        // On a return visit the page is durable but the index is transient.
        // The chunk entry path must not look for ripe blocks via ServerLevel.
        var crop=plan.crops.get(0);
        var at=base.at(crop.x(),crop.y(),crop.z());
        var land=f.ledger.harvest.land;
        var fields=f.ledger.harvest.fields;
        var row=new Cropland.Page();
        row.site=Justice.FRONTIER+t.id;row.house=t.paint=t.occupier;
        row.x=at.getX()>>4;row.z=at.getZ()>>4;row.y=at.getY();
        row.squares=new int[]{(at.getX()&15)+16*(at.getZ()&15)};
        row.crop=new int[]{Warehouse.WHEAT};row.before=new int[]{7};row.age=new int[]{7};row.season=new int[]{0};
        f.sim.towns.add(t);
        f.watch.court.map.sites.put(row.site,new Justice.Place(row.site,t.occupier,t.x,t.z,t.name));
        land.pages.put(Long.toString(row.key()),row);
        ok(row.valid()&&fields.get(at)==null,"fresh crop index");
        land.apply(f,w.getChunkAt(at));
        var bed=fields.get(at);
        ok(row.live&&row.verified&&bed!=null&&bed.ripe<0,"entry verifies plots without observing an unfinished chunk");
        fields.survey(f,64);
        ok(bed.ripe==w.getGameTime(),"first normal survey sees mature wheat");
        land.pages.remove(Long.toString(row.key()));
        WorksChecks.network(f,t);
        f.sim.towns.remove(t);f.watch.court.map.sites.remove(row.site);
        System.out.println("CHECK all six real construction phases, deferred crop survey, four stalls, six households");
    }
}
