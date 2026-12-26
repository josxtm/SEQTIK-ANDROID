# Owner's regime values. All time units in this model are microseconds.
rate = 44100
for n, measured in [(128,6464),(256,6092),(512,5952),(1024,6140)]:
    print(n, measured, "deadline", round(n*1e6/rate,2), "required", round(rate/measured,3))
soc=41671.2
known=18.4+57.4+186.8
period=256e6/6092
residual=period-soc
print("SoC % of timed stages",round(soc/(soc+known)*100,3))
print("Unattributed us",round(residual-known,2))
for rest in [known,residual]:
    for speed in [7,7.5,8,9]:
        print("rest",round(rest,1),"speed",speed,"fps",round(256e6/(soc/speed+rest)))
    for headroom in [0,.15]:
        target=(1-headroom)*256e6/rate-rest
        print("reserve",headroom,"SoC budget",round(target,2),"required",round(soc/target,3),
              "min eliminable %",round(100*(1-target/soc),2))
