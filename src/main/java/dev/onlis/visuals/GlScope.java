package dev.onlis.visuals;

import static org.lwjgl.opengl.GL33C.*;

/** Save and restore all state touched by the overlay, including Minecraft's sampler bindings. */
final class GlScope implements AutoCloseable {
    private final int[] viewport=new int[4], box=new int[4], textures=new int[3], samplers=new int[3];
    private final int draw=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING), read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING);
    private final int program=glGetInteger(GL_CURRENT_PROGRAM), vao=glGetInteger(GL_VERTEX_ARRAY_BINDING),
            buffer=glGetInteger(GL_ARRAY_BUFFER_BINDING), unit=glGetInteger(GL_ACTIVE_TEXTURE);
    private final boolean depth=glIsEnabled(GL_DEPTH_TEST), blend=glIsEnabled(GL_BLEND), cull=glIsEnabled(GL_CULL_FACE),
            scissor=glIsEnabled(GL_SCISSOR_TEST), stencil=glIsEnabled(GL_STENCIL_TEST);
    private final int src=glGetInteger(GL_BLEND_SRC_RGB), dst=glGetInteger(GL_BLEND_DST_RGB),
            sa=glGetInteger(GL_BLEND_SRC_ALPHA), da=glGetInteger(GL_BLEND_DST_ALPHA);
    private final int row=glGetInteger(GL_UNPACK_ROW_LENGTH), skipR=glGetInteger(GL_UNPACK_SKIP_ROWS), skipP=glGetInteger(GL_UNPACK_SKIP_PIXELS);
    private final int[] write=new int[4];

    GlScope() {
        glGetIntegerv(GL_VIEWPORT,viewport);
        glGetIntegerv(GL_SCISSOR_BOX,box);
        glGetIntegerv(GL_COLOR_WRITEMASK,write);
        glColorMask(true,true,true,true);
        glDisable(GL_CULL_FACE);
        glDisable(GL_DEPTH_TEST);
        glDisable(GL_STENCIL_TEST);
        glDisable(GL_SCISSOR_TEST);
        glDisable(GL_BLEND);
        glPixelStorei(GL_UNPACK_ROW_LENGTH,0);
        glPixelStorei(GL_UNPACK_SKIP_PIXELS,0);
        glPixelStorei(GL_UNPACK_SKIP_ROWS,0);
        for (int i=2;i>=0;i--) {
            glActiveTexture(GL_TEXTURE0+i);
            textures[i]=glGetInteger(GL_TEXTURE_BINDING_2D);
            samplers[i]=glGetInteger(GL_SAMPLER_BINDING);
            glBindSampler(i,0);
        }
    }

    private static void restore(int flag, boolean on) {
        if (on) glEnable(flag); else glDisable(flag);
    }
    @Override public void close() {
        for (int i=0;i<3;i++) {
            glActiveTexture(GL_TEXTURE0+i);
            glBindTexture(GL_TEXTURE_2D,textures[i]);
            glBindSampler(i,samplers[i]);
        }
        glActiveTexture(unit);
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER,draw);
        glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
        glUseProgram(program);
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER,buffer);
        glViewport(viewport[0],viewport[1],viewport[2],viewport[3]);
        glScissor(box[0],box[1],box[2],box[3]);
        glBlendFuncSeparate(src,dst,sa,da);
        glColorMask(write[0]!=0,write[1]!=0,write[2]!=0,write[3]!=0);
        glPixelStorei(GL_UNPACK_ROW_LENGTH,row);
        glPixelStorei(GL_UNPACK_SKIP_ROWS,skipR);
        glPixelStorei(GL_UNPACK_SKIP_PIXELS,skipP);
        restore(GL_BLEND,blend); restore(GL_DEPTH_TEST,depth);
        restore(GL_CULL_FACE,cull); restore(GL_SCISSOR_TEST,scissor); restore(GL_STENCIL_TEST,stencil);
    }
}
