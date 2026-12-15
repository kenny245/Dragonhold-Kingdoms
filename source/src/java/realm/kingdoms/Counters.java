package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Integration branch supplies the authored counter and live trade policy.
 * Unknown blocks always fall through to their original interaction. */
final class Counters {
    static Commerce.Counter find(ServerPlayer player,BlockPos pos){return null;}
    static Commerce.Policy policy(ServerPlayer player,int owner){return new Commerce.Policy(0,true,true,true,0);}
}
