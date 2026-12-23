package dev.onlis.visuals;

import com.mojang.blaze3d.opengl.GlTexture;
import net.minecraft.client.Minecraft;
import org.lwjgl.BufferUtils;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayDeque;
import static org.lwjgl.opengl.GL33C.*;

/** All geometry is in 1920-wide design units. The last transform maps to physical pixels. */
public final class Draw {
    private static final long ORIGIN=System.nanoTime();
    private static final ByteBuffer batch=BufferUtils.createByteBuffer(64*4096).order(ByteOrder.nativeOrder());
    private static final ArrayDeque<Transform> stack=new ArrayDeque<>();
    private static final ArrayDeque<Clip> clips=new ArrayDeque<>();
    private record Transform(float x,float y,float zoom,float alpha) {}
    private record Clip(int left,int top,int right,int bottom) {}
    private static int pixelW,pixelH,sprite;
    private static float unit=1,delta;
    private static double last;
    private static Transform t=new Transform(0,0,1,1);
    private static Compositor gpu;
    private static int previous=Config.accent, next=Config.accent, accent=Config.accent;
    private static final Tween transition=new Tween(1);
    private Draw() {}
    public static double time() { return (System.nanoTime()-ORIGIN)*1.0e-9; }
    public static float dt() { return delta; }
    public static float width() { return pixelW/unit; }
    public static float height() { return pixelH/unit; }
    public static int accent() { return accent; }
    static float mouseX(Minecraft mc) { return (float)(mc.mouseHandler.xpos()/Math.max(1,mc.getWindow().getScreenWidth())*width()); }
    static float mouseY(Minecraft mc) { return (float)(mc.mouseHandler.ypos()/Math.max(1,mc.getWindow().getScreenHeight())*height()); }

    static void render(boolean world, Runnable paint) {
        Minecraft client=Minecraft.getInstance();
        var output=client.getMainRenderTarget();
        if (!(output.getColorTexture() instanceof GlTexture target) || output.width<=0 || output.height<=0) return;
        try (GlScope ignored = new GlScope()) {
            if (gpu==null) gpu=new Compositor();
            pixelW=output.width; pixelH=output.height;
            gpu.bind(target.glId(),pixelW,pixelH);
            if (world) { gpu.world(); return; }
            double now=time();
            delta=(float)Math.min(.25,now-last);
            last=now;
            unit=Math.min(pixelW/1920f,pixelH/1000f)*(Config.scale/80);
            if (next!=Config.accent) {
                transition.snap(0);
                previous=accent;
                next=Config.accent;
            }
            accent=mix(previous,next,transition.ease(1,220));
            stack.clear(); clips.clear(); batch.clear();
            t=new Transform(0,0,unit,1);
            sprite=0;
            gpu.begin(Config.blur*unit);
            paint.run();
            flush();
        }
    }

    static void close() {
        if (gpu!=null) gpu.close();
        gpu=null;
    }

    public static void push(float x,float y,float scale,float opacity) {
        stack.push(t);
        t=new Transform(px(x),py(y),t.zoom*scale,t.alpha*Math.clamp(opacity,0,1));
    }
    public static void pop() { t=stack.pop(); }
    private static float px(float x) { return t.x + x*t.zoom; }
    private static float py(float y) { return t.y + y*t.zoom; }

    public static void clip(float x,float y,float w,float h) {
        var c=clips.peek();
        clips.push(new Clip(Math.max(c==null?0:c.left,Math.round(px(x))), Math.max(c==null?0:c.top,Math.round(py(y))),
                Math.min(c==null?pixelW:c.right,Math.round(px(x+w))),Math.min(c==null?pixelH:c.bottom,Math.round(py(y+h)))));
        applyClip();
    }
    public static void unclip() { clips.pop(); applyClip(); }
    private static void applyClip() {
        flush();
        var c=clips.peek();
        if (c==null) { glDisable(GL_SCISSOR_TEST); return; }
        glEnable(GL_SCISSOR_TEST);
        glScissor(c.left,pixelH-c.bottom, Math.max(0,c.right-c.left),Math.max(0,c.bottom-c.top));
    }

