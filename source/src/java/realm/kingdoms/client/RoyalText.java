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
    static boolean english(){return !chinese();}
    static String words(String zh,String en){return chinese()?zh:en;}
    static String realm(int h){return AtlasNames.realm(h);}
    static String badge(int h){return AtlasNames.badge(h);}
    static String dynasty(int h,int id){return id==0?unknown():words(badge(h)+"第 "+id+" 朝",badge(h)+" dynasty "+id);}
    static String watch(int n){return words("第 "+n+" 轮","Watch "+n);}
    static String unknown(){return words("早年未有记载","Earlier history unknown");}
    static String player(){return words("龙冠国王（你）","Dragonhold King (You)");}
    static String section(Section s){
        return switch(s){
            case THRONE->words("王座","Throne");
            case TREATIES->words("邦交","Diplomacy");
            case REIGNS->words("历任","Reigns");
            case EVENTS->words("大事","Milestones");
            case DIGEST->words("总览","Summary");
        };
    }
    static String relation(Relation r){
        return switch(r){
            case NORMAL->words("正常往来","Normal");
            case TRADE->words("通商盟约","Trade Pact");
            case HOSTILE->words("交恶禁运","Hostile");
            case TRUCE->words("停战休兵","Truce");
        };
    }
    static String effect(Relation r){
        return switch(r){
            case NORMAL->words("按常价做买卖，可以接对方城里的官方采购单。","Normal shop prices and official trade orders.");
            case TRADE->words("买东西再享 "+TRADE_REDUCTION+"% 优惠（最高累计减 20%）。","Extra "+TRADE_REDUCTION+"% off retail prices (up to 20% total).");
            case HOSTILE->words("双方已断绝通商，商店停业、商单暂停；可以派使节议和停战。","Trade embargoed and official orders halted. Seek a truce to reopen.");
            case TRUCE->words("恢复日常物资买卖（关税 "+TRUCE_DUTY+"%），官方商单与奢侈品暂缓。","Everyday goods open ("+TRUCE_DUTY+"% duty); official orders & luxuries paused.");
        };
    }
    static String action(Action a){
        return switch(a){
            case OPEN->words("提议通商","Offer Trade");
            case RENEW->words("续签商约","Renew Pact");
            case END->words("和平解约","End Pact");
            case TRUCE->words("提议停战","Offer Truce");
            case ACCEPT->words("同意签约","Accept");
            case DECLINE->words("婉拒提案","Decline");
            case EMBARGO->words("撕毁商约","Break Pact");
        };
    }
    static String effect(Action a){
        return switch(a){
            case OPEN->words("签约后通商 "+Diplomacy.TRADE+" 轮。"+effect(Relation.TRADE),"Opens a "+Diplomacy.TRADE+"-watch trade pact. "+effect(Relation.TRADE));
            case RENEW->words("将通商盟约从现在起续签满 "+Diplomacy.TRADE+" 轮。","Resets the trade pact to a fresh "+Diplomacy.TRADE+" watches.");
            case END->words("体面结束通商约，恢复普通往来，不伤和气。","End the pact peacefully and return to normal relations.");
            case TRUCE->words("双方收兵停战 "+Diplomacy.TRUCE+" 轮，日常商铺重新开门（关税 "+TRUCE_DUTY+"%）。",
                "Ceasefire for "+Diplomacy.TRUCE+" watches. Basic shops reopen at "+TRUCE_DUTY+"% duty.");
            case DECLINE->words("婉拒这份提案，双方 "+COOLDOWN+" 轮内暂不再提此事。",
                "Decline the offer. Neither side can propose it again for "+COOLDOWN+" watches.");
            case EMBARGO->words("立刻撕毁通商约并交恶！两国商店禁运、守卫可能爆发冲突（禁运本身不会授权边镇反攻）。",
                "Tear up the pact immediately! Trade stops and guards may clash (an embargo alone does not allow counterattacks).");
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
            case DECLARED->"Orange formally declared war";
            case FRONTIER->"Renewed contest over the frontier";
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
            case REGICIDE->"A sovereign was slain; war declared";
        };
    }
    static String result(Result r){
        return switch(r){
            case OK->words("国书已发出！","Sealed and sent!");
            case READ_ONLY->words("只有龙冠国王本人能盖章签约","Only Dragonhold's king may sign this.");
            case OUTSIDE->words("只有八大王国之间可以签订国书","Only the eight kingdoms sign treaties.");
            case STALE->words("局势刚刚变化，请重新确认条款","Things just changed — please review again.");
            case VACANCY->words("对方正在摄政过渡期，暂时签不了新约","Cannot sign while under a regency.");
            case BUSY->words("已经有份国书在等对方回信了","An offer is already awaiting reply.");
            case INVALID->words("当前关系下用不了这条约","Not available under current relations.");
            case COOLING->words("刚谈过不久，过几轮再来吧","Wait a few watches before proposing again.");
            case TOO_EARLY->words("刚签完没多久，下一轮再续约吧","Too soon to renew — try next watch.");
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
            case FALL->words("王都陷落","Capital occupied");
            case EXILE->words("王廷迁都","Court in exile");
            case RESTORE->words("王都光复","Capital retaken");
            case EXTINCTION->words("王国覆灭","Kingdom dissolved");
            case WAR->words("橙旗宣战","Orange declared war");
            case FRONTIER->words("边境敌对再起","Frontier rivalry renewed");
        };
        if(e.other()>=0)text+=" · "+realm(e.other());
        if(!e.name().isEmpty())text+=" · "+e.name();
        if(e.kind()==Annals.Kind.REGENCY||e.kind()==Annals.Kind.DEPUTY)text+=words(" 至第 "+e.value()+" 轮"," until "+e.value());
        if(e.active())text+=words(" · 现行"," · Active");
        return text;
    }
}
