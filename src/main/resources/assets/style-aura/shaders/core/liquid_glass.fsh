#version 150

// Liquid Glass v2: морозное стекло карточки меню.
// SDF-скругление с 1px AA, преломление выборки фона к центру у краёв (t^2),
// poisson-размытие фона, слабый тинт, блик по контуру, внутренняя тень, верхний градиент.

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform vec2 ScreenSize;
uniform vec2 RectPos;
uniform vec2 RectSize;
uniform float GuiScale;
uniform float CornerRadius;
uniform float EdgeWidth;
uniform float Distortion;
uniform float BlurRadius;
uniform vec4 TintColor;
uniform float Opacity;
uniform float Highlight;
uniform float InnerShadow;

in vec2 vGuiPos;

out vec4 fragColor;

vec3 blurBackdrop(vec2 uv) {
	vec2 px = vec2(BlurRadius) / ScreenSize;
	vec3 c = texture(Sampler0, uv).rgb;
	c += texture(Sampler0, uv + vec2(-0.94201624, -0.39906280) * px).rgb;
	c += texture(Sampler0, uv + vec2( 0.94558609, -0.28308318) * px).rgb;
	c += texture(Sampler0, uv + vec2(-0.06474831,  0.90709626) * px).rgb;
	c += texture(Sampler0, uv + vec2( 0.34091538,  0.93910833) * px).rgb;
	c += texture(Sampler0, uv + vec2(-0.30368204,  0.57333754) * px).rgb;
	c += texture(Sampler0, uv + vec2( 0.01406520, -0.19272237) * px).rgb;
	c += texture(Sampler0, uv + vec2(-0.39124816, -0.77088928) * px).rgb;
	c += texture(Sampler0, uv + vec2(-0.59788554, -0.44428410) * px).rgb;
	c += texture(Sampler0, uv + vec2( 0.21411779,  0.40652720) * px).rgb;
	c += texture(Sampler0, uv + vec2( 0.52294034, -0.87235780) * px).rgb;
	c += texture(Sampler0, uv + vec2(-0.16614519,  0.11867742) * px).rgb;
	c += texture(Sampler0, uv + vec2( 0.75000000,  0.55000000) * px).rgb;
	return c / 13.0;
}

float roundedBoxSdf(vec2 p, vec2 halfSize, float radius) {
	vec2 q = abs(p) - (halfSize - vec2(radius));
	return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

void main() {
	vec2 fbPos = vGuiPos * GuiScale;
	vec2 halfSize = RectSize * 0.5;
	vec2 center = RectPos + halfSize;
	vec2 local = fbPos - center;
	float sdf = roundedBoxSdf(local, halfSize, CornerRadius);
	float coverage = 1.0 - smoothstep(-0.5, 0.5, sdf);
	if (coverage <= 0.001) {
		discard;
	}

	// UV фона: текстура framebuffer перевёрнута по Y относительно GUI.
	vec2 uv = fbPos / ScreenSize;
	uv.y = 1.0 - uv.y;

	float distInside = -sdf;
	float edgeW = max(EdgeWidth, 1.0);
	float t = clamp(1.0 - distInside / edgeW, 0.0, 1.0);

	// Рефракция: у краёв выборка тянется к центру карточки (преломление линзы), сила — t^2.
	float bend = t * t;
	vec2 toCenter = center - fbPos;
	float centerLen = max(length(toCenter), 1.0);
	vec2 shiftPx = (toCenter / centerLen) * (bend * Distortion * edgeW * 1.1);
	vec2 sampleUv = uv + vec2(shiftPx.x, -shiftPx.y) / ScreenSize;

	vec3 blurred = blurBackdrop(sampleUv);

	// Тинт слабый: стекло читается за счёт размытия, а не заливки.
	float opacity = clamp(Opacity, 0.0, 1.0);
	float tintMix = opacity * 0.5;
	vec3 col = mix(blurred, TintColor.rgb, tintMix);

	// Френель-подобное осветление у контура.
	float fresnel = pow(t, 2.0) * 0.10 * clamp(Highlight, 0.0, 1.0) * 1.6;
	col += vec3(fresnel);

	// Внутренняя тень у краёв.
	float inner = (1.0 - smoothstep(0.0, edgeW * 1.1, distInside)) * clamp(InnerShadow, 0.0, 1.0);
	col *= (1.0 - inner * 0.22);

	// Верхний градиентный блик мягко светлит верх карточки.
	float vT = clamp((fbPos.y - RectPos.y) / max(RectSize.y, 1.0), 0.0, 1.0);
	float topGlow = pow(1.0 - vT, 2.0) * clamp(Highlight, 0.0, 1.0) * 0.07;
	col += vec3(topGlow);

	// Тонкий блик по самому контуру (~1.5px): сверху ярче, снизу слабее.
	float band = 1.0 - smoothstep(0.0, 1.5, distInside);
	float hf = mix(1.6, 0.6, vT);
	col += vec3(1.0) * band * clamp(Highlight, 0.0, 1.0) * hf * 0.35;

	// Тонкая рамка по контуру цветом тинта — видна при любой прозрачности стекла.
	float borderBand = 1.0 - smoothstep(0.0, 1.5, distInside);
	vec3 borderColor = mix(TintColor.rgb, vec3(1.0), 0.18);
	col = mix(col, borderColor, borderBand * 0.85);

	// Честная альфа: при Opacity=0 стекло почти прозрачно, при 1 — плотное, но не монолит.
	float alpha = clamp(0.15 + opacity * 0.55, 0.0, 0.85) * coverage * TintColor.a;
	alpha = max(alpha, coverage * borderBand * 0.9 * TintColor.a);
	fragColor = vec4(clamp(col, 0.0, 1.0), alpha) * ColorModulator;
}
