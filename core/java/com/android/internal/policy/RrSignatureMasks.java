/*
 * SPDX-FileCopyrightText: The Resurrected Remix Project
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.internal.policy;

import static com.android.internal.policy.RrAnimationStyle.FLATLINE;
import static com.android.internal.policy.RrAnimationStyle.HEARTBEAT_SHOCKWAVE;
import static com.android.internal.policy.RrAnimationStyle.HORN_SPLIT;
import static com.android.internal.policy.RrAnimationStyle.KANGBOW;
import static com.android.internal.policy.RrAnimationStyle.KANG_CROWN;
import static com.android.internal.policy.RrAnimationStyle.MANE_WAVE;
import static com.android.internal.policy.RrAnimationStyle.NEURAL_SURGE;
import static com.android.internal.policy.RrAnimationStyle.PHOENIX;
import static com.android.internal.policy.RrAnimationStyle.PULSE_COLLAPSE;
import static com.android.internal.policy.RrAnimationStyle.QUANTUM_STITCH;
import static com.android.internal.policy.RrAnimationStyle.REAL_DARK;
import static com.android.internal.policy.RrAnimationStyle.RESURRECTION;
import static com.android.internal.policy.RrAnimationStyle.RESURRECTION_RIFT;
import static com.android.internal.policy.RrAnimationStyle.RR_ECLIPSE;
import static com.android.internal.policy.RrAnimationStyle.RR_OVERDRIVE;
import static com.android.internal.policy.RrAnimationStyle.SIDEBAR_STACK;
import static com.android.internal.policy.RrAnimationStyle.SINGULARITY;
import static com.android.internal.policy.RrAnimationStyle.SLIM_PIE;
import static com.android.internal.policy.RrAnimationStyle.SLIM_RIBBON;
import static com.android.internal.policy.RrAnimationStyle.STARDUST_SPIRAL;
import static com.android.internal.policy.RrAnimationStyle.UNICORN_DUST;
import static com.android.internal.policy.RrAnimationStyle.UNICORN_GATE;
import static com.android.internal.policy.RrAnimationStyle.UNICORN_RUSH;

import android.graphics.RuntimeShader;

/** The original signature effects, adapted to the shared QPR0 mask lifecycle. */
final class RrSignatureMasks {
    private RrSignatureMasks() {}

    // Both surfaces and views supply the same page, source dimensions and visibility.
    private static final String SIGNATURE_START =
            "uniform shader page; "
            + "uniform float2 size; "
            + "uniform float visibility; "
            + "layout(color) uniform half4 accent; "
            + "float bell(float v) { return exp(-v*v); } "
            + "float grain(float x) { "
            + "    float3 b = fract(float3(x)*.1031); "
            + "    b += dot(b,b.yzx+33.33); "
            + "    return fract((b.x+b.y)*b.z); "
            + "} "
            + "float2 seedPair(float2 a) { "
            + "    float3 b = fract(a.xyx*float3(.1031,.1030,.0973)); "
            + "    b += dot(b,b.yzx+33.33); "
            + "    return fract((b.xx+b.yz)*b.zy); "
            + "} "
            + "float fieldAt(float2 x) { "
            + "    float2 i = floor(x), f = fract(x); "
            + "    f = f*f*(3.-2.*f); "
            + "    float a = mix(seedPair(i).x,seedPair(i+float2(1.,0.)).x,f.x); "
            + "    float b = mix(seedPair(i+float2(0.,1.)).x,seedPair(i+1.).x,f.x); "
            + "    return mix(a,b,f.y); "
            + "} "
            + "float jag(float x) { return mix(grain(floor(x)),grain(floor(x)+1.),fract(x)); } "
            + "float sparks(float2 p) { "
            + "    float2 id = floor(p); "
            + "    float r = grain(id.x+71.*id.y); "
            + "    float2 u = fract(p)-.14-.72*float2(r,grain(id.y+37.*id.x)); "
            + "    return smoothstep(.7,.96,r)*bell(length(u*float2(1.,.56))/.052); "
            + "} "
            + "float peak(float x,float c,float w) { return max(0.,1.-abs(x-c)/w); } "
            + "float beat(float x) { "
            + "    return -.11*peak(x,.22,.04)+.16*peak(x,.39,.04)-peak(x,.465,.05) "
            + "            +.6*peak(x,.54,.035)-.13*peak(x,.69,.08); "
            + "} "
            + "half4 main(float2 xy) { "
            + "    if (visibility <= 0.) return half4(0.); "
            + "    if (visibility >= 1.) return page.eval(xy); "
            + "    float t = visibility; "
            + "    float2 p = xy-.5*size; "
            + "    float unit = min(size.x,size.y); "
            + "    float k = unit/448.; "
            + "    float on = smoothstep(0.,.1,t)*(1.-smoothstep(.85,1.,t)); "
            + "    half3 tint = accent.rgb; "
            + "    half3 hot = mix(tint,half3(1.),half(.68)); ";
    private static final String SIGNATURE_END =
            "    half3 rgb = min(half3(1.),layer.rgb+light); "
            + "    return half4(rgb,max(layer.a,max(rgb.r,max(rgb.g,rgb.b)))); "
            + "} ";

    private static final String RESURRECTION_RIFT_MASK = SIGNATURE_START
            + "    float y = p.y/k; "
            + "    float openT = smoothstep(.14,1.,t); "
            + "    float tear = 55.*(jag(y/112.)-.5)+23.*(jag(y/32.)-.5) "
            + "            +8.*(jag(y/8.)-.5)+2.5*(jag(y/2.)-.5); "
            + "    float x = abs(p.x-(k*tear+.075*p.y)*(1.-openT)); "
            + "    float edge = (x-size.x*.83*openT*(1.-.30*pow(abs(p.y*2./size.y),1.8)))/k; "
            + "    float sweep = smoothstep(-6.,22.,(.59*size.y*smoothstep(0.,.34,t)-abs(p.y))/k); "
            + "    float d = abs(edge); "
            + "    if (edge > 154. || sweep <= 0.) return half4(0.); "
            + "    float cover = (1.-smoothstep(-1.,1.,edge))*sweep*smoothstep(.14,.20,t); "
            + "    float2 uv = p/(.91+.09*openT)+.5*size; "
            + "    half4 layer = half4(0.); if (cover != 0.) { layer = page.eval(clamp(uv,float2(.5),size-.5))*half(cover); } "
            + "    layer.rgb *= half(1.-.7*on*exp(-d/24.)); "
            + "    float spark = exp(-d/88.)*sparks(float2(x/k-t*255.,y+100.*t)/16.); "
            + "    half3 light = (tint*half(.8*exp(-d/28.)+.95*exp(-d/7.)) "
            + "            +hot*half(bell(d/2.8)+spark))*half(on*sweep); "
            + SIGNATURE_END;

