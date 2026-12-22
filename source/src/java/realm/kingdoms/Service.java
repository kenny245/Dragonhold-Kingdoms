package realm.kingdoms;

import java.util.UUID;
import static realm.kingdoms.Expanse.*;

/** One guard detached from a real town post. The roster follows the person
 * through service and retains their identity until they return to their post. */
public final class Service {
    public int post,role,until;
    public boolean away=true,lost;
    UUID person;
    float health;
    private Service(){}
    Service(int post,int role,int until,UUID person,float health){
        this.post=post;this.role=role;this.until=until;this.person=person;this.health=health;
    }
    public StatusNote statusNote(int turn){
        if(lost)return StatusNote.of(StatusNote.Code.SERVICE_LOST);
        if(!away)return StatusNote.of(StatusNote.Code.SERVICE_RETURNING);
        if(turn<until)return StatusNote.of(StatusNote.Code.SERVICE_SERVING_TURNS,post+1,until-turn);
        return StatusNote.of(StatusNote.Code.SERVICE_SERVING_SIEGE,post+1);
    }
    public String status(int turn){
        return statusNote(turn).server();
    }
    void step(Expanse m,Town t){
        if(!away||m.turn<until||m.contest(t.id)!=null)return;
        if(lost)t.service=null;
        else{away=false;m.note(t.occupier,-1,0,t,t.name+"应召者役毕归队");}
    }
    boolean valid(Expanse m,Town t){
        return !t.fallen()&&post>=0&&post<5&&role>=0&&role<=2&&until>0&&until<=m.turn+8&&person!=null&&
            Float.isFinite(health)&&health>0&&health<=32&&(!lost||away);
    }
}
