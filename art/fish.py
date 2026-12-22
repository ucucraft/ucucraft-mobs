"""Original 16x16 inventory art for the fishing plugin.

Run python art/fish.py <out-dir> for a preview, or art/items.py to build the pack.
Rows start at the top. Dots are transparent and trailing dots may be omitted.
Use d/b for the shaded and lit back, s/l for the flank, w/h for belly and
highlights, t/f for fin shadow and light, a for markings and e for the eye.
"""
import io
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

S = 16
FISH = {}


def fish(kind, palette, *rows):
    colours = dict(zip('dbslwhtfa', palette.split(), strict=True))
    colours['e'] = '17171b'
    if len(rows) > S or any(len(row) > S for row in rows):
        raise ValueError(f'{kind} exceeds the {S}x{S} grid')
    img = np.zeros((S, S, 4), np.uint8)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != '.':
                img[y, x] = (*bytes.fromhex(colours[ch]), 255)
    FISH[f'item/fish/{kind}.png'] = img


fish('sprat', '344859 486782 648fac 8fb9c8 c1d6d4 e1efe3 43596a 7596aa 536e82',
     '',
     '..........tt',
     '..........tf..t',
     '..........bffft',
     '........bbsbttt',
     '.....ffbslls',
     '.....bbslwst',
     '....bsllhwt',
     '...bsllwwt',
     '..bslhhwt',
     '.bbllwat',
     '.lehlwt',
     '.slwtt',
     '..tt')

fish('minnow', '484333 706745 938752 b9ac73 dcc590 f3e3b6 715339 b88e52 594d38',
     '',
     '',
     '..........tt',
     '..........tft',
     '.........bsfft',
     '........blaftt',
     '.....ffblawt',
     '....tfblawt',
     '....bslawt',
     '...bslawft',
     '..bslawtt',
     '..leawt',
     '..slwt',
     '...tt')

fish('perch', '40442a 60672d 889039 b2b64e e3ce77 f7e59b 8d4024 d46c2c 51592d',
     '',
     '.........ttt',
     '..........fft',
     '....b..b..tfft',
     '...bsbbsbbssftt',
     '...bllbasllstt',
     '...bsslaalwwd',
     '..bbsaslsawwft',
     '..bslaalwwwtt',
     '.bslsslwwdt',
     '.slhlsffwd',
     '.sehlsttd',
     '.slwwwwft',
     '..ssddtt',
     '...dt')

fish('herring', '283e59 355779 547da2 86afca cadbdc f1f2db 455977 8195ae a9c8d7',
     '..........tt',
     '..........tf',
     '..........tlf.tt',
     '.........bsffftt',
     '.....tt.bslstt',
     '....tffbslawt',
     '....tbbslhwwt',
     '....bsllawwt',
     '...bsllhwwft',
     '..bslahwwtt',
     '.bslhltwt',
     '.lehwwtt',
     '.slwwt',
     '.dsst',
     '..t')

fish('mackerel', '203e46 26575c 378184 6fb3ac bed5c8 e3edd9 365962 619397 254b54',
     '..........tt',
     '..........tf',
     '..........tsf.t',
     '........b.bffftt',
     '......bbbsasttt',
     '....bbsaallas',
     '....bslaalwwt',
     '...bbsaslhwt',
     '...bslalwwtt',
     '..bsaslhwtt',
     '.bsllsfwt',
     '.lehlwtt',
     '.slwwt',
     '.bstt',
     '..t')

fish('flounder', '624032 875d40 a87950 c69763 e2bb83 f1daae 794934 b4774b 845339',
     '',
     '..........ttt',
     '..........tfft',
     '.....tttt.sffft',
     '...tffsssbssftt',
     '..tfsslasslsb',
     '..fslalsslalsb',
     '.tfslsslalssbf',
     '.tfalshllssabt',
     '.fsslsffslssf',
     '.bslelttssbf',
     '.blelsllsbf',
     '..bsllsbbt',
     '...bbtft',
     '.....tt')

