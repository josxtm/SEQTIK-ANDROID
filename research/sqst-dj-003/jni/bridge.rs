//! Candidate C ABI wrapping the original fm1-soc API. Not linked or executed in SQST-003.
//! Caller owns a single thread-confined handle. No JIT, no hardware, no persistence.
use fm1_soc::{machine::{Machine,Options},Action};
use std::{collections::VecDeque,panic::{catch_unwind,AssertUnwindSafe},ptr,slice};
const FW_LEN: usize=610286;
const MAX_FRAMES: usize=1024;
const MAX_SAMPLES: usize=16384;
struct Session { machine: Machine, queue: VecDeque<i16>, fault: bool }
// Java verifies the exact SHA; admission remains external and mandatory. This ABI is not a security boundary.
#[no_mangle]
pub unsafe extern "C" fn sqst_engine_create(data:*const u8,len:usize)->*mut std::ffi::c_void {
 if data.is_null() || len!=FW_LEN {return ptr::null_mut()}
 catch_unwind(AssertUnwindSafe(||{
  let img=unsafe{slice::from_raw_parts(data,len)};
  let options=Options{mhz:240,jit:false,..Default::default()};
  match Machine::from_package(img,None,&options){Ok(machine)=>Box::into_raw(Box::new(Session{machine,queue:VecDeque::new(),fault:false})).cast(),Err(_)=>ptr::null_mut()}
 })).unwrap_or(ptr::null_mut())
}
#[no_mangle]
pub unsafe extern "C" fn sqst_engine_midi(handle:*mut std::ffi::c_void,status:u8,a:u8,b:u8)->i32{
 if handle.is_null()||!matches!(status&0xf0,0x80|0x90|0xb0)||a>127||b>127{return -1}
 let s=unsafe{&mut *handle.cast::<Session>()};if s.fault{return -2}
 match catch_unwind(AssertUnwindSafe(||{for byte in [status,a,b]{s.machine.soc.periph.apply(&Action::Midi{b:byte});}})){Ok(())=>0,Err(_)=>{s.fault=true;-3}}
}
#[no_mangle]
pub unsafe extern "C" fn sqst_engine_render(handle:*mut std::ffi::c_void,frames:u32,out:*mut f32,capacity:usize)->i32{
 let n=frames as usize;if handle.is_null()||out.is_null()||n==0||n>MAX_FRAMES||capacity<n*2{return -1}
 let s=unsafe{&mut *handle.cast::<Session>()};if s.fault{return -2}
 let result=catch_unwind(AssertUnwindSafe(||{
  let mut spent=0u32;
  while s.queue.len()<2*n && spent<20_000_000 {
   if s.machine.run(20_000).is_err(){return -3}
   spent+=20_000;
   let incoming=&mut s.machine.soc.periph.audio;
   if incoming.len()%2!=0||s.queue.len()+incoming.len()>MAX_SAMPLES{return -4}
   s.queue.extend(incoming.drain(..));
  }
  let real=n.min(s.queue.len()/2);
  let dst=unsafe{slice::from_raw_parts_mut(out,n*2)};
  for x in dst.iter_mut().take(real*2){*x=s.queue.pop_front().unwrap_or(0) as f32/32768.0}
  // Tail is explicitly zeroed but not counted as real frames.
  dst[real*2..].fill(0.0);real as i32
 }));
 match result{Ok(v) if v>=0=>v,Ok(v)=>{s.fault=true;v},Err(_)=>{s.fault=true;-5}}
}
#[no_mangle]
pub unsafe extern "C" fn sqst_engine_diag(handle:*mut std::ffi::c_void,out:*mut u64,capacity:usize)->i32{
 if handle.is_null()||out.is_null()||capacity<3{return -1}
 let s=unsafe{&mut *handle.cast::<Session>()};let d=unsafe{slice::from_raw_parts_mut(out,3)};
 d[0]=s.machine.soc.periph.ms();d[1]=s.machine.soc.refill.starved;d[2]=(s.fault||s.machine.halted().is_some()) as u64;0
}
#[no_mangle]
pub unsafe extern "C" fn sqst_engine_close(handle:*mut std::ffi::c_void){if !handle.is_null(){let _=catch_unwind(AssertUnwindSafe(||unsafe{drop(Box::from_raw(handle.cast::<Session>()))}));}}
