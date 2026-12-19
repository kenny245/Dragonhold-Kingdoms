package realm.kingdoms;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import realm.kingdoms.Reputation.Advice;
import realm.kingdoms.Reputation.Entry;
import realm.kingdoms.Reputation.Notice;
import realm.kingdoms.Reputation.Recovery;
import realm.kingdoms.Reputation.Timers;

/** Check the public desk values without starting a server or loading a world. */
final class DeskChecks {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void reject(FriendlyByteBuf wire,Runnable read){
        try{read.run();throw new AssertionError("Accepted malformed notice");}
        catch(IllegalArgumentException|IndexOutOfBoundsException expected){wire.clear();}
    }
    private static void notices(FriendlyByteBuf wire){
        long max=Recovery.seconds(Long.MAX_VALUE,0);
        for(long witness:new long[]{-1,0,1,max})for(long riot:new long[]{-1,0,180,max}){
            var clocks=new Timers(witness,riot);
            wire.clear();clocks.write(wire);
            check(wire.readableBytes()<=18&&Timers.read(wire).equals(clocks)&&!wire.isReadable());
        }
        for(var kind:Notice.values()){
            int grade=switch(kind){
                case REBELS,WARRANT->Justice.WANTED;
                case EXILE->Justice.EXPEL;
                case REFUSAL->Justice.REFUSE;
                case WATCH,ALARM,IDENTIFIED,INVESTIGATION->Justice.OBSERVE;
                default->Justice.CLEAR;
            };
            long time=switch(kind){
                case EXILE->210;case REFUSAL->420;case MESSENGER,ALARM,IDENTIFIED->max;default->0;
            };
            var entry=new Entry(3,grade,"寒枝堡",kind,time,kind==Notice.EXILE?630:0,
                kind==Notice.EXILE,grade>=Justice.REFUSE);
            wire.clear();entry.write(wire);
            check(wire.readableBytes()<=32&&Entry.read(wire).equals(entry)&&!wire.isReadable());
            if(kind==Notice.EXILE)check(entry.detail().equals("驱逐 · 210 秒后可返回 · 630 秒后可交易 · 文书在途 · 封街"));
            if(kind==Notice.REFUSAL)check(entry.detail().equals("可返回 · 拒市还剩 420 秒 · 封街"));
            wire.clear();entry.write(wire);wire.writerIndex(wire.writerIndex()-1);
            reject(wire,()->Entry.read(wire));
        }
        wire.clear();wire.writeVarLong(max+2);wire.writeVarLong(0);
        reject(wire,()->Timers.read(wire));
        for(int code:new int[]{Notice.values().length,Notice.OPEN.ordinal()}){
            wire.clear();wire.writeByte(3);wire.writeByte(0);wire.writeUtf("",40);
            wire.writeByte(code);wire.writeVarLong(0);wire.writeVarLong(0);wire.writeByte(code==Notice.OPEN.ordinal()?4:0);
            reject(wire,()->Entry.read(wire));
        }
    }
    public static void main(String[] args){
        var town=new Expanse.Town();
        check(Manors.endowment(town,1)==30&&Manors.endowment(town,2)==40&&Manors.endowment(town,3)==19);
        town.local.grain=12;town.local.wood=40;town.local.stone=25;
        check(Manors.endowment(town,1)==18&&Manors.endowment(town,2)==0&&Manors.endowment(town,3)==0);
        check(Recovery.seconds(100,101)==0&&Recovery.seconds(100,100)==0);
        check(Recovery.seconds(101,100)==1&&Recovery.seconds(120,100)==1&&Recovery.seconds(121,100)==2);
        var wire=new FriendlyByteBuf(Unpooled.buffer());
        try{
            for(var kind:Advice.values()){
                long amount=switch(kind){
                    case EMERALDS->Justice.COST-1;
                    case COMBAT->Recovery.seconds(Justice.PEACE_TICKS,0);
                    case COOLDOWN->Recovery.seconds(Justice.AFTER_CASE,0);
                    case RIOT->Recovery.seconds(3L*Justice.MINUTE,0);
                    default->0;
                };
                var result=new Recovery(kind,amount);
                wire.clear();result.write(wire);
                check(wire.readableBytes()<=10&&Recovery.read(wire).equals(result)&&!wire.isReadable());
                var content=(net.minecraft.network.chat.contents.TranslatableContents)result.message().getContents();
                System.out.println(content.getKey()+" "+content.getArgs().length);
            }
            wire.clear();wire.writeByte(Advice.values().length);wire.writeVarLong(0);reject(wire,()->Recovery.read(wire));
            wire.writeByte(Advice.COOLDOWN.ordinal());wire.writeVarLong(-1);reject(wire,()->Recovery.read(wire));
            wire.writeByte(Advice.COMBAT.ordinal());wire.writeByte(128);reject(wire,()->Recovery.read(wire));
            notices(wire);
        }finally{wire.release();}
    }
}
