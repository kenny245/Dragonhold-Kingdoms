package realm.kingdoms;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;

/** The vanilla goals target AbstractVillager by class. Keep the same hunters,
 * player priority and protection for children without changing village AI. */
final class CitizenTarget extends NearestAttackableTargetGoal<Human> {
    private CitizenTarget(Mob hunter,boolean sight,boolean spareChildren){
        super(hunter,Human.class,sight,spareChildren?person->!person.isBaby():null);
    }
    static void attach(Mob mob){
        var type=mob.getType();
        boolean zombie=type==EntityType.ZOMBIE||type==EntityType.HUSK||
            type==EntityType.DROWNED||type==EntityType.ZOMBIE_VILLAGER;
        boolean caster=type==EntityType.EVOKER||type==EntityType.ILLUSIONER;
        boolean ravager=type==EntityType.RAVAGER;
        if(!zombie&&!caster&&!ravager&&type!=EntityType.PILLAGER&&type!=EntityType.VINDICATOR)return;
        for(var entry:mob.targetSelector.getAvailableGoals())if(entry.getGoal() instanceof CitizenTarget)return;
        var goal=new CitizenTarget(mob,ravager||type==EntityType.VINDICATOR,!zombie);
        if(caster)goal.setUnseenMemoryTicks(300);
        mob.targetSelector.addGoal(ravager?4:3,goal);
    }
}
