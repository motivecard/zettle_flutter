import Flutter
import UIKit
import iZettleSDK

public class ZettlePlugin: NSObject, FlutterPlugin {
  private static let posixLocale = Locale(identifier: "en_US_POSIX")

  public static func register(with registrar: FlutterPluginRegistrar) {
    let channel = FlutterMethodChannel(name: "zettle", binaryMessenger: registrar.messenger())
    let instance = ZettlePlugin()
    registrar.addMethodCallDelegate(instance, channel: channel)
  }

  private func topController() -> UIViewController? {
    let windowScenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
    let activeScene = windowScenes.first { $0.activationState == .foregroundActive } ?? windowScenes.first
    let window = activeScene?.windows.first { $0.isKeyWindow } ?? activeScene?.windows.first
    var top = window?.rootViewController
    while let presented = top?.presentedViewController {
      top = presented
    }
    return top
  }

  private func decimalAmount(from raw: Any?) -> NSDecimalNumber? {
    guard let number = raw as? NSNumber else { return nil }
    let formatted = String(format: "%.2f", locale: Self.posixLocale, number.doubleValue)
    let decimal = NSDecimalNumber(string: formatted, locale: Self.posixLocale)
    return decimal == .notANumber ? nil : decimal
  }

  public func handle(_ call: FlutterMethodCall, result: @escaping FlutterResult) {
    let pluginResponse = ZettlePluginResponse(methodName: call.method)

    switch call.method {
    case "init":
      guard let args = call.arguments as? [String: Any] else {
        pluginResponse.status = false
        pluginResponse.message = ["result": false, "errors": "Missing init arguments"]
        result(pluginResponse.toDict())
        return
      }
      let initResult = _init(args)
      pluginResponse.status = initResult
      pluginResponse.message = ["result": initResult]
      result(pluginResponse.toDict())

    case "requestPayment":
      guard let args = call.arguments as? [String: Any] else {
        pluginResponse.status = false
        pluginResponse.message = ["status": "failed", "errors": "Missing payment arguments"]
        result(pluginResponse.toDict())
        return
      }
      _requestPayment(args) { success, message in
        pluginResponse.status = success
        pluginResponse.message = message
        result(pluginResponse.toDict())
      }

    case "requestRefund":
      guard let args = call.arguments as? [String: Any] else {
        pluginResponse.status = false
        pluginResponse.message = ["status": "failed", "errors": "Missing refund arguments"]
        result(pluginResponse.toDict())
        return
      }
      _requestRefund(args) { success, message in
        pluginResponse.status = success
        pluginResponse.message = message
        result(pluginResponse.toDict())
      }

    case "showSettings":
      let presented = _showSettings()
      pluginResponse.status = presented
      pluginResponse.message = presented ? [:] : ["errors": "Unable to find active view controller"]
      result(pluginResponse.toDict())

    case "showTippingSettings":
      let presented = _showTippingSettings()
      pluginResponse.status = presented
      pluginResponse.message = presented ? [:] : ["errors": "Unable to find active view controller"]
      result(pluginResponse.toDict())

    default:
      pluginResponse.status = false
      pluginResponse.message = ["result": "Method not implemented"]
      result(pluginResponse.toDict())
    }
  }

  func _init(_ options: [String: Any]) -> Bool {
    guard
      let clientID = options["iosClientId"] as? String, !clientID.isEmpty,
      let callbackURLString = options["redirect"] as? String,
      let callbackURL = URL(string: callbackURLString)
    else {
      return false
    }

    do {
      let authenticationProvider = try iZettleSDKAuthorization(
        clientID: clientID,
        callbackURL: callbackURL)
      iZettleSDK.shared().start(with: authenticationProvider)
      return true
    } catch {
      return false
    }
  }

