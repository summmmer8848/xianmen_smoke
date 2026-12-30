#version 150

in vec2 tex;
in vec4 tint;
out vec4 fragColor;

void main() {
    // The billboard carries age in red and the stroke index / 2 in green.
    vec2 p = tex * 2.0 - 1.0;
    float t = tint.r;
    bool stab = tint.g > 0.75;
    float r = length(p);
    float angle = atan(p.y, p.x + 0.00001);
    float spread = 1.0 - (1.0-t)*(1.0-t);
    float radius = 0.10 + 0.73 * spread;
    float width = max(fwidth(r),0.006);
    float band = abs(r-radius);
    float ring = 1.0-smoothstep(0.004,0.024+width,band);
    ring *= 0.28 + 0.18*cos(6.0*angle+4.0*t);
    float haze = exp(-band*19.0)*0.18 + exp(-5.0*r);

    vec2 axis = normalize(vec2(1.0,tint.g < 0.25 ? 0.64 : -0.64));
    vec2 q = vec2(dot(axis,p),dot(vec2(-axis.y,axis.x),p));
    float gap = abs(q.y-0.28*q.x*q.x);
    float cut = (1.0-smoothstep(0.0,0.038+width,gap)) *
                (1.0-smoothstep(0.26,0.90,abs(q.x)));
    float spoke = pow(abs(cos(angle*7.0)),32.0);
    float rays = spoke*(1.0-smoothstep(0.12,0.95,r)) *
                 (0.64+0.36*cos(9.0*angle));
    float flash = (stab ? rays : cut) + exp(-r*r*68.0)*(1.0-t);
    vec3 jade = vec3(0.03,0.76,0.72);
    vec3 light = vec3(0.18,1.0,0.91);
    vec3 rgb = mix(jade,light,smoothstep(0.02,0.52,flash));
    rgb = mix(rgb,vec3(0.64,1.0,0.96),smoothstep(0.54,1.1,flash));
    // Straight alpha, matching Lumen's frame-over-surface blend.
    float alpha = clamp(haze+ring+flash*1.7,0.0,1.0);
    alpha *= (1.0-smoothstep(0.86,1.0,r))*(1.0-smoothstep(0.12,1.0,t))*tint.a;
    fragColor = vec4(rgb,alpha);
}
