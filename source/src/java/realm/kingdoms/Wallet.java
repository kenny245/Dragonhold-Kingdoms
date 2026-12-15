package realm.kingdoms;

import java.util.*;

/**
 * A transaction uses only the 36 normal slots. Cells are LOCKED (goods,
 * custom data, etc.), EMPTY, or a denomination and stack size. No input
 * is edited, including when a plan fails. All values are copper units.
 */
final class Wallet {
    static final int SIZE=36,STACK=64,LOCKED=-1,EMPTY=0;
    static final int COPPER=0,SILVER=1,GOLD=2;
    private static final int[] VALUE={1,100,10_000};
    private Wallet(){}

    static int cell(int metal,int count){
        if(metal<COPPER||metal>GOLD||count<1||count>STACK)throw new IllegalArgumentException("Non-standard coin stack");
        return metal*STACK+count;
    }
    static int metal(int cell){return (cell-1)/STACK;}
    static int count(int cell){return (cell-1)%STACK+1;}
    static int value(int metal){return VALUE[metal];}
    static long total(int[] slots){return new Balance(slots).total();}
    private static final class Balance {
        int space;
        final int[] coins=new int[3];
        Balance(int[] slots){
            if(slots.length>SIZE)throw new IllegalArgumentException("Invalid wallet");
            for(int v:slots){
                if(v<LOCKED||v>STACK*3)throw new IllegalArgumentException("Invalid coin");
                if(v!=LOCKED)space++;
                if(v>0)coins[metal(v)]+=count(v);
            }
        }
        long total(){
            long total=0;
            for(int i=COPPER;i<=GOLD;i++)total=Math.addExact(total,Math.multiplyExact(coins[i],(long)VALUE[i]));
            return total;
        }
    }
    private static int stacks(int n){return (n+STACK-1)/STACK;}

    /** Carrying 100 coins eliminates at least one 64-stack below and
     * consumes at most one stack above. The canonical split therefore
     * gives the minimum space even when the chosen payment differs. */
    static int missing(int[] slots,int debit,int reserve){
        var have=new Balance(slots);
        int after=Math.toIntExact(have.total()-debit);
        if(after<0||reserve<0)return 0;
        return Math.max(0,reserve+stacks(after%100)+stacks(after/100%100)+stacks(after/10_000)-have.space);
    }

    /** Positive debit buys goods, negative debit sells them. Reserve the
     * empty stacks needed AFTER merging incoming goods. Enumerate residues
     * in base 100, including non-canonical splits (a hundred coins will not
     * fit in one stack). No more than 24 x 24 pairs for a vanilla inventory.
     */
    static int[] settle(int[] slots,long debit,int reserve){
        var have=new Balance(slots);
        int free=have.space-reserve;
        if(reserve<0||free<0)return null;
        long before=have.total();
        if(debit>before||debit<before-(long)free*STACK*VALUE[GOLD])return null;
        int after=Math.toIntExact(Math.subtractExact(before,debit));
        int[] target=null;
        long best=Long.MAX_VALUE;
        for(int c=after%100;c<=Math.min(after,free*STACK);c+=100){
            int high=(after-c)/100;
            for(int s=high%100;s<=Math.min(high,(free-stacks(c))*STACK);s+=100){
                int g=(high-s)/100;
                if(stacks(c)+stacks(s)+stacks(g)>free)continue;
                // Prefer exact change, then the least overpayment. Equal
                // copper movement favours fewer coins changing hands.
                int dc=have.coins[COPPER]-c,ds=have.coins[SILVER]-s,dg=have.coins[GOLD]-g;
                long movement=Math.abs(dc)+Math.abs(ds)*100L+Math.abs(dg)*10_000L;
                long rank=movement*(SIZE*STACK*2L+1)+Math.abs(dc)+Math.abs(ds)+Math.abs(dg);
                if(rank<best){best=rank;target=new int[]{c,s,g};}
            }
        }
        return target==null?null:arrange(slots,have,target,reserve);
    }

    /** Exchange never silently repacks the requested change back into
     * larger coins. Only adjacent pairs make physical sense in 36 slots. */
    static int[] exchange(int[] slots,int from,int to,int lots){
        if(from<COPPER||from>GOLD||to<COPPER||to>GOLD||Math.abs(from-to)!=1||lots<1||lots>STACK)return null;
        var have=new Balance(slots);
        int[] target=converted(have,from,to,lots);
        if(target[from]<0||Arrays.stream(target).map(Wallet::stacks).sum()>have.space)return null;
        return arrange(slots,have,target,0);
    }
    private static int[] converted(Balance have,int from,int to,int lots){
        int[] target=have.coins.clone();
        target[from]-=Math.multiplyExact(lots,from<to?100:1);
        target[to]+=Math.multiplyExact(lots,from<to?1:100);
        return target;
    }
    static int exchangeSpace(int[] slots,int from,int to,int lots){
        var have=new Balance(slots);
        return Math.max(0,Arrays.stream(converted(have,from,to,lots)).map(Wallet::stacks).sum()-have.space);
    }

    private static int[] arrange(int[] slots,Balance have,int[] target,int reserve){
        int[] out=slots.clone();
        // Keep intact stacks in place. Prefer a single exact stack for
        // payment. If fragmented coins block a purchase, compact only
        // the coin slots needed to fit the new goods and change.
        for(int m=COPPER;m<=GOLD;m++){
            int take=have.coins[m]-target[m];
            while(take>0){
                int slot=-1;
                for(int j=0;j<out.length;j++)if(out[j]>0&&metal(out[j])==m){
                    if(count(out[j])==take){slot=j;break;}
                    if(slot==-1||count(out[j])>count(out[slot]))slot=j;
                }
                int n=count(out[slot]),used=Math.min(n,take);
                out[slot]=used==n?EMPTY:cell(m,n-used);
                take-=used;
            }
        }
        int[] add=new int[3];
        for(int m=COPPER;m<=GOLD;m++){
            add[m]=Math.max(0,target[m]-have.coins[m]);
            for(int j=0;j<out.length&&add[m]>0;j++)if(out[j]>0&&metal(out[j])==m){
                int put=Math.min(add[m],STACK-count(out[j]));
                out[j]=cell(m,count(out[j])+put);
                add[m]-=put;
            }
        }
        int need=reserve+stacks(add[0])+stacks(add[1])+stacks(add[2]);
        for(int v:out)if(v==EMPTY)need--;
        while(need>0){
            int smallest=-1;
            for(int i=0;i<out.length;i++)if(out[i]>0&&count(out[i])<STACK){
                int room=0;
                for(int j=0;j<out.length;j++)if(j!=i&&out[j]>0&&metal(out[j])==metal(out[i]))room+=STACK-count(out[j]);
                if(room>=count(out[i])&&(smallest==-1||count(out[i])<count(out[smallest])))smallest=i;
            }
            if(smallest==-1)throw new IllegalStateException("Inconsistent coin capacity");
            int m=metal(out[smallest]),n=count(out[smallest]);
            out[smallest]=EMPTY;
            for(int j=0;j<out.length&&n>0;j++)if(out[j]>0&&metal(out[j])==m){
                int put=Math.min(n,STACK-count(out[j]));
                out[j]=cell(m,count(out[j])+put);
                n-=put;
            }
            need--;
        }
        for(int m=COPPER;m<=GOLD;m++)for(int j=0;j<out.length&&add[m]>0;j++)if(out[j]==EMPTY){
            int put=Math.min(add[m],STACK);out[j]=cell(m,put);add[m]-=put;
        }
        return out;
    }
}
