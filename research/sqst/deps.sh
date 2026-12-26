for item in org/jetbrains/kotlin/kotlin-{compiler,stdlib,script-runtime,reflect}/2.1.20 org/jetbrains/intellij/deps/trove4j/1.0.20200330 org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.8.0 org/jetbrains/annotations/13.0 com/fasterxml/jackson/core/jackson-{core,annotations,databind}/2.18.6 junit/junit/4.13.2 org/hamcrest/hamcrest-core/1.3; do
v=${item##*/}; p=${item%/*}; f=${p##*/}-$v.jar; curl -fsSLo "$f" https://repo.maven.apache.org/maven2/$item/$f || exit 1
done
