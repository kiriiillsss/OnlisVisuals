#version 330 core
in vec2 uv;
uniform sampler2D source;
uniform sampler2D history;
uniform vec3 light;
uniform vec4 tint;
uniform float saturation;
uniform float blendFactor;
uniform float gradient;
out vec4 frag;
void main() {
    vec3 c = texture(source,uv).rgb;
    float lum = dot(c,vec3(0.2126,0.7152,0.0722));
    c = mix(vec3(lum), c, saturation);
    c += (1.0-c) * light * mix(1.0,0.25+uv.y*1.25,gradient);
    c = mix(c, c*tint.rgb*1.18 + tint.rgb*0.07, tint.a);
    if (blendFactor>0.0) c = mix(c,texture(history,uv).rgb,blendFactor);
    frag = vec4(c,1.0);
}
