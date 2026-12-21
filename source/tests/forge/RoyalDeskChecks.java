package realm.kingdoms;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import static realm.kingdoms.Diplomacy.*;
import static realm.kingdoms.ForgeCheck.say;
import static realm.kingdoms.FrontierWorld.*;
import static realm.kingdoms.RoyalPages.*;

/** Real buffer types, host checks and session lifetime. No client static
 * selection, whole-world history or speculative balance is sent to the host. */
final class RoyalDeskChecks {
    private final Scenario a;
    private final FrontierWorld x;
    private final RoyalDesk desk;
    private int peak,pages;
    RoyalDeskChecks(Scenario a)throws Exception{
        this.a=a;x=new FrontierWorld(a);
        x.prepare(X,Z,4);x.base();desk=x.f.royal;
    }
    private void check(boolean ok,String text){x.expect(ok,text);}
    private static void reject(Runnable read){
        try{read.run();throw new AssertionError("Malformed royal request accepted");}
        catch(IllegalArgumentException|IndexOutOfBoundsException expected){}
    }
    private Page codec(Page view){
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try{
            RoyalWire.write(view,b);int n=b.readableBytes();
            peak=Math.max(n,peak);pages++;
            var decoded=RoyalWire.read(b);
            check(n<RoyalWire.LIMIT&&b.readableBytes()==0&&decoded.equals(view),"page round trip "+view.query());
            b.readerIndex(0);b.writerIndex(n-1);
            reject(()->RoyalWire.read(b));
            return decoded;
        }finally{b.release();}
    }
    private void malformed(){
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try{
            var q=new Query(99,Section.REIGNS,0,1,ALL,1);
            RoyalWire.query(q,b);check(b.readableBytes()==16&&RoyalWire.open(b).equals(q),"fixed-size request");
            for(int ix:new int[]{8,9,10,15}){
                b.clear();RoyalWire.query(q,b);b.setByte(ix,255);
                reject(()->RoyalWire.open(b));
            }
            b.clear();RoyalWire.query(q,b);b.writeByte(0);reject(()->RoyalWire.open(b));
            b.clear();b.writeZero(RoyalWire.LIMIT+1);reject(()->RoyalWire.read(b));
            var s=new RoyalWire.Signature(10,99,Action.TRUCE);
            b.clear();RoyalWire.sign(s,b);
            check(b.readableBytes()==17&&RoyalWire.signature(b).equals(s),"fixed-size signature");
            b.clear();RoyalWire.sign(s,b);b.setByte(16,200);reject(()->RoyalWire.signature(b));
            b.clear();RoyalWire.sign(s,b);b.writeByte(0);reject(()->RoyalWire.signature(b));
            reject(()->new Query(0,Section.TREATIES,1,2,ALL,0));
            reject(()->new Query(1,Section.TREATIES,0,10,ALL,0));
            reject(()->new Query(1,Section.EVENTS,7,7,ALL,0));
            reject(()->new Query(1,Section.THRONE,1,2,4,0));
            reject(()->new Query(1,Section.EVENTS,0,1,ALL,Integer.MAX_VALUE));
        }finally{b.release();}
    }
    private static RoyalWire.Signature open(Page view){
        return new RoyalWire.Signature(view.query().id(),view.token(),Action.OPEN);
    }
    private void permission(){
        var viewer=new FakePlayer(a.w,new GameProfile(new UUID(305,305),"CourtVisitor"));
        a.w.addNewPlayer(viewer);
        var q=new Query(901,Section.TREATIES,0,1,ALL,0);
        String baseline=BookIO.JSON.toJson(x.m);
        var host=codec(desk.open(x.hero,q));var guest=codec(desk.open(viewer,q));
        check(host.owner()&&!guest.owner()&&host.token()!=guest.token(),"session bound to the viewer");
        check(!desk.queue(viewer,open(host)),"another player's quote");
        check(desk.queue(viewer,open(guest))&&desk.decide(viewer).result()==Result.READ_ONLY,"guest cannot sign");
        desk.remove(viewer.getUUID());a.w.removePlayerImmediately(viewer,Entity.RemovalReason.DISCARDED);
        var foreign=codec(desk.open(x.hero,new Query(902,Section.TREATIES,1,3,ALL,0)));
        check(!desk.queue(x.hero,open(host)),"previous page is closed");
        check(desk.queue(x.hero,open(foreign))&&desk.decide(x.hero).result()==Result.READ_ONLY,
            "host cannot sign on behalf of another kingdom");
        var hidden=desk.open(x.hero,new Query(903,Section.THRONE,0,1,ALL,0));
        check(desk.queue(x.hero,open(hidden))&&desk.decide(x.hero).result()==Result.READ_ONLY,
            "no signature from a historical page");
        var cancelled=desk.open(x.hero,q);
        check(desk.queue(x.hero,open(cancelled)),"pending before close");
        desk.close(x.hero,q.id());
        check(desk.decide(x.hero)==null&&!desk.queue(x.hero,open(cancelled)),"closed request cancelled");
        var moved=desk.open(x.hero,q);
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(x.hero,Level.OVERWORLD,Level.NETHER));
        check(!desk.queue(x.hero,open(moved)),"dimension changed");
        var before=desk.open(x.hero,q);
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(x.hero,false));
        check(!desk.queue(x.hero,open(before)),"respawn revokes quote");
        var expired=desk.open(x.hero,q);a.tableTime(a.c.time()+601);
        check(desk.queue(x.hero,open(expired))&&desk.decide(x.hero).result()==Result.STALE,"session expired");
        check(baseline.equals(BookIO.JSON.toJson(x.m)),"denials must not change business state");
        var waiting=desk.open(x.hero,q);
        check(desk.queue(x.hero,open(waiting)),"offer queued for tick end");
        var ruler=x.m.realms[1].peers;
        check(Decree.designate(x.m,1,41).apply(x.m,1).isEmpty(),"designated");
        Succession.deaths(x.m,List.of(ruler.find(ruler.ruler)));
        check(desk.decide(x.hero).result()==Result.STALE&&x.m.diplomacy.pair(0,1).pending==null,
            "same-tick transfer before signature");
        var open=codec(desk.open(x.hero,q));var s=open(open);
        check(desk.queue(x.hero,s)&&!desk.queue(x.hero,s),"one action per displayed quote");
        var reply=codec(desk.decide(x.hero));
        check(reply.result()==Result.OK&&!desk.queue(x.hero,s)&&desk.decide(x.hero)==null,"reply consumed old nonce");
        check(((Treaties)reply.content()).letter().term()==Action.OPEN,"the new letter is visible");
        check(desk.queue(x.hero,open(reply))&&desk.decide(x.hero).result()!=Result.OK,"a duplicate offer is not legal");
        MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(x.hero));
        check(!desk.queue(x.hero,open(reply)),"logout deletes session");
    }
    private void archive(){
        var ledger=new Ledger();
        var m=ledger.sim;
        for(int i=0;i<48;i++){
            m.turn=80*i;
            for(int h=1;h<8;h++){
                var p=m.realms[h].peers;
                Succession.deaths(m,List.of(p.find(p.ruler)));
            }
            m.turn+=3;
            for(int h=0;h<8;h++){
                var r=m.realms[h];
                r.peers.line.step(m,r);
                r.peers.fillVacancy(h);
                if(i<32)check(m.expanded(h,i),"first completion");
            }
        }
        String saved=BookIO.JSON.toJson(m);
        m=Ledger.read(ledger.save(new net.minecraft.nbt.CompoundTag())).sim;
        check(saved.equals(BookIO.JSON.toJson(m)),"folded history persisted without replay");
        long id=1000;
        for(int h=0;h<8;h++)for(var section:Section.values()){
            int partner=h==0?1:0;
            int count=1,lines=0;
            for(int index=0;index<count;index++){
                var q=new Query(id++,section,h,partner,ALL,index);
                var p=codec(RoyalPages.issue(m,q,id,true,null));
                if(p.content() instanceof History history){
                    count=history.pages();lines+=history.events().size()+history.rulers().size();
                    if(index==0)for(int filter:history.dynasties()){
                        var scoped=new Query(id++,section,h,partner,filter,0);
                        var result=(History)codec(RoyalPages.issue(m,scoped,id,true,null)).content();
                        check(result.events().stream().allMatch(e->e.dynasty()==filter)&&
                            result.rulers().stream().allMatch(r->r.dynasty()==filter),"dynasty selection");
                    }
                }
            }
            if(section==Section.REIGNS)check(lines==(h==0?1:Annals.REIGNS),"reign page count");
            if(section==Section.EVENTS)check(lines==Annals.EVENTS,"milestone page count");
        }
        check(saved.equals(BookIO.JSON.toJson(m))&&!m.expanded(1,0),"history views do not replay receipts");
        byte[] map=Chronicle.view(m);
        String text=new String(map,StandardCharsets.UTF_8);
        for(String key:List.of("annals","reigns","legacyMemories","periods","pending","recipient","retry","credit"))
            check(!text.contains("\""+key+"\""),"non-public field "+key);
        check(map.length<=AtlasFrames.MAX&&Chronicle.decode(map).foes(1,2),"map budget");
        say("GOV-03 pages="+pages+" largest="+peak+"/"+RoyalWire.LIMIT+" map="+map.length+" ledger="+
            saved.getBytes(StandardCharsets.UTF_8).length+" checks="+a.checks);
    }
    static void run(Scenario a)throws Exception{
        var test=new RoyalDeskChecks(a);
        test.malformed();test.permission();test.archive();
        say("GOV-02/03 owner, visitor, stale quote, unsigned replacement, dimensions, logout and bounded archives PASS");
    }
}
