package realm.kingdoms;

import static realm.kingdoms.Warehouse.*;

final class LocalEconomy {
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
            market.step(people,residents,f.sim.turn,now,open,new Cooperative.Dock(){
                public int deliver(int item,int count){
                    for(var bay:stock.bays)if(!bay.broken&&bay.site==site)
                        return stock.put(store,bay,item,count,"合作社交仓");
                    return 0;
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
