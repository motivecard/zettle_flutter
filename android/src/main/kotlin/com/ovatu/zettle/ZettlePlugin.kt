package com.ovatu.zettle

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.NonNull
import androidx.lifecycle.ProcessLifecycleOwner
import com.zettle.sdk.ZettleSDK
import com.zettle.sdk.ZettleSDKLifecycle
import com.zettle.sdk.config
import com.zettle.sdk.feature.cardreader.payment.PayPalReaderTippingStyle
import com.zettle.sdk.feature.cardreader.payment.TippingConfiguration
import com.zettle.sdk.feature.cardreader.payment.TransactionReference
import com.zettle.sdk.feature.cardreader.payment.ZettleReaderTippingStyle
import com.zettle.sdk.feature.cardreader.ui.CardReaderAction
import com.zettle.sdk.feature.cardreader.ui.CardReaderFeature
import com.zettle.sdk.feature.cardreader.ui.payment.CardPaymentResult
import com.zettle.sdk.feature.cardreader.ui.refunds.RefundResult
import com.zettle.sdk.features.charge
import com.zettle.sdk.features.refund
import com.zettle.sdk.features.retrieve
import com.zettle.sdk.features.show
import com.zettle.sdk.ui.ZettleResult
import com.zettle.sdk.ui.zettleResult
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.embedding.engine.plugins.activity.ActivityAware
import io.flutter.embedding.engine.plugins.activity.ActivityPluginBinding
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.MethodChannel.MethodCallHandler
import io.flutter.plugin.common.MethodChannel.Result
import java.util.UUID
import kotlin.math.roundToLong

/** ZettlePlugin */
class ZettlePlugin : FlutterPlugin, MethodCallHandler, ActivityAware {
  private val tag = "_ZettlePlugin"
  private val mainHandler = Handler(Looper.getMainLooper())

  private lateinit var channel: MethodChannel
  private lateinit var context: Context
  private var activity: ComponentActivity? = null

  private var paymentLauncher: ActivityResultLauncher<Intent>? = null
  private var refundLauncher: ActivityResultLauncher<Intent>? = null
  private var settingsLauncher: ActivityResultLauncher<Intent>? = null
  private var tippingSettingsLauncher: ActivityResultLauncher<Intent>? = null

  private data class PendingOperation(val result: Result, val methodName: String)

  private var pendingOperation: PendingOperation? = null
  private var lifecycleObserverRegistered = false

  override fun onAttachedToEngine(@NonNull flutterPluginBinding: FlutterPlugin.FlutterPluginBinding) {
    Log.d(tag, "onAttachedToEngine")
    channel = MethodChannel(flutterPluginBinding.binaryMessenger, "zettle")
    channel.setMethodCallHandler(this)
    context = flutterPluginBinding.applicationContext
  }

  override fun onDetachedFromEngine(@NonNull binding: FlutterPlugin.FlutterPluginBinding) {
    Log.d(tag, "onDetachedFromEngine")
    channel.setMethodCallHandler(null)
    pendingOperation = null
  }

  override fun onAttachedToActivity(binding: ActivityPluginBinding) {
    Log.d(tag, "onAttachedToActivity")
    val host = binding.activity as? ComponentActivity ?: return
    activity = host
    registerActivityResultLaunchers(host)
  }

  private fun registerActivityResultLaunchers(host: ComponentActivity) {
    val registry = host.activityResultRegistry

    paymentLauncher = registry.register(
      "zettle_payment",
      ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
      if (activityResult.resultCode != Activity.RESULT_OK || activityResult.data == null) {
        sendResult(false, mapOf("status" to "canceled"))
        return@register
      }
      handlePaymentResult(activityResult.data?.zettleResult())
    }

    refundLauncher = registry.register(
      "zettle_refund",
      ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
      if (activityResult.resultCode != Activity.RESULT_OK || activityResult.data == null) {
        sendResult(false, mapOf("status" to "canceled"))
        return@register
      }
      handleRefundResult(activityResult.data?.zettleResult())
    }

    settingsLauncher = registry.register(
      "zettle_settings",
      ActivityResultContracts.StartActivityForResult()
    ) { _ ->
      sendResult(true, mapOf("status" to "completed"))
    }

    tippingSettingsLauncher = registry.register(
      "zettle_tipping_settings",
      ActivityResultContracts.StartActivityForResult()
    ) { _ ->
      sendResult(true, mapOf("status" to "completed"))
    }
  }

