waiting for an idea sick freaks

# Pio XII Deportes

Aplicación para consultar y administrar el inventario de balones, sus préstamos y devoluciones, el calendario de profesores y los partidos de Tarde Deportiva.

## Cómo funciona la aplicación

La aplicación principal está en [`app.py`](app.py). Streamlit vuelve a ejecutar el archivo cuando la persona interactúa con la página; por eso el código conserva los datos de sesión y vuelve a consultar los datos necesarios después de las acciones.

El recorrido general es:

1. Cargar [`styles.css`](styles.css) y leer las credenciales de Supabase.
2. Crear el cliente de Supabase y restaurar la sesión usando los tokens guardados en la sesión actual de Streamlit.
3. Si no hay una sesión válida, mostrar las opciones para iniciar sesión, crear una cuenta o entrar como invitado. La ejecución se detiene aquí hasta que haya una sesión.
4. Si corresponde, mostrar la guía de bienvenida.
5. Consultar el inventario compartido, calcular cuántos balones están disponibles y prestados y mostrar el menú lateral.
6. Consultar el calendario o los partidos solo al abrir su sección. Así, un problema en una de esas tablas no impide usar las demás secciones.
7. Validar las acciones, guardarlas en Supabase y volver a cargar la vista para mostrar los datos actualizados.

## Secciones de la página

| Sección | Qué permite hacer |
| --- | --- |
| **Inicio** | Ver el resumen del inventario y registrar préstamos o devoluciones. |
| **Inventario** | Buscar por código o nombre, filtrar por estado y descargar una lista en formato CSV con encabezados en español. |
| **Nuevo préstamo** | Elegir un balón disponible e indicar quién lo recibe. |
| **Devolución** | Elegir un balón prestado, confirmar su devolución y volver a marcarlo como disponible. |
| **Administrar balones** | Agregar códigos, corregir el código de un balón disponible o retirar del inventario un balón disponible. |
| **Calendario de profesores** | Agregar y consultar eventos; cada cuenta puede cancelar sus propios eventos. |
| **Tarde Deportiva** | Consultar los partidos de un viernes, agregarlos, guardar resultados y ver el resumen por equipo y el historial. |

Las operaciones de préstamo y devolución actualizan el estado del balón solo si sigue en el estado esperado. Esto evita registrar un préstamo para un balón que ya fue prestado o una devolución para uno que ya está disponible.

## Inicio de sesión y guía de bienvenida

La autenticación se realiza con Supabase:

- **Cuenta normal:** se inicia sesión con correo y contraseña. La aplicación conserva los tokens en `st.session_state` durante la sesión de Streamlit y los renueva al volver a cargar la página.
- **Cuenta nueva:** durante el registro se agrega el marcador `pio_xii_tutorial_completado: false` a los metadatos de la cuenta. Si Supabase exige confirmar el correo, el marcador permanece en la cuenta y la guía aparece después de iniciar sesión.
- **Cuenta de invitado:** se usa el acceso anónimo de Supabase. Cada vez que se inicia una nueva sesión como invitado se programa la guía. Completarla no guarda el marcador, para que vuelva a aparecer en la siguiente entrada como invitado.
- **Cuentas existentes sin marcador:** reciben la guía una vez. Al pulsar **Entendido**, la aplicación guarda el marcador como completado en los metadatos de Supabase. Si no puede guardarlo, informa del error y mantiene la guía abierta para volver a intentarlo.

La guía tiene cinco pasos y también se puede volver a abrir desde **Ver tutorial** en el menú lateral. No requiere crear una tabla ni ejecutar una migración adicional.

El modo invitado **puede modificar los datos compartidos**. No es un modo de solo lectura: puede afectar al inventario, los préstamos, el calendario y los resultados deportivos, según las políticas de Supabase configuradas para la aplicación.

### Acceso biométrico en Android

La aplicación Android nativa permite activar el acceso biométrico después de iniciar sesión con una cuenta normal. La huella o el rostro desbloquean una clave local protegida por Android Keystore; esa clave protege el token de renovación de Supabase cifrado en el dispositivo. Al volver a entrar, Android solicita la biometría y la app renueva la sesión con Supabase. Los tokens renovados se vuelven a cifrar. La biometría nunca se envía al servidor.

Esta función es opcional, solo para la app Android y solo está disponible si el dispositivo ofrece biometría fuerte configurada. La contraseña sigue disponible como alternativa. Cerrar sesión elimina la sesión biométrica local; añadir o cambiar las huellas puede invalidar su clave y requerir que se vuelva a iniciar sesión con contraseña y se active de nuevo. El acceso de invitados no guarda una sesión biométrica.

Esto es un desbloqueo local de una sesión existente, no un passkey ni una autenticación biométrica de Supabase. La página Streamlit conserva su propio flujo de correo y contraseña.

### Release Android independiente

La edición **Zona Deportiva Pio XII** usa el identificador `com.UrNoTsuki.PIOXII.v2` y puede instalarse junto a la aplicación anterior. Es una aplicación separada: no actualiza la versión 1.7 ni hereda sus datos locales. Su firma usa una clave nueva, guardada localmente en `app/android-v2.keystore`; las contraseñas se configuran en `app/keystore-v2.properties`, creado a partir de [`keystore-v2.properties.example`](app/keystore-v2.properties.example). No publiques ni compartas esos archivos: conserva copias seguras de la clave y sus contraseñas para poder firmar futuras actualizaciones de esta edición.

## Archivos principales

