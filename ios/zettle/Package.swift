// swift-tools-version: 5.9
// The swift-tools-version declares the minimum version of Swift required to build this package.

import PackageDescription

let package = Package(
  name: "zettle",
  platforms: [
    .iOS("15.0")
  ],
  products: [
    .library(name: "zettle", targets: ["zettle"])
  ],
  dependencies: [
    // Misma versión que `s.dependency 'iZettleSDK'` en zettle.podspec: los dos
    // caminos (SPM y CocoaPods) deben empaquetar el mismo binario de pagos.
    // Tope: la última versión publicada en CocoaPods trunk (4.61.0); Zettle no
    // publicó 4.61.1 ni 4.70.x como pods, solo como tags de GitHub.
    .package(url: "https://github.com/iZettle/sdk-ios", exact: "4.61.0")
  ],
  targets: [
    .target(
      name: "zettle",
      dependencies: [
        .product(name: "sdk-ios", package: "sdk-ios")
      ]
    )
  ]
)
