// Adapted from #54 (37d252d). The viewport is independent of the musical clock.
function viewport(top, rows) {
  const size = Math.max(8, Math.min(24, rows));
  const high = Math.max(size-1, Math.min(127, top));
  return {top:high, bottom:high-size+1, rows:size};
}
function limits(track) {
  return track.notes.reduce(({low,high},n) => ({
    low:Math.min(low,n.pitch), high:Math.max(high,n.pitch)
  }), {low:127, high:0});
}
function initialViewport(track) {
  if (!track.notes.length) return viewport(71,8);
  const {low,high} = limits(track);
  return viewport(Math.min(low+7,high+2),8);
}
function revealPitch(view, pitch) {
  const top = pitch > view.top ? pitch : pitch < view.bottom ? pitch+view.rows-1 : view.top;
  return viewport(top,view.rows);
}
function projectWindow(track, start, end, view) {
  const visible = track.notes.filter(n => n.startTick < end && n.startTick+n.durationTicks > start)
    .sort((a,b) => a.startTick-b.startTick || a.pitch-b.pitch || (a.id<b.id ? -1 : a.id>b.id ? 1 : 0));
  const rows = Array.from({length:view.rows}, (_,i) => ({pitch:view.top-i, notes:[]}));
  let above = 0, below = 0;
  for (const n of visible) {
    if (n.pitch > view.top) above++;
    else if (n.pitch < view.bottom) below++;
    else rows[view.top-n.pitch].notes.push(n);
  }
  return {rows, above, below, empty:track.notes.length === 0};
}
function arrangeY(pitch, {low,high}) {
  return high===low ? 0.5 : 0.1+0.8*(high-pitch)/(high-low);
}
