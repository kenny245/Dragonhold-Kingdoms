package realm.kingdoms.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.*;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import realm.kingdoms.Uniform;
import realm.kingdoms.Scriptorium;
import java.util.*;
import static realm.kingdoms.client.Visage.Job.*;

/** A single skeleton for all professions. All optional geometry shares the base skin draw. */
final class Citizen<T extends Mob> extends HumanoidModel<T> {
    private final ModelPart brim,cap,fringe,braid,beard,glasses,monocle,sheaf,quill,goggles,wreath,veil,chain,plume;
    private final ModelPart pouch,apron,ruff,pack,cape,quiver,chart,book,tools,flask,pauldronL,pauldronR,rope,medal;
    private final ModelPart eyelids,patchLid;
    private final ModelPart[] levels;
    private static CubeListBuilder uv(int u,int v){return CubeListBuilder.create().texOffs(u,v);}
    private static CubeListBuilder color(CubeListBuilder b,int a){return b.texOffs((a%8)*16,48+a/8*8);}
    private static CubeListBuilder color(int a){return color(CubeListBuilder.create(),a);}
    private static CubeDeformation stretch(float a,float b,float c){return new CubeDeformation(a,b,c);}
    private static PartDefinition child(PartDefinition p,String key,CubeListBuilder b){return p.addOrReplaceChild(key,b,PartPose.ZERO);}
    private static CubeListBuilder prop(CubeListBuilder b,int c,float x,float y,float z,float w,float h,float d){
        return color(b,c).addBox(x,y,z,w,h,d);
    }
    private static CubeListBuilder prop(int c,float x,float y,float z,float w,float h,float d){
        return prop(CubeListBuilder.create(),c,x,y,z,w,h,d);
    }
    static LayerDefinition mesh(){
        var m=new MeshDefinition();var root=m.getRoot();
        var head=child(root,"head",uv(0,0).addBox(-4,-8,-4,8,8,8));
        child(root,"hat",uv(32,0).addBox(-4,-8,-4,8,8,8,new CubeDeformation(.17f)));
        child(head,"brim",uv(64,0).addBox(-6,-5.9f,-6,12,1,12,stretch(.27f,-.24f,.27f)));
        child(head,"cap",uv(0,32).addBox(-4.5f,-9,-4.5f,9,4,9));
        child(head,"fringe",prop(0,-3.75f,-2,2.5f,7.5f,3,2));
        var tail=prop(0,-1.5f,-.5f,-.5f,3,4,2);
        prop(tail,25,-1.2f,3.25f,-.3f,2.4f,2.3f,1.8f);
        prop(tail,0,-1,5,-.3f,2,2.5f,1.6f);
        prop(tail,2,-1.17f,4.5f,-.45f,2.34f,.88f,2.1f);
        head.addOrReplaceChild("braid",tail,PartPose.offsetAndRotation(0,-.7f,4,.19f,0,0));
        var beard=prop(0,-2.6f,-1,-4.32f,5.2f,2.6f,2.2f);
        prop(beard,25,-2,1.3f,-4.12f,4,1,1.7f);prop(beard,0,-1.33f,2,-3.95f,2.66f,1,1.6f);
        child(head,"beard",beard);
        // The lenses sit inside the frames so that the eyes remain visible.
        for(int side=0;side<2;side++){
            float ex=side==0?-2:2;
            var eye=prop(1,ex-1.19f,-4.51f,-4.065f,2.39f,2.03f,.10f);
            prop(eye,8,ex-1,-3.27f,-4.116f,2,.29f,.10f);
            child(head,side==0?"lids":"rightlid",eye);
        }
        var spectacles=prop(8,-.9f,-3.75f,-4.38f,1.8f,.27f,.27f);
        for(int i=0;i<2;i++){
            float x=i==0?-3.52f:.72f;
            prop(spectacles,2,x,-4.54f,-4.38f,2.8f,.3f,.29f);
            prop(spectacles,8,x,-2.38f,-4.38f,2.8f,.3f,.29f);
            for(int j=0;j<2;j++)prop(spectacles,8,x+2.55f*j,-4.44f,-4.34f,.25f,2.1f,.22f);
            if(i==0){
                var glass=CubeListBuilder.create();
                prop(glass,2,x,-4.53f,-4.34f,2.8f,.3f,.27f);
                prop(glass,2,x,-2.4f,-4.34f,2.8f,.33f,.27f);
                for(int j=0;j<2;j++)prop(glass,2,x+2.55f*j,-4.45f,-4.31f,.27f,2.1f,.2f);
                prop(glass,28,x,-2.3f,-4.25f,.17f,2.7f,.2f);
                child(head,"monocle",glass);
            }
        }
        child(head,"glasses",spectacles);
        var goggles=prop(8,-3.9f,-7.95f,-4.82f,7.8f,1.8f,.42f);
        for(float x:new float[]{-3.36f,.72f}){
            prop(goggles,28,x,-8.18f,-5,2.7f,2.37f,.66f);
            prop(goggles,14,x+.32f,-7.85f,-5.19f,2,1.63f,.47f);
            prop(goggles,13,x+.55f,-7.8f,-5.22f,.8f,.54f,.43f);
        }
        child(head,"goggles",goggles);
        var straw=prop(29,.2f,-2,0,.37f,4,.31f);
        prop(straw,2,-.1f,-2,0,.88f,2,.61f);
        head.addOrReplaceChild("sheaf",straw,PartPose.offsetAndRotation(-3.37f,-7.3f,-4.92f,0,0,-.4f));
        var feather=prop(8,-.23f,-2.6f,0,.55f,4,.56f);
        prop(feather,26,-.7f,-4.3f,0,1.46f,2.8f,.6f);prop(feather,12,-.5f,-4.8f,.02f,1,.93f,.5f);
        head.addOrReplaceChild("quill",feather,PartPose.offsetAndRotation(3.8f,-6,-4.15f,-.3f,.1f,.33f));
        var crown=prop(2,-4.58f,-6.25f,-4.6f,9.16f,.9f,.32f);
        for(float x:new float[]{-3.4f,-.55f,2.3f})prop(crown,2,x,-7.27f,-4.57f,1.08f,1.3f,.5f);
        child(head,"crown",crown);
        var hood=prop(27,-4.42f,-6,-4.21f,.88f,6.65f,7.05f);
        prop(hood,27,3.54f,-6,-4.21f,.88f,6.65f,7.05f);
        prop(hood,27,-4.35f,-5.8f,2.7f,8.7f,7.3f,1.7f);
        child(head,"veil",hood);
        var chainmail=prop(9,-4.39f,-5,-4.4f,.94f,4.8f,5.9f);
        prop(chainmail,9,3.45f,-5,-4.4f,.94f,4.8f,5.9f);
        prop(chainmail,23,-4.34f,-4.95f,-4.42f,8.68f,.43f,.36f);
        prop(chainmail,9,-.42f,-5.05f,-4.6f,.84f,2.28f,.38f);
        child(head,"chain",chainmail);
        var plume=prop(2,-.65f,-10.4f,-1,1.3f,1.68f,2.4f);
        prop(plume,3,-.96f,-12.3f,-.83f,1.95f,2.65f,4.5f);
        prop(plume,3,-.85f,-11.78f,3.66f,1.72f,2.3f,2.12f);
        prop(plume,4,-.65f,-10.7f,5.25f,1.3f,2.15f,1.57f);
        child(head,"plume",plume);
        var body=child(root,"body",uv(0,16).addBox(-4,0,-2,8,12,4));
        child(body,"apron",uv(88,16).addBox(-4,2.75f,-2.83f,8,8,1,stretch(-.05f,.4f,-.14f)));
        child(body,"ruff",uv(36,32).addBox(-4.5f,-.48f,-2.5f,9,3,5));
        child(body,"pouch",uv(108,16).addBox(1.26f,7.75f,-3.28f,4,5,2,stretch(-.38f,-.55f,-.2f)));
        child(body,"pack",uv(104,32).addBox(-2.5f,3,1.87f,5,7,3));
        body.addOrReplaceChild("cape",uv(64,32).addBox(-4.5f,0,0,9,14,1,stretch(0,0,-.2f)),PartPose.offset(0,.22f,2.15f));
        var arrows=prop(6,-1.28f,0,-1.26f,2.56f,6.75f,2.55f);
        prop(arrows,28,-1.4f,.18f,-1.37f,2.8f,.68f,2.75f);
        for(int j=-1;j<=1;j++){
            float h=-3.1f-j*.48f;
            prop(arrows,11,j*.8f-.18f,h,-.2f,.36f,3.64f,.45f);
            prop(arrows,26,j*.82f-.27f,h,-.32f,.6f,1.45f,.68f);
        }
        body.addOrReplaceChild("quiver",arrows,PartPose.offsetAndRotation(3,.95f,3.42f,0,0,.38f));
        var scroll=prop(10,-.8f,-1.8f,-1,1.6f,7.72f,2);
        for(float y:new float[]{-1.47f,4.75f})prop(scroll,12,-1,y,-1.12f,2,.77f,2.24f);
        body.addOrReplaceChild("chart",scroll,PartPose.offsetAndRotation(2,4,4,0,0,.78f));
        var book=prop(10,0,.25f,0,3.4f,4.4f,.9f);
        prop(book,12,-.2f,0,-.3f,3.9f,4.74f,.44f);
        prop(book,8,-.39f,-.08f,-.39f,.6f,4.85f,1.37f);prop(book,2,.4f,1.35f,-.45f,2.47f,.4f,.32f);
        body.addOrReplaceChild("book",book,PartPose.offsetAndRotation(-4.6f,7.28f,-3.15f,-.04f,0,-.17f));
        var tools=prop(11,.15f,-1.f,-.12f,.58f,5.63f,.7f);
        prop(tools,9,-1,-1.5f,-.25f,3,1.7f,1.11f);prop(tools,8,.1f,2.85f,-.2f,.72f,.94f,.88f);
        body.addOrReplaceChild("tools",tools,PartPose.offsetAndRotation(-3.22f,8.58f,-3.14f,-.09f,0,-.21f));
        var bottle=prop(2,-3.58f,7.41f,-3.22f,1,1.5f,1);
        prop(bottle,14,-4.13f,8.4f,-3.43f,2.14f,2.48f,1.37f);
        prop(bottle,13,-4,8.58f,-3.5f,.4f,.86f,.41f);
        child(body,"flask",bottle);
        var cord=prop(10,-4.5f,7,-2.8f,3.5f,.86f,1);
        for(float x:new float[]{-4.45f,-2})prop(cord,10,x,7.43f,-2.86f,.85f,4.3f,.9f);
        prop(cord,17,-4.24f,11,-2.86f,2.68f,.82f,.84f);
        child(body,"rope",cord);
        var medal=child(body,"medal",prop(8,-3.51f,2.42f,-2.88f,1.86f,1.97f,.61f));
        int[] grades={11,18,2,19,20};
        for(int i=0;i<5;i++)child(medal,"level"+i,prop(grades[i],-3.24f,2.69f,-3.06f,1.32f,1.4f,.37f));
        for(int i=0;i<2;i++){
            boolean left=i==1;
            String part=left?"left":"right";
            var arm=root.addOrReplaceChild(part+"_arm",uv(24+16*i,16).addBox(left?-1:-3,-2,-2,4,12,4,stretch(-.19f,0,-.18f)),PartPose.offset(left?5:-5,2,0));
            child(arm,"mail",uv(84,32).addBox(left?-1:-3,-2.36f,-2.5f,4,4,5,stretch(.21f,0,-.09f)));
            root.addOrReplaceChild(part+"_leg",uv(56+16*i,16).addBox(-2,0,-2,4,12,4,stretch(-.09f,0,-.07f)),PartPose.offset(left?2:-2,12,0));
        }
        return LayerDefinition.create(m,128,80);
    }
    Citizen(ModelPart root){
        super(root);
        eyelids=head.getChild("lids");patchLid=head.getChild("rightlid");
        cap=head.getChild("cap");brim=head.getChild("brim");braid=head.getChild("braid");fringe=head.getChild("fringe");
        beard=head.getChild("beard");glasses=head.getChild("glasses");monocle=head.getChild("monocle");
        sheaf=head.getChild("sheaf");quill=head.getChild("quill");goggles=head.getChild("goggles");
        wreath=head.getChild("crown");veil=head.getChild("veil");chain=head.getChild("chain");plume=head.getChild("plume");
        pouch=body.getChild("pouch");apron=body.getChild("apron");ruff=body.getChild("ruff");
        pack=body.getChild("pack");cape=body.getChild("cape");quiver=body.getChild("quiver");
        chart=body.getChild("chart");book=body.getChild("book");tools=body.getChild("tools");
        flask=body.getChild("flask");rope=body.getChild("rope");medal=body.getChild("medal");
        pauldronL=leftArm.getChild("mail");pauldronR=rightArm.getChild("mail");
        levels=new ModelPart[5];
        for(int i=0;i<levels.length;i++)levels[i]=medal.getChild("level"+i);
    }
    @Override public void setupAnim(T e,float walk,float speed,float t,float yaw,float pitch){
        var j=Visage.job(e);
        int face=Visage.face(e);
        int rank=e instanceof Uniform u?u.duty():-1;
        boolean guard=rank>=0, asleep=e.isSleeping(), adult=!e.isBaby()&&!asleep;
        var camera=Minecraft.getInstance().getCameraEntity();
        boolean close=camera==null||e.distanceToSqr(camera)<28*28;
        var detailed=close&&adult;
        leftArmPose=e.getOffhandItem().isEmpty()?ArmPose.EMPTY:ArmPose.ITEM;
        rightArmPose=e.getMainHandItem().isEmpty()?ArmPose.EMPTY:e.getMainHandItem().is(Items.BOW)&&e.isUsingItem()?ArmPose.BOW_AND_ARROW:ArmPose.ITEM;
        crouching=e.isCrouching();
        super.setupAnim(e,walk,speed,t,yaw,pitch);
        boolean hair=face%2==1;
        cap.visible=adult&&(guard||switch(j){
            case SCRIBE,FARMER,FISHERMAN,FLETCHER,LIBRARIAN,CLERIC,ARMORER,TOOLSMITH,WAYFARER,BUTCHER,MASON,CARTOGRAPHER -> true;
            default -> false;
        });
        cap.y=guard||j==ARMORER?0:j==BUTCHER||j==FISHERMAN?.23f:-.32f;
        brim.visible=adult&&(j==FARMER||j==FISHERMAN||j==FLETCHER);
        brim.zRot=j==FLETCHER?-.08f:0;
        fringe.visible=hair&&close&&!guard;
        braid.visible=detailed&&hair&&!guard&&j!=WAYFARER&&j!=CLERIC;
        braid.xRot=.16f+Mth.cos(walk*.67f)*speed*.18f;
        eyelids.visible=asleep||close&&((int)t+face*31+e.getId()*11)%(91+face*3)<3;
        patchLid.visible=eyelids.visible&&j!=WEAPONSMITH;
        beard.visible=close&&!e.isBaby()&&(face==2||face==6);
        glasses.visible=detailed&&j==LIBRARIAN;
        monocle.visible=detailed&&j==CARTOGRAPHER;
        sheaf.visible=detailed&&j==FARMER;
        quill.visible=detailed&&(j==FLETCHER||j==LIBRARIAN||j==SCRIBE||rank==2);
        goggles.visible=detailed&&j==TOOLSMITH;
        wreath.visible=adult&&(j==CLERIC||rank==0);
        veil.visible=adult&&(j==WAYFARER||j==CLERIC||rank==2);
        chain.visible=adult&&(rank==0||rank==1||j==ARMORER);
        plume.visible=rank==0;
        pouch.visible=detailed&&j!=CLERIC;
        apron.visible=adult&&switch(j){case MASON,BUTCHER,LEATHERWORKER,TOOLSMITH,WEAPONSMITH,ARMORER,FARMER,FISHERMAN -> true; default -> false;};
        ruff.visible=adult&&(guard||j==SCRIBE||j==SHEPHERD||j==CLERIC||j==CARTOGRAPHER||j==WAYFARER||j==FISHERMAN||j==LIBRARIAN||j==NITWIT);
        pack.visible=adult&&(j==SCRIBE||j==CARTOGRAPHER||j==LEATHERWORKER||j==WAYFARER||j==FISHERMAN||j==MASON);
        cape.visible=adult&&(guard||j==CLERIC||j==SHEPHERD||j==LIBRARIAN);
        cape.xRot=.105f+speed*(.31f+.09f*Mth.cos(walk*.6f))+.025f*Mth.sin(t*.16f+face);
        quiver.visible=adult&&(j==FLETCHER||rank==2);
        chart.visible=close&&pack.visible&&(j==CARTOGRAPHER||j==WAYFARER||j==SCRIBE);
        book.visible=detailed&&(j==LIBRARIAN||j==CARTOGRAPHER||j==SCRIBE);
        tools.visible=detailed&&(j==WEAPONSMITH||j==ARMORER||j==TOOLSMITH||j==MASON);
        flask.visible=detailed&&(j==CLERIC||j==WAYFARER||j==LEATHERWORKER);
        rope.visible=detailed&&(j==FISHERMAN||j==SHEPHERD);
        pauldronL.visible=pauldronR.visible=adult&&(guard||j==ARMORER||j==SHEPHERD||j==WEAPONSMITH);
        var profile=Scriptorium.profile(e);
        medal.visible=detailed&&profile!=null&&j!=NONE&&j!=NITWIT;
        if(medal.visible){
            int level=profile.getLevel()-1;
            for(int i=0;i<5;i++)levels[i].visible=i==level;
        }
        var trader=e instanceof AbstractVillager v?v:null;
        if(profile!=null||trader!=null){
            if(asleep){
                head.xRot=.02f;head.yRot=.06f;rightArm.xRot=leftArm.xRot=-.17f;
                leftLeg.xRot=rightLeg.xRot=leftArm.zRot=rightArm.zRot=0;
            }else if(trader!=null&&trader.getUnhappyCounter()>0){
                head.yRot+=Mth.sin(t*.57f)*.49f;head.xRot=.18f;
            }else if(!e.getMainHandItem().isEmpty()||trader!=null&&trader.isTrading()){
                rightArm.xRot=-1f+.12f*Mth.sin(t*.17f);rightArm.yRot=-.19f;
                leftArm.xRot-=.32f;
            }
            hat.copyFrom(head);
        }
    }
}
