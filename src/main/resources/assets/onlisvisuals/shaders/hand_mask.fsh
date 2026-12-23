#version 330

uniform sampler2D Sampler0;
in vec2 uv;
out vec4 fragColor;

void main() {
    // Match Minecraft's item cutout threshold. Discard preserves the union of all faces.
    if (texture(Sampler0, uv).a < 0.1) discard;
    fragColor = vec4(1.0);
}
