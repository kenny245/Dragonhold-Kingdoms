package realm.kingdoms;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import realm.kingdoms.Reputation.Advice;
import realm.kingdoms.Reputation.Recovery;

/** Check the public desk values without starting a server or loading a world. */
final class DeskChecks {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static void reject(FriendlyByteBuf wire){
        try{Recovery.read(wire);throw new AssertionError("Accepted malformed relief advice");}
        catch(IllegalArgumentException|IndexOutOfBoundsException expected){wire.clear();}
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
                var message=result.message();
                System.out.println(message.getKey()+" "+message.getArgs().length);
            }
            wire.clear();wire.writeByte(Advice.values().length);wire.writeVarLong(0);reject(wire);
            wire.writeByte(Advice.COOLDOWN.ordinal());wire.writeVarLong(-1);reject(wire);
            wire.writeByte(Advice.COMBAT.ordinal());wire.writeByte(128);reject(wire);
        }finally{wire.release();}
    }
}
