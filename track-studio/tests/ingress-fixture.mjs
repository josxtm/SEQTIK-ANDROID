// Fixed synthetic fixture only; the "assets" are descriptors, not WAV data.
const shaA="a".repeat(64),shaB="b".repeat(64);
export const assets=[
  {id:"s44",byteSha256:shaA,sampleRate:44100,channels:2,frameCount:441000},
  {id:"s48",byteSha256:shaB,sampleRate:48000,channels:2,frameCount:10552257}
];
export const alignment=[
  {assetId:"s44",anchorSourceFrame:441,anchorProjectSample:1000},
  {assetId:"s48",anchorSourceFrame:0,anchorProjectSample:0}
];
const producer={module:"synthetic-test",runId:"ts-dj-003-r1",fixtureId:"ts57-synthetic",fixtureRevision:"r1"};
export const context={synthetic:true,principal:"lab-synthetic",producer,assets,alignment,
  project:{id:"ts02-synthetic",revision:"r1",tempoRevision:"t1",sampleRate:48000,durationSamples:10552257,
    ppqn:960,durationTicks:491520,tempoMap:[{tick:0,bpm:"141"},{tick:245760,bpm:"138.5"}],trackIds:["midi-3","midi-4"]}};
export const batch={schema:"seqtik.synthetic-ingress/v1",batchId:"b1",projectId:context.project.id,
  baseRevision:"r1",producer,assets,alignment,observations:[
    {id:"unknown",assetId:"s44",trackId:"midi-3",startFrame:882,endFrame:1764,pitch:24,
      velocity:null,confidence:null,selectionState:"BLOCKED_FOR_SELECTION"},
    {id:"cross-tempo",assetId:"s48",trackId:"midi-3",startFrame:5226383,endFrame:5231535,pitch:60,
      velocity:90,confidence:.7,selectionState:"CANDIDATE"},
    {id:"tiny",assetId:"s48",trackId:"midi-4",startFrame:0,endFrame:1,pitch:127,
      velocity:80,confidence:.8,selectionState:"CANDIDATE"}
  ]};
export const bytes=new TextEncoder().encode(JSON.stringify(batch));
// Independent pin for this sealed, bundled sample, never computed from arbitrary user input.
export const receipt={synthetic:true,principal:"lab-synthetic",
  rawSha256:"bec41fc720ca9f6106488e75c3adc2b55c22bce8a178bf61fa5f163df0d3e452"};
export const expected={startProjectSample:1480,endProjectSample:2440,tempoBoundary:245760,
  unknownConfidence:null,tiny:"TICK_COLLAPSE"};
