#version 330
#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;
out vec4 fragColor;

float distSquared(float encoded, float scale, float y) {
    float x = round((1.0 - encoded) * scale);
    return x * x + y * y;
}

void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    float center = texelFetch(Sampler0, p, 0).r;
    if (center >= 1.0) discard;

    float radius = ModelOffset.x;
    float scale = radius + 2.0;
    float nearest = distSquared(center, scale, 0.0);
    int last = textureSize(Sampler0, 0).y - 1;
    int reach = int(ceil(radius + 0.5));
    for (int i = 1; i <= reach && float(i * i) < nearest; ++i) {
        ivec2 a = ivec2(p.x, max(0, p.y - i));
        ivec2 b = ivec2(p.x, min(last, p.y + i));
        float row = max(texelFetch(Sampler0, a, 0).r, texelFetch(Sampler0, b, 0).r);
        nearest = min(nearest, distSquared(row, scale, float(i)));
    }
    // A Euclidean radius gives the same thickness along diagonals and rounded pixel corners.
    float coverage = 1.0 - smoothstep(radius, radius + 1.0, sqrt(nearest));
    if (coverage <= 0.0) discard;
    fragColor = vec4(ColorModulator.rgb, ColorModulator.a * coverage);
}