fish('brook_trout', '374332 54633e 77814c a4a165 e3bb7c f2d7a0 863e2d c96940 da8243',
     '..........tt',
     '..........tft',
     '..........tsf.t',
     '.........bsffft',
     '....bbb.bslatt',
     '....bsbbshast',
     '....bslasawwt',
     '...bbshsafwt',
     '...bslsafwwtt',
     '..bslhafwwtt',
     '.bslssffwt',
     '.lehlsftt',
     '.slwwwwt',
     '.bbsttt',
     '..d')

fish('catfish', '332c2b 504239 705e4e 97836b c8b18c e4d1ac 493834 806450 61514a',
     '',
     '..........tt',
     '..........tft',
     '.....tt...tffft',
     '.....tft.bssttt',
     '.....tfbbslst',
     '.....bbssllst',
     '....bssalwwt',
     '...bbssllwwt',
     '..bbsslttwt',
     '.bsslsffwt',
     '.blelswwtt',
     '.bsslwwt',
     't.ddbbt....t',
     't..t...tttt',
     '...tt')

fish('pike', '37472a 516331 78873c a3ab56 d7c383 f1dc9c 64462b ac743c c7bd67',
     '.........ttt',
     '..........fft',
     '......bf..tffft',
     '......bfbssfttt',
     '......bbsals',
     '.....bbslsawt',
     '.....bsaslwt',
     '....bslsawt',
     '...bbsaswwt',
     '...bslstft',
     '..bsllwwt',
     '..belsst',
     '.bswwt',
     'bswd',
     'swt',
     'dd')

fish('sea_bass', '2d3741 45515d 647786 98a5a7 c4c9c0 e2e4d3 414952 74838b 465967',
     '',
     '.........ttt',
     '..........fft',
     '....t..t..tfftt',
     '...tfttfbbsffft',
     '...tffbbslasttt',
     '...bbbsllasltt',
     '...bssllawwwt',
     '..bslllaawwft',
     '.bbsslaawwtt',
     '.bslhffwwt',
     '.lehstfwt',
     '.slwwwtt',
     '..bsstt',
     '.ddd')

fish('red_snapper', '812e2b b74131 d65842 ec8260 f4ad85 ffdbb0 972a29 da4930 f79a67',
     '..........tt',
     '..........tf',
     '..........tff.t',
     '....t.tt.bsffft',
     '....tftfbssfttt',
     '...tffbbsllst',
     '...tbbslalwwt',
     '...bsslahwwtt',
     '..bsllalwwft',
     '..slalsfftt',
     '.slhlsftwt',
     '.lealwwwt',
     '.sslwwft',
     '..dbbtt',
     '..t')

fish('eel', '403326 594933 7e693e a38d50 d5ba75 ead599 463729 705035 a67841',
     '..............t',
     '.............tf',
     '............tft',
     '............bst',
     '...........bswt',
     '.....bbbb.bslwt',
     '....bslssbslwt',
     '....bswllllwt',
     '....bswtwwtt',
     '....bswt',
     '...bslwt',
     '..bsllt',
     '.bslwt',
     '.lehlt',
     '.slwt',
     '..tt')

fish('blind_cavefish', '854953 b76870 da9390 efb8a7 f5d0ba ffe3ce a55960 dc8e83 c97679',
     '',
     '',
     '.........ttt',
     '..........fft',
     '.........sfhfft',
     '.....tt.sslfftt',
     '....tffslhlas',
     '....tssllawwft',
     '...sslhllwwtt',
     '..ssllalwwt',
     '.slhlaffwt',
     '.slhlawtt',
     '.slwwwt',
     '..bbtt')