| Archivo | Responsabilidad |
| --- | --- |
| [`app.py`](app.py) | Configuración, autenticación, consultas y cambios en Supabase, formularios y navegación de la aplicación. |
| [`app_helpers.py`](app_helpers.py) | Funciones pequeñas sin interfaz: decide si corresponde mostrar la guía, prepara las filas del inventario y genera su archivo CSV. |
| [`styles.css`](styles.css) | Colores, disposición, estados visuales y adaptación de la interfaz a pantallas pequeñas. |
| [`supabase_schema.sql`](supabase_schema.sql) | Tablas, restricciones, índices, permisos y políticas de seguridad por fila de Supabase. |
| [`test.py`](test.py) | Pruebas de la lógica de la guía, el formato de fechas y la exportación del inventario. |
| [`pio-xii-deportes.html`](pio-xii-deportes.html) | Vista HTML estática de consulta; no se conecta a Supabase ni representa datos actuales. |
| [`manifest.json`](manifest.json) | Metadatos de instalación e icono. No se debe asumir que la aplicación web lo esté usando: comprueba que esté enlazado y servido antes de probar una instalación como aplicación. |
| [`requirements.txt`](requirements.txt) | Dependencias de Python necesarias para ejecutar el proyecto. |
| [`LauncherActivity.java`](app/app/src/main/java/com/UrNoTsuki/PIOXII/LauncherActivity.java) | Interfaz nativa Android, formularios y solicitudes de autenticación biométrica. |
| [`SupabaseClient.java`](app/app/src/main/java/com/UrNoTsuki/PIOXII/SupabaseClient.java) | Cliente REST de Supabase para la app Android y renovación de sesión. |
| [`BiometricSessionStore.java`](app/app/src/main/java/com/UrNoTsuki/PIOXII/BiometricSessionStore.java) | Cifrado local del token de renovación y protección de la clave con Android Keystore. |

La lógica visual y las operaciones de datos siguen en gran parte dentro de `app.py`. [`app_helpers.py`](app_helpers.py) contiene las transformaciones que conviene poder probar sin iniciar Streamlit ni conectarse a Supabase. Esta separación es intencionalmente pequeña; no implica que la aplicación ya tenga capas independientes para todas sus secciones.

## Datos y permisos en Supabase

La aplicación usa estas tablas:

- **`balones`:** código, disponibilidad, persona a quien se prestó y fecha del préstamo. Una restricción de la base de datos mantiene coherentes el estado y los datos del préstamo.
- **`teacher_calendar_events`:** profesor, evento, fecha, horario y cuenta propietaria. La base de datos impide crear eventos con una hora final anterior o igual a la hora de inicio.
- **`tarde_deportiva_matches`:** viernes, deporte, hora, equipos, resultado y notas. La base de datos exige que la fecha sea viernes y que ambos marcadores estén informados juntos o queden ambos vacíos.

En [`supabase_schema.sql`](supabase_schema.sql), las personas autenticadas pueden administrar el inventario y los partidos compartidos. Pueden consultar el calendario y agregar eventos; solo la cuenta propietaria puede borrar cada evento. El código de la aplicación también limita la cancelación a los eventos propios.

Para configurar una base de datos nueva, revisa el contenido de `supabase_schema.sql` y ejecútalo en el editor SQL de Supabase. El script activa la seguridad por fila y reemplaza las políticas existentes de esas tres tablas por las políticas definidas en el archivo. Si el proyecto ya tiene políticas personalizadas, revísalas antes de ejecutarlo.

El acceso anónimo debe estar habilitado en la configuración de autenticación de Supabase para que funcione **Entrar como invitado**. Una cuenta anónima sigue siendo una cuenta autenticada para las políticas de la base de datos; aplica los permisos que realmente quieres conceder a los invitados.

## Configuración local

Se necesita Python y las credenciales públicas de un proyecto Supabase. Desde PowerShell:

```powershell
python -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install -r requirements.txt
```

Configura las credenciales como secretos locales de Streamlit en `.streamlit/secrets.toml`:

```toml
SUPABASE_URL = "https://tu-proyecto.supabase.co"
SUPABASE_PUBLISHABLE_KEY = "tu-clave-publica"
```

También se aceptan las variables de entorno `SUPABASE_URL` y `SUPABASE_PUBLISHABLE_KEY`; `SUPABASE_ANON_KEY` es una alternativa a la clave publicable. No guardes claves secretas ni claves de administrador en el repositorio. La aplicación rechaza las claves privilegiadas y espera que el acceso se limite mediante políticas de seguridad por fila.

Inicia la aplicación con:

```powershell
streamlit run app.py
```

## Pruebas y revisión de cambios

Ejecuta las pruebas disponibles con:

```powershell
python -m unittest -v test
```

Estas pruebas verifican la lógica auxiliar, el formato legible de las filas y los encabezados del CSV. **No** prueban una sesión real de Supabase ni hacen pruebas de extremo a extremo de la interfaz.

Para revisar un cambio de forma segura:

1. Ejecuta las pruebas antes de empezar y guarda su resultado como referencia.
2. Sigue un flujo completo: entrada, acción, consulta o actualización de datos y mensaje que recibe la persona.
3. Comprueba los casos normales, los datos vacíos, la entrada inválida, los permisos denegados y los errores de conexión.
4. Mantén cada refactor pequeño y vuelve a ejecutar las pruebas después de cada cambio.
5. Mide antes de optimizar. En particular, no agregues caché a datos compartidos sin definir cuánto tiempo pueden quedar desactualizados y cómo se invalidan después de una modificación.
6. Prueba la interfaz en una pantalla pequeña y con una cuenta de invitado antes de publicar cambios que afecten a esos flujos.

La vista HTML estática no sustituye la aplicación Streamlit. Muestra claramente que no contiene los datos actuales y debe tratarse solo como una copia de consulta.
