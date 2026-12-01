param([switch]$BuildOnly,[switch]$Offline)
$ErrorActionPreference='Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
 if(-not $env:ANDROID_HOME){$env:ANDROID_HOME=Join-Path $env:LOCALAPPDATA 'Android/Sdk'}
 $tasks=@(':app:assembleDebug',':app:assembleDebugAndroidTest',':app:testDebugUnitTest')
 if($Offline){$tasks+='--offline'}
 & ./gradlew.bat @tasks '-PknotApiUrl=http://127.0.0.1:52829'
 if($LASTEXITCODE -ne 0){throw "Android build checks failed ($LASTEXITCODE)"}
 if(-not $BuildOnly){
  $adb=Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe'
  $devices=@(& $adb devices | Where-Object {$_ -match '^\S+\s+device$'})
  if($devices.Count -ne 1){throw 'Connect exactly one disposable emulator/device before running tests.'}
  & $adb install -r app/build/outputs/apk/debug/app-debug.apk
  if($LASTEXITCODE -ne 0){throw 'App install failed'}
  & $adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
  if($LASTEXITCODE -ne 0){throw 'Test install failed'}
  $classes=@('com.taile.knot.SharingInstrumentedTest','com.taile.knot.FunctionsInstrumentedTest','com.taile.knot.PreviewInstrumentedTest','com.taile.knot.NotificationsInstrumentedTest')
  New-Item -ItemType Directory -Force build/automation | Out-Null
  $total=0
  Set-Content build/automation/instrumentation.txt ''
  foreach($class in $classes){
   # Separate processes prevent an earlier fixture's sockets/UI state leaking into the next suite.
   & $adb shell am force-stop com.taile.knot
   if($LASTEXITCODE -ne 0){throw 'Could not stop previous fixture process'}
   $result=& $adb shell am instrument -w -e class $class com.taile.knot.test/androidx.test.runner.AndroidJUnitRunner 2>&1
   $runnerExit=$LASTEXITCODE
   $result | Tee-Object -Append build/automation/instrumentation.txt
   if($runnerExit -ne 0 -or ($result -join "`n") -notmatch 'OK \(([1-9][0-9]*) tests?\)'){throw "Instrumentation failed or ran zero tests: $class"}
   $total+=[int]$Matches[1]
  }
  "Android regression passed: $total tests across $($classes.Count) suites"
 }
} finally {Pop-Location}
