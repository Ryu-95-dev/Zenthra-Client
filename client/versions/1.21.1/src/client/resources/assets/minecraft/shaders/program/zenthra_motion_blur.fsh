#version 150

uniform sampler2D DiffuseSampler;
uniform sampler2D BeforeSampler;
uniform float Keep;

in vec2 texCoord;

out vec4 fragColor;

void main() {
    vec4 before = texture(BeforeSampler, texCoord);
    fragColor = vec4(mix(texture(DiffuseSampler, texCoord).rgb, before.rgb, Keep * before.a), 1.0);
}
