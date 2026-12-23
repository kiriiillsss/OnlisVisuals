#version 330
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
out vec4 tint;

void main() {
    gl_Position = ProjMat * vec4(Position, 1.0);
    tint = Color;
}
