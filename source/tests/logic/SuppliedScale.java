package realm.kingdoms;

/** Candidate entrypoint. Keep historical JARs on their own production rules. */
public final class SuppliedScale {
    public static void main(String[] args)throws Exception{
        ScaleChecks.source=(world,land)->{
            var source=new Provisioning(world,land);
            return ()->source.deliver(world);
        };
        ScaleChecks.main(args);
    }
}
