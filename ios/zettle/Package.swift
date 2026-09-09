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
    .package(url: "https://github.com/iZettle/sdk-ios", exact: "4.70.4")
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
