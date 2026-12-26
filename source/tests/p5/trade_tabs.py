"""Exercise the actual TradeScreen selection methods without a client.
Only the snapshot, translations and widget fields are fixtures. The item
catalogue and the selection/refresh methods come from the current sources.
"""
from pathlib import Path
import sys, tempfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from quiet import ROOT, QA, J17, compile_to, run, CLASSPATH
gson=next(p for p in CLASSPATH if p.name.startswith('gson-'))
import os

src = ROOT / 'src/java/realm/kingdoms'
screen = (src / 'client/TradeScreen.java').read_text(encoding='utf8')
refresh = screen[screen.index('    private void replace('):screen.index('    @Override protected void init(')]
tabs = screen[screen.index('    private static int category('):screen.index('    private void cycle(')]
probe = """package realm.kingdoms;
import java.util.*;
import static realm.kingdoms.Goods.*;
final class TradeTabs {
    enum TradeStatus { OK, BOUGHT, SOLD }
    record TradeView(int wallet,List<Row> rows,List<Route> routes){
        record Row(String id){}
        record Route(int house){}
        boolean chart(){return false;}
        int origin(){return 1;}
        TradeStatus status(){return TradeStatus.OK;}
    }
    final List<Integer> choices=new ArrayList<>();
    TradeView report;
    int tab,selected,lots,confirm,waiting;
    boolean asking,counterOnly;
    TradeStatus result;
    String receipt;
    String tr(String key,Object... args){return key;}
    static TradeView view(int services,int wallet,TradeView.Route... routes){
        var rows=Goods.lines(1).stream().filter(line->Goods.offered(line,services,3,1))
            .map(line->new TradeView.Row(line.id())).toList();
        return new TradeView(wallet,rows,List.of(routes));
    }
    static void check(boolean b){if(!b)throw new AssertionError();}
""" + refresh + tabs + """
    void test(){
        report=view(MASON|EXCHANGE,100);
        selectTab(2);check(count()==4);
        selected=3;lots=4;confirm=50;waiting=180;
        replace(view(MASON,100));
        check(tab==0&&count()==2&&row().id().equals("buy_stone_bricks"));
        check(choices.stream().allMatch(i->i<report.rows().size())&&lots==1&&confirm==0&&waiting==0);

        report=view(BUTCHER|INN,0);
        selectTab(2);check(row().id().equals("guest_room"));
        replace(view(BUTCHER,0));
        check(tab==1&&line().bid());

        report=view(FARMER|FARM,50,new TradeView.Route(1),new TradeView.Route(7));
        selectTab(0);
        String keep="buy_baked_potato";
        while(selected<count()&&!row().id().equals(keep))selected++;
        check(selected<count());
        replace(view(FARMER,50));check(row().id().equals(keep));
        report=view(FARMER|FARM,50,new TradeView.Route(1),new TradeView.Route(7));
        selectTab(3);replace(view(FARMER,50));check(tab==0&&count()>0);

        report=view(CARTOGRAPHER,0);selectTab(1);asking=true;waiting=180;
        replace(view(CARTOGRAPHER,0));
        check(counterOnly&&!asking&&waiting==0&&tab==1&&count()>0);
    }
    public static void main(String[] args){
        new TradeTabs().test();
        System.out.println("Trade tabs: lost exchange, inn, market and routes; keeper item and counter preserved PASS");
    }
}
"""
QA.mkdir(exist_ok=True,parents=True)
with tempfile.TemporaryDirectory(dir=QA) as temp:
    folder=Path(temp)
    java=folder/'TradeTabs.java'
    java.write_text(probe,encoding='utf8')
    compile_to([src/'Wallet.java',src/'Goods.java',src/'MarketGoods.java',java],folder,[folder,gson])
    run([J17,'-Djava.awt.headless=true','-XX:ActiveProcessorCount=2','-Xmx128M',
         '-cp',os.pathsep.join(map(str,[folder,gson,ROOT/'src/resources'])),'realm.kingdoms.TradeTabs'])
