package realm.kingdoms;
import net.minecraft.client.*;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import java.util.Arrays;
import java.util.Locale;

final class ReadAtlas {
    int index=4,ticks;
    String[] cmd;
    final Minecraft mc;
    ReadAtlas(Minecraft mc,String[] command){
        this.mc=mc;cmd=command;
    }
    boolean tick()throws Exception{
        if(++ticks<15)return false;
        ticks=0;
        if(index>=cmd.length){
            Tour.shot(cmd[1]);
            Tour.log("guide "+cmd[1]+" screen="+(mc.screen==null?"closed":mc.screen.getClass().getSimpleName())+" target="+realm.kingdoms.client.Compass.target);
            return true;
        }
        var value=cmd[index++].toUpperCase(Locale.ROOT);
        if(value.equals("CAPTURE")){Tour.shot(cmd[1]+"-"+index);return false;}
        if(value.equals("WAIT"))return false;
        String alias=value.replace("BIND_","");
        int code=GLFW.class.getField("GLFW_KEY_"+alias).getInt(null);
        if(value.startsWith("BIND_")){
            var binding=Arrays.stream(mc.options.keyMappings).filter(b->b.getName().equals("key.dragonkingdoms.atlas")).findFirst().orElseThrow();
            binding.setKey(InputConstants.Type.KEYSYM.getOrCreate(code));KeyMapping.resetMapping();
            Tour.log("guide rebind "+binding.getName()+" to "+alias);return false;
        }
        if(mc.screen==null){
            if(!value.equals("J")&&!value.equals("U"))throw new AssertionError("Atlas not visible before "+value);
            KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(code));
        }else{
            var s=mc.screen;
            boolean accepted=s.keyPressed(code,0,0);
            s.keyReleased(code,0,0);
            Tour.log("guide key "+value+" from "+s.getClass().getSimpleName()+" handled="+accepted);
        }
        return false;
    }
}
