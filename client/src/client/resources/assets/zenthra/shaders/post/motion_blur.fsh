#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;
uniform sampler2D BeforeSampler;

${varying}in vec2 texCoord;

layout(std140) uniform BlurConfig {
    float Keep;
};

${varying}out vec4 fragColor;

void main() {
    vec4 before = texture(BeforeSampler, texCoord);
    fragColor = vec4(mix(texture(InSampler, texCoord).rgb, before.rgb, Keep * before.a), 1.0);
}