  private fun unregisterLaunchers() {
    paymentLauncher?.unregister()
    refundLauncher?.unregister()
    settingsLauncher?.unregister()
    tippingSettingsLauncher?.unregister()
    paymentLauncher = null
    refundLauncher = null
    settingsLauncher = null
    tippingSettingsLauncher = null
  }

  override fun onDetachedFromActivityForConfigChanges() {
    Log.d(tag, "onDetachedFromActivityForConfigChanges")
    unregisterLaunchers()
    activity = null
  }

  override fun onReattachedToActivityForConfigChanges(binding: ActivityPluginBinding) {
    Log.d(tag, "onReattachedToActivityForConfigChanges")
    val host = binding.activity as? ComponentActivity ?: return
    activity = host
    registerActivityResultLaunchers(host)
  }

  override fun onDetachedFromActivity() {
    Log.d(tag, "onDetachedFromActivity")
    unregisterLaunchers()
    activity = null
    try {
      ZettleSDK.instance?.stop()
    } catch (e: Exception) {
      Log.e(tag, "Error stopping Zettle SDK", e)
    }
  }

  override fun onMethodCall(@NonNull call: MethodCall, @NonNull result: Result) {
    Log.d(tag, "onMethodCall: ${call.method}")

    when (call.method) {
      "init" -> {
        val args = call.arguments as? Map<*, *>
        if (args == null) {
          result.success(mapOf(
            "status" to false,
            "message" to mapOf("initialized" to false, "errors" to "Missing init arguments"),
            "methodName" to "init"
          ))
          return
        }
        init(args, result)
      }
      "requestPayment" -> startAsync(call.method, result) {
        val args = call.arguments as? Map<*, *> ?: return@startAsync failArgs()
        requestPayment(args)
      }
      "requestRefund" -> startAsync(call.method, result) {
        val args = call.arguments as? Map<*, *> ?: return@startAsync failArgs()
        requestRefund(args)
      }
      "showSettings" -> startAsync(call.method, result) { showSettings() }
      "showTippingSettings" -> startAsync(call.method, result) { showTippingSettings() }
      "retrieveTransaction" -> startAsync(call.method, result) {
        val args = call.arguments as? Map<*, *> ?: return@startAsync failArgs()
        retrieveTransaction(args)
      }
      else -> result.notImplemented()
    }
  }

  private inline fun startAsync(methodName: String, result: Result, block: () -> Unit) {
    if (pendingOperation != null) {
      result.success(mapOf(
        "status" to false,
        "message" to mapOf("status" to "failed", "errors" to "Another Zettle operation is already in progress"),
        "methodName" to methodName
      ))
      return
    }
    pendingOperation = PendingOperation(result, methodName)
    try {
      block()
    } catch (e: Exception) {
      Log.e(tag, "Error starting $methodName", e)
      sendResult(false, mapOf("status" to "failed", "errors" to e.message))
    }
  }

  private fun failArgs() {
    sendResult(false, mapOf("status" to "failed", "errors" to "Invalid arguments"))
  }

  private fun init(@NonNull args: Map<*, *>, result: Result) {
    try {
      val clientID = args["androidClientId"] as String
      val redirectUrl = args["redirect"] as String
      val isDevMode = args["devMode"] as? Boolean ?: false

      val config = config(context) {
        this.isDevMode = isDevMode
        auth {
          this.clientId = clientID
          this.redirectUrl = redirectUrl
        }
        logging {
          allowWhileRoaming = false
        }
        addFeature(CardReaderFeature)
      }

      ZettleSDK.configure(config)

      if (!lifecycleObserverRegistered) {
        ProcessLifecycleOwner.get().lifecycle.addObserver(ZettleSDKLifecycle())
        lifecycleObserverRegistered = true
      }

      result.success(mapOf(
        "status" to true,
        "message" to mapOf("initialized" to true),
        "methodName" to "init"
      ))
    } catch (e: Exception) {
      Log.e(tag, "Error initializing Zettle SDK", e)
      result.success(mapOf(
        "status" to false,
        "message" to mapOf("initialized" to false, "errors" to e.message),
        "methodName" to "init"
      ))
    }
  }

