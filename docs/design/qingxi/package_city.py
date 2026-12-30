"""Check rendered Qingxi exports and assemble a portable model bundle after game.py."""
import gzip, struct, json, zipfile
from collections import Counter
import numpy as np
from game import OUT, PART, ROOT, utf
import plates

def check_city(path, counts):
    raw = gzip.decompress(path.read_bytes())
    marker = b'\x0c' + utf('BlockStates')
    at = raw.index(marker) + len(marker)
    length, = struct.unpack_from('>i',raw,at)
    words = np.append(np.frombuffer(raw, '>u8', length, at+4).astype(np.uint64), np.uint64(0))
    volume = 448*100*448
    bits = length*64//volume
    assert 2 <= bits <= 16 and length == (volume*bits+63)//64
    tag = b'\x09' + utf('BlockStatePalette') + b'\x0a'
    palette = raw[raw.index(tag)+len(tag):at-len(marker)]
    names = []
    for value in palette.split(b'\x08'+utf('Name'))[1:]:
        size, = struct.unpack_from('>H',value)
        names.append(value[2:size+2].decode().split(':')[-1])
    assert len(names) == struct.unpack_from('>i',palette)[0] and names[0] == 'air'
    freq = np.zeros(len(names),np.int64)
    for i in range(0,volume,250000):
        pos = np.arange(i,min(i+250000,volume),dtype=np.uint64)*bits
        j,s = pos>>6,pos&63
        ids = ((words[j]>>s)|(words[j+1]<<(64-s)))&((1<<bits)-1)
        freq += np.bincount(ids.astype(np.int32),minlength=len(names))
    actual = Counter()
    for name,n in zip(names[1:],freq[1:]):
        actual[name] += int(n)
    assert dict(actual) == counts

def package():
    manifest = OUT/'manifest.json'
    data = json.loads(manifest.read_text('utf8'))
    parts = data['parts']
    city = OUT/'qingxi.litematic'
    check_city(city,data['counts'])
    plates.A = OUT
    singles, nbt = [], []
    lines = ['# 清溪城 · 1.21.1 游戏模型',
        '整城投影 [qingxi.litematic](qingxi.litematic) 长宽各 448 格，高 100 格，含地基、河床、街道和城防。68 份单体可各自导入。前 58 处采用 42 份原投影，编号不同的同名建筑为复用或转向的实例。后 10 处为演武场、城门、角楼与水门。',
        '使用本次构建的仙门模组及整合包中的汉艺资源包查看。汉艺桌椅为装饰。原投影的实体、容器内容和告示牌文字未迁移，传送门替换成紫色玻璃。模型不会自动生成到主世界。',
        '## 预览与放置',
        '在独立测试世界使用结构模板，例如在已加载的空地执行 `/place template xianmen:qingxi/q12 ~ ~ ~` 放置听雨酒楼。结构会覆盖相交的方块，空格不会清理原地形。城市基座外侧的水口需要接入河岸。',
        '分区模板名为 `xianmen:qingxi/city/r00_c00` 至 `r13_c13`，行列均从 0 开始。以西北角最低处为原点，列向东、行向南，每个编号相差 32 格，高度保持一致。分区已含单体，无需叠放。表中坐标为设计坐标，减去 (-224, 68, -224) 即得与西北角的相对偏移。',
        '[全城](city.png) · [街区](square.png) · [演武场](arena.png) · [园林](garden.png) · [听雨酒楼](inn.png) · [大堂](aisle.png) · [陈设](interior.png) · [夜街](street.png) · [北水门](north.png) · [东水门](east.png) · [城墙步道](walk.png)',
        '以上为隔离超平坦世界实机截图，室内开启了夜视。测试世界暂停随机刻与火焰蔓延。两座水门均已实测步行通过墙顶，水道仅检查开口，未试船。',
        '## 单体目录','|模板尾号|投影|宽 × 高 × 深|起点 X, Y, Z|非空气方块|来源编号|\n|---|---|---|---|---:|---|']
    for item in parts:
        key = item['id']
        a,_,_,_ = plates.region(key[1:])
        assert np.count_nonzero(a) == item['blocks']
        singles.append(OUT/item['file'])
        nbt.append(PART/(key+'.nbt'))
        src = item['source'] if item['source']!='city' else '城建'
        dims = ' × '.join(map(str,item['size']))
        lines[-1] += f"\n|{key}|[{item['label']}]({item['file']})|{dims}|{', '.join(map(str,item['origin']))}|{item['blocks']}|{src}|"
    nbt += sorted((PART/'city').glob('r??_c??.nbt'))
    assert len(singles)==68 and len(nbt)==264
    index = OUT/'README.md'
    index.write_text('\n\n'.join(lines)+'\n',encoding='utf8')
    shots = [OUT/(s+'.png') for s in 'city square arena garden inn aisle interior street north east walk'.split()]
    bundle = OUT.parent/'qingxi-game.zip'
    with zipfile.ZipFile('build/libs/xianmen-0.1.0.jar') as jar, zipfile.ZipFile(bundle,'w',zipfile.ZIP_STORED) as out:
        for f in [index,manifest,city]+singles+shots:
            out.write(f,f.name)
        for f in nbt:
            name=f.relative_to(ROOT).as_posix()
            assert jar.read(name) == f.read_bytes(),name
            out.write(f,name)
    with zipfile.ZipFile(bundle) as f:
        assert not f.testzip() and len(f.namelist())==346
    print('Checked 69 projections, 264 packed templates, 11 views, index and manifest',bundle.stat().st_size)

if __name__=='__main__':
    package()
