# Aviso de notificaciones y llamadas

App para Android que dice en voz alta quién llama mientras suena el teléfono.
Pensada primero para lectores de pantalla, y usable por quien ve.

Es una app personal. No está en ninguna tienda.

Primero anunció llamadas, y desde la 0.1.12 también lee las notificaciones en voz
alta. Las dos partes se prenden y se apagan por separado.

## Cómo sabe quién llama

No pide el papel de identificador de llamadas ni permisos de registro de
llamadas. El nombre del contacto lo busca en la agenda con el número que lee de
la pantalla; si no hay permiso de contactos, usa el nombre que traiga la propia
pantalla. Lee la pantalla de la llamada entrante con su propio servicio de
accesibilidad: ahí ya están escritos el nombre del contacto y el número, y se
leen como se lee cualquier otra pantalla.

La pantalla se lee **varias veces mientras suena**, cada medio segundo, no una
sola vez: el teléfono escribe el número y el nombre un momento después de que
empieza el tono, y con una sola lectura a veces se lee la pantalla todavía
vacía. Se anuncia en cuanto hay algo que decir, y si el nombre aparece después
del primer anuncio, se vuelve a decir completo. Se deja de leer cuando ya se
tienen número y nombre, cuando se contesta, o cuando termina el tono.

Ventaja: no le quita el papel a la app de spam que ya esté puesta.

Riesgo, dicho claro: depende de la pantalla de llamadas del teléfono. Si el
fabricante la cambia, puede dejar de leer bien. Es la misma razón por la que
TalkBack quitó su opción de anunciar llamadas hace años.

## Cómo lee las notificaciones

Con un servicio de escucha de notificaciones, el mismo mecanismo que usan las
apps que leen el correo en voz alta. El acceso no es un permiso: lo da el usuario
a mano en Ajustes, y sin él el sistema no conecta el servicio. La app comprueba
si está dado y lleva a la pantalla donde se da.

El manifiesto le pide al sistema que no le entregue las notificaciones en curso
(música, descargas) ni las silenciosas, y aun así se vuelven a filtrar: el filtro
del sistema es la primera puerta, no la única. También se ignoran los resúmenes
de grupo, que repiten lo que ya dijeron sus notificaciones hijas.

De una conversación se dice **solo el mensaje nuevo**, no la conversación
completa, y se decide **por contenido**: se guarda quién dijo qué fue lo último
que se dijo, y la próxima vez se busca ese mensaje en la lista; lo que va después
es lo nuevo. Comparar horas no sirve, porque WhatsApp republica la notificación
con las horas renovadas aunque no haya llegado nada. Si llegaron varios de un
tirón, se dice cuántos y el último.

En un **grupo** se dice el grupo y quién escribió: "WhatsApp, grupo Familia,
Carlos: nos vemos el domingo". El título de la notificación es lo que distingue un
grupo de un chat de uno a uno; si el título es el mismo nombre del remitente (un
chat de uno a uno) o el nombre de la app, no se dice "grupo". Si quien escribe no
está en la agenda, el número se dice en pares, igual que en las llamadas.

## Qué hace

- **Activo**: enciende o apaga todo.
- **Llamadas**:
  - **Texto antes del nombre**: se puede cambiar o dejar vacío.
  - **Qué leer**: nombre, nombre y número, o solo número. Si no hay nombre, cae
    al número. El nombre no se adivina por descarte: se busca por la estructura
    de la pantalla (el texto justo antes del número, o el primero después de
    "Llamada entrante", o después de "Llamada en espera"). Nunca se toma un
    botón, una instrucción ni un dato como "Última llamada: Ayer"; si no hay un
    nombre de verdad, se anuncia solo el número.
  - **Repeticiones**: una cantidad de veces, o hasta que termine el tono.
  - **Probar la voz**: dice un ejemplo sin esperar a que alguien llame.
  - **Permiso de accesibilidad**: abre la pantalla del sistema.
  - **Permiso de teléfono**: lo pide. Sirve para saber cuándo suena el teléfono,
    no leer la pantalla cuando no hay llamada, y repetir el aviso hasta que
    termine el tono.
  - **Permiso de contactos**: opcional. Sirve para buscar en la agenda el nombre
    del número que llama cuando la pantalla de la llamada no lo trae escrito. La
    app funciona sin este permiso: en ese caso el nombre sale de la pantalla si
    está ahí (Samsung a veces lo escribe), y si no, se anuncia solo el número.
  - **Texto crudo en el diagnóstico**: si se guarda o no el texto tal cual se
    leyó de la pantalla. Se puede apagar.
  - **Borrar el diagnóstico**: borra lo guardado de la última llamada.
  - **Última llamada**: el nombre encontrado, el número, cuántas veces se
    repitió, y el texto leído si está encendido. Debajo va el estado del
    servicio de accesibilidad, los últimos tres cambios de estado de llamada con
    su hora, el último cambio de ventana que se vio (paquete, clase y hora), las
    ventanas abiertas que había cuando se encontró la ventana de la llamada, las
    lecturas de la ventana con su hora y lo que se encontró en cada una (hasta
    ocho, marcando con "anunciado" la que se dijo en voz alta), y el motivo del
    último descarte. Se refresca solo mientras la pantalla está abierta.
    El texto guardado tiene un tope de 900 caracteres; si se pasa, termina en
    `[cortado]` para que se sepa que falta lo de abajo y no parezca que la app no
    vio nada.
