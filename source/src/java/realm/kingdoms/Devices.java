package realm.kingdoms;

import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.nbt.*;
import static net.minecraft.world.level.block.entity.BannerPatterns.*;
import net.minecraft.resources.ResourceKey;
import java.util.List;
import static net.minecraft.world.item.DyeColor.*;

final class Devices {
    private static final List<ResourceKey<BannerPattern>> SYMBOL=List.of(TRIANGLES_TOP,TRIANGLE_BOTTOM,FLOWER,STRIPE_CENTER,RHOMBUS_MIDDLE,
        TRIANGLE_TOP,CIRCLE_MIDDLE,STRAIGHT_CROSS,CROSS,HALF_VERTICAL,SKULL);
    private static final DyeColor[] THREAD={YELLOW,WHITE,WHITE,ORANGE,YELLOW,WHITE,YELLOW,ORANGE,LIGHT_BLUE,WHITE,WHITE};
    static DyeColor color(int h){return DyeColor.byName(Crown.of(h).dye(),ORANGE);}
    static CompoundTag heraldry(int h){
        var patterns=new BannerPattern.Builder()
            .addPattern(GRADIENT_UP,h==7?GRAY:BLACK)
            .addPattern(SYMBOL.get(h),THREAD[h])
            .addPattern(h%3==0?STRIPE_BOTTOM:h%3==1?STRIPE_TOP:CURLY_BORDER,h==3?RED:YELLOW)
            .addPattern(BORDER,h==8?BLUE:color(h));
        CompoundTag tag=new CompoundTag();
        tag.put("Patterns",patterns.toListTag());
        return tag;
    }
    static ItemStack shield(int h){
        ItemStack stack=new ItemStack(Items.SHIELD);
        var tag=heraldry(h);
        tag.putInt("Base",color(h).getId());
        stack.addTagElement("BlockEntityTag",tag);
        return stack;
    }
}
