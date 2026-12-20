package realm.kingdoms;

import com.google.gson.Gson;
import java.util.*;

public final class PeopleChecks {
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        var book=new People();
        var ids=new ArrayList<UUID>();
        int deaths=0;
        for(int i=0;i<300;i++){
            var id=new UUID(42,i);
            ids.add(id);
            var person=book.register(id,"house/"+i,0,1);
            check(person!=null&&person.arrive()==1);
            check(book.register(new UUID(43,i),person.source,0,2)==null);
            check(person.arrive()==0);
            boolean posted=i<35||i>=100&&i<115||i>=150&&i<155;
            if(posted){
                check(person.leave(1)&&person.arrive()==2&&!person.leave(1));
                check(!book.death(person,1,2));
                if(i<14||i>=100&&i<106||i>=150&&i<152){
                    check(book.death(person,2,3)&&!book.death(person,2,4));
                    deaths++;
                }else check(person.leave(2)&&person.arrive()==3);
            }
        }
        check(deaths==22&&book.count()==300&&book.at(0).size()==278);
        var gson=new Gson();
        String json=gson.toJson(book);
        var back=gson.fromJson(json,People.class);
        back.rebuild();back.rebuild();
        check(back.at(0).size()==278&&json.equals(gson.toJson(back)));
        check(back.get(ids.get(0)).arrive()==0&&back.get(ids.get(20)).arrive()==4);
        check(back.register(new UUID(43,0),"house/0",0,12003)!=null);
        check(!back.get(ids.get(0)).living()&&back.at(0).size()==279);
        var bad=gson.fromJson(json.replace(ids.get(2).toString(),ids.get(3).toString()),People.class);
        try{bad.rebuild();throw new AssertionError();}catch(IllegalStateException expected){}
        var apprentice=back.get(ids.get(20));
        check(apprentice.workTime(2)==2&&apprentice.workTime(3)==3);
        for(int n=0;n<24;n++)apprentice.practice();
        check(apprentice.workTime(2)==1&&apprentice.workTime(3)==2);
        apprentice.body.pain=250;
        check(apprentice.workTime(2)==2&&apprentice.workTime(3)==3);
        var afterPractice=gson.fromJson(gson.toJson(back),People.class);
        afterPractice.rebuild();
        check(afterPractice.get(apprentice.id).skill==24);
        var memory=new Memories();
        var player=new UUID(71,1253);
        check(memory.note(10,83,Memories.Kind.WARNING,player,false));
        check(memory.danger(95).other==null);
        check(!memory.note(10,83,Memories.Kind.ALARM,player,true));
        check(memory.recent.size()==1&&player.equals(memory.danger(99).other));
        for(int i=0;i<80;i++)memory.note(i+55,i+120,Memories.Kind.GREETING,new UUID(17,i),true);
        check(memory.recent.size()==24&&memory.friends.size()==16);
        // Only known parents and evidence count. An address never creates kinship.
        var parent=back.get(ids.get(20));var other=back.get(ids.get(21));
        var child=back.get(ids.get(22));var cousin=back.get(ids.get(23));
        var sibling=back.get(ids.get(24));var elder=back.get(ids.get(25));
        child.first=parent.id;child.second=other.id;child.home=cousin.home=55;
        check(!back.closeKin(child,cousin)&&!child.family(cousin));
        sibling.second=parent.second=elder.id;cousin.first=sibling.id;
        check(back.closeKin(child,elder)&&back.closeKin(child,sibling)&&back.closeKin(child,cousin));
        parent.partner=other.id;other.partner=parent.id;
        check(!back.together(parent,sibling)&&parent.family(other)&&!back.closeKin(parent,other));
        var remembered=child.memory;
        remembered.note(300,600,Memories.Kind.GIFT,player,true);
        check(!remembered.note(301,720,Memories.Kind.GREETING,player,true)&&remembered.find(player).trust==2);
        for(int i=0;i<48;i++)remembered.note(302+i,1000+700*i,Memories.Kind.GREETING,new UUID(3,i),true);
        check(remembered.find(player).thanks==2&&remembered.recent(Memories.Kind.GIFT,0));
        var copy=gson.fromJson(gson.toJson(back),People.class);copy.rebuild();
        var faded=copy.get(child.id).memory;
        faded.fade(72600);faded.fade(72600);
        check(faded.find(player).trust==1&&faded.find(player).last==600);
        check(remembered.find(player).trust==2&&copy.closeKin(copy.get(child.id),copy.get(cousin.id)));
        System.out.println("Household continuity, distant kin, unrelated neighbours, directional memory & decay OK");
        System.out.println("300 identities, 55 temporary postings, 22 deaths, 278 survivors. Rebuild, stale callbacks and succession OK");
    }
}
