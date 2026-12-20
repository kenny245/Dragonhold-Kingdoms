package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.RuleChecks.*;
import static realm.kingdoms.Justice.*;

final class RegicideChecks {
    static void run(){
        for(int mode=0;mode<5;mode++){
            var m=AccountChecks.pair(1);var r=m.realms[1];var peers=r.peers;
            var left=peers.find(17);var right=peers.find(25);
            right.trust=20;
            ThroneChecks.designate(m,41);
            var towns=List.of(p1,new Place(FRONTIER+1,1,p1.x()+320,p1.z(),"河谷"),
                new Place(FRONTIER+2,1,p1.x()+940,p1.z(),"山城"),distant);
            var j=new Justice();
            var death=event(p1,0,100,true,true,mode==1||mode==4);
            death.monarch=peers.ruler;death.defending=mode==4;
            if(mode==2||mode==3)death.tell(bob,false);
            ThroneChecks.kill(m,death.monarch);
            ok(peers.ruler==41&&m.town(1).lord==17&&m.town(2).lord==25,"same country, only the king changes");
            Sink notify=e->{if(e.monarch()!=0){peers.news(m,e);if(e.type()==Type.WARRANT||e.type()==Type.ARRIVAL)m.diplomacy.regicide(m,e.house());}};
            j.report(death,p1,true,towns,notify);
            if(mode==3)ok(j.silence(bob),"witness died before the report");
            if(mode==0||mode==3){
                j.advance(30000,towns,notify);
                ok(j.peek(player,1)==null&&!m.foes(0,1)&&m.log.stream().noneMatch(l->l.text.contains("弑君")),"no name or war without witnesses");
                continue;
            }
            long at=100;
            if(mode==2){
                at=death.eta();j=again(j);
                j.advance(at-1,towns,notify);
                ok(j.grade(player,1,3,at-1)==CLEAR&&m.log.stream().noneMatch(l->l.text.contains("弑君")),"no charge in transit");
                j.advance(at,towns,notify);
            }
            ok(j.grade(player,1,3,at)==WANTED&&j.peek(player,1).cause.contains("弑君"),"local verdict");
            ok(left.recall().contains("悼念")&&right.recall().contains("旧王"),"distant attitudes before letter");
            long a=j.nextNews(player,1,FRONTIER+1),b=j.nextNews(player,1,FRONTIER+2);
            ok(a>at&&b>a,"letters travel separately");
            j=again(j);j.advance(a,towns,notify);
            ok(left.recall().contains(mode==4?"协防":"伸冤")&&right.recall().contains("旧王"),"one informed fief");
            j=again(j);j.advance(b,towns,notify);j.advance(b,towns,notify);
            ok(right.recall().contains(mode==4?"协防":"按律")&&j.peek(player,1).debt==4&&m.foes(0,1)&&m.diplomacy.declared(1)&&j.peek(player,5)==null,"knowledge, regicide war, not a second sentence");
            ok(m.log.stream().filter(l->l.text.contains("弑君")).count()==1,"single historic finding");
        }
        System.out.println("P3 CP7 anonymous, immediate, delayed, silenced, defence, two separate local reactions PASS");
    }
}
