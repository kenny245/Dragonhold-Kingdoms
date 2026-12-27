package realm.kingdoms;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.*;
import static realm.kingdoms.ParleyWire.*;

/** All actions originate at a live, visible, registered individual. No
 * conversation holds navigation, attack goals, a post or an inventory slot. */
final class Parley {
    private Parley(){}
    private static final long LIFETIME=600;
    private record Visit(Page page,long ends,long seal,PrivateTrade.Plan offer){}
    private static final Map<ServerPlayer,Visit> visits=new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> opened=new WeakHashMap<>();
    static void open(Court court,ServerPlayer p,LivingEntity v){
        if(!start(court,p,v,0))p.displayClientMessage(Component.translatable("dragonkingdoms.talk.away"),true);
    }
    static boolean fromShop(ServerPlayer p,LivingEntity v,long from){return start(Watch.court(p.level()),p,v,from);}
    static boolean near(Court c,ServerPlayer p,LivingEntity v){
        return c!=null&&v!=null&&c.world==p.level()&&v.level()==p.level()&&Court.actual(p)&&!p.isSleeping()&&p.containerMenu==p.inventoryMenu
            &&c.player(p.getUUID())==p&&v.isAlive()&&!v.isRemoved()&&c.world.getEntity(v.getUUID())==v&&p.distanceToSqr(v)<=36
            &&!v.isInvisibleTo(p)&&p.hasLineOfSight(v)&&Life.managed(v);
    }
    static Reply barrier(Court c,ServerPlayer p,LivingEntity v){
        if(WarAlarm.limited(c,v))return Reply.UNSAFE;
        if(v.isSleeping())return Reply.ASLEEP;
        if(v instanceof Mob m&&m.getTarget()!=null||v.hurtTime>0||p.hurtTime>0||!c.atPeace(p))return Reply.UNSAFE;
        var at=c.map.home(v);
        if(at!=null&&c.response.frightened(v,at))return Reply.UNSAFE;
        if(v instanceof Human r&&r.guard()&&(r.house()==Crown.WOLVES||Watch.foes(c.world,0,r.house())))return Reply.FORBIDDEN;
        return null;
    }
    static boolean orders(Court c,ServerPlayer p){
        var f=c.watch.frontier;
        return f!=null&&f.allowed(p)&&p.getUUID().equals(c.book.ruler)&&f.sim.accepts()&&!c.rebellion();
    }
    static boolean civilian(LivingEntity v){
        return v instanceof Human h&&h.resident()&&!h.guard()&&!h.isBaby();
    }
    static boolean watchable(LivingEntity v){
        return v instanceof Human h&&h.resident()&&!h.isBaby();
    }
    /** The field roster and the conversation consult the same live post,
     * sovereign, term, cargo assignment and personal consent. */
    static Reply duty(Court c,ServerPlayer p,LivingEntity v,int seat,long stamp,boolean enlist,boolean commit){
        if(!orders(c,p)||!watchable(v)||!near(c,p,v))return Reply.NO_AUTHORITY;
        var at=c.map.home(v);
        if(at==null||at.house()!=0||at.key()!=seat||seal(c,seat)!=stamp)return Reply.NO_AUTHORITY;
        if(barrier(c,p,v)!=null||enlist==Human.guard(v)||
            enlist&&c.watch.frontier.buildings.occupied(v.getUUID()))return Reply.DECLINED;
        if(!commit)return enlist?Reply.ENLIST:Reply.DISMISS;
        if(!Life.enlist(v,enlist?12000:0))return Reply.DECLINED;
        return enlist?Reply.ENLISTED:Reply.DISMISSED;
    }
    static long seal(Court c,int site){
        var f=c.watch.frontier;
        if(f==null)return -1;
        var t=site<Justice.FRONTIER?null:f.sim.town(site-Justice.FRONTIER);
        return ((long)f.sim.realms[0].peers.line.seal<<32)|(t==null?0L:Integer.toUnsignedLong(t.seal));
    }
    private static boolean commands(Court c,ServerPlayer p,LivingEntity v,Justice.Place at){
        return at!=null&&at.house()==0&&!v.isBaby()&&!(v instanceof Human h&&h.freight!=0)&&orders(c,p);
    }
    private static int flags(Court c,ServerPlayer p,LivingEntity v,Justice.Place at){
        int flags=v.getHealth()<v.getMaxHealth()?HURT:0;
        if(Human.guard(v))flags|=GUARD;
        if(watchable(v))flags|=CIVIL;
        if(commands(c,p,v,at))flags|=ORDERS;
        if((civilian(v)||v instanceof Human h&&h.freight!=0)&&Commerce.market(c.world).canOffer(c,p,v))flags|=TRADE;
        return flags;
    }
    private static String clip(String s,int limit){
        if(s==null)return "";
        s=s.replaceAll("[\\p{Cntrl}§]"," ");
        if(s.length()<=limit)return s;
        int end=limit-1;
        if(Character.isHighSurrogate(s.charAt(end-1)))end--;
        return s.substring(0,end)+"…";
    }
    static boolean start(Court c,ServerPlayer p,LivingEntity v,long from){
        var page=begin(c,p,v,from);
        if(page==null)return false;
        send(p,page);return true;
    }
    static Page begin(Court c,ServerPlayer p,LivingEntity v,long from){
        if(c==null||Objects.equals(opened.put(p,c.time()),c.time())||!near(c,p,v))return null;
        Commerce.market(c.world).close(p.getUUID());
        if(WarAlarm.limited(c,v))p.displayClientMessage(WarAlarm.closed(),true);
        var reply=barrier(c,p,v);
        if(reply==null&&(!PrivateTrade.recover(p)||!PrivateTrade.recover(v)))reply=Reply.FROZEN;
        return display(c,p,v,token(),from,reply==null?Reply.GREET:reply,null,0);
    }
    private static Page display(Court c,ServerPlayer p,LivingEntity v,long session,long from,Reply reply,PrivateTrade.Plan plan,long id){
        var at=c.map.home(v);int site=at==null?-1:at.key();
        boolean blocked=reply==Reply.UNSAFE||reply==Reply.ASLEEP||reply==Reply.FORBIDDEN||reply==Reply.EXPIRED||reply==Reply.AWAY;
        int actions=blocked?0:flags(c,p,v,at);
        String story="";
        if(!blocked){
            Life.face(v,p);
            if(reply==Reply.WORK)story=Life.work((Human)v,p,c,(actions&TRADE)!=0);
            else if(reply==Reply.NEWS)story=Life.news((Human)v,p,c);
            else if(reply==Reply.CHAT&&Life.managed(v))story=Life.chat((Human)v,p,c,(actions&TRADE)!=0);
            else if(reply==Reply.HELP||reply==Reply.RELAY)story=Life.help((Human)v,p,c,reply==Reply.RELAY);
            else if(reply==Reply.FAMILY)story=Households.family(c.watch,(Human)v,p.getLanguage().startsWith("zh"));
            else story=Life.story(v,p);
            if(reply==Reply.GREET&&id==0)id=PrivateTrade.remembered(v,p);
        }
        var page=new Page(session,token(),from,v.getId(),v.getUUID(),actions,site,
            at==null?"":clip(at.label(),48),reply,clip(story,200),plan==null?0:plan.given(),plan==null?0:plan.count(),
            plan==null?0:plan.received(),new Tray(p).total(),id);
        if(Inspector.ENABLED)Observation.reply(page,c.time());
        if(!blocked)visits.put(p,new Visit(page,c.time()+LIFETIME,seal(c,site),plan));
        else visits.remove(p);
        return page;
    }
    static Page current(ServerPlayer p){
        var visit=visits.get(p);return visit==null?null:visit.page;
    }
    static void interrupt(ServerPlayer p,int site,boolean linked){
        var page=current(p);
        if(page==null||page.site()!=site)return;
        visits.remove(p);
        if(p.serverLevel().getEntity(page.person()) instanceof Human h&&p.getUUID().equals(h.day.visitor))
            h.day.visitor=null;
        if(linked)send(p,new Page(page.session(),token(),page.session(),page.entity(),page.person(),
            0,site,page.place(),Reply.UNSAFE,"",0,0,0,0,0));
    }
    static void handle(ServerPlayer p,Intent intent){
        var page=respond(p,intent);if(page!=null)send(p,page);
    }
    static Page respond(ServerPlayer p,Intent intent){
        var c=Watch.court(p.level());if(c==null)return null;
        if(intent.act()==Act.LOOK){
            if(c.world.getEntity(intent.entity()) instanceof LivingEntity v&&v.getUUID().equals(intent.person()))open(c,p,v);
            return null;
        }
        var visit=visits.get(p);
        if(visit==null||visit.page.session()!=intent.session()||visit.page.token()!=intent.token()||
            visit.page.entity()!=intent.entity()||!visit.page.person().equals(intent.person()))return null;
        // Consume before interacting with any item, listener, or shop.
        visits.remove(p);
        if(intent.act()==Act.CLOSE){
            if(c.world.getEntity(intent.entity()) instanceof Human h&&p.getUUID().equals(h.day.visitor))h.day.visitor=null;
            return null;
        }
        var page=visit.page;
        if(!(c.world.getEntity(intent.entity()) instanceof LivingEntity v)||!v.getUUID().equals(page.person())||!near(c,p,v)){
            return new Page(page.session(),token(),page.session(),page.entity(),page.person(),0,-1,"",Reply.AWAY,"",0,0,0,0,0);
        }
        Reply reply=barrier(c,p,v);
        if(c.time()>=visit.ends)reply=Reply.EXPIRED;
        var at=c.map.home(v);
        boolean royal=page.has(ORDERS)&&commands(c,p,v,at)&&page.site()==at.key()&&visit.seal==seal(c,page.site());
        PrivateTrade.Plan preview=null;
        long receipt=0;
        if(reply==null)switch(intent.act()){
            case WORK->reply=Reply.WORK;
            case NEWS->reply=Reply.NEWS;
            case FAMILY->reply=Reply.FAMILY;
            case HELP->{
                // A neighbour can volunteer. Neither a warrant nor a royal assignment is created.
                var f=c.watch.frontier;
                reply=f!=null&&civilian(v)&&at!=null&&at.key()==page.site()&&
                    !Watch.foes(c.world,at.house(),Crown.HOME)&&c.law.grade(p.getUUID(),at.house(),at.key(),c.time())<Justice.REFUSE&&
                    f.ledger.harvest.relay(f,(Human)v)!=null?Reply.RELAY:Reply.HELP;
            }
            case SHOP->{
                // A keeper may be real while this customer is refused.
                // Only leave the conversation once a shop session exists.
                if(page.has(TRADE)&&Commerce.offer(c,p,v)&&Commerce.market(c.world).session(p)!=null)return null;
                reply=Reply.NO_SHOP;
            }
            case COMFORT,PRAISE,SCOLD,CHAT->{
                var n=v.getPersistentData();
                if(c.time()<n.getLong("DragonholdChatNext"))reply=Reply.WAIT;
                else{
                    n.putLong("DragonholdChatNext",c.time()+600);
                    if(intent.act()==Act.CHAT)Life.record(v,p,Memories.Kind.GREETING);
                    else Life.social(v,p,intent.act()==Act.SCOLD?-1:intent.act()==Act.PRAISE?1:0);
                    reply=Reply.valueOf(intent.act().name());
                }
            }
            case ENLIST,DISMISS->reply=royal?duty(c,p,v,page.site(),visit.seal,intent.act()==Act.ENLIST,false):Reply.NO_AUTHORITY;
            case GIFT,SWAP,HEAL,REWARD->{
                if(intent.act()==Act.REWARD&&!royal)reply=Reply.NO_AUTHORITY;
                else if(!PrivateTrade.recover(p)||!PrivateTrade.recover(v))reply=Reply.FROZEN;
                else{
                    var offer=PrivateTrade.offer(p,v,intent.act(),intent.slot(),intent.count());
                    reply=offer.reply();preview=offer.plan();
                }
            }
            case CONFIRM->{
                if(!page.pending())reply=Reply.EXPIRED;
                else if(page.reply()==Reply.ENLIST||page.reply()==Reply.DISMISS){
                    boolean enlist=page.reply()==Reply.ENLIST;
                    reply=royal?duty(c,p,v,page.site(),visit.seal,enlist,true):Reply.NO_AUTHORITY;
                }else if(visit.offer==null||!visit.offer.matches(p,v))reply=Reply.CHANGED;
                else if(visit.offer.act()==Act.REWARD&&!royal)reply=Reply.NO_AUTHORITY;
                else{
                    receipt=PrivateTrade.commit(p,v,visit.offer);
                    if(receipt<0){receipt=0;reply=Reply.DECLINED;}
                    else if(receipt==0)reply=Reply.FROZEN;
                    else{
                        preview=visit.offer;
                        reply=switch(preview.act()){
                            case SWAP->Reply.EXCHANGED;case HEAL->Reply.HEALED;case REWARD->Reply.REWARDED;
                            default->Reply.GIVEN;
                        };
                    }
                }
            }
            default->reply=Reply.EXPIRED;
        }
        return display(c,p,v,page.session(),page.session(),reply,preview,receipt);
    }
}
