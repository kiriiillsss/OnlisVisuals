package dev.lumen;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.particle.DustParticleEffect;
import static dev.lumen.Settings.*;
import static dev.lumen.Layer.*;

public final class Hud {
    static final Layer[] parts={new Layer("status",172,21),new Layer("position",153,20),
        new Layer("keys",68,59),new Layer("armor",103,36),new Layer("effects",118,58)};
    static final int[][] rect=new int[5][4];
    static final EquipmentSlot[] slots={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
    static final DateTimeFormatter time=DateTimeFormatter.ofPattern("HH:mm");
    static final ArrayDeque<Long> clicks=new ArrayDeque<>();
    private static boolean grounded;
    private static int frames,ping,speed;
    private static String clock="";
    public static void click() {
        if(MinecraftClient.getInstance().currentScreen==null) clicks.add(System.nanoTime());
    }
    public static void tick() {
        var mc=MinecraftClient.getInstance(); var p=mc.player;
        long before=System.nanoTime()-1_000_000_000L;
        while(!clicks.isEmpty() && clicks.peek()<before) clicks.remove();
        if(p==null || mc.world==null) {grounded=false; return;}
        if(p.age%4==0) {
            frames=mc.getCurrentFps(); clock=LocalTime.now().format(time);
            var entry=p.networkHandler.getPlayerListEntry(p.getUuid());
            ping=entry==null?0:entry.getLatency();
            speed=(int)Math.round(Math.hypot(p.getX()-p.lastX,p.getZ()-p.lastZ)*200);
        }
        if(!p.isSpectator() && !mc.isPaused()) {
            if(on[6] && grounded && !p.isOnGround() && p.getVelocity().y>0.1) {
                for(int i=0;i<32;i++) {
                    double a=i*Math.PI/16;
                    mc.world.addParticleClient(new DustParticleEffect(accent(),0.85f),
                        p.getX()+Math.cos(a)*.87,p.getY()-.26,p.getZ()+Math.sin(a)*.87,0,.009,0);
                }
            }
            if(on[7] && p.isSprinting() && p.isOnGround()) {
                mc.world.addParticleClient(new DustParticleEffect(accent(),.72f),
                    p.getX(),p.getY()+.14,p.getZ(),0,.01,0);
            }
        }
        grounded=p.isOnGround();
    }
    public static boolean crosshair(DrawContext c) {
        var mc=MinecraftClient.getInstance();
        if(!on[5]||mc.player==null||mc.player.isSpectator()||mc.options.hudHidden
            ||!mc.options.getPerspective().isFirstPerson()||mc.getDebugHud().shouldShowDebugHud()) return false;
        int a=c.getScaledWindowWidth()/2,b=c.getScaledWindowHeight()/2;
        c.fill(a-2,b-2,a+2,b+2,0x99000000);
        c.fill(a-1,b-1,a+1,b+1,0xFF000000|accent()); return true;
    }
    static int free(int dim,int size) {return Math.max(1,dim-size-12);}
    public static void render(DrawContext c) {
        var mc=MinecraftClient.getInstance(); var p=mc.player;
        boolean edit=mc.currentScreen instanceof Editor;
        if(p==null || (!edit && (mc.options.hudHidden||mc.getDebugHud().shouldShowDebugHud()))) return;
        int width=c.getScaledWindowWidth(),height=c.getScaledWindowHeight();
        for(int i=0;i<parts.length;i++) {
            Layer l=parts[i]; int[] r=rect[i]; r[2]=r[3]=0;
            if(!on[i]) continue;
            double scale=Math.min(.85+.15*size,Math.min((width-12.0)/l.w,(height-12.0)/l.h));
            int w=r[2]=(int)Math.round(l.w*scale), h=r[3]=(int)Math.round(l.h*scale);
            int a=r[0]=6+(int)Math.round(x[i]*free(width,w)), b=r[1]=6+(int)Math.round(y[i]*free(height,h));
            switch(i) {
                case 0 -> {
                    String net=mc.isInSingleplayer()?"Local":ping+" ms";
                    int sw=on[8]?172:134;
                    l.draw(c,a,b,w,h,frames+net+on[8]+clock,t->{
                        t.base(0,0,sw,21,6); t.mark(6,5,.65);
                        t.label("Lumen",23,10,9,white);
                        t.line(57,6,57,15,.7,0x424753);
                        t.mid(frames+" FPS",78,10,8,white);
                        for(int n=0;n<3;n++) t.box(99+3*n,12-2*n,2,3+2*n,.65,accent());
                        t.mid(net,121,10,7.5f,white);
                        if(on[8]) {t.line(136,6,136,15,.7,0x424753); t.mid(clock,154,10,8,muted);}
                    });
                }
                case 1 -> {
                    String pos=p.getBlockX()+"   "+p.getBlockY()+"   "+p.getBlockZ();
                    String v=speed/10+"."+speed%10+" м/с";
                    l.draw(c,a,b,w,h,pos+v,t->{
                        t.base(0,0,153,20,6); t.label("XYZ",6,10,8,accent());
                        t.mid(pos,66,10,pos.length()>21?6:8,white);
                        t.line(109,6,109,14,.7,0x424753); t.mid(v,131,10,8,white);
                    });
                }
                case 2 -> {
                    var o=mc.options;
                    boolean[] keys={o.forwardKey.isPressed(),o.leftKey.isPressed(),o.backKey.isPressed(),o.rightKey.isPressed(),o.jumpKey.isPressed()};
                    l.draw(c,a,b,w,h,Arrays.toString(keys)+clicks.size(),t->{
                        String[] letters={"W","A","S","D"};
                        for(int j=0;j<4;j++) {
                            int left=j==0?23:(j-1)*23,top=j==0?0:22;
                            if(keys[j]) t.box(left,top,21,20,5,accent()); else t.base(left,top,21,20,5);
                            t.mid(letters[j],left+10.5,top+10,9,keys[j]?dark:white);
                        }
                        if(keys[4])t.box(0,44,66,15,4,accent()); else t.base(0,44,66,15,4);
                        t.mid(clicks.size()+" CPS",33,51,8,keys[4]?dark:accent());
                    });
                }
                case 3 -> {
                    int[] values=new int[4];
                    for(int j=0;j<4;j++) {
                        var item=p.getEquippedStack(slots[j]);
                        values[j]=item.isEmpty()?-1:!item.isDamageable()?100:100-item.getDamage()*100/item.getMaxDamage();
                    }
                    l.draw(c,a,b,w,h,Arrays.toString(values),t->{
                        t.base(0,0,103,36,6);
                        for(int j=0;j<4;j++) {
                            int left=5+24*j; int val=values[j];
                            t.mid(new String[]{"Шлем","Грудь","Ноги","Стопы"}[j],left+10,8,6,muted);
                            t.mid(val<0?"–":val+"%",left+10,19,7,white);
                            t.box(left,27,20,2,1,card);
                            if(val>0)t.box(left,27,val*.2,2,1,val<20?0xFF727A:accent());
                        }
                    });
                }
                case 4 -> {
                    List<String> info=new ArrayList<>();
                    for(var eff:p.getStatusEffects()) {
                        if(info.size()==3)break;
                        String name=eff.getEffectType().value().getName().getString();
                        int sec=Math.max(0,eff.getDuration()/20);
                        info.add((name.length()>15?name.substring(0,14)+"…":name)+"\t"+
                            (eff.isInfinite()?"∞":sec/60+":"+(sec%60<10?"0":"")+sec%60));
                    }
                    if(info.isEmpty()&&!edit){r[2]=0;continue;}
                    l.draw(c,a,b,w,h,info.toString(),t->{
                        t.base(0,0,118,Math.max(1,info.size())*16+10,6);
                        if(info.isEmpty())t.mid("Нет эффектов",59,13,8,muted);
                        for(int j=0;j<info.size();j++) {
                            var s=info.get(j).split("\t");
                            t.label(s[0],7,13+16*j,7.4f,white); t.mid(s[1],99,13+16*j,7.5f,accent());
                        }
                    });
                }
            }
        }
    }
}
