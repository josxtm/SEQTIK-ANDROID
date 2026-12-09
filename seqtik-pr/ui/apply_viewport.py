from pathlib import Path
import sys

def apply(html, css):
    def replace_one(old, new):
        nonlocal html
        if html.count(old) != 1: raise ValueError(f'Unexpected anchor: {old[:80]}')
        html = html.replace(old,new,1)
    replace_one('</style>',css+'\n</style>')
    replace_one('async function enter(){pageY=window.scrollY;', 'async function enter(preferNative=true){pageY=window.scrollY;')
    replace_one('try{if(!map.requestFullscreen)throw new Error("Fullscreen API no disponible");','try{if(!preferNative||!map.requestFullscreen)throw new Error("Modo de lienzo expandido");')
    replace_one('if(e.key==="Escape"&&map.classList.contains("packet-map-fallback"))restoreMap();});}', 'if(e.key==="Escape"&&map.classList.contains("packet-map-fallback"))restoreMap();});enter(false);}')
    # The existing viewport-derived drag clamp and stable CTM fit are retained.
    return html
if __name__ == '__main__':
    path=Path(__file__).with_name('map-viewport.css')
    Path(sys.argv[2]).write_text(apply(Path(sys.argv[1]).read_text(), path.read_text()))
