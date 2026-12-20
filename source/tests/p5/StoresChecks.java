package realm.kingdoms;

import com.google.gson.Gson;

/** These transactions are shared by civilian meals, field armies and site crews. */
public final class StoresChecks {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        founding();
        warehouses();
        pinned();
        seal();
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
    private static void seal(){
        var s=new Expanse.Stores();
        var bay=s.warehouse.add(0,1);var other=s.warehouse.add(0,2);
        check(s.warehouse.put(s,bay,1,12,"bread")==12&&s.warehouse.put(s,bay,5,12,"wheat")==12);
        check(s.warehouse.put(s,other,1,5,"reserve")==5&&s.reserve("busy",8,0,0)&&s.bind("busy",bay));
        check(s.reserve("ready",4,0,0)&&s.bind("ready",other));
        s.warehouse.isolate(s,bay,17);
        check(s.valid()&&bay.broken&&bay.custody[1]==12&&bay.custody[5]==12&&s.physical(1)==5);
        check(!s.collect("busy","must not ship")&&s.collect("ready","other depot still ships"));
        check(!s.issue(2,0,0,"sealed rations")&&s.issue(1,0,0,"last available ration"));
        var gson=new Gson();
        s=gson.fromJson(gson.toJson(s),Expanse.Stores.class);
        bay=s.warehouse.find(1);other=s.warehouse.find(2);
        s.warehouse.isolate(s,bay,18);
        check(s.valid()&&bay.custody[1]==12&&bay.custody[5]==12&&s.grain==0);
        check(s.warehouse.put(s,bay,1,8,"locked")==0&&s.warehouse.take(s,bay,5,8,"mill",false)==0);
        check(s.warehouse.take(s,bay,1,8,"force",true)==0&&java.util.Arrays.stream(s.warehouse.destroy(s,bay)).sum()==0);
        check(s.warehouse.put(s,other,5,4,"new shipment")==4&&s.warehouse.take(s,other,5,4,"mill",false)==4);
        System.out.println("Sealed goods: 12 bread + 12 wheat retained, only the healthy branch ships; reload and break PASS");
    }
    private static void founding(){
        var r=new Expanse.Realm(0);
        int[] shares={34,14,12,4,2,2,2,2,2,2,2,1,1};
        long[] sites=new long[shares.length];
        for(int i=0;i<shares.length;i++){
            sites[i]=100+i;
            var bay=r.warehouse.add(0,sites[i]);
            r.warehouse.allot(r,bay,shares[i]);
            check(r.physical(1)==80&&r.valid());
        }
        for(int i=0;i<shares.length;i++){
            var bay=r.warehouse.find(sites[i]);
            check(r.warehouse.at(r,bay,1)==shares[i]&&r.warehouse.allot(r,bay,shares[i])==0);
        }
        var m=r.warehouse.find(sites[2]);
        check(r.warehouse.destroy(r,m)[1]==12&&r.grain==68);
        r.warehouse.bays.remove(m);
        check(r.warehouse.allot(r,r.warehouse.add(0,sites[2]),12)==0&&r.grain==68&&r.valid());
        var newStore=r.warehouse.add(0,5555);
        check(r.warehouse.at(r,newStore,1)==0&&r.grain==68);
        System.out.println("P5 founding 34 market + 14 outer + 12 inner + 4 inn + 2 smith + 12 mine + 2 timber = 80, no re-grant PASS");
    }
    private static void pinned(){
        var s=new Expanse.Stores();var store=s.warehouse;
        var a=store.add(0,1L);var b=store.add(0,2L);var c=store.add(0,3L);
        for(var bay:java.util.List.of(a,b,c))check(store.put(s,bay,1,10,"arrival")==10);
        check(s.reserve("A",8,0,0)&&s.bind("A",a));
        check(s.reserve("C",9,0,0)&&s.bind("C",c));
        check(store.take(s,c,1,3,"local meal",false)==1);
        check(store.take(s,c,1,1,"meal",false)==0&&s.canCollect("C",c));
        check(s.issue(5,0,0,"levy")&&store.at(s,a,1)==8&&store.at(s,b,1)==7&&store.at(s,c,1)==9);
        check(store.take(s,c,1,2,"theft",true)==2&&!s.collect("C","stale")&&s.canCollect("A",a));
        check(store.at(s,c,1)==7&&s.grain==14&&s.held(1)==8);
        check(s.reserve("open",13,0,0)&&store.take(s,b,1,6,"theft",true)==6);
        check(!s.collect("open","stale")&&s.canCollect("A",a));
        check(s.collect("A","deliver")&&store.at(s,a,1)==0&&s.grain==8&&s.valid());
        System.out.println("WH-02 bound bays: local meals, levies, targeted release and final delivery PASS");
    }
    private static void warehouses(){
        var s=new Expanse.Stores();
        var a=s.warehouse.add(0,1L);var b=s.warehouse.add(0,2L);
        check(s.warehouse.put(s,a,1,12,"arrival")==12);
        check(s.warehouse.put(s,b,1,7,"arrival")==7);
        check(s.grain==19&&s.warehouse.at(s,b,1)==7&&s.warehouse.at(s,a,1)==12);
        check(s.reserve("project",15,0,0));
        check(s.warehouse.take(s,b,1,5,"meal",false)==4&&s.held(1)==15);
        check(s.warehouse.take(s,b,1,4,"requisition",true)==3&&!s.collect("project","stale"));
        check(s.grain==12&&s.warehouse.at(s,b,1)==0&&s.warehouse.at(s,a,1)==12);
        check(s.warehouse.put(s,b,1,8,"arrival")==8&&s.issue(15,0,0,"dispatch"));
        check(s.warehouse.at(s,a,1)==0&&s.warehouse.at(s,b,1)==5);
        int wheat=Warehouse.WHEAT;
        check(s.warehouse.put(s,a,wheat,377,"occupied")==377);
        check(s.warehouse.put(s,a,wheat,12,"first")==7);
        var gson=new Gson();
        s=gson.fromJson(gson.toJson(s),Expanse.Stores.class);
        a=s.warehouse.find(1L);b=s.warehouse.find(2L);
        check(s.valid()&&s.warehouse.take(s,a,wheat,377,"release",false)==377);
        check(s.warehouse.put(s,a,wheat,5,"second")==5&&s.warehouse.at(s,a,wheat)==12);
        check(s.warehouse.destroy(s,a)[wheat]==12&&s.warehouse.at(s,b,1)==5&&s.valid());
        check(s.warehouse.destroy(s,a)[wheat]==0&&s.warehouse.add(0,1L)==null);
        check(s.warehouse.destroy(s,b)[1]==5&&s.grain==0&&s.valid());
        System.out.println("WH-02/04 partial 7+5, restart, two locations, reserved stock and single destruction PASS");
    }
}
