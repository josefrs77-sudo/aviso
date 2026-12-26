# Plan: elegir la voz y leer notificaciones

Documento para discutir antes de escribir código. Nada de esto está compilado.
Son los dos pendientes que José pidió desde el principio, en el orden en que
conviene hacerlos: primero la voz, después las notificaciones.

## Parte 1. Elegir la voz (como Tictac)

### Qué se quiere

Cuatro ajustes, igual que en Tictac: motor, voz, velocidad y tono, más un botón
para probar la voz sin esperar una llamada. Hoy la app usa la voz del teléfono
con sus valores de fábrica.

### Lo que ya está resuelto en Tictac

Tictac es del mismo José y ya pasó por esto. Su archivo `Lector.kt` hace esto, y
conviene copiarlo en vez de inventarlo:

- **No elige motor: usa el del teléfono**, igual que TalkBack. (Aviso después
  sí deja elegir motor, con el mismo aviso de Tictac: ver "El motor elegible",
  abajo.) En un Samsung el
  que responde es el de Google, porque el de Samsung es privado y no deja que
  otras apps lo usen. Tictac lo comprueba preguntándole a la plataforma con qué
  motor quedó conectado (`getCurrentEngine`, por reflexión) y, si el teléfono no
  lo deja preguntar, compara la lista de voces con la del motor de Google.
- **Filtra las voces como TalkBack**: fuera las que no están descargadas
  (`KEY_FEATURE_NOT_INSTALLED`) y las que piden internet
  (`isNetworkConnectionRequired`). Así todo funciona sin datos.
- **Ordena las voces** en español primero, las de más calidad arriba, y en la
  etiqueta pone idioma, calidad y nombre.
- **Velocidad y tono van de 10 a 100 con el 50 de centro**, y se aplican como
  `setSpeechRate(valor / 50f)` y `setPitch(valor / 50f)`, para que el 50 % sea
  la voz normal del motor. Aviso usa exactamente la misma escala, de diez en
  diez, para que los números signifiquen lo mismo en las dos apps de José.

### Tres caminos

**A. No hacer nada.** La app sigue usando la voz del teléfono tal cual.
- A favor: cero trabajo, cero riesgo, nada que se pueda romper.
- En contra: José no puede subirle la velocidad a los avisos ni elegir una voz
  que se entienda mejor. Y lo pidió.

**B. Los cuatro ajustes, como Tictac.** Renglones de motor, voz, velocidad y
tono, más "Probar la voz" y "Restablecer".
- A favor: es lo que pidió; el código de Tictac ya está probado en su teléfono;
  los renglones con valor ya están resueltos en esta app.
- En contra: la lista de voces puede ser larga y necesita su propia pantalla
  (una lista, no un renglón que da vueltas); el renglón de motor en un Samsung
  casi siempre va a decir lo mismo, porque solo hay un motor usable; y una voz
  elegida puede desaparecer cuando Google actualice su motor, así que hay que
  caer a la voz del motor sin avisar de más.

**C. Solo velocidad y tono.** Dos renglones, sin motor ni voz.
- A favor: resuelve lo que de verdad molesta (que hable rápido o lento) con dos
  renglones y ninguna lista.
- En contra: no es lo que pidió; elegir voz es lo que le deja escoger una que se
  entienda mejor.

**Recomendación: B**, con dos ajustes para que no se vuelva un problema: el
motor va como renglón informativo ("Motor: Google, el del teléfono") sin lista,
y la voz abre una pantalla aparte con la lista. Si la voz elegida ya no existe
cuando suena la llamada, se usa la del motor y se sigue.

### Lo que hay que tocar en el código

- `Voz.kt`: guardar motor, voz, velocidad y tono, y aplicarlos antes de hablar.
  Si cambia el motor hay que rehacer el motor de voz; eso se hace al abrir la
  app o al cambiar el ajuste, **nunca en medio de una llamada**.
- `Ajustes.kt`: cuatro campos nuevos, guardados por separado como los demás.
- `MainActivity.kt`: tres renglones nuevos con valor, la pantalla de la lista de
  voces, y "Probar la voz" (que ya existe: se le agrega usar los ajustes).
- Pruebas: el filtro de voces, el orden, y la escala 10-100 con 50 de centro.

