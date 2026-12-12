package dev.lumen;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.function.Consumer;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/** Rasterize only on content changes. Each widget owns one reusable GPU texture. */
final class Layer {
    static final int white=0xF5F7FC, muted=0xA1AABE, dark=0x101419, card=0x222730;
    static final Font font=font();
    private static Font font() {
        try(var stream=Layer.class.getResourceAsStream("/Manrope.ttf")) {
            return Font.createFont(Font.TRUETYPE_FONT,stream);
        } catch(Exception e) { return new Font("SansSerif",Font.BOLD,10); }
    }
    final Identifier id;
    final int w,h;
    private BufferedImage img;
    private NativeImageBackedTexture tex;
    private Graphics2D g;
    private String previous;
    Layer(String name,int w,int h) {
        this.w=w; this.h=h; id=Identifier.of("lumenvisuals",name);
    }
    void draw(DrawContext c,int x,int y,int width,int height,String state,Consumer<Layer> paint) {
        int res=Math.clamp(MinecraftClient.getInstance().getWindow().getScaleFactor(),2,4);
        int pw=w*res,ph=h*res;
        if(tex==null || img.getWidth()!=pw) {
            img=new BufferedImage(pw,ph,BufferedImage.TYPE_INT_ARGB);
            tex=new NativeImageBackedTexture(id::toString,pw,ph,true);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id,tex);
            previous=null;
        }
        String k=state+"|"+Settings.theme+"|"+Settings.on[9];
        if(!k.equals(previous)) {
            g=img.createGraphics(); g.scale(res,res);
            g.setComposite(AlphaComposite.Clear); g.fillRect(0,0,w,h);
            g.setComposite(AlphaComposite.SrcOver);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            paint.accept(this); g.dispose();
            var ni=tex.getImage();
            int[] p=((DataBufferInt)img.getRaster().getDataBuffer()).getData();
            for(int j=0,i=0;j<ph;j++) for(int a=0;a<pw;a++) ni.setColorArgb(a,j,p[i++]);
            tex.upload(); previous=k;
        }
        c.drawTexture(RenderPipelines.GUI_TEXTURED,id,x,y,0,0,width,height,pw,ph,pw,ph);
    }
    void box(double x,double y,double w,double h,double r,int rgb) {
        g.setColor(new Color(rgb)); g.fill(new RoundRectangle2D.Double(x,y,w,h,r*2,r*2));
    }
    void base(int x,int y,int w,int h,int r) {
        g.setColor(new Color(16,19,26,Settings.on[9]?255:232));
        g.fillRoundRect(x,y,w,h,2*r,2*r);
    }
    void line(double x,double y,double x2,double y2,double t,int rgb) {
        g.setColor(new Color(rgb)); g.setStroke(new BasicStroke((float)t,1,1));
        g.draw(new Line2D.Double(x,y,x2,y2));
    }
    void label(String s,double x,double cy,float pt,int rgb) { text(s,x,cy,pt,rgb,false); }
    void mid(String s,double x,double cy,float pt,int rgb) { text(s,x,cy,pt,rgb,true); }
    void text(String s,double x,double cy,float pt,int rgb,boolean center) {
        g.setFont(font.deriveFont(pt)); g.setColor(new Color(rgb));
        var b=g.getFont().getStringBounds(s,g.getFontRenderContext());
        g.drawString(s,(float)(x-(center?b.getWidth()/2:0)),(float)(cy+pt*.35));
    }
    void mark(int x,int y,double unit) {
        var old=g.getTransform(); g.translate(x,y); g.scale(unit,unit);
        g.setColor(new Color(Settings.accent()));
        g.fillPolygon(new int[]{6,12,7,18,15,0},new int[]{0,0,11,11,16,16},6);
        g.fillPolygon(new int[]{15,20,16,11},new int[]{0,0,8,8},4);
        g.setTransform(old);
    }
}
