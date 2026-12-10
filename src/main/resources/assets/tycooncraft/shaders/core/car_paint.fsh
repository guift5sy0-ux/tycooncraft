#version 150

#moj_import <fog.glsl>

// v0.43.76 차체 반사 셰이더 (조각): 보는 각도에 따라 하늘 · 지평선 · 땅 · 구름 · 해가 실제로 비쳐 움직임
// 재질은 텍스처 알파 코드: 255 무광 · 254 도장(클리어코트) · 253 금속 · 252 반광 · 251 렌즈 · 250 미만 유리(반투명)

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

uniform vec3 SkyZenith;
uniform vec3 SkyHorizon;
uniform vec3 GroundColor;
uniform vec3 SunDir;
uniform float SunPower;
uniform vec2 CloudShift;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in vec3 worldPos;
in vec3 worldNormal;
in float skyLight;

out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), u.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), u.x), u.y);
}

// 주변 환경 (반사 방향 r, 거칠기 rough 0..1): 거칠수록 지평선이 번지고 구름이 흐려짐
vec3 environment(vec3 r, float rough) {
    float w = mix(0.012, 0.22, rough);
    float up = smoothstep(-w, w, r.y);
    float h = clamp(r.y, 0.0, 1.0);
    vec3 sky = mix(SkyHorizon, SkyZenith, pow(h, 0.55));
    sky += SkyHorizon * 0.22 * exp(-h * 14.0);                      // 지평선 바로 위 밝은 띠
    // 구름: 하늘 돔에 투영한 잡음 (시간에 따라 흐름)
    vec2 cp = r.xz / max(r.y, 0.06) * 1.6 + CloudShift;
    float c = noise(cp) * 0.65 + noise(cp * 2.3 + 7.1) * 0.35;
    c = smoothstep(0.52, 0.82, c) * smoothstep(0.02, 0.25, r.y) * (1.0 - rough);
    sky = mix(sky, mix(SkyHorizon, vec3(1.0), 0.6) * max(SunPower, 0.25), c * 0.55);
    // 땅: 지평선 바로 아래가 가장 어둡고 (먼 땅) 아래로 갈수록 가까운 땅 색
    float dn = clamp(-r.y, 0.0, 1.0);
    vec3 ground = mix(GroundColor * 0.55, GroundColor, smoothstep(0.0, 0.6, dn));
    return mix(ground, sky, up);
}

void main() {
    vec4 tex = texture(Sampler0, texCoord0);
    vec4 color = tex * vertexColor * ColorModulator;
    if (color.a < 0.1) {
        discard;
    }
    int code = int(tex.a * 255.0 + 0.5);
    if (code >= 255) {                                               // 무광: 바닐라와 똑같이
        fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
        return;
    }
    vec3 n = normalize(worldNormal);
    vec3 v = normalize(worldPos);                                    // 눈 → 면
    if (dot(n, v) > 0.0) n = -n;                                     // 뒷면에서 보면 뒤집음
    vec3 r = reflect(v, n);
    float ndv = clamp(-dot(n, v), 0.0, 1.0);
    float sky = mix(0.18, 1.0, skyLight);                            // 지붕 아래·굴 안에선 반사가 약해짐

    float f0, rough, spow, sstr, metal;
    if (code == 254) { f0 = 0.06; rough = 0.12; spow = 900.0; sstr = 3.2; metal = 0.0; }        // 클리어코트 도장
    else if (code == 253) { f0 = 0.75; rough = 0.05; spow = 400.0; sstr = 2.6; metal = 1.0; }  // 크롬 · 알루미늄
    else if (code == 252) { f0 = 0.035; rough = 0.6; spow = 40.0; sstr = 0.35; metal = 0.0; }  // 반광 (검정 트림 · 가죽)
    else if (code == 251) { f0 = 0.05; rough = 0.0; spow = 700.0; sstr = 2.0; metal = 0.0; }   // 렌즈
    else { f0 = 0.045; rough = 0.0; spow = 1200.0; sstr = 3.0; metal = 0.0; }                 // 유리

    float fres = f0 + (1.0 - f0) * pow(1.0 - ndv, 5.0);
    vec3 env = environment(r, rough) * sky;
    float sun = pow(max(dot(r, SunDir), 0.0), spow) * sstr * SunPower * skyLight;
    float sunWide = pow(max(dot(r, SunDir), 0.0), spow * 0.06) * 0.25 * SunPower * skyLight * (1.0 - rough);

    vec3 base = color.rgb;
    vec3 outc;
    float alpha = color.a;
    if (metal > 0.5) {
        vec3 tint = mix(vec3(1.0), tex.rgb / max(max(tex.r, max(tex.g, tex.b)), 0.01), 0.35);
        float lum = max(vertexColor.r, max(vertexColor.g, vertexColor.b));
        float el = dot(env, vec3(0.3, 0.55, 0.15));
        vec3 envN = mix(env, vec3(el), 0.55);                            // 금속엔 땅의 풀색이 덜 묻게
        outc = envN * tint * mix(0.6, 1.0, fres) * mix(0.65, 1.0, lum) * 0.75 + base * 0.35 + vec3(sun + sunWide);
        alpha = 1.0;
    } else if (code < 250) {                                         // 유리: 비친 만큼 불투명해짐 (미리 곱한 알파로 계산)
        float a0 = clamp(color.a, 0.0, 1.0);
        float k = clamp(fres + sun, 0.0, 1.0);
        alpha = clamp(a0 + (1.0 - a0) * k, 0.05, 1.0);
        vec3 src = base * a0 * (1.0 - fres) + env * fres + vec3(sun);
        outc = src / alpha;
    } else {
        float k = fres * (code == 252 ? 0.7 : 1.0);
        outc = base * (1.0 - k) + env * k + vec3(sun + sunWide);
        alpha = 1.0;
    }
    fragColor = linear_fog(vec4(outc, alpha), vertexDistance, FogStart, FogEnd, FogColor);
}
