package realm.kingdoms;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import static realm.kingdoms.ForgeCheck.ok;
import static realm.kingdoms.Works.*;

/** Executed inside the unmodified 1.5.1 world writer with a private test entry point. */
final class OldFrontier {
    private static final UUID SIGNER=new UUID(31,151);
    static void write(ServerLevel w)throws Exception{
        var dir=BookIO.directory(w);java.nio.file.Files.createDirectories(dir);
        var main=Ledger.get(w);
        for(int i=0;i<5;i++){
            var book=i==0?main:new Ledger();
            var sim=book.sim;var r=sim.realms[0];
            ok(sim.edition==31,"original writer only");
            var a=r.warehouse.add(0,new BlockPos(6,64,6).asLong());
            ok(r.warehouse.put(r,a,Warehouse.CARROT,17,"opening")==17,"root stock");
            ok(sim.steward.configure(SIGNER,true,0,1,3,31,48),"travel policy");
            if(i==1){
                var chart=Site.chart(w);var original=chart.sites;boolean prior=chart.continent;
                try{
                    chart.sites=List.of(new Site(0,0,0,64,0,0),new Site(1,0,5300,66,800,1,2,true));
                    chart.continent=sim.continent=true;
                    book.terrain=Terrain.start(w,chart);
                }finally{chart.sites=original;chart.continent=prior;}
                ok(sim.diplomacy.declare(sim,sim.diplomacy.preview(sim,1))==Diplomacy.Result.OK,"war");
                ok(sim.militaryTitle(0,0,1)&&a.seized,"captured seat");
            }else if(i==2){
                sim.permit(true);
                var geo=new Survey(42,Survey.northwind(),List.of(new Survey.Hub(0,0,-56,303,0)));
                ok(sim.send(geo,r,k->false),"signed frontier town");
                for(int j=0;j<15&&sim.town(1).stage<1;j++)sim.advance(geo,k->false,false);
                ok(sim.town(1).stage>=1,"founded");
                var b=r.warehouse.add(Justice.FRONTIER+1,new BlockPos(842,64,39).asLong());
                b.branch=true;
                ok(r.warehouse.put(r,b,Warehouse.WOOD,7,"timber lot")==7,"branch");
            }else if(i==3){
                r.warehouse.stage(r,a,SIGNER,12,Warehouse.BREAD,3);
                book.transferred=12;
            }else if(i==4){
                for(var step:List.of(Phase.RESERVED,Phase.WORKING,Phase.RETURNING)){
                    int n=book.construction.next++;
                    var d=new Draft(Kind.HOME,4+n*12,65,15,0,1,48,0);
                    var o=new Order(d,0,SIGNER,9,n);
                    o.phase=step;
                    if(step==Phase.RESERVED){
                        ok(r.reserve(o.ticket(),0,d.wood(),d.stone())&&r.bind(o.ticket(),a),"reserved");
                        o.from=a.at;
                    }else{
                        ok(r.issue(0,d.wood(),d.stone(),"outbound"),"outbound");
                        o.cursor=o.work=3;
                        int size=o.plan().parts.size();
                        o.wood=d.wood()-Works.spent(d.wood(),3,size);
                        o.stone=d.stone()-Works.spent(d.stone(),3,size);
                    }
                    book.construction.orders.add(o);
                }
            }
            sim.validate();
            NbtIo.writeCompressed(book.save(new CompoundTag()),dir.resolve("edition31-"+i+".nbt").toFile());
        }
        main.setDirty();w.getDataStorage().save();
        var old=Commerce.market(w).book;
        ok(old.admit(ForgeCheck.KEEPER,"home/48",4,1,1,Goods.FARMER),"merchant");
        var shop=old.stock.traders.get(ForgeCheck.KEEPER);
        shop.cash=157;shop.goods.put("bread",13);
        ok(old.flush(),"legacy shop");
        System.out.println("CHECK edition 31: five real ledger samples, merchant and warehouse");
    }
}
