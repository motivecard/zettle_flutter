// swift-tools-version: 5.9
// The swift-tools-version declares the minimum version of Swift required to build this package.

import PackageDescription

// Los tres xcframeworks del SDK de Zettle se descargan como zips de la release de
// GitHub (exactamente lo que hace el Package.swift oficial de iZettle/sdk-ios) en
// vez de depender del repo por git: SwiftPM clonaría su historial completo
// (~1.5 GB, porque Zettle guarda los binarios dentro de git) en cada máquina y CI.
// Para subir de versión: cambiar `sdkVersion` y recalcular los tres checksums con
// `swift package compute-checksum <zip>` (deben coincidir con los del Package.swift
// oficial del tag correspondiente).
let sdkVersion = "4.70.4"
let sdkBase = "https://github.com/iZettle/sdk-ios/releases/download/\(sdkVersion)"

let package = Package(
  name: "zettle",
  platforms: [
    .iOS("15.0")
  ],
  products: [
    .library(name: "zettle", targets: ["zettle"])
  ],
  targets: [
    .target(
      name: "zettle",
      dependencies: ["iZettleSDK", "iZettlePayments", "PPRiskMagnes"]
    ),
    .binaryTarget(
      name: "iZettleSDK",
      url: "\(sdkBase)/iZettleSDK.xcframework.zip",
      checksum: "3dbeb9d230973e82508072da8650e5e777322a75d1461bf317ab3864471e7b2e"
    ),
    .binaryTarget(
      name: "iZettlePayments",
      url: "\(sdkBase)/iZettlePayments.xcframework.zip",
      checksum: "47ef33a2fe781895c3492f980732500e6c43cbebf7099b487e280184e24f8311"
    ),
    .binaryTarget(
      name: "PPRiskMagnes",
      url: "\(sdkBase)/PPRiskMagnes.xcframework.zip",
      checksum: "f3d63ca13f921e1f51c4a407684162316293a127ac25364ee1eb07a2487f8f65"
    ),
  ]
)
