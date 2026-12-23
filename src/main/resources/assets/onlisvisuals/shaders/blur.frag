#version 330 core
in vec2 uv;
uniform vec2 delta;
uniform sampler2D source;
out vec4 frag;
void main() {
    vec2 d = delta;
    vec2 e = vec2(d.x,-d.y);
    frag = (texture(source,uv+d)+texture(source,uv-d)+texture(source,uv+e)+texture(source,uv-e))*0.25;
}
