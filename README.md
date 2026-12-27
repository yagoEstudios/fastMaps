# fastMaps

App Android que saca las coordenadas de un link de Google Maps en menos de un segundo y abre el destino en Waze, TomTom, Google Maps u otra app.

[⬇ Descargar APK](https://github.com/yagoEstudios/fastMaps/releases)

## Uso

En Google Maps: **Compartir → fastMaps**. También se puede pegar el link en la app.

Si está instalada la app Velocímetro flotante, Waze se abre con sus burbujas de velocidad y límite.

## Web (iPhone y ordenador)

**https://yagoestudios.github.io/fastMaps/**: copia el link en Google Maps y pulsa **Pegar y buscar**. Está en `docs/`; los links cortos los expande un Worker gratuito de Cloudflare, porque el navegador no puede leer su redirección.

## Cómo funciona

1. Lee la redirección del link corto sin cargar la página de Maps.
2. Si la URL larga ya trae las coordenadas, las usa.
3. Si solo trae el ID del lugar (links de móvil), las lee del mapa embebido de Google, que pesa ~3 KB.

## Compilar

```bash
./gradlew assembleDebug
```

Requiere Android 10 o superior.
