package realm.kingdoms;

/** The old central rectangle keeps its bit numbers. Outer pages are 2048 blocks square.
 * Only a first decoration is evidence that a construction column may be new. */
final class LandGrid {
    static final int LIMIT=16384;
    static final int TILES=128*128, CHUNKS=512*512, PAGES=16*16;
    // The legacy inner grid aliases the central pages. Each 64x64 parcel can
    // appear only once in a valid frontier ledger, including abandoned towns.
    static final int PARCELS=PAGES*1024;
    static final int FRONTIER=128, LAST_SITE=FRONTIER+PARCELS;
    private LandGrid(){}
    static boolean inside(int x,int z){
        return x>=-LIMIT&&x<LIMIT&&z>=-LIMIT&&z<LIMIT;
    }
    static int tile(int x,int z){
        if(!inside(x,z))return -1;
        if(x>=-4096&&x<4096&&z>=-4096&&z<4096)return ((x+4096)>>6)+(((z+4096)>>6)<<7);
        return TILES+(page(x,z)<<10)+(((z>>6)&31)<<5)+((x>>6)&31);
    }
    private static int page(int x,int z){return ((x>>11)+8)+(((z>>11)+8)<<4);}
    static boolean valid(int key){
        return key>=0&&key<TILES+PAGES*1024&&tile(x(key),z(key))==key;
    }
    static int x(int key){
        return key<TILES?(key%128)*64-4064:((((key-TILES)>>10)&15)-8)*2048+(key&31)*64+32;
    }
    static int z(int key){
        return key<TILES?(key/128)*64-4064:(((key-TILES)>>14)-8)*2048+((key>>5)&31)*64+32;
    }
    static int chunk(int cx,int cz){
        if(cx>=-256&&cx<256&&cz>=-256&&cz<256)return (cx+256)+512*(cz+256);
        if(cx< -1024||cx>=1024||cz< -1024||cz>=1024)return -1;
        return CHUNKS+(page(cx<<4,cz<<4)<<14)+((cz&127)<<7)+(cx&127);
    }
}
