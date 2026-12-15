package realm.kingdoms;

import java.util.Locale;
import net.minecraft.network.chat.*;

/** Reasons are chosen by the server. Only their bounded identifiers go
 * over the shop channel, so the recipient's language applies. */
public enum TradeStatus {
    OK, BOUGHT, SOLD, EXCHANGED, REPAIRED, RESTED, DELIVERED,
    MONEY, SPACE, COINS, GOODS, ODD, LOTS, STOCK, LEVEL, EMBARGO, OFFICIAL, LUXURY,
    ADULT, CLOSED, ALARM, REFUSAL, DISTANCE, WORLD, MENU, EXPIRED, CHANGED, INVENTORY,
    REPAIR_ITEM, UNDAMAGED, UNSUPPORTED, NO_ROOM, DAY, DANGER, OCCUPIED, HORSE_SPACE,
    UNAVAILABLE, FROZEN, CHECKPOINT, RETRY, RESTING;
    public Component message(){return new TranslatableComponent("dragonkingdoms.market.status."+name().toLowerCase(Locale.ROOT));}
}
