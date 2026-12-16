package realm.kingdoms;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import static realm.kingdoms.Expanse.*;
import static realm.kingdoms.ForgeCheck.say;

/** A deliberately saturated register. DTO size and identity checks use the
 * production packet codec. This fixture does not physically load 32 towns. */
final class FullAtlas {
    static void run(Scenario a){
        var ledger=new Ledger();var m=ledger.sim;
        m.turn=20000;m.charter=true;
        for(var r:m.realms){
            r.grain=340;r.wood=330;r.stone=315;r.launches=4;
            for(var n:r.peers.members)for(int j=0;j<4;j++)
                n.remember(m.turn,Peerage.Deed.AID,r.peers.ruler);
            for(int i=0;i<4;i++){
                var t=new Town();
                t.id=m.towns.size()+1;t.x=864+i*320;t.z=800+r.id*192;
                t.stage=t.made=6;t.surveyed=true;t.base=68;t.name="远山长谷"+t.id;
                t.builder=t.occupier=r.id;t.residents=15;t.households=6;t.order=75;
                m.towns.add(t);
                int lord=r.peers.members.get(i+(r.id==0?0:1)).id;
                a.ok(Manors.appoint(m,r.id,t,lord),"one governor");
                t.local.grain=140;t.accounts.owed=50;t.accounts.levy(m,t,20);
                t.accounts.supply(m,t,1,20);
                t.accounts.notice="部分履行 · 起运 20，欠 30 · 当时存粮 100，须留 80，先交 20，余 30 请延期";
                for(int job=1;job<=3;job++)a.ok(m.harvested(t,job)!=null,"pending trade");
                t.service=new Service(0,0,m.turn+8,new UUID(987,t.id),11);
                var d=Decree.request(m,t,Decree.Action.FOCUS,2,0);
                a.ok(d.apply(m,r.id).isEmpty(),"local guidance");
                t.writ.answer(m,t,false);
                t.lastJob="修缮木石各 4，民心 +8";
            }
        }
        for(int i=0;i<100;i++)m.note(i%8,-1,4,m.town(i%32+1),
            "远山长谷 · 先锋作战后暂缓施工，受援队伍已抵达本镇，余粮转运至王都，旧任已卸任，新领主接管。");
        var read=Ledger.read(ledger.save(new CompoundTag())).sim;
        var buf=new FriendlyByteBuf(Unpooled.buffer());
        try{
            var plain=Chronicle.view(read);
            new Chronicle.Report(true,Launch.LIMIT_REACHED,plain).write(buf);
            var view=Chronicle.decode(Chronicle.Report.read(buf).data());
            a.ok(view.log.size()==100&&view.towns.size()==LIMIT&&view.town(32).service.away&&
                view.town(32).accounts.aid.remaining()==20&&buf.readableBytes()==0,"full report survives codec");
            String text=new String(plain,StandardCharsets.UTF_8);
            a.ok(!text.contains("migrantIds")&&!text.contains("\"health\"")&&!text.contains("\"person\"")&&
                !text.contains("promisedTo")&&!text.contains(new UUID(987,1).toString()),"private identities and wounds absent");
            say("P3 CP8 full atlas bytes="+plain.length+" 32 fiefs, 32 levies, 64 live waybills, 96 local lots, 100 notices");
        }finally{buf.release();}
    }
}
