shader_type canvas_item;
render_mode unshaded;

uniform sampler2D color_atlas : filter_nearest, repeat_disable;
uniform sampler2D flow_atlas : filter_linear, repeat_disable;
uniform bool use_flow = false;
uniform vec2 from_cell = vec2(0.0);
uniform vec2 to_cell = vec2(0.0);
uniform vec2 cell_pixels = vec2(192.0, 320.0);
uniform float blend_amount : hint_range(0.0, 1.0) = 0.0;

vec2 sheet_uv(vec2 uv, vec2 cell) {
    return (clamp(uv, vec2(0.001), vec2(0.999)) + cell) / 6.0;
}

vec4 sample_cell(vec2 uv, vec2 cell) {
    if (uv.x < 0.0 || uv.y < 0.0 || uv.x >= 1.0 || uv.y >= 1.0) {
        return vec4(0.0);
    }
    return texture(color_atlas, sheet_uv(uv, cell));
}

void fragment() {
    float t = blend_amount;
    vec2 a_uv = UV;
    vec2 b_uv = UV;
    if (use_flow && t > 0.0 && t < 1.0) {
        vec4 forward_data = texture(flow_atlas, sheet_uv(UV, from_cell));
        vec4 backward_data = texture(flow_atlas, sheet_uv(UV, to_cell));
        vec2 forward = (forward_data.rg * 255.0 - 128.0) / 3.5 / cell_pixels;
        vec2 backward = (backward_data.ba * 255.0 - 128.0) / 3.5 / cell_pixels;
        a_uv -= t * forward;
        b_uv -= (1.0 - t) * backward;
    }
    vec4 a = sample_cell(a_uv, from_cell);
    vec4 b = sample_cell(b_uv, to_cell);
    // Alpha-aware blending keeps transparent edges from darkening.
    float alpha = mix(a.a, b.a, t);
    vec3 rgb = mix(a.rgb * a.a, b.rgb * b.a, t) / max(alpha, 0.0001);
    COLOR = vec4(rgb, alpha);
}
