// Neutral PI32v2 probes only. Based on pinned PERF011 probe encodings.
// No FWSC, DAC, music, JNI, APK, device, JIT or RWX.
use fm1_soc::{machine::{Machine,Options},XIP_BASE,RAM_BASE};
use std::time::Instant;

fn main() {
  let workloads = [
    ("alu8",vec![0xc3,0x21],8,RAM_BASE+4096),
    ("alu31",vec![0xc3,0x21],31,RAM_BASE+4096),
    ("ram",vec![0xc3,0x21,0xd7,0xec,0x51,0x38,0xd5,0xec,0x10,0x2e],8,RAM_BASE+4096),
    ("gpio",vec![0xc3,0x21,0xd5,0xec,0x10,0x2e],8,0x50004)
  ];
  for (name, body, repeats, address) in workloads {
    let mut code = body.repeat(repeats);
    code.extend([0xd6,0]); // goto r6 (stock example)
    code.resize(512,0);
    for seed in [0u32,0xffff_ff80,0x7fff_ff80] {
        let options=Options{jit:false,skip_idle:false,..Options::default()};
        let mut m = Machine::from_image(code.clone(), XIP_BASE, &options);
        m.cpu.regs[1] = address + 544;
        m.cpu.regs[5] = address + 128;
        m.cpu.regs[6] = XIP_BASE;
        m.cpu.regs[3] = seed;
        for pass in 0..4 {
            let time = Instant::now();
            let mut checksum = 0u64;
            // Deliberately non-aligned budgets exercise partial micro-op blocks and tick edges.
            for i in 0..240 {
                let budget = [1,2,7,31,32,33,1023,1024,1025,19999,20000,20001][i%12];
                m.run(budget).unwrap();
                checksum = checksum.rotate_left(7) ^ m.soc.periph.cycles ^ m.cpu.insn_count ^ u64::from(m.cpu.pc);
                for r in m.cpu.regs { checksum=checksum.rotate_left(11)^u64::from(r); }
                for v in [m.cpu.flags,m.cpu.sp,m.cpu.rets] {checksum=checksum.rotate_left(13)^u64::from(v);}
                // Raw RAM reads at both effective addressing bases, without Bus tick side effects.
                for v in [m.cpu.ssp,m.cpu.usp,m.cpu.rep_count,m.soc.resets] {checksum=checksum.rotate_left(17)^u64::from(v);}
                for v in m.cpu.sreg_store {checksum=checksum.rotate_left(19)^u64::from(v);}
                if name == "ram" {
                    for addr in [4096+128,4096+544] {checksum=checksum.rotate_left(23)^u64::from(m.soc.ram.read32(addr));}
                }
                assert!(!m.cpu.jit_on && m.cpu1.is_none() && m.soc.periph.audio.is_empty());
            }
            println!("{name} {seed:08x} {pass} {checksum:016x} {} {} {} {}",time.elapsed().as_nanos(),m.cpu.insn_count,m.soc.periph.cycles,m.cpu.regs[3]);
        }
    }
  }
}
