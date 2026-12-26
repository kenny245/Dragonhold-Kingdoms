package realm.kingdoms;

import java.util.EnumSet;
import java.util.Set;
import com.google.gson.Gson;

/** Guards the single typed status registry: every reachable code renders in
 * both languages, parameters survive, and pre-1.3.9 SavedData text still maps. */
public final class StatusNoteChecks {
    private static void ok(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
    }
    private static boolean han(String text){
        return text!=null&&text.codePoints().anyMatch(c->Character.UnicodeScript.of(c)==Character.UnicodeScript.HAN);
    }
    private static boolean empty(String text){return text==null||text.isEmpty();}

    private static final Set<StatusNote.Code> WRIT_LEGACY=EnumSet.of(
        StatusNote.Code.WRIT_ARRIVES_NEXT_WATCH,StatusNote.Code.WRIT_DIRECT_RULE,StatusNote.Code.WRIT_READY_TO_OBEY,
        StatusNote.Code.WRIT_LOST_TRUST,StatusNote.Code.WRIT_UNREST_STAY,StatusNote.Code.WRIT_GRAIN_TIGHT_FARM,
        StatusNote.Code.REPLY_DEFY_LOCAL,StatusNote.Code.REPLY_NO_TRUST,StatusNote.Code.REPLY_LOW_MORALE_LOYALTY,
        StatusNote.Code.REPLY_HELP_NEIGHBOUR,StatusNote.Code.REPLY_SPARE_AFTER_RATIONS,StatusNote.Code.REPLY_GRANARY_EMPTY,
        StatusNote.Code.REPLY_FEAR_RATIONS,StatusNote.Code.REPLY_OBEY_RATIONS,StatusNote.Code.REPLY_DOUBT_PROMISE,
        StatusNote.Code.REPLY_PROTECT_PEOPLE,StatusNote.Code.REPLY_DEFER_STOCK,StatusNote.Code.REPLY_PARTIAL_STOCK);
    private static final Set<StatusNote.Code> FREEZE_LEGACY=EnumSet.of(
        StatusNote.Code.DELAY_SUSPENDED,StatusNote.Code.DELAY_PLAYER_BUILT,StatusNote.Code.DELAY_TERRAIN_CHANGED,
        StatusNote.Code.DELAY_EXISTING_BUILDING,StatusNote.Code.DELAY_CHEST_HEADROOM,StatusNote.Code.DELAY_HEIGHT_DIFF,
        StatusNote.Code.DELAY_SLOPE,StatusNote.Code.DELAY_WATER_WIDE,StatusNote.Code.DELAY_FOUNDATION_HIGH,
        StatusNote.Code.DELAY_DEEP_WATER,StatusNote.Code.DELAY_NO_GROUND,StatusNote.Code.DELAY_PRIVATE_PLOT,
        StatusNote.Code.DELAY_UNCERTAIN);

