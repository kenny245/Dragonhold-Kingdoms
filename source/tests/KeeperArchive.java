package realm.kingdoms;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.CRC32;

/** Plain JVM, no game startup. All IO stays under the supplied temporary directory. */
public final class KeeperArchive {
    static void check(boolean pass,String detail){if(!pass)throw new AssertionError(detail);}
    static final UUID A=new UUID(0,1), B=new UUID(1,0);
    static void legacy(DataOutputStream out,int stall,String id,int left)throws IOException{
        out.writeInt(0);out.writeInt(stall);out.writeUTF(id);
        out.writeInt(0);out.writeInt(left);out.writeLong(0);out.writeLong(20);out.writeBoolean(false);
    }
    // Old saves used stall 0 for all home retail and -1 for shared purchases.
    static void fixture(Path file,int version)throws IOException{
        var buf=new ByteArrayOutputStream();var out=new DataOutputStream(buf);
        out.writeInt(0x444b4d54);out.writeInt(version);
        out.writeLong(10);out.writeLong(11);out.writeLong(0);out.writeLong(3);out.writeLong(0);out.writeBoolean(false);
        out.writeInt(2);legacy(out,0,"buy_bread",9);legacy(out,-1,"sell_cobblestone",7);
        for(int i=0;i<4;i++)out.writeInt(0);
        out.writeBoolean(false);
        if(version>=2)out.writeInt(0);
        if(version>=3)out.writeInt(0);
        var crc=new CRC32();crc.update(buf.toByteArray());out.writeInt((int)crc.getValue());
        Files.write(file,buf.toByteArray(),StandardOpenOption.CREATE_NEW);
    }
    static Stockroom.Shelf quote(TradeBook b,UUID keeper,String id){
        return b.stock.quote(0,0,keeper,0,Goods.get(0,id),b.clock,false,0);
    }
    static void sparse(Path file)throws Exception{
        var buf=new ByteArrayOutputStream();var out=new DataOutputStream(buf);
        out.writeInt(0x444b4d54);out.writeInt(4);
        out.writeLong(10);out.writeLong(11);out.writeLong(0);out.writeLong(3);out.writeLong(0);out.writeBoolean(false);
        out.writeInt(1);
        out.writeInt(0);out.writeInt(Stockroom.PERSONAL);out.writeUTF("buy_bread");
        out.writeLong(A.getMostSignificantBits());out.writeLong(A.getLeastSignificantBits());
        out.writeInt(0);out.writeInt(2);out.writeLong(0);out.writeLong(20);out.writeBoolean(false);
        for(int i=0;i<4;i++)out.writeInt(0);
        out.writeBoolean(false);out.writeInt(0);out.writeInt(0);
        var crc=new CRC32();crc.update(buf.toByteArray());out.writeInt((int)crc.getValue());
        Files.write(file,buf.toByteArray(),StandardOpenOption.CREATE_NEW);
        var b=new TradeBook(file);
        check(!b.failed,"sparse v4 readable");
        check(b.admit(A,"home/1",0,0,0,Goods.FARMER)&&b.admit(B,"home/2",0,0,0,Goods.FARMER),"operator claim");
        check(b.stock.count(0,A,"bread")==6&&b.stock.count(0,B,"bread")==36,"v4 only existing units inherited");
        long coins=b.stock.grants.get(0).cash;
        check(b.flush(),"promote v4");
        b=new TradeBook(file);b.clock=40;
        check(!b.failed&&b.admit(A,"home/1",0,99,0,Goods.FARMER),"same keeper at new desk");
        var q=quote(b,A,"buy_bread");
        check(b.stock.sellable(q.key(),q.line(),q.bin().left(),9)==2,"stock does not grow after quote renewal");
        var c=new UUID(8,9);
        check(b.admit(c,"home/1",0,0,0,Goods.FARMER)&&!b.admit(A,"home/1",0,0,0,Goods.FARMER),"replace once");
        check(b.stock.count(0,c,"bread")==6&&b.stock.count(0,B,"bread")==36&&b.stock.grants.get(0).cash==coins,"replacement grant blocked");
        check(b.flush(),"save successor");
        b=new TradeBook(file);
        check(!b.failed&&b.stock.count(0,c,"bread")==6&&b.stock.retired.containsKey(A)&&c.equals(b.stock.destination(A))&&b.stock.grants.get(0).cash==coins,"replay successor");
        System.out.println("P5 sparse v4 -> v6 operator, untouched neighbour, transfer and independent reopen PASS");
    }
    public static void main(String[] args)throws Exception{
        sparse(Path.of(args[0],"v4.dat"));
        for(int v=1;v<=3;v++){
            Path file=Path.of(args[0],"v"+v+".dat");
            fixture(file,v);
            var b=new TradeBook(file);
            check(!b.failed&&b.stock.entries().size()==2,"v"+v+" load");
            for(var id:List.of("buy_bread","sell_cobblestone")){
                int initial=id.equals("buy_bread")?9:7;
                var shelf=quote(b,A,id);
                check(shelf.bin().left()==initial,"inherit old remainder");
                b.stock.store(shelf.take(initial));
                var other=quote(b,B,id);
                check(other.bin().left()==initial,"B untouched");
                b.stock.store(other.take(1));
            }
            check(b.flush(),"persist");
            b=new TradeBook(file);
            check(!b.failed&&b.stock.entries().size()==6,"reload");
            check(quote(b,A,"buy_bread").bin().left()==0&&quote(b,B,"buy_bread").bin().left()==8,"retail restored");
            check(quote(b,A,"sell_cobblestone").bin().left()==0&&quote(b,B,"sell_cobblestone").bin().left()==6,"quotas restored");
            b.clock=20;
            check(quote(b,A,"buy_bread").bin().left()==6&&quote(b,B,"buy_bread").bin().left()==12,"individual shelf refill");
            check(quote(b,A,"sell_cobblestone").bin().left()==12,"purchase rollover");
        }
        System.out.println("Legacy market v1/v2/v3 -> v4, two UUIDs, both directions and restock passed");
    }
}
