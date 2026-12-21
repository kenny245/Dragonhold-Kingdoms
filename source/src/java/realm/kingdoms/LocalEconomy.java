package realm.kingdoms;

import static realm.kingdoms.Warehouse.*;

final class LocalEconomy {
    private static Cooperative.Capacity capacity(Frontier f,int site,Expanse.Stores store,Expanse.Town t){
        int farms=0,mills=0,forests=0,mines=0;
        boolean dock=false;
        for(var b:store.warehouse.bays)if(!b.broken&&b.site==site){
            dock=true;
            if(site==0&&f.watch.marked){
                var at=net.minecraft.core.BlockPos.of(b.at);
                // Named depots attest the surveyed agricultural, forestry and
                // mine districts. A random granary never commissions a farm.
                if(at.equals(Provision.ORCHARD)||at.equals(Provision.INNER)){farms+=2;mills++;}
                if(at.equals(new net.minecraft.core.BlockPos(-263,69,28))||
                    at.equals(new net.minecraft.core.BlockPos(-231,71,-33)))forests++;
                if(Math.abs(at.getX()+160)==9&&at.getZ()==-29&&
                    (at.getY()==13||at.getY()==-19||at.getY()==-51))mines++;
            }
        }
        if(t!=null&&f.sim.hasFarm(t)){
            farms=t.purpose==1?2:1;mills=1;
            if(t.made>=3){forests=t.purpose==2?2:1;mines=1;}
        }else if(site>0&&site<Justice.FRONTIER&&dock){
            // A commissioned royal village provisions its linked capital.
            var place=f.watch.court.map.sites.get(site);
            var farm=f.sim.realms[place.house()].outfarm;
            if(farm.commissioned()&&farm.active!=0&&site/3==place.house()){
                if(farm.working(0)||farm.working(1))farms=site%3==0?3:1;
                if(farm.working(2))mills=2;
            }
            if(f.ledger.harvest.fields.cultivated(site))farms++;
            if(farms>0&&!store.warehouse.mills.isEmpty())mills=Math.max(mills,1);
        }
        for(var o:f.buildings.book.orders)if(o.site==site&&o.phase==Works.Phase.OPEN&&!o.tampered){
            if(o.parent!=0){
                var parent=f.buildings.book.find(o.parent);
                if(parent==null||parent.tampered||parent.phase!=Works.Phase.OPEN)continue;
            }
            switch(o.kind){
                case CROFT->{farms++;mills++;}
                case WOODLOT->forests++;
                case QUARRY->mines++;
                case MILL->mills++;
                default->{}
            }
        }
        return new Cooperative.Capacity(farms,mills,forests,mines);
    }
    static void step(Frontier f,long now){
        var people=f.watch.book.people;
        for(int site:people.districts()){
            var store=Provision.owner(f,site);
            if(store==null)continue;
            var market=people.markets.computeIfAbsent(site,k->new Cooperative());
            var town=site<Justice.FRONTIER?null:f.sim.town(site-Justice.FRONTIER);
            boolean open=!f.watch.court.response.sealed(site)&&
                (town==null||!f.watch.court.stopped(town)&&f.sim.contest(town.id)==null);
            var stock=store.warehouse;
            var residents=people.at(site);
            market.step(people,residents,f.sim.turn,now,open,capacity(f,site,store,town),new Cooperative.Dock(){
                public int deliver(int item,int count){
                    int total=0;
                    for(var bay:stock.bays)if(!bay.broken&&bay.site==site){
                        total+=stock.put(store,bay,item,count-total,"合作社交仓");
                        if(total==count)break;
                    }
                    return total;
                }
                int remaining=Math.max(1,residents.size()/20);
                public int emergency(int count){
                    if(remaining==0||store.grain<=12||f.watch.court.response.sealed(site))return 0;
                    for(var bay:stock.bays)if(!bay.broken&&bay.site==site){
                        int n=stock.take(store,bay,BREAD,Math.min(count,remaining),"家庭救济",false);
                        if(n>0){remaining-=n;return n;}
                    }
                    return 0;
                }
            });
            // FarmShift has already advanced its own absentees. Never charge them twice.
            for(var p:residents)if(p.account.joined&&!p.present&&p.living()&&p.last<now&&p.dutyUntil<=now){
                int hour=Math.floorMod(f.world.getDayTime(),24000);
                p.body.advance(now-p.last,hour>=13200&&hour<23000?Body.Effort.SLEEP:Body.Effort.IDLE,true);
                p.last=now;
                if(p.body.hungry)Cooperative.serve(people,p,now);
            }
        }
        f.watch.book.setDirty();
    }
}
