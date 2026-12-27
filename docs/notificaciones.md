# Plan: notificaciones habladas

Documento para decidir antes de escribir código. Nada de esto está compilado ni
publicado. Las fuentes oficiales van al final de cada punto.

## 1. El mecanismo

Un `NotificationListenerService` es un servicio que el sistema conecta cuando el
usuario le da **acceso a notificaciones**. No es un permiso normal: se concede
aparte, en Ajustes, y se puede quitar.

Declaración en el manifiesto, tal como la documenta la referencia:

```xml
<service android:name=".ServicioNotificaciones"
         android:label="@string/nombre_del_servicio"
         android:exported="false"
         android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
  <intent-filter>
    <action android:name="android.service.notification.NotificationListenerService" />
  </intent-filter>
  <meta-data android:name="android.service.notification.disabled_filter_types"
             android:value="ongoing|silent" />
</service>
```

Ese `meta-data` es importante y casi nadie lo usa: le dice al sistema que **no
entregue** notificaciones en curso (música, descargas) ni silenciosas. El filtro
lo hace el sistema, no nosotros, y así ni siquiera llegan.

Comprobar si ya está dado: `NotificationManager.isNotificationListenerAccessGranted(ComponentName)`,
desde Android 8.1 (API 27). Mandar a la pantalla del sistema:
`Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS`; y hay una pantalla por app,
`Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS`, con el componente en el
extra.

Ciclo de vida: hay que esperar `onListenerConnected()` antes de operar;
`requestRebind()` es lo único seguro antes de conectar o después de desconectar;
los callbacks llegan en el hilo principal desde Android 7. `getActiveNotifications()`
da lo que ya estaba publicado cuando el servicio se conecta.

Fuentes:
- https://developer.android.com/reference/android/service/notification/NotificationListenerService
- https://developer.android.com/reference/android/app/NotificationManager#isNotificationListenerAccessGranted(android.content.ComponentName)
- https://developer.android.com/reference/android/provider/Settings#ACTION_NOTIFICATION_LISTENER_SETTINGS

## 2. Qué se puede leer de verdad

De cada notificación (`StatusBarNotification`): el paquete, la clave (estable
mientras viva), la hora de publicación, si está en curso y si se puede borrar.

Del contenido (`Notification.extras`): título (`EXTRA_TITLE`), texto
(`EXTRA_TEXT`), texto largo (`EXTRA_BIG_TEXT`), líneas de una lista
(`EXTRA_TEXT_LINES`), subtítulo (`EXTRA_SUB_TEXT`), título expandido
(`EXTRA_TITLE_BIG`); el canal (`getChannelId()`), la categoría, los flags
(`FLAG_GROUP_SUMMARY`, `FLAG_FOREGROUND_SERVICE`) y `publicVersion`.

Mensajería: `EXTRA_MESSAGES` y, en androidx,
`NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification()`, que
da los mensajes con remitente y hora (`getMessages()`, `getHistoricMessages()`).
Eso es lo que permite decir "WhatsApp, Juan: ¿vienes?" en vez de "1 mensaje
nuevo", y también lo que permite decir solo el mensaje nuevo.

La importancia real la da el `RankingMap` que llega con el aviso
(`Ranking.getImportance()`), junto con el canal y si es una conversación. La
importancia del canal es la que decide si una notificación es "silenciosa".

El nombre de la app se saca con `PackageManager.getApplicationLabel`.

Qué **no** se puede leer:
- Los códigos de un solo uso: desde Android 15 el sistema los tapa en las
  notificaciones que leen apps que no son de confianza. No los necesitamos y no
  deberíamos guardarlos.
- Nada de otros perfiles de usuario: el sistema ignora a los listeners de un
  perfil de trabajo.
- Nada de lo que la app no publicó como notificación.
- Nada de lo que el sistema decida no entregar por los filtros del manifiesto.

