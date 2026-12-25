#version 150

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

vec3 sampleBackdrop(vec2 uv) {
	return texture(Sampler0, uv).rgb;
}

// Фиксированный poisson-диск на 13 сэмплов (константные смещения, без массивов).
vec3 blurBackdrop(vec2 uv) {
	vec2 px = vec2(BlurRadius) / ScreenSize;
	vec3 c = sampleBackdrop(uv);
	c += sampleBackdrop(uv + vec2(-0.94201624, -0.39906280) * px);
	c += sampleBackdrop(uv + vec2( 0.94558609, -0.28308318) * px);
	c += sampleBackdrop(uv + vec2(-0.06474831,  0.90709626) * px);
	c += sampleBackdrop(uv + vec2( 0.34091538,  0.93910833) * px);
	c += sampleBackdrop(uv + vec2(-0.30368204,  0.57333754) * px);
	c += sampleBackdrop(uv + vec2( 0.01406520, -0.19272237) * px);
	c += sampleBackdrop(uv + vec2(-0.39124816, -0.77088928) * px);
	c += sampleBackdrop(uv + vec2(-0.59788554, -0.44428410) * px);
	c += sampleBackdrop(uv + vec2( 0.21411779,  0.40652720) * px);
	c += sampleBackdrop(uv + vec2( 0.52294034, -0.87235780) * px);
	c += sampleBackdrop(uv + vec2(-0.16614519,  0.11867742) * px);
	c += sampleBackdrop(uv + vec2( 0.75,          0.55       ) * px);
	return c / 13.0;
}

float roundedBoxSdf(vec2 p, vec2 halfSize, float radius) {
	vec2 q = abs(p) - (halfSize - vec2(radius));
	return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

void main() {
	// Всё — в пикселях framebuffer; GuiScale переводит GUI-координаты вершин.
	vec2 fbPos = vGuiPos * GuiScale;
	vec2 halfSize = RectSize * 0.5;
	vec2 center = RectPos + halfSize;
	vec2 local = fbPos - center;
	float sdf = roundedBoxSdf(local, halfSize, CornerRadius);
	float coverage = 1.0 - smoothstep(-0.5, 0.5, sdf);
	if (coverage <= 0.0) {
		discard;
	}

	vec2 uv = fbPos / ScreenSize;
	uv.y = 1.0 - uv.y;

	// Преломление у краёв: выборка сдвигается к центру панели,
	// сила квадратично растёт от внутренней границы EdgeWidth к контуру.
	float distInside = -sdf;
	float t = clamp(1.0 - distInside / max(EdgeWidth, 1.0), 0.0, 1.0);
	float bend = t * t;
	vec2 toCenter = center - fbPos;
	float centerLen = max(length(toCenter), 1.0);
	vec2 shiftPx = (toCenter / centerLen) * (bend * Distortion * EdgeWidth * 0.6);
	vec2 sampleUv = uv + vec2(shiftPx.x, -shiftPx.y) / ScreenSize;

	vec3 blurred = blurBackdrop(sampleUv);
	vec3 col = mix(blurred, TintColor.rgb, clamp(Opacity, 0.0, 1.0) * 0.9);

	// Лёгкое осветление линзы у краёв.
	float edgeGlow = (1.0 - smoothstep(0.0, max(EdgeWidth, 1.0), distInside)) * 0.10;
	col += vec3(edgeGlow);

	// Внутренняя тень: затемнение у внутренней стороны контура карточки.
	float inner = (1.0 - smoothstep(0.0, max(EdgeWidth, 1.0) * 1.4, distInside)) * clamp(InnerShadow, 0.0, 1.0);
	col *= (1.0 - inner * 0.38);

	// Верхний градиентный блик: мягкое осветление верхней части карточки.
	float vTop = clamp((fbPos.y - RectPos.y) / max(RectSize.y, 1.0), 0.0, 1.0);
	float topFade = pow(1.0 - vTop, 2.0);
	col += vec3(1.0) * topFade * Highlight * 0.10;

	// Тонкий светлый блик по контуру (~1.5px): сверху ярче, снизу слабее.
	float band = 1.0 - smoothstep(0.0, 1.5, distInside);
	float vT = clamp((fbPos.y - RectPos.y) / max(RectSize.y, 1.0), 0.0, 1.0);
	float hf = mix(1.6, 0.6, vT);
	col += vec3(1.0) * band * Highlight * hf * 0.55;

	float alpha = coverage * clamp(0.35 + Opacity * 1.2, 0.0, 0.92) * TintColor.a;
	fragColor = vec4(clamp(col, 0.0, 1.0), alpha) * ColorModulator;
}
