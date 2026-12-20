package realm.kingdoms;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.network.chat.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.*;

/** Physical tender and the fourteen placeable workshop samples. No
 * material tags, currency recipes, smelting, or public treasury access. */
final class Mint {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,Kingdoms.ID);
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,Kingdoms.ID);
    static final RegistryObject<Block> GRANARY=BLOCKS.register("granary",Granary::new);
    static final RegistryObject<Item> COPPER=coin("copper_coin",Wallet.COPPER);
    static final RegistryObject<Item> SILVER=coin("silver_coin",Wallet.SILVER);
    static final RegistryObject<Item> GOLD=coin("gold_coin",Wallet.GOLD);
    static final RegistryObject<Item> CHART=ITEMS.register("route_chart",()->new Item(new Item.Properties().stacksTo(1).tab(CreativeModeTab.TAB_MISC)){
        @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level world,net.minecraft.world.entity.player.Player user,net.minecraft.world.InteractionHand hand){
            if(user instanceof net.minecraft.server.level.ServerPlayer p)Commerce.chart(p);
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(user.getItemInHand(hand),world.isClientSide);
        }
        @Override public void appendHoverText(ItemStack item,Level world,List<Component> lines,TooltipFlag flag){
            lines.add(new TranslatableComponent("dragonkingdoms.chart.legend").withStyle(ChatFormatting.GRAY));
            lines.add(new TranslatableComponent("dragonkingdoms.chart.post").withStyle(ChatFormatting.GOLD));
            lines.add(new TranslatableComponent("dragonkingdoms.chart.trade").withStyle(ChatFormatting.GRAY));
        }
    });
    private static final String CODEX_GIVEN="DragonholdCodexGiven";
    static final RegistryObject<Item> CODEX=ITEMS.register("royal_codex",()->new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).tab(CreativeModeTab.TAB_MISC)){
        @Override public boolean isFoil(ItemStack stack){return true;}
        @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level world,net.minecraft.world.entity.player.Player user,net.minecraft.world.InteractionHand hand){
            if(world.isClientSide){
                user.playSound(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,.85f,1.15f);
                net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    ()->()->realm.kingdoms.client.CodexScreen.open());
            }
            return net.minecraft.world.InteractionResultHolder.sidedSuccess(user.getItemInHand(hand),world.isClientSide);
        }
        @Override public void appendHoverText(ItemStack item,Level world,List<Component> lines,TooltipFlag flag){
            lines.add(new TranslatableComponent("dragonkingdoms.codex.tip1").withStyle(ChatFormatting.GOLD));
            lines.add(new TranslatableComponent("dragonkingdoms.codex.tip2").withStyle(ChatFormatting.GRAY));
        }
    });
    private static final List<RegistryObject<Item>> COINS=List.of(COPPER,SILVER,GOLD);
    private static final List<RegistryObject<Item>> SAMPLES=List.of(
        tile("beam_cap",Material.WOOD),tile("frost_shingle",Material.WOOD),
        tile("star_tile",Material.STONE),panel("astral_window",Material.GLASS),
        tile("wheat_tile",Material.STONE),panel("arcade_trim",Material.WOOD),
        panel("bough_screen",Material.WOOD),lamp("resin_lamp",false),
        panel("copper_frame",Material.METAL),tile("tide_paving",Material.STONE),
        tile("clay_mosaic",Material.STONE),panel("clay_lattice",Material.STONE),
        lamp("iron_chandelier",true),panel("forged_panel",Material.METAL));

    static void register(IEventBus bus){
        BLOCKS.register(bus);ITEMS.register(bus);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(Mint::grantCodex);
    }
    private static void grantCodex(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event){
        if(!(event.getPlayer() instanceof net.minecraft.server.level.ServerPlayer p))return;
        var root=p.getPersistentData();
        var persisted=root.getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        if(persisted.getBoolean(CODEX_GIVEN))return;
        persisted.putBoolean(CODEX_GIVEN,true);
        root.put(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG,persisted);
        var book=new ItemStack(CODEX.get());
        if(!p.getInventory().add(book))p.drop(book,false);
    }
    static Item decoration(int house,int style){
        if(house<1||house>7||style<0||style>1)throw new IllegalArgumentException("Unknown workshop sample");
        return SAMPLES.get((house-1)*2+style).get();
    }
    static Item coin(int metal){return COINS.get(metal).get();}
    static int metal(ItemStack item){return item.getItem() instanceof Coin c?c.metal:-1;}
    static boolean standard(ItemStack item){
        int metal=metal(item);
        return metal>=0&&item.getTag()==null&&item.getCount()<=Wallet.STACK&&
            ItemStack.isSameItemSameTags(item,new ItemStack(coin(metal)));
    }
    private static RegistryObject<Item> coin(String id,int metal){return ITEMS.register(id,()->new Coin(metal));}
    private static RegistryObject<Item> sample(String id,RegistryObject<Block> block){
        return ITEMS.register(id,()->new BlockItem(block.get(),new Item.Properties().tab(CreativeModeTab.TAB_DECORATIONS)));
    }
    private static BlockBehaviour.Properties properties(Material m){
        SoundType sound=m==Material.WOOD?SoundType.WOOD:m==Material.GLASS?SoundType.GLASS:
            m==Material.METAL?SoundType.METAL:SoundType.STONE;
        return BlockBehaviour.Properties.of(m).sound(sound).strength(1.2f,4f);
    }
    private static RegistryObject<Item> tile(String id,Material material){
        return sample(id,BLOCKS.register(id,()->new Block(properties(material))));
    }
    private static RegistryObject<Item> panel(String id,Material material){
        return sample(id,BLOCKS.register(id,()->new Panel(properties(material).noOcclusion())));
    }
    private static RegistryObject<Item> lamp(String id,boolean hanging){
        return sample(id,BLOCKS.register(id,()->new Lamp(hanging)));
    }
    private static final class Coin extends Item {
        private final int metal;
        Coin(int m){super(new Item.Properties().stacksTo(Wallet.STACK).tab(CreativeModeTab.TAB_MISC));metal=m;}
        @Override public void appendHoverText(ItemStack item,Level world,List<Component> lines,TooltipFlag flag){
            lines.add(new TranslatableComponent("dragonkingdoms.coin.value",Wallet.value(metal)).withStyle(ChatFormatting.GOLD));
            lines.add(new TranslatableComponent("dragonkingdoms.coin.standard").withStyle(ChatFormatting.GRAY));
            if(!standard(item))lines.add(new TranslatableComponent("dragonkingdoms.coin.ignored").withStyle(ChatFormatting.RED));
        }
    }

    private static final class Panel extends HorizontalDirectionalBlock {
        private static final VoxelShape NS=box(0,0,6,16,16,10),EW=box(6,0,0,10,16,16);
        Panel(Properties p){super(p);registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING);}
        @Override public BlockState getStateForPlacement(BlockPlaceContext c){
            return defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
        }
        @Override public VoxelShape getShape(BlockState state,BlockGetter w,BlockPos p,CollisionContext c){
            return state.getValue(FACING).getAxis()==Direction.Axis.Z?NS:EW;
        }
    }
    private static final class Lamp extends Block {
        private static final VoxelShape CHANDELIER=Shapes.or(box(1,2,1,15,9,15),box(7,9,7,9,16,9));
        private static final VoxelShape LANTERN=box(2,0,2,14,15,14);
        private final boolean hanging;
        Lamp(boolean value){super(properties(Material.METAL).lightLevel(s->14).noOcclusion());hanging=value;}
        @Override public VoxelShape getShape(BlockState state,BlockGetter w,BlockPos p,CollisionContext c){
            return hanging?CHANDELIER:LANTERN;
        }
    }
}
