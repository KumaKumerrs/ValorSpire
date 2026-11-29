shader_type canvas_item;
render_mode unshaded;
uniform sampler2D color_atlas : filter_nearest, repeat_disable;
uniform sampler2D walk_atlas : filter_nearest, repeat_disable;
uniform bool walk_mode = false;
uniform vec2 walk_cell = vec2(0.0);
uniform vec3 idle_pose = vec3(0.0);
float bell(float x, float c, float w) {
    float t = (x - c) / w;
    return exp(-t * t);
}
void fragment() {
    vec2 cell_size = vec2(192.0, 320.0);
    vec2 half_pixel = vec2(0.5) / cell_size;
    if (walk_mode) {
        vec2 p = clamp(UV, half_pixel, vec2(1.0) - half_pixel);
        COLOR = texture(walk_atlas, (p + walk_cell) / vec2(6.0, 8.0));
    } else {
        vec2 pixel = UV * cell_size;
        float x = pixel.x;
        float y = pixel.y;
        float pin = 1.0 - smoothstep(195.0, 267.0, y);
        float torso = bell(y, 119.0, 42.0);
        float waist = bell(y, 165.0, 55.0);
        float shoulder = bell(y, 95.0, 45.0);
        float hair = clamp((88.0 - x) / 62.0, 0.0, 1.0) * bell(y, 125.0, 70.0);
        float sleeve = bell(x, 88.0, 22.0) * bell(y, 147.0, 35.0);
        float dx = idle_pose.x * 0.018 * (x - 116.0) * torso + idle_pose.y * (7.0 * waist - 2.5 * shoulder - 2.0 * sleeve) + idle_pose.z * 2.8 * hair;
        float dy = -idle_pose.x * (2.1 * torso + 0.6 * shoulder) + idle_pose.y * 0.025 * (x - 116.0) * waist + idle_pose.z * 0.6 * hair;
        vec2 p = (pixel - vec2(dx, dy) * pin) / cell_size;
        if (p.x < 0.0 || p.y < 0.0 || p.x >= 1.0 || p.y >= 1.0) {
            COLOR = vec4(0.0);
        } else {
            COLOR = texture(color_atlas, clamp(p, half_pixel, vec2(1.0) - half_pixel) / vec2(6.0, 10.0));
        }
    }
}
