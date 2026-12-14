package realm.kingdoms;

/** The public decision about signing a new charter. Other morale effects
 * (construction, emigration, guard discipline) have independent thresholds. */
public enum Mandate {
    ELIGIBLE, LOW_MORALE, REVOLT;
    public static final int MINIMUM=30;
    public static Mandate assess(int loyalty,boolean rebel){
        return rebel?REVOLT:loyalty<MINIMUM?LOW_MORALE:ELIGIBLE;
    }
    public String reason(){
        return switch(this){
            case ELIGIBLE->"可签令";
            case LOW_MORALE->"民心低于 "+MINIMUM+"，暂不可签令";
            case REVOLT->"叛乱尚未平息，暂不可签令";
        };
    }
}
