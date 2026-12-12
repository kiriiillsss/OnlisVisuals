package dev.lumen;

import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import static dev.lumen.Settings.*;
import static dev.lumen.Layer.*;

public final class Editor extends Screen {
    static final Layer menu=new Layer("menu",264,214), dock=new Layer("dock",214,24);
    static final String[] titles={"Статус и FPS", "Координаты и скорость", "Клавиши и CPS",
        "Прочность брони", "Активные эффекты", "Прицел-точка", "Кольцо при прыжке",
        "След при беге", "Часы в статусе", "Плотные панели"};
    static final String[] tabs={"Виджеты","Эффекты","Стиль"};
    static final int[][] rows={{0,1,2,3,4},{5,6,7},{8,9}};
    private int tab,drag=-1;
    private double dx,dy;
    private boolean layout;
    public Editor(){super(Text.literal("Lumen Visuals"));}
    @Override public boolean shouldPause(){return false;}
    @Override public void renderBackground(DrawContext c,int x,int y,float dt){}
    @Override public void removed(){save();}
    @Override public void close(){
        if(layout){layout=false;drag=-1;save();}
        else super.close();
    }
    private double scale(){return Math.min(1.0,Math.min((height-8.0)/menu.h,(width-8.0)/menu.w));}
    private int mw(){return (int)(menu.w*scale());}
    private int mh(){return (int)(menu.h*scale());}
    private int target(double mx,double my){
        if(layout) {
            if(my>=5 && my<=29 && Math.abs(mx-width/2.)<=107) return mx>width/2.+55?50:51;
            return -1;
        }
        double x=(mx-(width-mw())/2)*menu.w/mw(), y=(my-(height-mh())/2)*menu.h/mh();
        if(x<8||x>=256||y<6||y>=207)return -1;
        if(y<29 && x>231)return 50;
        if(y>=33&&y<=55)return 10+Math.clamp((int)((x-10)/82),0,2);
        if(y>=185)return x<179?51:52;
        if(tab==2 && y>=111 && y<141 && x>=116 && x<248)return 20+(int)((x-116)/22);
        if(tab==2 && y>=144 && y<171 && x>=120)return 30+Math.min(3,(int)((x-120)/33));
        int i=(int)((y-60)/24);
        return y>=60 && i<rows[tab].length?rows[tab][i]:-1;
    }
    @Override public void render(DrawContext c,int mx,int my,float dt) {
        int hover=target(mx,my);
        if(layout) {
            dock.draw(c,(width-214)/2,5,214,24,""+hover,t->{
                t.base(0,0,214,24,7); t.label("Перетащите виджеты мышью",9,12,8,white);
                t.box(162,4,48,16,5,accent()); t.mid("Готово",186,12,8,dark);
            });
            return;
        }
        menu.draw(c,(width-mw())/2,(height-mh())/2,mw(),mh(),
            tab+"."+hover+"."+size+java.util.Arrays.toString(on),t->{
            t.base(0,0,264,214,12); t.mark(12,9,1);
            t.label("Lumen",37,17,13,white); t.label("VISUALS",82,18,7,muted);
            int color=hover==50?white:muted;
            t.line(242,14,249,21,1.3,color); t.line(249,14,242,21,1.3,color);
            t.box(10,33,244,22,6,card);
            for(int i=0;i<3;i++){
                if(i==tab)t.box(12+81*i,35,78,18,5,accent());
                t.mid(tabs[i],51+i*81,44,8.5f,i==tab?dark:hover==i+10?white:muted);
            }
            int cy=72;
            for(int i:rows[tab]){
                if(hover==i)t.box(10,cy-11,244,22,5,card);
                t.label(titles[i],16,cy,9,white);
                t.box(226,cy-5.5,21,11,6,on[i]?accent():0x3A414F);
                t.box(on[i]?237:228,cy-3.5,7,7,4,on[i]?dark:white);
                cy+=24;
            }
            if(tab==1){
                t.label("Частицы видны только вам",16,152,8,muted);
                t.label("Цвет можно выбрать во вкладке «Стиль»",16,166,8,muted);
            }
            if(tab==2){
                t.label("Акцент",16,126,9,white);
                for(int i=0;i<colors.length;i++){
                    if(i==theme || i+20==hover)t.box(118+i*22,117,18,18,9,i==theme?white:muted);
                    t.box(119+i*22,118,16,16,8,dark); t.box(121+i*22,120,12,12,6,colors[i]);
                }
                t.label("Масштаб HUD",16,157,9,white);
                for(int i=0;i<4;i++){
                    t.box(120+33*i,148,30,18,5,i==size?accent():card);
                    t.mid(scales[i],135+33*i,157,7.5f,i==size?dark:white);
                }
            }
            t.box(10,185,165,20,6,hover==51?0x3B4656:card);
            t.mid("Переместить виджеты",92,195,8.5f,accent());
            t.mid("Сброс позиций",215,195,8,hover==52?white:muted);
        });
    }
    @Override public boolean mouseClicked(Click click,boolean twice){
        if(click.button()!=0)return false;
        int n=target(click.x(),click.y());
        if(n==50){close();return true;}
        if(layout){
            for(int i=Hud.rect.length-1;i>=0;i--){
                var r=Hud.rect[i];
                dx=click.x()-r[0];dy=click.y()-r[1];
                if(dx>=0 && dx<r[2] && dy>=0 && dy<r[3]){drag=i;return true;}
            }
            return false;
        }
        if(n==51)layout=true;
        else if(n==52)reset();
        else if(n>=30 && n<34)size=n-30;
        else if(n>=20 && n<26)theme=n-20;
        else if(n>=10 && n<13)tab=n-10;
        else if(n>=0 && n<on.length)on[n]=!on[n];
        else return false;
        save();return true;
    }
    @Override public boolean mouseDragged(Click click,double ax,double ay){
        if(drag<0)return false;
        int[] r=Hud.rect[drag];
        x[drag]=Math.clamp((click.x()-dx-6)/Hud.free(width,r[2]),0,1);
        y[drag]=Math.clamp((click.y()-dy-6)/Hud.free(height,r[3]),0,1);
        return true;
    }
    @Override public boolean mouseReleased(Click click){
        if(drag<0)return false;
        drag=-1;save();return true;
    }
}