## Parte 1b. El canal de audio

José quiere elegir por dónde sale la voz, para tener un volumen propio que no sea
el del multimedia. Lo pidió recordando a Tasker, y le pasó con Tictac que la
gente quería volumen aparte.

### Cómo se hace de verdad

Con `TextToSpeech.setAudioAttributes(AudioAttributes)`, que existe desde Android
5 y devuelve si el motor lo aceptó. No hace falta pasar por `AudioManager`: el
`AudioManager` solo sirve para leer o mover el volumen, no para elegir el canal.
El canal es una propiedad del motor de voz, y se puede cambiar entre una frase y
otra sin rehacer el motor (lo que sí obliga a rehacerlo es cambiar de motor, no
de canal).

A cada opción le toca un uso de audio (`AudioAttributes.USAGE_*`) y un control de
volumen:

| Opción en la app | Uso de audio | Volumen que la controla |
| --- | --- | --- |
| Notificaciones | `USAGE_NOTIFICATION` | Volumen de notificaciones |
| Timbre | `USAGE_NOTIFICATION_RINGTONE` | Volumen de timbre |
| Multimedia | `USAGE_MEDIA` | Volumen de multimedia |
| Sistema | `USAGE_ASSISTANCE_SONIFICATION` | Volumen de sistema |
| Alarma (nueva) | `USAGE_ALARM` | Volumen de alarma |

Ninguna de las cuatro pide permiso. La que sí sería un error usar es
`USAGE_VOICE_COMMUNICATION`, que es para el audio de una llamada de VoIP: no es
para esto y el sistema puede ignorarla.

### Qué pasa en vibración y en No molestar

Esto es lo que decide la recomendación. En el código de Android
(`AudioAttributes.SUPPRESSIBLE_USAGES`) cada uso tiene asignado cómo lo trata el
No molestar:

- **Notificaciones**: se calla cuando el No molestar no deja pasar
  notificaciones. Y en vibración o silencio, el audio de notificaciones está
  callado.
- **Timbre**: se calla cuando el No molestar no deja pasar llamadas. Y en
  vibración o silencio, el timbre está callado.
- **Multimedia**: se calla solo si el No molestar no permite multimedia. En
  vibración sí se oye.
- **Sistema**: se calla solo si el No molestar no permite sonidos del sistema.
  En vibración sí se oye.
- **Alarma**: se calla solo si el No molestar no deja pasar alarmas (silencio
  total). En vibración o silencio **sí se oye**, que es la razón por la que un
  despertador suena con el teléfono en silencio. Hay un matiz: desde finales de
  2023 Android tiene un ajuste opcional, apagado de fábrica, para que el modo
  timbre silencie también la alarma
  (`mute_alarm_stream_with_ringer_mode`); un fabricante podría encenderlo.
- **Accesibilidad**: **nunca se calla**, ni siquiera en silencio total.

Fuente: `AudioAttributes` en AOSP,
https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/media/java/android/media/AudioAttributes.java

### El detalle de Samsung

