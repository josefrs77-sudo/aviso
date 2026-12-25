# Renglones con valor: la forma que funciona

Regla del proyecto para cualquier renglón que muestra un valor y lo cambia al
tocarlo (Activo, Qué leer, Repeticiones, Texto crudo, Permiso de contactos…).
Nació de un problema real: el lector de pantalla leía el valor viejo después de
tocarlo, y a veces ni lo leía.

## La forma

1. **Etiqueta fija.** El texto del renglón es siempre el mismo ("Repeticiones").
   No cambia nunca, para que el foco no salte ni el lector diga cosas distintas
   en el mismo lugar.
2. **El valor va como descripción de estado**, no como texto aparte:
   `semantics { stateDescription = valor }`. Así el lector dice
   "Repeticiones, dos veces, botón" al enfocar, en un solo renglón.
3. **Al tocar se anuncia el valor nuevo**:
   `view.announceForAccessibility("$etiqueta: $nuevo")`. El foco no se mueve y el
   valor nuevo se oye en el momento.
4. **El texto visible del valor se rehace cuando cambia**: `key(valor) { Text(...) }`
   envolviendo solo el texto del valor, nunca el renglón entero. Si se rehiciera
   el renglón, el foco se iría a otro lado en cada cambio.
5. El texto visible del valor lleva `clearAndSetSemantics { }` para que no se lea
   dos veces: ya va en el estado.

Está en `MainActivity.kt`, en `FilaConValor`. Los siete renglones de la app lo
usan.

## Cuándo NO se usa

Para lo que no guarda un valor sino que hace algo (abrir otra pantalla, probar
la voz, borrar el diagnóstico) va el renglón simple: `Fila`, con
`clickable(role = Role.Button)` y sin valor.

## Plan C, el último recurso

Si un renglón se resiste aunque tenga la forma de arriba (el lector no lo
anuncia, o no lee el valor), se cambia por un control estándar con su etiqueta:

- una **casilla** (`Checkbox`) para lo que se prende y se apaga,
- un **cuadro de edición** (`OutlinedTextField`) para lo que se escribe.

Son controles que todos los lectores conocen y anuncian sin ayuda. Se pierde
la fila única y el anuncio al tocar, así que es el último recurso, no el
primero.

## El mismo principio fuera de los renglones

La regla de fondo sirve para cualquier dato que se lea de una pantalla ajena:
**no adivinar por descarte, usar la estructura**. En la llamada entrante, el
nombre se busca por su lugar respecto al número y a las etiquetas de la pantalla,
no por "el primer texto que no sea un botón": así fue como "Última llamada: Ayer"
se coló como nombre en una llamada real. Está en `nombreDeLaPantalla` y
`leerNombre`, en `Texto.kt`, con sus pruebas.

## Referencias

- Semántica de accesibilidad en Compose: https://developer.android.com/develop/ui/compose/accessibility/semantics
- `stateDescription`: https://developer.android.com/reference/kotlin/androidx/compose/ui/semantics/package-summary
- `announceForAccessibility`: https://developer.android.com/reference/android/view/View#announceForAccessibility(java.lang.CharSequence)
