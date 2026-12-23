package dev.onlis.visuals;

import java.util.List;
import java.util.Locale;
import static dev.onlis.visuals.Option.*;

public enum Feature {
    WATERMARK(0,"Watermark","водяной знак логотип фпс пинг", true, -1,
        modes("Standart","Вариант 2"),bool("ping","Пинг",true)),
    PVP_HUD(0,"PvP HUD","здоровье броня бой",false,-1,bool("armor","Броня",true)),
    TARGET_HUD(0,"Target HUD","цель здоровье",true,82,num("duration","Длительность",1,10,.5f,4,"с")),
    COMBO_COUNTER(0,"Combo Counter","комбо удары счётчик",false,-1,rgb(0xFFFFFF)),
    ARMOR_HUD(0,"Armor HUD","броня прочность",false,-1,modes("Проценты","Остаток")),
    POTIONS(0,"Potions","зелья эффекты",true,-1,bool("icons","Иконки",true)),
    COOLDOWNS(0,"Cooldowns","перезарядка кд",false,-1,modes("Проценты","Полоса")),
    KEYSTROKES(0,"Keystrokes и CPS","нажатия клавиши клики кпс",false,-1,bool("cps","CPS",true)),
    KEYBINDS(0,"Keybinds","горячие клавиши бинды hotkeys",true,-1,bool("empty","Пустой список",false)),
    COORDINATES(0,"Coordinates","координаты позиция",true,-1,bool("decimal","Десятые",false)),
    SESSION_INFO(0,"Session Info","сессия время в игре",false,-1,bool("distance","Пройдено",true)),
    HOTBAR(0,"Hotbar","слоты панель предметов",false,-1,rgb(0xF1F3F6),bool("numbers","Номера слотов",true)),

    CROSSHAIR(1,"Crosshair","прицел",true,-1,num("size","Длина",1,24,.5f,6,"px"),num("gap","Отступ",0,16,.5f,5,"px"),
        num("width","Толщина",.5f,5,.5f,1.5f,"px"),bool("dot","Точка",true),rgb(0xFFFFFF)),
    HIT_MARKER(1,"Hit Marker","индикатор удара",false,-1,num("size","Размер",4,24,1,10,"px"),ms(100,800,320,10),rgb(0xFFFFFF)),
    HIT_BOXES(1,"Hit Boxes","хитбоксы границы",false,66,bool("players","Только игроки",false),range(4,48,24),rgb(0xD1E6FF)),
    TARGET_ESP(1,"Target ESP","подсветка цели есп",false,86,modes("Углы","Кольцо"),num("duration","Длительность",1,8,.5f,4,"с"),rgb(0xFE808B)),
    DAMAGE_NUMBERS(1,"Damage Numbers","цифры урона",false,-1,num("size","Размер",12,36,1,21,"px"),ms(500,2000,1050,50),rgb(0xFF818D)),
    TOTEM_TRACKER(1,"Totem Tracker","тотемы",false,-1,num("duration","Длительность",2,30,1,10,"с"),rgb(0xFFD680)),
    PREDICTION(1,"Prediction","предсказание полёта траектория",false,-1,range(8,96,48),rgb(0xFFFFFF)),

    VIEW_MODEL(2,"ViewModel","положение рук",true,77,axis("x",8),axis("y",-8),axis("z",0),scale(95)),
    SWORD_ANIMATIONS(2,"Sword Animations","анимация меча",false,-1,modes("Взмах","Размах","Укол"),strength(150,75)),
    CUSTOM_HAND(2,"Custom Hand","обводка руки меча контур",true,-1,rgb(0xFFFFFF),num("width","Толщина",.5f,6,.5f,4,"px")),
    SWORD_TRAIL(2,"Sword Trail","след меча",false,74,rgb(0xF1F3F6),num("life","Длина",50,500,10,160,"мс"),num("opacity","Прозрачность",10,100,1,50,"%")),
    OFFHAND(2,"Offhand","вторая левая рука",false,-1,bool("hide","Скрыть",false),axis("x",5),axis("y",-15),scale(80)),
    HAND_DYNAMICS(2,"Hand Dynamics","динамика рук",false,-1,strength(150,60),bool("sway","Покачивание",true)),

    AMBIENT(3,"Ambient","освещение атмосфера",true,-1,modes("Обычный","Мерцание","Градиент"),num("temperature","Температура",2000,10000,100,5600,"K"),
        num("saturation","Насыщенность",0,100,1,65,"%"),num("strength","Сила света",0,100,1,80,"%"),rgb(0xFFE1B8)),
    TIME_CHANGER(3,"Time Changer","время суток",false,-1,modes("День","Закат","Ночь","Рассвет"),num("offset","Сдвиг",-3000,3000,100,0,"т")),
    COLORIZER(3,"Colorizer","цветокоррекция окраска",false,-1,rgb(0x98B8FF),strength(100,35)),
    FOG(3,"Fog","туман",false,-1,range(12,256,80),rgb(0xBED9FF)),

