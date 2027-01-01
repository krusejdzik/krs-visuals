// The blocks around the camera, see render/Around.

layout(std140) uniform Around {
    vec4 Stand;  // the camera, counted from the corner of the known blocks; 1 where there is a sky
    vec4 Corner; // where that corner lies in the picture, which goes round
    vec4 Low;    // the part that is known just now and near enough to be shown, counted like Stand
    vec4 High;
};

uniform sampler2D Cells;      // number of the block, light, the empty cube around it: 0 = one block, 4 = the whole section

bool knownAt(vec3 p) { return all(greaterThanEqual(p, Low.xyz)) && all(lessThan(p, High.xyz)); }

ivec4 cellAt(ivec3 c) {
    ivec3 b = (c + ivec3(Corner.xyz + 0.5)) & ivec3(127, 63, 127), s = b >> 4, i = b & 15;
    int n = s.y * 64 + s.z * 8 + s.x;
    return ivec4(texelFetch(Cells, ivec2((n & 15) * 64 + (i.y & 3) * 16 + i.x, (n >> 4) * 64 + (i.y >> 2) * 16 + i.z), 0) * 255.0 + 0.5);
}
