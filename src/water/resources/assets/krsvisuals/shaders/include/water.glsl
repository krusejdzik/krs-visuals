// Shared by the surface of the water. The numbers come from render/Water.

layout(std140) uniform Water {
    vec4 Shift;  // the corner of the meshes seen from the camera, time
    vec4 Place;  // the same corner in the world (repeats after 512 blocks), size of the waves, clearness
    vec4 Sun;    // direction, strength
    vec4 State;  // rain, storm, reflections, rings of the rain
    vec4 Look;   // bending of light, light on the bottom, camera under water, light quality
    vec4 SunPlace;   // see sun.glsl
    vec4 BasinPlace; // see basin.glsl
    vec4 More;   // water of the biome
};

/** Long waves that lift the surface: height, slope in x and z. Whole numbers of waves over 512 blocks. */
vec3 swell(vec2 p, float t) {
    const float W = 6.2831853 / 512.0;
    vec4 a = W * vec4(dot(p, vec2(31, 14)), dot(p, vec2(-22, 48)), dot(p, vec2(66, 41)), dot(p, vec2(-70, -83))) + t * vec4(1.15, 1.45, 1.75, 2.05);
    vec4 s = sin(a) * vec4(0.40, 0.30, 0.18, 0.12), c = cos(a) * vec4(0.40, 0.30, 0.18, 0.12) * W;
    return vec3(s.x + s.y + s.z + s.w, dot(c, vec4(31, -22, 66, -70)), dot(c, vec4(14, 48, 41, -83)));
}
