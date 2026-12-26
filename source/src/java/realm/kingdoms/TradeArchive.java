package realm.kingdoms;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;
import java.util.zip.CRC32;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import static realm.kingdoms.TradeBook.*;

/** An interrupted preparation (v2) stays separate from a paid horse
 * awaiting entity storage (v3). A short read, trailing bytes, unknown edition,
 * duplicate key or failed checksum can never be mistaken for a new town. */
final class TradeArchive {
    private static final int MAGIC=0x444b4d54,MAX_BYTES=8*1024*1024;
    private static int count(DataInputStream in,int limit)throws IOException{
        int n=in.readInt();
        if(n<0||n>limit)throw new IOException("Invalid count "+n);
        return n;
    }
    private static boolean bool(DataInputStream in)throws IOException{
        int x=in.readUnsignedByte();
        if(x>1)throw new IOException("Invalid flag");
        return x==1;
    }
    private static UUID uuid(DataInputStream in)throws IOException{return new UUID(in.readLong(),in.readLong());}
    private static void uuid(DataOutputStream out,UUID id)throws IOException{
        out.writeLong(id.getMostSignificantBits());out.writeLong(id.getLeastSignificantBits());
    }
    private static Stockroom.Shelf shelf(DataInputStream in,int version)throws IOException{
        int site=in.readInt(),stall=in.readInt();
        String id=in.readUTF();
        UUID keeper=version>=4&&stall==Stockroom.PERSONAL?uuid(in):null;
        return new Stockroom.Shelf(new Stockroom.Key(site,stall,id,keeper),
            new Stockroom.Bin(in.readInt(),in.readInt(),in.readLong(),in.readLong(),bool(in)));
    }
    private static void shelf(DataOutputStream out,Stockroom.Shelf shelf)throws IOException{
        var key=shelf.key();var bin=shelf.bin();
        out.writeInt(key.site());out.writeInt(key.stall());out.writeUTF(key.id());
        if(key.keeper()!=null)uuid(out,key.keeper());
        out.writeInt(bin.origin());out.writeInt(bin.left());out.writeLong(bin.opened());out.writeLong(bin.due());out.writeBoolean(bin.shortage());
    }
    private static Receipt receipt(DataInputStream in)throws IOException{
        return new Receipt(in.readLong(),in.readLong(),in.readInt(),in.readInt(),in.readInt(),in.readInt(),
            in.readUTF(),in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt());
    }
    private static void receipt(DataOutputStream out,Receipt r)throws IOException{
        out.writeLong(r.id());out.writeLong(r.turn());out.writeInt(r.site());out.writeInt(r.stall());
        out.writeInt(r.owner());out.writeInt(r.origin());out.writeUTF(r.product());
        out.writeInt(r.lots());out.writeInt(r.units());out.writeInt(r.debit());out.writeInt(r.tax());
        out.writeInt(r.before());out.writeInt(r.after());
    }
    private static Ticket ticket(DataInputStream in,int version)throws IOException{
        UUID player=uuid(in);long previous=in.readLong();Receipt r=receipt(in);
        var edits=new ArrayList<Tray.Edit>();
        var budget=new NbtAccounter(1024*1024);
        for(int i=count(in,Wallet.SIZE);i>0;i--){
            int n=in.readInt();
            CompoundTag before=NbtIo.read(in,budget),after=NbtIo.read(in,budget);
            BookIO.require(before,Tag.TAG_STRING,"id");BookIO.require(after,Tag.TAG_STRING,"id");
            BookIO.require(before,Tag.TAG_BYTE,"Count");BookIO.require(after,Tag.TAG_BYTE,"Count");
            edits.add(new Tray.Edit(n,before,after));
        }
        Stockroom.Shelf shelf=bool(in)?shelf(in,version):null;
        Case relief=bool(in)?new Case(in.readInt(),in.readLong(),in.readLong()):null;
        UUID horse=bool(in)?uuid(in):null;
        BlockPos bed=bool(in)?BlockPos.of(in.readLong()):null;
        CompoundTag depot=version>=9&&bool(in)?NbtIo.read(in,budget):null;
        return new Ticket(player,previous,r,List.copyOf(edits),shelf,relief,horse,bed,depot);
    }
    private static void ticket(DataOutputStream out,Ticket t)throws IOException{
        uuid(out,t.player());out.writeLong(t.previous());receipt(out,t.receipt());out.writeInt(t.edits().size());
        for(var edit:t.edits()){
            out.writeInt(edit.slot());
            NbtIo.write(edit.before(),out);NbtIo.write(edit.after(),out);
        }
        out.writeBoolean(t.shelf()!=null);if(t.shelf()!=null)shelf(out,t.shelf());
        out.writeBoolean(t.relief()!=null);
        if(t.relief()!=null){
            out.writeInt(t.relief().debt());out.writeLong(t.relief().stamp());out.writeLong(t.relief().paid());
        }
        out.writeBoolean(t.horse()!=null);if(t.horse()!=null)uuid(out,t.horse());
        out.writeBoolean(t.bed()!=null);if(t.bed()!=null)out.writeLong(t.bed().asLong());
        out.writeBoolean(t.depot()!=null);if(t.depot()!=null)NbtIo.write(t.depot(),out);
    }
    static boolean fits(Ticket t){
        try{
            var data=new ByteArrayOutputStream();
            ticket(new DataOutputStream(data),t);
            if(data.size()>48*1024)return false;
            return ticket(new DataInputStream(new ByteArrayInputStream(data.toByteArray())),EDITION).equals(t);
        }catch(IOException|RuntimeException invalid){return false;}
    }
    static void load(TradeBook b)throws IOException{
        if(!Files.isRegularFile(b.file,LinkOption.NOFOLLOW_LINKS)||Files.size(b.file)>MAX_BYTES)throw new IOException("Missing or oversized archive");
        byte[] raw=Files.readAllBytes(b.file);
        if(raw.length<32||raw.length>MAX_BYTES)throw new IOException("Invalid archive envelope");
        var checksum=new CRC32();checksum.update(raw,0,raw.length-4);
        var in=new DataInputStream(new ByteArrayInputStream(raw));
        if(in.readInt()!=MAGIC)throw new IOException("Unknown market archive");
        int version=in.readInt();
        if(version<1||version>EDITION)throw new IOException("Unknown market edition "+version);
        if(ByteBuffer.wrap(raw).getInt(raw.length-4)!=(int)checksum.getValue())throw new IOException("Bad market checksum");
        b.identity=uuid(in);b.sequence=in.readLong();b.clock=in.readLong();b.offset=in.readLong();b.externalClock=bool(in);
        if(b.sequence<0||b.sequence==Long.MAX_VALUE||b.clock<0||b.clock>=Long.MAX_VALUE/2||b.offset<0||b.offset>b.clock)
            throw new IOException("Invalid market clock");
        for(int i=count(in,Stockroom.MAX_BINS);i>0;i--){
            var row=shelf(in,version);
            if(b.stock.entries().containsKey(row.key())||row.bin().opened()>b.clock)throw new IOException("Invalid or duplicate bin");
            b.stock.store(row);
        }
        for(int i=count(in,ACCOUNTS);i>0;i--){
            var actor=uuid(in);long last=in.readLong();
            if(last<0||last>b.sequence||b.checkpoint.put(actor,last)!=null)throw new IOException("Duplicate account");
        }
        for(int i=count(in,ACCOUNTS);i>0;i--)if(!b.frozen.add(uuid(in)))throw new IOException("Duplicate quarantine");
        var history=new HashMap<Long,Receipt>();
        long last=0;
        for(int i=count(in,RECEIPTS);i>0;i--){
            var r=receipt(in);
            if(r.id()<=last||r.id()>b.sequence||r.turn()>b.clock)throw new IOException("Invalid receipt order");
            last=r.id();b.recent.addLast(r);history.put(last,r);
        }
        last=0;
        var chain=new HashMap<>(b.checkpoint);
        for(int i=count(in,TAIL);i>0;i--){
            var t=ticket(in,version);
            if(t.id()<=last||t.id()>b.sequence||t.receipt().turn()>b.clock||
                !Objects.equals(chain.get(t.player()),t.previous())||
                !t.receipt().equals(history.getOrDefault(t.id(),t.receipt())))throw new IOException("Invalid pending receipt");
            last=t.id();chain.put(t.player(),last);b.pending.add(t);
        }
        if(bool(in)){
            var t=ticket(in,version);
            if(t.id()!=b.sequence||t.id()<=last||t.receipt().turn()>b.clock||history.containsKey(t.id())||
                !Objects.equals(chain.get(t.player()),t.previous()))throw new IOException("Invalid preparation");
            // v1 left a failed delivery in the only writable slot, blocking
            // even a different customer at an unrelated shop after restart.
            if(version==1&&b.frozen.contains(t.player()))b.disputed.put(t.player(),t);
            else b.prepared=t;
        }
        if(version>=2){
            var used=new HashSet<>(history.keySet());
            for(var t:b.pending)used.add(t.id());
            if(b.prepared!=null)used.add(b.prepared.id());
            for(int i=count(in,ACCOUNTS);i>0;i--){
                var t=ticket(in,version);
                if(!b.frozen.contains(t.player())||t.id()>b.sequence||t.receipt().turn()>b.clock||
                    !Objects.equals(chain.get(t.player()),t.previous())||!used.add(t.id())||
                    b.held(t.shelf())||b.disputed.put(t.player(),t)!=null)throw new IOException("Invalid disputed ticket");
            }
        }
        if(version>=3){
            var seen=new HashSet<Long>();
            for(int i=count(in,TAIL);i>0;i--){
                var horse=uuid(in);var buyer=uuid(in);var r=receipt(in);
                if(!r.product().equals("horse")||r.id()>b.sequence||r.turn()>b.clock||!seen.add(r.id())||
                    !b.checkpoint.containsKey(buyer)||!r.equals(history.getOrDefault(r.id(),r))||
                    b.mounts.put(horse,new Handover(buyer,r))!=null)throw new IOException("Invalid horse delivery");
            }
        }else for(var t:b.pending)if(t.horse()!=null)
            b.mounts.put(t.horse(),new Handover(t.player(),t.receipt()));
        if(version>=5){
            for(int i=count(in,Justice.LAST_SITE+1);i>0;i--){
                int site=count(in,Justice.LAST_SITE);
                if(b.stock.shops.put(site,shop(in))!=null)throw new IOException("Duplicate public desk");
            }
            for(int i=0;i<b.stock.duties.length;i++){
                long money=in.readLong();
                if(money<0||money>1L<<48)throw new IOException("Invalid tax escrow");
                b.stock.duties[i]=money;
            }
        }
        if(version>=6){
            for(int h=0;h<=10;h++){
                var grant=shop(in);
                if(grant.origin!=h)throw new IOException("Missing regional manifest");
                b.stock.grants.put(h,grant);
            }
            for(int i=count(in,Stockroom.MAX_BINS);i>0;i--){
                var keeper=uuid(in);var shop=shop(in);
                shop.site=in.readInt();shop.post=in.readUTF();
                if(shop.site< -1||shop.site>Justice.LAST_SITE||shop.post.length()>256)throw new IOException("Invalid private shop");
                if(version>=7)workshop(in,shop);
                if(version>=8)shop.stocked=bool(in);
                b.stock.readKeeper(keeper,shop);
            }
            for(int i=count(in,Stockroom.MAX_BINS);i>0;i--){
                var prior=uuid(in);String post=in.readUTF();
                if(b.stock.traders.containsKey(prior)||b.stock.operator(post)==null||b.stock.retired.put(prior,post)!=null)
                    throw new IOException("Invalid former operator");
            }
        }else b.stock.inherit();
        var guild=b.stock.guild;
        guild.lastRun=version>=7?in.readLong():b.clock;
        if(guild.lastRun<0||guild.lastRun>b.clock)throw new IOException("Invalid shipment clock");
        for(int i=0;i<guild.offices.length;i++){
            var office=guild.offices[i];
            if(version<7){office.owed[i]=b.stock.duties[i];continue;}
            office.cash=money(in);office.moving=money(in);office.received=money(in);
            office.from=in.readByte();office.source=in.readByte();
            if(office.from< -1||office.from>10||office.source< -1||office.source>10||
                    (office.moving==0)!=(office.from<0)||(office.received==0)!=(office.source<0))
                throw new IOException("Invalid tax delivery");
            for(int j=0;j<office.owed.length;j++)office.owed[j]=money(in);
            if(Arrays.stream(office.owed).sum()!=b.stock.duties[i])throw new IOException("Missing tax source");
        }
        if(version>=8){
            int size=count(in,MAX_BYTES);
            if(size!=in.available()-4)throw new IOException("Invalid freight manifest");
            var rawNetwork=com.google.gson.JsonParser.parseString(new String(in.readNBytes(size),StandardCharsets.UTF_8));
            BookIO.object(rawNetwork,"next","towns","wagons","visits","docks","delivered","returned","losses","lostUnits");
            b.network=BookIO.JSON.fromJson(rawNetwork,TradeNetwork.class);
            b.network.validate(b.stock,b.clock);
        }
        if(in.readInt()!=(int)checksum.getValue()||in.available()!=0)throw new IOException("Trailing market data");
    }
    private static long money(DataInputStream in)throws IOException{
        long n=in.readLong();
        if(n<0||n>1L<<48)throw new IOException("Invalid copper balance");
        return n;
    }
    private static void workshop(DataInputStream in,Stockroom.Shop shop)throws IOException{
        shop.owner=count(in,10);shop.services=count(in,Goods.ALL);shop.stall=count(in,Integer.MAX_VALUE);shop.established=bool(in);
        if(bool(in)){
            String id=in.readUTF();
            var bill=Guild.BILLS.stream().filter(r->r.id().equals(id)).findFirst().orElseThrow();
            if((shop.services&bill.role())==0)throw new IOException("Wrong craft");
            shop.work=new Guild.Batch(bill,in.readInt());
            for(var entry:bill.inputs().entrySet())
                if(shop.count(entry.getKey())+entry.getValue()>Stockroom.CAPACITY)
                    throw new IOException("No room to return materials");
        }
        if(bool(in)){
            int supplier=in.readInt(),buyer=in.readInt();String item=in.readUTF();
            int units=in.readInt(),price=in.readInt(),tax=in.readInt(),remaining=in.readInt(),waiting=in.readInt();
            var c=new Guild.Crate(supplier,buyer,item,units,price,tax,remaining,waiting,bool(in),remaining==0?in.readLong():0);
            if(shop.room(c.item())<c.units()||Goods.lines(shop.origin).stream().noneMatch(line->
                    line.kind()==(c.backhaul()?Goods.Kind.SELL:Goods.Kind.BUY)&&line.item().equals(c.item())&&
                    c.units()%line.count()==0))
                throw new IOException("Invalid incoming goods");
            shop.crate=c;
        }
    }
    private static void workshop(DataOutputStream out,Stockroom.Shop shop)throws IOException{
        out.writeInt(shop.owner);out.writeInt(shop.services);out.writeInt(shop.stall);out.writeBoolean(shop.established);
        out.writeBoolean(shop.work!=null);
        if(shop.work!=null){out.writeUTF(shop.work.recipe().id());out.writeInt(shop.work.effort());}
        var c=shop.crate;
        out.writeBoolean(c!=null);
        if(c!=null){
            out.writeInt(c.supplier());out.writeInt(c.buyer());out.writeUTF(c.item());out.writeInt(c.units());
            out.writeInt(c.price());out.writeInt(c.tax());out.writeInt(c.remaining());out.writeInt(c.waiting());out.writeBoolean(c.backhaul());
            if(c.remaining()==0)out.writeLong(c.depot());
        }
    }
    private static Stockroom.Shop shop(DataInputStream in)throws IOException{
        var shop=new Stockroom.Shop(count(in,10),in.readLong());
        shop.received=in.readLong();shop.lastBread=count(in,64);
        if(shop.received<0||shop.cash<0||shop.cash>1L<<48)throw new IOException("Invalid till");
        for(int i=count(in,256);i>0;i--){
            String item=in.readUTF();
            if(item.isEmpty()||item.length()>96||shop.goods.put(item,count(in,1<<24))!=null)
                throw new IOException("Invalid merchandise");
        }
        return shop;
    }
    private static void shop(DataOutputStream out,Stockroom.Shop shop)throws IOException{
        out.writeInt(shop.origin);out.writeLong(shop.cash);out.writeLong(shop.received);out.writeInt(shop.lastBread);
        out.writeInt(shop.goods.size());
        for(var item:shop.goods.entrySet()){out.writeUTF(item.getKey());out.writeInt(item.getValue());}
    }
    // A Windows scanner can briefly hold the previous file without delete
    // sharing. Retry only an intact, unpublished temp, never fall back to a
    // destructive rewrite. The entire retry delay is bounded to 15 ms.
    static void publish(Path temp,Path target)throws IOException{
        for(int attempt=0;;attempt++)try{
            Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            return;
        }catch(AccessDeniedException held){
            if(attempt>=4||Thread.currentThread().isInterrupted()||
                !Files.isRegularFile(temp,LinkOption.NOFOLLOW_LINKS))throw held;
            java.util.concurrent.locks.LockSupport.parkNanos(1_000_000L<<attempt);
        }
    }
    static void save(TradeBook b,boolean exists)throws IOException{
        var data=new ByteArrayOutputStream();
        var out=new DataOutputStream(data);
        out.writeInt(MAGIC);out.writeInt(EDITION);uuid(out,b.identity);
        out.writeLong(b.sequence);out.writeLong(b.clock);out.writeLong(b.offset);out.writeBoolean(b.externalClock);
        out.writeInt(b.stock.entries().size());
        for(var e:b.stock.entries().entrySet())shelf(out,new Stockroom.Shelf(e.getKey(),e.getValue()));
        out.writeInt(b.checkpoint.size());
        for(var entry:b.checkpoint.entrySet()){uuid(out,entry.getKey());out.writeLong(entry.getValue());}
        out.writeInt(b.frozen.size());for(var id:b.frozen)uuid(out,id);
        out.writeInt(b.recent.size());for(var r:b.recent)receipt(out,r);
        out.writeInt(b.pending.size());for(var t:b.pending)ticket(out,t);
        out.writeBoolean(b.prepared!=null);if(b.prepared!=null)ticket(out,b.prepared);
        out.writeInt(b.disputed.size());for(var t:b.disputed.values())ticket(out,t);
        out.writeInt(b.mounts.size());
        for(var delivery:b.mounts.entrySet()){
            uuid(out,delivery.getKey());uuid(out,delivery.getValue().buyer());receipt(out,delivery.getValue().receipt());
        }
        out.writeInt(b.stock.shops.size());
        for(var row:b.stock.shops.entrySet()){out.writeInt(row.getKey());shop(out,row.getValue());}
        for(long money:b.stock.duties)out.writeLong(money);
        for(int h=0;h<=10;h++)shop(out,b.stock.grants.get(h));
        out.writeInt(b.stock.traders.size());
        for(var row:b.stock.traders.entrySet()){
            var shop=row.getValue();
            uuid(out,row.getKey());shop(out,shop);out.writeInt(shop.site);out.writeUTF(shop.post);workshop(out,shop);out.writeBoolean(shop.stocked);
        }
        out.writeInt(b.stock.retired.size());
        for(var prior:b.stock.retired.entrySet()){uuid(out,prior.getKey());out.writeUTF(prior.getValue());}
        out.writeLong(b.stock.guild.lastRun);
        for(var office:b.stock.guild.offices){
            out.writeLong(office.cash);out.writeLong(office.moving);out.writeLong(office.received);
            out.writeByte(office.from);out.writeByte(office.source);
            for(long owed:office.owed)out.writeLong(owed);
        }
        b.network.validate(b.stock,b.clock);
        byte[] routes=BookIO.JSON.toJson(b.network).getBytes(StandardCharsets.UTF_8);
        out.writeInt(routes.length);out.write(routes);
        if(data.size()+4>MAX_BYTES)throw new IOException("Market archive full");
        var sum=new CRC32();sum.update(data.toByteArray());out.writeInt((int)sum.getValue());
        Files.createDirectories(b.file.getParent());
        if(exists?!Files.isRegularFile(b.file,LinkOption.NOFOLLOW_LINKS):!Files.notExists(b.file,LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Unexpected market path");
        Path temp=Files.createTempFile(b.file.getParent(),"dk-market-",".pending");
        try{
            try(var file=FileChannel.open(temp,StandardOpenOption.WRITE)){
                var buf=ByteBuffer.wrap(data.toByteArray());
                while(buf.hasRemaining())file.write(buf);
                file.force(true);
            }
            publish(temp,b.file);
        }finally{Files.deleteIfExists(temp);}
    }
}
