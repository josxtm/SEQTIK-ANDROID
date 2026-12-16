// TS-05 synthetic ingress reference. No filesystem/network/producer integration.
const LIMIT=16*1024*1024;
const INTEGERS=new Set(["schemaVersion","ppqn","durationTicks","sampleRate","tick","numerator","denominator","channels","sampleCount","channel","startTick","pitch","velocity","startProjectSample","sourceStartSample","sourceSampleCount","frameCount"]);
function fail(code){throw new Error(code)}
function utf8(bytes){
  if(!(bytes instanceof Uint8Array))fail("BYTES_REQUIRED");
  if(bytes.length>LIMIT)fail("BYTE_LIMIT");
  let parts=[],buf=[];
  for(let i=0;i<bytes.length;){
    let a=bytes[i++],cp=a,n=0,min=0;
    if(a>=0xc2&&a<=0xdf){cp=a&31;n=1;min=128}
    else if(a>=0xe0&&a<=0xef){cp=a&15;n=2;min=2048}
    else if(a>=0xf0&&a<=0xf4){cp=a&7;n=3;min=65536}
    else if(a>127)fail("INVALID_UTF8");
    while(n--){if(i>=bytes.length||(bytes[i]&192)!==128)fail("INVALID_UTF8");cp=(cp<<6)|(bytes[i++]&63)}
    if(cp<min||cp>0x10ffff||(cp>=0xd800&&cp<=0xdfff))fail("INVALID_UTF8");
    if(cp<=65535)buf.push(cp);else {cp-=65536;buf.push(0xd800+(cp>>10),0xdc00+(cp&1023))}
    if(buf.length>=8192){parts.push(String.fromCharCode(...buf));buf=[]}
  }
  parts.push(String.fromCharCode(...buf));return parts.join("");
}
function scalarString(s){
  for(let j=0;j<s.length;j++){
    const c=s.charCodeAt(j);
    if(c>=0xd800&&c<=0xdbff){const d=s.charCodeAt(++j);if(!(d>=0xdc00&&d<=0xdfff))fail("UNPAIRED_SURROGATE")}
    else if(c>=0xdc00&&c<=0xdfff)fail("UNPAIRED_SURROGATE");
  }return s;
}
function parseStrict(bytes){
  const s=utf8(bytes);let i=0,nodes=0;
  const ws=()=>{while(i<s.length&&(" \r\n\t".includes(s[i])))i++};
  function string(){
    if(s[i]!=='"')fail("JSON_SYNTAX");
    const start=i++;
    while(i<s.length){const c=s[i++];if(c==="\\"){if(i>=s.length)fail("JSON_SYNTAX");i++;continue}
      if(c==='"'){let v;try{v=JSON.parse(s.slice(start,i))}catch{fail("JSON_SYNTAX")}return scalarString(v)}
      if(c.charCodeAt(0)<32)fail("JSON_SYNTAX");
    }fail("JSON_SYNTAX");
  }
  function value(depth,key){
    ws();if(++nodes>2000000)fail("NODE_LIMIT");const c=s[i];
    if(c==="{"||c==="["){
      if(depth>16)fail("DEPTH_LIMIT");
      i++;ws();const obj=c==="{",end=obj?"}":"]",out=obj?Object.create(null):[];
      const seen=obj?new Set():null;
      if(s[i]===end){i++;return out}
      for(;;){
        ws();let k;
        if(obj){k=string();if(seen.has(k))fail("DUPLICATE_KEY");seen.add(k);ws();if(s[i++]!==":")fail("JSON_SYNTAX")}
        const v=value(depth+1,k);
        if(obj)out[k]=v;else out.push(v);
        ws();const sep=s[i++];if(sep===end)return out;if(sep!==",")fail("JSON_SYNTAX");
      }
    }
    if(c==='"')return string();
    for(const [literal,v] of [["true",true],["false",false],["null",null]])if(s.startsWith(literal,i)){i+=literal.length;return v}
    if(c==="-"||(c>="0"&&c<="9")){
      const re=/-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?/y;re.lastIndex=i;
      const m=re.exec(s);if(!m)fail("JSON_SYNTAX");i=re.lastIndex;const token=m[0];
      if(INTEGERS.has(key)&&! /^-?(?:0|[1-9]\d*)$/.test(token))fail("NON_INTEGER_TOKEN");
      if(/^-?(?:0|[1-9]\d*)$/.test(token)){
        if(token.length>17||BigInt(token)>9007199254740991n||BigInt(token)<-9007199254740991n)fail("UNSAFE_INTEGER");
      }
      const n=Number(token);if(!Number.isFinite(n))fail("NONFINITE");
      if(INTEGERS.has(key)&&!Number.isSafeInteger(n))fail("UNSAFE_INTEGER");
      return n;
    }fail("JSON_SYNTAX");
  }
  const out=value(1);ws();if(i!==s.length)fail("JSON_SYNTAX");return out;
}
function syntheticIngress(bytes,validate){
  const p=parseStrict(bytes);
  if(!p||Array.isArray(p)||typeof p!=="object")fail("PROJECT_REQUIRED");
  if(!p.analysis||p.analysis.origin!=="synthetic")fail("SYNTHETIC_ONLY");
  validate(p);
  return p;
}
// Test-only UTF-8 encoder; all strings supplied here are scalar strings.
function encode(s){const a=[];for(const c of s){const n=c.codePointAt(0);if(n<128)a.push(n);else if(n<2048)a.push(192|(n>>6),128|(n&63));else if(n<65536)a.push(224|(n>>12),128|((n>>6)&63),128|(n&63));else a.push(240|(n>>18),128|((n>>12)&63),128|((n>>6)&63),128|(n&63))}return Uint8Array.from(a)}
function runTests(fixture,validate){
 let count=0;const check=(ok,name)=>{if(!ok)throw Error(name);count++};
 const parse=s=>parseStrict(encode(s));
 const reject=(f,code)=>{let actual;try{f()}catch(e){actual=e.message}check(actual===code,code+" got "+actual)};
 const invalid=[
 ['{"tracks":[],"tracks":[]}',"DUPLICATE_KEY"],
 ['{"observation":{"id":"a","\\u0069d":"b"}}',"DUPLICATE_KEY"],
 ['{"frameCount":9007199254740993}',"UNSAFE_INTEGER"],
 ['{"frameCount":1e0}',"NON_INTEGER_TOKEN"],
 ['{"confidence":1e999}',"NONFINITE"],
 ['{"id":"\\uD800"}',"UNPAIRED_SURROGATE"],
 ['{"id":"\\uDC00"}',"UNPAIRED_SURROGATE"],
 ['{"confidence":NaN}',"JSON_SYNTAX"],
 ['{"a":1,}',"JSON_SYNTAX"],['[1,]',"JSON_SYNTAX"],
 ['{"a":01}',"JSON_SYNTAX"],['{"a":1.}',"JSON_SYNTAX"],
 ['{"a":true}x',"JSON_SYNTAX"],['{"a":"\\q"}',"JSON_SYNTAX"],
 ['{"pitch":1.0}',"NON_INTEGER_TOKEN"],['{"tick":1e2}',"NON_INTEGER_TOKEN"],
 ['{"x":-9007199254740992}',"UNSAFE_INTEGER"]
 ];
 for(const [s,c] of invalid)reject(()=>parse(s),c);
 check(parse('{"observation":{"id":"a"},"asset":{"id":"b"}}').asset.id==="b","scope");
 check(parse('{"x":"\\uD83D\\uDE00"}').x.codePointAt(0)===0x1f600,"pair");
 check(parse('{"x":"á🎵"}').x==="á🎵","utf8");
 check(Object.getPrototypeOf(parse('{"__proto__":{"x":1}}'))===null,"null prototype");
 for(const bad of [[0xc3,0x28],[0xc0,0x80],[0xed,0xa0,0x80],[0xf4,0x90,0x80,0x80],[0xe2,0x82],[0x80]])reject(()=>parseStrict(Uint8Array.from(bad)),"INVALID_UTF8");
 const nest=n=>"[".repeat(n)+"]".repeat(n);
 check(Array.isArray(parse(nest(16))),"depth 16");reject(()=>parse(nest(17)),"DEPTH_LIMIT");
 const boundary=new Uint8Array(LIMIT);boundary.fill(32);boundary[0]=91;boundary[1]=93;
 check(Array.isArray(parseStrict(boundary)),"16 MiB exact");reject(()=>parseStrict(new Uint8Array(LIMIT+1)),"BYTE_LIMIT");
 const p=fixture(),raw=JSON.stringify(p),q=syntheticIngress(encode(raw),validate);check(JSON.stringify(q)===raw,"synthetic round trip");
 const remote={...p,assetUrl:"https://example.invalid/stem.wav"};
 reject(()=>syntheticIngress(encode(JSON.stringify(remote)),validate),"unknown field");
 const real=JSON.parse(raw);real.analysis.origin="real";reject(()=>syntheticIngress(encode(JSON.stringify(real)),validate),"SYNTHETIC_ONLY");
 const copy=JSON.parse(raw);copy.tracks[0].notes.push({...copy.tracks[0].notes[0]});
 reject(()=>syntheticIngress(encode(JSON.stringify(copy)),validate),"duplicate note id");
 for(const key of INTEGERS){reject(()=>parse('{"'+key+'":2.0}'),"NON_INTEGER_TOKEN");check(parse('{"'+key+'":2}')[key]===2,"int "+key)}
 return count;
}
export {parseStrict,syntheticIngress,runTests};