    private static final String HEARTBEAT_SHOCKWAVE_MASK = SIGNATURE_START
            + "    float r = length(p); "
            + "    float s = (r-.55*length(size)*smoothstep(.19,1.,t))/k; "
            + "    float ripple = on*sin(s*.077)*bell(s/67.)*smoothstep(.16,.36,t); "
            + "    float2 uv = xy+p/max(r,.01)*k*(ripple*24.+12.*bell(s/17.)*on); "
            + "    float cover = (1.-smoothstep(-4.,3.,s))*smoothstep(.19,.26,t); "
            + "    half4 layer = half4(0.); if (cover != 0.) { layer = page.eval(clamp(uv,float2(.5),size-.5))*half(cover); } "
            + "    float ring = smoothstep(.20,.34,t)*on; "
            + "    float glow = .64*bell(s/34.)+bell((s+19.)/4.)+.45*bell((s-24.)/2.); "
            + "    float x = xy.x/size.x; "
            + "    float amp = 113.*(1.-smoothstep(.29,.59,t)); "
            + "    float dy = abs(p.y/k-amp*beat(x)); "
            + "    float slope = amp*(beat(x+.001)-beat(x-.001))*k/(.002*size.x); "
            + "    float d = dy/sqrt(1.+slope*slope); "
            + "    float head = smoothstep(0.,.32,t); "
            + "    float trace = smoothstep(.03,.1,x)*(1.-smoothstep(.9,.97,x)) "
            + "            *(1.-smoothstep(head,head+.014,x))*(1.-smoothstep(.29,.55,t)); "
            + "    float flash = bell((t-.245)/.065)*bell(r/(84.*k)); "
            + "    half3 light = tint*half(glow*ring+trace*1.3*exp(-max(d,dy*.34)/13.)+flash) "
            + "            +hot*half(ring*bell(s/2.8)+trace*bell(d/2.25)); "
            + SIGNATURE_END;

    private static final String PHOENIX_MASK = SIGNATURE_START
            + "    float x = abs(p.x)*2./size.x; "
            + "    float u = smoothstep(0.,1.,t); "
            + "    float y = (p.y+(u-.5)*size.y)/k-282.+534.*u; "
            + "    float z = y+150.*pow(x,1.65)+23.*sin(x*5.+t*5.)-44.; "
            + "    float edge = z+(jag(p.x/(18.*k)+t*3.)-.5)*36.+(jag(p.x/(53.*k)-t*2.)-.5)*48.; "
            + "    float2 uv = xy-float2(0.,.15*size.y*(1.-u)); "
            + "    if (y < -520.) return half4(0.); "
            + "    float cover = smoothstep(-6.,10.,edge); "
            + "    half4 layer = half4(0.); "
            + "    if (cover > 0.) layer = page.eval(clamp(uv,float2(.5),size-.5))*half(cover); "
            + "    if (y > 260.) return layer; "
            + "    half3 light = tint*half(1.12*bell(edge/58.)+1.3*bell(edge/15.))+hot*half(bell(edge/3.)); "
            + "    for (int i=0; i<8; ++i) { "
            + "        float j = float(i)/7.; "
            + "        float f = (x-.02-j*.05)/(.95-.81*j); "
            + "        if (f > 0. && f < 1.) { "
            + "            float arc = sin(3.14159*f); "
            + "            float spine = y-33.+j*12.+(340.-184.*j)*f*f-44.*arc; "
            + "            float width = 1.+(25.-11.*j)*pow(max(0.,arc),.76); "
            + "            float plume = smoothstep(0.,.18,f)*(1.-smoothstep(.94,1.,f)); "
            + "            float rib = .71+.29*cos(abs(spine)*.65-f*105.); "
            + "            float blade = 1.-smoothstep(.76,1.1,abs(spine)/width); "
            + "            half3 feather = tint*half(rib*blade*(.49+.51*f)+.35*bell(spine/width)); "
            + "            light += (feather+hot*half(bell(spine/2.3)))*half(plume); "
            + "        } "
            + "    } "
            + "    float dust = sparks((p/k+float2(19.*sin(y*.012+t*5.),1770.*u))/16.) "
            + "            +sparks((p/k+float2(0.,1330.*u))/29.); "
            + "    light = (light+hot*half(dust*bell((z+35.)/243.)))*half(on); "
            + SIGNATURE_END;

    private static final String RESURRECTION_MASK = SIGNATURE_START
            + "    float u = smoothstep(0.,1.,t); "
            + "    float2 q = xy/k; "
            + "    float phase = xy.x/size.x; "
            + "    float swirl = sin(phase*11.+t*6.+p.y/k*.006)*33.+23.*sin(phase*5.+t*9.); "
            + "    float y = (p.y+(u-.5)*size.y)/k+614.*(u-.5)+swirl; "
            + "    if (y > 370.) return page.eval(xy); "
            + "    if (y < -680.) return half4(0.); "
            + "    float n = fieldAt(q/65.)*130.+fieldAt(q/14.)*55.-90.; "
            + "    float edge = y+n+100.*(seedPair(floor(q/3.)).x-.5); "
            + "    float2 uv = xy+float2(30.*sin(y*.018+phase*12.),-75.)*k*bell(edge/85.); "
            + "    half4 layer = page.eval(clamp(uv,float2(.5),size-.5))*half(smoothstep(-6.,5.,edge)); "
            + "    float fire = .46*bell((y+n)/110.)+.54*bell((y+n)/62.)+bell(edge/20.); "
            + "    float dust = 0.; "
            + "    for (int i=0; i<4; ++i) { "
            + "        float j = float(i); "
            + "        float drift = sin(q.y*.009+3.*j+u*8.)*(18.+6.*j); "
            + "        float2 pos = q+float2(drift,u*(size.y/k+784.+j*138.)); "
            + "        float2 grid = (pos+79.*j)/(7.+5.*j); "
            + "        float2 rnd = seedPair(floor(grid)); "
            + "        float2 delta = fract(grid)-.15-.7*rnd; "
            + "        dust += smoothstep(.55,.99,rnd.x)*bell(length(delta*float2(1.,.95-.15*j))/.095); "
            + "    } "
            + "    dust *= bell((y+120.)/245.); "
            + "    half3 light = (tint*half(fire+1.8*dust)+hot*half(bell(edge/6.)+dust))*half(on); "
            + SIGNATURE_END;

