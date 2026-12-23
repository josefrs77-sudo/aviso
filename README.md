# Aviso de notificaciones y llamadas

App para Android que dice en voz alta quién llama mientras suena el teléfono.
Pensada primero para lectores de pantalla, y usable por quien ve.

Es una app personal. No está en ninguna tienda.

**Esta primera versión solo anuncia llamadas.** La parte de leer notificaciones
todavía no está: primero se comprueba que leer la pantalla de la llamada
funcione en el teléfono, y si no funciona el proyecto se detiene ahí.

## Cómo sabe quién llama

No pide el papel de identificador de llamadas ni permisos de registro de
llamadas. Lee la pantalla de la llamada entrante con su propio servicio de
accesibilidad: ahí ya están escritos el nombre del contacto y el número, y se
leen como se lee cualquier otra pantalla.

Ventaja: no le quita el papel a la app de spam que ya esté puesta.

Riesgo, dicho claro: depende de la pantalla de llamadas del teléfono. Si el
fabricante la cambia, puede dejar de leer bien. Es la misma razón por la que
TalkBack quitó su opción de anunciar llamadas hace años.

## Qué hace

- **Activo**: enciende o apaga todo.
- **Llamadas**:
  - **Texto antes del nombre**: se puede cambiar o dejar vacío.
  - **Qué leer**: nombre, nombre y número, o solo número. Si no hay nombre, cae
    al número.
  - **Repeticiones**: una cantidad de veces, o hasta que termine el tono.
  - **Probar la voz**: dice un ejemplo sin esperar a que alguien llame.
  - **Permiso de accesibilidad**: abre la pantalla del sistema.
  - **Última lectura de la pantalla**: lo último que la app alcanzó a leer de la
    pantalla de la llamada. Si no funciona, ahí se ve por qué.
- **Acerca de**: versión y licencia.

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

## Licencia

Apache 2.0. Ver [LICENSE](LICENSE).
