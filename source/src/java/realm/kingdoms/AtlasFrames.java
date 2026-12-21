package realm.kingdoms;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** The map is a single snapshot. Forge delivers frames in order on one
 * connection. Only a complete snapshot may replace the last visible one.
 * The transport budget protects the decoder, never the settlement logic. */
final class AtlasFrames {
    static final int FRAME=256*1024, PACKED=FRAME+1024, MAX=64*1024*1024;
    private ByteArrayOutputStream pending;
    private int expected;

    static byte[] pack(byte[] data,int offset){
        if(offset<0||offset>=data.length||offset%FRAME!=0||data.length>MAX)
            throw new IllegalArgumentException("Invalid atlas offset");
        try{
            var bytes=new ByteArrayOutputStream();
            try(var zip=new GZIPOutputStream(bytes)){
                zip.write(data,offset,Math.min(FRAME,data.length-offset));
            }
            if(bytes.size()>PACKED)throw new IllegalArgumentException("Oversized atlas frame");
            return bytes.toByteArray();
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    void reset(){pending=null;expected=0;}
    byte[] accept(int size,int offset,byte[] packed){
        if(offset==0)reset();
        if(size<1||size>MAX||offset<0||offset>=size||offset%FRAME!=0||packed.length>PACKED||
                offset!=0&&(pending==null||expected!=size||pending.size()!=offset)){
            reset();throw new IllegalArgumentException("Invalid atlas sequence");
        }
        int length=Math.min(FRAME,size-offset);
        try(var input=new GZIPInputStream(new ByteArrayInputStream(packed))){
            byte[] bytes=input.readNBytes(length+1);
            if(bytes.length!=length)throw new IOException("Invalid atlas length");
            if(size==length)return bytes;
            if(offset==0){pending=new ByteArrayOutputStream(FRAME);expected=size;}
            pending.write(bytes);
            if(pending.size()<expected)return null;
            byte[] result=pending.toByteArray();reset();return result;
        }catch(IOException e){reset();throw new IllegalArgumentException("Invalid atlas data",e);}
    }
}
