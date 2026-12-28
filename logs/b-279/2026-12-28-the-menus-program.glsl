// at 37172.4 ms
#version 300 es

uniform highp vec2 u_skRTFlip;
precision mediump float;
precision mediump sampler2D;
out mediump vec4 sk_FragColor;
uniform highp mat3 umatrix_S1_c0_c0;
uniform highp mat3 umatrix_S1_c1_c0;
uniform highp vec4 ubounds_S1_c1;
uniform mediump vec2 ucoverageInvert_S1_c1;
uniform sampler2D uTextureSampler_0_S0;
uniform sampler2D uTextureSampler_0_S1;
uniform sampler2D uTextureSampler_1_S1;
in highp vec2 vatlasCoord_S0;
in mediump vec4 vcolor_S0;
in highp vec2 vTransformedCoords_4_S0;
void main() {
highp     vec4 sk_FragCoord = vec4(gl_FragCoord.x, u_skRTFlip.x + u_skRTFlip.y * gl_FragCoord.y, gl_FragCoord.z, gl_FragCoord.w);
mediump vec4 outputCoverage_S0 = vec4(1.0);
mediump float atlasCoverage = texture(uTextureSampler_0_S0, vatlasCoord_S0, -0.475).x;
outputCoverage_S0 *= atlasCoverage;
mediump vec4 outputColor_S0 = vcolor_S0;
mediump float _1_coverage = 0.0;
if (all(greaterThan(sk_FragCoord.xy, ubounds_S1_c1.xy)) && all(lessThan(sk_FragCoord.xy, ubounds_S1_c1.zw))) {
_1_coverage = texture(uTextureSampler_1_S1, mat3x2(umatrix_S1_c1_c0) * vec3(sk_FragCoord.xy, 1.0), -0.475).x;
}
_1_coverage = _1_coverage * ucoverageInvert_S1_c1.x + ucoverageInvert_S1_c1.y;
mediump vec4 output_S1 = (outputCoverage_S0 * _1_coverage) * texture(uTextureSampler_0_S1, vTransformedCoords_4_S0, -0.475).x;
{
sk_FragColor = outputColor_S0 * output_S1;
}
}

// ----
#version 300 es

precision mediump float;
precision mediump sampler2D;
uniform highp vec4 sk_RTAdjust;
uniform highp vec2 uatlas_adjust_S0;
uniform highp mat3 umatrix_S1_c0_c0;
in highp vec4 fillBounds;
in mediump vec4 color;
in highp vec4 locations;
out highp vec2 vatlasCoord_S0;
out mediump vec4 vcolor_S0;
out highp vec2 vTransformedCoords_4_S0;
void main() {
highp vec2 unitCoord = vec2(float(gl_VertexID & 1), float(gl_VertexID >> 1));
highp vec2 devCoord = mix(fillBounds.xy, fillBounds.zw, unitCoord);
highp vec2 atlasTopLeft = vec2(abs(locations.x) - 1.0, locations.y);
highp vec2 devTopLeft = locations.zw;
bool transposed = locations.x < 0.0;
highp vec2 atlasCoord = devCoord - devTopLeft;
if (transposed) {
atlasCoord = atlasCoord.yx;
}
atlasCoord += atlasTopLeft;
vatlasCoord_S0 = atlasCoord * uatlas_adjust_S0;
vcolor_S0 = color;
gl_Position = vec4(devCoord, 0.0, 1.0);
{
vTransformedCoords_4_S0 = mat3x2(umatrix_S1_c0_c0) * vec3(devCoord, 1.0);
}
gl_Position = vec4(gl_Position.xy * sk_RTAdjust.xz + gl_Position.ww * sk_RTAdjust.yw, 0.0, gl_Position.w);
}
