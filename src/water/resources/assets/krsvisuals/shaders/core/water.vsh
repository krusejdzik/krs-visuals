#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <minecraft:fog.glsl>
#moj_import <krsvisuals:water.glsl>

uniform sampler2D Light;
uniform sampler2D Kinds; // under the kinds of blocks: the water of the biomes, four blocks a point

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV2;
in vec3 Normal;

out vec3 rel;    // from the camera, world axes
out vec2 ground; // world x and z, repeats after 512 blocks
out vec4 body; // colour of deep water and its clearness
out vec3 lit;
out vec2 pic;
out float open;  // sky above
out float lift;
out float far;
flat out int kind; // 0 still, 1 flowing, 2 side, 3 waterfall

/** Smooth between the points, so that a clear river runs into a brown swamp without a line. */
vec4 shadeAt(vec2 p) {
    p = p / 4.0 + 0.55 * sin(p.yx * 0.31 + sin(p * 0.17));
    ivec2 i = ivec2(floor(p));
    vec2 f = p - vec2(i) - 0.5, a = 0.5 * (0.5 - f) * (0.5 - f), b = 0.75 - f * f, c = 0.5 * (0.5 + f) * (0.5 + f);
    vec4 sum = vec4(0.0);
    for (int z = 0; z < 3; z++) for (int x = 0; x < 3; x++)
        sum += texelFetch(Kinds, ((i + ivec2(x, z) - 1) & 63) + ivec2(0, 16), 0) * (x == 0 ? a.x : x == 1 ? b.x : c.x) * (z == 0 ? a.y : z == 1 ? b.y : c.y);
    return sum * vec4(0.5, 0.5, 0.5, 2.0);
}

void main() {
    kind = int(Normal.x * 127.0 / 40.0 + 0.5);
    rel = Position + Shift.xyz;
    ground = Position.xz + Place.xy;
    float dist = length(rel.xz);
    lift = Normal.y * Place.z * (1.0 - smoothstep(38.0, 52.0, dist));
    // never over the edge of the block it stands in
    rel.y += clamp(swell(ground, Shift.w).x * 0.075 * lift, -0.16, 0.10);
    body = vec4(mix(vec3(0.055, 0.215, 0.245), Color.rgb * vec3(0.24, 0.34, 0.32), 0.40), 1.0);
    // far away only the colour the game gives the water is known
    float near = 1.0 - smoothstep(72.0, 100.0, max(abs(rel.x), abs(rel.z)));
    if (More.x > 0.5 && near > 0.0) body = mix(body, shadeAt(ground), near);
    pic = UV0;
    vec2 lamp = clamp(vec2(UV2) / 256.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0));
    lit = textureLod(Light, lamp, 0.0).rgb;
    open = float(UV2.y) / 240.0;
    far = fog_cylindrical_distance(rel);
    gl_Position = ProjMat * ModelViewMat * vec4(rel, 1.0);
}