Actualizaciones: cada vez que una app republica la misma notificación (misma
clave) vuelve a llamar `onNotificationPosted`. En mensajería eso pasa con cada
mensaje, y el texto crece. Sin deduplicar, un chat se anunciaría entero cada vez.

Fuentes:
- https://developer.android.com/reference/android/app/Notification
- https://developer.android.com/reference/androidx/core/app/NotificationCompat.MessagingStyle
- https://developer.android.com/reference/android/service/notification/NotificationListenerService.Ranking
- https://developer.android.com/about/versions/15/behavior-changes-all

## 3. Los problemas conocidos

1. **Duplicados de mensajería.** Cada mensaje nuevo republica la notificación con
   toda la conversación, y algunas apps (WhatsApp) la republican otra vez con las
   horas renovadas aunque no haya nada nuevo. Comparar horas no sirve: parece
   todo nuevo. Por eso se decide **por contenido**: se guarda la identidad del
   último mensaje dicho (remitente y texto) y, cuando vuelve la notificación, se
   busca ese mensaje en la lista; lo que va después es lo nuevo, y si el último
   es el mismo, no hay nada que decir. El recuerdo no se borra al cancelarse la
   notificación (caduca solo, a los 30 minutos) y se guarda también por app y
   título, porque las apps pueden cambiar la clave interna al republicar. Hay un
   retraso de 200 ms antes de decidir, para que la notificación se asiente.
2. **Resúmenes de grupo** (`FLAG_GROUP_SUMMARY`). Repiten lo que ya dijeron las
   notificaciones hijas. Se ignoran.
3. **Notificaciones de progreso y en curso** (descargas, música, navegación).
   Cambian sin parar. Se apagan con el filtro del manifiesto y, si alguna se
   cuela, con `FLAG_FOREGROUND_SERVICE` y la categoría.
4. **Apps que republican lo mismo.** Se compara clave + texto + hora y no se
   repite.
5. **El lector de pantalla hablando.** TalkBack o Jieshuo también hablan, y dos
   voces a la vez no se entienden. No hay una API documentada para preguntar si
   el lector está hablando ahora mismo; lo que sí se puede hacer es no anunciar
   con la pantalla encendida (que es cuando el lector está en uso) y pedir el
   foco de audio antes de hablar.
6. **Notificaciones silenciosas.** Si el usuario las puso en silencio, hablar
   sería contradecirlo. El filtro `silent` del sistema lo resuelve de raíz.
7. **El teléfono apaga la app.** En Samsung, la optimización de batería puede
   cortar el servicio. La app ya tiene un servicio en primer plano para la voz;
   el listener tendrá que convivir con eso.

El patrón de las apps que hacen esto bien es siempre el mismo: filtrar por tipo
en el manifiesto, ignorar resúmenes y progreso, deduplicar por clave y leer solo
lo nuevo de las conversaciones.

## 4. La lista de aplicaciones (entra en la etapa 1)

### Cómo se guarda

Dos cosas en las preferencias de la app (donde ya viven los ajustes de voz):

- **Vistas**: paquete → hora de la última notificación que mandó.
- **Sin aviso**: los paquetes cuya casilla está desmarcada. Se guardan las
  excepciones, no la lista completa: todo lo demás avisa por defecto, como pidió
  José.

Se llena sola en `onNotificationPosted`: cada notificación que llega apunta el
paquete y la hora, **aunque su casilla esté desmarcada** (así el renglón sigue
ahí para volver a marcarlo). Se saltan los resúmenes de grupo y la propia app.

### Sobrevive a lo que tiene que sobrevivir

- **Revocar y volver a dar el acceso**: las preferencias no se tocan. Al revocar,
  el sistema desconecta el servicio (`onListenerDisconnected`); al volver a dar,
  reconecta (`onListenerConnected`) y la lista está igual. Además la pantalla
  vuelve a preguntar `isNotificationListenerAccessGranted` cada vez que se abre,
  así que al volver de Ajustes ya muestra el estado correcto sin esperar a que
  llegue una notificación.
