shader_type canvas_item;
render_mode unshaded;
uniform sampler2D color_atlas : filter_nearest, repeat_disable;
uniform vec2 from_cell = vec2(0.0);
uniform vec2 to_cell = vec2(0.0);
uniform float blend_amount : hint_range(0.0, 1.0) = 0.0;
vec2 sheet_uv(vec2 uv, vec2 cell) {
    return (clamp(uv, vec2(0.003), vec2(0.997)) + cell) / vec2(6.0, 10.0);
}
void fragment() {
    vec4 a = texture(color_atlas, sheet_uv(UV, from_cell));
    vec4 b = texture(color_atlas, sheet_uv(UV, to_cell));
    float alpha = mix(a.a, b.a, blend_amount);
    vec3 rgb = mix(a.rgb * a.a, b.rgb * b.a, blend_amount) / max(alpha, 0.0001);
    COLOR = vec4(rgb, alpha);
}
