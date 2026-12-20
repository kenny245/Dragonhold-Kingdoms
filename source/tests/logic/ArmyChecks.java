package realm.kingdoms;

import com.google.gson.Gson;
import java.util.*;

public final class ArmyChecks {
    private static void check(boolean v,String why){
        if(!v)throw new AssertionError(why);
    }
    private static void bad(Expanse m){
        try{m.validate();throw new AssertionError("damaged roll accepted");}
        catch(IllegalStateException rejected){}
    }
    public static void main(String[] args){
        var m=new Expanse();
        var a=m.army;
        for(int i=0;i<10;i++)a.enlist(new UUID(7,i),i,i<4?1:2,i,64,8,24);
        check(a.roll.size()==10&&a.roll.get(0).leader&&a.roll.get(4).leader,"formation leaders");
        var shield=a.roll.get(0);
        check(a.arrange(shield,3,true)&&a.roll.get(1).leader&&shield.leader,"split and replace");
        check(a.arrange(shield,1,true)&&!a.roll.get(1).leader,"merge and promote");
        var order=new Army.Order();order.task=Army.Task.HOLD;order.number=a.next++;
        order.issuer=new UUID(5,2);order.radius=12;
        shield.order=order;shield.receipt=order.number;
        check(!a.arrange(shield,2,true),"cannot borrow a commanded man");
        var gson=new Gson();
        m=gson.fromJson(gson.toJson(m),Expanse.class);m.validate();a=m.army;
        check(a.roll.get(0).order.number==1&&a.roll.get(4).arrows==32,"reload");
        a.roll.get(1).leader=true;bad(m);a.roll.get(1).leader=false;
        a.roll.get(1).person=shield.person;bad(m);a.roll.get(1).person=new UUID(7,1);
        a.dismiss(a.roll.get(0));
        check(a.roll.get(1).leader&&a.find(shield.person)==null,"confirmed death");
        var relief=a.enlist(new UUID(8,11),0,1,0,64,8,24);
        check(relief.order==null&&!relief.leader,"no inherited orders or leadership");
        m.validate();
        System.out.println("Army: split, merge, leadership, detach, death, re-entry and damaged rolls pass");
    }
}