    private static final String RR_ECLIPSE_MASK = SIGNATURE_START
            + "    float r = length(p)/k; "
            + "    float2 dir = p/max(length(p),.001); "
            + "    float extent = length(size)/k; "
            + "    float ring = 156.*smoothstep(0.,.32,t)+(.58*extent-156.)*smoothstep(.4,1.,t); "
            + "    float inner = .55*extent*smoothstep(.28,.99,t); "
            + "    float s = r-ring; "
            + "    float u = smoothstep(0.,1.,t); "
            + "    float2 uv = p/(.82+.18*u)+.5*size; "
            + "    half4 face = page.eval(clamp(uv,float2(.5),size-.5)); "
            + "    float cover = (1.-smoothstep(-2.,2.,r-inner))*smoothstep(.28,.34,t); "
            + "    if (r < inner-40. && cover >= 1.) return face; "
            + "    float n = fieldAt(dir*9.+s*.025+t*7.)*.52 "
            + "            +fieldAt(dir*32.+s*.032-t*4.)*.32+fieldAt(dir*85.+t*5.)*.16; "
            + "    float edge = s-12.*(n-.5); "
            + "    float disc = (1.-smoothstep(-2.,2.,edge))*smoothstep(0.,.08,t); "
            + "    half4 layer = mix(half4(0.,0.,0.,max(.56*on,disc)),face,half(cover)); "
            + "    float corona = exp(-abs(edge)/29.)*(.65+n)+bell(edge/6.) "
            + "            +smoothstep(.30,.83,n)*exp(-abs(s)/72.)*1.4; "
            + "    float angle = 5.*t-2.7; "
            + "    float flare = bell(length(dir-float2(cos(angle),sin(angle)))/.13)*bell(s/29.); "
            + "    half3 light = (tint*half(corona+flare)+hot*half(bell(edge/2.9)+flare)) "
            + "            *half(on*(1.-cover)); "
            + "    light += tint*half(on*bell((r-inner)/6.)*.7*smoothstep(.28,.44,t)); "
            + SIGNATURE_END;

    private static final String NEURAL_SURGE_MASK = SIGNATURE_START
            + "    float s = length(p)/k+100.-(.5*length(size)/k+274.)*t; "
            + "    if (s > 265.) return half4(0.); "
            + "    if (s < -510.) return page.eval(xy); "
            + "    float2 q = xy/k; "
            + "    float2 dir = p/max(length(p),.001); "
            + "    float2 d2 = float2(dir.x*dir.x-dir.y*dir.y,2.*dir.x*dir.y); "
            + "    float2 d4 = float2(d2.x*d2.x-d2.y*d2.y,2.*d2.x*d2.y); "
            + "    float2 d5 = float2(dot(d4,dir*float2(1.,-1.)),dot(d4,dir.yx)); "
            + "    float sin7 = dot(d5,d2.yx); "
            + "    float reveal = s+fieldAt(q/88.)*102.-50.; "
            + "    float cover = 1.-smoothstep(-16.,8.,reveal); "
            + "    half4 layer = half4(0.); "
            + "    if (cover > 0.) layer = page.eval(xy)*half(cover); "
            + "    float glow = .36*bell(reveal/55.); "
            + "    float shine = 0.; "
            + "    for (int i=0; i<3; ++i) { "
            + "        float j = float(i); "
            + "        float wave = bell((s+60.+j*45.+65.*dot(d5,float2(sin(j),cos(j))))/130.); "
            + "        float spark = bell((s+100.+j*58.+35.*sin7)/26.); "
            + "        if (wave+spark > .01) { "
            + "            float spacing = 66.-14.*j; "
            + "            float2 z = (q+float2(83.*j,35.*j))/spacing; "
            + "            z += .65*float2(fieldAt(z*.91),fieldAt(z*.8+21.)); "
            + "            float2 f = fract(z), id = floor(z); "
            + "            float nearA = 9., nearB = 9.; "
            + "            for (int ix=0; ix<3; ++ix) { "
            + "                for (int iy=0; iy<3; ++iy) { "
            + "                    float2 cell = float2(float(ix),float(iy))-1.; "
            + "                    float2 v = cell+.12+.76*seedPair(cell+id)-f; "
            + "                    float d = dot(v,v); "
            + "                    nearB = min(nearB,max(nearA,d)); "
            + "                    nearA = min(nearA,d); "
            + "                } "
            + "            } "
            + "            float path = (sqrt(nearB)-sqrt(nearA))*spacing; "
            + "            float node = bell(sqrt(nearA)*spacing/3.); "
            + "            glow += .74*wave*(.58*exp(-path/5.)+1.2*bell(path/1.6)+node); "
            + "            shine += .56*wave*bell(path/.85)+1.1*spark*bell(path/2.7); "
            + "        } "
            + "    } "
            + "    half3 light = (tint*half(glow)+hot*half(shine))*half(on); "
            + SIGNATURE_END;

    private static final String FLATLINE_MASK = SIGNATURE_START
            + "    float h = 3.*k+(.5*size.y-3.*k)*smoothstep(.42,1.,t); "
            + "    float width = .5*size.x*smoothstep(0.,.19,t); "
            + "    float m = xy.x/size.x-1.13+1.25*smoothstep(.055,.49,t); "
            + "    float amp = 103.*k*smoothstep(.03,.18,t)*(1.-smoothstep(.36,.55,t)); "
            + "    float pulse = -.17*bell((m+.107)/.026)+.18*bell((m+.044)/.013) "
            + "            -bell(m/.024)+.64*bell((m-.049)/.019)-.16*bell((m-.137)/.044); "
            + "    float y = p.y-amp*pulse; "
            + "    float edge = (abs(y)-h)/k; "
            + "    float2 uv = float2(xy.x,size.y*(.5+.5*y/h)); "
            + "    half4 layer = page.eval(uv)*half(smoothstep(.39,.58,t)*(1.-smoothstep(-1.,0.,edge))); "
            + "    float line = abs(edge+3.); "
            + "    float gain = on*(1.-smoothstep(-2.,3.,(abs(p.x)-width)/k))*(1.-smoothstep(.54,.91,t)); "
            + "    float halo = gain*(1.32*exp(-line/13.)+.39*exp(-line/43.)+.45*bell(m/.11)*bell(y/(65.*k))); "
            + "    half3 light = tint*half(halo+bell((t-.455)/.055)*bell(y/(24.*k))) "
            + "            +hot*half(gain*bell(line/2.6)); "
            + SIGNATURE_END;

