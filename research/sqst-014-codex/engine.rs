// Android-only, single invocation owns the machine. No filesystem, synthesis or mixer.
mod offline;
mod probe;
use fm1_soc::machine::{Machine, Options};
use offline::*;
use std::ffi::c_void;
struct Sink(*mut c_void);
extern "C" {
    fn deliver(ctx: *mut c_void, kind: i32, bytes: *const u8, len: usize, info: *const u64) -> i32;
}
impl Sink {
    fn send(&self, kind: i32, bytes: &[u8], info: [u64; 7]) -> Result<(), &'static str> {
        if unsafe { deliver(self.0, kind, bytes.as_ptr(), bytes.len(), info.as_ptr()) } != 1 {
            return Err("STOP");
        }
        Ok(())
    }
}
fn raw<T>(v: &[T]) -> &[u8] {
    // Only i16 and u16, little-endian ARM64.
    unsafe { std::slice::from_raw_parts(v.as_ptr().cast(), std::mem::size_of_val(v)) }
}
impl LocalPcmSink for Sink {
    fn append(&mut self, pcm: &[i16], b: BlockStamp) -> Result<(), &'static str> {
        self.send(
            2,
            raw(pcm),
            [
                b.first_frame,
                b.frames,
                b.run_cycle_lo,
                b.run_cycle_hi,
                b.dma_halves,
                0,
                0,
            ],
        )
    }
}
fn extract(img: &[u8], mut s: Sink, n: i32, v: i32, gate: i32, lead: i32, tail: i32, address: i32) -> Result<(), &'static str> {
    debug_assert_eq!((DAC_NUM, DAC_DEN), (750000, 17));
    let opts = Options {
        mhz: 240,
        jit: false,
        ..Default::default()
    };
    let mut m = Machine::from_package(img, None, &opts).map_err(|_| "FWSC")?;
    s.send(0, m.flash_base(), [0; 7])?;
    // Fixed guest time, independent of host performance. Drain startup only.
    for _ in 0..100_000 {
        m.run(20_000).map_err(|_| "BOOT")?;
        let p = &mut m.soc.periph;
        if m.soc.resets != 0 || p.midi_dropped() != 0 || p.audio.len() > 16384 {
            return Err("FAULT");
        }
        p.audio.clear();
        if p.cycles >= 720_000_000 {
            break;
        }
    }
    let lcd = &m.soc.lcd;
    let p = &m.soc.periph;
    if p.cycles < 720_000_000
        || p.audio_halves < 8
        || lcd.revision == 0
        || lcd.fb.len() != 57600
        || lcd.fb.iter().all(|&x| x == lcd.fb[0])
        || m.halted().is_some()
    {
        return Err("LCD_DMA");
    }
    s.send(
        1,
        raw(&lcd.fb),
        [
            p.cycles,
            p.audio_halves,
            lcd.revision as u64,
            m.soc.refill.starved,
            0,
            0,
            0,
        ],
    )?;
    // One guest per take. Verify the editor response synchronously before scheduling MIDI.
    let pair = [(address >> 8) as u8, address as u8];
    if !(0..=0x0d0b).contains(&address) || pair[0] == 1 || pair[1] > 11 {
        return Err("PRESET");
    }
    let mut trace = probe::select(&mut m, &pair).ok_or("USB")?;
    probe::route(&mut m, &mut trace).ok_or("ROUTE")?;
    let verified = m.soc.periph.cycles;
    s.send(4, &trace, [verified, 0, 0, 0, 0, 0, 0])?;
    // Original offline contract sends one note on channel 1, corresponding to TRACK 0.
    let t = Take {
        note: n.try_into().map_err(|_| "NOTE")?,
        velocity: v.try_into().map_err(|_| "VEL")?,
        lead_ms: lead.try_into().map_err(|_| "LEAD")?,
        gate_ms: gate.try_into().map_err(|_| "GATE")?,
        tail_ms: tail.try_into().map_err(|_| "TAIL")?,
    };
    let r = capture_selected_take(&mut m, t, &mut s, || false)?;
    if r.start != verified || m.soc.resets != 0 { return Err("FAULT"); }
    s.send(
        3,
        &[],
        [
            r.start,
            r.command_on,
            r.command_off,
            r.end,
            r.frames,
            r.halves,
            r.wall_ms as u64,
        ],
    )
}
#[no_mangle]
pub unsafe extern "C" fn lab(ctx: *mut c_void, data: *const u8, n: i32, v: i32, g: i32, lead: i32, tail: i32, address: i32) -> i32 {
    let img = std::slice::from_raw_parts(data, 610286);
    match std::panic::catch_unwind(|| extract(img, Sink(ctx), n, v, g, lead, tail, address)) {
        Ok(Ok(())) => 0,
        Ok(Err("FWSC")) => 1,
        Ok(Err("LCD_DMA")) => 2,
        Ok(Err("FAULT" | "BOOT")) => 3,
        Ok(Err("USB")) => 6,
        Ok(Err("ROUTE")) => 7,
        Ok(Err(_)) => 4,
        Err(_) => 5,
    }
}