  private fun toMinorUnits(raw: Any?): Long {
    val value = (raw as Number).toDouble()
    return (value * 100.0).roundToLong()
  }

  private fun requestPayment(@NonNull args: Map<*, *>) {
    Log.d(tag, "requestPayment: $args")
    val host = activity ?: run {
      sendResult(false, mapOf("status" to "failed", "errors" to "No active activity"))
      return
    }
    val launcher = paymentLauncher ?: run {
      sendResult(false, mapOf("status" to "failed", "errors" to "Payment launcher unavailable"))
      return
    }

    val internalUniqueTraceId = args["reference"] as String
    val reference = TransactionReference.Builder(internalUniqueTraceId).build()

    val amount = toMinorUnits(args["amount"])
    val enableTipping = args["enableTipping"] as? Boolean ?: true
    val enableInstalments = args["enableInstalments"] as? Boolean ?: false

    val tippingConfiguration = if (enableTipping) {
      TippingConfiguration(
        ZettleReaderTippingStyle.Default,
        PayPalReaderTippingStyle.SDKConfigured
      )
    } else {
      TippingConfiguration(
        ZettleReaderTippingStyle.None,
        PayPalReaderTippingStyle.None
      )
    }

    val intent = CardReaderAction.Payment(
      reference = reference,
      amount = amount,
      tippingConfiguration = tippingConfiguration,
      enableInstallments = enableInstalments
    ).charge(host)

    launcher.launch(intent)
  }

  private fun requestRefund(@NonNull args: Map<*, *>) {
    Log.d(tag, "requestRefund: $args")
    val host = activity ?: run {
      sendResult(false, mapOf("status" to "failed", "errors" to "No active activity"))
      return
    }
    val launcher = refundLauncher ?: run {
      sendResult(false, mapOf("status" to "failed", "errors" to "Refund launcher unavailable"))
      return
    }

    val paymentReferenceId = args["reference"] as String
    val refundReference = TransactionReference.Builder(UUID.randomUUID().toString())
      .put("REFUND_EXTRA_INFO", "Started from Flutter")
      .build()

    val refundAmount = if (args["refundAmount"] != null) {
      toMinorUnits(args["refundAmount"])
    } else {
      0L
    }

    val intent = CardReaderAction.Refund(
      amount = refundAmount,
      paymentReferenceId = paymentReferenceId,
      refundReference = refundReference
    ).refund(host)

    launcher.launch(intent)
  }

  private fun showSettings() {
    val host = activity ?: run {
      sendResult(false, mapOf("status" to "failed", "errors" to "No active activity"))
      return
    }
    val launcher = settingsLauncher ?: run {
      sendResult(false, mapOf("status" to "failed", "errors" to "Settings launcher unavailable"))
      return
    }
    val intent = CardReaderAction.Settings.show(host)
    launcher.launch(intent)
  }

  private fun showTippingSettings() {
    val host = activity ?: run {
      sendResult(false, mapOf("status" to "failed", "errors" to "No active activity"))
      return
    }
    val launcher = tippingSettingsLauncher ?: run {
      sendResult(false, mapOf("status" to "failed", "errors" to "Tipping settings launcher unavailable"))
      return
    }
    val intent = CardReaderAction.TippingSettings().show(host)
    launcher.launch(intent)
  }

  private fun retrieveTransaction(@NonNull args: Map<*, *>) {
    Log.d(tag, "retrieveTransaction: $args")

    val referenceId = args["reference"] as String

    CardReaderAction.Transaction(referenceId).retrieve { result ->
      when (result) {
        is ZettleResult.Completed<*> -> {
          val transaction = CardReaderAction.fromRetrieveTransactionResult(result)
          val payload = transaction.payload

          sendResult(true, mapOf(
            "status" to "completed",
            "amount" to payload.amount,
            "referenceId" to payload.referenceId
          ))
        }
        is ZettleResult.Cancelled -> {
          sendResult(false, mapOf("status" to "canceled"))
        }
        is ZettleResult.Failed -> {
          sendResult(false, mapOf(
            "status" to "failed",
            "reason" to result.reason.toString()
          ))
        }
      }
    }
  }