fish('oasis_tilapia', '61432d 87653e ad8656 d1ad71 e7cb8e f9e3ac 8a3731 c55f49 906539',
     '',
     '.........ttt',
     '..........fft',
     '....tttt..tfft',
     '...tffffbbssfft',
     '..tffbbbalhlttt',
     '..tfbslsaalwt',
     '..tbbsasllwwft',
     '..bsslaalwwft',
     '.bslalslwwtt',
     '.slhlssffwt',
     '.lehlwtftt',
     '.slwwwft',
     '..bbstt',
     '...d')

fish('coral_parrotfish', '244448 227069 309b8f 59c9b4 97d9bf d3ebbd 983f59 dc6377 ed997c',
     '',
     '.........tt',
     '.........tff..t',
     '....tttt..ffftt',
     '...tfftfbbslftt',
     '...tffbsllllt',
     '..tfbslaalwwt',
     '..tbsllsfaawt',
     '..bsalllsffwt',
     '.bslaaslwwtt',
     '.slhlsbfwt',
     '.lehflwwt',
     '.ssfwwwt',
     '.awbbtt',
     '..t')

fish('lanternfish', '182137 233653 33537a 6886a1 9dacae f6f7ba 21304b 496284 79dbcf',
     '',
     '..........tt',
     '..........tf..t',
     '..........tfftt',
     '......tt.bsbttt',
     '......tfbslat',
     '.....bbssbbbt',
     '....bssbbahdt',
     '...bslbbdbtt',
     '..bslbbahdt',
     '.bbhhbdbtt',
     '.bhelahdt',
     '.bsaabd',
     '..ddd')

fish('arctic_char', '344456 495f72 708797 9cacb0 f2a581 ffdfb6 922f2b d45636 e87f54',
     '',
     '.........ttt',
     '..........tft',
     '..........tffft',
     '....tt..bbslftt',
     '....tftbshlst',
     '....tbbslaswt',
     '....bsshsawft',
     '...bslssawfft',
     '..bbshsawfft',
     '..bslssfftt',
     '.blehlwwft',
     '.bslwwwtt',
     '..bsstt',
     '..d')

fish('sturgeon', '393b33 58594c 807d64 aaa384 d1c49b f1e1b6 514639 887257 d6ccab',
     '..............tt',
     '............tfft',
     '........bbbsft',
     '.......bfblasft',
     '.......bbsawttt',
     '......bslwst',
     '.....bsaswt',
     '....bslwwt',
     '...bbsaswt',
     '...bslwwft',
     '..bsasftt',
     '..beswwt',
     '.bslwtt',
     'bslt.t',
     'bd.t')

fish('halibut', '45382c 60503d 807053 a0906a c2b18b e3d3a9 554236 8c7052 6b583b',
     '',
     '..........tt',
     '..........tff.t',
     '......ttt.bsfft',
     '....ttffbbslttt',
     '...tfbsslassb',
     '..tfbslssslabt',
     '..tbssasllssbf',
     '.tfslsslssasbt',
     '.tbslsaffssbf',
     '.bslhlstlsbf',
     '.blelellsbf',
     '.bsllsslbt',
     '..dbbbttt',
     '..dt')

fish('bluefin_tuna', '162743 1e3960 30588c 527da5 b6c7d2 e3e6dc 202f4d 3d5e89 e7a43e',
     '.......ttt',
     '.........ff',
     '.........tff..t',
     '....t....basfft',
     '....tf.bbsbsatt',
     '....tfbbsslat.t',
     '....tbbsllwwt',
     '...bbslllhwwtt',
     '..bbsslwhwwtt',
     '..bssllffwwt',
     '.bslhlttwt',
     '.blehwwtt',
     '.bslwwt',
     '..bsst',
     '..dt')

fish('ember_carp', '843727 a94727 d5652b ec9135 f6b653 ffd88a 8e3023 c74926 ffbb47',
     '',
     '.........ttt',
     '..........fft',
     '.....ttt..tffft',
     '....tfffbbslftt',
     '...tffbbsalst',
     '...tfbsalshawt',
     '..tfbslsalwwft',
     '..bssalslhwft',
     '.bsllsalwwtt',
     '.slhlffwwt',
     '.lehlstfwt',
     '.sslwwwtt',
     '..bsstt',
     '..t..t')

