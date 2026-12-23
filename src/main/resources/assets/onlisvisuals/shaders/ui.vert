#version 330 core
layout(location=0) in vec4 rect;
layout(location=1) in vec4 parameters;
layout(location=2) in vec4 coordinates;
layout(location=3) in vec4 tl;
layout(location=4) in vec4 tr;
layout(location=5) in vec4 br;
layout(location=6) in vec4 bl;

uniform vec2 viewport;
out vec2 uv;
flat out vec2 size;
flat out vec4 info;
flat out vec4 coords;
flat out vec4 colors[4];

void main() {
    vec2 corner = vec2(gl_VertexID & 1, (gl_VertexID >> 1) & 1);
    float margin = parameters.y == 1.0 ? 2.5 * parameters.z : 1.0;
    vec2 p = corner * (rect.zw + 2.0 * margin) - margin;
    uv = p / rect.zw;
    size = rect.zw;
    info = parameters;
    coords = coordinates;
    colors[0] = tl;
    colors[1] = tr;
    colors[2] = br;
    colors[3] = bl;
    gl_Position = vec4((rect.xy + p) / viewport * vec2(2.0,-2.0) + vec2(-1,1), 0, 1);
}
