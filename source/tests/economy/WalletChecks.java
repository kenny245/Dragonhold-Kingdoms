package realm.kingdoms;

import java.util.*;
import static realm.kingdoms.Wallet.*;

final class WalletChecks {
    static long checks,success,cases;
    static void check(boolean b){checks++;if(!b)throw new AssertionError("wallet check "+checks);}
    static long reference(int[] slots){
        long sum=0;
        for(int n:slots)if(n>0)sum+=n<=64?n:n<=128?(n-64)*100L:(n-128)*10_000L;
        return sum;
    }
    // Allocate slots by denomination. With a fixed amount of gold and
    // fixed slots for coppers the remaining silver must lie in an interval.
    static boolean fits(long after,int free){
        if(after<0||free<0||after>free*640_000L)return false;
        for(long gold=after/10_000;gold>=0;gold--){
            int rest=free-(int)((gold+63)/64);
            long low=after-gold*10_000;
            if(low>rest*6400L&&low>(long)free*6400)return false;
            for(int c=0;c<=rest;c++){
                long least=Math.max(0,(low-c*64L+99)/100);
                long most=Math.min(low/100,(rest-c)*64L);
                if(least<=most)return true;
            }
        }
        return false;
    }
    static int[] verify(int[] slots,long debit,int reserve){
        int[] snapshot=slots.clone();
        long before=reference(slots);
        check(total(slots)==before);
        int free=-reserve;
        for(int n:slots)if(n!=-1)free++;
        int[] out=settle(slots,debit,reserve);
        check(Arrays.equals(snapshot,slots));
        boolean feasible=debit>=-23_040_000&&debit<=23_040_000&&reserve>=0&&fits(before-debit,free);
        cases++;
        if(before>=debit&&debit>=-23_040_000&&reserve>=0){
            int need=missing(slots,(int)debit,reserve);
            check(fits(before-debit,free+need));
            if(need>0)check(!fits(before-debit,free+need-1));
        }
        if((out!=null)!=feasible)throw new AssertionError(Arrays.toString(slots)+" debit "+debit+" reserve "+reserve+" feasible "+feasible);
        if(out!=null){
            success++;
            check(out.length==slots.length&&reference(out)==before-debit);
            int empty=0;
            for(int i=0;i<out.length;i++){
                check(out[i]>=-1&&out[i]<=192&&(out[i]==-1)==(slots[i]==-1));
                if(out[i]==0)empty++;
            }
            check(empty>=reserve);
        }
        return out;
    }
    static void edge(){
        check(Arrays.equals(verify(new int[]{65,0},80,1),new int[]{20,0}));
        check(Arrays.equals(verify(new int[]{129,0,0,0},80,1),new int[]{20,128,99,0}));
        check(Arrays.equals(exchange(new int[]{64,35,1},0,1,1),new int[]{65,0,0}));
        check(Arrays.equals(exchange(new int[]{65,0},1,0,1),new int[]{64,36}));
        check(exchange(new int[]{65},1,0,1)==null);
        check(exchange(new int[]{129,0},2,1,2)==null);
        check(exchange(new int[]{1},0,1,0)==null);
        check(exchange(new int[]{1},0,2,Integer.MAX_VALUE)==null);
        check(Arrays.equals(verify(new int[]{-1,64},64,1),new int[]{-1,0}));
        check(verify(new int[]{-1,65},80,1)==null);
        check(verify(new int[]{65,1,1,1},80,2)!=null);
        check(Arrays.equals(verify(new int[]{63,1,65},1,1),new int[]{63,0,65}));
        check(verify(new int[]{0},Long.MIN_VALUE,0)==null);
        check(verify(new int[]{192},Long.MAX_VALUE,0)==null);
        check(verify(new int[]{192},0,-1)==null);
        int[] full=new int[36];Arrays.fill(full,192);
        check(total(full)==23_040_000L&&verify(full,-1,0)==null);
        for(int[] invalid:new int[][]{new int[37],{-2},{193}})
            try{total(invalid);throw new AssertionError("Invalid stack");}catch(IllegalArgumentException ok){}
    }
    public static void main(String[] args){
        edge();
        for(int c=0;c<=64;c++)for(int s=0;s<=5;s++)for(int empty=0;empty<=3;empty++){
            int[] in=new int[2+empty];in[0]=c;in[1]=s==0?0:s+64;
            for(int reserve=0;reserve<=2;reserve++)for(int pay=-108;pay<=208;pay++)verify(in,pay,reserve);
        }
        var random=new Random(0x45634f01);
        for(int i=0;i<2400;i++){
            int[] in=new int[36];
            for(int j=0;j<36;j++)in[j]=switch(random.nextInt(6)){
                case 0,1->-1;case 2->0;default->1+random.nextInt(192);
            };
            for(int op=0;op<40;op++){
                int amount=random.nextInt(-15_000,18_001);
                int[] out=verify(in,amount,random.nextInt(13));
                if(out!=null)in=out;
                int from=random.nextInt(3),to=from==1?(random.nextBoolean()?0:2):1,n=random.nextInt(1,6);
                int[] converted=exchange(in,from,to,n);
                int[] count=new int[3];
                for(int v:in)if(v>0)count[metal(v)]+=count(v);
                count[from]-=n*(from<to?100:1);count[to]+=n*(from<to?1:100);
                check((converted!=null)==(count[from]>=0&&Arrays.stream(count).map(x->(x+63)/64).sum()<=Arrays.stream(in).filter(x->x!=-1).count()));
                if(converted!=null){
                    check(reference(converted)==reference(in));
                    for(int v:converted)if(v>0)count[metal(v)]-=count(v);
                    check(Arrays.equals(count,new int[3]));
                    in=converted;
                }
            }
        }
        System.out.printf("ECO-01 %,d cases; %,d valid; %,d assertions%n",cases,success,checks);
    }
}
