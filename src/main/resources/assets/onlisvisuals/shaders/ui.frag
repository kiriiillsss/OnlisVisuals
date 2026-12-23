#version 330 core
in vec2 uv;
flat in vec2 size;
flat in vec4 info;
flat in vec4 coords;
flat in vec4 colors[4];
uniform vec2 viewport;
uniform sampler2D atlas;
uniform sampler2D backdrop;
uniform sampler2D sprite;
out vec4 frag;

float roundedBox(vec2 point, vec2 halfSize, float r) {
    vec2 d = abs(point) - halfSize + r;
    return min(max(d.x,d.y),0.0) + length(max(d,0.0)) - r;
}
void main() {
    int kind = int(info.y);
    vec2 v = clamp(uv, 0.0, 1.0);
    vec4 c = mix(mix(colors[0],colors[1],v.x), mix(colors[3],colors[2],v.x),v.y);
    float d = roundedBox((uv - 0.5)*size, size * 0.5, info.x);
    if (kind == 3) {
        vec2 p = uv * size - coords.xy;
        vec2 ab = coords.zw - coords.xy;
        d = length(p - ab*clamp(dot(p,ab)/max(dot(ab,ab),0.0001),0.0,1.0)) - info.z;
    }
    float mask = 1.0-smoothstep(-0.65,0.65,d);
    if (kind == 1) {
        float t = max(0.0,d)/info.z;
        mask = exp(-t*t*1.35);
    } else if (kind == 2) {
        vec3 behind = texture(backdrop, gl_FragCoord.xy / viewport).rgb;
        c = vec4(mix(behind, c.rgb, c.a),1.0);
    } else if (kind == 4) {
        c.a *= texture(atlas, coords.xy + uv * coords.zw).r;
    } else if (kind == 5) {
        c *= texture(sprite, coords.xy + clamp(uv,0.001,0.999)*coords.zw);
    }
    frag = vec4(c.rgb, c.a * info.w * mask);
}
