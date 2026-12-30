// SPDX-License-Identifier: GPL-3.0-only
package org.mwave.seqtik.soundlab;
final class SmartHelp {
 static String parameter(String title,String detail){
  return switch(title){
   case "Bloquear"->"Rechaza la nueva nota si invade otra de la misma altura y pista. El original permanece.";
   case "Recortar"->"Acorta la primera nota hasta el nuevo ataque. Conserva el ataque de ambas; es el modo predeterminado.";
   case "Fusionar"->"Une los intervalos de esa altura en una sola nota; conserva el alcance temporal.";
   case "Reemplazar"->"Elimina la nota anterior de esa altura que colisiona y conserva la nueva.";
   case "Tonalidad","Fundamental"->"Nota central. Ejemplo: La menor para una progresión original.";
   case "Escala"->"Define alturas permitidas para acordes o secuencias.";
   case "Inicio","Final"->"Acorde de entrada o llegada. Selecciona fundamental o notas MIDI.";
   case "Inversión inicio","Inversión final"->"Cambia qué nota queda en el bajo sin cambiar la clase del acorde.";
   case "Intermedios"->"Número de acordes entre los extremos; AUTO decide según el perfil.";
   case "Extensión"->"Tríada (3), séptima (4), novena (5). Comprueba voces disponibles.";
   case "Perfil"->"Equilibra movimiento de voces y tensión armónica.";
   case "Duración"->"Longitud de cada acorde; 960 ticks por negra.";
   case "Modo"->"Orden ascendente, descendente, alterno, de entrada o aleatorio.";
   case "Rate"->"Separación temporal de ataques; 1/16 = 240 ticks.";
   case "Gate"->"Fracción de la separación que permanece activa cada nota.";
   case "Octavas"->"Repite el conjunto en registros superiores.";
   case "Semilla"->"Mismo valor y mismos parámetros reproducen la propuesta.";
   case "Densidad"->"Proporción de pasos con nota; menor valor deja silencios.";
   case "Grave","Agudo"->"Límite inferior/superior del registro MIDI permitido.";
   case "Compases"->"Longitud de la propuesta sin sobrepasar el final del proyecto.";
   case "Swing"->"50% recto; 60% retrasa la segunda subdivisión del par.";
   case "Tiempo"->"Desviación máxima de ataque en ticks.";
   case "Velocidad"->"Variación máxima del valor MIDI, no del tempo.";
   case "Subdivisión"->"Unidad temporal para Swing, corchea o semicorchea.";
   case "Parámetro"->"Control real de pista; solo parámetros acreditados.";
   case "Tick"->"Posición exacta del punto; 3840 ticks por compás.";
   case "Valor"->"Valor real del parámetro en el instante seleccionado.";
   case "Curva lineal","Paso"->"Lineal interpola cuando se admite; paso conserva hasta el próximo punto.";
   default->title+(detail==null||detail.isBlank()?" · pulsa para abrir la función.":" · "+detail);
  };
 }
 static String example(String key){return switch(key){
  case "overlap"->"Misma pista, mismo Do4: A del tick 0 al 960, B del 480 al 1440. Bloquear: queda A. Recortar: A 0–480, B 480–1440 (predeterminado). Fusionar: Do4 0–1440, velocidad de B. Reemplazar: solo B 480–1440. 960 ticks = una negra. Mi4 y Sol4 de un acorde no se eliminan por solape de Do4; otras pistas tampoco. Deshacer recupera la edición anterior.";
  case "chords"->"Ejemplo original: La menor → Fa → Sol → Mi, 1 acorde por compás. Elige extremos y genera; revisa antes de insertar.";
  case "arp"->"Ejemplo: notas MIDI 57, 60, 64, UP, 1 octava, Rate 1/16 y Gate 75%. Genera y prueba antes de insertar.";
  case "rhythm"->"Ejemplo: selecciona 8 semicorcheas; Swing 60%, o Humanizer ±12 ticks. Revisa la diferencia antes de aplicar.";
  case "generative"->"Ejemplo: 2 compases, La menor, MIDI 45–57, densidad 70%, Gate 75%. Cambia semilla para otra propuesta.";
  case "arranger"->"Ejemplo: captura un patrón de 4 compases; crea una escena repetida dos veces. Las notas base permanecen.";
  case "automation"->"Ejemplo: volumen 60 al tick 0 y 90 al tick 3840; activa lineal cuando el parámetro lo admita.";
  case "production"->"Ejemplo: exporta MIDI local de una pista; verifica el archivo antes de abrirlo en otro proyecto. WAV de DSP008 no admitido.";
  case "connect"->"Ejemplo: selecciona puerto MIDI disponible, comprueba estado y usa Panic si se interrumpe. USB físico pendiente.";
  case "universe"->"Ejemplo: importa un Score v2 compatible como proyecto nuevo; confirma antes de aplicar. No supone ejecución de otros módulos.";
  case "live"->"Ejemplo: activa PLAY y alterna mute/solo de pistas. STOP y Panic permanecen accesibles.";
  default->"";
 };}
}
