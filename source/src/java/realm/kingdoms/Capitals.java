package realm.kingdoms;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

/** The server alone identifies the palace, loss posts, occupier and clock.
 * No claim based on a missing entity, client coordinate, or unloaded chunk. */
final class Capitals {
    private final Frontier f;
    private int occupying,progress;
    private long last=-1;
    Capitals(Frontier f){this.f=f;}
    boolean defeated(int h,int post){
        return f.sim.postDown(h,post);
    }
    void loss(int h,int post){
        if(h>0&&h<8&&post>=0&&post<Army.PALACE&&f.sim.capital(h)==0&&
            f.sim.controlsHome(h)&&!f.sim.diplomacy.declared(h)){
            // In peacetime the ordinary census vacancy controls replacement.
            if(f.sim.realms[h].men>0){Expanse.debit(f.sim.realms[h],1);f.changed();}
            return;
        }
        if(!f.sim.losePost(h,post))return;
        var march=f.sim.army.besieging(h);
        if(march!=null&&march.opposition>0){
            march.opposition=Math.min(march.opposition-1,strength(h));
            march.observed=f.sim.turn+1;
        }
        f.changed();
    }
    int strength(int h){
        for(var site:f.watch.chart.sites)if(site.key()==f.sim.capital(h)){
            if(site.house()==0)return Integer.bitCount(f.sim.rallyPosts(h));
            int slots=Blueprint.forSite(site).posts.size(),left=0;
            if(slots<1||slots>20)return 21;
            for(int i=0;i<slots;i++)if(!defeated(h,site.key()*20+i))left++;
            return left;
        }
        return 21;
    }
    private static final int[][] RING={{0,5},{4,4},{5,0},{4,-4},{0,-5},{-4,-4},{-5,0},{-4,4}};
    void rally(Site site){
        int h=f.sim.original(0),posts=f.sim.rallyPosts(h);
        var w=f.watch;
        if(posts==0||!w.nearby(site.waypoint(),90))return;
        for(int n=0;n<RING.length&&w.postBudget>0;n++){
            if((posts&(1<<n))==0||w.active.containsKey(n))continue;
            var slot=RING[n];
            var a=w.surface(site.x()+slot[0],site.z()+slot[1]);
            if(a==null)continue;
            var b=w.surface(site.x()+slot[0]*2,site.z()+slot[1]*2);
            if(b==null||Math.abs(a.getY()-b.getY())>2)b=a;
            w.garrison(h,n==0?Human.CAPTAIN:n%3==2?Human.RANGER:Human.GUARD,n,a,b);
        }
    }
    static BlockPos court(Site s){
        if(s.house()==0)return s.waypoint();
        return s.districts()?CityPlan.of(s).first("court").feet(s):s.at(0,1,s.approach()-9);
    }
    void guideFlag(ServerPlayer p,int key){
        var standard=f.sieges.at(key);
        if(standard!=null)p.displayClientMessage(Component.translatable("dragonkingdoms.siege.guide",
            standard.toShortString(),BannerSiege.RADIUS,BannerSiege.DURATION/20),false);
    }
    void guide(ServerPlayer p,int h){
        if(h<1||h>7||!f.sim.controlsHome(h))return;
        for(var site:f.watch.chart.sites)if(site.key()==f.sim.capital(h)){
            if((f.watch.book.visited()&(1L<<site.key()))==0)return;
            if(f.sim.continent){
                guideFlag(p,site.key());
                return;
            }
            p.displayClientMessage(Component.translatable("dragonkingdoms.siege.legacy",court(site).toShortString()),false);
            return;
        }
    }
    private String nextPost(Site site){
        int i=0;
        for(var post:Blueprint.forSite(site).posts){
            if(!defeated(f.sim.original(site.house()),site.key()*20+i++))
                return site.at(post.x(),post.floor()+1,post.z()).toShortString();
        }
        return "—";
    }
    void tick(long now){
        if(progress==0&&now%20!=0)return;
        if(last!=now-1)progress=0;
        last=now;
        ServerPlayer ruler=null;
        for(var p:f.world.players())if(Court.actual(p)&&f.allowed(p)&&p.getUUID().equals(f.watch.court.book.ruler)&&
            !p.isSleeping()){ruler=p;break;}
        boolean claiming=false;
        for(var site:f.watch.chart.sites){
            int h=f.sim.original(site.house());
            if(h<1||h>7||site.type()!=Site.CAPITAL)continue;
            var r=f.sim.realms[h];
            r.defended=false;
            if(!f.watch.wildEnabled()||!f.sim.diplomacy.declared(h))continue;
            var gate=court(site);
            var march=f.sim.army.besieging(h);
            if(march!=null&&march.stage==Expedition.Stage.CONTACT&&
                (f.near(gate,96)||f.near(site.waypoint(),96)))march.observed=f.sim.turn+1;
            if(f.sim.continent){
                // The palace timer is retained only for pre-continent saves.
                // A present battle is decided at the market, even with no posts left.
                if(f.sim.atStandard(site.key())){
                    if(march!=null&&march.stage==Expedition.Stage.CONTACT)march.observed=f.sim.turn+1;
                    r.defended=f.sim.held(site.key())&&ruler!=null&&f.near(f.sieges.at(site.key()),96);
                }
                continue;
            }
            if(ruler==null||!gate.closerToCenterThan(ruler.position(),10)||!Watch.loaded(f.world,gate,1))continue;
            if(f.sim.held(site.key())){r.defended=true;continue;}
            if(site.house()!=0&&!f.watch.landmarks.status(site).valid())continue;
            int left=strength(h);
            if(left>0){
                if(now%20==0)ruler.displayClientMessage(Component.literal("§6王宫 · 尚有 "+left+" 处守军 · 下一岗 "+nextPost(site)),true);
                continue;
            }
            if(march!=null&&march.stage==Expedition.Stage.CONTACT){
                if(now%20==0)ruler.displayClientMessage(Component.literal("§6围城军正在接管王都"),true);continue;
            }
            claiming=true;
            if(occupying!=h||progress==0){occupying=h;progress=1;}else progress++;
            if((progress-1)%20==0)ruler.displayClientMessage(Component.literal("§6占领王宫 · "+((progress-1)/20)+" / 15 秒"),true);
            if(progress>300&&f.sim.captureCapital(h)){
                progress=0;Expedition.prune(f.sim);report();
            }
        }
        if(!claiming)progress=0;
    }
    void report(){
        if(f.sim.announcements.isEmpty())return;
        f.watch.court.map.refresh();
        for(var news:f.sim.announcements){
            var emblem=Component.translatable("dragonkingdoms.atlas.realm."+f.sim.original(news.house()));
            var status=Accession.message(news.code());
            var msg=news.site()>=0?Component.translatable("dragonkingdoms.siege.outcome",status,emblem,
                Component.translatable("dragonkingdoms.atlas.place."+news.site())):
                Component.literal("◆ ").append(emblem).append(" · ").append(status)
                    .append(news.place().isBlank()?"":" · "+news.place());
            for(var player:f.world.getServer().getPlayerList().getPlayers())player.displayClientMessage(msg,false);
        }
        f.sim.announcements.clear();f.changed();
        for(var player:f.world.players())f.send(player);
    }
}
