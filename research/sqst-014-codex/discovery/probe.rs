// Disposable Android-only guest. No real ports, note messages or host storage.
use fm1_soc::machine::{Machine, Options};

fn step(m: &mut Machine) -> Option<()> {
    m.run(20_000).ok()?;
    let p = &mut m.soc.periph;
    if m.soc.resets != 0 || p.midi_dropped() != 0 || p.audio.len() > 16384 {
        return None;
    }
    p.audio.clear();
    m.soc.usb.events.clear();
    Some(())
}

fn ask(m: &mut Machine, args: &[u8], log: &mut Vec<u8>) -> Option<()> {
    let mut msg = vec![0xf0, 0x7d, 0x46, 0x4c];
    msg.extend_from_slice(args);
    msg.push(0xf7);
    m.soc.usb.midi_send(&msg);
    let deadline = m.soc.periph.cycles + 240_000_000;
    for _ in 0..30000 {
        step(m)?;
        if m.soc.periph.cycles >= deadline || m.soc.usb.product().is_none() {
            return None;
        }
        for r in m.soc.usb.midi_take() {
            if r.starts_with(&msg[..5]) {
                if r.last() != Some(&0xf7) || r.len() > 512 || log.len()+r.len() > 32768 {
                    return None;
                }
                log.extend_from_slice(&r);
                return Some(());
            }
        }
    }
    None
}

fn session(img: &[u8], pairs: &[u8]) -> Option<Vec<u8>> {
    let opts = Options { mhz: 240, jit: false, ..Default::default() };
    let mut m = Machine::from_package(img, None, &opts).ok()?;
    select(&mut m, pairs)
}

pub fn select(m: &mut Machine, pairs: &[u8]) -> Option<Vec<u8>> {
    m.soc.usb_plug();
    for _ in 0..150000 {
        step(m)?;
        if m.soc.periph.cycles >= 720_000_000 && m.soc.usb.product().is_some() {
            let mut log = Vec::new();
            m.soc.usb.midi_take();
            ask(m, &[1], &mut log)?;
            for e in 0..14 {
                if e != 1 { ask(m, &[10,e], &mut log)?; }
            }
            ask(m, &[27,0], &mut log)?;
            for p in pairs.chunks_exact(2) {
                ask(m, &[8,p[0],p[1]], &mut log)?;
                ask(m, &[29,0], &mut log)?;
            }
            return Some(log);
        }
    }
    None
}

// JNI owns both input slices and a disjoint 32768-byte output.
#[no_mangle]
pub unsafe extern "C" fn query(img: *const u8, ids: *const u8, n: usize, out: *mut u8) -> i32 {
    let pairs = std::slice::from_raw_parts(ids,n);
    if pairs.iter().any(|&v| v >= 14) { return 0; }
    match session(std::slice::from_raw_parts(img,610286),pairs) {
        Some(log) => {
            std::ptr::copy_nonoverlapping(log.as_ptr(),out,log.len());
            log.len() as i32
        }
        None => 0
    }
}

// Felucca 1.8.4 ED_GET, scope GLOBAL, G_ROUTE. Read only on the capture guest.
pub fn route(m: &mut Machine, trace: &mut Vec<u8>) -> Option<()> {
    ask(m, &[2, 1, 14], trace)
}
