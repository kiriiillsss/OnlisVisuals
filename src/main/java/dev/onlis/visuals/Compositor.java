package dev.onlis.visuals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import static org.lwjgl.opengl.GL33C.*;
import static dev.onlis.visuals.Feature.*;

/** Owns the scene attachment, ping-pong Kawase buffers and temporal color history. */
final class Compositor {
    private static final class Layer {
        final int fbo=glGenFramebuffers(), tex=glGenTextures();
        int w,h;
        void fit(int width,int height) {
            if (w==width && h==height) return;
            w=width; h=height;
            glBindTexture(GL_TEXTURE_2D,tex);
            glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA8,w,h,0,GL_RGBA,GL_UNSIGNED_BYTE,0L);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
            glBindFramebuffer(GL_FRAMEBUFFER,fbo);
            glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,tex,0);
        }
        void close() { glDeleteFramebuffers(fbo); glDeleteTextures(tex); }
    }

    private final Layer a=new Layer(),b=new Layer(),history=new Layer(),screen=new Layer();
    final int target=glGenFramebuffers(), vao=glGenVertexArrays(), buffer=glGenBuffers();
    final int ui=program("ui.vert","ui.frag"),blur=program("quad.vert","blur.frag"),world=program("quad.vert","world.frag");
    final Atlas atlas=new Atlas();
    private final int linear=sampler(GL_LINEAR),nearest=sampler(GL_NEAREST);
    private int w,h;
    private double lastMotion;

    Compositor() {
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER,buffer);
        for (int i=0;i<7;i++) {
            glEnableVertexAttribArray(i);
            if (i<3) glVertexAttribPointer(i,4,GL_FLOAT,false,64,16L*i);
            else glVertexAttribPointer(i,4,GL_UNSIGNED_BYTE,true,64,48L+4L*(i-3));
            glVertexAttribDivisor(i,1);
        }
        glUseProgram(ui);
        glUniform1i(loc(ui,"atlas"),0);
        glUniform1i(loc(ui,"backdrop"),1);
        glUniform1i(loc(ui,"sprite"),2);
        glUseProgram(world);
        glUniform1i(loc(world,"source"),0);
        glUniform1i(loc(world,"history"),1);
        glUseProgram(blur);
        glUniform1i(loc(blur,"source"),0);
    }
    private static int sampler(int filter) {
        int handle=glGenSamplers();
        glSamplerParameteri(handle,GL_TEXTURE_MIN_FILTER,filter);
        glSamplerParameteri(handle,GL_TEXTURE_MAG_FILTER,filter);
        glSamplerParameteri(handle,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
        glSamplerParameteri(handle,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
        return handle;
    }

    private static int loc(int program,String key) { return glGetUniformLocation(program,key); }
    private static int shader(int type,String name) {
        int handle=glCreateShader(type);
        try (var stream=Draw.class.getResourceAsStream("/assets/onlisvisuals/shaders/"+name)) {
            if (stream == null) throw new IOException(name);
            glShaderSource(handle,new String(stream.readAllBytes(),StandardCharsets.UTF_8));
            glCompileShader(handle);
            if (glGetShaderi(handle,GL_COMPILE_STATUS)==0) throw new IllegalStateException(name+" "+glGetShaderInfoLog(handle));
            return handle;
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    private static int program(String vertex,String fragment) {
        int p=glCreateProgram(), v=shader(GL_VERTEX_SHADER,vertex),f=shader(GL_FRAGMENT_SHADER,fragment);
        glAttachShader(p,v);
        glAttachShader(p,f);
        glLinkProgram(p);
        glDeleteShader(v); glDeleteShader(f);
        if (glGetProgrami(p,GL_LINK_STATUS)==0) throw new IllegalStateException(glGetProgramInfoLog(p));
        return p;
    }

    void bind(int texture,int width,int height) {
        if (w!=width || h!=height) lastMotion=0;
        w=width; h=height;
        glBindFramebuffer(GL_FRAMEBUFFER,target);
        glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,texture,0);
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER,buffer);
    }

    private void copyTo(Layer layer) {
        glBindFramebuffer(GL_READ_FRAMEBUFFER,target);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,layer.fbo);
        glBlitFramebuffer(0,0,w,h,0,0,layer.w,layer.h,GL_COLOR_BUFFER_BIT,GL_LINEAR);
    }

    private static void tex(int unit,int texture,int sampler) {
        glActiveTexture(GL_TEXTURE0+unit);
        glBindTexture(GL_TEXTURE_2D,texture);
        glBindSampler(unit,sampler);
    }

    void world() {
        screen.fit(w,h);
        copyTo(screen);
        boolean motion=MOTION_BLUR.enabled;
        if (motion) history.fit(w,h);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,target);
        glViewport(0,0,w,h);
        glUseProgram(world);
        double time=Draw.time();
        float light=AMBIENT.enabled ? AMBIENT.val("strength")*.0018f : 0;
        int mode=AMBIENT.mode("mode");
        if (mode==1) light*=.82f+.18f*(float)Math.sin(time*3);
        float kelvin=(AMBIENT.val("temperature")-5600)/5000;
        int rgb=AMBIENT.color("color");
        glUniform3f(loc(world,"light"),light*channel(rgb,16)*(1-kelvin*.7f),light*channel(rgb,8),light*channel(rgb,0)*(1+kelvin*.8f));
        glUniform1f(loc(world,"gradient"),mode==2 ? 1 : 0);
        glUniform1f(loc(world,"saturation"),1+light*(AMBIENT.val("saturation")-50)*.045f);
        int tint=COLORIZER.color("color");
        glUniform4f(loc(world,"tint"),channel(tint,16),channel(tint,8),channel(tint,0),COLORIZER.enabled ? COLORIZER.val("strength")*.01f : 0);
        double dt=time-lastMotion;
        float factor=motion && lastMotion>0 && dt<.25 ? (float)Math.pow(MOTION_BLUR.val("strength")*.01f,dt*60) : 0;
        glUniform1f(loc(world,"blendFactor"),factor);
        tex(0,screen.tex,linear);
        tex(1,motion ? history.tex : screen.tex,linear);
        glDrawArrays(GL_TRIANGLES,0,3);
        lastMotion=motion ? time : 0;
        if (motion) copyTo(history);
    }
    private static float channel(int c,int shift) { return (c>>shift & 255)/255f; }

    void begin(float physicalRadius) {
        boolean fog=physicalRadius>.01f;
        int down=PERFORMANCE.enabled ? PERFORMANCE.mode("mode")==1 ? 4 : 3 : 2;
        if (fog) {
            int rw=Math.max(1,w/down),rh=Math.max(1,h/down);
            a.fit(rw,rh); b.fit(rw,rh);
            copyTo(a);
            glViewport(0,0,rw,rh);
            glUseProgram(blur);
            for (int i=0;i<2;i++) {
                float offset=physicalRadius*(i==0?.23f:.51f);
                glBindFramebuffer(GL_DRAW_FRAMEBUFFER,i==0?b.fbo:a.fbo);
                glUniform2f(loc(blur,"delta"),offset/w,offset/h);
                tex(0,i==0?a.tex:b.tex,linear);
                glDrawArrays(GL_TRIANGLES,0,3);
            }
        }
        glBindFramebuffer(GL_FRAMEBUFFER,target);
        glViewport(0,0,w,h);
        glUseProgram(ui);
        glUniform2f(loc(ui,"viewport"),w,h);
        glEnable(GL_BLEND);
        glBlendFuncSeparate(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA,GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
        tex(0,atlas.texture,0);
        tex(1,fog?a.tex:atlas.texture,linear);
        sprite(atlas.texture);
    }

    void sprite(int id) { tex(2,id,nearest); }
    void close() {
        a.close(); b.close(); history.close(); screen.close();
        glDeleteTextures(atlas.texture);
        glDeleteFramebuffers(target);
        glDeleteSamplers(nearest); glDeleteSamplers(linear);
        glDeleteProgram(ui); glDeleteProgram(blur); glDeleteProgram(world);
        glDeleteVertexArrays(vao); glDeleteBuffers(buffer);
    }
}
