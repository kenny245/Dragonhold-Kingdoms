package realm.kingdoms;
import com.google.gson.*;
import java.util.*;
import java.nio.file.*;
import static realm.kingdoms.Justice.*;

public final class RuleChecks {
    static int checks;
    static final UUID player=new UUID(52,0),other=new UUID(16,1),alice=new UUID(77,11),bob=new UUID(60,5);
    static final Place p0=new Place(0,0,0,0,"龙冠堡"),p1=new Place(3,1,-1692,-932,"寒枝堡"),
        p2=new Place(4,1,-1932,-732,"松脂村"),p3=new Place(5,1,-1312,-872,"雪线哨所"),
        distant=new Place(15,5,1128,928,"碧潮港");
    static final List<Place> places=List.of(p0,p1,p2,p3,distant);
    static final List<Event> log=new ArrayList<>();
    static final Sink sink=log::add;
    static void ok(boolean pass,String why){
        checks++;
        if(!pass)throw new AssertionError(why);
    }
    static Testimony event(Place seat,int offset,long now,boolean heavy,boolean dead,boolean privateGuard){
        var t=new Testimony(player,seat,seat.x()+offset,seat.z(),"居民",now);
        t.add(dead,true,false,heavy);
        if(privateGuard)t.tell(alice,true);
        return t;
    }
    static Justice again(Justice j){
        var gson=new Gson();
        var loaded=gson.fromJson(gson.toJson(j),Justice.class);
        loaded.validate();
        return loaded;
    }
    static void innocence(){
        var j=new Justice();
        Testimony first=event(p1,0,4,false,false,true);
        first.add(false,true,false,false).add(false,false,false,false);
        first.defending=true;
        var warning=j.report(first,p1,true,places,sink);
        ok(!warning.danger()&&warning.filed(),"one sweep = one warning");
        ok(j.peek(player,1).standing(8)==0&&j.peek(player,1).violent==0,"no discipline for sweep");
        ok(!j.report(first,p1,true,places,sink).filed(),"witness duplicate");
        j.report(event(p1,3,81,false,false,true),p1,true,places,sink);
        ok(j.grade(player,1,3,90)==EXPEL,"switched victim");
        ok(j.grade(player,1,4,90)==CLEAR,"local discipline only");
        ok(j.grade(player,1,3,571)==OBSERVE,"follow after cooling");
        ok(j.peek(player,1).trade(3,571)>0,"higher quote");
        ok(j.grade(player,1,3,9500)==CLEAR,"trade resumes");
        ok(!j.report(event(p1,0,10000,false,false,true),p1,true,places,sink).danger(),"after quiet");
        j=new Justice();
        ok(j.report(event(p1,0,3,true,false,true),p1,true,places,sink).danger(),"severe first hit");
        ok(j.grade(player,1,3,760)==REFUSE,"refuse after active resistance");
        ok(j.grade(player,1,3,1830)==OBSERVE,"milder after waiting");
        ok(isSerious(6f,20,20)&&isSerious(2f,6,20)&&!isSerious(2f,20,20),"effective damage");
        for(int i=0;i<6;i++)j.report(event(p1,i,2000+i*240,false,false,true),p1,true,places,sink);
        ok(j.peek(player,1).debt>0,"repeated light assaults are not free");
        j=new Justice();
        var a=event(p1,9,1,false,true,true);
        a.tell(bob,true);a.tell(alice,true);
        ok(j.report(a,p1,true,places,sink).felony()&&j.grade(player,1,3,2)==WANTED,"fatal civilian");
        ok(j.peek(player,1).dead==1&&j.peek(player,1).debt==1,"one crime even with many voices");
        ok(j.grade(other,1,3,2)==CLEAR&&j.grade(player,5,15,3)==CLEAR,"other player & banner");
    }
    static void courier(){
        var j=new Justice();var v=event(p1,121,100,true,true,false);
        ok(!j.report(v,p1,false,places,sink).filed(),"no recognition");
        j.advance(90100,places,sink);
        ok(j.peek(player,1)==null,"anonymous even after a long wait");
        v=event(p1,125,200,true,true,false);v.tell(bob,false);
        j.report(v,p1,false,places,sink);
        long eta=v.eta();
        ok(eta>200&&!j.interview(alice,3,1,202),"no second-hand invention");
        j.advance(eta-1,places,sink);
        ok(j.grade(player,1,3,eta-1)==CLEAR,"first return");
        j=again(j);j.advance(eta,places,sink);
        ok(j.grade(player,1,3,eta)==WANTED,"second return");
        ok(j.grade(player,1,4,eta)==CLEAR,"letter not yet delivered");
        long one=j.nextNews(player,1,4),two=j.nextNews(player,1,5);
        ok(eta<one&&one<two,"ordered travel time");
        j=again(j);j.advance(one,places,sink);
        ok(j.grade(player,1,4,one)==WANTED&&j.grade(player,1,5,one)==CLEAR,"nearby village first");
        j.advance(two,places,sink);
        ok(j.grade(player,1,5,two)==WANTED&&j.peek(player,5)==null,"home banner only");
        ok(j.peek(player,1).dead==1&&j.peek(player,1).debt==1,"propagation has no impact on sentence");
        ok(j.peek(player,1).standing(999999)<0,"persistent debt");
        var expanded=new ArrayList<>(places);expanded.add(new Place(130,1,900,400,"边镇"));
        ok(j.forward(expanded,two+1)&&j.grade(player,1,130,two+1)==CLEAR,"new posts delayed too");
        j.advance(two+9000,expanded,sink);ok(j.grade(player,1,130,two+9000)==WANTED,"new post delivered");
        j=new Justice();
        var lost=event(p1,125,200,true,true,false);lost.tell(bob,false);
        j.report(lost,p1,false,places,sink);ok(j.silence(bob),"interrupted carrier");
        j.advance(5000,places,sink);ok(j.peek(player,1)==null,"murder not transmitted");
        var both=event(p1,125,200,true,true,false);both.tell(alice,false);both.tell(bob,false);
        j.report(both,p1,false,places,sink);
        ok(both.eta()<eta,"more witnesses, less delay");
        ok(j.silence(alice),"first informant gone");
        j.advance(eta,places,sink);
        ok(j.peek(player,1).debt==1,"two messengers, only one charge");
        j=new Justice();
        var help=event(p1,2,0,true,false,false);help.tell(bob,false);
        j.report(help,p1,true,places,sink);
        ok(j.interview(bob,3,1,26),"witness reaches an officer");
        j.advance(26,places,sink);ok(j.grade(player,1,3,26)==EXPEL,"investigation resolved");
    }
    static void repair(){
        var j=new Justice();
        var a=event(p1,0,0,true,true,true);a.add(true,true,true,true);
        j.report(a,p1,true,places,sink);
        ok(j.peek(player,1).dead==2&&j.peek(player,1).debt==2,"multiple deaths, one case");
        ok(!j.canPay(player,1,1990),"no instant reset");
        for(int i=1;i<=180;i++)j.help(player,1,new UUID(7,i),Help.DEFENCE,i*400L,sink);
        ok(j.grade(player,1,3,72000)==WANTED&&j.peek(player,1).standing(72000)<0,"monster grinding cannot erase murders");
        ok(j.pay(player,1,72000,sink)&&!j.pay(player,1,72001,sink),"payment has a cooldown");
        ok(j.peek(player,1).debt==1&&j.grade(player,1,3,72003)==WANTED,"partial restitution");
        ok(j.pay(player,1,73200,sink),"paid last instalment");
        j=again(j);j.advance(120000,places,sink);
        ok(j.grade(player,1,3,120000)==CLEAR&&j.grade(player,1,4,120000)==CLEAR&&j.peek(player,1).dead==2,"no stale warrant after pardon");
        ok(!j.pay(player,1,130000,sink),"no accidental donations");
        ok(j.help(player,5,bob,Help.CARE,4000,sink)&&!j.help(player,5,bob,Help.CARE,4200,sink),"same patient's reward cooldown");
        for(int i=0;i<6;i++)j.help(player,5,new UUID(19,i),Help.DEFENCE,4300+i,sink);
        ok(j.peek(player,5).standing(4400)==9,"normal merit cap");
        ok(j.help(player,5,alice,Help.DRAGON,5000,sink),"defending against a wild dragon");
        ok(j.peek(player,5).trade(15,5100)<0,"local hero discount");
        j.report(event(p1,0,132000,true,true,true),p1,true,places,sink);
        ok(j.grade(player,1,3,132050)==WANTED&&j.peek(player,5).trade(15,132050)<0,"wanted and hero at the same time");
        ok(j.peek(player,1).history.size()<=8,"bounded audit trail");
    }

