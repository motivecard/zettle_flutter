#
# To learn more about a Podspec see http://guides.cocoapods.org/syntax/podspec.html.
# Run `pod lib lint zettle.podspec` to validate before publishing.
#
Pod::Spec.new do |s|
  s.name             = 'zettle'
  s.version          = '0.5.0'
  s.summary          = 'Flutter wrapper for the Zettle POS SDK (motivecard fork).'
  s.description      = <<-DESC
Flutter wrapper for the Zettle POS SDK: card reader payments, refunds and settings.
                       DESC
  s.homepage         = 'https://github.com/motivecard/zettle_flutter'
  s.license          = { :file => '../LICENSE' }
  s.author           = { 'Ovatu Pty Ltd' => 'hello@ovatu.com' }
  s.source           = { :path => '.' }
  s.source_files     = 'zettle/Sources/zettle/**/*.swift'
  s.dependency 'Flutter'
  # Misma versión que `exact:` en zettle/Package.swift.
  s.dependency 'iZettleSDK', '4.70.4'
  s.platform         = :ios, '15.0'
  s.pod_target_xcconfig = { 'DEFINES_MODULE' => 'YES' }
  s.swift_version    = '5.0'
end
