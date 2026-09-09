## 0.6.0

* iOS solo por Swift Package Manager: se elimina el podspec. El SDK de Zettle 4.70.4 llega como tres binary targets por URL con checksum (los mismos zips y checksums del Package.swift oficial), sin clonar el historial de 1.5 GB de `iZettle/sdk-ios`.

## 0.5.0

* Zettle SDK iOS 4.25.1 → 4.61.0 y Android 2.29.2 → 2.52.1 (sin cambios de API en el plugin).
* Android: guardia de AGP 9 (Estrategia 2 de built-in Kotlin); `minSdk` 23; `kotlin.compilerOptions` en vez de `kotlinOptions`.
* iOS: plugin en Swift puro con layout dual (`ios/zettle/Package.swift` + podspec) para Swift Package Manager; se elimina el shim Objective-C.

## 0.4.0

* Android: build.gradle modernizado para AGP 8.13 / KGP 2.3 / JDK 17.

## 0.3.0

* SDK update

## 0.2.4

* SDK update

## 0.2.3

* Expose isInitialized property to check if the SDK is already initialized.

## 0.2.2

* Throw dart exception if already initialised to prevent it being thrown in native code.

## 0.2.1

* Keep the static analyser happy

## 0.2.0

* Gradle updates for github maven authentication
* Update README

## 0.1.1

* Update README

## 0.1.0

* Initial release with Android and iOS support