    private static final String QUANTUM_STITCH_MASK = SIGNATURE_START
            + "    float pitch = max(3.,11.*k); "
            + "    float row = floor(xy.y/pitch); "
            + "    float dir = fract(row*.5)<.25 ? 1. : -1.; "
            + "    float arrival = .09+.24*grain(row+3.)+.46*abs(p.y/size.y); "
            + "    float prog = smoothstep(arrival-.08,arrival+.45,t); "
            + "    float d = (p.x*dir-(prog-.5)*1.5*size.x)/k; "
            + "    float u = xy.x/size.x; "
            + "    float slack = sin(u*3.141593)*sin(u*6.+t*8.+row)*3.*bell(d/96.); "
            + "    float fiber = (fract(xy.y/pitch)-.5)*11.+slack; "
            + "    float h = 5.5*smoothstep(-8.,85.,-d); "
            + "    float fill = 1.-smoothstep(h-.5,h+.5,abs(fiber)); "
            + "    float cover = (1.-smoothstep(-1.,1.,d))*mix(fill,1.,smoothstep(.87,1.,t)); "
            + "    half4 layer = half4(0.); if (cover != 0.) { layer = page.eval(xy+float2(dir*min(d,0.)*.157*k*bell(d/60.),0.))*half(cover); } "
            + "    float tail = exp(-abs(d)/84.)*(1.-smoothstep(0.,5.,d)); "
            + "    float glow = tail*(.38*bell(fiber/5.)+1.5*bell(fiber/1.25)); "
            + "    float knot = bell(d/6.)*bell(fiber/2.8); "
            + "    float dust = sparks((xy/k+float2(210.*t,0.))/6.)*bell((d+16.)/54.); "
            + "    half3 light = tint*half(on*(glow+.42*bell(d/29.)+.65*dust)) "
            + "            +hot*half(on*(knot+tail*bell(fiber/.68))); "
            + SIGNATURE_END;

    private static final String RR_OVERDRIVE_MASK = SIGNATURE_START
            + "    float v = smoothstep(0.,1.,t); "
            + "    float zoom = .09+.91*(1.-pow(max(0.,1.-v),1.65))+.075*bell((t-.72)/.12); "
            + "    float wave = sin(t*3.141593); "
            + "    float kick = wave*wave; "
            + "    half4 layer = half4(0.); "
            + "    float rim = 0.; "
            + "    for (int i=5;i>=0;--i) { "
            + "        float j = float(i); "
            + "        float2 loc = p/(zoom*(1.+j*kick*.134)); "
            + "        float2 edge = (abs(loc)-.5*size)/k; "
            + "        float d = max(edge.x,edge.y); "
            + "        float2 uv = loc+.5*size; "
            + "        float mask = (1.-smoothstep(-1.,0.,d))*smoothstep(0.,.27,t); "
            + "        rim += .54*bell(d/4.)/(j+1.); "
            + "        if (mask > 0.) { "
            + "        half4 col = page.eval(uv); "
            + "        float strength = 1.; "
            + "        if (i==0) { "
            + "            float2 off = .016*kick*loc; "
            + "            col.r = min(col.a,page.eval(uv+off).r); "
            + "            col.b = min(col.a,page.eval(uv-off).b); "
            + "        } else { "
            + "            strength = .21/(1.+j*.12); "
            + "            col.rgb = min(half3(col.a),col.rgb*tint*2.4); "
            + "        } "
            + "        layer = mix(layer,col,half(mask*strength)); "
            + "        } "
            + "    } "
            + "    float a = sign(p.y)*acos(clamp(p.x/max(length(p),.001),-1.,1.)); "
            + "    float r = length(p)/k; "
            + "    float2 q = abs(p/size); "
            + "    float streak = pow(grain(floor(a*207.)),9.)*bell((r-300.-135.*sin(a*13.+t*8.))/117.); "
            + "    float flash = .6*bell((t-.67)/.05)*bell((r-265.)/115.); "
            + "    half3 light = tint*half(kick*rim+flash) "
            + "            +(tint+.25)*half(kick*streak*smoothstep(.24,.58,max(q.x,q.y))); "
            + SIGNATURE_END;

    private static final String SINGULARITY_MASK = SIGNATURE_START
            + "    float mass = smoothstep(0.,.42,t)*(1.-smoothstep(.57,.99,t)); "
            + "    float iris = .55*length(size)*smoothstep(.42,1.,t)/k; "
            + "    float radius = 107.*mass+iris; "
            + "    float r = length(p)/k; "
            + "    float d = r-radius; "
            + "    float angle = mass*(1.5+4.*t)*exp(-abs(d)/99.); "
            + "    float2 spin = cos(angle)*p+sin(angle)*float2(-p.y,p.x); "
            + "    float rot = -.33+.28*sin(t*4.); "
            + "    float2 z = (cos(rot)*p+sin(rot)*float2(-p.y,p.x))/k; "
            + "    z.y += .00057*z.x*z.x*mass; "
            + "    float path = length(z*float2(1.,4.))-1.54*radius; "
            + "    float phi = sign(z.y)*acos(clamp(z.x/max(length(z*float2(1.,4.)),.001),-1.,1.)); "
            + "    float lanes = .56+.29*sin(path*1.23+3.*phi+22.*t)+.15*cos(path*.65+6.*phi-15.*t); "
            + "    float visible = max(smoothstep(-1.,3.,d),smoothstep(-5.,6.,z.y)); "
            + "    float disk = exp(-abs(path)/38.)*lanes*mass*visible*(.87+.47*cos(phi-13.*t)); "
            + "    float lens = mass*(exp(-abs(d)/25.)+.64*bell(d/5.)); "
            + "    float dust = mass*sparks((spin/k+448.)/19.)*smoothstep(3.,45.,d); "
            + "    float reveal = (1.-smoothstep(-3.,2.,r-iris))*smoothstep(.42,.54,t); "
            + "    half4 layer = half4(0.,0.,0.,max(.72*mass,1.-smoothstep(-1.,1.,d))); "
            + "    layer = mix(layer,page.eval(.5*size+spin*(1.+.54*mass)),half(reveal)); "
            + "    float glow = lens+2.55*disk+dust; "
            + "    float shine = .55*bell(d/2.)*mass+disk*bell(path/10.)+mass*bell(path/3.)*visible; "
            + "    half3 light = (tint*half(glow)+hot*half(shine))*half(1.-reveal) "
            + "            +tint*half(on*bell((r-iris)/10.)*smoothstep(.39,.51,t)); "
            + SIGNATURE_END;