  private fun handlePaymentResult(result: ZettleResult?) {
    when (result) {
      is ZettleResult.Completed<*> -> {
        val payment: CardPaymentResult.Completed = CardReaderAction.fromPaymentResult(result)
        val payload = payment.payload

        val resultMap = mutableMapOf<String, Any?>(
          "status" to "completed",
          "amount" to (payload.amount / 100.0),
          "gratuityAmount" to (payload.gratuityAmount?.let { it / 100.0 }),
          "cardType" to payload.cardType,
          "cardPaymentEntryMode" to payload.cardPaymentEntryMode?.toString(),
          "cardholderVerificationMethod" to payload.cardholderVerificationMethod?.toString(),
          "maskedPan" to payload.maskedPan,
          "reference" to payload.reference?.id
        )

        payload.transactionId?.let { resultMap["transactionId"] = it }
        payload.tsi?.let { resultMap["tsi"] = it }
        payload.tvr?.let { resultMap["tvr"] = it }
        payload.applicationIdentifier?.let { resultMap["applicationIdentifier"] = it }
        payload.cardIssuingBank?.let { resultMap["cardIssuingBank"] = it }
        payload.panHash?.let { resultMap["panHash"] = it }
        payload.applicationName?.let { resultMap["applicationName"] = it }
        payload.authorizationCode?.let { resultMap["authorizationCode"] = it }
        payload.installmentAmount?.let { resultMap["installmentAmount"] = it / 100.0 }
        payload.nrOfInstallments?.let { resultMap["nrOfInstallments"] = it }
        payload.mxFiid?.let { resultMap["mxFiid"] = it }
        payload.mxCardType?.let { resultMap["mxCardType"] = it }

        sendResult(true, resultMap)
      }
      is ZettleResult.Cancelled -> {
        sendResult(false, mapOf("status" to "canceled"))
      }
      is ZettleResult.Failed -> {
        sendResult(false, mapOf(
          "status" to "failed",
          "reason" to result.reason.toString()
        ))
      }
      else -> {
        sendResult(false, mapOf(
          "status" to "unknown",
          "errors" to "Unknown result type"
        ))
      }
    }
  }

  private fun handleRefundResult(result: ZettleResult?) {
    when (result) {
      is ZettleResult.Completed<*> -> {
        val refund: RefundResult.Completed = CardReaderAction.fromRefundResult(result)
        val payload = refund.payload

        sendResult(true, mapOf(
          "status" to "completed",
          "originalAmount" to (payload.originalAmount / 100.0),
          "refundedAmount" to (payload.refundedAmount / 100.0),
          "cardType" to payload.cardType,
          "maskedPan" to payload.maskedPan
        ))
      }
      is ZettleResult.Cancelled -> {
        sendResult(false, mapOf("status" to "canceled"))
      }
      is ZettleResult.Failed -> {
        sendResult(false, mapOf(
          "status" to "failed",
          "reason" to result.reason.toString()
        ))
      }
      else -> {
        sendResult(false, mapOf(
          "status" to "unknown",
          "errors" to "Unknown result type"
        ))
      }
    }
  }

  private fun sendResult(status: Boolean, message: Map<String, Any?>) {
    val dispatch: () -> Unit = {
      val operation = pendingOperation
      if (operation != null) {
        pendingOperation = null
        operation.result.success(mapOf(
          "status" to status,
          "message" to message,
          "methodName" to operation.methodName
        ))
        Log.d(tag, "Result sent for ${operation.methodName}: $status")
      } else {
        Log.e(tag, "No pending operation to send result to")
      }
    }
    if (Looper.myLooper() == Looper.getMainLooper()) {
      dispatch()
    } else {
      mainHandler.post(dispatch)
    }
  }
}
