import { Lexeme, check, fields, integer } from './json.mjs';

export function nearest(n, d) {
  const remainder = ((n % d) + d) % d;
  return (n - remainder) / d + (2n * remainder >= d ? 1n : 0n);
}
function seconds(x, code = 'SECONDS') {
  check(x instanceof Lexeme, code);
  const m = /^(-?)(0|[1-9]\d{0,8})(?:\.(\d{1,18}))?(?:[eE]([+-]?\d{1,2}))?$/.exec(x.raw);
  check(m, code);
  const [, sign, whole, fraction = '', exponent = '0'] = m;
  check(Math.abs(Number(exponent)) <= 18, code);
  const magnitude = BigInt(whole + fraction);
  check(!sign || magnitude === 0n, code);
  const scale = fraction.length - Number(exponent);
  return [magnitude * 10n ** BigInt(Math.max(0, -scale)), 10n ** BigInt(Math.max(0, scale))];
}

// Integrate without resetting the fractional sample at a tempo boundary.
export function grid(project, tempo) {
  fields(tempo, 'revision map');
  const { map, revision } = tempo;
  check(typeof revision === 'string' && revision.length && Array.isArray(map) && map.length && map.length <= 128, 'TEMPO');
  let n = 0n, d = 1n, previous = -1;
  const segments = map.map((item, i) => {
    fields(item, 'tick bpm');
    const tick = integer(item.tick, previous + 1, project.ticks - 1);
    check((i || tick === 0) && tick % 3840 === 0, 'BOUNDARY');
    previous = tick;
    check(typeof item.bpm === 'string' && /^[1-9]\d{1,2}(?:\.\d{1,3})?$/.test(item.bpm), 'BPM');
    const [whole, fraction = ''] = item.bpm.split('.');
    const milli = Number(whole + fraction.padEnd(3, '0'));
    check(milli >= 30000 && milli <= 300000, 'BPM');
    const rate = 960n * BigInt(milli);
    const step = BigInt(project.rate) * 60000n * d;
    n *= rate;
    d *= rate;
    const segment = {tick, n, d, step};
    const next = i + 1 === map.length ? project.ticks : integer(map[i + 1].tick, tick + 1, project.ticks - 1);
    n += BigInt(next - tick) * step;
    let a = n, b = d;
    while (b) [a, b] = [b, a % b];
    n /= a;
    d /= a;
    return segment;
  });
  function sample(tick) {
    const s = segments.findLast(v => v.tick <= tick);
    return Number(nearest(s.n + BigInt(tick - s.tick) * s.step, s.d));
  }
  function tick(p) {
    let lo = 0, hi = project.ticks;
    while (lo < hi) {
      const mid = Math.floor((lo + hi) / 2);
      if (sample(mid) < p) lo = mid + 1;
      else hi = mid;
    }
    return lo && p - sample(lo - 1) < sample(lo) - p ? lo - 1 : lo;
  }
  return {sample, tick, revision, end: sample(project.ticks)};
}

export function preview(samples, clock) {
  const base = {revision: clock.revision, exportable: false};
  if (samples[1] > clock.end) return {...base, status: 'OUTSIDE_TEMPO_VIEW'};
  const ticks = samples.map(clock.tick);
  const residuals = samples.map((p, i) => p - clock.sample(ticks[i]));
  return {...base, ticks, residuals, status: ticks[0] === ticks[1] ? 'TICK_COLLAPSE' : 'PREVIEW_ONLY'};
}
function residual(n,d) {
  if (!n) return '0';
  let a = n < 0n ? -n : n, b = d;
  while (b) [a,b] = [b,a%b];
  return (n > 0n ? '+' : '') + (n/a) + '/' + (d/a);
}
export function projectRow(row, asset, project, clocks) {
  const [a,b] = seconds(row.onset), [c,d] = seconds(row.end);
  const rate = BigInt(asset.rate);
  check(a*d < b*c && c*rate <= BigInt(asset.frames)*d, 'INTERVAL');
  if (row.duration !== null) check(seconds(row.duration, 'DURATION')[0] > 0n, 'DURATION');
  const frames = [Number(nearest(a*rate,b)), Number(nearest(c*rate,d))];
  const source = {frames, exactEnd:c*rate === BigInt(asset.frames)*d,
    frameErrors:[residual(a*rate-BigInt(frames[0])*b,b), residual(c*rate-BigInt(frames[1])*d,d)]};
  if (frames[0] === frames[1]) return {...source, status:'FRAME_COLLAPSE'};
  const anchor = asset.anchor;
  if (!anchor?.proved) return {...source, status:'BLOCKED_ALIGNMENT'};
  const samples = frames.map(s => anchor.sample + Number(nearest(BigInt(s-anchor.frame)*BigInt(project.rate), rate)));
  const sampleErrors = frames.map((f,i)=>residual(BigInt(f-anchor.frame)*BigInt(project.rate) -
    BigInt(samples[i]-anchor.sample)*rate,rate));
  if (samples[0] < 0 || samples[1] > project.samples || samples[0] >= samples[1])
    return {...source, samples, sampleErrors, status:'NO_PROJECTION'};
  const views = clocks.map(clock => preview(samples, clock));
  return {...source, samples, sampleErrors, views, status:views[0].status};
}