    // One lazily rasterized alpha texture for the unicorn effects. All color
    // comes from the per-transition uniform, including after a preset change.
    private static final class UnicornCrest {
        static final android.graphics.BitmapShader SHADER = create();

        private static android.graphics.BitmapShader create() {
            android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(
                    384, 384, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
            canvas.translate(192f, 212f);
            android.graphics.Path head = android.util.PathParser.createPathFromPathData(
                    "M-134 125 Q-109 86 -118 31 Q-146 45 -172 37 Q-114 11 -104 -22 "
                    + "Q-145 -5 -177 -22 Q-119 -32 -82 -69 Q-122 -60 -146 -77 "
                    + "Q-65 -76 -36 -103 L-46 -145 L-4 -112 Q25 -116 46 -93 "
                    + "L157 -165 L69 -65 Q74 -42 122 1 Q133 12 112 35 L98 41 "
                    + "Q85 42 79 26 L20 1 Q-22 14 -12 51 Q-6 90 46 116 Q-51 81 -134 125Z");
            android.graphics.Paint pen = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            pen.setAlpha(52);
            canvas.drawPath(head, pen);
            pen.setStyle(android.graphics.Paint.Style.STROKE);
            pen.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            pen.setStrokeWidth(13f);
            canvas.drawPath(head, pen);
            pen.setAlpha(255);
            pen.setStrokeWidth(4f);
            canvas.drawPath(head, pen);
            canvas.drawPath(android.util.PathParser.createPathFromPathData(
                    "M19 -60 Q45 -57 50 -42 Q30 -42 19 -60 M-110 89 Q-78 -19 -25 -54 "
                    + "M-99 -23 Q-34 -95 3 -86 M-70 88 Q-63 37 -26 14 M-3 -20 Q-54 -19 -27 24 "
                    + "M91 10 L102 14 M55 -80L78 -89 M83 -105 L92 -103"), pen);
            android.graphics.Shader.TileMode mode = android.graphics.Shader.TileMode.CLAMP;
            android.graphics.BitmapShader shader = new android.graphics.BitmapShader(bitmap, mode, mode);
            shader.setFilterMode(android.graphics.BitmapShader.FILTER_MODE_LINEAR);
            return shader;
        }
    }

    private static final String UNICORN_RUSH_MASK = "uniform shader crest; " + SIGNATURE_START
            + "float u = t*t*(3.-2.*t); "
            + "float front = 1.05*u*(2.-u)-.05; "
            + "float2 uv = xy/size; "
            + "float2 src = uv+float2(1.-front,0.); "
            + "float edge = (src.x-1.)*size.x/k; "
            + "half4 layer = page.eval(clamp(src,0.,1.)*size)*half(1.-smoothstep(0.,2.,edge)); "
            + "float2 h = (p-float2((1.86*u-.93)*size.x,.045*unit*sin(6.283*u)))/unit; "
            + "float mark = crest.eval(h*535.+float2(192.,212.)).a; "
            + "float wake = smoothstep(.03,.28,-h.x)*(1.-smoothstep(.3,1.35,-h.x)); "
            + "float y = h.y+.043*sin(10.*h.x+12.*t)+.021*sin(24.*h.x+16.*t); "
            + "float streak = wake*bell(y/.21)*(.25+.75*bell(sin(89.*y+5.*t)/.28)); "
            + "float rim = bell(edge/6.)+.38*bell(edge/27.); "
            + "layer *= half(1.-.8*on*smoothstep(.01,.15,mark)); "
            + "half3 light = half(on)*(tint*half(.8*streak+mark+.52*rim) "
            + "        +hot*half(smoothstep(.72,1.,mark)+.4*rim)); "
            + SIGNATURE_END;

    private static final String HORN_SPLIT_MASK = SIGNATURE_START
            + "float2 axis = float2(.83,-.55776); "
            + "float2 normal = float2(-axis.y,axis.x); "
            + "float dist = dot(p,normal); "
            + "float gap = .51*dot(size,normal)*(1.-t)*(1.-t); "
            + "float2 src = xy-normal*sign(dist)*gap; "
            + "float seam = (abs(dist)-gap)/k; "
            + "float2 bound = min(src,size-src); "
            + "float coverage = smoothstep(-1.,1.,seam)*smoothstep(-1.,0.,min(bound.x,bound.y)/k); "
            + "half4 layer = page.eval(clamp(src,float2(0.),size))*half(coverage); "
            + "float lead = (1.65*t-.49)*unit; "
            + "float x = (lead-dot(p,axis))/unit; "
            + "float radius = max(.001,x*.104); "
            + "float y = dist/unit; "
            + "float horn = smoothstep(0.,.012,x)*(1.-smoothstep(.65,.74,x)); "
            + "float facet = fract(x*12.+y*5.); "
            + "float inside = horn*(1.-smoothstep(radius,radius+.004,abs(y))); "
            + "float core = inside*(.2+.8*bell(y/(radius*.5))+.65*bell(facet/.1)); "
            + "float glint = horn*(bell((abs(y)-radius)/.005)+.34*bell(y/.074)); "
            + "float2 chip = (p/k-normal*sign(dist)*gap/k*.65)/21.; "
            + "float2 seed = seedPair(floor(chip)); "
            + "float2 fragment = abs(fract(chip)-.5); "
            + "float shard = 1.-smoothstep(.13,.2,fragment.x+fragment.y*.53); "
            + "float shards = shard*smoothstep(.74,.95,seed.x)*bell(seam/89.); "
            + "half3 light = half(on)*(tint*half(inside+.55*glint+bell(seam/9.)+shards) "
            + "        +hot*half(core+.64*glint+.5*bell(seam/2.))); "
            + SIGNATURE_END;

