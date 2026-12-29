[CmdletBinding()]
param(
    [string]$Sdk,
    [string]$KeyStore,
    [string]$BackupTo
)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$signing = Join-Path $env:LOCALAPPDATA 'Notrch\AndroidSigning'
$localKey = Join-Path $signing 'notrch-release.p12'

function Invoke-Checked([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program failed with exit code $LASTEXITCODE" }
}

function Invoke-WithKey([scriptblock]$Action) {
    if ($KeyStore) {
        $secret = Read-Host 'Keystore password' -AsSecureString
    } else {
        $secret = Get-Content (Join-Path $signing 'password.dpapi') | ConvertTo-SecureString
    }
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
    try {
        $env:NOTRCH_STORE_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
        & $Action
    } finally {
        $env:NOTRCH_STORE_PASSWORD = $null
        $env:NOTRCH_KEY_PASSWORD = $null
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
        $secret.Dispose()
    }
}

$java = & { $ErrorActionPreference = 'Continue'; java -XshowSettings:properties -version 2>&1 } | Out-String
if ($java -notmatch 'java.home\s*=\s*([^\r\n]+)') { throw 'Could not locate JDK. Put JDK bin on PATH.' }
$keytool = Join-Path $Matches[1].Trim() 'bin\keytool.exe'

if ($BackupTo) {
    if ($KeyStore) { throw 'Backup uses the Windows-protected local keystore.' }
    if (!(Test-Path $localKey -PathType Leaf)) { throw "Release keystore not found: $localKey" }
    $backup = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($BackupTo)
    if ([IO.Path]::GetExtension($backup) -ne '.p12' -or (Test-Path $backup)) {
        throw 'Choose a new .p12 path on secure offline storage.'
    }
    Copy-Item $localKey $backup
    try {
        Write-Host 'Choose a password for the portable backup and enter it twice.'
        Invoke-WithKey {
            Invoke-Checked $keytool @('-storepasswd', '-keystore', $backup, '-storetype', 'PKCS12', '-storepass:env', 'NOTRCH_STORE_PASSWORD')
        }
        Write-Host 'Enter the new backup password once more to verify the backup.'
        Invoke-Checked $keytool @('-list', '-keystore', $backup, '-storetype', 'PKCS12', '-alias', 'notrch')
    } catch {
        Remove-Item $backup -Force -ErrorAction SilentlyContinue
        throw
    }
    Write-Host "Portable backup verified: $backup"
    return
}

$key = if ($KeyStore) { (Resolve-Path $KeyStore).Path } else { $localKey }
if (!(Test-Path $key -PathType Leaf)) { throw "Release keystore not found: $key" }
if (!$Sdk -and (Test-Path "$root\local.properties")) {
    $line = Get-Content "$root\local.properties" | Where-Object { $_ -match '^sdk.dir=' } | Select-Object -First 1
    if ($line) { $Sdk = $line.Substring(8).Replace('\:', ':').Replace('\\', '\') }
}
if (!$Sdk) { $Sdk = $env:ANDROID_HOME }
if (!$Sdk) { throw 'Pass -Sdk or set ANDROID_HOME.' }
$tools = Join-Path $Sdk 'build-tools\37.0.0'
$verifier = Join-Path $tools 'apksigner.bat'
if (!(Test-Path $verifier -PathType Leaf)) { throw "apksigner.bat not found at $verifier. Install Android SDK Build Tools 37.0.0." }

Invoke-WithKey {
    $env:NOTRCH_KEYSTORE_FILE = $key
    $env:NOTRCH_KEY_ALIAS = 'notrch'
    $env:NOTRCH_KEY_PASSWORD = $env:NOTRCH_STORE_PASSWORD
    try {
        Invoke-Checked "$root\gradlew.bat" @('-p', $root, 'assembleRelease', 'lintRelease')
    } finally {
        $env:NOTRCH_KEYSTORE_FILE = $null
        $env:NOTRCH_KEY_ALIAS = $null
    }
}

$metadata = Get-Content "$root\app\build\outputs\apk\release\output-metadata.json" -Raw | ConvertFrom-Json
$version = $metadata.elements[0].versionName
$built = Join-Path $root "app\build\outputs\apk\release\$($metadata.elements[0].outputFile)"
$artifacts = Join-Path $root 'artifacts'
New-Item -ItemType Directory -Force -Path $artifacts | Out-Null
$apk = Join-Path $artifacts "notrch-$version.apk"
Copy-Item $built $apk -Force
$certLines = & $verifier verify --print-certs $apk
if ($LASTEXITCODE -ne 0) { throw 'apksigner verification failed.' }
$expectedCert = '0fc4c91ee59f85b897555467c3aacc08c557058d5e7163569026769fe508d484'
if (($certLines -join "`n") -notmatch [regex]::Escape($expectedCert)) {
    throw "APK is signed with an unexpected certificate. Expected SHA-256 $expectedCert."
}
Write-Host "Signature verified (certificate SHA-256 $expectedCert)."
$hash = (Get-FileHash $apk -Algorithm SHA256).Hash.ToLowerInvariant()
"$hash  notrch-$version.apk" | Set-Content "$apk.sha256"
Write-Host "Signed APK: $apk`nSHA-256: $hash"