En un Samsung, timbre, notificaciones, multimedia y sistema son **cuatro
volúmenes separados** (Samsung lo describe así en
https://www.samsung.com/us/support/answer/ANS10002549/). En un Pixel, en cambio,
timbre y notificaciones van juntos. Es decir: en el teléfono de José, la opción
"Notificaciones" sí le da un volumen propio, como quería.

### La opción que se descartó: Accesibilidad

Se estudió y **José decidió no ponerla**, y la razón es buena: es el mismo canal
que usa el lector de pantalla, así que el aviso compartiría volumen con el lector
y cambiárselo al lector. Se deja escrito aquí para no volver a proponerla sin
saber por qué se descartó.

Lo que se había visto:

Es la que usan los lectores de pantalla. Tiene dos ventajas y un costo:

- Nunca se calla, ni en No molestar ni en silencio total.
- Se le puede dar su propio control de volumen: pidiendo
  `FLAG_ENABLE_ACCESSIBILITY_VOLUME` en el servicio de accesibilidad (existe
  desde Android 8), el sistema crea el volumen de accesibilidad y manda ahí todo
  lo que use ese uso de audio.
  https://developer.android.com/reference/android/accessibilityservice/AccessibilityServiceInfo
- El costo: salta el silencio. Si José pone el teléfono en silencio en una
  reunión, el aviso se oiría igual.

### El motor elegible

José pidió poder elegir cualquier motor de voz del teléfono, no solo el de
Google. Se hace como en Tictac:

- La lista de motores sale de preguntarle al teléfono qué servicios de voz hay,
  con "El del sistema" primero (el que el teléfono tenga puesto, el mismo del
  lector de pantalla).
- Antes de dar por bueno un motor se le pregunta al teléfono **con cuál
  contestó**. En un Samsung, pedir el motor de Samsung contesta Google, porque
  Samsung solo presta sus voces a sus propias apps.
- Si contestó otro, se avisa con el hecho y se deja decidir: "El teléfono no deja
  que otras apps usen las voces de Samsung. Si continúa, Aviso usará las de
  Google." Con "Continuar" y "Volver".
- Si no se pudo saber con cuál contestó, se acepta sin avisar de más.

### Dónde suena: altavoz o audífonos

Esto no está fijado por la documentación y conviene decirlo claro: el uso de
audio decide el volumen y el foco, pero el **ruteo lo decide la política del
teléfono**. La guía de atributos de audio de AOSP dice justamente que el uso
"controls routing, focus, and volume decisions" y que las políticas de ruteo del
fabricante pueden afinarlo
(https://source.android.com/docs/core/audio/attributes). En la práctica, en un
Samsung lo normal es que el sonido salga por los audífonos conectados, y la app
Sound Assistant de Samsung tiene opciones para eso; hay quien reporta que la
alarma sale por altavoz y audífonos a la vez. Para forzar el altavoz haría falta
`MODIFY_AUDIO_ROUTING`, que es un permiso de sistema: no lo tenemos y no lo vamos
a prometer.

Conclusión: si José quiere el aviso por el altavoz aunque tenga audífonos, eso
hay que probarlo en su teléfono con el canal de alarma, y no se puede garantizar.

### Pros y contras del valor por defecto

**Notificaciones (lo que propuso José)**
- A favor: volumen propio en su Samsung, separado del multimedia; es lo que
  recordaba de Tasker; no toca nada del sistema.
- En contra: en vibración o en No molestar no se oye el aviso. Para una persona
  ciega eso puede ser quedarse sin saber quién llama.

**Accesibilidad**
- A favor: se oye siempre, y con su propio volumen.
- En contra: salta el silencio, que a veces es lo que uno quiere; y hay que
  prender una casilla más en el servicio de accesibilidad.

**Alarma**
- A favor: se oye en vibración y en silencio, que es lo que José quiere ("ese no
  se silencia con nada"); volumen propio, normalmente alto.
- En contra: suena fuerte, y a las tres de la mañana eso se nota; el silencio
  total del No molestar sí la calla; y depende de por dónde salga (altavoz o
  audífonos), que no se puede forzar.

**Decidido**: cuatro opciones (Notificaciones, Timbre, Multimedia y Alarma), sin
Sistema y sin Accesibilidad, con una línea en la app que dice el hecho de cada
una: "Con Notificaciones o Timbre, en vibración o silencio el aviso no se oye".

### ¿Se puede quitar Sistema?

Sí, y no se pierde nada importante. Multimedia y Sistema se comportan casi igual:
los dos se oyen en vibración, y los dos se callan solo si el No molestar no deja
pasar su categoría (multimedia y sonidos del sistema, respectivamente). La única
diferencia real es cuál control de volumen los mueve: el de multimedia o el de
sistema. El de multimedia es el que la gente tiene alto; el de sistema suele
estar bajo porque gobierna los sonidos de toque. Para una voz que avisa de una
llamada, multimedia es la opción sensata. Quitar Sistema deja cinco, que es más
fácil de recorrer con un renglón.

## Parte 1c. Los interruptores van al menú

José lo pidió: el interruptor general de la app y el de notificaciones no van en
la pantalla principal, porque se tocan poco y roban un deslizamiento. Con dos
condiciones: que el estado se sepa al abrir el menú, y que la pantalla principal
diga si está apagado, para que no se quede sin saber por qué no anunció nada.

Cómo queda:

- **Pantalla principal**: el título, una línea de estado ("Aviso activado" o
  "Aviso desactivado: ábrelo en Menú"), y dos renglones: Llamadas y Menú. Son los
  mismos renglones que hoy, no más.
- **Menú**: "Aviso: activado/desactivado", "Notificaciones: activadas/desactivadas"
  (cuando exista esa parte) y "Acerca de".
- Los dos interruptores son renglones con valor, con la forma de
  `docs/renglones.md`: al tocarlos se oye "Aviso: activado", y el estado también
  se lee al enfocar.

## Parte 2. Leer notificaciones

### Lo que hace falta

Un `NotificationListenerService`, que es un servicio que el sistema conecta
cuando el usuario le da **acceso a notificaciones** en Ajustes. No es un permiso
normal: se concede aparte y se puede quitar.

- Declarar el servicio en el manifiesto con
  `BIND_NOTIFICATION_LISTENER_SERVICE` y su filtro de intent.
- `onNotificationPosted` avisa de cada notificación nueva;
  `getActiveNotifications()` da las que ya estaban.
- La pantalla para darlo: `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`.

### Decisiones que hay que tomar antes de escribir

1. **¿Todo o solo algunas apps?** Anunciar todo lo que llegue es insoportable:
   cada mensaje de cada grupo. Lo razonable es una lista de apps elegidas por
   José, y la app solo anuncia lo que venga de esas.
2. **¿Qué se lee?** Solo "Notificación de WhatsApp", o también el texto
   ("Notificación de WhatsApp: Juan: ¿vienes?"). Lo segundo es más útil y más
   delicado: puede haber cosas privadas.
3. **¿Cuándo?** Siempre, o solo con la pantalla apagada (que es cuando el lector
   de pantalla no está leyendo nada). Y nunca mientras suena una llamada: ya hay
   un aviso hablando.
4. **¿Qué se calla?** Nada de notificaciones en curso (música, descargas), nada
   de resúmenes de grupo, nada de la propia app, nada del teléfono (las llamadas
   ya tienen su aviso), y nada repetido (misma notificación con el mismo texto).

### Tres caminos

**A. Anunciar todo menos una lista de bloqueo.**
- A favor: no se pierde nada, y no hay que elegir apps al principio.
- En contra: es ruido constante; y para alguien que quiere menos dependencia del
  lector, un aviso por cada cosa es peor que el lector.

**B. Lista de apps permitidas, elegida por José.**
- A favor: control y privacidad; coincide con la regla que ya tiene la app de
  comprobar el paquete antes de leer; se calla lo que no le interesa.
- En contra: hace falta una pantalla nueva con la lista de apps (las que han
  publicado notificaciones), y hay que decidir qué pasa cuando aparece una app
  nueva.

**C. Solo las notificaciones "importantes" del sistema.**
- A favor: no hay que configurar nada.
- En contra: la importancia la decide Android, no José, y no se parece a lo que
  él considera importante. Impredecible.

**Recomendación: B**, empezando con la lista vacía y una pantalla que muestre
las apps que ya publicaron notificaciones para que él elija. Sin texto crudo
guardado, y con las mismas reglas de privacidad que la parte de llamadas.

### Lo que hay que decirle a José sobre Android 15

Desde Android 15 el sistema **tapa los códigos de un solo uso** en las
notificaciones que leen las apps que no son de confianza. Nosotros no vamos a
poder leer esos códigos, y está bien: no los necesitamos y no deberíamos
guardarlos. Fuente:
https://developer.android.com/about/versions/15/behavior-changes-all

## Orden propuesto

1. La voz: es pequeño, va en la misma pantalla, y mejora lo que ya usa.
2. Las notificaciones: es grande, trae permiso nuevo, pantalla nueva y
   decisiones de privacidad. Antes de escribirla, las cuatro decisiones de
   arriba.

## Referencias

- `TextToSpeech`: https://developer.android.com/reference/android/speech/tts/TextToSpeech
- `Voice` (calidad, idioma, si pide internet): https://developer.android.com/reference/android/speech/tts/Voice
- `NotificationListenerService`: https://developer.android.com/reference/android/service/notification/NotificationListenerService
- Cambios de Android 15: https://developer.android.com/about/versions/15/behavior-changes-all
