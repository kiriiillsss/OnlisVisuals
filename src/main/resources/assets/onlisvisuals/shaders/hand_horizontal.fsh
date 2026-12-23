#version 330
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
out vec4 fragColor;

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    // Encode pixel distance to the nearest opaque texel in the row. Zero means no coverage.
    if (texelFetch(Sampler0, p, 0).r > 0.5) {
        fragColor = vec4(1.0);
        return;
    }
    int last = textureSize(Sampler0, 0).x - 1;
    float radius = ModelOffset.x;
    int reach = int(ceil(radius + 0.5));
    for (int i = 1; i <= reach; ++i) {
        ivec2 a = ivec2(max(0, p.x - i), p.y);
        ivec2 b = ivec2(min(last, p.x + i), p.y);
        if (max(texelFetch(Sampler0, a, 0).r, texelFetch(Sampler0, b, 0).r) > 0.5) {
            fragColor = vec4(1.0 - float(i) / (radius + 2.0));
            return;
        }
    }
    fragColor = vec4(0.0);
}
