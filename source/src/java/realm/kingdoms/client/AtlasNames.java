package realm.kingdoms.client;

import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import realm.kingdoms.Gazette;
import realm.kingdoms.Site;
import realm.kingdoms.StreetGuide.Stop;

/** One set of public translations for atlas, heraldry, court and bearings. */
public final class AtlasNames {
    private static final String PREFIX="dragonkingdoms.atlas.";
    private AtlasNames(){}
    static String tr(String key,Object... args){return I18n.get(PREFIX+key,args);}
    private static String optional(String key,String fallback){
        return I18n.exists(PREFIX+key)?tr(key):tr(fallback);
    }
    static int banner(int house){
        var m=realm.kingdoms.Chronicle.current;
        return m==null?house:m.original(house);
    }
    static String nation(int h){return realm(banner(h));}
    static String seat(int h){return capital(banner(h));}
    static String arms(int h){return badge(banner(h));}
    public static String realm(int house){return tr("realm."+house);}
    public static String badge(int house){return tr("badge."+house);}
    public static String place(Site site){return tr("place."+site.key());}
    public static String capital(int house){return tr("place."+(3*house));}
    static String kind(Site s){
        return tr(s.house()==0?"seat":s.house()>7?"independent":"kind."+s.type());
    }
    static String terrain(Site site){
        if(site.house()==0)return tr("reserved");
        if(site.type()!=0||site.house()>7||!site.districts())return tr("elevation",site.waypoint().getY());
        String family=switch(site.house()){
            case 7->"ridge";
            case 5->"port";
            default->"land";
        };
        return tr(family+"."+site.variant());
    }
    static String gate(Site site,BlockPos feet){
        int x=feet.getX()-site.x(),z=feet.getZ()-site.z();
        if(x==0&&z==0)return tr("gate."+site.turn());
        return tr("gate."+(Math.abs(x)>Math.abs(z)?(x<0?1:3):(z>0?0:2)));
    }
    static String stop(Site s,Stop at){
        if(at.original()){
            var p=at.block();
            double yaw=Math.atan2(s.x()-p.getX(),p.getZ()-s.z());
            int side=Math.floorMod((int)Math.round(yaw*4/Math.PI),8);
            return tr("counter",district(at),tr("direction."+side));
        }
        return switch(at.kind()){
            case "gate"->I18n.exists(PREFIX+"gate."+at.id())?tr("gate."+at.id()):gate(s,at.feet());
            case "dock"->optional("dock."+at.profile(),"dock");
            case "extension"->tr("yard."+at.profile());
            case "shop"->optional("service."+at.profile(),"shop");
            case "landmark"->optional("landmark."+at.profile(),"landmark");
            case "delivery"->optional("delivery."+at.profile(),"delivery");
            default->tr(at.kind());
        };
    }
    static String district(Stop point){
        if(point.original())return I18n.exists(point.district())?I18n.get(point.district()):tr("workstation");
        return optional("district."+point.district(),point.kind());
    }
    static String restriction(Gazette map){
        String key=map.restrictionKey();
        return key.isEmpty()||map.restriction().isEmpty()?map.restriction():tr("opening."+key);
    }
}
