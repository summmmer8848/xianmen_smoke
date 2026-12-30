// Optional offline art build. Run from project root with Node and @napi-rs/canvas.
// The game uses the checked-in resources and does not run JavaScript.
const fs = require('node:fs');
const vm = require('node:vm');
const {createCanvas} = require('@napi-rs/canvas');
const html = fs.readFileSync(process.argv[2] || 'docs/design/atlas/review.html', 'utf8').replaceAll('\r\n','\n');
const destination = 'src/main/resources/assets/xianmen/textures/gui/atlas';
fs.mkdirSync(destination, {recursive: true});
function fragment(from, to) {
    const start = html.indexOf(from), end = html.indexOf(to, start);
    if (start < 0 || end < 0) throw new Error('Atlas review source changed: ' + from);
    return html.slice(start, end);
}
const program = [
    'const W=1920,H=1080,layer=(w=W,h=H)=>createCanvas(w,h).getContext("2d"),screen=layer();',
    fragment('const {sin,cos,PI', 'function layer'),
    fragment('let g=screen', 'const bank=layer'),
    fragment('function shape(', 'const walls='),
    fragment('const carbon=', '\n'),
    fragment('function grove(', 'const flora='),
    fragment('const red=', 'function cartouche'),
    fragment('function pointer(', 'function caption'),
    `
    // Preserve the review artwork’s seeded brush sequence for the original compass and seal.
    makeSilk(); landscape();
    ${fragment('let fibre=weave.', 'const far=.26').split('weave.putImageData(fibre,0,0)')[0]}
    weave.putImageData(fibre,0,0);

    g=layer(960,540);g.drawImage(weave.canvas,0,0,960,540);save("weave",g);
    g=layer(200,402);g.translate(112,60);
    const name='山河舆图';
    ${fragment('wash(0,95,104', 'g.restore();\n g.save();g.translate(102,106)').trim()}
    save("title",g);
    g=layer(222,222);g.translate(111,111);
    const bearing=Math.atan2(.6,.8*.59);
    g.rotate(bearing);
    ${fragment('wash(0,-6,92', "word('北'")}
    g.save();g.translate(0,-52);g.rotate(-bearing);
    word('北',0,0,25,carbon,font,'center',2);g.restore();
    ${fragment('shape([-8,4,0,-33', 'g.restore();g.restore()')}
    save("compass",g);
    // Bare directional characters with a narrow silk keyline for contrast over terrain.
    g=layer(320,80);
    for (let i=0;i<4;i++) {
        let x=i*80+40;
        word('北东南西'[i],x,39,66,i===0?'#a3331d':'#142d29',font,'center',12);
    }
    save("directions",g);

    g=layer(128,128);pointer(64,64,0,1.9);save("arrow",g);
    g=layer(690,130);wash(345,65,344,65,'#edd59f',.97);save("wash",g);
    g=layer(154,H);
    g.translate(59,0);
    ${fragment('box(-54,0,55,H', 'g.restore()')}
    save("roller",g);
    g=layer(512,512);seed=519;rise=.64;
    for(let i=0;i<16;i++) {
        g.save();
        g.translate((i%4)*128+64,Math.floor(i/4)*128+118);
        g.scale(10,10);g.translate(-155,0);
        grove(155,0,12,i>>2);
        g.restore();
    }
    save("trees",g);
    `
].join('\n');
vm.runInNewContext(program, {
    createCanvas,
    save(name, ctx) {
        fs.writeFileSync(destination + '/' + name + '.png', ctx.canvas.toBuffer('image/png'));
    }
}, {timeout:60000});
require('./atlas-landscape.cjs');
