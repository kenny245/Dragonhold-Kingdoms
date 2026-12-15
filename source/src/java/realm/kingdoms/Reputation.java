package realm.kingdoms;

import java.util.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;
import static realm.kingdoms.Justice.*;

/** The only client action is a request to pay a specific, unchanged personal debt.
 * No witness identifiers, player list, town-assignment data or pursuit targets are sent. */
public record Reputation(int current,int seat,String news,List<Row> rows){
    public static final int COIN_COST=800;
    public record Row(int score,int debt,int loyalty,int deaths,boolean revolt,long stamp,
                      String rank,String recent,String thanks,String recovery,boolean pay,boolean coins,TradeStatus coinStatus,List<Entry> towns,List<String> history){}
    public record Entry(int key,int grade,String site,String detail){}
    private record Offer(int flag,int due,long stamp,boolean coin){
        static Offer read(FriendlyByteBuf b){
            if(b.readableBytes()!=11)throw new IllegalArgumentException("Invalid relief request");
            int h=b.readUnsignedByte(),debt=b.readUnsignedByte();long stamp=b.readLong();int method=b.readUnsignedByte();
            if(!realm(h)||debt>MAX_DEBT||method>1)throw new IllegalArgumentException("Invalid relief quote");
            return new Offer(h,debt,stamp,method==1);
        }
    }
    private static final SimpleChannel BUS=NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryParse(Kingdoms.ID+":accord"),()->"2","2"::equals,"2"::equals);
    public static volatile Reputation currentBook;
    static void register(){
        BUS.registerMessage(0,Reputation.class,Reputation::write,Reputation::read,(report,ctx)->{
            var net=ctx.get();net.enqueueWork(()->currentBook=report);net.setPacketHandled(true);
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
        b.writeByte(current);b.writeShort(seat);b.writeUtf(news,96);
        for(var r:rows){
            b.writeByte(r.score);b.writeByte(r.debt);b.writeByte(r.loyalty);
            b.writeVarInt(r.deaths);b.writeBoolean(r.revolt);b.writeLong(r.stamp);
            b.writeUtf(r.rank,32);b.writeUtf(r.recent,96);b.writeUtf(r.thanks,96);b.writeUtf(r.recovery,96);
            b.writeBoolean(r.pay);b.writeBoolean(r.coins);b.writeByte(r.coinStatus.ordinal());b.writeByte(r.history.size());
            for(String line:r.history)b.writeUtf(line,96);
            b.writeByte(r.towns.size());
            for(var t:r.towns){
                b.writeByte(t.key);b.writeByte(t.grade);b.writeUtf(t.site,40);b.writeUtf(t.detail,96);
            }
        }
    }
    static Reputation read(FriendlyByteBuf b){
        int h=b.readByte(),here=b.readShort();String news=b.readUtf(96);
        List<Row> rows=new ArrayList<>();
        for(int i=0;i<11;i++){
            int score=b.readByte(),debt=b.readUnsignedByte(),loyalty=b.readByte(),dead=b.readVarInt();
            boolean rebellion=b.readBoolean();long last=b.readLong();
            String rank=b.readUtf(32),recent=b.readUtf(96),thanks=b.readUtf(96),recovery=b.readUtf(96);
            boolean ok=b.readBoolean(),coins=b.readBoolean();
            int reason=b.readUnsignedByte();
            if(reason>=TradeStatus.values().length)throw new IllegalArgumentException("Bad relief status");
            int n=b.readUnsignedByte();
            if(n>8)throw new IllegalArgumentException("Bad court history");
            List<String> history=new ArrayList<>();
            for(int j=0;j<n;j++)history.add(b.readUtf(96));
            int count=b.readUnsignedByte();
            if(count>36)throw new IllegalArgumentException("Bad station count");
            var local=new ArrayList<Entry>();
            for(int k=0;k<count;k++)local.add(new Entry(b.readUnsignedByte(),b.readUnsignedByte(),b.readUtf(40),b.readUtf(96)));
            rows.add(new Row(score,debt,loyalty,dead,rebellion,last,rank,recent,thanks,recovery,ok,coins,TradeStatus.values()[reason],List.copyOf(local),List.copyOf(history)));
        }
        return new Reputation(h,here,news,List.copyOf(rows));
    }
    static String left(long when,long now){
        return (Math.max(0,when-now)+19)/20+" 秒";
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
        String info=switch(grade){
            case WANTED->f.revolt?"叛军据守 · 禁止靠近":"已接通缉令 · 见面追捕";
            case EXPEL->"驱逐 · "+left(m.returnAt(),now)+"后可返回 · "+left(trade,now)+"后可交易";
            case REFUSE->"可返回 · 拒市还剩 "+left(trade,now);
            case OBSERVE->"卫兵观察 · 报价提高";
            default->f!=null&&f.trade(key,now)<0?"可通行 · 优待价":"可通行 · 正常交易";
        };
        if(arriving!=Long.MAX_VALUE&&grade!=WANTED)
            info=grade>=REFUSE?info+" · 文书在途":"通缉文书在途 · 约 "+left(arriving,now);
        if(sealed>now){
            c.refreshAt(sealed);
            if(grade<REFUSE)info="全镇警报 · 暂停交易 "+left(sealed,now);
            else info+=" · 封街";
            grade=Math.max(grade,OBSERVE);
        }else if(grade<REFUSE&&arriving==Long.MAX_VALUE){
            for(var s:c.response.alarms)if(s.local&&s.gate==key&&s.ends>now){
                info=s.proven&&id.equals(s.culprit)?"警戒中 · 已认出你 "+left(s.ends,now):"调查中 · 身份未明";
                grade=Math.max(grade,OBSERVE);break;
            }
        }
        return new Entry(key,grade,site.label(),info);
    }
    static Reputation make(Court c,ServerPlayer player){
        UUID who=player.getUUID();long now=c.time();
        Place here=c.map.at(player.getBlockX(),player.getBlockZ());
        boolean owner=Court.owner(player);
        List<Row> rows=new ArrayList<>();
        String news=c.book.bulletin;
        if(news.isEmpty()||now-c.book.bulletinAt>3600)news="各国独立记案。按 R 返回图志。";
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
            String rank=rebel?"叛乱":debt>0?"通缉":worst>=EXPEL?"驱逐":worst>=REFUSE?"拒市":
                    worst==OBSERVE?"警戒":score>=50?"英雄":score>=20?"恩人":score>=10?"友善":score<0?"戒备":"旅客";
            String recent=f==null||f.cause.isEmpty()?"没有已确认的过错":f.where+" · "+f.cause;
            if(debt>0&&!f.felony.isEmpty())recent=f.felony+" · 通缉中";
            String thanks=f==null||f.grace.isEmpty()?"尚无救护记录":f.grace+" · 累计 "+f.goodDeeds+" 次";
            String recovery="潜行持面包右击伤员；击退真正威胁居民的敌人。";
            if(h==0){
                if(c.watch.frontier==null)recovery="此世界未启用橙旗拓境。";
                else if(rebel)recovery="清偿重案并恢复到 40 民心，方可平息叛乱。";
                else if(f!=null&&f.riotAt>0)recovery="危机！"+left(f.riotAt,now)+"内恢复到 13 民心以免叛乱。";
                else if(loyalty<72)recovery="救人、守城，或在平静的橙旗城镇停留一分钟。";
                else if(loyalty>=85)recovery="民心旺盛，建设加快，下一支开拓队更早出发。";
            }
            if(h==0&&f!=null&&f.riotAt>now)thanks="距叛乱 "+left(f.riotAt,now)+"，民心必须回升到 13";
            long runner=c.law.firstReport(who,h);
            if(runner!=Long.MAX_VALUE){
                recent="有人正在报信 · 最快 "+left(runner,now)+" 后抵达";
                if(debt==0)rank="待报";
            }
            if(f!=null&&f.needsRelief(h,now)){
                var decision=owner?c.payment(player,h):Court.Payment.denied("赈济须由单人世界主人办理。");
                payment=decision.allowed();coins=decision.coins();coinStatus=decision.coinStatus();
                recovery=payment||coins?(debt>0?"一次赔偿抵一份重案。普通战功不能抵罪。":"可用赈济化解怨气，也可救助居民。"):decision.message();
            }
            if(h==Crown.WOLVES){
                rank="敌对";recent="绯狼团主动劫掠，正当自卫不会获罪。";
                thanks="绯狼团不接受赈济，也不参与诸国通缉。";
                recovery="保护居民免遭劫掠，可以获得当地信任。";
            }
            rows.add(new Row(score,debt,loyalty,f==null?0:f.dead,rebel,f==null?0:f.quoteStamp(),
                    rank,recent,thanks,recovery,payment,coins,coinStatus,List.copyOf(towns),f==null?List.of():List.copyOf(f.history)));
        }
        return new Reputation(here==null?-1:here.house(),here==null?-1:here.key(),news,List.copyOf(rows));
    }
    static void send(Court court,ServerPlayer player){
        BUS.send(PacketDistributor.PLAYER.with(()->player),make(court,player));
    }
}
