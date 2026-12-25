# Aviso de notificaciones y llamadas

App para Android que dice en voz alta quién llama mientras suena el teléfono.
Pensada primero para lectores de pantalla, y usable por quien ve.

Es una app personal. No está en ninguna tienda.

**Esta primera versión solo anuncia llamadas.** La parte de leer notificaciones
todavía no está: primero se comprueba que leer la pantalla de la llamada
funcione en el teléfono, y si no funciona el proyecto se detiene ahí.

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
  - **Motor de voz**: no se elige; se usa el del teléfono, el mismo que el lector
    de pantalla, y la app dice cuál responde de verdad.
  - **Voz**: abre la lista de voces del motor, en español primero, sin las que no
    están descargadas ni las que piden internet.
  - **Velocidad** y **Tono**: de lenta a rapidísima y de muy grave a muy agudo,
    con lo normal en el centro.
  - **Canal de audio**: Notificaciones, Timbre, Multimedia o Alarma. Cada uno
    tiene su propio volumen, y la app dice cuál se calla en vibración o silencio.
  - **Restablecer la voz**: vuelve todo a la voz del teléfono.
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
- Todo se queda en el teléfono: la app no tiene permiso de internet.
- **Pendiente antes de compartirla con más gente:** el texto crudo viene
  encendido por defecto en esta versión, porque hace falta para probarla. Antes
  de repartirla, el valor por defecto pasa a apagado.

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

## Documentos del proyecto

- `docs/renglones.md`: la forma de los renglones que muestran un valor y cambian
  al tocarlos, y el plan C cuando uno se resiste.
- `docs/voz-y-notificaciones.md`: el plan para elegir la voz y para leer
  notificaciones, con las opciones y sus contras.

## Licencia

Apache 2.0. Ver [LICENSE](LICENSE).
