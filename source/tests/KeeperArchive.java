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
    static void writeShop(DataOutputStream out,int h,long cash,String item,int amount)throws IOException{
        out.writeInt(h);out.writeLong(cash);out.writeLong(0);out.writeInt(0);
        out.writeInt(item==null?0:1);
        if(item!=null){out.writeUTF(item);out.writeInt(amount);}
    }
    static void priorP5(Path file)throws Exception{
        var buffer=new ByteArrayOutputStream();var out=new DataOutputStream(buffer);
        out.writeInt(0x444b4d54);out.writeInt(6);out.writeLong(11);out.writeLong(8);
        out.writeLong(0);out.writeLong(3);out.writeLong(0);out.writeBoolean(false);
        for(int i=0;i<5;i++)out.writeInt(0);
        out.writeBoolean(false);out.writeInt(0);out.writeInt(0);out.writeInt(0);
        for(int h=0;h<=10;h++)out.writeLong(h==0?3:0);
        for(int h=0;h<=10;h++)writeShop(out,h,220,"iron_pickaxe",8);
        out.writeInt(1);out.writeLong(A.getMostSignificantBits());out.writeLong(A.getLeastSignificantBits());
        writeShop(out,0,165,"raw_iron",4);out.writeInt(0);out.writeUTF("royal/"+A);
        out.writeInt(0);var crc=new CRC32();crc.update(buffer.toByteArray());out.writeInt((int)crc.getValue());
        Files.write(file,buffer.toByteArray(),StandardOpenOption.CREATE_NEW);
        var b=new TradeBook(file);
        check(!b.failed&&b.stock.duties[0]==3&&b.stock.guild.offices[0].owed[0]==3,"v6 outstanding duty");
        var shop=b.stock.traders.get(A);
        b.stock.guild.licence(shop,0,Goods.TOOLSMITH,null,null);
        check(shop.cash==165&&shop.count("iron_pickaxe")==0&&shop.count("raw_iron")==4,"v6 till and materials");
        check(b.stock.guild.ship(shop,Goods.get(0,"buy_iron_pickaxe"),7,2,true),"funded import");
        b.stock.guild.make(shop,Guild.planned(shop),0,false);
        var batch=shop.work;var crate=shop.crate;long residual=shop.cash;
        b.stock.guild.collect(0,true);
        check(b.flush(),"persist workshop, shipment and tax bag");
        b=new TradeBook(file);shop=b.stock.traders.get(A);
        check(!b.failed&&shop.cash==residual&&shop.work.equals(batch)&&shop.crate.equals(crate)&&shop.count("raw_iron")==1&&
            b.stock.guild.offices[0].moving==3&&b.stock.duties[0]==0,"current archive: all balances and work restored");
        check(b.admit(B,"royal/"+A,0,0,0,Goods.TOOLSMITH),"real succession");
        b.stock.guild.arrive(shop,true,false);b.stock.guild.collect(0,true);
        check(b.flush(),"save second operator");
        b=new TradeBook(file);shop=b.stock.traders.get(B);
        b.stock.guild.arrive(shop,true,false);
        check(!b.failed&&shop.crate==null&&shop.count("iron_pickaxe")==crate.units()&&
            b.stock.grants.get(7).count("iron_pickaxe")==8-crate.units()&&b.stock.grants.get(7).cash==220+crate.price()&&
            b.stock.duties[0]==crate.tax()&&b.stock.guild.offices[0].cash==3&&b.stock.destination(A).equals(B),
            "collection after succession");
        check(b.flush(),"persist final delivery");
        b=new TradeBook(file);shop=b.stock.traders.get(B);b.stock.guild.arrive(shop,true,false);
        check(!b.failed&&shop.crate==null&&shop.count("iron_pickaxe")==crate.units()&&
              b.stock.duties[0]==crate.tax(),"no replay after close");
        shop.cash=0;shop.goods.put("oak_log",8);
        check(b.stock.guild.backhaul(shop,1)&&b.flush(),"save supplier buyback");
        b=new TradeBook(file);shop=b.stock.traders.get(B);
        check(!b.failed&&shop.crate.backhaul()&&shop.count("oak_log")==0,"supplier awaiting delivery");
        b.stock.guild.arrive(shop,true,false);
        check(shop.cash==12&&b.stock.grants.get(0).count("oak_log")==8,"buyback credited after arrival");
        System.out.println("v6 -> current: workshop, escrow, two operators, old duty, landed cargo, buyback, repeat open PASS");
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
        System.out.println("P5 sparse v4 -> current operator, untouched neighbour, transfer and independent reopen PASS");
    }
    public static void main(String[] args)throws Exception{
        sparse(Path.of(args[0],"v4.dat"));
        priorP5(Path.of(args[0],"v6.dat"));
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
        System.out.println("Legacy market v1/v2/v3 -> current, two UUIDs, both directions and restock passed");
    }
}
