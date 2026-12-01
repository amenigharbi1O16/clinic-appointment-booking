[CmdletBinding()]
param(
    [string]$WildFlyHome = $(if ($env:WILDFLY_HOME) { $env:WILDFLY_HOME } else { 'C:\Users\USER\Downloads\wildfly-42.0.0.Final' }),
    [string]$ServerConfig = 'standalone.xml'
)

$ErrorActionPreference = 'Stop'
$standaloneBatch = Join-Path $WildFlyHome 'bin\standalone.bat'
if (-not (Test-Path -LiteralPath $standaloneBatch -PathType Leaf)) {
    throw "WildFly standalone.bat was not found: $standaloneBatch"
}

$setByScript = $false
$secret = $null
$bstr = [IntPtr]::Zero

try {
    if ([string]::IsNullOrEmpty($env:CLINIC_DB_PASSWORD)) {
        $secret = Read-Host 'Password for the clinic_app PostgreSQL role' -AsSecureString
        if ($secret.Length -eq 0) {
            throw 'The clinic_app password cannot be empty.'
        }
        $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
        $env:CLINIC_DB_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
        $setByScript = $true
    }
    & $standaloneBatch -c $ServerConfig
    $wildFlyExitCode = $LASTEXITCODE
} finally {
    if ($setByScript) {
        $env:CLINIC_DB_PASSWORD = $null
    }
    if ($bstr -ne [IntPtr]::Zero) {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    }
    if ($null -ne $secret) {
        $secret.Dispose()
    }
}

if ($null -ne $wildFlyExitCode) {
    exit $wildFlyExitCode
}
