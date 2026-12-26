// Wrap-aware conversion. Two contiguous runs allow vectorization without
// touching the order of samples, the emulated clock or the DMA schedule.
fn convert(queue: &mut VecDeque<i16>, dst: &mut [f32]) -> usize {
    let count = queue.len().min(dst.len());
    let (a,b) = queue.as_slices();
    let split = count.min(a.len());
    for (input, output) in [(&a[..split], 0..split), (&b[..count-split], split..count)] {
        for (x,y) in input.iter().zip(&mut dst[output]) {
            *y = *x as f32 * (1.0 / 32768.0);
        }
    }
    drop(queue.drain(..count));
    dst[count..].fill(0.0);
    count / 2
}

#[test]
fn exact_samples_wrap_partial_and_overflow_boundary() {
    for block in [128,256,512,1024] {
        let mut q = VecDeque::with_capacity(MAX_SAMPLES);
        let mut reference = VecDeque::new();
        let mut out = vec![f32::NAN; 2*block];
        for i in 0..=u16::MAX {
            q.push_back(i as i16);
            reference.push_back(i as i16);
            if q.len() == MAX_SAMPLES - 2 {
                assert_eq!(convert(&mut q,&mut out),block);
                for x in &out {assert_eq!(x.to_bits(),(reference.pop_front().unwrap() as f32/32768.).to_bits());}
            }
        }
        while !reference.is_empty() {
            assert_eq!(convert(&mut q,&mut out),block.min(reference.len()/2));
            for x in &out {assert_eq!(x.to_bits(),(reference.pop_front().unwrap_or(0) as f32/32768.).to_bits());}
        }
        q.extend([i16::MIN,i16::MAX]);
        assert_eq!(convert(&mut q,&mut out),1);
        assert!(out[2..].iter().all(|x| x.to_bits()==0));
        assert_eq!(convert(&mut q,&mut out),0);
        assert!(out.iter().all(|x| x.to_bits()==0));
    }
}
