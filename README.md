# Mifare Lab

APK Android para **investigación e ingeniería inversa de tarjetas Mifare Classic propias**,
usando el NFC interno del teléfono (API `android.nfc.tech.MifareClassic`). Sin root, sin hardware externo.

## Qué hace

- Vuelca tarjetas Mifare Classic 1K / 2K / 4K probando un diccionario de claves públicas.
- Guarda cada volcado con timestamp (JSON, en el almacenamiento interno de la app; botones "Compartir último/todos" para sacarlos del móvil).
- **Diff** automático contra el volcado anterior de la misma tarjeta (por UID).
- Detecta **value-blocks** en formato nativo Mifare (candidatos a saldo/créditos).
- Detecta **contadores monótonos** a lo largo del histórico de volcados.

## Flujo de ingeniería inversa

1. Abre la app, acerca la tarjeta, no la muevas → primer volcado.
2. Usa la tarjeta (un uso, una recarga, lo que sea sobre tu propio equipo).
3. Vuelve a volcar → la app te marca qué bloques y bytes cambiaron.
4. Repite varias veces: los patrones (saldo, contador) se vuelven evidentes.

## Compilar (sin PC)

El build corre en los **runners en la nube de GitHub** (`ubuntu-latest`), no en self-hosted.
Tu PC puede estar apagado.

1. Sube este proyecto a un repo de GitHub.
2. En **Actions**, lanza el workflow *Build APK* (o haz push a `main`).
3. Descarga el artefacto `mifare-lab-debug` → contiene el `.apk`.
4. Instálalo en el Redmi (permite "orígenes desconocidos").

## Alcance legal

Pensado para tarjetas de tu propiedad y tarjetas en blanco de laboratorio.
El diccionario sólo incluye claves de dominio público / de fábrica, no claves de ningún operador.