    private static final String KANGBOW_MASK = SIGNATURE_START
            + "float u = t*(2.-t); "
            + "float lift = .23*unit*sin(6.28318*u); "
            + "float2 center = float2((1.2*u-.7)*size.x,.5*size.y+lift); "
            + "float zoom = .29+.71*u; "
            + "float2 src = (xy-center)/zoom+.5*size; "
            + "float2 bound = min(src,size-src); "
            + "float inside = smoothstep(-1.,0.,min(bound.x,bound.y)/k); "
            + "half4 layer = page.eval(clamp(src,float2(0.),size))*half(inside); "
            + "float phase = (xy.x/size.x+.7)/1.2; "
            + "float y = (p.y-.23*unit*sin(6.28318*phase))/unit; "
            + "float band = (y+.12)*25.; "
            + "float width = 1.-smoothstep(.111,.12,abs(y)); "
            + "float stripe = width*(.27+.11*floor(band))*(.52+.48*smoothstep(.0,.13,fract(band))); "
            + "float tail = 1.-smoothstep(.37,.86,abs(u-phase)); "
            + "float stars = sparks((p/k+float2(-155.*u,0.))/32.); "
            + "float shine = bell((abs(y)-.113)/.004)+stars*bell(y/.32); "
            + "half3 light = half(on*tail*(1.-inside))*(tint*half(stripe+.46*bell(y/.17)) "
            + "        +hot*half(.65*shine+.16*stripe)); "
            + SIGNATURE_END;

    private static final String UNICORN_DUST_MASK = "uniform shader crest; " + SIGNATURE_START
            + "float2 cell = floor(p/(8.*k)); "
            + "float2 r = seedPair(cell); "
            + "float front = 1.42*t-.2; "
            + "float edge = front-xy.x/size.x; "
            + "float cover = smoothstep(-.03,.03,edge+.26*(r.x-.5)); "
            + "half4 layer = half4(0.); if (cover != 0.) { layer = page.eval(xy)*half(cover); } "
            + "float2 center = float2((.14+.22*t)*size.x,-.035*unit); "
            + "float2 q = (p-center)/unit; "
            + "float2 block = (cell+.5)*8./448.-center/unit; "
            + "float gather = smoothstep(.12,.61,t); "
            + "float2 drift = block+gather*(r-.5)*.48; "
            + "float mark = crest.eval(drift*500.+float2(192.,212.)).a; "
            + "float outline = crest.eval(q*500.+float2(192.,212.)).a; "
            + "float2 local = abs(fract(p/(8.*k))-.5); "
            + "float square = 1.-smoothstep(.23,.39,max(local.x,local.y)); "
            + "float dust = square*(.28+.72*r.y)*(mark*2.6+bell(edge/.13)); "
            + "float shine = outline*(1.-gather)*smoothstep(.35,.78,outline); "
            + "float halo = bell(edge/.085)*(.3+.7*r.x); "
            + "half3 light = half(on)*(tint*half(dust+halo+.42*outline*(1.-gather)) "
            + "        +hot*half(.8*shine+.38*dust)); "
            + SIGNATURE_END;

    private static final String UNICORN_GATE_MASK = "uniform shader crest; " + SIGNATURE_START
            + "float u = t*t*(3.-2.*t); "
            + "float gap = .56*size.x*(1.-u)*(1.-u); "
            + "float x = abs(p.x)-gap; "
            + "float side = p.x < 0. ? -1. : 1.; "
            + "float2 src = float2(.5*size.x+side*x,xy.y); "
            + "half4 layer = page.eval(src)*half(smoothstep(-1.,0.,x)); "
            + "float2 uv = float2(.23-x/unit,p.y/unit); "
            + "float crestAlpha = crest.eval(uv*796.+float2(192.,212.)).a; "
            + "float seam = bell(x/(5.*k))+.28*bell(x/(21.*k)); "
            + "float stars = sparks((p/k+float2(0.,t*112.))/21.)*(1.-smoothstep(-6.,2.,x/k)); "
            + "layer *= half(1.-on*.8*smoothstep(.04,.2,crestAlpha)); "
            + "half3 light = half(on)*(tint*half(seam+crestAlpha+stars) "
            + "        +hot*half(.5*seam+stars+smoothstep(.62,.98,crestAlpha))); "
            + SIGNATURE_END;

    private static final String MANE_WAVE_MASK = "uniform shader crest; " + SIGNATURE_START
            + "float u = t*t*(3.-2.*t); "
            + "float x = p.x/unit; "
            + "float center = .5*size.y+(.5-u)*(size.y+.52*unit); "
            + "float wave = .114*sin(6.4*x+5.*u)+.033*sin(11.*x+2.*u); "
            + "float d = (xy.y-center)/unit-wave; "
            + "half4 layer = page.eval(xy)*half(smoothstep(-.004,.004,d)); "
            + "float lane = d/(.017+.008*cos(6.4*x+5.*u)); "
            + "float hair = bell((fract(lane+.5)-.5)/.135)*(1.-smoothstep(5.8,6.3,abs(lane))); "
            + "float cx = (u-.5)*1.45*size.x/unit; "
            + "float cy = .114*sin(6.4*cx+5.*u)+.033*sin(11.*cx+2.*u)-.072; "
            + "float2 uv = float2(x-cx,(xy.y-center)/unit-cy); "
            + "float mark = crest.eval(uv*1180.+float2(192.,212.)).a; "
            + "layer *= half(1.-.75*on*smoothstep(.04,.2,mark)); "
            + "half3 light = half(on)*(tint*half(.84*hair+.28*bell(d/.08)+mark) "
            + "        +hot*half(.78*bell(d/.006)+smoothstep(.58,.98,mark))); "
            + SIGNATURE_END;