  func _requestPayment(_ payment: [String: Any], completion: @escaping ((Bool, [String: Any?]) -> Void)) {
    guard
      let reference = payment["reference"] as? String,
      let amount = decimalAmount(from: payment["amount"]),
      let presenter = topController()
    else {
      completion(false, ["status": "failed"])
      return
    }

    let enableTipping = (payment["enableTipping"] as? Bool) ?? true
    let tippingConfiguration: IZSDKTippingConfiguration
    if enableTipping {
      tippingConfiguration = IZSDKTippingConfiguration(
        zettleReaderTippingStyle: IZZettleReaderTippingStyle.marketDefault,
        paypalReaderTippingStyle: IZPayPalReaderTippingStyle.sdkConfigured)
    } else {
      tippingConfiguration = IZSDKTippingConfiguration(
        zettleReaderTippingStyle: IZZettleReaderTippingStyle.none,
        paypalReaderTippingStyle: IZPayPalReaderTippingStyle.none)
    }

    iZettleSDK.shared().charge(
      amount: amount,
      tippingConfiguration: tippingConfiguration,
      reference: reference,
      presentFrom: presenter
    ) { paymentInfo, error in
      if error != nil {
        completion(false, ["status": "failed"])
      } else if let paymentInfo = paymentInfo {
        completion(true, [
          "status": "completed",
          "transactionId": paymentInfo.transactionId,
          "amount": paymentInfo.amount,
          "gratuityAmount": paymentInfo.gratuityAmount,
          "cardType": paymentInfo.cardBrand,
          "cardPaymentEntryMode": paymentInfo.entryMode,
          "cardholderVerificationMethod": nil,
          "tsi": paymentInfo.tsi,
          "tvr": paymentInfo.tvr,
          "applicationIdentifier": paymentInfo.aid,
          "cardIssuingBank": nil,
          "maskedPan": paymentInfo.obfuscatedPan,
          "panHash": paymentInfo.panHash,
          "applicationName": paymentInfo.applicationName,
          "authorizationCode": paymentInfo.authorizationCode,
          "installmentAmount": paymentInfo.installmentAmount,
          "nrOfInstallments": paymentInfo.numberOfInstallments,
          "mxFiid": paymentInfo.mxFIID,
          "mxCardType": paymentInfo.mxCardType,
          "reference": paymentInfo.referenceNumber,
        ])
      } else {
        completion(false, ["status": "canceled"])
      }
    }
  }

  func _requestRefund(_ refund: [String: Any], completion: @escaping ((Bool, [String: Any?]) -> Void)) {
    guard
      let reference = refund["reference"] as? String,
      let refundAmount = decimalAmount(from: refund["refundAmount"]),
      let presenter = topController()
    else {
      completion(false, ["status": "failed"])
      return
    }
    let receiptNumber = refund["receiptNumber"] as? String

    iZettleSDK.shared().refund(
      amount: refundAmount,
      ofPayment: reference,
      withRefundReference: receiptNumber,
      presentFrom: presenter
    ) { paymentInfo, error in
      if error != nil {
        completion(false, ["status": "failed"])
      } else if paymentInfo == nil {
        completion(false, ["status": "canceled"])
      } else {
        completion(true, ["status": "completed"])
      }
    }
  }

  func _showSettings() -> Bool {
    guard let presenter = topController() else { return false }
    iZettleSDK.shared().presentSettings(from: presenter)
    return true
  }

  func _showTippingSettings() -> Bool {
    guard let presenter = topController() else { return false }
    iZettleSDK.shared().presentSettings(
      from: presenter,
      configuration: IZSDKSettingsConfiguration(paypalReaderTippingSettingsEnabled: true))
    return true
  }
}

public class ZettlePluginResponse: NSObject {
  var methodName: String
  var status: Bool = false
  var message: [String: Any?]?

  init(methodName: String) {
    self.methodName = methodName
  }

  func toDict() -> [String: Any?] {
    return [
      "status": status,
      "message": message,
      "methodName": methodName,
    ]
  }
}