    public static void main(String[] args){
        int codes=0;
        for(var code:StatusNote.Code.values()){
            if(code==StatusNote.Code.NONE){
                ok(StatusNote.EMPTY.isEmpty()&&StatusNote.EMPTY.server().isEmpty()&&
                    StatusNote.EMPTY.render(false).isEmpty()&&StatusNote.EMPTY.render(true).isEmpty(),"empty note");
                continue;
            }
            codes++;
            String legacy=code==StatusNote.Code.LEGACY_TEXT?"legacy-text":"";
            var note=new StatusNote(code,30,40,19,7,legacy);
            String zh=note.render(false),en=note.render(true),server=note.server();
            ok(!empty(zh)&&!empty(en)&&!empty(server),"empty render "+code);
            if(code==StatusNote.Code.LEGACY_TEXT){
                ok("legacy-text".equals(zh)&&"legacy-text".equals(en)&&"legacy-text".equals(server),"legacy passthrough");
                continue;
            }
            ok(han(zh),"Chinese render lost CJK "+code+": "+zh);
            ok(!han(en),"English render leaked Chinese "+code+": "+en);
        }
        ok(codes==StatusNote.Code.values().length-1,"code count");
        var missing=StatusNote.of(StatusNote.Code.DEPOT_MISSING);
        ok(missing.server().equals(missing.render(false))&&missing.server().contains("备份")&&
            missing.render(true).contains("backup"),"missing registry save warning");

        // Parameterised prose must carry its runtime values rather than baked-in constants.
        var loyalty=StatusNote.of(StatusNote.Code.SUCCESSION_LOYALTY_LOW,30);
        ok(loyalty.render(false).contains("30")&&loyalty.render(true).contains("30"),"loyalty threshold parameter");
        var cooldown=StatusNote.of(StatusNote.Code.WRIT_DEFIANT_COOLDOWN,7);
        ok(cooldown.render(false).contains("7")&&cooldown.render(true).contains("7"),"defiance cooldown parameter");
        var aid=StatusNote.of(StatusNote.Code.PETITION_SEND_GOODS,2,20);
        ok(aid.render(false).contains("20")&&aid.render(false).contains("木"),"goods zh parameter");
        ok(aid.render(true).contains("20")&&aid.render(true).contains("wood"),"goods en parameter");
        var partial=StatusNote.of(StatusNote.Code.REPLY_PARTIAL_STOCK,100,80,20,30);
        for(String value:new String[]{"100","80","20","30"})
            ok(partial.render(false).contains(value)&&partial.render(true).contains(value),"partial stock "+value);
        var terms=StatusNote.of(StatusNote.Code.MANOR_TERMS_ENDOW,30,40,19);
        for(String value:new String[]{"30","40","19"})
            ok(terms.render(false).contains(value)&&terms.render(true).contains(value),"manor terms "+value);

        // All legacy persisted Chinese reasons must resolve to their typed code.
        for(var code:WRIT_LEGACY){
            var note=StatusNote.of(code,50,40,20,30);
            var parsed=StatusNote.fromLegacyWritReason(note.server());
            ok(parsed.code()==code,"legacy writ reason "+code+" -> "+parsed.code()+" ("+note.server()+")");
        }
        for(var code:FREEZE_LEGACY){
            var note=StatusNote.of(code);
            var parsed=StatusNote.fromLegacyFreezeReason(note.server());
            ok(parsed.code()==code,"legacy freeze reason "+code+" -> "+parsed.code()+" ("+note.server()+")");
        }
        ok(StatusNote.fromLegacyWritReason("未知旧文本").code()==StatusNote.Code.LEGACY_TEXT,"unknown legacy writ passthrough");
        ok(StatusNote.fromLegacyFreezeReason("未知旧文本").code()==StatusNote.Code.LEGACY_TEXT,"unknown legacy freeze passthrough");

        // SavedData written by 1.3.8 has only the Chinese reason string; new saves carry the code.
        var gson=new Gson();
        var oldWrit=gson.fromJson("{\"reason\":\"王室无信，难再听令\",\"result\":\"\"}",Writ.class);
        ok(oldWrit.reasonNote().code()==StatusNote.Code.WRIT_LOST_TRUST,"legacy writ JSON fallback");
        var oldFreeze=gson.fromJson("{\"reason\":\"玩家施工\"}",Expanse.Town.class);
        ok(oldFreeze.freezeNote().code()==StatusNote.Code.DELAY_PLAYER_BUILT,"legacy town JSON fallback");
        var newWrit=gson.fromJson("{\"reason\":\"ignored\",\"reasonCode\":\"REPLY_PARTIAL_STOCK\",\"reasonA\":100,\"reasonB\":80,\"reasonC\":20,\"reasonD\":30}",Writ.class);
        ok(newWrit.reasonNote().code()==StatusNote.Code.REPLY_PARTIAL_STOCK&&newWrit.reasonNote().c()==20,"typed writ JSON");

        // Enum-backed screens and server labels must all have both languages.
        for(var rank:StatusNote.Rank.values()){
            ok(!empty(StatusNote.rankServer(rank))&&han(StatusNote.rankServer(rank)),"rank server "+rank);
            ok(!empty(StatusNote.rank(rank,false))&&!empty(StatusNote.rank(rank,true))&&!han(StatusNote.rank(rank,true)),"rank "+rank);
        }
        for(var answer:Peerage.Answer.values()){
            ok(!empty(StatusNote.answer(answer,false))&&!empty(StatusNote.answer(answer,true))&&
                !han(StatusNote.answer(answer,true)),"answer "+answer);
        }
        for(var development:Development.values()){
            ok(!empty(StatusNote.development(development,false))&&!empty(StatusNote.development(development,true))&&
                !han(StatusNote.development(development,true)),"development "+development);
        }
        for(var petition:Petition.values()){
            ok(!empty(StatusNote.petition(petition,false))&&!empty(StatusNote.petition(petition,true))&&
                !han(StatusNote.petition(petition,true)),"petition "+petition);
        }
        for(var rule:Justice.Rule.values()){
            ok(!empty(StatusNote.rule(rule,false))&&!empty(StatusNote.rule(rule,true))&&
                !han(StatusNote.rule(rule,true)),"rule "+rule);
        }
        for(var kind:StatusNote.RowNote.values()){
            String text=kind==StatusNote.RowNote.TEXT?"dynamic":"";
            ok(!empty(StatusNote.recent(kind,text,false))&&!empty(StatusNote.recent(kind,text,true))&&
                !han(StatusNote.recent(kind,text,true)),"recent "+kind);
            ok(!empty(StatusNote.thanks(kind,text,false))&&!empty(StatusNote.thanks(kind,text,true))&&
                !han(StatusNote.thanks(kind,text,true)),"thanks "+kind);
        }
        System.out.println("StatusNote PASS "+codes+" codes, legacy writ/freeze fallbacks, 7 enum families");
    }
}
