package realm.kingdoms;

import com.google.gson.Gson;

/** These transactions are shared by civilian meals, field armies and site crews. */
public final class StoresChecks {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        var s=new Expanse.Stores();
        check(s.accept(1,12,"seed")==12&&s.accept(2,20,"seed")==20&&s.accept(3,16,"seed")==16);
        check(s.reserve("east",8,8,1)&&s.reserve("east",8,8,1));
        check(!s.reserve("east",1,1,1)&&!s.reserve("west",8,1,0));
        check(s.physical(1)==12&&s.grain==4&&s.held(1)==8&&s.room(1)==338);
        check(!s.issue(-1,0,0,"forged")&&!s.issue(1,1,16,"overdraw"));
        check(s.grain==4&&s.wood==12&&s.stone==15&&s.revision()==4);
        check(s.issue(4,0,0,"campaign")&&!s.issue(1,0,0,"meal"));
        var gson=new Gson();
        s=gson.fromJson(gson.toJson(s),Expanse.Stores.class);
        check(s.valid()&&s.physical(1)==8&&s.grain==0);
        check(s.accept(1,Integer.MAX_VALUE,"supply")==342);
        check(s.accept(1,1,"full")==0&&s.release("east")&&!s.release("east")&&s.grain==350);
        check(s.reserve("bridge",5,19,7)&&s.collect("bridge","work")&&!s.collect("bridge","work"));
        check(s.grain==345&&s.wood==1&&s.stone==9&&s.held(1)==0&&s.valid());
        for(int i=0;i<20000;i++)check(s.issue(1,0,0,"in transit")&&s.accept(1,1,"delivered")==1);
        check(s.grain==345&&s.history().size()==24&&s.revision()==40009);
        System.out.println("P5 Stores reservation, insufficient stock, partial intake, saved custody, replay and 20,000 handoffs PASS");
    }
}
