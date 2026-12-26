//! Candidate adapter to the already pinned STOCK fm1-soc. No engine reimplementation.
//! Only ARM64 Android, calling process must be admitted FM1-TABLET-REF-001.
//! The caller owns a fresh Machine verified from the original firmware, resources and preset setup.
//! Nothing in this adapter opens a file, network, AudioTrack or physical device.
#![cfg(all(target_os = "android", target_arch = "aarch64"))]
use fm1_soc::{machine::Machine, Action};
use std::time::{Duration, Instant};

pub const DAC_NUM: u32 = 750_000;
pub const DAC_DEN: u32 = 17;
const CLOCK: u64 = 240_000_000;
const MAX_FRAMES: u64 = 15 * 44_118;
const MAX_CHUNK_SAMPLES: usize = 16_384;
const MAX_WALL: Duration = Duration::from_secs(180);
const MAX_CALLS: u64 = 100_000;

#[derive(Clone, Copy)]
pub struct Take {
    pub note: u8,
    pub velocity: u8,
    pub lead_ms: u32,
    pub gate_ms: u32,
    pub tail_ms: u32,
}
#[derive(Clone, Copy)]
pub struct BlockStamp {
    pub first_frame: u64,
    pub frames: u64,
    pub run_cycle_lo: u64, // observed bounds, never label as exact acoustic onset
    pub run_cycle_hi: u64,
    pub dma_halves: u64,
}
pub struct TakeReport {
    pub start: u64,
    pub command_on: u64,
    pub command_off: u64,
    pub end: u64,
    pub frames: u64,
    pub halves: u64,
    pub wall_ms: u128,
}
/// Sink must be bound to admitted local SAF writer. All payload is PCM16 stereo L/R.
/// No simulated fallback, padding, resampling, normalization or generated audio.
pub trait LocalPcmSink {
    fn append(&mut self, pcm: &[i16], stamp: BlockStamp) -> Result<(), &'static str>;
}
/// Supervisor is responsible for exclusive lease, verified preset, pins, actual tablet identity,
/// network/backup isolation, hard process deadline and joins. On ANY error discard attempt;
/// no marker or playable asset. Not a real-time output path.
pub fn capture_selected_take(
    machine: &mut Machine,
    take: Take,
    sink: &mut impl LocalPcmSink,
    cancelled: impl Fn() -> bool,
) -> Result<TakeReport, &'static str> {
    let ms = u64::from(take.lead_ms) + u64::from(take.gate_ms) + u64::from(take.tail_ms);
    if take.note > 127 || !(1..=127).contains(&take.velocity)
        || !(200..=1000).contains(&take.lead_ms) || !(100..=4000).contains(&take.gate_ms)
        || !(200..=8000).contains(&take.tail_ms) || ms > 14_000 {
        return Err("RECIPE");
    }
    if machine.cpu.jit_on || machine.cpu1.as_ref().is_some_and(|c| c.jit_on)
        || machine.soc.periph.hz != CLOCK || machine.soc.periph.cycle_ticks != 1
        || !machine.soc.periph.audio.is_empty() || !machine.soc.periph.script.is_empty()
        || machine.halted().is_some() || cancelled() {
        return Err("NOT_READY");
    }
    let start = machine.soc.periph.cycles;
    let on = start.checked_add(u64::from(take.lead_ms) * 240_000).ok_or("CYCLE")?;
    let off = on.checked_add(u64::from(take.gate_ms) * 240_000).ok_or("CYCLE")?;
    let end = off.checked_add(u64::from(take.tail_ms) * 240_000).ok_or("CYCLE")?;
    let max_end = start.checked_add(15 * CLOCK).ok_or("CYCLE")?;
    let initial_halves = machine.soc.periph.audio_halves;
    let initial_drop = machine.soc.periph.midi_dropped();
    let initial_midi_room = machine.soc.periph.midi_room();
    if initial_midi_room < 6 { return Err("MIDI_QUEUE"); }
    let initial_starved = machine.soc.refill.starved;
    let initial_reset = machine.soc.resets;
    let wall = Instant::now();
    for b in [0x90, take.note, take.velocity] {
        machine.soc.periph.schedule(on, Action::Midi { b });
    }
    for b in [0x80, take.note, 0] {
        machine.soc.periph.schedule(off, Action::Midi { b });
    }
    // schedule() is guest clock-based; UART delivery is serialized by the emulated UART.
    // Machine.run(n) counts instructions, not audio frames or wall-time.
    let mut frames = 0u64;
    let mut calls = 0u64;
    while machine.soc.periph.cycles < end {
        if cancelled() { return Err("CANCELLED"); }
        if wall.elapsed() >= MAX_WALL || calls >= MAX_CALLS { return Err("TIMEOUT"); }
        let lo = machine.soc.periph.cycles;
        let before = machine.soc.periph.audio_halves;
        machine.run(20_000).map_err(|_| "MACHINE_HALT")?;
        calls += 1;
        let hi = machine.soc.periph.cycles;
        if hi <= lo || hi > max_end || machine.cpu.jit_on
            || machine.cpu1.as_ref().is_some_and(|c| c.jit_on)
            || machine.soc.periph.midi_dropped() != initial_drop
            || machine.soc.refill.starved != initial_starved || machine.soc.resets != initial_reset
            || cancelled() || wall.elapsed() >= MAX_WALL {
            return Err("CANCELLED_OR_ENGINE_FAULT");
        }
        let halves = machine.soc.periph.audio_halves.checked_sub(before).ok_or("HALF_COUNTER")?;
        let pcm = &mut machine.soc.periph.audio;
        if pcm.len() % 2 != 0 || pcm.len() > MAX_CHUNK_SAMPLES
            || (pcm.is_empty() != (halves == 0)) { return Err("PCM_GEOMETRY"); }
        if !pcm.is_empty() {
            let count = pcm.len() as u64 / 2;
            if frames.checked_add(count).ok_or("FRAME_COUNTER")? > MAX_FRAMES { return Err("PCM_LIMIT"); }
            sink.append(pcm, BlockStamp { first_frame: frames, frames: count,
                run_cycle_lo: lo, run_cycle_hi: hi, dma_halves: halves })?;
            frames += count;
            pcm.clear();
        }
    }
    if frames == 0 || cancelled() || machine.halted().is_some()
        || !machine.soc.periph.script.is_empty() || machine.soc.periph.midi_room() != initial_midi_room
        || wall.elapsed() >= MAX_WALL {
        return Err("INCOMPLETE");
    }
    Ok(TakeReport { start, command_on: on, command_off: off,
        end: machine.soc.periph.cycles, frames, halves: machine.soc.periph.audio_halves - initial_halves,
        wall_ms: wall.elapsed().as_millis() })
}
