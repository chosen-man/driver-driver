# Driver Driver para Android

[English](en.md) · **Español** · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

Encuentra drivers de GPU para tu emulador, sigue a sus creadores en GitHub y guarda qué versión te funcionó en cada juego. Puedes usar la app en un teléfono, una tablet, una consola portátil o Android TV con un emulador compatible.

**[Descargar el APK más reciente](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.5](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.5)

> El APK instala Driver Driver. El ZIP o ADPKG es el archivo que eliges en el emulador.

## ¿Hace falta cambiar de driver?

Si el juego se ve bien y va fluido, deja el driver del sistema. Si faltan texturas o el juego se cierra, quizá te ayude probar otro. Primero comprueba si el emulador permite importar drivers. Turnip sirve para ciertas GPU Qualcomm Adreno. Si tienes una Mali, evita los paquetes para Adreno.

## Prueba con un solo juego

1. En **Assets** de GitHub, instala el archivo **.apk**. Driver Driver requiere Android 8 o posterior. Algunos drivers piden una versión más reciente. No necesitas root ni una cuenta de GitHub.
2. Toca el globo para elegir el idioma. Elige <strong>Simple</strong> si es tu primera vez o <strong>Avanzado</strong> para comparar versiones y seguir a creadores. Puedes cambiar el idioma en <strong>Ajustes → Apariencia → Idioma</strong>.

<img src="images/es-mode.png" alt="Selección de modo en un teléfono" width="210">

En la guía del modo <strong>Avanzado</strong>, abre <strong>Creadores</strong>, elige a quién seguir y pulsa <strong>Listo</strong>.

3. Elige una carpeta que puedas abrir desde el emulador. En Android 10 o posterior, <strong>Descargas → Driver Driver</strong> organiza los archivos por creador. Si Android te permite elegir otra carpeta, puedes crearla en Documentos.
4. Comprueba la GPU y lee las notas del creador. Si tienes dudas, quédate con el driver del sistema. Si es compatible, descarga un solo ZIP o ADPKG y déjalo sin descomprimir.

<img src="images/es-home.png" alt="Versiones filtradas por GPU en una consola portátil" width="710">

## Prueba un driver y vuelve al anterior si hace falta

Tras la descarga, pulsa <strong>Ver pasos de instalación</strong>. En el modo avanzado, abre <strong>Mis drivers → Guía de instalación</strong>. Apunta qué driver usas. En los ajustes gráficos del juego dentro del emulador, busca **Driver de GPU** o **Driver manager**. Importa el archivo, selecciónalo y reinicia el juego para probar la misma escena.

Si el juego no tiene un menú de drivers, revisa los ajustes gráficos generales del emulador. Los cambios pueden afectar a otros juegos.

<img src="images/es-install.png" alt="Consulta la carpeta y el nombre del archivo antes de abrir el emulador" width="710">

Si va peor, cierra el juego, selecciona **Sistema**, **Predeterminado** o el último driver que te funcionó y vuelve a abrirlo. El driver de Android queda intacto.

<img src="images/es-recover.png" alt="Vuelve al último driver que funcionaba" width="710">

## Seguir a un creador

En <strong>Avanzado</strong>, termina la guía o pulsa <strong>Omitir</strong>. Ve a <strong>Drivers → Creadores → Añadir</strong> y pulsa <strong>Continuar</strong> si aparece. Pega el enlace al repositorio público de GitHub o escribe `autor/repositorio` y pulsa <strong>Añadir fuente</strong>. Busca los drivers en **Releases**. Evita los archivos de código fuente que genera GitHub.

## [Eden Autopilot (beta)](../eden-preview.md)

<strong>Avanzado → Juegos → Eden Autopilot (beta)</strong>

Esta función opcional requiere Android 11 o posterior y la versión estándar de Eden 0.2.1 para Android. Con tu permiso, Driver Driver verifica y copia el ZIP del driver. Tú eliges el driver de cada juego en Eden. Si algo falla, toca el icono del insecto.

<img src="images/es-autopilot.png" alt="Eden Autopilot (beta) · Probar Autopilot · Ahora no · Informar de un problema" width="710">

**[Informar de un problema](https://github.com/chosen-man/driver-driver/issues/new)** · Indica la GPU, la versión de Android, el emulador, el juego y el nombre del archivo. Omite códigos, datos personales y archivos privados.
