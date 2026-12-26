import copy,json,pathlib
from jsonschema import Draft202012Validator
s=json.loads(pathlib.Path(__file__).with_name('metadata.schema.json').read_text())
Draft202012Validator.check_schema(s)
v=Draft202012Validator(s)
h='a'*64
base=dict(schema='fm1.sound.local-take/v1',scope='TABLET_LOCAL_ONLY',recipeKey=h,runtimeRevision='6aa022580b3f264b58ff60a73896436c0775c5e8',runtimeSha=h,firmwareSha='fdc33af18a8af69a5c4a490afe94e116a5b486608ebb0a17ecb6e539ee3c4ebe',resourcesSha=h,flashSha=h,setupSha=h,presetWitnessSha=h,catalogSha=h,soundId='neutral-id',note=60,velocity=64,leadMs=200,gateMs=1000,tailMs=800,captureMode='STOCK_240MHz_INTERPRETER_DAC_PCM16',clockHz=240000000,sourceRate={'num':750000,'den':17},wav=dict(filename='take-00000000-0000-0000-0000-000000000001.wav',rateHeader=44118,channels=2,bits=16,frames=88000,size=352044,sha256=h,pcmSha256=h),timeline=dict(startCycle=0,commandOnCycle=48000000,commandOffCycle=288000000,endCycle=480000000,firstDmaCycleLo=0,firstDmaCycleHi=5000,halves=44,midiDroppedDelta=0,starvedDelta=0,resetsDelta=0,stampsSha=h),quality=dict(status='PENDING',peakAbs=0,rms=0,railSamples=0,audibleStartFrame=None,releaseEndFrame=None),rights=dict(status='LOCAL_USE_VERIFIED',evidenceSha=h),loop=None)
def require(cond):
    if not cond: raise AssertionError('schema gate')
require(v.is_valid(base));print('PASS neutral metadata shape only')
cases=[('scope','REMOTE'),('firmwareSha','b'*64),('velocity',0),('note',128),('clockHz',120000000),('unknown','forbidden')]
for name,value in cases:
    a=copy.deepcopy(base);a[name]=value;require(not v.is_valid(a));print('PASS reject '+name)
for sect,key,value in [('wav','filename','../file.wav'),('wav','rateHeader',44100),('wav','channels',1),('sourceRate','den',1),('timeline','midiDroppedDelta',1),('timeline','resetsDelta',1),('rights','status','UNVERIFIED'),('quality','peakAbs',2),('wav','frames',0)]:
    a=copy.deepcopy(base);a[sect][key]=value;require(not v.is_valid(a));print('PASS reject '+sect+'.'+key)
print('TOTAL 16 PASS (schema only; relational gates in Java; no sound data)')