- **Reinicio del teléfono, actualización de la app**: igual, las preferencias
  quedan.
- **App desinstalada**: al abrir la pantalla, cada paquete guardado se comprueba
  con `PackageManager`; si lanza `NameNotFoundException` (o la app está
  deshabilitada) el renglón se cae y se borra del guardado, también de "sin
  aviso". Nada de renglones fantasma.
- **Datos borrados de Aviso o app desinstalada**: ahí sí se pierde la lista, y es
  lo esperado.

### Cómo se ve

- Título **Notificaciones**, apartado propio, separado de Llamadas.
- Estado del acceso: "Acceso a notificaciones: dado / no dado", con un botón
  "Dar acceso a notificaciones" que abre la pantalla del sistema.
- Interruptor **Avisar de las notificaciones** (prende o apaga todo).
- **Cuándo hablar**: una sola opción marcada entre "Siempre", "Solo con la
  pantalla apagada" y "Solo con la pantalla apagada y sin llamada". Por defecto,
  la tercera. "Pantalla apagada" se pregunta con `PowerManager.isInteractive()`;
  "sin llamada" es el estado que Aviso ya sigue.
- **Aplicaciones que avisan**: un renglón por app vista, cada uno una casilla
  "Avisar de esta app", marcada por defecto. Al final, **"Ver todas las
  aplicaciones"** para la que todavía no ha mandado nada (las que tienen
  pantalla de inicio, con `queryIntentActivities`).

### Dos detalles que propongo

1. **El orden se congela al abrir la pantalla.** Si ordenamos siempre por "la
   última que avisó", un mensaje que llega mientras José recorre la lista mueve
   los renglones bajo su dedo, y con lector de pantalla eso desorienta. Se ordena
   al abrir y se respeta hasta que salga y vuelva a entrar.
2. **Se muestran todas las que han avisado, no solo cinco o seis.** Al principio
   serán cinco o seis, pero en unas semanas cualquier app que avise una vez deja
   su renglón, y esconder las viejas es justo lo que impide silenciar la que
   molesta. Es una lista de ajustes: larga está bien, desordenada no.

### Una consecuencia que José debe saber

Con la casilla marcada por defecto, **el primer día avisa de todo** hasta que él
vaya desmarcando. La alternativa es que las apps nuevas entren desmarcadas y él
marque las que quiere oír; es más silencioso al principio, pero agrega trabajo.
Es decisión suya.

### La voz

La voz compartida vive en su propio apartado, **Voz** (motor, voz, velocidad y
tono), porque es de toda la app y no solo de las llamadas. Por defecto las
notificaciones usan **esa misma voz**: un solo ajuste, un solo motor. En el
apartado de Notificaciones aparece un renglón que dice "Voz: la misma que en el
apartado Voz".

Al tocarlo se puede elegir una voz propia solo para las notificaciones, con su
motor, su voz, su velocidad y su tono. Al separarla, arranca con lo mismo que
tenía Llamadas, para que la voz no cambie de golpe. Si después el motor elegido
desaparece del teléfono, los avisos caen a la voz de Llamadas en vez de quedarse
mudos, y el renglón lo dice.

Los tres apartados quedan así: **Llamadas** (qué se dice y cuándo), **Voz** (cómo
suena, para las dos cosas) y **Notificaciones** (qué se avisa y cuándo).

Son dos motores de voz separados, no uno que cambia de ajustes: cambiar de motor
en medio de un aviso dejaría al otro esperando.

## 5. Etapas

**Etapa 1 (esta entrega, 0.1.12):** el apartado Notificaciones completo
(interruptor, lista de aplicaciones con "Ver todas", cuándo hablar, voz propia o
heredada) más los filtros que hacen que suene bien: el filtro del sistema para
`ongoing` y `silent`, ignorar resúmenes de grupo y deduplicar por clave y hora.
Va junto con el selector de motor de voz de la 0.1.11, en un solo build.

