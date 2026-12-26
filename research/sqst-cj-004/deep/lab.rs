// Laboratory instruction streams, encodings from STOCK's machine.rs and lib.rs tests.
use fm1_core::Bus;
use fm1_soc::{machine::{Machine,Options}, XIP_BASE as X, RAM_BASE as R};
use std::time::Instant;

extern "C" { fn sample(enabled: i32); fn cpu_ns() -> u64; }

fn make(name: &str) -> Machine {
    let load = [0xd5,0xec,0x10,0x2e]; // r2=[r1-544]
    let add = [0xc3,0x21]; // r3++
    let fpu = [0x3f,0xe5,0x80,0xa9]; // r10 = r8 + r9
    let mut code = match name {
        "alu" | "irq" => add.repeat(8),
        "branch" => add.to_vec(),
        "fpu" => [fpu.repeat(8),add.to_vec()].concat(),
        "rep32" | "rep" | "repirq" => vec![0xc2,0xff,if name=="rep32" {32} else {31},0,0,0, 0x12,3, 0xc3,0x21,0xc4,0x21],
        "ram" => [add.as_slice(), &[0xd7,0xec,0x51,0x38], &load].concat().repeat(8),
        "gpio" => [add.as_slice(), &load].concat().repeat(8),
        "mixed" => [add.as_slice(), &fpu, &[0xd7,0xec,0x51,0x38], &load].concat().repeat(6),
        "alias" | "near" => vec![0xd6,0],
        _ => panic!("unknown case"),
    };
    code.extend([0xdb,0]); // goto r11
    let handler = X + code.len() as u32;
    code.extend([0xe7,0x60, 0xc5,0x21, 0x81,0]); // [r6]=r7, r5++, rti
    code.resize(512,0);
    let mut m = Machine::from_image(code,X,&Options::default());
    let c=&mut m.cpu;
    c.regs[1] = if name=="gpio" {0x50004} else {R+4096} + 544;
    c.regs[5]=R+4096+128;
    c.regs[8]=1.25f32.to_bits();
    c.regs[9]=0.5f32.to_bits();
    c.regs[11]=X;
    if matches!(name,"irq"|"repirq") {
        c.regs[5]=0;
        c.regs[6]=0x10900;
        c.regs[7]=0x4001;
        m.soc.write32(0x1eef100+7*4,3<<28);
        m.soc.write32(0x01c7_fe00+4*63,handler);
        m.soc.write32(0x10908,37);
        m.soc.write32(0x10900,1);
        c.ie=true;
        c.sreg_store[0]|=0x100;
    }
    if matches!(name,"alias"|"near") {
        c.regs[6]=R+0x8000;
        c.regs[7]=c.regs[6]+if name=="alias" {0x20000} else {0x20100};
        m.soc.write32(c.regs[6],0x00d7_21c3);
        m.soc.write32(c.regs[7],0x00d6_21c4);
    }
    m
}

fn main() {
    let args:Vec<_>=std::env::args().collect();
    let name=args[1].as_str();
    let mode=args[2].as_str();
    let mut m=make(name);
    assert!(!m.cpu.jit_on);
    if mode=="trace" {
        for i in 0..256 {
            if matches!(name,"alias"|"near") && (i==90 || i==180) {
                m.soc.write32(m.cpu.regs[6],if i==90 {0x00d7_21cd} else {0x00d7_21c3});
            }
            let n=[1,2,7,31,1023,1024,1025,7919,20000][i%9];
            m.run(n).unwrap();
            let c=&m.cpu;
            let p=&m.soc.periph;
            println!("{i} {n} {:?} {:?} {:?} {:?} {:?} {:?} {:?}",
                (c.pc,c.regs,c.insn_count,c.flags,c.sp,c.ssp,c.usp,c.rets,c.user,c.ie),
                (c.rep_start,c.rep_end,c.rep_count,c.rep_reg,c.hold_irq,&c.pred_skips,&c.irq_levels),
                (p.cycles,p.ms(),p.pending_irq(),p.any_pending(),p.next_tick_due()),
                (m.soc.ram.read32(4096),m.soc.ram.read32(0x8000)),
                (m.soc.loop_skip.skipped,m.soc.loop_skip.probes),c.plain_state(),m.halted());
        }
    } else {
        let count=if name=="alias" {16} else {120};
        m.run(20_000).unwrap();
        if mode=="profile" {unsafe {sample(1)}}
        let start=Instant::now();
        let t=unsafe {cpu_ns()};
        let mut batches=0;
        loop {
            for _ in 0..count {m.run(20_000).unwrap();}
            batches+=1;
            if mode!="profile" || start.elapsed().as_millis()>=900 {break}
        }
        let ns=unsafe {cpu_ns()}-t;
        if mode=="profile" {unsafe {sample(0)}} else {
            println!("{ns} {} {} {}",count*batches,m.cpu.insn_count,if name.contains("irq") {m.cpu.regs[5]} else {0});
        }
    }
    assert!(m.cpu1.is_none() && !m.cpu.jit_on && m.soc.periph.audio.is_empty());
    match name {
        "irq"|"repirq"=>assert!(m.cpu.regs[5]>0),
        "fpu"|"mixed"=>assert_eq!(m.cpu.regs[10],1.75f32.to_bits()),
        "rep"|"rep32"=>assert!(m.cpu.regs[3]>0 && m.cpu.regs[4]>0),
        "alias"|"near"=>assert!(m.cpu.regs[3]>0 && m.cpu.regs[4]>0),
        _=>assert!(m.cpu.regs[3]>0)
    }
}
