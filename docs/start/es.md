# Driver Driver para Android

[English](en.md) · **Español** · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · [Bahasa Indonesia](id.md) · [Русский](ru.md)

Encuentra drivers de GPU para tu emulador, sigue a sus creadores en GitHub y guarda qué versión te funcionó en cada juego.

**[Descargar el APK más reciente](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.3](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.3)

> Los menús de la versión 0.9.3 están en inglés. El APK instala Driver Driver. El ZIP o ADPKG es el archivo que eliges en el emulador.

## ¿Hace falta cambiar de driver?

Si el juego se ve bien y va fluido, deja el driver del sistema. Si faltan texturas o el juego se cierra, quizá te ayude probar otro. Primero comprueba si el emulador permite importar drivers. Turnip sirve para ciertas GPU Qualcomm Adreno. Si tienes una Mali, evita los paquetes para Adreno.

## Prueba con un solo juego

1. En **Assets** de GitHub, instala el archivo **.apk**. Driver Driver requiere Android 8 o posterior. Algunos drivers piden una versión más reciente. No necesitas root ni una cuenta de GitHub.
2. Elige **Simple** si es tu primer driver o **Advanced** para comparar versiones. La guía usa los controles de la app. Puedes salir con **Skip**.

<img src="../screenshots/guide/modes.png" alt="Elige Simple o Advanced" width="640">

3. Pulsa **Choose a folder**. En el selector de Android, crea una carpeta llamada **Drivers** dentro de Documentos. Ábrela y confirma con **Usar esta carpeta** y **Permitir**.
4. Comprueba la GPU y lee las notas del creador. Si tienes dudas, quédate con el driver del sistema. Si es compatible, descarga un solo ZIP o ADPKG y déjalo sin descomprimir.

<img src="../screenshots/guide/simple-start.png" alt="Elige la carpeta donde se guardarán los drivers" width="640">

## Prueba un driver y vuelve al anterior si hace falta

Tras la descarga, pulsa **Show install steps**. En el modo avanzado, abre **My drivers → Install guide**. Apunta qué driver usas. En los ajustes gráficos del juego dentro del emulador, busca **Driver de GPU** o **Driver manager**. Importa el archivo, selecciónalo y reinicia el juego para probar la misma escena.

<img src="../screenshots/guide/install.png" alt="Consulta la carpeta y el nombre del archivo antes de abrir el emulador" width="640">

Si va peor, cierra el juego, selecciona **Sistema**, **Predeterminado** o el último driver que te funcionó y vuelve a abrirlo. El driver de Android queda intacto.

<img src="../screenshots/guide/switch-back.png" alt="Vuelve al último driver que funcionaba" width="640">

## Seguir a un creador

En **Advanced**, termina la guía o pulsa **Skip**. Ve a **Drivers → Creators → Add own** y pulsa **Continue** si aparece. Pega el enlace al repositorio público de GitHub o escribe `autor/repositorio` y pulsa **Add source**. Busca los drivers en **Releases**. Evita los archivos de código fuente que genera GitHub.

**[Informar de un problema](https://github.com/chosen-man/driver-driver/issues/new)** · Indica la GPU, la versión de Android, el emulador, el juego y el nombre del archivo. Omite códigos, datos personales y archivos privados.
