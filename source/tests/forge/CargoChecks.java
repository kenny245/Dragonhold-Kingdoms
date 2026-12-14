package realm.kingdoms;

import net.minecraft.world.level.block.Blocks;
import static realm.kingdoms.Expanse.LocalLoad.State.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;

final class CargoChecks extends Farm {
    CargoChecks(Scenario a)throws Exception{super(a);}
    private Expanse.LocalLoad lot(){return x.town.loads[0];}
    private void verify(int owner,Expanse.LocalLoad.State state,String status){
        var l=lot();
        x.expect(l.owner==owner&&l.source==1&&l.amount==2&&l.state==state&&age()==1,"lot "+l.report(x.town.occupier));
        var view=x.visible().town(1);
        x.expect(view.loads[0].report(view.occupier).contains(status),"cargo visible "+status);
    }
    private void leave(){
        x.hero.moveTo(0,Y,0,0,0);x.f.workers.clear();collect();
        x.hero.moveTo(X-14,Y,Z,0,0);
    }
    private void sameOwner()throws Exception{
        for(int mode=0;mode<6;mode++){
            start();reap();var old=worker();var before=lot();
            switch(mode){
                case 1->{
                    x.saveAndReturn();
                    x.expect(!x.m.deposit(x.town,before,1),"detached receipt rejected");
                }
                case 2->leave();
                case 3->{
                    x.kill(old);
                    for(int i=0;i<56;i++)x.f.workers.clear();
                }
                case 4->{
                    x.town.frozen=true;move(-3,0);collect();x.saveAndReturn();collect();
                    x.town.frozen=false;
                }
                case 5->{
                    move(15,15);
                    for(int i=0;i<70;i++){x.f.workers.clear();collect();}
                }
            }
            balances(80,80,0);verify(1,IN_TRANSIT,"待入库");
            collect();if(mode>=1&&mode<=4)x.expect(worker()!=old,"replacement worker");
            move(-3,0);collect();balances(82,80,1);verify(1,RECEIVED,"已入库");
            x.saveAndReturn();collect();move(-3,0);collect();balances(82,80,1);
            x.expect(!x.m.deposit(x.town,lot(),1)&&x.m.realms[1].harvest==2,"receipt final");
        }
        say("CP3 same owner 6/6: regular, reload, leave, death, freeze, no timeout credit -> 82/80, trips 1");
    }
    private void transfer()throws Exception{
        start();reap();x.m.occupy(x.town,2);x.cRefresh();
        collect();var old=worker();
        move(-3,0);collect();
        x.expect(lot().needsTransfer(2)&&!x.m.deposit(x.town,lot(),2),"new worker cannot deliver old load");
        x.expect(!x.m.handover(x.town,lot(),1),"former crown cannot sign");
        balances(80,80,0);verify(1,IN_TRANSIT,"待移交");
        leave();collect();x.expect(worker()!=old,"temporary hire replaced");
        var hand=Charter.base(x.town).at(0,1,4);
        x.w.setBlock(hand,Blocks.STONE.defaultBlockState(),Masonry.FLAGS);
        move(0,3);collect();verify(1,IN_TRANSIT,"待移交");
        x.w.setBlock(hand,Blocks.AIR.defaultBlockState(),Masonry.FLAGS);
        x.saveAndReturn();collect();move(0,4);collect();balances(80,80,0);verify(2,IN_TRANSIT,"待入库");
        x.expect(!x.m.handover(x.town,lot(),2)&&!x.m.deposit(x.town,lot(),1),"duplicate or wrong owner");
        x.saveAndReturn();collect();move(-3,0);collect();balances(80,82,1);verify(2,RECEIVED,"已入库");
        x.saveAndReturn();collect();move(-3,0);collect();balances(80,82,1);
        x.expect(x.m.log.stream().filter(l->l.text.contains("移交")&&l.text.contains("待入库")).count()==1&&
            x.m.log.stream().filter(l->l.text.contains("交接物资入库")).count()==1,"history confirms each step once");
        say("CP3 capture: blocked / hired / before and after handover 80/80 -> 80/82 once");
    }
    private void full()throws Exception{
        start();reap();x.m.realms[1].grain=349;
        move(-3,0);collect();verify(1,FULL,"仓满暂存");balances(349,80,0);
        x.saveAndReturn();collect();move(-3,0);
        for(int i=0;i<100;i++){x.f.workers.clear();collect();}
        balances(349,80,0);verify(1,FULL,"仓满暂存");
        x.expect(x.m.log.stream().filter(l->l.text.contains("仓位不足")).count()==1,"one capacity notice");
        x.m.realms[1].grain=348;collect();balances(350,80,1);
        start();reap();x.town.order=x.town.residents=0;x.m.advance(x.f.geo,k->false,false);
        x.expect(x.town.fallen()&&x.town.hauls==0,"town fell");verify(1,LOST,"荒废损失");
        x.saveAndReturn();verify(1,LOST,"荒废损失");
        x.expect(x.m.log.stream().anyMatch(l->l.text.contains("损失未入库的粮食 2")),"loss with quantity");
        say("CP3 warehouse 349 + 2 held intact, one notice, 348 -> 350 once, fall recorded loss 2");
    }
    private void materials()throws Exception{
        start();x.town.made=x.town.stage=3;x.cRefresh();
        var plan=Charter.plan(x.town);var site=Charter.base(x.town);
        collect();
        int[] roles={Pioneer.LOGGER,Pioneer.MINER};
        for(int i=0;i<2;i++){
            var task=(i==0?plan.logs:plan.quarry).get(0);
            var at=site.at(task.x(),task.y(),task.z());
            x.w.setBlock(at,task.state(),Masonry.FLAGS);
            worker(roles[i]).moveTo(at.getX()+.5,Y,at.getZ()-.5,0,0);
        }
        collect();
        x.expect(x.town.loads[1].pending()&&x.town.loads[2].pending()&&x.town.hauls==0,"two real work faces");
        x.m.occupy(x.town,2);x.saveAndReturn();collect();
        for(int role:roles)worker(role).moveTo(X+.5,Y,Z+4.5,0,0);
        collect();
        var r=x.m.realms[2];int wood=r.wood,stone=r.stone;
        x.expect(x.town.hauls==0&&x.town.loads[1].owner==2&&x.town.loads[2].owner==2,"parallel sign");
        for(int role:roles)worker(role).moveTo(X+3.5,Y,Z+.5,0,0);
        collect();collect();
        x.expect(r.wood==wood+2&&r.stone==stone+2&&r.harvest==4&&x.town.hauls==2,"two receipts once each");
        say("CP3 physical wood and stone reloaded, handed over, +2/+2, trips 2");
    }
    // Place the real farm, then let the server tick the unassisted navigation.
    private void buildFarm()throws Exception{
        start();
        x.hero.moveTo(X-31.5,Y,Z+1.5,0,0);x.town.base=Y;x.town.made=0;
        var plan=Charter.plan(x.town);var site=Charter.base(x.town);
        for(int stage=1;stage<=2;stage++){
            for(var item:plan.phases.get(stage)){
                var target=site.at(item.x(),item.y(),item.z());
                x.expect(x.f.works.place(x.town,item,target)>=0,"farm "+target);
            }
            x.town.made=stage;
        }
    }
    private void walk(boolean transfer)throws Exception{
        x.base();x.town.made=x.town.stage=2;x.cRefresh();x.w.setDayTime(1000L);
        x.m.realms[1].grain=x.m.realms[2].grain=80;
        reap();
        if(transfer){x.m.occupy(x.town,2);x.cRefresh();}
        collect();int ticks=0;
        while(lot().pending()&&ticks<700){
            x.pass(1);x.w.tickNonPassenger(worker());ticks++;
            if(ticks%20==0){x.f.workers.clear();collect();}
        }
        x.expect(!lot().pending()&&ticks>=20,"worker reached warehouse "+worker().position()+" "+lot().report(x.town.occupier));
        balances(transfer?80:82,transfer?82:80,1);
        say("CP3 real farm walking, transfer="+transfer+", ticks="+ticks+", trips=1");
    }
    static void run(Scenario a)throws Exception{
        var c=new CargoChecks(a);
        c.sameOwner();c.transfer();c.full();c.materials();c.buildFarm();c.walk(false);c.walk(true);
    }
    static void restart(Scenario a,String phase)throws Exception{
        var c=new CargoChecks(a);var x=c.x;
        if(phase.equals("cut")){
            c.start();c.reap();x.m.occupy(x.town,2);
            c.verify(1,IN_TRANSIT,"待移交");c.balances(80,80,0);
        }else{
            a.join();x.watch=a.watch;x.f=new Frontier(x.watch,x.w);put(x.watch,"frontier",x.f);
            x.m=x.f.sim;x.town=x.m.town(1);x.cRefresh();
            x.hero.moveTo(X-14,Y,Z,0,0);a.tableTime(10500);x.w.setDayTime(1000L);
            x.expect(x.town.occupier==2&&c.age()==1,"new flag, actual cut persisted");
            c.collect();
            if(phase.equals("sign")){
                c.move(-3,0);c.collect();c.verify(1,IN_TRANSIT,"待移交");
                c.move(0,4);c.collect();c.verify(2,IN_TRANSIT,"待入库");c.balances(80,80,0);
            }else{
                if(phase.equals("deliver"))c.verify(2,IN_TRANSIT,"待入库");
                else c.verify(2,RECEIVED,"已入库");
                c.move(-3,0);c.collect();c.verify(2,RECEIVED,"已入库");c.balances(80,82,1);
                x.expect(!x.m.handover(x.town,c.lot(),2)&&!x.m.deposit(x.town,c.lot(),2),"receipt final");
            }
        }
        x.f.changed();x.w.getDataStorage().save();
        say("CP3 process "+phase+" owner="+c.lot().owner+" "+c.lot().state+" balances="+
            x.m.realms[1].grain+"/"+x.m.realms[2].grain+" hauls="+x.town.hauls);
    }
}
