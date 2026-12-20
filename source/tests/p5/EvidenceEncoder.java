package realm.kingdoms;
import com.mojang.blaze3d.pipeline.RenderTarget;
import org.lwjgl.opengl.GL11;
import org.lwjgl.system.MemoryUtil;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

final class EvidenceEncoder implements AutoCloseable {
 final int W,H,bytes;
 final String name;
 final Process proc;
 final OutputStream out;
 final Thread transfer;
 final ByteBuffer nativeData;
 final ArrayBlockingQueue<byte[]> free=new ArrayBlockingQueue<>(6),pending=new ArrayBlockingQueue<>(8);
 volatile Throwable error;
 long stamp;
 EvidenceEncoder(RenderTarget rt,String name,int fps)throws Exception{
  W=rt.width;H=rt.height;
  if(!name.matches("[a-zA-Z0-9_]+")||W<600||H<300)throw new IllegalArgumentException();
  bytes=W*H*4;this.name=name;
  nativeData=MemoryUtil.memAlloc(bytes);
  for(int i=0;i<6;i++)free.add(new byte[bytes]);
  var outdir=Path.of(System.getProperty("realm.media"));
  Files.createDirectories(outdir);
  String file=outdir.resolve(name+".mkv").toString();
  List<String> args=new ArrayList<>(List.of(System.getProperty("realm.encoder"),"-hide_banner","-loglevel","warning","-nostats","-n","-f","rawvideo","-vcodec","rawvideo","-video_size",W+"x"+H,"-framerate",""+fps,"-pix_fmt","rgba","-i","pipe:0","-an","-filter_threads","1","-vf","vflip,crop=trunc(iw/2)*2:trunc(ih/2)*2,scale=out_color_matrix=bt709:out_range=tv,format=yuv420p","-color_primaries","bt709","-colorspace","bt709","-color_trc","bt709","-c:v","libx264","-threads","2","-preset","veryfast","-crf","15","-g","30",file));
  proc=new ProcessBuilder(args).redirectError(ProcessBuilder.Redirect.appendTo(outdir.resolve("encoding.log").toFile())).start();
  out=proc.getOutputStream();
  transfer=new Thread(()->{
   try{while(true){var frame=pending.take();if(frame.length==0)break;out.write(frame);free.offer(frame);}}
   catch(Throwable e){error=e;}
   finally{try{out.close();}catch(Exception e){error=e;}}
  },"Film exporter");transfer.start();
  stamp=System.nanoTime();PeopleVisit.log("ROLL "+name+" "+W+"x"+H+" @"+fps);
 }
 void write(RenderTarget rt)throws Exception{
  if(rt.width!=W||rt.height!=H)throw new IllegalStateException("resized in motion");
  byte[] copy;
  while((copy=free.poll(200,TimeUnit.MILLISECONDS))==null)if(error!=null||!proc.isAlive())throw new IOException("encoder unavailable",error);
  rt.bindRead();
  GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT,1);
  GL11.glGetTexImage(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,nativeData);
  rt.unbindRead();
  nativeData.get(0,copy);
  pending.put(copy);
 }
 public void close()throws Exception{
  MemoryUtil.memFree(nativeData);
  pending.offer(new byte[0]);
  transfer.join(15000);
  if(!proc.waitFor(25,TimeUnit.SECONDS)){proc.destroy();throw new IOException("encoder timeout");}
  if(proc.exitValue()!=0||error!=null)throw new IOException("encoder failed",error);
  PeopleVisit.log("CUT "+name+" "+Math.round((System.nanoTime()-stamp)*1.0E-8)*.1+"s");
 }
}