    private static final String STARDUST_SPIRAL_MASK = SIGNATURE_START
            + "float u = t*t*(3.-2.*t); "
            + "float r = length(p); "
            + "float radius = .5*length(size); "
            + "float d = (r-u*radius)/k; "
            + "half4 layer = page.eval(xy)*half(1.-smoothstep(-1.,1.,d)); "
            + "float a = 10.99557*r/radius; "
            + "float spoke = dot(p,float2(cos(a),sin(a)))/max(r,.001); "
            + "float trail = (1.-smoothstep(0.,6.,d))*smoothstep(-.66*radius,0.,d*k); "
            + "float swirl = bell((1.-spoke)*150.)*trail; "
            + "float dust = sparks((p/k+75.)/16.)*smoothstep(.76,1.,spoke)*trail; "
            + "float2 tip = abs(p-u*radius*float2(cos(10.99557*u),sin(10.99557*u)))/k; "
            + "float star = bell((tip.x*tip.y)/69.)*bell(length(tip)/35.); "
            + "half3 light = half(on)*(tint*half(swirl+.4*bell(d/6.)+dust+star) "
            + "        +hot*half(star+.7*dust+.5*swirl)); "
            + SIGNATURE_END;

    private static final String KANG_CROWN_MASK = "uniform shader crest; " + SIGNATURE_START
            + "float u = t*t*(3.-2.*t); "
            + "float bounce = sin(3.141593*u); "
            + "float drop = -size.y*(1.-u)*(1.-u)+.14*unit*bounce*bounce; "
            + "float2 zoom = float2(.54+.46*u)+float2(.21,-.19)*bounce; "
            + "float2 src = (p-float2(0.,drop))/zoom+.5*size; "
            + "float2 bound = min(src,size-src); "
            + "half4 layer = page.eval(clamp(src,float2(0.),size))*half(smoothstep(-1.,0.,min(bound.x,bound.y))); "
            + "float2 v = (p-float2(0.,.5*drop+.19*unit-.25*size.y))/unit; "
            + "v.y += .18; "
            + "float x = abs(v.x); "
            + "float top = x < .16 ? -.2+1.2*x : -.008-.57*(x-.16); "
            + "float edge = max(max(top-v.y,v.y-.108),x-.335+.34*v.y); "
            + "float crown = 1.-smoothstep(0.,.006,edge); "
            + "float mark = crest.eval(v*2180.+float2(192.,212.)).a; "
            + "float ring = bell((length(float2(p.x,9.*(p.y-.43*size.y)))/unit-.46*bounce)/.017); "
            + "float rim = bell(edge/.009)+bell((v.y-.07)/.007)*crown; "
            + "layer *= half(1.-.9*on*crown); "
            + "half3 light = half(on)*(tint*half(.78*crown+ring+rim)+hot*half(rim+mark)); "
            + SIGNATURE_END;

    private static final String SLIM_PIE_MASK = SIGNATURE_START
            + "float2 v = float2(p.x,xy.y-size.y); "
            + "float r = length(v); "
            + "float a = acos(clamp(-v.x/max(r,.001),-1.,1.)); "
            + "float u = t*t*(3.-2.*t); "
            + "float d = (3.141593*u-a)*r/k; "
            + "half4 layer = page.eval(xy)*half(smoothstep(-1.,1.,d)); "
            + "float segment = a*1.591549; "
            + "float wedge = smoothstep(.015,.065,min(fract(segment),1.-fract(segment))); "
            + "float arc = (1.-smoothstep(.039,.045,abs(r/unit-.35)))*wedge; "
            + "float ring = bell((r/unit-.42)/.006)*smoothstep(-1.,1.,d); "
            + "float activeSlice = abs(floor(segment)-floor(5.*u)) < .5 ? 1. : 0.; "
            + "half3 light = half(on)*(tint*half(.72*arc+ring+.46*bell(d/8.)) "
            + "        +hot*half(.74*arc*activeSlice+bell(d/1.8))); "
            + SIGNATURE_END;

    private static final String SIDEBAR_STACK_MASK = SIGNATURE_START
            + "float u = t*t*(3.-2.*t); "
            + "float b = sin(3.141593*u); "
            + "float zoom = .19+.81*u; "
            + "float2 src = (p-float2(size.x*(.72*(1.-u)*(1.-u)+.19*b),0.))/zoom+.5*size; "
            + "float2 bounds = min(src,size-src); "
            + "float d = min(bounds.x,bounds.y)/k; "
            + "float cover = smoothstep(-1.,0.,d); "
            + "float2 rail = float2(xy.x/size.x-.88-.33*(1.-u)*(1.-u),p.y/size.y); "
            + "float row = floor(rail.y*5.+.5); "
            + "float2 card = float2(rail.x,rail.y-row*.2)/float2(.142,.166)+.5; "
            + "float2 border = min(card,1.-card); "
            + "float inset = min(border.x,border.y); "
            + "float stack = on*min(1.,abs(row))*smoothstep(0.,.02,inset)*(1.-cover); "
            + "half4 layer = half4(0.); if (cover != 0.) { layer = page.eval(clamp(src,float2(0.),size))*half(cover); } "
            + "layer += page.eval(clamp(card,0.,1.)*size)*half(.65*stack); "
            + "half3 light = tint*half(.7*on*bell(d/4.)+.26*stack) "
            + "        +hot*half(stack*bell(inset/.04)); "
            + SIGNATURE_END;

    private static final String REAL_DARK_MASK = SIGNATURE_START
            + "float y = (xy.y-(1.-t)*size.y)/k; "
            + "float cover = smoothstep(-1.,1.,y); "
            + "half4 layer = mix(half4(0.,0.,0.,.92*on),page.eval(xy),half(cover)); "
            + "float glow = .56*bell(y/19.)+.32*bell(y/48.)*(1.-cover); "
            + "half3 light = half(on)*(tint*half(glow)+hot*half(bell(y/2.))); "
            + SIGNATURE_END;

    private static final String SLIM_RIBBON_MASK = SIGNATURE_START
            + "float band = xy.y*12./size.y; "
            + "float row = min(11.,floor(band)); "
            + "float u = smoothstep(0.,1.,t*1.65-.058*row); "
            + "float side = 4.*fract(.5*row)-1.; "
            + "float x = xy.x-side*size.x*(1.-u)*(1.-u); "
            + "float d = min(x,size.x-x)/k; "
            + "float cover = smoothstep(-1.,0.,d)*smoothstep(0.,.02,u); "
            + "half4 layer = half4(0.); if (cover != 0.) { layer = page.eval(float2(clamp(x,0.,size.x),xy.y))*half(cover); } "
            + "float rim = bell(fract(band)*size.y/(24.*k))*cover; "
            + "float shine = sin(3.141593*u)*on; "
            + "half3 light = half(shine)*(tint*half(.5*rim+.55*bell(d/9.)) "
            + "        +hot*half(.65*rim+bell(d/2.))); "
            + SIGNATURE_END;

