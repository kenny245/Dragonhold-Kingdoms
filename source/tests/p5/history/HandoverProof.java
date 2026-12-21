package realm.kingdoms;

import java.io.*;
import java.nio.file.*;
import java.util.zip.CRC32;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import static realm.kingdoms.ForgeCheck.check;

/** Run only in the final disposable copy after the old-world checks. */
final class HandoverProof {
    private static void buyer(ServerPlayer p){
        p.getInventory().clearContent();
        p.getInventory().setItem(0,new ItemStack(Items.BREAD));
        p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).remove(PrivateTrade.MARK);
    }
    private static void seller(Human h){
        h.getInventory().clearContent();
        h.getInventory().setItem(0,new ItemStack(Items.APPLE,2));
        h.getInventory().setItem(1,new ItemStack(Items.BREAD));
        h.getPersistentData().remove(PrivateTrade.MARK);
    }
    private static void swap(PrivateTrade.Journal log,ServerPlayer p,Human h,long id){
        var offer=PrivateTrade.offer(p,h,ParleyWire.Act.SWAP,0,1);
        check(offer.plan()!=null&&log.commit(p,h,offer.plan(),0)==id,"handover "+id);
    }
    private static CompoundTag load(Path path)throws IOException{
        try(var in=new DataInputStream(Files.newInputStream(path))){
            return NbtIo.read(in,new NbtAccounter(32L*1024*1024));
        }
    }
    private static Path page(Path root,CompoundTag ref){
        return root.resolveSibling(root.getFileName()+"."+ref.getUUID("Key")+".page");
    }
    private static void legacy(Path from,Path out)throws IOException{
        var root=load(from);var list=new ListTag();
        for(var item:root.getList("Pages",Tag.TAG_COMPOUND))
            list.addAll(load(page(from,(CompoundTag)item)).getList("Receipts",Tag.TAG_COMPOUND));
        list.addAll(root.getList("Receipts",Tag.TAG_COMPOUND));
        check(list.size()==2048,"full edition 1 input");
        root.remove("Pages");root.putInt("Edition",1);root.put("Receipts",list);
        var bytes=new ByteArrayOutputStream();var data=new DataOutputStream(bytes);NbtIo.write(root,data);
        var crc=new CRC32();crc.update(bytes.toByteArray());data.writeInt((int)crc.getValue());
        Files.write(out,bytes.toByteArray());
    }
    // Exercise the actual post-save reader with a lagging actor, a foreign
    // world marker and the two kinds of player storage in a private directory.
    private static void disk(Path dir,ServerPlayer p,Human h)throws IOException{
        var book=h.getPersistentData().getCompound(PrivateTrade.MARK).getUUID("World");
        var pos=h.chunkPosition();
        var pair=java.util.List.of(
            new HandoverCheckpoint.Probe(p.getUUID(),2049,HandoverCheckpoint.Kind.PLAYER,null),
            new HandoverCheckpoint.Probe(h.getUUID(),2049,HandoverCheckpoint.Kind.RESIDENT,pos));
        var data=dir.resolve("playerdata");
        Files.createDirectories(data);
        var player=p.saveWithoutId(new CompoundTag());
        NbtIo.writeCompressed(player,data.resolve(p.getUUID()+".dat").toFile());
        var first=HandoverCheckpoint.verify(dir,book,pair);
        check(first.size()==1&&first.getOrDefault(p.getUUID(),0L)==2049,"one saved side only");
        var level=new CompoundTag();var contents=new CompoundTag();contents.put("Player",player);level.put("Data",contents);
        NbtIo.writeCompressed(level,dir.resolve("level.dat").toFile());
        var owner=new HandoverCheckpoint.Probe(p.getUUID(),2049,HandoverCheckpoint.Kind.OWNER,null);
        check(HandoverCheckpoint.verify(dir,book,java.util.List.of(owner)).equals(first),"integrated player");
        var rows=new ListTag();
        var entity=h.saveWithoutId(new CompoundTag());entity.putString("id","dragonkingdoms:human");rows.add(entity);
        var chunk=new CompoundTag();chunk.putIntArray("Position",new int[]{pos.x,pos.z});chunk.put("Entities",rows);
        var bytes=new ByteArrayOutputStream();
        try(var compressed=new DataOutputStream(new java.util.zip.DeflaterOutputStream(bytes))){NbtIo.write(chunk,compressed);}
        var regions=dir.resolve("entities");Files.createDirectories(regions);
        try(var out=new RandomAccessFile(regions.resolve("r."+(pos.x>>5)+"."+(pos.z>>5)+".mca").toFile(),"rw")){
            out.setLength(8192+8*4096);
            out.seek(4*((pos.x&31)+32*(pos.z&31)));out.writeInt((2<<8)|8);
            out.seek(8192);out.writeInt(bytes.size()+1);out.writeByte(2);out.write(bytes.toByteArray());
        }
        var both=HandoverCheckpoint.verify(dir,book,pair);
        check(both.size()==2&&both.getOrDefault(h.getUUID(),0L)==2049,"resident chunk marker");
        check(HandoverCheckpoint.verify(dir,java.util.UUID.randomUUID(),pair).isEmpty(),"foreign world");
        ForgeCheck.say("HANDOVERS DISK PASS one side, integrated owner, entity region, foreign world");
    }
    static void run(Watch w,ServerPlayer p,Human h)throws Exception{
        var root=BookIO.directory(w.world).resolve("test-handover.dat");
        var old=root.resolveSibling("test-legacy.dat");
        buyer(p);seller(h);
        var log=new PrivateTrade.Journal(root);
        for(int i=1;i<=2048;i++)swap(log,p,h,i);
        legacy(root,old);
        swap(log,p,h,2049);
        check(p.getInventory().getItem(0).is(Items.APPLE)&&h.getInventory().countItem(Items.BREAD)==2,"odd exchange");
        disk(root.resolveSibling("proof-files"),p,h);
        var refs=load(root).getList("Pages",Tag.TAG_COMPOUND);
        check(refs.size()>0,"unconfirmed pages remain");
        // Both directions of a save skew, including all the sealed pages.
        seller(h);
        var restored=new PrivateTrade.Journal(root);
        check(restored.recover(h)&&restored.recover(h)&&h.getInventory().countItem(Items.BREAD)==2,"person replay once");
        buyer(p);
        check(restored.recover(p)&&restored.recover(p)&&p.getInventory().getItem(0).is(Items.APPLE),"player replay once");
        swap(restored,p,h,2050);
        check(!load(root).getList("Pages",Tag.TAG_COMPOUND).isEmpty(),"live stamps cannot release old pages");
        // Both actors now open with their stamps already present.
        var clean=new PrivateTrade.Journal(root);
        for(int i=2051;i<=2176;i++)swap(clean,p,h,i);
        check(load(root).getList("Pages",Tag.TAG_COMPOUND).isEmpty(),"verified pages retired");
        check(new PrivateTrade.Journal(root).recover(p),"reopen after compaction");
        buyer(p);seller(h);
        var upgrade=new PrivateTrade.Journal(old);
        check(upgrade.recover(p)&&upgrade.recover(h),"read full 1.3.2 file");
        swap(upgrade,p,h,2049);
        var sealed=load(old).getList("Pages",Tag.TAG_COMPOUND);
        check(!sealed.isEmpty()&&new PrivateTrade.Journal(old).recover(h),"legacy overflow, replay");
        var lost=page(old,sealed.getCompound(0));
        var before=Files.readAllBytes(old);Files.move(lost,lost.resolveSibling("test-detached.page"));
        check(!new PrivateTrade.Journal(old).recover(p)&&java.util.Arrays.equals(before,Files.readAllBytes(old)),
            "missing segment isolates without rewriting");
        ForgeCheck.say("HANDOVERS PASS 2176 swaps, each replay direction, verified pruning, full v1 input, missing page");
    }
}
