package realm.kingdoms;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import static realm.kingdoms.Justice.*;

/** The only client action is a request to pay a specific, unchanged personal debt.
 * No witness identifiers, player list, town-assignment data or pursuit targets are sent. */
public record Reputation(int current,int seat,String news,List<Row> rows){
    public static final int COIN_COST=800;
    static final int MAX_BYTES=960*1024;
    private static final long MAX_SECONDS=Long.MAX_VALUE/20+1;
    /** Public decisions only. The client neither parses court prose nor advances its own timer. */
    public enum Advice {
        HELP, INACTIVE, REBELLION, RIOT, CALM, THRIVING, WOLVES, COMPENSATE, DONATE,
        HOST, SURVIVAL, COMBAT, PURSUIT, CLEAR, TESTIMONY, COOLDOWN, EMERALDS, TOWN
    }
    public record Recovery(Advice kind,long value){
        Recovery(Advice kind){this(kind,0);}
        public Recovery{
            if(value<0||value>MAX_SECONDS)throw new IllegalArgumentException("Bad relief value");
        }
        static long seconds(long when,long now){
            long ticks=Math.max(0,when-now);
            return ticks/20+(ticks%20==0?0:1);
        }
        void write(FriendlyByteBuf b){
            b.writeByte(kind.ordinal());b.writeVarLong(value);
        }
        static Recovery read(FriendlyByteBuf b){
            int code=b.readUnsignedByte();
            if(code>=Advice.values().length)throw new IllegalArgumentException("Bad relief advice");
            return new Recovery(Advice.values()[code],b.readVarLong());
        }
        public TranslatableComponent message(){
            String key="dragonkingdoms.relief.advice."+kind.name().toLowerCase(Locale.ROOT);
            return switch(kind){
                case EMERALDS->new TranslatableComponent(key,COST,value);
                case COMBAT,COOLDOWN,RIOT->new TranslatableComponent(key,value);
                default->new TranslatableComponent(key);
            };
        }
    }
    /** A missing timer is distinct from a message due this second. */
    public record Timers(long testimony,long riot){
        public Timers{
            if(testimony< -1||testimony>MAX_SECONDS||riot< -1||riot>MAX_SECONDS)
                throw new IllegalArgumentException("Bad notice timer");
        }
        void write(FriendlyByteBuf b){b.writeVarLong(testimony+1);b.writeVarLong(riot+1);}
        static Timers read(FriendlyByteBuf b){return new Timers(b.readVarLong()-1,b.readVarLong()-1);}
    }
    public record Row(int score,int debt,int loyalty,int deaths,boolean revolt,long stamp,
                      StatusNote.Rank rankCode,StatusNote.RowNote recentKind,String recentText,
                      StatusNote.RowNote thanksKind,String thanksText,Timers timers,Recovery recovery,
                      boolean pay,boolean coins,TradeStatus coinStatus,List<Entry> towns,List<String> history){
        /** Legacy Chinese view kept for diagnostics and older tests. */
        public String rank(){return StatusNote.rankServer(rankCode);}
        public String recent(){return StatusNote.recent(recentKind,recentText,false);}
        public String thanks(){return StatusNote.thanks(thanksKind,thanksText,false);}
    }
    public enum Notice { REBELS, WARRANT, EXILE, REFUSAL, WATCH, DISCOUNT, OPEN, MESSENGER, ALARM, IDENTIFIED, INVESTIGATION }
    public record Entry(int key,int grade,String site,Notice notice,long seconds,long tradeSeconds,boolean letter,boolean sealed){
        public Entry{
            if(key<0||key>Justice.LAST_SITE||grade<CLEAR||grade>WANTED||seconds<0||seconds>MAX_SECONDS||
                tradeSeconds<0||tradeSeconds>MAX_SECONDS||notice!=Notice.EXILE&&tradeSeconds!=0||
                (letter||sealed)&&grade<REFUSE)throw new IllegalArgumentException("Bad station notice");
        }
        void write(FriendlyByteBuf b){
            b.writeVarInt(key);b.writeByte(grade);b.writeUtf(site,40);
            b.writeByte(notice.ordinal());b.writeVarLong(seconds);b.writeVarLong(tradeSeconds);
            b.writeByte((letter?1:0)|(sealed?2:0));
        }
        static Entry read(FriendlyByteBuf b){
            int key=b.readVarInt(),grade=b.readUnsignedByte();String site=b.readUtf(40);
            int code=b.readUnsignedByte();long seconds=b.readVarLong(),trade=b.readVarLong();
            int flags=b.readUnsignedByte();
            if(code>=Notice.values().length||flags>3)throw new IllegalArgumentException("Bad station code");
            return new Entry(key,grade,site,Notice.values()[code],seconds,trade,(flags&1)!=0,(flags&2)!=0);
        }
        // Keep the original report available for the court and older diagnostics.
        public String detail(){
            String text=switch(notice){
                case REBELS->"叛军据守 · 禁止靠近";
                case WARRANT->"已接通缉令 · 见面追捕";
                case EXILE->"驱逐 · "+seconds+" 秒后可返回 · "+tradeSeconds+" 秒后可交易";
                case REFUSAL->"可返回 · 拒市还剩 "+seconds+" 秒";
                case WATCH->"卫兵观察 · 报价提高";
                case DISCOUNT->"可通行 · 优待价";
                case OPEN->"可通行 · 正常交易";
                case MESSENGER->"通缉文书在途 · 约 "+seconds+" 秒";
                case ALARM->"全镇警报 · 暂停交易 "+seconds+" 秒";
                case IDENTIFIED->"警戒中 · 已认出你 "+seconds+" 秒";
                case INVESTIGATION->"调查中 · 身份未明";
            };
            return text+(letter?" · 文书在途":"")+(sealed?" · 封街":"");
        }
    }
    private record Offer(int flag,int due,long stamp,boolean coin){
        static Offer read(FriendlyByteBuf b){
            if(b.readableBytes()!=11)throw new IllegalArgumentException("Invalid relief request");
            int h=b.readUnsignedByte(),debt=b.readUnsignedByte();long stamp=b.readLong();int method=b.readUnsignedByte();
            if(!realm(h)||debt>MAX_DEBT||method>1)throw new IllegalArgumentException("Invalid relief quote");
            return new Offer(h,debt,stamp,method==1);
        }
    }
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryParse(Kingdoms.ID+":accord"),()->"7","7"::equals,"7"::equals);
    public static volatile Reputation currentBook;
    static void register(){
        BUS.registerMessage(0,Reputation.class,Reputation::write,Reputation::read,(report,ctx)->{
            var net=ctx.get();
            net.enqueueWork(()->{if(net.getNetworkManager().isConnected())currentBook=report;});
            net.setPacketHandled(true);
        },Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        BUS.registerMessage(1,Offer.class,(o,b)->{b.writeByte(o.flag);b.writeByte(o.due);b.writeLong(o.stamp);b.writeBoolean(o.coin);},
            Offer::read,(o,ctx)->{
                var net=ctx.get();var p=net.getSender();
                if(p!=null&&realm(o.flag))net.enqueueWork(()->{
                    var service=Watch.court(p.level);
                    if(service==null)return;
                    service.pay(p,o.flag,o.due,o.stamp,o.coin);
                });
                net.setPacketHandled(true);
            },Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
    public static void request(int h,Row row,boolean coin){
        if((coin?row.coins:row.pay)&&realm(h))BUS.sendToServer(new Offer(h,row.debt,row.stamp,coin));
    }
    void write(FriendlyByteBuf b){
        int start=b.writerIndex();
        b.writeByte(current);b.writeInt(seat);b.writeUtf(news,96);
        for(var r:rows){
            b.writeByte(r.score);b.writeByte(r.debt);b.writeByte(r.loyalty);
            b.writeVarInt(r.deaths);b.writeBoolean(r.revolt);b.writeLong(r.stamp);
            b.writeByte(r.rankCode.ordinal());
            b.writeByte(r.recentKind.ordinal());b.writeUtf(r.recentText,96);
            b.writeByte(r.thanksKind.ordinal());b.writeUtf(r.thanksText,96);
            r.timers.write(b);r.recovery.write(b);
            b.writeBoolean(r.pay);b.writeBoolean(r.coins);b.writeByte(r.coinStatus.ordinal());b.writeByte(r.history.size());
            for(String line:r.history)b.writeUtf(line,96);
            b.writeVarInt(r.towns.size());
            for(var t:r.towns)t.write(b);
        }
        if(b.writerIndex()-start>MAX_BYTES)throw new IllegalArgumentException("Personal report too large");
    }
    static Reputation read(FriendlyByteBuf b){
        if(b.readableBytes()>MAX_BYTES)throw new IllegalArgumentException("Personal report too large");
        int h=b.readByte(),here=b.readInt();String news=b.readUtf(96);
        if(h< -1||h>10||here< -1||here>Justice.LAST_SITE)throw new IllegalArgumentException("Bad report location");
        List<Row> rows=new ArrayList<>();
        for(int i=0;i<11;i++){
            int score=b.readByte(),debt=b.readUnsignedByte(),loyalty=b.readByte(),dead=b.readVarInt();
            boolean rebellion=b.readBoolean();long last=b.readLong();
            int rankCode=b.readUnsignedByte();
            if(rankCode>=StatusNote.Rank.values().length)throw new IllegalArgumentException("Bad reputation rank");
            int recentKind=b.readUnsignedByte();String recentText=b.readUtf(96);
            int thanksKind=b.readUnsignedByte();String thanksText=b.readUtf(96);
            if(recentKind>=StatusNote.RowNote.values().length||thanksKind>=StatusNote.RowNote.values().length)
                throw new IllegalArgumentException("Bad reputation note kind");
            var timers=Timers.read(b);var recovery=Recovery.read(b);
            boolean ok=b.readBoolean(),coins=b.readBoolean();
            int reason=b.readUnsignedByte();
            if(reason>=TradeStatus.values().length)throw new IllegalArgumentException("Bad relief status");
            int n=b.readUnsignedByte();
            if(n>8)throw new IllegalArgumentException("Bad court history");
            List<String> history=new ArrayList<>();
            for(int j=0;j<n;j++)history.add(b.readUtf(96));
            int count=b.readVarInt();
            if(count<0||count>Justice.LAST_SITE+1||count>b.readableBytes()/7)throw new IllegalArgumentException("Bad station count");
            var local=new ArrayList<Entry>();
            for(int k=0;k<count;k++)local.add(Entry.read(b));
            rows.add(new Row(score,debt,loyalty,dead,rebellion,last,StatusNote.Rank.values()[rankCode],
                StatusNote.RowNote.values()[recentKind],recentText,StatusNote.RowNote.values()[thanksKind],thanksText,
                timers,recovery,ok,coins,TradeStatus.values()[reason],List.copyOf(local),List.copyOf(history)));
        }
        if(b.isReadable())throw new IllegalArgumentException("Trailing personal report data");
        return new Reputation(h,here,news,List.copyOf(rows));
    }
    private static Entry notice(Court c,Place site,UUID id,File f,long now){
        int key=site.key();
        int grade=f==null?CLEAR:f.grade(key,now);
        long arriving=c.law.nextNews(id,site.house(),key);
        Mark m=f==null?null:f.seals.get(key);
        long sealed=c.response.sealedUntil(key);
        long trade=m==null?sealed:Math.max(m.tradeAt(),sealed);
        if(grade==EXPEL)c.refreshAt(m.returnAt());
        if(grade==REFUSE||grade==EXPEL)c.refreshAt(trade);
        Notice info=switch(grade){
            case WANTED->f.revolt?Notice.REBELS:Notice.WARRANT;
            case EXPEL->Notice.EXILE;
            case REFUSE->Notice.REFUSAL;
            case OBSERVE->Notice.WATCH;
            default->f!=null&&f.trade(key,now)<0?Notice.DISCOUNT:Notice.OPEN;
        };
        boolean letter=arriving!=Long.MAX_VALUE&&grade>=REFUSE&&grade!=WANTED;
        boolean closed=sealed>now&&grade>=REFUSE;
        long seconds=grade==EXPEL?Recovery.seconds(m.returnAt(),now):grade==REFUSE?Recovery.seconds(trade,now):0;
        long tradeSeconds=grade==EXPEL?Recovery.seconds(trade,now):0;
        if(sealed>now){
            c.refreshAt(sealed);
            if(grade<REFUSE){info=Notice.ALARM;seconds=Recovery.seconds(sealed,now);}
            grade=Math.max(grade,OBSERVE);
        }else if(grade<REFUSE&&arriving!=Long.MAX_VALUE){
            info=Notice.MESSENGER;seconds=Recovery.seconds(arriving,now);
        }else if(grade<REFUSE){
            for(var s:c.response.alarms)if(s.local&&s.gate==key&&s.ends>now){
                info=s.proven&&id.equals(s.culprit)?Notice.IDENTIFIED:Notice.INVESTIGATION;
                if(info==Notice.IDENTIFIED)seconds=Recovery.seconds(s.ends,now);
                grade=Math.max(grade,OBSERVE);break;
            }
        }
        return new Entry(key,grade,site.label(),info,seconds,tradeSeconds,letter,closed);
    }
    static Reputation make(Court c,ServerPlayer player){
        UUID who=player.getUUID();long now=c.time();
        Place here=c.map.at(player.getBlockX(),player.getBlockZ());
        boolean owner=Court.owner(player);
        List<Row> rows=new ArrayList<>();
        String news=c.book.bulletin;
        if(news.isEmpty()||now-c.book.bulletinAt>3600)news="";
        for(int h=0;h<11;h++){
            var f=c.law.peek(who,h);var towns=new ArrayList<Entry>();
            boolean payment=false,coins=false;
            var coinStatus=TradeStatus.UNAVAILABLE;
            for(var site:c.map.sites.values())if(site.house()==h)towns.add(notice(c,site,who,f,now));
            int score=f==null?0:f.standing(now);
            int debt=f==null?0:f.debt;
            int loyalty=h==0?c.loyalty():-1;
            boolean rebel=h==0&&c.rebellion();
            int worst=0;
            for(var t:towns)worst=Math.max(worst,t.grade());
            StatusNote.Rank rank=rebel?StatusNote.Rank.REVOLT:debt>0?StatusNote.Rank.WANTED:worst>=EXPEL?StatusNote.Rank.EXILE:worst>=REFUSE?StatusNote.Rank.REFUSAL:
                    worst==OBSERVE?StatusNote.Rank.WATCH:score<0?StatusNote.Rank.WARY:h==0&&owner?StatusNote.Rank.SOVEREIGN:score>=50?StatusNote.Rank.HERO:score>=20?StatusNote.Rank.PATRON:score>=10?StatusNote.Rank.FRIEND:StatusNote.Rank.TRAVELLER;
            var recentKind=StatusNote.RowNote.NONE;String recentText="";
            if(f!=null&&!f.cause.isEmpty()){recentKind=StatusNote.RowNote.TEXT;recentText=f.where+" · "+f.cause;}
            if(debt>0&&!f.felony.isEmpty()){recentKind=StatusNote.RowNote.TEXT;recentText=f.felony+" · 通缉中";}
            var thanksKind=StatusNote.RowNote.NONE;String thanksText="";
            if(f!=null&&!f.grace.isEmpty()){thanksKind=StatusNote.RowNote.TEXT;thanksText=f.grace+" · 累计 "+f.goodDeeds+" 次";}
            Recovery recovery=new Recovery(Advice.HELP);
            if(h==0){
                if(c.watch.frontier==null)recovery=new Recovery(Advice.INACTIVE);
                else if(rebel)recovery=new Recovery(Advice.REBELLION);
                else if(f!=null&&f.riotAt>0)recovery=new Recovery(Advice.RIOT,Recovery.seconds(f.riotAt,now));
                else if(loyalty<72)recovery=new Recovery(Advice.CALM);
                else if(loyalty>=85)recovery=new Recovery(Advice.THRIVING);
            }
            long runner=c.law.firstReport(who,h);
            var timers=new Timers(runner==Long.MAX_VALUE?-1:Recovery.seconds(runner,now),
                h==0&&f!=null&&f.riotAt>now?Recovery.seconds(f.riotAt,now):-1);
            if(timers.testimony>=0&&debt==0)rank=StatusNote.Rank.PENDING;
            if(f!=null&&f.needsRelief(h,now)){
                var decision=Court.canSettle(player,h)?c.payment(player,h):Court.Payment.denied(Advice.HOST);
                payment=decision.allowed();coins=decision.coins();coinStatus=decision.coinStatus();
                recovery=payment||coins?new Recovery(debt>0?Advice.COMPENSATE:Advice.DONATE):decision.advice();
            }
            if(h==Crown.WOLVES){
                rank=StatusNote.Rank.HOSTILE;
                recentKind=StatusNote.RowNote.WOLVES;recentText="";
                thanksKind=StatusNote.RowNote.WOLVES;thanksText="";
                recovery=new Recovery(Advice.WOLVES);
            }
            rows.add(new Row(score,debt,loyalty,f==null?0:f.dead,rebel,f==null?0:f.quoteStamp(),
                    rank,recentKind,recentText,thanksKind,thanksText,timers,recovery,payment,coins,coinStatus,List.copyOf(towns),f==null?List.of():List.copyOf(f.history)));
        }
        return new Reputation(here==null?-1:here.house(),here==null?-1:here.key(),news,List.copyOf(rows));
    }
    static void send(Court court,ServerPlayer player){
        BUS.send(PacketDistributor.PLAYER.with(()->player),make(court,player));
    }
}