fish('golden_carp', '835123 a76a22 ce8c25 ebb739 f5d76a fff1b2 9c4f1e dd8122 fce586',
     '.........tt',
     '.........tfft',
     '..........tfftt',
     '.....ttt.bslfft',
     '....tfffbslsttt',
     '...tffbslhalbt',
     '..tffbslaslawt',
     '..tfbslhlshawt',
     '..bsslsalwwft',
     '.bsllalwhwtt',
     '.slhlffwwt',
     '.lehlstft',
     '.sslwwwtt',
     '..bsstt',
     '..t..t')

fish('geode_loach', '352c4b 514269 786692 a696c0 d2bad5 f2dcff 472a78 8050bd be8afa',
     '',
     '..........tt',
     '..........tf..t',
     '.......t..tffft',
     '.....t.ftbssttt',
     '.....ftafslst',
     '...t.ahfblwwt',
     '...fftbbslwt',
     '...tfbslhwt',
     '...bsslawt',
     '..bslalwt',
     '.bslhfft',
     '.lehlwt',
     '.bswwt',
     '..dt')

fish('blood_piranha', '3c3440 544d58 776e76 a19a99 dc4a33 dad0ba 691f28 ab2930 f5df95',
     '',
     '..........tt',
     '..........tf..t',
     '....ddd..btffft',
     '....bsbbbsbsttt',
     '...dbsslsslbt',
     '...bslhlslsft',
     '..dbslsslwwft',
     '..bsllbbwwfft',
     '.dbslsffwftt',
     '.bsalsftfft',
     '.baeswwftt',
     '..ddhhft',
     '.twwftt',
     '..ttt')

fish('swordfish', '292844 393959 555681 8485a8 b9bdd1 e3e3d9 302d51 565283 959ac4',
     '.......ttt',
     '.........tf...t',
     '.........tff.tt',
     '...tt....bsfft',
     '....tf..bslst',
     '....tffbslwt',
     '....tfbslhwt',
     '....bbsllwt',
     '...bbslwwtt',
     '...bslfftt',
     '...blehwt',
     '...bsltt',
     '...bd',
     '..d',
     '.d',
     'd')

fish('storm_marlin', '182741 233f60 32648a 5696b1 b7cad1 eeebcd 1e304d 385778 f4cb54',
     '........ttt',
     '...tt....tf...t',
     '...tftt..tff.tt',
     '...tffft.bafft',
     '..tffbfbbslst',
     '..tffbbslawt',
     '...tfbslahwt',
     '...tbslaawtt',
     '...bslahwtt',
     '..bblaffwt',
     '...belwtt',
     '...slwt',
     '...bd',
     '..d',
     '.d',
     'd')

fish('aurora_char', '363466 494888 576caa 64acae a2d8bf d5f0ca 433975 825eb3 52d3ac',
     '',
     '.........ttt',
     '..........tft.t',
     '..........tffft',
     '....tt..bbslttt',
     '....tftbsalsb',
     '....tfbsslawt',
     '....bbsallswt',
     '...bbsllahwft',
     '..bbsalawhft',
     '..bslalffwt',
     '.blehlwfft',
     '.bslwwwt',
     '..bsstt',
     '..d')

fish('eclipse_eel', '261f34 382d49 544264 806181 b39896 ffe6a8 302236 6b4562 eaa550',
     '..............t',
     '.............tf',
     '............tft',
     '...........tbst',
     '..........tbslt',
     '.....tttt.baht',
     '....tfbsbsaht',
     '....bslasslt',
     '....bswtaat',
     '....bswt',
     '...bahwt',
     '..bahlt',
     '.bslwt',
     '.bahlw',
     '.bslt',
     '..tt')

