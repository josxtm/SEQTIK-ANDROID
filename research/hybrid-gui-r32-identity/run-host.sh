set -e
cd "${HOST_ROOT:-$PWD}"
mkdir -p shots tests
export TMPDIR=$PWD
CP="stage/classes:stage/stdlib.jar:monitor-1.7.2.jar:espresso-idling-resource-3.6.1.jar:$(echo dep/*.jar | tr ' ' ':')"
javac --release 17 -proc:none -nowarn -cp "$CP:$J" -d tests Render.java
java -Djava.io.tmpdir=$PWD -Drobolectric.offline=true -Drobolectric.dependency.dir=$PWD -Xmx1700m -cp "tests:$CP:$J" org.junit.runner.JUnitCore org.mwave.seqtik.soundlab.Render
