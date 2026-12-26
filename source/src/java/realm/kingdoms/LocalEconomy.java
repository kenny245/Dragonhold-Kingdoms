package realm.kingdoms;

import static realm.kingdoms.Warehouse.*;

final class LocalEconomy {
    static Cooperative.Capacity capacity(Frontier f,int site,Expanse.Stores store,Expanse.Town t){
        int farms=0,mills=0,forests=0,mines=0;
        boolean dock=false;
        for(var b:store.warehouse.bays)if(!b.closed()&&b.site==site){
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
        }else if(site>0&&site<24&&dock){
            // A commissioned royal village provisions its linked capital.
            var farm=f.sim.realms[f.sim.original(site/3)].outfarm;
            if(f.sim.controlsFarm(f.sim.original(site/3))&&farm.active!=0){
                if(farm.working(0)||farm.working(1))farms=site%3==0?3:1;
                if(farm.working(2))mills=2;
            }
            if(f.ledger.harvest.fields.cultivated(f,site))farms++;
            if(farms>0&&!store.warehouse.mills.isEmpty())mills=Math.max(mills,1);
        }
        for(var o:f.buildings.book.orders)if(o.district(f.sim)==site&&o.phase==Works.Phase.OPEN&&!o.tampered){
            if(site>=Justice.FRONTIER&&(t==null||t.occupier!=0))continue;
            var pos=o.plan().facility;
            if(Watch.loaded(f.world,pos,0)&&o.kind!=Works.Kind.GRANARY&&
                !f.world.getBlockState(pos).is(o.plan().parts.get(o.plan().parts.size()-1).state().getBlock()))continue;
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
            boolean occupied=store==null&&Expanse.permanent(site)&&f.sim.ownerOf(site)!=f.sim.original(site/3);
            if(occupied)store=f.sim.realms[f.sim.original(site/3)];
            if(store==null)continue;
            var market=people.markets.computeIfAbsent(site,k->new Cooperative());
            var town=site<Justice.FRONTIER?null:f.sim.town(site-Justice.FRONTIER);
            boolean open=!occupied&&!f.watch.court.response.sealed(site)&&
                (town==null||!f.watch.court.stopped(town)&&f.sim.contest(town.id)==null);
            // A surveyed district already has exactly one production route.
            // The co-op still distributes and pays actual receipts in both modes.
            boolean shifts=town==null||!town.surveyed&&!town.work.summary(f.sim.turn);
            if(town!=null)town.work.transfer(market,f.sim.turn);
            var residents=people.at(site);
            market.step(people,residents,f.sim.turn,now,open,shifts,capacity(f,site,store,town),new PublicDock(
                store,site,residents.size(),occupied||f.watch.court.response.sealed(site)));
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