    static RuntimeShader create(int style, int accent) {
        final String source;
        switch (style) {
            case PULSE_COLLAPSE: return pulseCollapseMask(accent);
            case RESURRECTION_RIFT: source = RESURRECTION_RIFT_MASK; break;
            case HEARTBEAT_SHOCKWAVE: source = HEARTBEAT_SHOCKWAVE_MASK; break;
            case PHOENIX: source = PHOENIX_MASK; break;
            case RESURRECTION: source = RESURRECTION_MASK; break;
            case RR_ECLIPSE: source = RR_ECLIPSE_MASK; break;
            case NEURAL_SURGE: source = NEURAL_SURGE_MASK; break;
            case FLATLINE: source = FLATLINE_MASK; break;
            case QUANTUM_STITCH: source = QUANTUM_STITCH_MASK; break;
            case RR_OVERDRIVE: source = RR_OVERDRIVE_MASK; break;
            case SINGULARITY: source = SINGULARITY_MASK; break;
            case UNICORN_RUSH: source = UNICORN_RUSH_MASK; break;
            case HORN_SPLIT: source = HORN_SPLIT_MASK; break;
            case KANGBOW: source = KANGBOW_MASK; break;
            case UNICORN_DUST: source = UNICORN_DUST_MASK; break;
            case UNICORN_GATE: source = UNICORN_GATE_MASK; break;
            case MANE_WAVE: source = MANE_WAVE_MASK; break;
            case STARDUST_SPIRAL: source = STARDUST_SPIRAL_MASK; break;
            case KANG_CROWN: source = KANG_CROWN_MASK; break;
            case SLIM_PIE: source = SLIM_PIE_MASK; break;
            case SIDEBAR_STACK: source = SIDEBAR_STACK_MASK; break;
            case REAL_DARK: source = REAL_DARK_MASK; break;
            case SLIM_RIBBON: source = SLIM_RIBBON_MASK; break;
            default: throw new IllegalArgumentException("Unknown signature style " + style);
        }
        RuntimeShader mask = new RuntimeShader(source);
        if (style == UNICORN_RUSH || style == UNICORN_DUST || style == UNICORN_GATE
                || style == MANE_WAVE || style == KANG_CROWN) {
            mask.setInputShader("crest", UnicornCrest.SHADER);
        }
        mask.setColorUniform("accent", accent);
        return mask;
    }

    /** Sweep one heartbeat, then separate its edges. Exit retraces the same frames. */
    private static RuntimeShader pulseCollapseMask(int accent) {
        RuntimeShader mask = new RuntimeShader(
                "uniform shader page; "
                + "uniform float2 size; "
                + "uniform float visibility; "
                + "layout(color) uniform half4 accent; "
                + "float peak(float x, float center, float width) { "
                + "    return max(0., 1.-abs(x-center)/width); "
                + "} "
                + "float beat(float x) { "
                + "    return -.11*peak(x,.22,.04)+.16*peak(x,.39,.04) "
                + "            -peak(x,.465,.045)+.60*peak(x,.535,.035) "
                + "            -.12*peak(x,.605,.035)-.14*peak(x,.71,.07); "
                + "} "
                + "half4 main(float2 xy) { "
                + "    if (visibility <= 0.) return half4(0.); "
                + "    if (visibility >= 1.) return page.eval(xy); "
                + "    float t = visibility; "
                + "    float unit = min(size.x,size.y); "
                + "    float spread = smoothstep(.32,1.,t); "
                + "    float2 p = xy-.5*size; "
                + "    float edge = abs(p.y)-.5*size.y*spread; "
                + "    float inset = .045*unit*(1.-spread); "
                + "    float side = abs(p.x)-.5*size.x+inset; "
                + "    float radius = min(inset,.5*size.y*spread); "
                + "    float2 q = float2(side,edge)+radius; "
                + "    float d = min(max(q.x,q.y),0.)+length(max(q,0.))-radius; "
                + "    float cover = (1.-smoothstep(-1.,1.,d))*smoothstep(.32,.38,t); "
                + "    half4 src = page.eval(xy); "
                + "    half4 layer = src*half(cover); "
                + "    if (t >= .88) return layer; "
                + "    float span = size.x-2.*inset; "
                + "    float x = (xy.x-inset)/span; "
                + "    float head = smoothstep(0.,.48,t); "
                + "    float amp = .245*unit*(1.-smoothstep(.44,.82,t)); "
                + "    float y = amp*beat(x); "
                + "    float stroke = max(1.,unit*.004); "
                + "    float slope = amp*(beat(x+.001)-beat(x-.001))/(.002*span); "
                + "    float dist = abs(abs(p.y-y)-.5*size.y*spread); "
                + "    float u = dist/(stroke*sqrt(1.+slope*slope)); "
                + "    float sweep = smoothstep(-.008,.008,x)*(1.-smoothstep(head,head+.008,x)); "
                + "    if (t < .48) layer *= half(1.-smoothstep(head,head+.008,x)); "
                + "    float fade = smoothstep(0.,.06,t)*(1.-smoothstep(.60,.88,t)); "
                + "    float rim = (1.-smoothstep(.45,1.4,u))*sweep; "
                + "    float halo = exp(-.38*max(u,dist/(2.*stroke)))*sweep; "
                + "    float spark = 0.; "
                + "    if (sweep > 0. && abs(edge) < .24*unit) { "
                + "        float2 grid = float2(p.x,edge)*22./unit; "
                + "        float3 seed = fract(floor(grid).xyx*.1031); "
                + "        seed += dot(seed,seed.yzx+33.33); "
                + "        float id = fract((seed.x+seed.y)*seed.z); "
                + "        float r = length(fract(grid)-.5); "
                + "        spark = smoothstep(.78,1.,id)*(1.-smoothstep(.025,.13,r))*sweep; "
                + "    } "
                + "    half3 color = accent.rgb; "
                + "    half3 light = (color*half(halo+.7*rim+spark)+half3(.78*rim+.4*spark))*half(fade); "
                + "    half3 rgb = min(half3(1.),layer.rgb+light); "
                + "    return half4(rgb,max(layer.a,max(rgb.r,max(rgb.g,rgb.b)))); "
                + "} ");
        mask.setColorUniform("accent", accent);
        return mask;
    }
}
