package realm.kingdoms.client;

import net.minecraft.client.Minecraft;
import realm.kingdoms.*;
import static realm.kingdoms.Diplomacy.*;
import static realm.kingdoms.RoyalPages.*;

/** Reading strings stay on the client. Selecting another language does not
 * require downloading the page again or changing a stored name. */
final class RoyalText {
    private RoyalText(){}
    private static boolean chinese(){
        return Minecraft.getInstance().getLanguageManager().getSelected().getCode().startsWith("zh");
    }
    static String words(String zh,String en){return chinese()?zh:en;}
    private static final String[] REALMS={"Dragonhold","Frostfir","Cloudbell","Goldgrain","Greenhart","Tidesail","Red Sands","Blackiron"};
    private static final String[] BADGES={"Crown","Cedar","Star","Wheat","Antlers","Sail","Sun","Anvil"};
    static String realm(int h){return words(Crown.of(h).name(),REALMS[h]);}
    static String badge(int h){return words(Crown.of(h).badge(),BADGES[h]);}
    static String dynasty(int h,int id){return id==0?unknown():words(badge(h)+"第 "+id+" 朝",badge(h)+" dynasty "+id);}
    static String watch(int n){return words("第 "+n+" 轮","Watch "+n);}
    static String unknown(){return words("此前未载","Earlier history unknown");}
    static String player(){return words("玩家君主","Player sovereign");}
    static String section(Section s){
        return switch(s){
            case THRONE->words("王朝","Throne");
            case TREATIES->words("外交","Diplomacy");
            case REIGNS->words("历任","Reigns");
            case EVENTS->words("大事","Milestones");
            case DIGEST->words("早期纪要","Early records");
        };
    }
    static String relation(Relation r){
        return switch(r){
            case NORMAL->words("常态","Normal");
            case TRADE->words("通商","Trade");
            case HOSTILE->words("敌对","Hostile");
            case TRUCE->words("停战","Truce");
        };
    }
    static String effect(Relation r){
        return switch(r){
            case NORMAL->words("按常价交易，可接官方商单。","Standard prices and official orders.");
            case TRADE->words("双方商路享受通商优惠，可接官方商单。","Route discounts and official orders.");
            case HOSTILE->words("双方禁运，暂停商店交易及官方商单。可议停战。","Embargo on goods and official orders. Seek a truce.");
            case TRUCE->words("恢复民生品，暂停官方商单与贵重货物。期满转常态。","Essentials only until normal trade resumes.");
        };
    }
    static String action(Action a){
        return switch(a){
            case OPEN->words("提议通商","Trade pact");
            case RENEW->words("续约","Renew");
            case END->words("和平终止","End pact");
            case TRUCE->words("提议停战","Seek truce");
            case ACCEPT->words("同意","Accept");
            case DECLINE->words("拒绝","Decline");
            case EMBARGO->words("违约禁运","Break pact");
        };
    }
    static String effect(Action a){
        return switch(a){
            case OPEN->words("签订后通商 "+Diplomacy.TRADE+" 轮，双边商路享受优惠。","Route discounts for "+Diplomacy.TRADE+" watches after signing.");
            case RENEW->words("签订后重新计算 "+Diplomacy.TRADE+" 轮通商期，余期不叠加。","Renew for "+Diplomacy.TRADE+" watches from signing. Time does not stack.");
            case END->words("和平终止通商，恢复常价和正常商单。","End by consent. Return to normal prices and orders.");
            case TRUCE->words("签订后撤军并停战 "+Diplomacy.TRUCE+" 轮，恢复民生品。已耗军费与实际战损保留。",
                "Withdraw for "+Diplomacy.TRUCE+" watches. Essentials return. Costs and losses stand.");
            case DECLINE->words("拒绝本次提案，双方 "+COOLDOWN+" 轮内不能重提同一条款。",
                "Decline. Neither side may propose these terms for "+COOLDOWN+" watches.");
            case EMBARGO->words("立即撕毁现行通商约，两国转为敌对。双方停止贸易和官方商单，守卫可能交战。橙旗领地及王都仍受保护。",
                "End the active pact unilaterally. Both realms become hostile. Trade and official orders stop, and guards may clash. Dragonhold lands and capitals stay protected.");
            case ACCEPT->throw new IllegalArgumentException("Display the specific terms");
        };
    }
    static String reason(Reason r){
        if(chinese())return r.text;
        return switch(r){
            case NONE->"No prior negotiations";
            case PENDING->"Awaiting reply";
            case TIMEOUT->"Offer expired";
            case CROWN->"Signatory changed. Submit a new offer.";
            case ACCEPTED->"Dragonhold agreed";
            case REFUSED->"Dragonhold declined";
            case EXPIRED->"Agreement expired";
            case BREACH->"Pact broken under an embargo";
            case CLAIM->"Dispute over resettled lands";
            case FOOD->"Grain shortage";
            case NEAR->"The route is short";
            case RELIABLE->"Earlier terms were honoured";
            case MERCHANT->"The ruler values trade";
            case PEACE->"Peaceful termination";
            case FATIGUE->"War weariness";
            case MERCY->"The ruler seeks relief for civilians";
            case REST->"Both sides need a respite";
            case DISTRUST->"A broken promise is still remembered";
            case DISTANT->"The route is too long";
            case BESIEGED->"Supplies reserved for a siege";
            case RESOLVE->"The dispute is too recent for a truce";
        };
    }
    static String result(Result r){
        return switch(r){
            case OK->words("已受理，详见双方记录","Recorded. See the latest terms.");
            case READ_ONLY->words("仅橙旗存档主人能签本国文书","Only the host may sign for Dragonhold.");
            case OUTSIDE->words("仅限八国间交涉","Only the eight kingdoms can negotiate.");
            case STALE->words("情势已变，请重看条款","Terms changed. Review them again.");
            case VACANCY->words("摄政期间暂缓新签署","A regent cannot sign new agreements.");
            case BUSY->words("已有待决提案","An offer is pending.");
            case INVALID->words("当前关系不适用","These terms do not apply.");
            case COOLING->words("同类交涉尚在冷却","These terms are on cooldown.");
            case TOO_EARLY->words("本轮已签，下一轮可议续约","Wait one watch before renewing.");
        };
    }
    static String method(Annals.Accession how,int number){
        if(how==null)return unknown();
        String way=switch(how){
            case PRESENT->words("开局在位","On the throne at founding");
            case LEGACY->words("接入时在位","On the throne at migration");
            case DESIGNATED->words("指定继承，同朝延续","Designated successor");
            case ELECTED->words("封臣过半推举","Majority vote");
            case SECOND->words("摄政后复议通过","Second ballot");
            case MERIT->words("摄政期满，按荣誉、忠诚和资历推立","Chosen on merit after regency");
            case EMERGENCY->words("王室补举新人","New royal nominee");
        };
        if(how==Annals.Accession.PRESENT||how==Annals.Accession.LEGACY||how==Annals.Accession.DESIGNATED)return way;
        return way+(number==1?words(" · 推举开朝"," · New dynasty"):words(" · 沿用原王室"," · Affiliated house"));
    }
    static String event(Milestone e){
        String text=switch(e.kind()){
            case REGENCY->words("开始摄政","Regency began");
            case DEPUTY->words("摄政换人","Regent replaced");
            case FOUND->words("先民落营","Camp founded");
            case TOWN->words("村镇建成","Town completed");
            case CASTLE->words("城堡建成","Castle completed");
            case DISTRICT->words("王都扩建完工 · 地块 "+(e.value()+1),"Capital expanded · Plot "+(e.value()+1));
            case WON->words("接管旧领","Territory acquired");
            case LOST->words("边镇易帜","Territory lost");
            case REBUILT->words("荒镇重建","Settlement rebuilt");
            case RECOVERED->words("灾后复兴","Recovered from disaster");
            case TRADE->words("签订通商约","Trade pact signed");
            case RENEW->words("通商续约","Pact renewed");
            case END->words("和平终止通商","Pact ended by consent");
            case TRUCE->words("停战生效","Ceasefire signed");
            case EXPIRE->words("条约期满","Agreement expired");
            case BREACH->words("违约禁运","Embargo imposed");
        };
        if(e.other()>=0)text+=" · "+realm(e.other());
        if(!e.name().isEmpty())text+=" · "+e.name();
        if(e.kind()==Annals.Kind.REGENCY||e.kind()==Annals.Kind.DEPUTY)text+=words(" 至第 "+e.value()+" 轮"," until "+e.value());
        if(e.active())text+=words(" · 现行"," · Active");
        return text;
    }
}
