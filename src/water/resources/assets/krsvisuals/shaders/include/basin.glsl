// The moving water around the player, made by render/Basin. place = middle of the picture and the surface seen from the camera, 1 when there is one.
uniform sampler2D Moved;

/** Slope x and z, light gathered below (0 on calm water), foam. */
vec4 movedAt(vec4 place, vec3 rel) {
    if (place.w < 0.5 || abs(rel.y - place.z) > 0.6) return vec4(0.0);
    vec2 uv = (rel.xz - place.xy) / 32.0 + 0.5, off = abs(uv - 0.5);
    float far = max(off.x, off.y);
    if (far > 0.495) return vec4(0.0);
    vec4 v = textureLod(Moved, uv, 0.0);
    vec2 s = v.rg * 2.0 - 1.0;
    s *= step(0.006, abs(s));
    return vec4(sign(s) * s * s * 0.8, v.b * 2.0 - 1.004, v.a) * (1.0 - smoothstep(0.42, 0.495, far));
}
