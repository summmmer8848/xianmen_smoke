#version 150

uniform sampler2D Sampler0;
uniform vec4 AtlasPlane; // relief span in map units, world-space centre
uniform vec4 AtlasWind;  // x < 0 for art, 0 for plain ground, > 0 for local mist
in vec2 tex;
in vec4 tint;
out vec4 fragColor;

float lattice(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * vec3(.1031, .1030, .0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float cloud(vec2 p) {
    vec2 cell = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(lattice(cell), lattice(cell + vec2(1, 0)), f.x),
               mix(lattice(cell + vec2(0, 1)), lattice(cell + vec2(1, 1)), f.x), f.y);
}

float coverage(vec2 p) {
    return texture(Sampler0, clamp(p, vec2(.001), vec2(.999))).a;
}

void main() {
    vec4 surface = texture(Sampler0, tex);
    fragColor = surface * tint;
    if (AtlasWind.x < -2.5) {
        // Fine striations in projected world units stay fixed under camera motion.
        // Derive their direction from the relief, not from the viewport axes.
        vec2 p = (tex - .5) * AtlasPlane.xy + AtlasPlane.zw;
        vec2 du = vec2(14.0 / AtlasPlane.x, 0.0);
        vec2 dv = vec2(0.0, 14.0 / AtlasPlane.y);
        vec3 l = texture(Sampler0, tex - du).rgb;
        vec3 r = texture(Sampler0, tex + du).rgb;
        vec3 t = texture(Sampler0, tex - dv).rgb;
        vec3 b = texture(Sampler0, tex + dv).rgb;
        vec3 mean = (l + r + t + b) * .25;
        vec3 high = surface.rgb - mean;
        float relief = 1.0 - smoothstep(.39, .69, mean.g);
        float slope = clamp(length(vec2(l.g-r.g, t.g-b.g)) * 2.1, 0.0, 1.0);
        float mask = max(relief * .56, slope * .92);
        vec2 warp = vec2(cloud(p * .013), cloud(p * .019 + 11.7)) - .5;
        vec2 uv = p + 31.0 * warp;
        uv.x += 12.0 * (r.g - l.g) + 4.0 * cloud(p * .091);
        uv.y *= .53;
        uv.x += 6.0 * cloud(uv * .036);
        float vein = abs(cloud(uv * .076) - .5);
        float grain = cloud(uv * .24) - .5;
        float line = .20 - vein + .35 * grain;
        vec3 rgb = surface.rgb + high * (.20 + mask * .61);
        rgb += vec3(1., .90, .69) * mask * (.20 * line + .055 * grain);
        fragColor = vec4(max(rgb, vec3(.042, .114, .134)), surface.a) * tint;
        return;
    }
    if (AtlasWind.x < 0.0) {
        // Keep the ink edge soft on small branches and roofs without dark fringes.
        vec2 dx = dFdx(tex) * .26;
        vec2 dy = dFdy(tex) * .26;
        vec4 a = texture(Sampler0, tex - dx - dy);
        vec4 b = texture(Sampler0, tex - dx + dy);
        vec4 c = texture(Sampler0, tex + dx - dy);
        vec4 d = texture(Sampler0, tex + dx + dy);
        float weight = a.a + b.a + c.a + d.a;
        vec3 rgb = (a.rgb * a.a + b.rgb * b.a + c.rgb * c.a + d.rgb * d.a) / max(weight, .0001);
        float alpha = .25 * weight;
        // The same warm highlights and blue-green shadows as the ground.
        float value = dot(rgb, vec3(.28, .57, .15));
        vec3 glaze = mix(vec3(.054, .160, .177), vec3(.99, .855, .62), value);
        rgb = mix(rgb, glaze, AtlasWind.x < -1.5 ? .23 : .36);
        if (AtlasWind.x < -1.5) {
            fragColor = vec4(rgb, alpha) * tint;
            return;
        }
        // Woodland silhouettes soften into the surveyed slope.
        vec2 p = tex * vec2(textureSize(Sampler0, 0));
        float u = fract(tex.x * 3.0);
        float flank = abs(u - .5) * 2.0;
        if (p.y < 753.0) {
            alpha *= (1.0 - smoothstep(.65, .985, flank)) * (1.0 - smoothstep(643.0, 742.0, p.y));
        } else {
            alpha *= 1.0 - smoothstep(.96, 1.0, flank);
        }
        fragColor = vec4(rgb, alpha) * tint;
        return;
    }
    if (AtlasWind.x == 0.0) return;
    // Feather away the outer part of the local survey as it contracts into the panorama.
    vec2 radius = (tex - .5) * 2.0;
    float fade = 1.0 - smoothstep(.42, .98, dot(radius, radius)) * smoothstep(.0, .32, 1.0 - tint.a);
    fragColor.a *= fade;
    // A coarser mask from the surveyed alpha channel. No noise or animated tint
    // over the clear interior, open paper or the texture's overscan seam.
    vec2 q = min(tex, 1.0 - tex);
    float edge = smoothstep(.048, .096, min(q.x, q.y));
    if (edge <= 0.0) return;
    vec2 stepUV = AtlasWind.x / AtlasPlane.xy;
    vec2 dx = vec2(.62 * stepUV.x, 0.0);
    vec2 dy = vec2(0.0, .41 * stepUV.y);
    float a = coverage(tex + dx);
    float b = coverage(tex - dx);
    float c = coverage(tex + dy);
    float d = coverage(tex - dy);
    float ground = (a + b + c + d + surface.a * 2.0) / 6.0;
    if (ground > .998 || ground < .002) return;

    // Two raised banks cast a cool shadow towards the viewer. The noise is
    // sampled in map coordinates, so the cloud features travel with the terrain.
    vec2 local = (tex - .5) * AtlasPlane.xy;
    vec2 world = (local * .978 + AtlasPlane.zw - AtlasWind.zw) / AtlasWind.x;
    float time = AtlasWind.y;
    vec2 breeze = vec2(11.5 * sin(time * .01), 2.7 * cos(time * .03));
    vec2 p = world * vec2(.72, 1.63) - breeze;
    float fold = cloud(p * .63 + vec2(7.1, -3.0));
    p.y += .73 * fold;
    float roll = cloud(p);
    float curl = cloud(p * 2.45 - breeze * .61 + vec2(5.0, 3.1));
    float wisp = cloud(p * 5.2 - breeze * 1.3);
    float billow = .53 * roll + .24 * curl + .14 * fold + .09 * wisp;
    float low = smoothstep(.17, .74, billow);
    float high = smoothstep(.39, .78, billow);
    float lifted = coverage(tex + stepUV * vec2((curl - .6) * .45, .18 + .34 * roll));
    float base = mix(ground, lifted, .46);
    float rim = smoothstep(.01, .35, base) * (1.0 - smoothstep(.55, .998, base));
    float shadow = smoothstep(.08, .71, ground) * (1.0 - smoothstep(.75, 1.0, ground));
    vec3 under = surface.rgb * (1.0 - shadow * (.055 + .18 * low));
    vec3 light = mix(vec3(.79, .815, .77), vec3(1.0, .975, .89), clamp(.32 + high + (d - c) * .32, 0.0, 1.0));
    float mist = rim * (.06 + .32 * low + .23 * high);
    float alpha = surface.a * (1.0 - mist) + mist;
    vec3 rgb = mix(under * surface.a, light, mist) / max(.0001, alpha);
    fragColor = mix(fragColor, vec4(rgb, alpha * fade) * tint, edge);
}
