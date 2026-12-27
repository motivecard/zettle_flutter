// swift-tools-version: 5.9
// The swift-tools-version declares the minimum version of Swift required to build this package.

import PackageDescription

// Los cuatro xcframeworks del SDK de Zettle se descargan como zips de la release de
// GitHub (exactamente lo que hace el Package.swift oficial de iZettle/sdk-ios) en
// vez de depender del repo por git: SwiftPM clonaría su historial completo
// (~1.5 GB, porque Zettle guarda los binarios dentro de git) en cada máquina y CI.
// Para subir de versión: cambiar `sdkVersion` y recalcular los cuatro checksums con
// `swift package compute-checksum <zip>` (deben coincidir con los del Package.swift
// oficial del tag correspondiente).
let sdkVersion = "5.2.2"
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
      dependencies: ["iZettleSDK", "ZettleCore", "iZettlePayments", "PPRiskMagnes"]
    ),
    .binaryTarget(
      name: "iZettleSDK",
      url: "\(sdkBase)/iZettleSDK.xcframework.zip",
      checksum: "1a5670be015b93ca40100ba1164bf2e97ed136171f0dc51e91187060051b62a7"
    ),
    .binaryTarget(
      name: "ZettleCore",
      url: "\(sdkBase)/ZettleCore.xcframework.zip",
      checksum: "d0d015311b920905e8e2be4dd0a37563d976aa4ffe8b53787712204cd412bde1"
    ),
    .binaryTarget(
      name: "iZettlePayments",
      url: "\(sdkBase)/iZettlePayments.xcframework.zip",
      checksum: "f97c990071f6c9e7d00fa0fee9d78e4dffb696278105fb8690cc7cfc7cfd9b32"
    ),
    .binaryTarget(
      name: "PPRiskMagnes",
      url: "\(sdkBase)/PPRiskMagnes.xcframework.zip",
      checksum: "b69f84b6ad9c0a5208be76c226853ddfe44eb64e0e5f902ed31a5e83c7f65a59"
    ),
  ]
)
