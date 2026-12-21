package realm.kingdoms;

import com.google.gson.Gson;
import java.util.*;

public final class ArmyChecks {
    private static void check(boolean v,String why){
        if(!v)throw new AssertionError(why);
    }
    private static void bad(Expanse m){
        try{m.validate();throw new AssertionError("damaged roll accepted");}
        catch(IllegalStateException rejected){}
    }
    private static Expanse target(int owner){
        var m=new Expanse();m.turn=31;
        var t=new Expanse.Town();t.id=1;t.x=1312;t.z=800;t.stage=6;t.order=55;
        t.builder=t.occupier=owner;t.name="边镇";t.residents=8;t.forest=12;t.rock=12;t.soil=12;t.water=4;
        m.towns.add(t);
        for(var r:m.realms){r.next=500;r.peace=r.id==1?0:500;}
        return m;
    }
    private static void diplomacy(){
        var map=new Survey(3,List.of(),List.of(new Survey.Hub(1,1024,800,60,0)));
        var peaceful=target(0);peaceful.develop(map,k->false,true);
        check(peaceful.wars.isEmpty()&&!peaceful.foes(0,1),"automatic office cannot declare for the owner");
        var m=target(0);var d=m.diplomacy;
        var order=d.preview(m,1);
        check(d.preview(m,10)==null&&d.declare(m,null)==Diplomacy.Result.OUTSIDE,"independent camp outside table");
        check(d.declare(m,order)==Diplomacy.Result.OK&&d.declare(m,order)==Diplomacy.Result.STALE&&
            d.declared(1)&&m.wars.isEmpty()&&m.annals[0].events.size()==1&&m.annals[1].events.size()==1,
            "one declaration, two histories, no deployment");
        var bare=FrontierChecks.copy(m);bare.realms[1].men=1;
        bare.develop(map,k->false,true);check(bare.wars.isEmpty(),"no army, no counter");
        var hungry=FrontierChecks.copy(m);hungry.realms[1].grain=0;
        hungry.develop(map,k->false,true);check(hungry.wars.isEmpty(),"no supply, no counter");
        m.develop(map,k->false,true);
        m=FrontierChecks.copy(m);
        check(m.wars.size()==1&&m.wars.get(0).attacker==1&&m.wars.get(0).defender==0,"legal counter after reload");
        var old=FrontierChecks.copy(m);old.edition=20;bad(old);
        var invalid=FrontierChecks.copy(m);invalid.wars.get(0).attacker=-1;bad(invalid);
        invalid=FrontierChecks.copy(m);invalid.wars.get(0).defender=8;bad(invalid);
        invalid=FrontierChecks.copy(m);invalid.wars.get(0).attacker=0;bad(invalid);
        var offensive=target(1);
        var d2=offensive.diplomacy;d2.declare(offensive,d2.preview(offensive,1));
        var b=new Expanse.Battle();b.id=1;b.attacker=0;b.defender=1;b.destination=1;
        b.start=31;b.arrival=36;b.finish=40;b.force=4;b.local=5;
        offensive.wars.add(b);offensive.nextWar=2;offensive=FrontierChecks.copy(offensive);
        check(offensive.wars.get(0).attacker==0,"legal orange offence survives reload");
        m=target(0);d=m.diplomacy;m.realms[1].grain=10;
        check(d.initiative(m,map,1,0,Diplomacy.Action.OPEN)&&
            d.declare(m,d.preview(m,1))==Diplomacy.Result.BUSY,"letter blocks declaration");
        var pair=d.pair(0,1);
        check(d.sign(m,new Diplomacy.Order(1,Diplomacy.Action.ACCEPT,m.turn,pair.revision,
            m.realms[1].peers.ruler,pair.pending.id))==Diplomacy.Result.OK&&
            d.declare(m,d.preview(m,1))==Diplomacy.Result.INVALID&&!m.foes(0,1),"must end trade separately");
        System.out.println("Army: declaration, independent faction, pending and trade, zero on both sides, old validation and counter requirements pass");
    }
    private static void discipline(){
        var m=new Expanse();
        var g=m.army.enlist(new UUID(74,1),0,1,0,64,0,24);
        int shaken=g.resolve(500,500,72,0,840,400,0);
        check(g.accept(Army.Task.ATTACK,shaken,false,840,0,1)==Army.State.SHAKEN&&
            g.accept(Army.Task.ATTACK,shaken,false,840,0,2)==Army.State.SHAKEN,"retry cannot reroll fear");
        check(g.accept(Army.Task.HOLD,shaken,false,840,0,3)==Army.State.READY,"ordinary defence is still obeyed");
        m=FrontierChecks.copy(m);g=m.army.roll.get(0);
        check(g.refusal.shock==840&&g.refusal.reason==Army.State.SHAKEN&&g.refusal.time==2,"refusal evidence survives");
        g.rallied=true;
        int rallied=g.resolve(500,500,72,0,840,400,0);
        check(rallied==shaken+16&&g.accept(Army.Task.ATTACK,rallied,false,840,0,4)==Army.State.SHAKEN,"nearby captain improves morale");
        for(int n=1;n<=10;n++)check(g.drill(n*Expanse.PERIOD)&&!g.drill(n*Expanse.PERIOD+1),"one actual exercise");
        int trained=g.resolve(500,500,72,0,840,400,0);
        check(!g.drill(11*Expanse.PERIOD)&&g.accept(Army.Task.ATTACK,trained,false,840,0,5)==Army.State.READY&&
            g.accept(Army.Task.ATTACK,trained,true,840,0,6)==Army.State.SHAKEN,"experience steadies an ordinary charge");
        g.rallied=false;
        int mistrust=g.resolve(500,500,40,-15,0,0,0);
        check(g.accept(Army.Task.ATTACK,mistrust,false,0,-15,7)==Army.State.DISTRUST,"refusal separates trust from wounds");
        check(FrontierChecks.copy(m).army.roll.get(0).training==10,"training survives");
        m.army.dismiss(g);
        var replacement=m.army.enlist(new UUID(74,2),0,1,0,64,0,24);
        check(replacement.refusal==null&&replacement.training==0,"a replacement never inherits a veteran's history");
        System.out.println("Army: stable decisions, role morale, shock, trust, drill, refusal history, replacement pass");
    }
    public static void main(String[] args){
        diplomacy();discipline();
        ExpeditionChecks.run();
        var m=new Expanse();
        var a=m.army;
        for(int i=0;i<10;i++)a.enlist(new UUID(7,i),i,i<4?1:2,i,64,8,24);
        check(a.roll.size()==10&&a.roll.get(0).leader&&a.roll.get(4).leader,"formation leaders");
        var shield=a.roll.get(0);
        check(a.arrange(shield,3,true)&&a.roll.get(1).leader&&shield.leader,"split and replace");
        check(a.arrange(shield,1,true)&&!a.roll.get(1).leader,"merge and promote");
        var order=new Army.Order();order.task=Army.Task.HOLD;order.number=a.next++;
        order.issuer=new UUID(5,2);order.radius=12;
        shield.order=order;shield.receipt=order.number;
        check(!a.arrange(shield,2,true),"cannot borrow a commanded man");
        var gson=new Gson();
        m=gson.fromJson(gson.toJson(m),Expanse.class);m.validate();a=m.army;
        check(a.roll.get(0).order.number==1&&a.roll.get(4).arrows==32,"reload");
        a.roll.get(1).leader=true;bad(m);a.roll.get(1).leader=false;
        a.roll.get(1).person=shield.person;bad(m);a.roll.get(1).person=new UUID(7,1);
        a.dismiss(a.roll.get(0));
        check(a.roll.get(1).leader&&a.find(shield.person)==null,"confirmed death");
        var relief=a.enlist(new UUID(8,11),0,1,0,64,8,24);
        check(relief.order==null&&!relief.leader,"no inherited orders or leadership");
        m.validate();
        // Guard slot ranges must stay strictly disjoint across uncapped town IDs,
        // wild road patrols (10000..10000+0x7fffff), wanted squads (8200..8243) and battles (5000..7047).
        for(int s=0;s<1000;s++)check(!Army.stationSlot(s),"fixed post "+s);
        for(int s=5000;s<7048;s++)check(!Army.stationSlot(s),"battle slot "+s);
        for(int s=8200;s<=8244;s++)check(!Army.stationSlot(s),"wanted squad slot "+s);
        for(int off:new int[]{0,1,6,60,1000,100000,0x7fffff})
            check(!Army.stationSlot(10000+off)&&Army.postTown(10000+off)==0&&Army.serviceTown(10000+off)==0,"wild patrol "+(10000+off));
        for(int town:new int[]{1,32,33,250,800,1000,LandGrid.PARCELS}){
            int st0=Army.stationPost(town,0),stN=Army.stationPost(town,Expedition.SIZE-1);
            int esc0=Army.escortPost(town,0),esc2=Army.escortPost(town,2);
            check(Army.stationSlot(st0)&&Army.stationSlot(stN)&&!Army.stationSlot(esc0)&&!Army.stationSlot(esc2),"station/escort range "+town);
            check(st0>10000+0x7fffff&&esc0>stN&&Army.postTown(st0)==0&&Army.postTown(esc0)==0&&
                Army.serviceTown(st0)==0&&Army.serviceTown(esc0)==0&&!Army.address(st0)&&!Army.address(esc0),"disjoint prefixes "+town);
        }
        System.out.println("Army: split, merge, leadership, detach, death, re-entry, disjoint slots and damaged rolls pass");
    }
}
