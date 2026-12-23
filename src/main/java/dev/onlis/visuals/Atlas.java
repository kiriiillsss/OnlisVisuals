package dev.onlis.visuals;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.BufferUtils;

import static org.lwjgl.opengl.GL33C.*;

/** Immutable single-channel texture for both type weights and vector symbols. */
final class Atlas {
    static final int SIDE = 2048, EM = 48;
    record Tile(float u, float v, float w, float h, float x, float y, float advance) {}
    private final Tile[][] glyphs = new Tile[2][0x2200];
    private final Map<String,Tile> symbols = new HashMap<>();
    private int x = 6, y = 6, row;
    final int texture;

    Atlas() {
        var bitmap = new BufferedImage(SIDE,SIDE,BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = bitmap.createGraphics();
        g.setColor(Color.WHITE);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        for (int w=0; w<2; w++) {
            String name = w == 0 ? "Manrope-500.ttf" : "Manrope-650.ttf";
            try (var in=Atlas.class.getResourceAsStream("/assets/onlisvisuals/font/"+name)) {
                if (in == null) throw new IOException(name);
                Font font = Font.createFont(Font.TRUETYPE_FONT,in).deriveFont((float)EM);
                StringBuilder chars = new StringBuilder("…−×→←↑↓∞•—–№°♥");
                for (char c=32;c<=255;c++) if (c<127 || c>=160) chars.append(c);
                for (char c=0x400;c<=0x45f;c++) chars.append(c);
                for (int i=0; i<chars.length(); i++) {
                    char c=chars.charAt(i);
                    if (c>=glyphs[w].length || !font.canDisplay(c)) continue;
                    var gv=font.createGlyphVector(g.getFontRenderContext(),String.valueOf(c));
                    var b=gv.getPixelBounds(g.getFontRenderContext(),0,0);
                    reserve(b.width+6,b.height+6);
                    g.drawGlyphVector(gv,x+3-b.x,y+3-b.y);
                    glyphs[w][c]=new Tile(x,y,b.width+6,b.height+6,b.x-3,b.y-3,gv.getGlyphMetrics(0).getAdvance());
                    x+=b.width+16;
                }
            } catch (Exception e) { throw new IllegalStateException("OnlisVisuals font "+name,e); }
        }
        for (String id:new String[]{"hud","pvp","animations","world","effects","more","search","palette","logo","location","potion","keyboard","reset","chevron"}) {
            reserve(96,96);
            var icon=(Graphics2D)g.create(x,y,96,96);
            icon.scale(4,4);
            symbol(icon,id);
            icon.dispose();
            symbols.put(id,new Tile(x,y,96,96,0,0,0));
            x+=106;
        }
        g.dispose();
        byte[] raw=((DataBufferByte)bitmap.getRaster().getDataBuffer()).getData();
        texture=glGenTextures();
        glBindTexture(GL_TEXTURE_2D,texture);
        glTexImage2D(GL_TEXTURE_2D,0,GL_R8,SIDE,SIDE,0,GL_RED,GL_UNSIGNED_BYTE,
                BufferUtils.createByteBuffer(raw.length).put(raw).flip());
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAX_LEVEL,3);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR_MIPMAP_LINEAR);
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
        glGenerateMipmap(GL_TEXTURE_2D);
    }

    private void reserve(int width,int height) {
        if (x+width+6>SIDE) { x=6; y+=row+10; row=0; }
        if (y+height>SIDE) throw new IllegalStateException("Font atlas overflow");
        row=Math.max(row,height);
    }

    Tile glyph(int weight,char c) {
        Tile[] font=glyphs[weight];
        return c<font.length && font[c]!=null ? font[c] : font['?'];
    }
    Tile icon(String id) { return symbols.get(id); }

    private static Path2D path(double... p) {
        Path2D shape=new Path2D.Float();
        shape.moveTo(p[0],p[1]);
        for (int i=2;i<p.length;i+=2) shape.lineTo(p[i],p[i+1]);
        return shape;
    }

    private static void symbol(Graphics2D g,String name) {
        g.setStroke(new BasicStroke(1.9f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        switch (name) {
            case "logo" -> {
                g.fill(path(12,0,22,5.75,22,10.6,12,4.8,6.1,8.2,6.1,15.2,10,17.4,10,11,14,8.7,14,22.9,12,24,2,18.3,2,5.75));
                g.fill(path(16,10.9,22,14.4,22,18.4,16,21.8));
            }
            case "hud" -> {
                g.drawRoundRect(2,3,20,16,1,1); g.drawLine(2,9,22,9); g.drawLine(12,9,12,19); g.drawLine(9,22,15,22);
            }
            case "world" -> {
                g.drawOval(1,1,22,22); g.drawOval(7,1,10,22); g.drawLine(2,12,22,12);
            }
            case "pvp" -> {
                for (int k=0;k<2;k++) {
                    g.draw(path(16,13,6,3,2,2,3,6,13,16)); g.drawLine(12,18,18,12); g.drawLine(16,16,22,22);
                    g.translate(24,0); g.scale(-1,1);
                }
            }
            case "animations" -> {
                g.draw(path(7,21,2,10,3,8,5,9,8,13,6,5,7,3,9,4,12,11,11,3,12,1.5,14,2,15,11,16,5,18,4,19,6,19,14,21,10,23,11,19,20,17,22,8,22,7,21));
            }
            case "effects" -> {
                g.draw(path(9,3,11.5,10,18,12,11.5,14.5,9,22,6.5,14.5,1,12,6.5,10,9,3));
                g.drawLine(18,1,18,7); g.drawLine(15,4,21,4); g.drawLine(20,15,20,21); g.drawLine(17,18,23,18);
            }
            case "more" -> {
                for (int i=0;i<3;i++) {
                    int cy=5+7*i, cx=i==1 ? 15 : 9;
                    g.drawLine(2,cy,cx-3,cy); g.drawLine(cx+3,cy,22,cy); g.drawRoundRect(cx-3,cy-2,6,4,1,1);
                }
            }
            case "search" -> { g.drawOval(2,2,15,15); g.drawLine(15,15,22,22); }
            case "palette" -> {
                var curve = new Path2D.Float();
                curve.moveTo(12,22.5); curve.curveTo(-1,22, -2,3,11,1.5); curve.curveTo(24,0,27,17,15,15.5);
                curve.curveTo(10,14,19,23,12,22.5); g.draw(curve);
                for (int[] pt:new int[][]{{5,10},{8,6},{13,5},{17,8}}) g.fillOval(pt[0],pt[1],3,3);
            }
            case "keyboard" -> {
                g.drawRect(1,4,22,16);
                for (int j=7;j<=11;j+=4) for (int i=4;i<=18;i+=4) g.fillRect(i,j,2,2);
                g.drawLine(8,16,16,16);
            }
            case "location" -> {
                Path2D pin=path(12,23,5,14); pin.curveTo(-6,-3,30,-3,19,14); pin.closePath();
                g.draw(pin); g.drawOval(9,6,6,6);
            }
            case "potion" -> {
                g.draw(path(9,2,9,9,3,20,4,22,20,22,21,20,15,9,15,2)); g.drawLine(7,2,17,2); g.drawLine(7,14,17,14);
            }
            case "reset" -> { g.drawArc(3,3,18,18,-150,290); g.draw(path(2,3,2,9,8,9)); }
            case "chevron" -> g.draw(path(5,9,12,16,19,9));
        }
    }
}
