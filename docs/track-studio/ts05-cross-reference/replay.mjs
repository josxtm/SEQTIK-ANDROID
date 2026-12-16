// Run from a clone with the pinned commits available. No network calls.
import {execFileSync} from "node:child_process";
import {runIntegration} from "./integration.mjs";
const pins=[
  [
    "core",
    "c3a5a05b45b61b552c0b15e5ba41511702701cb4",
    "docs/track-studio/ts02/reference.mjs",
    "641b41c805763ffa13cceebce06a3775e45b5501",
    "fixture,validate,tickToSample,sampleToTick"
  ],
  [
    "align",
    "d922911898798114e53c2a99df28d0e7be39b821",
    "docs/track-studio/ts05-preflight/alignment-vectors.mjs",
    "0238e73c0426afbe285ce672c2f446dfb799628a",
    "projectObservation"
  ],
  [
    "viewport",
    "37d252d2478aa0264b83368c99df69abb4d05707",
    "docs/track-studio/ts05-viewport/reference.mjs",
    "9ce0d69ac0b954b83e48b61f59a59f2c5f6dd467",
    "initialViewport,revealPitch,projectWindow"
  ],
  [
    "parser",
    "89a04a10e228aa49d093ff8170036b80d6590d3f",
    "docs/track-studio/ts05-ingress/reference.mjs",
    "10c5bad21ee59e9f8fd78241b8b9fb25445dbecc",
    "parseStrict,syntheticIngress"
  ],
  [
    "provenance",
    "7229e8c755657f0778c504913c3bb55779397376",
    "docs/track-studio/ts05-provenance/reference.mjs",
    "4bdd5dbd2ee356bcbceb56832b3b017f0d9a1cad",
    "ingest,invalidateTempo"
  ]
];
const api={};
for(const [name,ref,path,blob,exp] of pins){
 const object=ref+":"+path;
 if(execFileSync("git",["rev-parse",object],{encoding:"utf8"}).trim()!==blob)throw Error("pin mismatch");
 const src=execFileSync("git",["show",object],{encoding:"utf8"});
 api[name]=new Function(src.split(name==="align"?"\nconsole.log(":"\nexport {")[0]+"\nreturn {"+exp+"};")();
}
console.log(JSON.stringify(runIntegration(api),null,2));
