#!/usr/bin/env python3
"""Original procedural vector artwork. Local Inkscape rasterizes the same SVG."""
from pathlib import Path
import math, subprocess, xml.etree.ElementTree as ET
ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'branding'
RES=ROOT/'res'
NS='http://schemas.android.com/apk/res/android'
ET.register_namespace('android',NS)
A='{'+NS+'}'
def circle(x,y,r):
    return f'M {x-r:g},{y:g} A {r:g},{r:g} 0 1,1 {x+r:g},{y:g} A {r:g},{r:g} 0 1,1 {x-r:g},{y:g} Z'
def rect(x,y,w,h,r=0):
    return f'M {x+r:g},{y:g} H {x+w-r:g} Q {x+w:g},{y:g} {x+w:g},{y+r:g} V {y+h-r:g} Q {x+w:g},{y+h:g} {x+w-r:g},{y+h:g} H {x+r:g} Q {x:g},{y+h:g} {x:g},{y+h-r:g} V {y+r:g} Q {x:g},{y:g} {x+r:g},{y:g} Z'
bg='#20272B'
parts=[]
def add(name,d,fill,stroke=None,sw=None):
    parts.append((name,d,fill,stroke,sw))
# Body is an original stylization, not a tracing or official product graphic.
add('chassis',rect(24,33,60,43,5),'#47545B','#809096',1.25)
add('face',rect(26,35,56,38,3),'#56656C')
add('upper_plate',rect(27,36,54,13,2),'#344149')
# Two combo inputs and four line inputs, simplified in six aligned columns.
xs=[31.5,40.5,49.5,58.5,67.5,76.5]
for i,x in enumerate(xs):
    if i<2:
        add('combo'+str(i),circle(x,42.5,3.55),'#1D262B','#AFBEC0',1.05)
        add('combo_core'+str(i),circle(x,42.5,1.3),'#6C7D85')
    else:
        add('line'+str(i),circle(x,40.1,1.85),'#182228','#A0ADB0',.85)
        add('line_pair'+str(i),circle(x,45.1,1.85),'#182228','#A0ADB0',.85)
# Blue selection bank and a red status LED. Small details are not labels.
add('band',rect(27,51,54,9,1.75),'#263942')
for i,x in enumerate([30,39,48,57,66]):
    add('selector'+str(i),rect(x,53,6.6,4.7,.9),'#88ACBD' if i in (0,2,4) else '#637D89')
add('status_led',circle(77,55.3,1.9),'#F48F85')
# Six recognizable encoders with warm orange rings, equal optical weight.
for i,x in enumerate(xs):
    add('ring'+str(i+1),circle(x,66.1,3.7),'#222C31','#F1A550',1.55)
    add('cap'+str(i+1),circle(x,66.1,2.4),'#414F56')
    # Angled marker, same direction on all six (pure illustration).
    add('index'+str(i+1),f'M {x:g},64.05 L {x:g},65.7','none','#F7D2A0',.8)
# bottom lip adds a small physical sense of depth
add('lip',rect(34,73,40,1.15,.575),'#292F32')
def svg(viewbox,background):
    root=ET.Element('svg',{'xmlns':'http://www.w3.org/2000/svg','viewBox':viewbox,'width':'108','height':'108','role':'img','aria-label':'L6 Studio mixer'})
    if background:
        x,y,w,h,r=background
        ET.SubElement(root,'path',{'id':'background','d':rect(x,y,w,h,r),'fill':bg})
    for name,d,fill,stroke,sw in parts:
        a={'id':name,'d':d,'fill':fill}
        if stroke:a.update({'stroke':stroke,'stroke-width':str(sw),'stroke-linecap':'round','stroke-linejoin':'round'})
        ET.SubElement(root,'path',a)
    return ET.tostring(root,encoding='unicode')
def write_xml(path,el):
    path.parent.mkdir(parents=True,exist_ok=True)
    ET.indent(el,space='    ')
    ET.ElementTree(el).write(path,encoding='utf-8',xml_declaration=True)
def vector(file,mono=False):
    v=ET.Element('vector',{A+'width':'108dp',A+'height':'108dp',A+'viewportWidth':'108',A+'viewportHeight':'108'})
    if mono:
        # White silhouette with transparent portholes and dial rings. evenOdd
        # makes the six encoders separable when system tints themed icons.
        shell=rect(24,33,60,43,5)+ ' ' + ' '.join(circle(x,66.1,3.9) for x in xs) + ' ' + ' '.join(circle(x,42.5,2.6) for x in xs) + ' ' + rect(28,52,52,7,1.5)
        ET.SubElement(v,'path',{A+'name':'silhouette',A+'pathData':shell,A+'fillColor':'#FFFFFFFF',A+'fillType':'evenOdd'})
        for i,x in enumerate(xs):
            ET.SubElement(v,'path',{A+'name':'mono_ring'+str(i),A+'pathData':circle(x,66.1,2.4),A+'fillColor':'#FFFFFFFF'})
    else:
        for name,d,fill,stroke,sw in parts:
            a={A+'name':name,A+'pathData':d,A+'fillColor':fill if fill!='none' else '#00000000'}
            if stroke:a.update({A+'strokeColor':stroke,A+'strokeWidth':str(sw),A+'strokeLineCap':'round',A+'strokeLineJoin':'round'})
            ET.SubElement(v,'path',a)
    write_xml(file,v)
OUT.mkdir(exist_ok=True)
(OUT/'l6-studio-icon.svg').write_text(svg('15 15 78 78',(15,15,78,78,15))+'\n')
# Full uncropped adaptive preview (Android uses a plain color background).
(OUT/'l6-studio-foreground.svg').write_text(svg('0 0 108 108',None)+'\n')
round_svg=svg('15 15 78 78',None).replace('<path id="chassis"',f'<path id="background" d="{circle(54,54,39)}" fill="{bg}" /><path id="chassis"',1)
(OUT/'l6-studio-icon-round.svg').write_text(round_svg+'\n')
vector(RES/'drawable/l6_icon_foreground.xml')
vector(RES/'drawable/l6_icon_monochrome.xml',True)
color=ET.Element('resources');ET.SubElement(color,'color',{'name':'l6_icon_background'}).text=bg
write_xml(RES/'values/l6_icon_colors.xml',color)
for api in (26,33):
    for name in ('ic_launcher','ic_launcher_round'):
        a=ET.Element('adaptive-icon')
        ET.SubElement(a,'background',{A+'drawable':'@color/l6_icon_background'})
        ET.SubElement(a,'foreground',{A+'drawable':'@drawable/l6_icon_foreground'})
        if api==33:ET.SubElement(a,'monochrome',{A+'drawable':'@drawable/l6_icon_monochrome'})
        write_xml(RES/f'mipmap-anydpi-v{api}/{name}.xml',a)
for d,n in [('ldpi',36),('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    folder=RES/f'mipmap-{d}';folder.mkdir(parents=True,exist_ok=True)
    for name,src in [('ic_launcher','l6-studio-icon.svg'),('ic_launcher_round','l6-studio-icon-round.svg')]:
        subprocess.run(['inkscape',str(OUT/src),'--export-type=png',f'--export-width={n}',f'--export-height={n}',f'--export-filename={folder/name}.png'],check=True,capture_output=True)
subprocess.run(['inkscape',str(OUT/'l6-studio-icon.svg'),'--export-type=png','--export-width=512','--export-height=512',f'--export-filename={OUT/"l6-studio-icon-preview.png"}'],check=True,capture_output=True)