- **Voz**: apartado propio, porque la voz es de toda la app y no solo de las
  llamadas.
  - **Motor de voz**: abre la lista de motores de voz del teléfono, con "El del
    sistema" primero. Antes de darlo por bueno se le pregunta al teléfono con
    cuál contestó: en un Samsung, pedir el motor de Samsung contesta Google,
    porque Samsung solo presta sus voces a sus propias apps, y entonces se avisa
    y se deja decidir.
  - **Voz**: abre la lista de voces del motor, en español primero, sin las que no
    están descargadas ni las que piden internet.
  - **Velocidad** y **Tono**: de lenta a rapidísima y de muy grave a muy agudo,
    con lo normal en el centro.
  - **Canal de audio**: Notificaciones, Timbre, Multimedia o Alarma. Cada uno
    tiene su propio volumen, y la app dice cuál se calla en vibración o silencio.
    Es el mismo canal para las llamadas y para las notificaciones; el de
    notificaciones es el que ya respeta el silencio y el No molestar.
  - **Probar la voz**: dice un ejemplo sin esperar a que alguien llame.
  - **Restablecer la voz**: vuelve todo a la voz del teléfono.
  - Es la misma voz para las llamadas y para las notificaciones, salvo que se
    elija una aparte en el apartado Notificaciones.
- **Notificaciones**: apartado propio, separado de Llamadas.
  - **Acceso a notificaciones**: dice si el teléfono ya lo dio, y abre la
    pantalla del sistema donde se da.
  - **Avisar de las notificaciones**: interruptor aparte del de llamadas.
  - **Cuándo hablar**: siempre, solo con la pantalla apagada, o solo con la
    pantalla apagada y sin llamada en curso (por defecto).
  - **Aplicaciones que avisan**: un renglón por app, con su casilla. Todas vienen
    marcadas y se desmarca la que no se quiera oír. Solo aparecen las apps que
    alguna vez mandaron una notificación, la última primero, para que la lista no
    sea la lista entera del teléfono. El orden se congela al abrir la pantalla:
    si se reordenara sola, un mensaje que llega movería los renglones bajo el
    dedo. Al final, **Ver todas las aplicaciones**, para marcar una que todavía
    no ha mandado nada. Una app desinstalada no deja renglón fantasma.
  - **Voz**: por defecto **la misma del apartado Voz**. Al tocarla se puede elegir
    una voz propia solo para las notificaciones, con su motor, su voz, su
    velocidad y su tono. Si el motor elegido desaparece del teléfono, cae a la voz
    compartida en vez de quedarse mudo, y lo dice en el renglón.
  - **Guardar historial de notificaciones**: viene **apagado de fábrica**. Al
    encenderlo se guardan las últimas 24 horas de avisos, hasta 100, para poder
    consultarlos después. Nunca se guardan códigos de verificación. Al apagarlo se
    borra lo guardado, y avisa antes de hacerlo.
  - **Historial**: pantalla propia, de la más nueva a la más vieja, un renglón por
    notificación con su hora y lo que se dijo. Se puede **borrar todo** o **borrar
    las de una aplicación**, las dos con confirmación. Los renglones no son
    botones: se recorren con el lector y no hacen nada al tocarlos.
  - **Última notificación**: lo último que dijo, con su hora, y el motivo por el
    que no dijo la última que no dijo. Sale del historial.