    public static int alpha(int argb,float amount) {
        return argb&0xffffff | Math.clamp(Math.round((argb>>>24)*amount),0,255)<<24;
    }
    public static int mix(int a,int b,float f) {
        f=Math.clamp(f,0,1);
        int color=0;
        for (int i=0;i<32;i+=8) color |= Math.round((a>>>i&255)*(1-f)+(b>>>i&255)*f)<<i;
        return color;
    }
    private static void rgba(int argb) {
        batch.put((byte)(argb>>>16)).put((byte)(argb>>>8)).put((byte)argb).put((byte)(argb>>>24));
    }
    private static void flush() {
        if (batch.position()==0) return;
        int n=batch.position()/64;
        glBufferData(GL_ARRAY_BUFFER,batch.flip(),GL_STREAM_DRAW);
        glDrawArraysInstanced(GL_TRIANGLE_STRIP,0,4,n);
        batch.clear();
    }
    private static void quad(float x,float y,float w,float h,float r,int type,float spread,
                             float u,float v,float du,float dv,int tl,int tr,int br,int bl) {
        if (w<=0 || h<=0 || t.zoom<=0 || t.alpha<=0 || (tl|tr|br|bl)>>>24==0) return;
        if (batch.remaining()<64) flush();
        float s=t.zoom;
        batch.putFloat(px(x)).putFloat(py(y)).putFloat(w*s).putFloat(h*s);
        batch.putFloat(Math.clamp(r,0,Math.min(w,h)*.5f)*s).putFloat(type).putFloat(spread*s).putFloat(t.alpha);
        batch.putFloat(u).putFloat(v).putFloat(du).putFloat(dv);
        rgba(tl);rgba(tr);rgba(br);rgba(bl);
    }

    public static void round(float x,float y,float w,float h,float r,int c) {
        quad(x,y,w,h,r,0,0,0,0,0,0,c,c,c,c);
    }
    public static void panel(float x,float y,float w,float h,float r,int c) {
        glow(x,y+5,w,h,r,19,alpha(0x6002070d,(c>>>24)/235f));
        quad(x,y,w,h,r,Config.blur>0?2:0,0,0,0,0,0,c,c,c,c);
    }
    public static void gradient(float x,float y,float w,float h,float r,int tl,int tr,int br,int bl) {
        quad(x,y,w,h,r,0,0,0,0,0,0,tl,tr,br,bl);
    }
    public static void glow(float x,float y,float w,float h,float r,float spread,int c) {
        if (spread>0) quad(x,y,w,h,r,1,spread,0,0,0,0,c,c,c,c);
    }
    public static void line(float x1,float y1,float x2,float y2,float thickness,int c) {
        float x=Math.min(x1,x2)-thickness*.5f, y=Math.min(y1,y2)-thickness*.5f;
        quad(x,y,Math.abs(x1-x2)+thickness,Math.abs(y1-y2)+thickness,0,3,thickness*.5f,
                (x1-x)*t.zoom,(y1-y)*t.zoom,(x2-x)*t.zoom,(y2-y)*t.zoom,c,c,c,c);
    }
    public static void circle(float x,float y,float r,int c) { round(x-r,y-r,r*2,r*2,r,c); }

    public static float measure(String s,float size) { return measure(s,size,0); }
    static float measure(String s,float size,int weight) {
        if (gpu==null) return s.length()*size*.57f;
        float w=0;
        for (int i=0;i<s.length();i++) w+=gpu.atlas.glyph(weight,s.charAt(i)).advance();
        return w*size/Atlas.EM;
    }
    public static void text(String s,float x,float mid,float size,int argb) { label(s,x,mid,size,argb,0); }
    public static void bold(String s,float x,float mid,float size,int argb) { label(s,x,mid,size,argb,1); }
    private static void label(String s,float x,float mid,float size,int c,int weight) {
        float sy=size/Atlas.EM, baseline=mid+size*.35f;
        for (int i=0;i<s.length();i++) {
            var glyph=gpu.atlas.glyph(weight,s.charAt(i));
            if (glyph.w()>6) tile(glyph,x+glyph.x()*sy,baseline+glyph.y()*sy,glyph.w()*sy,glyph.h()*sy,c);
            x+=glyph.advance()*sy;
        }
    }
    private static void tile(Atlas.Tile tile,float x,float y,float w,float h,int c) {
        quad(x,y,w,h,0,4,0,tile.u()/Atlas.SIDE,tile.v()/Atlas.SIDE,tile.w()/Atlas.SIDE,tile.h()/Atlas.SIDE,c,c,c,c);
    }
    public static void icon(String name,float x,float y,float size,int argb) {
        var tile=gpu.atlas.icon(name);
        if (tile!=null) tile(tile,x,y,size,size,argb);
    }
    static void image(int id,float x,float y,float w,float h,float r,float u,float v,float du,float dv,int c) {
        if (id<=0) return;
        if (sprite!=id) {
            flush();
            sprite=id;
            gpu.sprite(id);
        }
        quad(x,y,w,h,r,5,0,u,v,du,dv,c,c,c,c);
    }
}
