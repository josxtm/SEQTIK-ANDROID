# F02B preparación, no implementación
F02A introduce CompositionPort.Context y Proposal como frontera común ya existente en R12,
y CompositionEngine.Transform como punto de extensión sin instancias. Los parámetros
futuros Swing, Humanizer y Generative se deberán representar como solicitudes explícitas
sobre una propuesta inmutable y una semilla congelada, nunca como mutaciones del DSP.
Swing deberá modificar el desplazamiento temporal de subdivisiones elegidas preservando
orden, fin de compás y duración musical; Humanizer deberá acotar tiempo y velocity, sin
alterar alturas ni perder eventos; Generative deberá preservar el modo/escala, límites
de partes/voces, determinismo y producir una nueva propuesta revisable. Reutilizar TIK960,
validación de revisión/lane, Edit.validate, Plan.timeline, inserción atómica y Note Ownership.
Ninguna de estas transformaciones está instanciada o expuesta en R13. F02B requiere autorización.
