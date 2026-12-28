Control de lógica Java con Plan/Studio mínimos de prueba. No prueba runtime Android, no genera audio. Desde este directorio:
```
mkdir -p classes
javac --release 17 -d classes *.java ../../../src/Edit.java
java -cp classes org.mwave.seqtik.soundlab.NeutralG35
```
