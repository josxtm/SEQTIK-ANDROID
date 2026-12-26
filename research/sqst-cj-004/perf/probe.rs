// PI32v2 encodings from STOCK machine.rs tests. No firmware or DAC.
use fm1_soc::{machine::{Machine,Options},XIP_BASE,RAM_BASE};
use std::time::Instant;

fn main() {
    for (name, body, address) in [
        ("alu", vec![0xc3,0x21], RAM_BASE+4096),
        ("ram", vec![0xc3,0x21,0xd7,0xec,0x51,0x38,0xd5,0xec,0x10,0x2e], RAM_BASE+4096),
        ("gpio", vec![0xc3,0x21,0xd5,0xec,0x10,0x2e], 0x50004),
    ] {
        let mut code = body.repeat(8);
        code.extend([0xd6,0]); // goto r6
        code.resize(512,0);
        let mut m = Machine::from_image(code, XIP_BASE, &Options::default());
        m.cpu.regs[1] = address + 544;
        m.cpu.regs[5] = address + 128;
        m.cpu.regs[6] = XIP_BASE;
        for pass in 0..6 {
            let start = Instant::now();
            let mut checksum = 0u64;
            for _ in 0..400 {
                m.run(20_000).unwrap();
                checksum = checksum.rotate_left(7) ^ m.soc.periph.cycles ^ m.cpu.insn_count ^ u64::from(m.cpu.pc);
                for r in m.cpu.regs { checksum = checksum.rotate_left(11) ^ u64::from(r); }
            }
            assert!(!m.cpu.jit_on && m.cpu1.is_none() && m.soc.periph.audio.is_empty());
            assert!(m.cpu.regs[3]>0);
            if name=="ram" {assert!(m.cpu.regs[3]-m.cpu.regs[2]<=1);}
            println!("{name} {pass} {checksum:016x} {}",start.elapsed().as_nanos());
        }
    }
}