fish('wreck_grouper', '392b23 523e2e 75583b 98754e c79965 e8c78c 533225 895033 b56537',
     '',
     '..........ttt',
     '.....t..t.tfft',
     '....tfttfbsffft',
     '...tffbbslabttt',
     '...tfbslalsst',
     '..tfbssblslabt',
     '..tbslalsblsft',
     '.dbslsbllswft',
     '.bsbllsffwwtt',
     '.bslhlsftwt',
     '.blehlwwwt',
     '.bsllwwtt',
     '..ddbbt',
     '.bbst')

fish('fjord_kingfish', '263654 304c77 426fa6 74a3cd b6d4e0 e4ebe2 263a61 436a9c e3aa4f',
     '.........tt',
     '..........f...t',
     '.....a....ff.tt',
     '...a.fa..basfft',
     '...fafabbslatt',
     '...tffbslhlsb',
     '...tbbslsswwt',
     '...bsslalwwtt',
     '..bbsllhwwft',
     '..bslhlfftt',
     '.bslhlttwt',
     '.blehwwtt',
     '.bslwwt',
     '..bstt',
     '..d')

fish('coral_queen', '853657 b24368 d36385 ef93a0 f5c1ad ffe3b2 226767 39a799 7fd7bb',
     '........ttt',
     '.........tff..t',
     '...t.ttt..tffft',
     '..tftffftbsaftt',
     '..tfffafbsllatt',
     '..tfaaaslsfaft',
     '..tfalslsfawt',
     '..tbslssfawwt',
     '..bslssfaawft',
     '.bslhssffwtt',
     '.sllhsatwt',
     '.lehlwwfft',
     '.slwwwt.tf',
     '..bbtt...t',
     '.....t',
     '......t')

fish('abyss_angler', '151b31 222c47 344160 50607c 768196 e8e5c7 202539 3a4260 92efdb',
     '',
     '....tt....tt',
     '...t..t...tf..t',
     '..t....t..tffft',
     '.aa....tbbbsttt',
     '.ah..bbsslsbt',
     '....bbslsssbft',
     '...bbsslsbbstt',
     '..bsslsbslsbt',
     '..bhabssffbbt',
     '..babbslstwt',
     '.ddhhdslwwt',
     '....hdwwtt',
     '..hhhwwt',
     '.bswwtt',
     '..ddd')


def images():
    """Pack path (under assets/ucucraft/textures/) -> RGBA array, one per fish."""
    return {path: img.copy() for path, img in FISH.items()}


def png(array):
    buf = io.BytesIO()
    Image.fromarray(np.asarray(array, np.uint8), 'RGBA').save(buf, 'PNG', optimize=True)
    return buf.getvalue()


def export(write):
    """Writes the fish textures through items.export's write(rel, data). UcucraftItems writes their
    models and item definitions itself, from each fish's placeholder entry in config.yml."""
    for rel, img in images().items():
        write('textures/' + rel, png(img))


def preview(out, scale=8, columns=8):
    out = Path(out)
    out.mkdir(parents=True, exist_ok=True)
    imgs = list(images().items())
    cell = S * scale + 12
    rows = (len(imgs) + columns - 1) // columns
    sheet = Image.new('RGBA', (columns * cell, rows * (cell + 14)), (139, 139, 139, 255))
    pen = ImageDraw.Draw(sheet)
    for i, (rel, img) in enumerate(imgs):
        x, y = (i % columns) * cell, (i // columns) * (cell + 14)
        pen.rectangle([x + 4, y + 4, x + cell - 5, y + cell - 5], fill=(198, 198, 198, 255))
        sheet.alpha_composite(Image.fromarray(img, 'RGBA').resize((S * scale, S * scale), Image.NEAREST), (x + 6, y + 6))
        pen.text((x + 6, y + cell - 2), rel.split('/')[-1][:-4], fill=(20, 20, 20, 255))
    sheet.save(out / 'fish.png')
    return out / 'fish.png'


if __name__ == '__main__':
    print(preview(sys.argv[1] if len(sys.argv) > 1 else '.'))