    static void king(){
        var j=new Justice();log.clear();
        j.report(event(p0,0,40,false,false,true),p0,true,places,sink);
        ok(j.peek(player,0).loyalty==72,"one mistake forgiven");
        for(int i=0;i<3;i++)j.report(event(p0,i,50+i*80,true,true,true),p0,true,places,sink);
        var king=j.peek(player,0);
        ok(king.loyalty<=12&&king.riotAt>3500&&!king.revolt,"explicit last warning");
        long limit=king.riotAt;
        var saved=again(j);
        ok(saved.pay(player,0,limit-40,sink),"king can make amends");
        saved.advance(limit+1,places,sink);
        ok(!saved.peek(player,0).revolt,"riot prevented by aid");
        j=again(j);j.advance(limit-1,places,sink);
        ok(!j.peek(player,0).revolt,"no premature revolt");
        j.advance(limit,places,sink);
        ok(j.peek(player,0).revolt,"actual rebellion");
        for(int i=0;i<3;i++)ok(j.pay(player,0,limit+MINUTE*i,sink),"rebuilding trust");
        ok(!j.peek(player,0).revolt&&j.peek(player,0).loyalty>=40,"palace loyalty restored");
        for(int i=0;i<14;i++)j.stability(player,limit+MINUTE*(5+i),sink);
        ok(j.peek(player,0).loyalty>=70,"peaceful residence");
        j.help(player,0,alice,Help.DRAGON,limit+MINUTE*22,sink);
        ok(j.peek(player,0).loyalty>=85,"positive governance");
    }
    static Survey survey()throws Exception{
        var ports=new ArrayList<Survey.Hub>();
        try(var r=Crown.resource("northwind.tsv")){
            for(String line;(line=r.readLine())!=null;){
                if(line.startsWith("#")||line.isBlank())continue;
                int[] x=Arrays.stream(line.split("\\s+")).mapToInt(Integer::parseInt).toArray();
                ports.add(new Survey.Hub(x[0],x[2],x[4],x[0]==0?303:x[0]>7?45:x[1]==0?60:x[1]==1?39:30,x[1]));
            }
        }
        return new Survey(Crown.NORTHWIND,Survey.northwind(),ports);
    }
    static void frontier()throws Exception{
        Survey g=survey();var p=new Expanse();p.permit(true);p.govern(15,false);
        ok(!p.send(g,p.realms[0],q->false),"low loyalty veto");
        int n=p.realms[0].home;
        for(int i=0;i<12;i++)p.advance(g,q->false,true);
        ok(p.emigrants>=3&&p.realms[0].home<n,"residents leave");
        ok(p.realms[0].launches==0,"no autonomous launches either");
        p.govern(68,false);for(int i=0;i<10;i++)p.advance(g,q->false,true);
        ok(p.realms[0].launches>0,"charter resumes");
        Provisioning.withoutSupply(g);
        int[] out=new int[3],finish=new int[3];
        for(int i=0;i<3;i++){
            var z=new Expanse();
            z.govern(new int[]{45,72,94}[i],false);z.permit(true);
            ok(z.send(g,z.realms[0],q->false),"can depart");
            int next=z.realms[0].next;
            // Compare construction speed with the same single active project.
            // High loyalty otherwise launches the competing second charter first.
            z.permit(false);
            ok(next>0,"schedule stored");
            var supply=new Provisioning(z,g);
            int done=0;
            for(int j=0;j<500;j++){
                supply.deliver(z);
                z.advance(g,q->false,true);z.validate();
                if(z.town(1).stage==6&&done==0)done=z.turn;
            }
            out[i]=next;finish[i]=done;
            ok(z.fought>0&&z.taken>0&&z.completed>0,"frontier and wars continue");
            if(i==1)ok(z.town(1).x==-864&&z.town(1).z==-352,"starter geography retained");
            System.out.println("simulation regime="+i+" scheduled="+next+" keep="+done+" territories="+z.towns.size()+" wars="+z.fought);
        }
        ok(out[0]>out[1]&&out[1]>out[2],"loyalty changes launch times");
        ok(finish[0]>finish[1]&&finish[1]>finish[2]&&finish[2]>0,"matched seed: governance changes keep construction time");
    }
    static void stress(){
        var j=new Justice();var r=new Random(50112);long st=System.nanoTime();
        for(int i=0;i<12000;i++){
            Place place=places.get(r.nextInt(places.size()));
            long now=i*11L;
            var t=event(place,r.nextInt(450),now,r.nextInt(4)==0,r.nextInt(6)==0,r.nextBoolean());
            if(r.nextBoolean())t.tell(bob,false);
            j.report(t,place,t.x-place.x()<75,places,e->{});
            if(i%7==0)j.silence(alice);
            j.advance(now,places,e->{});
            if(i%211==0){j.validate();j=again(j);}
        }
        j.advance(200000,places,e->{});
        j.validate();
        ok(j.runners.isEmpty()&&j.letters.isEmpty(),"reports drained");
        ok(new Gson().toJson(j).length()<24000,"bounded history");
        System.out.println("12000 incidents and save cycles ms="+((System.nanoTime()-st)/1000000));
    }
    static void deadlines(){
        var profile=new Justice.File();var m=new Justice.Mark();
        profile.seals.put(3,m);m.since=11000;
        int cases=0;
        for(int points=0;points<=100;points++)for(int hot:new int[]{0,480,750,1250,6000}){
            m.points=points;m.hot=hot==0?0:m.since+hot;
            long[] times={m.since,m.since+1,m.returnAt()-1,m.returnAt(),m.returnAt()+1,
                m.tradeAt()-1,m.tradeAt(),m.tradeAt()+1,m.since+60000};
            for(long at:times)if(at>=m.since){
                int p=m.penalty(at);
                int old=at<m.hot||p>=32?Justice.EXPEL:p>=18?Justice.REFUSE:p>=5?Justice.OBSERVE:Justice.CLEAR;
                ok(profile.grade(3,at)==old,"unchanged penalties near deadline");
                ok((at<m.returnAt())==(old==Justice.EXPEL)&&(at<m.tradeAt())==(old>=Justice.REFUSE),"time and grade agree");
                cases++;
            }
        }
        m.points=36;m.hot=0;
        ok(m.returnAt()-m.since==4200&&m.tradeAt()-m.since==12600,"36 points, two independent deadlines");
        System.out.println("CP8 deadlines unchanged across "+cases+" clock boundaries");
    }
    public static void main(String[] args)throws Exception{
        RegicideChecks.run();
        innocence();courier();repair();king();frontier();deadlines();stress();
        System.out.println("RULES PASS "+checks);
    }
}