**Etapa 2:** el silencio propio de José (dos horas) con el interruptor de "avisar
llamadas aunque esté en silencio", y el reparto del canal de audio entre llamadas
y notificaciones.

**Etapa 3:** lo que salga de las pruebas en su teléfono, y los audífonos si los
quiere.

## 6. Lo que José decidió

- Todas las apps vienen marcadas; él desmarca las que no quiere oír.
- Por defecto solo con la pantalla apagada y sin llamada. Las otras dos opciones
  quedan en la lista.
- Canal de audio: el de notificaciones, el de siempre, porque ya respeta el
  silencio y el No molestar por sí mismo. Sin interruptor aparte.
- El aviso dice app, persona y mensaje. Nada de la conversación completa.
- La lista de aplicaciones entra desde la primera versión, no después.
- Audífonos, para después.

## Lo que hay que probar en el teléfono, no aquí

- Si con la pantalla apagada Samsung entrega las notificaciones al listener.
- Si la optimización de batería de Samsung corta el servicio.
- Si el aviso se oye con el canal elegido y no pisa al lector de pantalla.

## 7. El historial de notificaciones (0.1.14)

José lo pidió: "que se guarden las últimas notificaciones, ya sea un número o un
día o dos de notificaciones, para que cualquiera que entre a la aplicación las
pueda checar en un menú".

Lo que se hizo, y por qué:

- **Apagado de fábrica.** Lo aclaró él: "yo creí que iba a venir apagado de fábrica
  y me parece lo mejor que el usuario lo prenda si quiere". Es también lo que hace
  el historial de notificaciones del propio Android, y lo que pide OWASP: acceso a
  datos sensibles con consentimiento (MASVS-PRIVACY-1).
- **24 horas y 100 como tope**, lo que se cumpla primero. Un día es lo que guarda
  Android (AOSP: "The default notification history retention period is 24 hours");
  el tope evita que un día de grupo deje cientos de renglones que nadie recorre con
  el lector.
- **Solo se guarda lo que se dijo.** Si la app no anunció la notificación (pantalla
  encendida, app silenciada, avisos apagados), no hay nada en el historial. Así el
  historial no se vuelve un registro de todo lo que pasó por el teléfono.
- **Nunca códigos de verificación.** Dos filtros: un número de 4 a 8 dígitos él solo
  (también como cuerpo del mensaje), o la palabra código junto a dígitos. Si el
  sistema ya los tapa (Android 15 en adelante), tampoco se guardan.
- **Se guarda la frase entera que se dijo**, recortada a 200 caracteres, no los
  pedazos: el historial tiene que decir lo mismo que se oyó.
- **Dos maneras de borrar**: todo, o solo las de una aplicación. Las dos avisan
  antes. No hay borrado de uno en uno: duplicaría los renglones y pondría un botón
  de borrar al lado de cada mensaje, justo donde se recorre con el lector.
- **Al apagarlo se borra lo guardado**, como en Android, y la ventana lo dice.

Los renglones de la lista no son botones y no hablan solos: se recorren con el
lector, uno por notificación, y cada uno se lee una vez.

## 8. Lo que dice la documentación sobre guardar notificaciones

- MASTG-KNOW-0054 (OWASP): "notifications should never be considered private...
  any application running with a NotificationListenerService can listen for these
  notifications to receive them in full". O sea: lo que llega por aquí ya no es
  privado en el teléfono; la copia que haga la app sí es responsabilidad suya.
- MASVS-STORAGE-2: hay que evitar fugas por efectos secundarios, y nombra los
  respaldos. Por eso `allowBackup="false"` más las reglas de extracción.
- MASVS-PRIVACY-1: pedir solo el acceso que la función necesita, con consentimiento
  informado. De ahí que el historial venga apagado.
- Android 15 tapa los códigos de un solo uso a las apps no confiables que escuchan
  notificaciones, pero no se depende de eso: la app filtra igual.