- **Menú**: el interruptor **Aviso** (activado o desactivado, dicho al abrirlo y
  al tocarlo), y **Acerca de**. El interruptor vive aquí y no en la pantalla
  principal, porque se toca poco; la pantalla principal avisa si está apagado.
- **Acerca de**: versión y licencia.

## Privacidad

- El servicio de accesibilidad **no lee nada hasta comprobar** que la ventana
  activa pertenece a un paquete de marcador o de pantalla de llamada. Si no lo
  es, la ignora sin mirar su contenido.
- Solo guarda algo **si la app está encendida y el teléfono está sonando**.
- Cuando algo parece una llamada, se buscan todas las ventanas abiertas y se lee
  la que sea del paquete de llamada, porque en Samsung la pantalla de la llamada
  no siempre es la ventana activa. De las demás solo se guardan el paquete y la
  clase, nunca su contenido.
- El último cambio de ventana se anota **antes** de decidir si es una llamada,
  porque es lo que hace falta para saber qué muestra un teléfono cuando no
  funciona. De esa ventana se guardan **solo el paquete, la clase y la hora**:
  nunca su contenido, ni de la app que sea. Se borra con el resto del
  diagnóstico.
- El texto crudo de la pantalla es opcional y se puede borrar desde la app.
- Leer varias veces no guarda varias copias: del texto de la pantalla se guarda
  la última lectura que sirvió, y de las demás solo la hora, la ventana y si
  había número y nombre. Nada sale del teléfono.
- De las notificaciones se guarda la lista de apps que alguna vez avisaron (solo
  el paquete y la hora), las apps desmarcadas, y una huella del último texto dicho
  para no repetirlo. Para reconocer una conversación se guarda una huella del
  título, no el nombre del contacto ni del grupo.
- Del texto de una notificación **solo se guarda lo que la app alcanzó a decir**, y
  solo si el historial está encendido: dura 24 horas, hay 100 como mucho, y se
  borra desde su pantalla. Lo que no se dijo no guarda su contenido: solo el motivo
  y el nombre de la app. Los códigos de verificación no se guardan nunca, ni se
  muestran.
- Todo se queda en el teléfono: la app no tiene permiso de internet, y el respaldo
  del sistema está cerrado por los dos caminos (copia en la nube y traspaso a otro
  teléfono) con `allowBackup="false"` y las reglas de `res/xml`.
- **Pendientes antes de compartirla con más gente:**
  - El texto crudo viene encendido por defecto en esta versión, porque hace falta
    para probarla. Antes de repartirla, el valor por defecto pasa a apagado.
  - El permiso de contactos se queda declarado mientras la app sea de uso
    personal. Para distribuirla hay que quitarlo del manifiesto y dejar solo el
    nombre que traiga la pantalla, porque José no lo va a conceder y una app que
    pide un permiso que no usa asusta a cualquiera.

## Cómo se instala

El APK está en la última publicación:

```
https://github.com/josefrs77-sudo/aviso/releases/latest
```

Android va a pedir permiso para instalar aplicaciones desde el navegador la
primera vez. Es normal.

Después hay que darle dos permisos, en este orden:

1. **Accesibilidad**: Ajustes, Accesibilidad, y encender *Aviso*. Si el
   interruptor sale gris y dice "Ajustes restringidos", primero hay que abrir
   Ajustes, Aplicaciones, Aviso, el menú de tres puntos de arriba a la derecha, y
   elegir **Permitir ajustes restringidos**. Esto pasa con todas las apps
   instaladas desde un archivo y no desde una tienda.
2. **Teléfono**: para saber cuándo empieza y cuándo termina el tono.
3. **Contactos** (opcional): para buscar en la agenda el nombre del número que
   llama. Sin él la app sigue funcionando: dice el nombre si la pantalla lo trae
   y, si no, dice el número.
4. **Acceso a notificaciones** (solo si se quieren oír las notificaciones): está
   en el apartado Notificaciones de la app, con un renglón que abre la pantalla
   del sistema. Ahí se busca **Aviso** y se enciende.

## Documentos del proyecto

- `docs/renglones.md`: la forma de los renglones que muestran un valor y cambian
  al tocarlos, y el plan C cuando uno se resiste.
- `docs/notificaciones.md`: cómo se leen las notificaciones, qué se puede leer y
  qué no, los problemas conocidos y las etapas.
- `docs/voz-y-notificaciones.md`: el plan para elegir la voz y para leer
  notificaciones, con las opciones y sus contras.

## Licencia

Apache 2.0. Ver [LICENSE](LICENSE).
