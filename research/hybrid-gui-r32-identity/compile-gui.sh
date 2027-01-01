set -e
# JDK 21 on PATH. Set S to staging and J to the SDK 36 android.jar.
cp {AppearanceUi,HybridTheme,StyleFace,Desk,Roll,ParameterPanel,PerformancePad,SeqDialog,MixerPanel,PanelDock}.java $S/sources/ns-studio/src/
javac --release 17 -proc:none -nowarn -cp "$S/classes:$S/stdlib.jar:$J" -d "$S/classes" {AppearanceUi,HybridTheme,StyleFace,Desk,Roll,ParameterPanel,PerformancePad,SeqDialog,MixerPanel,PanelDock}.java