    JUMP_CIRCLES(4,"Jump Circles","круги прыжка",false,-1,num("radius","Радиус",.4f,3,.1f,1.5f,"м"),ms(300,2000,880,20),rgb(0xBFD1FF)),
    TRAILS(4,"Trails","след игрока",false,-1,ms(200,3000,900,50),rgb(0xBFD1FF)),
    HIT_PARTICLES(4,"Hit Particles","частицы удара",false,-1,modes("Искры","Сердца","Звёзды"),count(1,32,8)),
    HIT_BUBBLE(4,"Hit Bubble","пузырьки удара",false,-1,count(1,16,5),ms(300,2000,760,20),rgb(0xBBDFFF)),
    HIT_COLOR(4,"Hit Color","цвет удара",false,-1,rgb(0xFF5151),strength(100,75)),
    KILL_EFFECT(4,"Kill Effect","эффект убийства",false,-1,modes("Души","Вспышка","Тотем"),count(3,48,20)),
    PROJECTILE_TRAILS(4,"Projectile Trails","след снарядов стрел",false,-1,ms(100,2000,500,50),rgb(0xFFCFA1)),
    HIT_SOUND(4,"Hit Sound","звук удара",false,-1,modes("Кристалл","Колокол","Щелчок","Опыт"),num("volume","Громкость",0,100,1,50,"%")),
    HALO(4,"Halo","нимб",false,-1,num("radius","Радиус",.2f,.8f,.05f,.4f,"м"),rgb(0xFFE6A5)),
    CAPE(4,"Cape","плащ",false,-1,rgb(0x738BFF)),
    ARMOR_COLOR(4,"Armor Color","цвет брони",false,-1,rgb(0x7FC7FF),strength(100,80),bool("self","Только своя",true)),

    ZOOM(5,"Zoom","приближение зум",false,67,num("factor","Увеличение",1.5f,12,.5f,3,"×"),bool("smooth","Плавно",true)),
    MOTION_BLUR(5,"Motion Blur","размытие в движении",false,-1,strength(90,40)),
    RENDER_TWEAKS(5,"Render Tweaks","рендер огонь виньетка",false,-1,bool("fire","Скрыть огонь",true),bool("vignette","Без виньетки",true)),
    ANIMATIONS(5,"Animations","анимации интерфейса",false,-1,num("duration","Смена слота",50,500,10,180,"мс")),
    PERFORMANCE(5,"Performance","оптимизация производительность",true,-1,modes("Баланс","Экономия")),
    ASPECT_RATIO(5,"Aspect Ratio","соотношение сторон растяжение",false,-1,modes("4:3","5:4","16:9","21:9")),
    DEATH_MARKER(5,"Death Marker","метка смерти",false,-1,bool("distance","Расстояние",true),rgb(0xFF9494)),
    DROP_GUARD(5,"Drop Guard","защита выбрасывания",false,-1,modes("Ценные","Все"),num("duration","Повторное нажатие",200,900,50,450,"мс")),
    PRIVACY(5,"Privacy","приватность скрыть ник",false,-1,bool("coords","Скрыть координаты",true),bool("names","Имена целей",true));

    public static final Feature[] ALL = values();
    public final int category;
    public final String title, aliases;
    public final List<Option> options;
    public boolean enabled;
    public int bind;
    private final String keywords;

    Feature(int category, String title, String aliases, boolean enabled, int bind, Option... options) {
        this.category = category;
        this.title = title;
        this.aliases = aliases;
        this.enabled = enabled;
        this.bind = bind;
        this.options = List.of(options);
        keywords = norm(title + " " + aliases);
    }

    private static String norm(String text) {
        return text.toLowerCase(Locale.ROOT).replace('ё','е').replace(" ","").replace("-","");
    }

    public boolean matches(String query) { return keywords.contains(norm(query)); }
    public void toggle() { enabled = !enabled; Config.dirty(); }
    public void reset() { options.forEach(Option::reset); }
    private Option get(String key) {
        for (int i=0; i<options.size(); i++) if (options.get(i).key.equals(key)) return options.get(i);
        throw new IllegalArgumentException(name() + "." + key);
    }
    public float val(String key) { return get(key).value; }
    public int mode(String key) { return (int)val(key); }
    public boolean flag(String key) { return val(key) != 0; }
    public int color(String key) { return get(key).argb; }
    public String keyName() {
        if (bind < 0) return "";
        if (bind >= 1000) return "M" + (bind-999);
        if (bind >= 290 && bind <= 314) return "F"+(bind-289);
        if (bind >= 320 && bind <= 329) return "N"+(bind-320);
        if (bind >= 33 && bind <= 96) return Character.toString((char)bind);
        return switch (bind) {
            case 32 -> "Space"; case 257 -> "Enter"; case 258 -> "Tab"; case 259 -> "Back";
            case 260 -> "Ins"; case 262 -> "→"; case 263 -> "←"; case 264 -> "↓"; case 265 -> "↑";
            case 280 -> "Caps"; case 340 -> "Shift"; case 341,345 -> "Ctrl"; case 342,346 -> "Alt";
            default -> "K" + bind;
        };
    }

    private static Option ms(int min,int max,int value,int step) { return num("duration","Длительность",min,max,step,value,"мс"); }
    private static Option range(int min,int max,int value) { return num("range","Дальность",min,max,1,value,"м"); }
    private static Option count(int min,int max,int value) { return num("count","Количество",min,max,1,value,""); }
    private static Option axis(String key,int value) { return num(key,"Сдвиг "+key.toUpperCase(Locale.ROOT),-100,100,1,value,"%"); }
    private static Option strength(int max,int value) { return num("strength","Сила",0,max,1,value,"%"); }
    private static Option scale(int value) { return num("scale","Масштаб",40,160,1,value,"%"); }
}
