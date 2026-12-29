package realm.kingdoms;

import java.util.*;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Real named Minecraft buffer, no game instance or save. */
public final class ExpansionCodecChecks {
    private static void same(Object sent,Object received,FriendlyByteBuf buf){
        if(!sent.equals(received)||buf.isReadable())throw new AssertionError(sent+" -> "+received);
        buf.clear();
    }
    public static void main(String[] args){
        var b=new FriendlyByteBuf(Unpooled.buffer());
        try{
            int town=320,site=Justice.FRONTIER+town,post=Army.townPost(town,4);
            var atlas=new AtlasFrames();
            var body=new byte[2*AtlasFrames.FRAME+127];
            new Random(136).nextBytes(body);
            for(int start=0;start<body.length;start+=AtlasFrames.FRAME){
                var frame=Chronicle.Report.frame(true,Expanse.Launch.READY,body,start);
                frame.write(b);
                var read=Chronicle.Report.read(b);
                byte[] decoded=atlas.accept(read.size(),read.offset(),read.data());
                if(!read.grant()||read.launch()!=Expanse.Launch.READY||b.isReadable()||
                   (start+AtlasFrames.FRAME<body.length?decoded!=null:!Arrays.equals(decoded,body)))
                    throw new AssertionError("atlas frame "+start);
                b.clear();
            }
            var entry=new Reputation.Entry(site,Justice.CLEAR,"橙湾",Reputation.Notice.OPEN,0,0,false,false);
            entry.write(b);same(entry,Reputation.Entry.read(b),b);
            var row=new Reputation.Row(1,0,50,0,false,1,StatusNote.Rank.TRAVELLER,
                StatusNote.RowNote.NONE,"",StatusNote.RowNote.NONE,"",new Reputation.Timers(-1,-1),
                new Reputation.Recovery(Reputation.Advice.TOWN,1),false,false,TradeStatus.OK,
                Collections.nCopies(320,entry),List.of());
            var personal=new Reputation(0,site,"",Collections.nCopies(11,row));
            personal.write(b);same(personal,Reputation.read(b),b);
            var sim=new Expanse();
            for(int n=1;n<=320;n++){
                var t=new Expanse.Town(0,true);t.name="镇"+n;t.id=n;sim.towns.add(t);
            }
            sim.realms[0].fiscal.post(1,12);
            sim.realms[0].fiscal.close(Expanse.DAY);
            sim.realms[0].fiscal.state=Fiscal.State.TIGHT;
            var map=Chronicle.view(sim);byte[] received=null;
            for(int start=0;start<map.length;start+=AtlasFrames.FRAME){
                Chronicle.Report.frame(true,Expanse.Launch.READY,map,start).write(b);
                var frame=Chronicle.Report.read(b);
                received=atlas.accept(frame.size(),frame.offset(),frame.data());b.clear();
            }
            if(!Chronicle.decode(received).town(320).name.equals("镇320"))throw new AssertionError("map");
            var f=Chronicle.decode(received).realms[0].fiscal;
            if(!f.stressed()||f.samples()!=1||f.net(1)!=12)throw new AssertionError("fiscal view");
            if(new String(received,java.nio.charset.StandardCharsets.UTF_8).contains("woodToday"))
                throw new AssertionError("internal lease in atlas");
            var options=new MarchWire.Options(0,site,-1,0,1,post,Expedition.Duty.MARCH,12,25,12,1,319);
            var march=new MarchWire.Request(1,2,MarchWire.Action.PREVIEW,options);
            MarchWire.write(march,b);same(march,MarchWire.read(b),b);
            var place=new MarchWire.Place(site,Expedition.Kind.TOWN,0,40,50,"远方",10,true);
            var ready=Expedition.Result.READY;
            var page=new MarchWire.Page(1,2,10,options,ready,ready,null,place,null,320,List.of(place),
                Collections.nCopies(Army.GROUPS,300),1000,5,4,5,6,7,8,0,List.of(),null,List.of());
            MarchWire.page(page,b);same(page,MarchWire.decode(b),b);
            var army=new MilitaryWire.Page(1,2,3,319,320,new MilitaryWire.Strength(15,1600,1024,2,1,1),200,post,false,List.of(),
                Collections.nCopies(Army.GROUPS,new MilitaryWire.Squad(400,300,1,0,0,false,false)),
                Army.State.READY,0,320,1,"");
            MilitaryWire.writePage(army,b);same(army,MilitaryWire.readPage(b),b);
            var query=MilitaryWire.Request.view(1,false,319,-1);
            MilitaryWire.write(query,b);same(query,MilitaryWire.read(b),b);
            var draft=new Works.Draft(Works.Kind.HOME,1,64,2,0,2,100,0);
            var works=new BuildingWire.Query(1,2,BuildingWire.Action.LIST,0,site,0,draft);
            works.write(b);same(works,BuildingWire.Query.read(b),b);
            var status=new Accession.Invite(101,true,255,StatusNote.Code.FOUND_PREPARING,new Expanse.Founding(5,2,1,0,1,1));
            Chronicle.writeInvite(status,b);
            var decoded=Chronicle.invitation(b);
            if(decoded.ticket()!=101||decoded.problem()!=status.problem()||!decoded.locked()||
                !decoded.signed().same(status.signed())||b.isReadable())throw new AssertionError("signing confirmation");
            b.clear();
            var at=new BlockPos(23,73,41);
            var guide=new ShopGuide(15,List.of(new ShopGuide.Entry(at,at.north(),ShopGuide.State.AWAY,
                "店主",200,at.east(31)),new ShopGuide.Entry(at.west(6),at.west(7),ShopGuide.State.VACANT,"",-1,null)),at);
            guide.write(b);same(guide,ShopGuide.read(b),b);
            var stock=new ShopGuide.Stock(ShopGuide.StockState.IN_STOCK,5,true);
            var extended=new ShopGuide(site,List.of(new ShopGuide.Entry(at,at.north(),ShopGuide.State.OPEN,
                "Keeper",201,at.north(),stock)),at);
            extended.write(b);same(extended,ShopGuide.read(b),b);
            try{new ShopGuide.Entry(at,at,ShopGuide.State.RESTRICTED,"",-1,null,stock);
                throw new AssertionError("restricted stock leaked");}catch(IllegalArgumentException expected){}
            try{new ShopGuide(Justice.LAST_SITE+1,List.of(),null);throw new AssertionError("unbounded guide");}
            catch(IllegalArgumentException expected){}
            for(var why:List.of(ShopGuide.State.ALARM,ShopGuide.State.RESTRICTED,ShopGuide.State.RESTING)){
                try{new ShopGuide.Entry(at,at,why,"hidden",4,at);throw new AssertionError("restricted location sent");}
                catch(IllegalArgumentException expected){}
            }
            var denied=new Accession.Invite(101,true,255,StatusNote.Code.FOUND_NO_ROOM,null);
            Accession.receive(denied);Accession.receive(new Accession.Invite(101,true,255,StatusNote.Code.NONE,null));
            if(Accession.invitation!=denied)throw new AssertionError("heartbeat cleared denial before inventory");
            Accession.invitation=null;
            var camp=new BuildingWire.Page(66,0,BuildingWire.Action.PREVIEW,Works.Reason.SUPPLIES,at,false,
                new Works.Draft(Works.Kind.FARM,23,73,41,0,1,48,0),0,0,0,0,0,Works.Phase.DRAFT,Works.Reason.OK,
                false,0,0,0,0,0,0,44,31,12,0,0,0,0,at,0,0,at,Works.Reason.OK,0,Fiscal.Impact.EMPTY,List.of());
            camp.write(b);same(camp,BuildingWire.Page.read(b),b);
            var strength=new MilitaryWire.Strength(15,5,2,2,1,0);
            var flow=new CivicWire.Flow(1,2,3,4,1024,25,7,1,0,5,31,42,true,9,5,strength);
            var payments=List.of(new CivicWire.Row("#7","block.minecraft.sand",at,-1,0,0,15,8,9,48),
                new CivicWire.Row("#9","item.minecraft.bread",at.east(9),-1,0,0,16,-3,5,1));
            var accounts=new CivicWire.Page(123,true,2,0,0,1,2,3,9,1,flow,CivicWire.Summary.EMPTY,payments);
            accounts.write(b);same(accounts,CivicWire.Page.read(b),b);
            if(strength.unavailable()!=0||strength.busy()!=3)throw new AssertionError("overlapping guards");
            try{
                new CivicWire.Page(123,false,0,0,0,0,0,0,0,0,flow,CivicWire.Summary.EMPTY,List.of());
                throw new AssertionError("private budget visible to visitor");
            }catch(IllegalArgumentException expected){}
            try{
                new MilitaryWire.Strength(15,5,2,3,1,0);
                throw new AssertionError("double counted guards");
            }catch(IllegalArgumentException expected){}
            var civic=new CivicWire.Query(5,CivicWire.Book.PEOPLE,site,1,0);
            civic.write(b);same(civic,CivicWire.Query.read(b),b);
            var court=new RoyalPages.Query(2,RoyalPages.Section.EVENTS,0,1,-1,0);
            var milestone=new RoyalPages.Milestone(1,10,town,-1,"橙湾",0,Annals.Kind.TOWN,true);
            var history=new RoyalPages.History(false,List.of(1),1,List.of(),List.of(milestone));
            var events=new RoyalPages.Page(court,1,10,true,null,history);
            RoyalWire.write(events,b);same(events,RoyalWire.read(b),b);
            var trade=new TradeView(1,2,true,site,"橙湾","",0,0,0,1,0,0,0,0,0,TradeStatus.OK,0,List.of(),List.of(),List.of(),MarketGoods.Industry.FISHERY_RIVER);
            trade.write(b);same(trade,TradeView.read(b),b);
            var rows=MarketGoods.LINES.values().stream().map(l->new TradeView.Row(l.id(),11,0,2,0,0,20,false,0,0,0,TradeStatus.OK)).toList();
            if(rows.size()<128)throw new AssertionError("missing extended catalogue");
            var large=new TradeView(4,5,true,4,"Markets","Smith",1,1,Goods.ALL,1,200,0,0,0,0,TradeStatus.OK,0,rows,List.of(),List.of(),MarketGoods.Industry.MINING);
            large.write(b);same(large,TradeView.read(b),b);
            var request=new TradeView.Request(4,5,rows.size()-1,2);
            request.write(b);same(request,TradeView.Request.read(b),b);
            var talk=new ParleyWire.Page(1,2,0,3,new UUID(0,1),0,site,"橙湾",ParleyWire.Reply.values()[0],"",0,0,0,0,0);
            talk.write(b);same(talk,ParleyWire.Page.read(b),b);
            System.out.println("Expansion codecs PASS: three frames, site "+site+", guard "+post+", 320 pages");
        }finally{b.release();}
    }
}
